const {
  sha256Short,
  validateAndSanitizeReport,
  shouldSendAlert,
  sendAlertNotification,
} = require('./_diagnostics_common');

const SUPABASE_URL = process.env.SUPABASE_URL || '';
const SUPABASE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY || '';
const HASH_SALT =
  process.env.DIAG_INSTALL_SALT ||
  (process.env.SUPABASE_SERVICE_ROLE_KEY
    ? sha256Short(`salt:${process.env.SUPABASE_SERVICE_ROLE_KEY}`, 32)
    : process.env.VERCEL_PROJECT_ID || 'local-dev-ephemeral');
if (!process.env.DIAG_INSTALL_SALT && process.env.VERCEL_ENV === 'production') {
  console.warn('[api/report] DIAG_INSTALL_SALT is unset; using derived runtime fallback.');
}

const MAX_BODY_BYTES = 24 * 1024;
const IP_MIN_LIMIT = 10;
const IP_HR_LIMIT = 40;
const INSTALL_DAY_LIMIT = 8;

// Note: bounded per-instance sliding window; swap to Upstash Redis for cross-region limits.
const ipBuckets = new Map();
const installBuckets = new Map();

function checkSlidingLimit(map, key, windowMs, maxHits) {
  const now = Date.now();
  const list = (map.get(key) || []).filter((t) => now - t < windowMs);
  if (list.length >= maxHits) {
    map.set(key, list);
    return false;
  }
  list.push(now);
  map.set(key, list);
  if (map.size > 2000) {
    for (const [k, v] of map) {
      if (v.every((t) => now - t >= windowMs)) map.delete(k);
    }
  }
  return true;
}

async function readJsonBody(req) {
  if (req.body && typeof req.body === 'object') {
    const size = Buffer.byteLength(JSON.stringify(req.body), 'utf8');
    if (size > MAX_BODY_BYTES) throw new Error('PAYLOAD_TOO_LARGE');
    return req.body;
  }
  const chunks = [];
  let total = 0;
  for await (const ch of req) {
    const buf = typeof ch === 'string' ? Buffer.from(ch) : ch;
    total += buf.length;
    if (total > MAX_BODY_BYTES) throw new Error('PAYLOAD_TOO_LARGE');
    chunks.push(buf);
  }
  const raw = Buffer.concat(chunks).toString('utf8').trim();
  if (!raw) throw new Error('EMPTY_BODY');
  return JSON.parse(raw);
}

async function supaFetch(path, options = {}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 3500);
  const authHeaders = SUPABASE_KEY.startsWith('eyJ')
    ? { apikey: SUPABASE_KEY, Authorization: `Bearer ${SUPABASE_KEY}` }
    : { apikey: SUPABASE_KEY };
  try {
    return await fetch(`${SUPABASE_URL}${path}`, {
      ...options,
      headers: {
        ...authHeaders,
        'Content-Type': 'application/json',
        ...(options.headers || {}),
      },
      signal: controller.signal,
    });
  } finally {
    clearTimeout(timer);
  }
}

module.exports = async (req, res) => {
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.setHeader('Cache-Control', 'no-store');
  res.setHeader('Access-Control-Allow-Origin', '*');

  if (req.method === 'OPTIONS') {
    res.setHeader('Access-Control-Allow-Methods', 'POST, OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Content-Type');
    res.status(204).end();
    return;
  }

  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  const clientIp = String(req.headers?.['x-forwarded-for'] || req.socket?.remoteAddress || 'unknown')
    .split(',')[0]
    .trim();
  const ipHash = sha256Short(`ip:${HASH_SALT}:${clientIp}`, 20);
  if (
    !checkSlidingLimit(ipBuckets, `m:${ipHash}`, 60_000, IP_MIN_LIMIT) ||
    !checkSlidingLimit(ipBuckets, `h:${ipHash}`, 3_600_000, IP_HR_LIMIT)
  ) {
    res.setHeader('Retry-After', '60');
    res.status(429).json({ error: 'Too many requests' });
    return;
  }

  let body;
  try {
    body = await readJsonBody(req);
  } catch (err) {
    const tooLarge = err && err.message === 'PAYLOAD_TOO_LARGE';
    res.status(tooLarge ? 413 : 400).json({ error: tooLarge ? 'Payload too large' : 'Invalid JSON body' });
    return;
  }

  const sanitized = validateAndSanitizeReport(body, HASH_SALT);
  if (sanitized.error) {
    res.status(400).json({ error: sanitized.error });
    return;
  }

  if (!checkSlidingLimit(installBuckets, sanitized.installHash, 86_400_000, INSTALL_DAY_LIMIT)) {
    res.setHeader('Retry-After', '3600');
    res.status(429).json({ error: 'Daily report limit reached' });
    return;
  }

  if (!SUPABASE_URL || !SUPABASE_KEY) {
    res.status(503).json({ error: 'Diagnostics store not configured' });
    return;
  }

  try {
    const fpEnc = encodeURIComponent(sanitized.fingerprint);
    const existingResp = await supaFetch(
      `/rest/v1/diagnostic_issues?fingerprint=eq.${fpEnc}&select=fingerprint,status,occurrence_count,affected_installs,first_version_code,last_version_code,last_alerted_at`,
    );
    if (!existingResp.ok) {
      res.status(502).json({ error: 'Diagnostics lookup failed' });
      return;
    }
    const existingArr = await existingResp.json();
    const existing = Array.isArray(existingArr) ? existingArr[0] : null;
    const nowIso = new Date().toISOString();
    let isNew = false;
    let reopened = false;
    let occurrenceCount = 1;

    if (!existing) {
      isNew = true;
      await supaFetch('/rest/v1/diagnostic_issues', {
        method: 'POST',
        headers: { Prefer: 'resolution=merge-duplicates,return=minimal' },
        body: JSON.stringify([
          {
            fingerprint: sanitized.fingerprint,
            category: sanitized.category,
            severity: sanitized.severity,
            title: sanitized.title,
            status: 'open',
            occurrence_count: 1,
            affected_installs: 1,
            first_version_code: sanitized.versionCode,
            last_version_code: sanitized.versionCode,
            first_seen_at: nowIso,
            last_seen_at: nowIso,
          },
        ]),
      });
    } else {
      occurrenceCount = (existing.occurrence_count || 0) + 1;
      reopened = existing.status === 'fixed' && sanitized.versionCode > (existing.last_version_code || 0);
      // Approximate unique affected installs safely
      const installResp = await supaFetch(
        `/rest/v1/diagnostic_reports?fingerprint=eq.${fpEnc}&install_hash=eq.${encodeURIComponent(sanitized.installHash)}&select=id&limit=1`,
      );
      const seenInstall = installResp.ok ? (await installResp.json()).length > 0 : true;
      const nextInstalls = (existing.affected_installs || 1) + (seenInstall ? 0 : 1);

      await supaFetch(`/rest/v1/diagnostic_issues?fingerprint=eq.${fpEnc}`, {
        method: 'PATCH',
        headers: { Prefer: 'return=minimal' },
        body: JSON.stringify({
          occurrence_count: occurrenceCount,
          affected_installs: nextInstalls,
          last_version_code: Math.max(existing.last_version_code || 0, sanitized.versionCode),
          last_seen_at: nowIso,
          ...(reopened ? { status: 'open' } : {}),
        }),
      });
    }

    const insertResp = await supaFetch('/rest/v1/diagnostic_reports', {
      method: 'POST',
      headers: { Prefer: 'return=minimal' },
      body: JSON.stringify([
        {
          id: sanitized.reportId,
          fingerprint: sanitized.fingerprint,
          install_hash: sanitized.installHash,
          kind: sanitized.kind,
          severity: sanitized.severity,
          category: sanitized.category,
          version_name: sanitized.versionName,
          version_code: sanitized.versionCode,
          abi: sanitized.abi || null,
          build_type: sanitized.buildType || null,
          manufacturer: sanitized.manufacturer || null,
          model: sanitized.model || null,
          sdk_int: sanitized.sdkInt,
          network_transport: sanitized.networkTransport,
          network_validated: sanitized.networkValidated,
          user_note: sanitized.userNote,
          payload_json: sanitized.payloadJson,
        },
      ]),
    });

    if (!insertResp.ok) {
      res.status(502).json({ error: 'Failed to store diagnostic report' });
      return;
    }

    if (
      shouldSendAlert({
        isNew,
        reopened,
        occurrenceCount,
        lastAlertedAt: existing?.last_alerted_at || null,
      })
    ) {
      const alerted = await sendAlertNotification(sanitized, { isNew, reopened, occurrenceCount });
      if (alerted) {
        await supaFetch(`/rest/v1/diagnostic_issues?fingerprint=eq.${fpEnc}`, {
          method: 'PATCH',
          headers: { Prefer: 'return=minimal' },
          body: JSON.stringify({ last_alerted_at: nowIso }),
        });
      }
    }

    // Opportunistic 1% retention cleanup (30 days)
    if (Math.random() < 0.01) {
      supaFetch('/rest/v1/rpc/purge_old_diagnostic_reports', {
        method: 'POST',
        body: JSON.stringify({ retention_days: 30 }),
      }).catch(() => {});
    }

    res.status(200).json({
      ok: true,
      id: sanitized.reportId,
      status: isNew ? 'new' : reopened ? 'reopened' : 'grouped',
    });
  } catch {
    res.status(504).json({ error: 'Diagnostics upstream timeout' });
  }
};
