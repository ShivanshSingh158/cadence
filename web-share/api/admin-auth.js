const { safeEqualToken } = require('./_diagnostics_common');
const {
  createSignedSessionCookieValue,
  formatClearSessionCookie,
  formatSessionSetCookie,
  getClientIpHash,
  verifyAdminRequest,
  verifySameOriginCsrf,
  writeAdminAuditLog,
} = require('./_admin_auth');
const { checkDistributedRateLimit } = require('./_rate_limit');

const SUPABASE_URL = process.env.SUPABASE_URL || '';
const SUPABASE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY || '';
const ADMIN_TOKEN = process.env.DIAGNOSTICS_ADMIN_TOKEN || '';

async function supaFetch(path, options = {}) {
  if (!SUPABASE_URL || !SUPABASE_KEY) return null;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 3000);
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
  let total = 0;
  for await (const ch of req) {
    const buf = typeof ch === 'string' ? Buffer.from(ch) : ch;
    total += buf.length;
    if (total > 4096) throw new Error('PAYLOAD_TOO_LARGE');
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

  if (req.method === 'GET') {
    const auth = verifyAdminRequest(req, ADMIN_TOKEN);
    if (!auth.authenticated) {
      res.status(200).json({ authenticated: false });
      return;
    }
    res.status(200).json({
      authenticated: true,
      expiresAt: auth.expiresAt || null,
      remembered: Boolean(auth.remembered),
    });
    return;
  }

  if (req.method === 'POST') {
    if (!verifySameOriginCsrf(req)) {
      res.status(403).json({ error: 'Cross-origin request rejected' });
      return;
    }

    const ipHash = getClientIpHash(req);
    const allowed = await checkDistributedRateLimit({
      supabaseUrl: SUPABASE_URL,
      supabaseKey: SUPABASE_KEY,
      bucket: `admin_login:${ipHash}`,
      windowSec: 900, // 15 min window
      maxHits: 12,
    });
    if (!allowed) {
      res.setHeader('Retry-After', '900');
      res.status(429).json({ error: 'Too many sign-in attempts. Please wait 15 minutes.' });
      return;
    }

    let body;
    try {
      body = await readJsonBody(req);
    } catch {
      res.status(400).json({ error: 'Invalid request body' });
      return;
    }

    const passkey = String(body.token || '').trim();
    const remember = Boolean(body.remember);
    if (!safeEqualToken(passkey, ADMIN_TOKEN)) {
      await writeAdminAuditLog({
        supaFetch,
        action: 'admin.login_failed',
        details: { reason: 'bad_token' },
        req,
      });
      res.status(401).json({ error: "That passkey didn't match. Please double-check and try again." });
      return;
    }

    const session = createSignedSessionCookieValue(ADMIN_TOKEN, remember);
    res.setHeader('Set-Cookie', formatSessionSetCookie(session.cookieValue, session.maxAgeSec, req));
    await writeAdminAuditLog({
      supaFetch,
      action: 'admin.login',
      details: { remembered: session.remembered },
      req,
    });
    res.status(200).json({
      authenticated: true,
      expiresAt: session.expiresAt,
      remembered: session.remembered,
    });
    return;
  }

  if (req.method === 'DELETE') {
    if (!verifySameOriginCsrf(req)) {
      res.status(403).json({ error: 'Cross-origin request rejected' });
      return;
    }
    res.setHeader('Set-Cookie', formatClearSessionCookie(req));
    await writeAdminAuditLog({
      supaFetch,
      action: 'admin.logout',
      details: {},
      req,
    });
    res.status(200).json({ authenticated: false });
    return;
  }

  res.status(405).json({ error: 'Method not allowed' });
};
