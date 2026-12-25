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

console.log('ALL_SMOKE_TESTS_PASSED');
