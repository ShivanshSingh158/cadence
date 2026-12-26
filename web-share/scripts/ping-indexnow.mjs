import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const HOST = 'cadenceplay.vercel.app';
const KEY = '3943839cd080b754974fefb3519af86b';
const KEY_LOCATION = `https://${HOST}/${KEY}.txt`;
const isDryRun = process.argv.includes('--dry-run');

// Verify local key file matches before pinging
const keyFile = path.join(root, 'public', `${KEY}.txt`);
if (!fs.existsSync(keyFile)) {
  throw new Error(`Missing IndexNow key file: ${keyFile}`);
}
const diskKey = fs.readFileSync(keyFile, 'utf8').trim();
if (diskKey !== KEY) {
  throw new Error(`IndexNow key mismatch in ${keyFile}`);
}

// Parse URLs from public/sitemap.xml
const sitemapXml = fs.readFileSync(path.join(root, 'public', 'sitemap.xml'), 'utf8');
const urlList = [...sitemapXml.matchAll(/<loc>(https:\/\/[^<]+)<\/loc>/g)].map((m) => m[1].trim());
if (urlList.length === 0) {
  throw new Error('No <loc> URLs found in public/sitemap.xml');
}

const payload = {
  host: HOST,
  key: KEY,
  keyLocation: KEY_LOCATION,
  urlList,
};

if (isDryRun) {
  console.log('INDEXNOW_DRY_RUN_OK', JSON.stringify(payload));
  process.exit(0);
}

const resp = await fetch('https://api.indexnow.org/indexnow', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json; charset=utf-8' },
  body: JSON.stringify(payload),
});

if (!resp.ok && resp.status !== 202) {
  const txt = await resp.text().catch(() => '');
  throw new Error(`IndexNow ping failed: HTTP ${resp.status} ${txt}`);
}

console.log(`INDEXNOW_PING_OK status=${resp.status} urls=${urlList.length}`);
