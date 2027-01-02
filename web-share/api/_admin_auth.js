const crypto = require('crypto');
const { safeEqualToken, sha256Short } = require('./_diagnostics_common');

const SESSION_COOKIE_NAME = 'cadence_admin_session';
const SHORT_TTL_SEC = 12 * 3600; // 12 hours
const REMEMBER_TTL_SEC = 30 * 24 * 3600; // 30 days

function getAllowedOrigins(req) {
  const allowed = new Set([
    'https://cadenceplay.vercel.app',
    'https://cadence-share.vercel.app',
  ]);
  if (process.env.VERCEL_ENV !== 'production') {
    allowed.add('http://localhost:5173');
    allowed.add('http://127.0.0.1:5173');
    allowed.add('http://localhost:4173');
  }
  if (process.env.VERCEL_URL) {
    allowed.add(`https://${process.env.VERCEL_URL}`);
  }
  if (process.env.VERCEL_BRANCH_URL) {
    allowed.add(`https://${process.env.VERCEL_BRANCH_URL}`);
  }
  return allowed;
}

/** Resolves a safe public origin (protocol + host) without trusting arbitrary X-Forwarded-Host headers. */
function resolveSafePublicOrigin(req) {
  const allowed = getAllowedOrigins(req);
  const rawHost = String(req?.headers?.['x-forwarded-host'] || req?.headers?.host || '')
    .split(',')[0]
    .trim()
    .toLowerCase();
  const rawProto = String(req?.headers?.['x-forwarded-proto'] || 'https')
    .split(',')[0]
    .trim()
    .toLowerCase();
  if (rawHost && (rawProto === 'https' || rawProto === 'http')) {
    const candidate = `${rawProto}://${rawHost}`;
    if (allowed.has(candidate)) {
      return { proto: rawProto, host: rawHost, origin: candidate };
    }
  }
  return { proto: 'https', host: 'cadenceplay.vercel.app', origin: 'https://cadenceplay.vercel.app' };
}

function isLocalhostRequest(req) {
  const host = String(req?.headers?.['x-forwarded-host'] || req?.headers?.host || '').toLowerCase();
  return host.startsWith('localhost') || host.startsWith('127.0.0.1');
}

function getClientIpHash(req) {
  const salt =
    process.env.DIAG_INSTALL_SALT ||
    process.env.SESSION_COOKIE_SECRET ||
    process.env.DIAGNOSTICS_ADMIN_TOKEN ||
    'local-dev';
  const ip = String(req?.headers?.['x-forwarded-for'] || req?.socket?.remoteAddress || 'unknown')
    .split(',')[0]
    .trim();
  return sha256Short(`admin_ip:${salt}:${ip}`, 20);
}

function getSigningKey(adminToken) {
  const customSecret = process.env.SESSION_COOKIE_SECRET || '';
  if (customSecret) {
    return crypto.createHash('sha256').update(`cadence-session-v1:${customSecret}:${adminToken}`).digest();
  }
  return crypto.createHash('sha256').update(`cadence-session-v1:${adminToken}`).digest();
}

function parseCookies(req) {
  const raw = String(req?.headers?.cookie || '');
  const out = {};
  if (!raw) return out;
  for (const part of raw.split(';')) {
    const idx = part.indexOf('=');
    if (idx <= 0) continue;
    const key = part.slice(0, idx).trim();
    const val = part.slice(idx + 1).trim();
    try {
      out[key] = decodeURIComponent(val);
    } catch {
      out[key] = val;
    }
  }
  return out;
}

function createSignedSessionCookieValue(adminToken, remember = false) {
  const nowSec = Math.floor(Date.now() / 1000);
  const ttlSec = remember ? REMEMBER_TTL_SEC : SHORT_TTL_SEC;
  const payload = {
    iat: nowSec,
    exp: nowSec + ttlSec,
    rem: Boolean(remember),
    jti: crypto.randomBytes(12).toString('base64url'),
  };
  const bodyB64 = Buffer.from(JSON.stringify(payload), 'utf8').toString('base64url');
  const sig = crypto
    .createHmac('sha256', getSigningKey(adminToken))
    .update(bodyB64)
    .digest('base64url');
  return {
    cookieValue: `${bodyB64}.${sig}`,
    maxAgeSec: ttlSec,
    expiresAt: payload.exp * 1000,
    remembered: Boolean(remember),
  };
}

function verifySignedSessionCookie(cookieVal, adminToken) {
  if (!cookieVal || !adminToken || typeof cookieVal !== 'string') return null;
  const dot = cookieVal.indexOf('.');
  if (dot <= 0) return null;
  const bodyB64 = cookieVal.slice(0, dot);
  const providedSig = cookieVal.slice(dot + 1);
  if (!bodyB64 || !providedSig) return null;

  const expectedSig = crypto
    .createHmac('sha256', getSigningKey(adminToken))
    .update(bodyB64)
    .digest('base64url');

  const a = Buffer.from(providedSig, 'utf8');
  const b = Buffer.from(expectedSig, 'utf8');
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) return null;

  try {
    const payload = JSON.parse(Buffer.from(bodyB64, 'base64url').toString('utf8'));
    if (!payload || typeof payload.exp !== 'number') return null;
    if (Math.floor(Date.now() / 1000) >= payload.exp) return null;
    return {
      expiresAt: payload.exp * 1000,
      remembered: Boolean(payload.rem),
    };
  } catch {
    return null;
  }
}

function formatSessionSetCookie(cookieValue, maxAgeSec, req) {
  const parts = [
    `${SESSION_COOKIE_NAME}=${encodeURIComponent(cookieValue)}`,
    'HttpOnly',
    'SameSite=Strict',
    'Path=/api',
    `Max-Age=${maxAgeSec}`,
  ];
  if (!isLocalhostRequest(req)) {
    parts.push('Secure');
  }
  return parts.join('; ');
}

function formatClearSessionCookie(req) {
  const parts = [
    `${SESSION_COOKIE_NAME}=`,
    'HttpOnly',
    'SameSite=Strict',
    'Path=/api',
    'Max-Age=0',
  ];
  if (!isLocalhostRequest(req)) {
    parts.push('Secure');
  }
  return parts.join('; ');
}

/**
 * Authenticates an admin request via:
 *  1. Signed HttpOnly `cadence_admin_session` cookie (used by browser `/admin` UI)
 *  2. Optional `Authorization: Bearer <token>` (for CLI/curl scripts when ALLOW_ADMIN_BEARER !== '0')
 */
function verifyAdminRequest(req, adminToken) {
  if (!adminToken) return { authenticated: false, method: 'none' };

  const cookies = parseCookies(req);
  const session = verifySignedSessionCookie(cookies[SESSION_COOKIE_NAME], adminToken);
  if (session) {
    return { authenticated: true, method: 'cookie', ...session };
  }

  if (process.env.ALLOW_ADMIN_BEARER !== '0') {
    const authHeader = String(req?.headers?.authorization || req?.headers?.Authorization || '');
    const bearer = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
    if (safeEqualToken(bearer, adminToken)) {
      return { authenticated: true, method: 'bearer', expiresAt: null, remembered: false };
    }
  }

  return { authenticated: false, method: 'none' };
}

/**
 * CSRF defense for cookie-authenticated state-changing endpoints (`POST`/`PATCH`/`DELETE`).
 * Requires `Origin` (or `Referer` origin) to match the allowlist when present, and rejects
 * mismatched cross-site origins immediately with HTTP 403.
 */
function verifySameOriginCsrf(req) {
  const allowed = getAllowedOrigins(req);
  const origin = String(req?.headers?.origin || '').trim();
  if (origin) {
    return allowed.has(origin);
  }
  const referer = String(req?.headers?.referer || '').trim();
  if (referer) {
    try {
      return allowed.has(new URL(referer).origin);
    } catch {
      return false;
    }
  }
  // If neither Origin nor Referer is present, allow only non-browser clients without cookies
  return !parseCookies(req)[SESSION_COOKIE_NAME];
}

/** Best-effort append-only write into `public.admin_audit_logs` (never leaks raw IP/token). */
async function writeAdminAuditLog({
  supaFetch,
  action,
  fingerprint = null,
  details = {},
  req,
}) {
  if (typeof supaFetch !== 'function') return;
  try {
    const safeUa = String(req?.headers?.['user-agent'] || '').slice(0, 180) || null;
    await supaFetch('/rest/v1/admin_audit_logs', {
      method: 'POST',
      headers: { Prefer: 'return=minimal' },
      body: JSON.stringify([
        {
          action,
          target_fingerprint: fingerprint ? String(fingerprint).slice(0, 128) : null,
          details_json: details && typeof details === 'object' ? details : {},
          actor_ip_hash: getClientIpHash(req),
          user_agent: safeUa,
        },
      ]),
    });
  } catch {
    // Audit logging must not break primary admin workflow if table isn't migrated yet
  }
}

module.exports = {
  SESSION_COOKIE_NAME,
  getAllowedOrigins,
  resolveSafePublicOrigin,
  getClientIpHash,
  createSignedSessionCookieValue,
  verifySignedSessionCookie,
  formatSessionSetCookie,
  formatClearSessionCookie,
  verifyAdminRequest,
  verifySameOriginCsrf,
  writeAdminAuditLog,
};
