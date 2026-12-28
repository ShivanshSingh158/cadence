const { ALLOWED_STATUSES } = require('./_diagnostics_common');
const {
  verifyAdminRequest,
  verifySameOriginCsrf,
  writeAdminAuditLog,
} = require('./_admin_auth');

const SUPABASE_URL = process.env.SUPABASE_URL || '';
const SUPABASE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY || '';
const ADMIN_TOKEN = process.env.DIAGNOSTICS_ADMIN_TOKEN || '';

async function supaFetch(path, options = {}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 4000);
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

async function readJsonBody(req) {
  if (req.body && typeof req.body === 'object') return req.body;
  const chunks = [];
  for await (const ch of req) {
    chunks.push(typeof ch === 'string' ? Buffer.from(ch) : ch);
  }
  const raw = Buffer.concat(chunks).toString('utf8').trim();
  return raw ? JSON.parse(raw) : {};
}

module.exports = async (req, res) => {
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.setHeader('Cache-Control', 'no-store');
  res.setHeader('X-Robots-Tag', 'noindex, nofollow');

  if (req.method === 'OPTIONS') {
    res.status(403).end();
    return;
  }

  if (!ADMIN_TOKEN) {
    res.status(503).json({ error: 'DIAGNOSTICS_ADMIN_TOKEN not configured' });
    return;
  }

  const auth = verifyAdminRequest(req, ADMIN_TOKEN);
  if (!auth.authenticated) {
    res.status(401).json({ error: 'Unauthorized' });
    return;
  }

  if (
    auth.method === 'cookie' &&
    (req.method === 'PATCH' || req.method === 'DELETE' || req.method === 'POST') &&
    !verifySameOriginCsrf(req)
  ) {
    res.status(403).json({ error: 'Cross-origin request rejected' });
    return;
  }

  if (!SUPABASE_URL || !SUPABASE_KEY) {
    res.status(503).json({ error: 'Diagnostics store not configured' });
    return;
  }

  const url = new URL(req.url || '/api/admin-reports', 'https://cadenceplay.vercel.app');
  const query = req.query || Object.fromEntries(url.searchParams.entries());

  try {
    if (req.method === 'GET') {
      if (String(query.view || '').trim().toLowerCase() === 'audit') {
        const auditLimit = Math.min(Math.max(Number(query.limit || 50) || 50, 1), 100);
        const auditResp = await supaFetch(
          `/rest/v1/admin_audit_logs?order=created_at.desc&limit=${auditLimit}`,
        );
        const logs = auditResp.ok ? await auditResp.json() : [];
        res.status(200).json({ logs });
        return;
      }

      if (String(query.view || '').trim().toLowerCase() === 'health') {
        const t0 = Date.now();
        const [dbPing, rpcResp, rateResp] = await Promise.all([
          supaFetch('/rest/v1/diagnostic_issues?select=fingerprint&limit=1'),
          supaFetch('/rest/v1/rpc/get_active_user_stats', { method: 'POST', body: '{}' }),
          supaFetch('/rest/v1/api_rate_limits?select=bucket,hits,expires_at&order=hits.desc&limit=100'),
        ]);
        const dbLatencyMs = Date.now() - t0;
        const rateRows = rateResp.ok ? await rateResp.json() : [];

        let activeUsers = null;
        let dailyTableReady = false;
        if (rpcResp.ok) {
          const rpcData = await rpcResp.json();
          if (rpcData && typeof rpcData === 'object' && !Array.isArray(rpcData)) {
            activeUsers = rpcData;
            dailyTableReady = true;
          }
        }

        // Deduplicated fallback if the RPC hasn't been deployed yet
        if (!activeUsers) {
          const dailyResp = await supaFetch(
            '/rest/v1/diagnostic_daily_installs?select=day_utc,install_hash,version_code,version_name,had_crash,had_anr&order=day_utc.desc,version_code.desc&limit=5000',
          );
          dailyTableReady = dailyResp.ok;
          const dailyRows = dailyResp.ok ? await dailyResp.json() : [];
          const todayStr = new Date().toISOString().slice(0, 10);
          const cutoff7Str = new Date(Date.now() - 6 * 86_400_000).toISOString().slice(0, 10);
          const cutoff30Str = new Date(Date.now() - 29 * 86_400_000).toISOString().slice(0, 10);

          const seenToday = new Set();
          const seen7 = new Map();
          const seen30 = new Set();
          const seenAll = new Set();
          const crashed7 = new Set();
          const byDay = new Map();

          for (const r of dailyRows) {
            const id = String(r.install_hash || '');
            if (!id) continue;
            const d = String(r.day_utc || '');
            seenAll.add(id);
            if (d === todayStr) seenToday.add(id);
            if (d >= cutoff30Str) seen30.add(id);
            if (d >= cutoff7Str) {
              if (!seen7.has(id)) seen7.set(id, r);
              if (r.had_crash || r.had_anr) crashed7.add(id);
            }
            if (!byDay.has(d)) byDay.set(d, { active: new Set(), crashed: new Set() });
            const bucket = byDay.get(d);
            bucket.active.add(id);
            if (r.had_crash || r.had_anr) bucket.crashed.add(id);
          }

          const byVersion = {};
          for (const row of seen7.values()) {
            const key = row.version_name ? `v${row.version_name}` : `Build ${row.version_code}`;
            if (!byVersion[key]) byVersion[key] = { label: key, versionCode: row.version_code || 0, count: 0 };
            byVersion[key].count++;
            byVersion[key].versionCode = Math.max(byVersion[key].versionCode, row.version_code || 0);
          }

          const wau = seen7.size;
          const crashFree7dInstalls = wau - crashed7.size;
          const dailySeries = [];
          for (let i = 13; i >= 0; i--) {
            const d = new Date(Date.now() - i * 86_400_000).toISOString().slice(0, 10);
            const bucket = byDay.get(d);
            const active = bucket ? bucket.active.size : 0;
            const crashFree = bucket ? active - bucket.crashed.size : 0;
            dailySeries.push({ day: d, active, crashFree });
          }

          activeUsers = {
            dau: seenToday.size,
            wau,
            mau: seen30.size,
            totalSeen: seenAll.size,
            syncedAccounts: 0,
            crashFree7dInstalls,
            crashFree7dPct: wau > 0 ? Math.round((crashFree7dInstalls / wau) * 1000) / 10 : null,
            dailySeries,
            versionAdoption: Object.values(byVersion)
              .map((v) => ({
                ...v,
                pct: wau > 0 ? Math.round((v.count / wau) * 100) : 0,
              }))
              .sort((a, b) => b.count - a.count || b.versionCode - a.versionCode)
              .slice(0, 8),
          };
        }

        res.status(200).json({
          dbOk: dbPing.ok,
          dbLatencyMs,
          dailyTableReady,
          rateBucketsActive: rateRows.length,
          activeUsers,
          heartbeat7d: {
            totalInstalls: activeUsers.wau,
            crashFreeInstalls: activeUsers.crashFree7dInstalls,
            crashFreePct: activeUsers.crashFree7dPct,
            versionAdoption: activeUsers.versionAdoption,
          },
        });
        return;
      }

      const fp = String(query.fingerprint || '').trim();
      if (fp) {
        const fpEnc = encodeURIComponent(fp);
        const [issueResp, reportsResp] = await Promise.all([
          supaFetch(`/rest/v1/diagnostic_issues?fingerprint=eq.${fpEnc}&limit=1`),
          supaFetch(
            `/rest/v1/diagnostic_reports?fingerprint=eq.${fpEnc}&order=created_at.desc&limit=20`,
          ),
        ]);
        const issues = issueResp.ok ? await issueResp.json() : [];
        const reports = reportsResp.ok ? await reportsResp.json() : [];
        if (!issues.length) {
          res.status(404).json({ error: 'Issue not found' });
          return;
        }
        res.status(200).json({ issue: issues[0], reports });
        return;
      }

      const filters = [];
      const status = String(query.status || '').trim().toLowerCase();
      if (status && status !== 'all' && ALLOWED_STATUSES.has(status)) {
        filters.push(`status=eq.${encodeURIComponent(status)}`);
      }
      const category = String(query.category || '').trim().toUpperCase();
      if (category && category !== 'ALL') {
        filters.push(`category=eq.${encodeURIComponent(category)}`);
      }
      const severity = String(query.severity || '').trim().toUpperCase();
      if (severity && severity !== 'ALL') {
        filters.push(`severity=eq.${encodeURIComponent(severity)}`);
      }
      const versionCode = Number(query.versionCode || 0);
      if (Number.isInteger(versionCode) && versionCode > 0) {
        filters.push(`last_version_code=eq.${versionCode}`);
      }
      const q = String(query.q || '').trim().slice(0, 64);
      if (q) {
        filters.push(`title=ilike.*${encodeURIComponent(q.replace(/[%*]/g, ''))}*`);
      }
      const buildType = String(query.buildType || '').trim().toLowerCase();
      const sort = query.sort === 'count' ? 'occurrence_count.desc,last_seen_at.desc' : 'last_seen_at.desc';
      const limit = Math.min(Math.max(Number(query.limit || 50) || 50, 1), 100);
      const filterStr = filters.length ? `${filters.join('&')}&` : '';

      const [issuesResp, latestBuildsResp] = await Promise.all([
        supaFetch(`/rest/v1/diagnostic_issues?${filterStr}order=${sort}&limit=${limit}`),
        supaFetch(
          '/rest/v1/diagnostic_reports?select=fingerprint,build_type,version_name,created_at&order=created_at.desc&limit=500',
        ),
      ]);
      if (!issuesResp.ok) {
        res.status(502).json({ error: 'Failed to load issues' });
        return;
      }
      const rawIssues = await issuesResp.json();
      const metaByFp = new Map();
      const buildRows = latestBuildsResp.ok ? await latestBuildsResp.json() : [];
      for (const br of buildRows) {
        if (!metaByFp.has(br.fingerprint)) {
          metaByFp.set(br.fingerprint, {
            build_type: br.build_type || 'release',
            version_name: br.version_name || null,
          });
        }
      }
      const enrichedIssues = rawIssues
        .map((it) => {
          const meta = metaByFp.get(it.fingerprint);
          return {
            ...it,
            build_type: meta?.build_type || 'release',
            version_name: meta?.version_name || null,
          };
        })
        .filter((it) =>
          buildType === 'release' || buildType === 'debug'
            ? String(it.build_type).toLowerCase() === buildType
            : true,
        );
      const issues = enrichedIssues;

      const allOpenResp = await supaFetch(
        '/rest/v1/diagnostic_issues?select=status,severity,category,affected_installs,last_seen_at&limit=500',
      );
      const summaryRows = allOpenResp.ok ? await allOpenResp.json() : [];
      const dayAgo = Date.now() - 24 * 3600 * 1000;
      const weekAgo = Date.now() - 7 * 24 * 3600 * 1000;
      const catCounts = {};
      let openCount = 0;
      let fatal24h = 0;
      let affectedInstalls7d = 0;
      for (const r of summaryRows) {
        if (r.status === 'open' || r.status === 'investigating') openCount++;
        const ts = new Date(r.last_seen_at).getTime();
        if (r.severity === 'FATAL' && ts >= dayAgo) fatal24h++;
        if (ts >= weekAgo) affectedInstalls7d += r.affected_installs || 0;
        catCounts[r.category] = (catCounts[r.category] || 0) + 1;
      }
      const topCategory =
        Object.entries(catCounts).sort((a, b) => b[1] - a[1])[0]?.[0] || 'NONE';

      res.status(200).json({
        issues,
        summary: { openCount, fatal24h, affectedInstalls7d, topCategory },
      });
      return;
    }

    if (req.method === 'PATCH') {
      const body = await readJsonBody(req);
      const fp = String(body.fingerprint || '').trim();
      if (!fp) {
        res.status(400).json({ error: 'fingerprint is required' });
        return;
      }
      const patch = {};
      if (typeof body.status === 'string') {
        const st = body.status.trim().toLowerCase();
        if (!ALLOWED_STATUSES.has(st)) {
          res.status(400).json({ error: 'Invalid status' });
          return;
        }
        patch.status = st;
      }
      if (typeof body.notes === 'string') {
        patch.notes = body.notes.slice(0, 1000);
      }
      if (Object.keys(patch).length === 0) {
        res.status(400).json({ error: 'Nothing to update' });
        return;
      }
      const resp = await supaFetch(
        `/rest/v1/diagnostic_issues?fingerprint=eq.${encodeURIComponent(fp)}`,
        {
          method: 'PATCH',
          headers: { Prefer: 'return=representation' },
          body: JSON.stringify(patch),
        },
      );
      if (!resp.ok) {
        res.status(502).json({ error: 'Update failed' });
        return;
      }
      const updated = await resp.json();
      await writeAdminAuditLog({
        supaFetch,
        action: typeof patch.status === 'string' ? 'issue.status_update' : 'issue.note_update',
        fingerprint: fp,
        details: {
          ...(typeof patch.status === 'string' ? { status: patch.status } : {}),
          ...(typeof patch.notes === 'string' ? { noteLength: patch.notes.length } : {}),
        },
        req,
      });
      res.status(200).json({ ok: true, issue: updated[0] || null });
      return;
    }

    if (req.method === 'DELETE') {
      const fp = String(query.fingerprint || '').trim();
      if (!fp) {
        res.status(400).json({ error: 'fingerprint is required' });
        return;
      }
      const existingResp = await supaFetch(
        `/rest/v1/diagnostic_issues?fingerprint=eq.${encodeURIComponent(fp)}&select=title,category,status&limit=1`,
      );
      const existingRow = existingResp.ok ? (await existingResp.json())[0] || null : null;
      const resp = await supaFetch(
        `/rest/v1/diagnostic_issues?fingerprint=eq.${encodeURIComponent(fp)}`,
        { method: 'DELETE', headers: { Prefer: 'return=minimal' } },
      );
      if (!resp.ok) {
        res.status(502).json({ error: 'Delete failed' });
        return;
      }
      await writeAdminAuditLog({
        supaFetch,
        action: 'issue.delete',
        fingerprint: fp,
        details: existingRow ? { title: existingRow.title, category: existingRow.category, previousStatus: existingRow.status } : {},
        req,
      });
      res.status(200).json({ ok: true });
      return;
    }

    res.status(405).json({ error: 'Method not allowed' });
  } catch {
    res.status(504).json({ error: 'Admin query failed' });
  }
};
