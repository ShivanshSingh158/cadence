const crypto = require('crypto');

const REQUIRE_ENV_KEYS = process.env.REQUIRE_ENV_KEYS === '1';
const SUPABASE_URL = process.env.SUPABASE_URL || (REQUIRE_ENV_KEYS ? '' : 'https://rjehzqrubwrenyctfjcf.supabase.co');
const SUPABASE_KEY =
  process.env.SUPABASE_SERVICE_ROLE_KEY ||
  process.env.SUPABASE_ANON_KEY ||
  (REQUIRE_ENV_KEYS ? '' : 'sb_publishable_02elDc5wKOpU54YOf3yDxw_spoZb7Dy');

const ALPHABET = 'abcdefghjkmnpqrstuvwxyz23456789';
const DIGITS = '23456789';

// Lightweight per-instance sliding window rate limit (mitigates bursts/spam)
const RATE_WINDOW_MS = 60_000;
const RATE_MAX_REQ = 24;
const MAX_BODY_BYTES = 16 * 1024;
const ipHits = new Map();

function checkRateLimit(ip) {
  const now = Date.now();
  const key = ip || 'unknown';
  const entry = ipHits.get(key) || [];
  const fresh = entry.filter((t) => now - t < RATE_WINDOW_MS);
  if (fresh.length >= RATE_MAX_REQ) {
    ipHits.set(key, fresh);
    return false;
  }
  fresh.push(now);
  ipHits.set(key, fresh);
  if (ipHits.size > 1000) {
    for (const [k, v] of ipHits) {
      if (v.every((t) => now - t >= RATE_WINDOW_MS)) ipHits.delete(k);
    }
  }
  return true;
}

function safeHttpsUrl(raw) {
  if (!raw || typeof raw !== 'string') return '';
  const trimmed = raw.trim().slice(0, 360);
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === 'https:' && parsed.hostname.length > 0 ? parsed.toString() : '';
  } catch {
    return '';
  }
}

function deterministicCode(kind, slug, idempotencyKey = '') {
  const seed = idempotencyKey
    ? `cadence_sl_idem:${kind}:${idempotencyKey}`
    : `cadence_sl:${kind}:${slug.trim()}`;
  const hash = crypto.createHash('sha256').update(seed).digest();
  let out = '';
  for (let i = 0; i < 8; i++) {
    out += ALPHABET[hash[i] % ALPHABET.length];
  }
  if (!/[2-9]/.test(out)) {
    out = DIGITS[hash[8] % DIGITS.length] + out.slice(1);
  }
  return out;
}

async function readJsonBody(req) {
  if (req.body && typeof req.body === 'object') return req.body;
  const chunks = [];
  let total = 0;
  for await (const ch of req) {
    const buf = typeof ch === 'string' ? Buffer.from(ch) : ch;
    total += buf.length;
    if (total > MAX_BODY_BYTES) {
      throw new Error('PAYLOAD_TOO_LARGE');
    }
    chunks.push(buf);
  }
  const raw = Buffer.concat(chunks).toString('utf8').trim();
  if (!raw) return {};
  return JSON.parse(raw);
}

module.exports = async (req, res) => {
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  if (!SUPABASE_URL || !SUPABASE_KEY) {
    res.status(503).json({ error: 'Shortener service not configured' });
    return;
  }

  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  const clientIp = String(req.headers['x-forwarded-for'] || req.socket?.remoteAddress || '')
    .split(',')[0]
    .trim();
  if (!checkRateLimit(clientIp)) {
    res.setHeader('Retry-After', '60');
    res.status(429).json({ error: 'Too many requests' });
    return;
  }

  let payload;
  try {
    payload = await readJsonBody(req);
  } catch (err) {
    const tooLarge = err && err.message === 'PAYLOAD_TOO_LARGE';
    res.status(tooLarge ? 413 : 400).json({ error: tooLarge ? 'Payload too large' : 'Invalid JSON body' });
    return;
  }

  const kind = String(payload.kind || '').toLowerCase().trim();
  const slug = String(payload.slug || '').trim();
  if (!['e', 's', 'p', 'm'].includes(kind) || !slug || slug.length > 260) {
    res.status(400).json({ error: 'Invalid kind or slug' });
    return;
  }

  const idempotencyKey = String(req.headers['idempotency-key'] || '').trim().slice(0, 128);
  const requestedCode = String(payload.preferredCode || '').trim().toLowerCase();
  const shortCode = /^[a-z0-9]{6,16}$/.test(requestedCode)
    ? requestedCode
    : deterministicCode(kind, slug, idempotencyKey);

  const safeExtra =
    payload.extra && typeof payload.extra === 'object' && !Array.isArray(payload.extra)
      ? {
          ...(typeof payload.extra.quote === 'string'
            ? { quote: payload.extra.quote.trim().slice(0, 200) }
            : {}),
        }
      : {};

  const row = {
    short_code: shortCode,
    kind,
    target_slug: slug.slice(0, 260),
    series_slug: String(payload.seriesSlug || '').trim().slice(0, 200),
    title: String(payload.title || '').trim().slice(0, 140),
    creator: String(payload.creator || '').trim().slice(0, 90),
    image_url: safeHttpsUrl(payload.imageUrl),
    feed_url: safeHttpsUrl(payload.feedUrl),
    extra_json: safeExtra,
    created_at: Date.now(),
  };

  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 3200);
    const resp = await fetch(`${SUPABASE_URL}/rest/v1/share_links?on_conflict=short_code`, {
      method: 'POST',
      headers: {
        apikey: SUPABASE_KEY,
        Authorization: `Bearer ${SUPABASE_KEY}`,
        'Content-Type': 'application/json',
        Prefer: 'resolution=ignore-duplicates,return=minimal',
      },
      body: JSON.stringify([row]),
      signal: controller.signal,
    });
    clearTimeout(timer);

    if (!resp.ok && resp.status !== 409) {
      res.status(502).json({ error: 'Registry write failed' });
      return;
    }

    const host = req.headers['x-forwarded-host'] || req.headers.host || 'cadenceplay.vercel.app';
    const proto = req.headers['x-forwarded-proto'] || 'https';
    res.status(200).json({
      shortCode,
      url: `${proto}://${host}/${kind}/${shortCode}`,
    });
  } catch {
    res.status(504).json({ error: 'Upstream timeout' });
  }
};
