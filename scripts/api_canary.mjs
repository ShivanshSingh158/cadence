import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..');
const REMOTE_CONFIG_PATH = path.join(REPO_ROOT, 'web-share', 'config', 'remote_v1.json');
const LATEST_MANIFEST_PATH = path.join(REPO_ROOT, 'web-share', 'updates', 'latest.json');
const OUTPUT_PATH = path.join(REPO_ROOT, 'web-share', 'status', 'api_status.json');
const TRANSITIONS_PATH = path.join(REPO_ROOT, 'scripts', '.api_canary_transitions.json');

const TIMEOUT_MS = 10_000;
const DEGRADED_LATENCY_MS = 3_500;
const DRY_RUN = process.argv.includes('--dry-run');

function loadRemoteConfig() {
  try {
    return JSON.parse(fs.readFileSync(REMOTE_CONFIG_PATH, 'utf8'));
  } catch {
    return {};
  }
}

function loadPreviousStatus() {
  try {
    return JSON.parse(fs.readFileSync(OUTPUT_PATH, 'utf8'));
  } catch {
    return null;
  }
}

function loadLatestManifest() {
  try {
    return JSON.parse(fs.readFileSync(LATEST_MANIFEST_PATH, 'utf8'));
  } catch {
    return {};
  }
}

function buildChecks(remoteConfig, latestManifest = {}) {
  const pipedMirrors = Array.isArray(remoteConfig?.youtube?.pipedMirrors)
    ? remoteConfig.youtube.pipedMirrors.filter((u) => typeof u === 'string' && u.startsWith('https://'))
    : [];

  const checks = [
    // Cadence own endpoints
    {
      id: 'cadence-config',
      name: 'Remote Config API',
      group: 'Cadence',
      url: 'https://cadenceplay.vercel.app/api/config',
      method: 'GET',
      validateJson: (json) => Boolean(json && typeof json.configVersion === 'number'),
    },
    {
      id: 'cadence-version',
      name: 'Version Manifest API',
      group: 'Cadence',
      url: 'https://cadenceplay.vercel.app/api/version',
      method: 'GET',
      validateJson: (json) => Boolean(json && typeof json.latestVersionCode === 'number'),
    },
    {
      id: 'cadence-share-version',
      name: 'Legacy Share Version API',
      group: 'Cadence',
      url: 'https://cadence-share.vercel.app/api/version',
      method: 'GET',
      validateJson: (json) => Boolean(json && typeof json.latestVersionCode === 'number'),
    },
    {
      id: 'cadence-assetlinks',
      name: 'Android App Links assetlinks.json',
      group: 'Cadence',
      url: 'https://cadenceplay.vercel.app/.well-known/assetlinks.json',
      method: 'GET',
      validateJson: (json) =>
        Array.isArray(json) && json.some((e) => e?.target?.package_name === 'com.oshostream.music'),
    },
    // YouTube stack
    {
      id: 'yt-cipher-config',
      name: 'YouTube Cipher Config',
      group: 'YouTube',
      url: 'https://raw.githubusercontent.com/ZemerTeam/zemer-cipher/master/library/src/main/assets/player_configs.json',
      method: 'GET',
      validateJson: (json) => Boolean(json && typeof json === 'object' && Object.keys(json).length > 0),
    },
    {
      id: 'yt-innertube-search',
      name: 'YouTube InnerTube Search',
      group: 'YouTube',
      url: 'https://music.youtube.com/youtubei/v1/search?prettyPrint=false',
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
        Origin: 'https://music.youtube.com',
      },
      body: JSON.stringify({
        context: {
          client: {
            clientName: 'WEB_REMIX',
            clientVersion: '1.20240101.01.00',
            hl: 'en',
            gl: 'US',
          },
        },
        query: 'Blinding Lights',
      }),
      validateJson: (json) => Boolean(json && (json.contents || json.responseContext)),
    },
    // Spotify stack
    {
      id: 'spotify-server-time',
      name: 'Spotify Server Time',
      group: 'Spotify',
      url: 'https://open.spotify.com/api/server-time',
      method: 'GET',
      headers: {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
      },
      validateJson: (json) => Boolean(json && typeof json.serverTime === 'number'),
    },
    {
      id: 'spotify-pathfinder',
      name: 'Spotify Pathfinder API',
      group: 'Spotify',
      url: 'https://api-partner.spotify.com/pathfinder/v2/query',
      method: 'GET',
      headers: {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
      },
      // Pathfinder requires auth; 400/401/403/405 proves the endpoint is reachable & alive.
      acceptedStatuses: [200, 400, 401, 403, 405],
    },
    // Lyrics stack
    {
      id: 'lyrics-lrclib',
      name: 'LrcLib Lyrics',
      group: 'Lyrics',
      url: 'https://lrclib.net/api/get?track_name=Blinding+Lights&artist_name=The+Weeknd',
      method: 'GET',
      headers: { 'User-Agent': 'CadenceMusicCanary/1.0 (https://cadenceplay.vercel.app)' },
      validateJson: (json) => Boolean(json && (json.syncedLyrics || json.plainLyrics)),
    },
    {
      id: 'lyrics-kugou',
      name: 'Kugou Lyrics',
      group: 'Lyrics',
      url: 'https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=Blinding+Lights',
      method: 'GET',
      validateJson: (json) => Boolean(json && (json.status === 200 || Array.isArray(json.candidates))),
    },
    {
      id: 'lyrics-betterlyrics',
      name: 'BetterLyrics API',
      group: 'Lyrics',
      url: 'https://lyrics-api.boidu.dev/getLyrics?s=Blinding+Lights&a=The+Weeknd',
      method: 'GET',
      acceptedStatuses: [200, 404],
    },
  ];

  pipedMirrors.forEach((mirror, idx) => {
    const clean = mirror.replace(/\/+$/, '');
    let host = clean;
    try {
      host = new URL(clean).hostname;
    } catch {
      // keep raw
    }
    checks.push({
      id: `piped-${idx + 1}-${host.replace(/[^a-z0-9]/gi, '-')}`,
      name: `Piped (${host})`,
      group: 'Piped',
      url: `${clean}/trending?region=IN`,
      method: 'GET',
      validateJson: (json) => Array.isArray(json) && json.length > 0,
    });
  });

  if (typeof latestManifest?.apkUrl === 'string' && latestManifest.apkUrl.startsWith('https://')) {
    checks.push({
      id: 'release-apk-head',
      name: 'Latest Release APK URL',
      group: 'Release',
      url: latestManifest.apkUrl,
      method: 'HEAD',
      redirect: 'manual',
      acceptedStatuses: [200, 301, 302, 303, 307, 308],
    });
  }
  if (Array.isArray(latestManifest?.patches) && latestManifest.patches[0]?.patchUrl?.startsWith('https://')) {
    checks.push({
      id: 'release-patch-head',
      name: 'Latest Delta Patch URL',
      group: 'Release',
      url: latestManifest.patches[0].patchUrl,
      method: 'HEAD',
      redirect: 'manual',
      acceptedStatuses: [200, 301, 302, 303, 307, 308],
    });
  }

  return checks;
}

async function runCheck(check) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
  const t0 = Date.now();
  try {
    const resp = await fetch(check.url, {
      method: check.method || 'GET',
      headers: check.headers || {},
      body: check.body,
      redirect: check.redirect || 'follow',
      signal: controller.signal,
    });
    const latencyMs = Date.now() - t0;
    const accepted = check.acceptedStatuses || [200];
    if (!accepted.includes(resp.status)) {
      return {
        status: 'down',
        httpStatus: resp.status,
        latencyMs,
        error: `Unexpected HTTP ${resp.status}`,
      };
    }
    if (check.validateJson && resp.status === 200) {
      let parsed;
      try {
        parsed = await resp.json();
      } catch {
        return {
          status: 'down',
          httpStatus: resp.status,
          latencyMs,
          error: 'Invalid JSON response',
        };
      }
      if (!check.validateJson(parsed)) {
        return {
          status: 'degraded',
          httpStatus: resp.status,
          latencyMs,
          error: 'Response schema changed or empty',
        };
      }
    }
    return {
      status: latencyMs > DEGRADED_LATENCY_MS ? 'degraded' : 'up',
      httpStatus: resp.status,
      latencyMs,
      error: latencyMs > DEGRADED_LATENCY_MS ? `Slow response (${latencyMs}ms)` : null,
    };
  } catch (err) {
    const latencyMs = Date.now() - t0;
    const isAbort = err && err.name === 'AbortError';
    return {
      status: 'down',
      httpStatus: null,
      latencyMs,
      error: isAbort ? `Timeout after ${TIMEOUT_MS}ms` : String(err?.message || err).slice(0, 140),
    };
  } finally {
    clearTimeout(timer);
  }
}

function computeOverall(services) {
  if (services.some((s) => s.status === 'down')) return 'down';
  if (services.some((s) => s.status === 'degraded')) return 'degraded';
  return 'up';
}

async function main() {
  const nowIso = new Date().toISOString();
  const remoteConfig = loadRemoteConfig();
  const latestManifest = loadLatestManifest();
  const prev = loadPreviousStatus();
  const prevById = new Map((prev?.services || []).map((s) => [s.id, s]));

  const checks = buildChecks(remoteConfig, latestManifest);
  const results = await Promise.all(
    checks.map(async (check) => {
      const prevSvc = prevById.get(check.id);
      const res = await runCheck(check);
      return {
        id: check.id,
        name: check.name,
        group: check.group,
        status: res.status,
        httpStatus: res.httpStatus,
        latencyMs: res.latencyMs,
        lastCheckedAt: nowIso,
        lastFailureAt: res.status === 'down' ? nowIso : prevSvc?.lastFailureAt || null,
        lastError: res.error || (res.status === 'down' ? prevSvc?.lastError || null : null),
      };
    }),
  );

  const transitions = [];
  for (const svc of results) {
    const prevStatus = prevById.get(svc.id)?.status;
    if (!prevStatus) continue;
    if (prevStatus !== svc.status && (svc.status === 'down' || prevStatus === 'down')) {
      transitions.push({
        id: svc.id,
        name: svc.name,
        group: svc.group,
        from: prevStatus,
        to: svc.status,
        error: svc.lastError,
        httpStatus: svc.httpStatus,
        latencyMs: svc.latencyMs,
      });
    }
  }

  const counts = {
    total: results.length,
    up: results.filter((s) => s.status === 'up').length,
    degraded: results.filter((s) => s.status === 'degraded').length,
    down: results.filter((s) => s.status === 'down').length,
  };

  const payload = {
    schemaVersion: 1,
    checkedAt: nowIso,
    intervalMinutes: 60,
    overall: computeOverall(results),
    counts,
    services: results,
  };

  if (DRY_RUN) {
    console.log(JSON.stringify(payload, null, 2));
    if (transitions.length > 0) {
      console.log('\nTransitions:', JSON.stringify(transitions, null, 2));
    }
    return;
  }

  fs.mkdirSync(path.dirname(OUTPUT_PATH), { recursive: true });
  fs.writeFileSync(OUTPUT_PATH, JSON.stringify(payload, null, 2) + '\n', 'utf8');
  fs.writeFileSync(TRANSITIONS_PATH, JSON.stringify({ checkedAt: nowIso, transitions }, null, 2) + '\n', 'utf8');

  console.log(
    `[api-canary] overall=${payload.overall} up=${counts.up} degraded=${counts.degraded} down=${counts.down} transitions=${transitions.length}`,
  );
}

main().catch((err) => {
  console.error('[api-canary] Fatal error:', err);
  process.exit(1);
});
