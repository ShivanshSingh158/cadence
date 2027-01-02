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

const MAX_ADMIN_BODY_BYTES = 64 * 1024;

async function readJsonBody(req) {
  if (req.body && typeof req.body === 'object') {
    if (Buffer.byteLength(JSON.stringify(req.body), 'utf8') > MAX_ADMIN_BODY_BYTES) {
      throw new Error('PAYLOAD_TOO_LARGE');
    }
    return req.body;
  }
  const chunks = [];
  let total = 0;
  for await (const ch of req) {
    const buf = typeof ch === 'string' ? Buffer.from(ch) : ch;
    total += buf.length;
    if (total > MAX_ADMIN_BODY_BYTES) throw new Error('PAYLOAD_TOO_LARGE');
    chunks.push(buf);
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
        const rawLogs = auditResp.ok ? await auditResp.json() : [];
        const logs = Array.isArray(rawLogs)
          ? rawLogs.map((row) => ({
              ...row,
              fingerprint: row.fingerprint ?? row.target_fingerprint ?? null,
              details: row.details ?? row.details_json ?? {},
              ip_hash: row.ip_hash ?? row.actor_ip_hash ?? null,
            }))
          : [];
        res.status(200).json({ logs });
        return;
      }

      if (String(query.view || '').trim().toLowerCase() === 'health') {
        const t0 = Date.now();
        const [dbPing, rpcResp, rateResp] = await Promise.all([
          supaFetch('/rest/v1/diagnostic_issues?select=fingerprint&limit=1'),
          supaFetch('/rest/v1/rpc/get_active_user_stats', { method: 'POST', body: '{}' }),
          supaFetch('/rest/v1/api_rate_limits?select=bucket,hit_count,window_expires_at&order=hit_count.desc&limit=100'),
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
        const sampleLimit = Math.min(Math.max(Number(query.sampleLimit || 10) || 10, 1), 30);
        const [issueResp, reportsResp] = await Promise.all([
          supaFetch(`/rest/v1/diagnostic_issues?fingerprint=eq.${fpEnc}&limit=1`),
          supaFetch(
            `/rest/v1/diagnostic_reports?fingerprint=eq.${fpEnc}&order=created_at.desc&limit=${sampleLimit}`,
            { headers: { Prefer: 'count=exact' } },
          ),
        ]);
        const issues = issueResp.ok ? await issueResp.json() : [];
        const reports = reportsResp.ok ? await reportsResp.json() : [];
        const contentRange = reportsResp.headers.get('content-range') || '';
        const totalMatch = contentRange.match(/\/(\d+)$/);
        const totalReports = totalMatch ? Number(totalMatch[1]) : reports.length;
        if (!issues.length) {
          res.status(404).json({ error: 'Issue not found' });
          return;
        }
        res.status(200).json({ issue: issues[0], reports, totalReports });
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
        const safeQ = q.replace(/[^a-zA-Z0-9\s.\-:/_]/g, '').trim();
        if (safeQ) {
          filters.push(`title=ilike.*${encodeURIComponent(safeQ)}*`);
        }
      }
      const buildType = String(query.buildType || '').trim().toLowerCase();
      const sort = query.sort === 'count' ? 'occurrence_count.desc,last_seen_at.desc' : 'last_seen_at.desc';
      const limit = Math.min(Math.max(Number(query.limit || 150) || 150, 1), 250);
      const filterStr = filters.length ? `${filters.join('&')}&` : '';

      // Single fast query — uses denormalized last_build_type / latest_version_name columns directly
      const issuesResp = await supaFetch(
        `/rest/v1/diagnostic_issues?${filterStr}order=${sort}&limit=${limit}`,
      );
      if (!issuesResp.ok) {
        res.status(502).json({ error: 'Failed to load issues' });
        return;
      }
      const rawIssues = await issuesResp.json();

      // Only fall back to diagnostic_reports for legacy rows missing version/build metadata (usually 0)
      const missingMetaFps = rawIssues
        .filter((it) => !it.last_build_type || !it.latest_version_name)
        .map((it) => it.fingerprint)
        .slice(0, 50);

      const metaByFp = new Map();
      if (missingMetaFps.length > 0) {
        const inList = missingMetaFps.map((f) => encodeURIComponent(f)).join(',');
        const metaResp = await supaFetch(
          `/rest/v1/diagnostic_reports?fingerprint=in.(${inList})&select=fingerprint,build_type,version_name,created_at&order=created_at.desc&limit=200`,
        );
        const buildRows = metaResp.ok ? await metaResp.json() : [];
        for (const br of buildRows) {
          if (!metaByFp.has(br.fingerprint)) {
            metaByFp.set(br.fingerprint, {
              build_type: br.build_type || 'release',
              version_name: br.version_name || null,
            });
          }
        }
      }

      const issues = rawIssues
        .map((it) => {
          const meta = metaByFp.get(it.fingerprint);
          return {
            ...it,
            build_type: it.last_build_type || meta?.build_type || 'release',
            version_name: it.latest_version_name || meta?.version_name || null,
          };
        })
        .filter((it) =>
          buildType === 'release' || buildType === 'debug'
            ? String(it.build_type).toLowerCase() === buildType
            : true,
        );

      // Compute summary directly from fetched rows when status=all (zero extra DB round-trip!)
      const summarySource =
        status === 'all' && !category && !severity && !q && !(Number.isInteger(versionCode) && versionCode > 0)
          ? rawIssues
          : await (async () => {
              const allOpenResp = await supaFetch(
                '/rest/v1/diagnostic_issues?select=status,severity,category,affected_installs,last_seen_at&limit=500',
              );
              return allOpenResp.ok ? await allOpenResp.json() : rawIssues;
            })();

      const dayAgo = Date.now() - 24 * 3600 * 1000;
      const weekAgo = Date.now() - 7 * 24 * 3600 * 1000;
      const catCounts = {};
      const statusCounts = { open: 0, investigating: 0, fixed: 0, ignored: 0, all: 0 };
      let openCount = 0;
      let fatal24h = 0;
      let affectedInstalls7d = 0;
      for (const r of summarySource) {
        statusCounts.all++;
        if (r.status === 'open') statusCounts.open++;
        else if (r.status === 'investigating') statusCounts.investigating++;
        else if (r.status === 'fixed') statusCounts.fixed++;
        else if (r.status === 'ignored') statusCounts.ignored++;
        if (r.status === 'open' || r.status === 'investigating') openCount++;
        const ts = new Date(r.last_seen_at).getTime();
        if (r.severity === 'FATAL' && ts >= dayAgo) fatal24h++;
        if (ts >= weekAgo) affectedInstalls7d = Math.max(affectedInstalls7d, r.affected_installs || 0);
        catCounts[r.category] = (catCounts[r.category] || 0) + 1;
      }
      const topCategory =
        Object.entries(catCounts).sort((a, b) => b[1] - a[1])[0]?.[0] || 'NONE';

      res.status(200).json({
        issues,
        summary: { openCount, fatal24h, affectedInstalls7d, topCategory, statusCounts },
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

    if (req.method === 'POST') {
      const body = await readJsonBody(req);
      const action = String(body.action || '').trim().toLowerCase();
      if (action === 'bulk_status') {
        const st = String(body.status || '').trim().toLowerCase();
        if (!ALLOWED_STATUSES.has(st)) {
          res.status(400).json({ error: 'Invalid status' });
          return;
        }
        const fps = Array.isArray(body.fingerprints)
          ? [...new Set(body.fingerprints.map((x) => String(x || '').trim().toLowerCase()).filter((f) => /^[0-9a-f]{8,64}$/.test(f)))].slice(0, 200)
          : [];
        if (!fps.length) {
          res.status(400).json({ error: 'fingerprints array is required' });
          return;
        }
        const inList = fps.map((f) => `"${f.replace(/"/g, '')}"`).join(',');
        const resp = await supaFetch(
          `/rest/v1/diagnostic_issues?fingerprint=in.(${encodeURIComponent(inList)})`,
          {
            method: 'PATCH',
            headers: { Prefer: 'return=minimal' },
            body: JSON.stringify({ status: st }),
          },
        );
        if (!resp.ok) {
          res.status(502).json({ error: 'Bulk update failed' });
          return;
        }
        await writeAdminAuditLog({
          supaFetch,
          action: 'issue.bulk_status',
          details: { count: fps.length, status: st },
          req,
        });
        res.status(200).json({ ok: true, count: fps.length, status: st });
        return;
      }
      res.status(400).json({ error: 'Unsupported action' });
      return;
    }

    if (req.method === 'DELETE') {
      const fp = String(query.fingerprint || '').trim();
      if (fp) {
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
        res.status(200).json({ ok: true, count: 1 });
        return;
      }

      // Bulk delete or scoped clear (never deletes diagnostic_daily_installs)
      const body = await readJsonBody(req).catch(() => ({}));
      const scope = String(body.scope || query.scope || '').trim().toLowerCase();
      if (scope === 'fixed' || scope === 'ignored' || scope === 'all') {
        if (scope === 'all' && String(body.confirm || '').trim() !== 'DELETE') {
          res.status(400).json({ error: 'Type DELETE to confirm clearing all logs' });
          return;
        }
        const filterPath =
          scope === 'all'
            ? '/rest/v1/diagnostic_issues?fingerprint=not.is.null'
            : `/rest/v1/diagnostic_issues?status=eq.${encodeURIComponent(scope)}`;
        const resp = await supaFetch(filterPath, {
          method: 'DELETE',
          headers: { Prefer: 'return=representation' },
        });
        if (!resp.ok) {
          res.status(502).json({ error: 'Clear logs failed' });
          return;
        }
        const deleted = await resp.json().catch(() => []);
        const count = Array.isArray(deleted) ? deleted.length : 0;
        await writeAdminAuditLog({
          supaFetch,
          action: scope === 'all' ? 'issue.clear_all' : `issue.clear_${scope}`,
          details: { count, scope },
          req,
        });
        res.status(200).json({ ok: true, count, scope });
        return;
      }

      const fps = Array.isArray(body.fingerprints)
        ? [...new Set(body.fingerprints.map((x) => String(x || '').trim().toLowerCase()).filter((f) => /^[0-9a-f]{8,64}$/.test(f)))].slice(0, 200)
        : [];
      if (!fps.length) {
        res.status(400).json({ error: 'fingerprint, fingerprints, or scope is required' });
        return;
      }
      const inList = fps.map((f) => `"${f.replace(/"/g, '')}"`).join(',');
      const resp = await supaFetch(
        `/rest/v1/diagnostic_issues?fingerprint=in.(${encodeURIComponent(inList)})`,
        { method: 'DELETE', headers: { Prefer: 'return=minimal' } },
      );
      if (!resp.ok) {
        res.status(502).json({ error: 'Bulk delete failed' });
        return;
      }
      await writeAdminAuditLog({
        supaFetch,
        action: 'issue.bulk_delete',
        details: { count: fps.length },
        req,
      });
      res.status(200).json({ ok: true, count: fps.length });
      return;
    }

    res.status(405).json({ error: 'Method not allowed' });
  } catch (err) {
    if (err && err.message === 'PAYLOAD_TOO_LARGE') {
      res.status(413).json({ error: 'Payload too large' });
      return;
    }
    res.status(504).json({ error: 'Admin query failed' });
  }
};
