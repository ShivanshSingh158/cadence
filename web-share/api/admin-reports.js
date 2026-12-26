const { ALLOWED_STATUSES, safeEqualToken } = require('./_diagnostics_common');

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
    res.setHeader('Access-Control-Allow-Methods', 'GET, PATCH, DELETE, OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type');
    res.status(204).end();
    return;
  }

  if (!ADMIN_TOKEN) {
    res.status(503).json({ error: 'DIAGNOSTICS_ADMIN_TOKEN not configured' });
    return;
  }

  const authHeader = String(req.headers?.authorization || req.headers?.Authorization || '');
  const bearer = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
  if (!safeEqualToken(bearer, ADMIN_TOKEN)) {
    res.status(401).json({ error: 'Unauthorized' });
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
      res.status(200).json({ ok: true, issue: updated[0] || null });
      return;
    }

    if (req.method === 'DELETE') {
      const fp = String(query.fingerprint || '').trim();
      if (!fp) {
        res.status(400).json({ error: 'fingerprint is required' });
        return;
      }
      const resp = await supaFetch(
        `/rest/v1/diagnostic_issues?fingerprint=eq.${encodeURIComponent(fp)}`,
        { method: 'DELETE', headers: { Prefer: 'return=minimal' } },
      );
      if (!resp.ok) {
        res.status(502).json({ error: 'Delete failed' });
        return;
      }
      res.status(200).json({ ok: true });
      return;
    }

    res.status(405).json({ error: 'Method not allowed' });
  } catch {
    res.status(504).json({ error: 'Admin query failed' });
  }
};
