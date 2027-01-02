import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';

const require = createRequire(import.meta.url);
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');

// 1. Validate core JSON files
const jsonFiles = [
  'vercel.json',
  'config/remote_v1.json',
  '.well-known/assetlinks.json',
  'updates/latest.json',
];
for (const rel of jsonFiles) {
  const full = path.join(root, rel);
  const parsed = JSON.parse(fs.readFileSync(full, 'utf8'));
  assert.ok(parsed && typeof parsed === 'object', `${rel} must parse to JSON object/array`);
}

// 2. Helper mock response
function createMockRes() {
  return {
    statusCode: 0,
    headers: {},
    body: undefined,
    setHeader(k, v) {
      this.headers[k] = v;
    },
    status(code) {
      this.statusCode = code;
      return this;
    },
    send(payload) {
      this.body = payload;
      return this;
    },
    json(payload) {
      this.body = payload;
      return this;
    },
    end() {
      return this;
    },
    redirect(code, url) {
      this.statusCode = code;
      this.body = url;
      return this;
    },
  };
}

// 3. Test api/config.js returns FULL remote_v1.json (not fallback stub)
const configHandler = require(path.join(root, 'api/config.js'));
const cfgRes = createMockRes();
configHandler({ method: 'GET' }, cfgRes);
assert.equal(cfgRes.statusCode, 200, 'api/config.js must return 200');
for (const key of ['configVersion', 'banner', 'podcasts', 'features', 'lyrics', 'network', 'theme', 'links']) {
  assert.ok(key in cfgRes.body, `api/config.js missing key: ${key}`);
}
assert.equal(cfgRes.body.theme.studioBackgroundHex, '#09080e', 'remote theme should be obsidian');

// 4. Test api/version.js invariants
const versionHandler = require(path.join(root, 'api/version.js'));
const verRes = createMockRes();
versionHandler({ method: 'GET' }, verRes);
assert.equal(verRes.statusCode, 200, 'api/version.js must return 200');
assert.match(verRes.body.latestVersionName, /^\d+\.\d+\.\d+$/, 'latestVersionName must be SemVer');
assert.ok(Number.isInteger(verRes.body.latestVersionCode) && verRes.body.latestVersionCode > 0);
if (verRes.body.forceUpdate) {
  assert.match(verRes.body.apkUrl, /^https:\/\//, 'forceUpdate requires valid https apkUrl');
}

// 5. Test api/share.js routing + XSS guard
const shareHandler = require(path.join(root, 'api/share.js'));
const shareRes = createMockRes();
await shareHandler(
  {
    url: '/e/smoke1234?ti=Smoke+Test&c=Host&img=javascript:alert(1)',
    headers: { host: 'cadenceplay.vercel.app', 'x-forwarded-proto': 'https' },
  },
  shareRes
);
assert.equal(shareRes.statusCode, 200, 'api/share.js must return 200');
assert.ok(shareRes.body.includes('package=com.oshostream.music'), 'must route to com.oshostream.music');
assert.ok(!shareRes.body.includes('com.oshostream.app'), 'must not route to legacy com.oshostream.app');
assert.ok(!shareRes.body.includes('oshostream://'), 'must not emit dead custom scheme');
assert.ok(shareRes.body.includes('S.browser_fallback_url='), 'must include browser fallback URL');
assert.ok(!shareRes.body.includes('javascript:alert(1)'), 'must reject javascript: image URLs');
assert.ok(!/javascript/i.test(shareRes.body), 'must strip javascript: scheme from intent:// deep link too');

// 6. Test api/shorten.js guards (405, 400, 413)
const shortenHandler = require(path.join(root, 'api/shorten.js'));
const getRes = createMockRes();
await shortenHandler({ method: 'GET', headers: {} }, getRes);
assert.equal(getRes.statusCode, 405, 'api/shorten.js must reject GET with 405');

const badRes = createMockRes();
await shortenHandler({ method: 'POST', headers: { 'x-forwarded-for': '127.0.0.1' }, body: { kind: 'bad', slug: '' } }, badRes);
assert.equal(badRes.statusCode, 400, 'api/shorten.js must reject invalid kind/slug with 400');

const bigChunk = Buffer.alloc(20 * 1024, 'a');
const bigReq = {
  method: 'POST',
  headers: { 'x-forwarded-for': '127.0.0.2' },
  async *[Symbol.asyncIterator]() {
    yield bigChunk;
  },
};
const bigRes = createMockRes();
await shortenHandler(bigReq, bigRes);
assert.equal(bigRes.statusCode, 413, 'api/shorten.js must reject oversized body with 413');

// 7. Test api/download.js direct redirect
const downloadHandler = require(path.join(root, 'api/download.js'));
const dlRes = createMockRes();
downloadHandler({ query: { direct: '1' } }, dlRes);
assert.equal(dlRes.statusCode, 302, 'api/download.js?direct=1 must redirect 302');
assert.match(dlRes.body, /^https:\/\//, 'redirect target must be https');

// 8. Test diagnostics common redactor + schema validator + alert throttling
const diagCommon = require(path.join(root, 'api/_diagnostics_common.js'));
const dirty =
  'Cookie: sp_dc=SUPERSECRET; Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.abc.def ' +
  'email=alice@example.com path=/storage/emulated/0/Music/private.mp3 ' +
  'https://rr1---sn.googlevideo.com/videoplayback?sig=TOPSECRET&pot=PASS123';
const cleaned = diagCommon.redactString(dirty);
const doubleCleaned = diagCommon.redactString(cleaned);
for (const secret of ['SUPERSECRET', 'eyJhbGciOi', 'alice@example.com', 'private.mp3', 'TOPSECRET', 'PASS123']) {
  assert.ok(!cleaned.includes(secret), `SecretRedactor leaked: ${secret} in ${cleaned}`);
}
assert.ok(cleaned.includes('googlevideo.com'), 'Must preserve failing host name');
assert.ok(!doubleCleaned.includes('?[REDACTED]]'), `Double redaction must not duplicate closing bracket: ${doubleCleaned}`);

const invalidRep = diagCommon.validateAndSanitizeReport({ kind: 'BAD', severity: 'FATAL', category: 'CRASH' });
assert.ok(invalidRep.error, 'Invalid kind must be rejected');
const validRep = diagCommon.validateAndSanitizeReport({
  installId: 'raw-uuid-1234',
  fingerprint: 'abcdef0123456789',
  kind: 'PLAYBACK_ERROR',
  severity: 'ERROR',
  category: 'HTTP_4XX',
  title: 'HTTP 403 music.youtube.com',
  app: { versionName: '1.4.31', versionCode: 192, arch: 'arm64-v8a' },
  device: { manufacturer: 'OnePlus', model: 'CPH2449', sdkInt: 35, freeRamMb: 1200, freeDiskMb: 4000 },
  network: { transport: 'CELLULAR', validated: true, ipVersion: 'AUTO' },
  error: { class: 'IOException', message: 'Authorization: Bearer secret_token_123456789' },
});
assert.ok(!validRep.error, 'Valid report should pass validation');
assert.ok(!JSON.stringify(validRep.payloadJson).includes('raw-uuid-1234'), 'Raw installId must never be stored');
assert.ok(!JSON.stringify(validRep.payloadJson).includes('secret_token_123456789'), 'Bearer token must be stripped');
assert.equal(diagCommon.shouldSendAlert({ isNew: true, reopened: false, occurrenceCount: 1, lastAlertedAt: null }), true);
assert.equal(diagCommon.shouldSendAlert({ isNew: false, reopened: false, occurrenceCount: 2, lastAlertedAt: null }), false);
assert.equal(diagCommon.shouldSendAlert({ isNew: false, reopened: true, occurrenceCount: 5, lastAlertedAt: null }), true);
assert.equal(diagCommon.shouldSendAlert({ isNew: false, reopened: false, occurrenceCount: 10, lastAlertedAt: null }), true);

// 9. Test api/report.js guards (405, 400, 413)
const reportHandler = require(path.join(root, 'api/report.js'));
const repGetRes = createMockRes();
await reportHandler({ method: 'GET', headers: {} }, repGetRes);
assert.equal(repGetRes.statusCode, 405, 'api/report.js must reject GET with 405');

const repBadRes = createMockRes();
await reportHandler(
  { method: 'POST', headers: { 'x-forwarded-for': '10.0.0.9' }, body: { kind: 'NOPE' } },
  repBadRes,
);
assert.equal(repBadRes.statusCode, 400, 'api/report.js must reject invalid schema with 400');

const repBigRes = createMockRes();
await reportHandler(
  {
    method: 'POST',
    headers: { 'x-forwarded-for': '10.0.0.10' },
    async *[Symbol.asyncIterator]() {
      yield Buffer.alloc(30 * 1024, 'x');
    },
  },
  repBigRes,
);
assert.equal(repBigRes.statusCode, 413, 'api/report.js must reject >24KB body with 413');

// 10. Test api/admin-reports.js auth guard
process.env.DIAGNOSTICS_ADMIN_TOKEN = 'test-admin-secret-token';
delete require.cache[require.resolve(path.join(root, 'api/admin-reports.js'))];
const adminHandler = require(path.join(root, 'api/admin-reports.js'));
const adminUnauth = createMockRes();
await adminHandler({ method: 'GET', url: '/api/admin-reports', headers: {} }, adminUnauth);
assert.equal(adminUnauth.statusCode, 401, 'api/admin-reports.js must reject missing token with 401');
const adminWrong = createMockRes();
await adminHandler(
  { method: 'GET', url: '/api/admin-reports', headers: { authorization: 'Bearer wrong' } },
  adminWrong,
);
assert.equal(adminWrong.statusCode, 401, 'api/admin-reports.js must reject wrong token with 401');

// 11. Verify SPA /admin route rewrite, noindex/no-store headers, and lazy AdminPage chunk
const vercelCfg = JSON.parse(fs.readFileSync(path.join(root, 'vercel.json'), 'utf8'));
const adminRewrite = vercelCfg.rewrites.find((r) => r.source === '/admin');
assert.ok(adminRewrite && adminRewrite.destination === '/index.html', '/admin must rewrite to /index.html');
const adminHeaders = vercelCfg.headers.find((h) => String(h.source).includes('admin'));
assert.ok(adminHeaders, 'vercel.json must keep dedicated /admin headers');
assert.ok(
  adminHeaders.headers.some((h) => h.key === 'X-Robots-Tag' && h.value.includes('noindex')),
  '/admin must send X-Robots-Tag: noindex',
);
assert.ok(
  adminHeaders.headers.some((h) => h.key === 'Cache-Control' && h.value.includes('no-store')),
  '/admin must send Cache-Control: no-store',
);
const vercelGlobalHeaders = vercelCfg.headers.find((h) => h.source === '/(.*)');
assert.ok(
  vercelGlobalHeaders?.headers?.some((h) => h.key === 'Content-Security-Policy' && h.value.includes("script-src 'self'")),
  'vercel.json must send a Content-Security-Policy header',
);
assert.ok(fs.existsSync(path.join(root, 'dist/index.html')), 'dist/index.html must exist after build');
const distAssets = fs.readdirSync(path.join(root, 'dist/assets'));
assert.ok(
  distAssets.some((f) => /^AdminPage-.*\.js$/.test(f)),
  'Vite build must emit a separate lazy AdminPage-*.js chunk',
);

// 12. Enterprise hardening regression tests (HttpOnly cookie auth, CSRF, locked CORS, fail-closed salt, SEO)
// 12a. robots.txt blocks /admin & advertises sitemap.xml
const robotsTxt = fs.readFileSync(path.join(root, 'public/robots.txt'), 'utf8');
assert.ok(robotsTxt.includes('Disallow: /admin'), 'robots.txt must disallow /admin');
assert.ok(robotsTxt.includes('Sitemap: https://cadenceplay.vercel.app/sitemap.xml'), 'robots.txt must list sitemap');

// 12b. IndexNow key file exists in both public/ and dist/
const indexNowKey = '3943839cd080b754974fefb3519af86b';
assert.ok(fs.existsSync(path.join(root, `public/${indexNowKey}.txt`)), 'IndexNow key must exist in public/');
assert.ok(fs.existsSync(path.join(root, `dist/${indexNowKey}.txt`)), 'IndexNow key must be copied to dist/');

// 12c. adminTypes.ts must NEVER store tokens in localStorage/sessionStorage
const adminTypesSrc = fs.readFileSync(path.join(root, 'src/pages/admin/adminTypes.ts'), 'utf8');
assert.ok(!adminTypesSrc.includes('setItem'), 'adminTypes.ts must never write admin tokens to Web Storage');

// 12d. api/report.js locks CORS & fails closed in production if DIAG_INSTALL_SALT unset
assert.ok(
  !repBadRes.headers['Access-Control-Allow-Origin'],
  'api/report.js must not emit Access-Control-Allow-Origin: *',
);
const prevVercelEnv = process.env.VERCEL_ENV;
const prevSalt = process.env.DIAG_INSTALL_SALT;
process.env.VERCEL_ENV = 'production';
delete process.env.DIAG_INSTALL_SALT;
const repNoSaltRes = createMockRes();
await reportHandler(
  {
    method: 'POST',
    headers: { 'x-forwarded-for': '10.0.0.11' },
    body: { kind: 'CRASH' },
  },
  repNoSaltRes,
);
assert.equal(repNoSaltRes.statusCode, 503, 'api/report.js must fail closed (503) in prod without DIAG_INSTALL_SALT');
if (prevVercelEnv === undefined) delete process.env.VERCEL_ENV; else process.env.VERCEL_ENV = prevVercelEnv;
if (prevSalt === undefined) delete process.env.DIAG_INSTALL_SALT; else process.env.DIAG_INSTALL_SALT = prevSalt;

// 12e. api/admin-auth.js issues HttpOnly SameSite=Strict cookie (never exposing raw token) + blocks cross-origin CSRF
delete require.cache[require.resolve(path.join(root, 'api/admin-auth.js'))];
const adminAuthHandler = require(path.join(root, 'api/admin-auth.js'));
const loginBadOrigin = createMockRes();
await adminAuthHandler(
  {
    method: 'POST',
    headers: { host: 'cadenceplay.vercel.app', origin: 'https://evil.example' },
    body: { token: 'test-admin-secret-token' },
  },
  loginBadOrigin,
);
assert.equal(loginBadOrigin.statusCode, 403, 'api/admin-auth.js must block cross-origin POST');

const loginOk = createMockRes();
await adminAuthHandler(
  {
    method: 'POST',
    headers: { host: 'cadenceplay.vercel.app', origin: 'https://cadenceplay.vercel.app' },
    body: { token: 'test-admin-secret-token', remember: true },
  },
  loginOk,
);
assert.equal(loginOk.statusCode, 200, 'api/admin-auth.js must sign in valid passkey');
const setCookie = String(loginOk.headers['Set-Cookie'] || '');
assert.ok(setCookie.includes('HttpOnly'), 'session cookie must be HttpOnly');
assert.ok(setCookie.includes('SameSite=Strict'), 'session cookie must be SameSite=Strict');
assert.ok(setCookie.includes('Secure'), 'session cookie must be Secure on non-localhost');
assert.ok(!setCookie.includes('test-admin-secret-token'), 'session cookie must never expose raw admin token');

const cookiePair = setCookie.split(';')[0];
const adminCookieCsrfBlock = createMockRes();
await adminHandler(
  {
    method: 'DELETE',
    url: '/api/admin-reports?fingerprint=abc',
    headers: { host: 'cadenceplay.vercel.app', origin: 'https://evil.example', cookie: cookiePair },
  },
  adminCookieCsrfBlock,
);
assert.equal(adminCookieCsrfBlock.statusCode, 403, 'api/admin-reports.js must block cross-origin cookie DELETE');

const sessionCheck = createMockRes();
await adminAuthHandler(
  {
    method: 'GET',
    headers: { host: 'cadenceplay.vercel.app', cookie: cookiePair },
  },
  sessionCheck,
);
assert.equal(sessionCheck.statusCode, 200);
assert.equal(sessionCheck.body.authenticated, true, 'GET /api/admin-auth must recognize valid signed cookie');

// 12f. Bulk endpoints enforce auth, CSRF, and typed DELETE confirmation for scope=all
const bulkNoAuth = createMockRes();
await adminHandler(
  {
    method: 'POST',
    url: '/api/admin-reports',
    headers: { host: 'cadenceplay.vercel.app' },
    body: { action: 'bulk_status', fingerprints: ['abc'], status: 'fixed' },
  },
  bulkNoAuth,
);
assert.equal(bulkNoAuth.statusCode, 401, 'POST /api/admin-reports must reject unauthenticated bulk calls with 401');

const bulkCookieCsrf = createMockRes();
await adminHandler(
  {
    method: 'POST',
    url: '/api/admin-reports',
    headers: { host: 'cadenceplay.vercel.app', origin: 'https://evil.example', cookie: cookiePair },
    body: { action: 'bulk_status', fingerprints: ['abc'], status: 'fixed' },
  },
  bulkCookieCsrf,
);
assert.equal(bulkCookieCsrf.statusCode, 403, 'POST /api/admin-reports must block cross-origin cookie calls');

// Temporarily stub DB env vars so DELETE scope=all reaches the typed confirm guard (never hits network)
const prevSupaUrl = process.env.SUPABASE_URL;
const prevSupaKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
process.env.SUPABASE_URL = 'https://stub.supabase.invalid';
process.env.SUPABASE_SERVICE_ROLE_KEY = 'stub-key';
delete require.cache[require.resolve(path.join(root, 'api/admin-reports.js'))];
const adminHandlerWithDb = require(path.join(root, 'api/admin-reports.js'));
const clearAllNoConfirm = createMockRes();
await adminHandlerWithDb(
  {
    method: 'DELETE',
    url: '/api/admin-reports',
    headers: { host: 'cadenceplay.vercel.app', origin: 'https://cadenceplay.vercel.app', cookie: cookiePair },
    body: { scope: 'all' },
  },
  clearAllNoConfirm,
);
if (prevSupaUrl === undefined) delete process.env.SUPABASE_URL; else process.env.SUPABASE_URL = prevSupaUrl;
if (prevSupaKey === undefined) delete process.env.SUPABASE_SERVICE_ROLE_KEY; else process.env.SUPABASE_SERVICE_ROLE_KEY = prevSupaKey;
assert.equal(clearAllNoConfirm.statusCode, 400, 'DELETE scope=all without confirm=DELETE must fail with 400');

// 13. Squad #12 hardening regression tests
// 13a. version.js & config.js enforce 60s edge cache and reject POST with 405
assert.ok(
  String(verRes.headers['Cache-Control']).includes('s-maxage=60'),
  'api/version.js must use 60s edge cache',
);
assert.ok(
  String(cfgRes.headers['Cache-Control']).includes('s-maxage=60'),
  'api/config.js must use 60s edge cache',
);
const verPostRes = createMockRes();
versionHandler({ method: 'POST' }, verPostRes);
assert.equal(verPostRes.statusCode, 405, 'api/version.js must reject POST with 405');
const cfgPostRes = createMockRes();
configHandler({ method: 'POST' }, cfgPostRes);
assert.equal(cfgPostRes.statusCode, 405, 'api/config.js must reject POST with 405');

// 13b. resolveSafePublicOrigin ignores spoofed X-Forwarded-Host headers
const adminAuthHelper = require(path.join(root, 'api/_admin_auth.js'));
const spoofOrigin = adminAuthHelper.resolveSafePublicOrigin({
  headers: { 'x-forwarded-host': 'evil.example', 'x-forwarded-proto': 'https' },
});
assert.equal(spoofOrigin.origin, 'https://cadenceplay.vercel.app', 'must reject spoofed x-forwarded-host');
assert.equal(
  adminAuthHelper.getAllowedOrigins({ headers: { host: 'evil.example' } }).has('https://evil.example'),
  false,
  'CSRF allowlist must never include arbitrary host header',
);

// 13c. api/og.js blocks untrusted image host SSRF/open-redirect
const ogHandler = require(path.join(root, 'api/og.js'));
const ogBadCover = createMockRes();
await ogHandler(
  {
    url: '/api/og?mode=cover&img=https://evil.example/ssrf.png',
    headers: { host: 'cadenceplay.vercel.app', 'x-forwarded-proto': 'https' },
  },
  ogBadCover,
);
assert.equal(ogBadCover.statusCode, 400, 'api/og.js mode=cover must reject untrusted host');

// 13d. api/admin-reports.js enforces 64 KB body cap
const adminBigBody = createMockRes();
await adminHandlerWithDb(
  {
    method: 'PATCH',
    url: '/api/admin-reports',
    headers: { host: 'cadenceplay.vercel.app', origin: 'https://cadenceplay.vercel.app', cookie: cookiePair },
    async *[Symbol.asyncIterator]() {
      yield Buffer.alloc(70 * 1024, 'a');
    },
  },
  adminBigBody,
);
assert.equal(adminBigBody.statusCode, 413, 'api/admin-reports.js must reject >64KB body with 413');

// 13e. discovery/latest_v2.json matches latest_v2.json.gz SHA-256
const zlib = require('node:zlib');
const cryptoMod = require('node:crypto');
const rawDisc = fs.readFileSync(path.join(root, 'discovery/latest_v2.json'));
const gzDisc = zlib.gunzipSync(fs.readFileSync(path.join(root, 'discovery/latest_v2.json.gz')));
assert.equal(
  cryptoMod.createHash('sha256').update(rawDisc).digest('hex'),
  cryptoMod.createHash('sha256').update(gzDisc).digest('hex'),
  'discovery/latest_v2.json and .gz must match byte-for-byte',
);

// 13f. diagnostics_schema.sql locks down SECURITY DEFINER purge RPC
const diagSql = fs.readFileSync(path.join(root, 'sql/diagnostics_schema.sql'), 'utf8');
assert.ok(diagSql.includes('set search_path = public'), 'purge_old_diagnostic_reports must pin search_path');
assert.ok(
  diagSql.includes('revoke execute on function public.purge_old_diagnostic_reports'),
  'purge_old_diagnostic_reports must revoke execute from public/anon/authenticated',
);

console.log('ALL_SMOKE_TESTS_PASSED');
