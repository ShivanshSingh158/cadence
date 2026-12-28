const crypto = require('crypto');

const ALLOWED_KINDS = new Set([
  'CRASH',
  'ANR',
  'NATIVE_CRASH',
  'OS_KILL',
  'NON_FATAL',
  'SILENT_ANOMALY',
  'PLAYBACK_ERROR',
  'UPDATE_ERROR',
  'BACKUP_ERROR',
  'DOWNLOAD_ERROR',
  'USER_REPORT',
]);

const ALLOWED_SEVERITIES = new Set(['FATAL', 'ERROR', 'WARN']);

const ALLOWED_CATEGORIES = new Set([
  'NETWORK',
  'TIMEOUT',
  'AUTH',
  'HTTP_4XX',
  'HTTP_5XX',
  'SCHEMA_DRIFT',
  'STORAGE',
  'INTEGRITY',
  'OS_LIFECYCLE',
  'CRASH',
  'OTHER',
]);

const ALLOWED_STATUSES = new Set(['open', 'investigating', 'fixed', 'ignored']);

const SENSITIVE_KV_RE =
  /\b(cookie|set-cookie|sp_dc|sp_key|sapisid|hsid|ssid|login_info|potoken|visitordata|datasyncid|lastfmsession|listenbrainz|discord_token|discord|api_key|apikey|x-api-key|x-tidal-token|x-goog-visitor-id|access_token|refresh_token|sessiontoken|password|client_secret|proxyauth|openrouter|deepl|auth|token|key)\s*[:=]\s*(?!\[REDACTED\])"?([^\s,;\]"&'}]+)"?/gi;
const AUTH_HEADER_RE =
  /\b(authorization|proxy-authorization)\s*[:=]\s*(?!\[REDACTED\])(?:(?:bearer|basic|token|deepl-auth-key|digest)\s+)?[^\s,;\]"&']+/gi;
const BEARER_RE = /\bbearer\s+(?!\[REDACTED\])[a-z0-9._~+/=-]{12,}/gi;
const URL_RE = /https?:\/\/[^\s\]"')>]+/gi;
const SENSITIVE_URL_RE =
  /(?:googlevideo\.com|[?&](?:sig|lsig|signature|pot|token|access_token|api_key|apikey|key|password|totp|sp_dc|x-amz-signature|x-amz-credential)=)/i;
const EMAIL_RE = /[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}/g;
const EXT_STORAGE_RE = /\/storage\/emulated\/\d+\/[^\s,;\]"')]+/g;
const PRIVATE_IP_RE =
  /\b(?:10\.\d{1,3}\.\d{1,3}\.\d{1,3}|127\.\d{1,3}\.\d{1,3}\.\d{1,3}|192\.168\.\d{1,3}\.\d{1,3}|172\.(?:1[6-9]|2\d|3[01])\.\d{1,3}\.\d{1,3})\b/g;

function redactUrl(raw) {
  if (/\?\[REDACTED\]?$/.test(raw)) {
    return raw;
  }
  try {
    const u = new URL(raw);
    const host = /^(localhost|127\.|10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/i.test(u.hostname)
      ? '[REDACTED_HOST]'
      : u.hostname;
    const query = u.search ? '?[REDACTED]' : '';
    return `${u.protocol}//${host}${u.pathname.slice(0, 96)}${query}`;
  } catch {
    return '[REDACTED_URL]';
  }
}

function redactString(input) {
  if (typeof input !== 'string' || input.length === 0) return input;
  let out = input.replace(URL_RE, (m) => (SENSITIVE_URL_RE.test(m) ? redactUrl(m) : m));
  out = out.replace(AUTH_HEADER_RE, (_, k) => `${k}=[REDACTED]`);
  out = out.replace(BEARER_RE, 'Bearer [REDACTED]');
  out = out.replace(SENSITIVE_KV_RE, (_, k) => `${k}=[REDACTED]`);
  out = out.replace(EMAIL_RE, '[REDACTED_EMAIL]');
  out = out.replace(EXT_STORAGE_RE, '[EXT_STORAGE]');
  out = out.replace(PRIVATE_IP_RE, '[REDACTED_IP]');
  return out;
}

function redactObject(value, depth = 0) {
  if (depth > 6) return null;
  if (typeof value === 'string') return redactString(value);
  if (typeof value === 'number' || typeof value === 'boolean' || value === null) return value;
  if (Array.isArray(value)) return value.slice(0, 80).map((item) => redactObject(item, depth + 1));
  if (typeof value === 'object') {
    const out = {};
    for (const [k, v] of Object.entries(value)) {
      if (k === 'installId') continue; // Never persist raw installId
      out[k.slice(0, 48)] = redactObject(v, depth + 1);
    }
    return out;
  }
  return String(value).slice(0, 200);
}

function clipStr(v, maxLen, fallback = '') {
  if (typeof v !== 'string') return fallback;
  return redactString(v.trim()).slice(0, maxLen);
}

function sha256Short(value, len = 16) {
  return crypto.createHash('sha256').update(String(value)).digest('hex').slice(0, len);
}

function safeEqualToken(provided, expected) {
  if (!provided || !expected || typeof provided !== 'string' || typeof expected !== 'string') {
    return false;
  }
  const a = Buffer.from(provided, 'utf8');
  const b = Buffer.from(expected, 'utf8');
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

function validateAndSanitizeReport(raw, salt = 'cadence-diag-v1') {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    return { error: 'Body must be a JSON object' };
  }
  const kind = String(raw.kind || '').toUpperCase().trim();
  const severity = String(raw.severity || '').toUpperCase().trim();
  const category = String(raw.category || '').toUpperCase().trim();
  if (!ALLOWED_KINDS.has(kind)) return { error: 'Invalid kind' };
  if (!ALLOWED_SEVERITIES.has(severity)) return { error: 'Invalid severity' };
  if (!ALLOWED_CATEGORIES.has(category)) return { error: 'Invalid category' };

  const fingerprintRaw = String(raw.fingerprint || '').trim().toLowerCase();
  const fingerprint = /^[0-9a-f]{8,64}$/.test(fingerprintRaw)
    ? fingerprintRaw
    : sha256Short(`${category}|${raw.title || kind}`, 16);

  const app = raw.app && typeof raw.app === 'object' ? raw.app : {};
  const device = raw.device && typeof raw.device === 'object' ? raw.device : {};
  const network = raw.network && typeof raw.network === 'object' ? raw.network : {};
  const playback = raw.playback && typeof raw.playback === 'object' ? raw.playback : {};
  const err = raw.error && typeof raw.error === 'object' ? raw.error : {};

  const versionName = clipStr(app.versionName, 32, '0.0.0');
  const versionCode = Number.isInteger(app.versionCode) && app.versionCode > 0 ? app.versionCode : 1;
  const installHash = sha256Short(`${salt}:${String(raw.installId || 'anon')}`, 24);
  const title = clipStr(raw.title, 120, `${kind} (${category})`);
  const userNote = raw.userNote ? clipStr(raw.userNote, 280, '') : '';

  const exitInfoRaw = raw.exitInfo && typeof raw.exitInfo === 'object' ? raw.exitInfo : null;
  const traceRaw = playback.streamTrace && typeof playback.streamTrace === 'object' ? playback.streamTrace : null;
  const cooldownsRaw = playback.cooldowns && typeof playback.cooldowns === 'object' ? playback.cooldowns : null;

  const sanitizedPayload = redactObject({
    schemaVersion: Number.isInteger(raw.schemaVersion) ? raw.schemaVersion : 2,
    fingerprintVersion: Number.isInteger(raw.fingerprintVersion) ? raw.fingerprintVersion : 1,
    ...(Number.isInteger(raw.suppressedCount) && raw.suppressedCount > 0
      ? { suppressedCount: Math.min(raw.suppressedCount, 9999) }
      : {}),
    timestamp: clipStr(raw.timestamp, 40, new Date().toISOString()),
    kind,
    severity,
    category,
    title,
    app: {
      versionName,
      versionCode,
      arch: clipStr(app.arch, 24, ''),
      flavor: clipStr(app.flavor, 16, ''),
      buildType: clipStr(app.buildType, 16, ''),
      package: clipStr(app.package, 64, ''),
    },
    device: {
      manufacturer: clipStr(device.manufacturer, 40, ''),
      model: clipStr(device.model, 60, ''),
      androidRelease: clipStr(device.androidRelease, 24, ''),
      sdkInt: Number.isInteger(device.sdkInt) ? device.sdkInt : null,
      usedHeapMb: Number.isFinite(device.usedHeapMb) ? Math.round(device.usedHeapMb) : null,
      maxRamMb: Number.isFinite(device.maxRamMb) ? Math.round(device.maxRamMb) : null,
      freeRamMb: Number.isFinite(device.freeRamMb) ? Math.round(device.freeRamMb) : null,
      freeDiskMb: Number.isFinite(device.freeDiskMb) ? Math.round(device.freeDiskMb) : null,
    },
    network: {
      transport: clipStr(network.transport, 24, 'NONE'),
      underlying: clipStr(network.underlying, 24, ''),
      validated: Boolean(network.validated),
      ipVersion: clipStr(network.ipVersion, 16, 'AUTO'),
      proxyEnabled: Boolean(network.proxyEnabled),
      offlineMode: Boolean(network.offlineMode),
      dataSaver: Boolean(network.dataSaver),
      lastHttpStatus: Number.isInteger(network.lastHttpStatus) ? network.lastHttpStatus : 0,
      lastProbeHost: clipStr(network.lastProbeHost, 80, ''),
    },
    playback: {
      ytSignedIn: Boolean(playback.ytSignedIn),
      ytPremium: clipStr(playback.ytPremium, 16, 'UNKNOWN'),
      engine: clipStr(playback.engine, 32, 'unknown'),
      lastCipherHash: clipStr(playback.lastCipherHash, 32, 'none'),
      ...(cooldownsRaw
        ? {
            cooldowns: {
              saavnSec: Math.max(0, Number(cooldownsRaw.saavnSec) || 0),
              pipedSec: Math.max(0, Number(cooldownsRaw.pipedSec) || 0),
              quickJsSec: Math.max(0, Number(cooldownsRaw.quickJsSec) || 0),
              addonRlSec: Math.max(0, Number(cooldownsRaw.addonRlSec) || 0),
              addonStallSec: Math.max(0, Number(cooldownsRaw.addonStallSec) || 0),
            },
          }
        : {}),
      ...(traceRaw
        ? {
            streamTrace: {
              activeSource: clipStr(traceRaw.activeSource, 48, 'idle'),
              mimeType: clipStr(traceRaw.mimeType, 48, ''),
              bitrate: Math.max(0, Math.round(Number(traceRaw.bitrate) || 0)),
              itag: Math.max(0, Math.round(Number(traceRaw.itag) || 0)),
              cacheState: clipStr(traceRaw.cacheState, 32, 'UNKNOWN'),
              elapsedMs: Math.max(0, Math.round(Number(traceRaw.elapsedMs) || 0)),
              loudnessDb: Number.isFinite(traceRaw.loudnessDb) ? Number(traceRaw.loudnessDb) : null,
              failedQjsHash: clipStr(traceRaw.failedQjsHash, 32, 'none'),
              fallbackChain: Array.isArray(traceRaw.fallbackChain)
                ? traceRaw.fallbackChain.slice(0, 8).map((s) => clipStr(String(s), 80, ''))
                : [],
            },
          }
        : {}),
    },
    ...(exitInfoRaw
      ? {
          exitInfo: {
            reason: clipStr(exitInfoRaw.reason, 40, 'UNKNOWN'),
            importance: Number.isInteger(exitInfoRaw.importance) ? exitInfoRaw.importance : null,
            pssMb: Number.isFinite(exitInfoRaw.pssMb) ? Math.round(exitInfoRaw.pssMb) : null,
            rssMb: Number.isFinite(exitInfoRaw.rssMb) ? Math.round(exitInfoRaw.rssMb) : null,
            description: clipStr(exitInfoRaw.description, 200, ''),
            processName: clipStr(exitInfoRaw.processName, 64, ''),
            traceSnippet: clipStr(exitInfoRaw.traceSnippet, 3500, ''),
          },
        }
      : {}),
    error: {
      class: clipStr(err.class, 80, kind),
      message: clipStr(err.message, 240, ''),
      causeChain: Array.isArray(err.causeChain)
        ? err.causeChain.slice(0, 6).map((c) => clipStr(String(c), 180, ''))
        : [],
      topFrames: Array.isArray(err.topFrames)
        ? err.topFrames.slice(0, 25).map((f) => clipStr(String(f), 160, ''))
        : [],
    },
    breadcrumbs: Array.isArray(raw.breadcrumbs) ? raw.breadcrumbs.slice(-50) : [],
    ...(userNote ? { userNote } : {}),
  });

  const reportId = crypto.randomBytes(4).toString('hex');
  return {
    reportId,
    fingerprint,
    installHash,
    kind,
    severity,
    category,
    title,
    versionName,
    versionCode,
    abi: sanitizedPayload.app.arch,
    buildType: sanitizedPayload.app.buildType,
    manufacturer: sanitizedPayload.device.manufacturer,
    model: sanitizedPayload.device.model,
    sdkInt: sanitizedPayload.device.sdkInt,
    networkTransport: sanitizedPayload.network.transport,
    networkValidated: sanitizedPayload.network.validated,
    userNote: userNote || null,
    payloadJson: sanitizedPayload,
  };
}

const SPIKE_MILESTONES = new Set([10, 50, 200]);

function shouldSendAlert({ isNew, reopened, occurrenceCount, lastAlertedAt }) {
  if (isNew || reopened) return true;
  if (!SPIKE_MILESTONES.has(occurrenceCount)) return false;
  if (!lastAlertedAt) return true;
  const elapsedMs = Date.now() - new Date(lastAlertedAt).getTime();
  return elapsedMs > 6 * 3600 * 1000;
}

async function sendAlertNotification(sanitized, meta) {
  const discordUrl = process.env.ALERT_DISCORD_WEBHOOK_URL || '';
  const tgToken = process.env.ALERT_TELEGRAM_BOT_TOKEN || '';
  const tgChat = process.env.ALERT_TELEGRAM_CHAT_ID || '';
  if (!discordUrl && !(tgToken && tgChat)) return false;

  const badge = meta.reopened ? 'REGRESSED' : meta.isNew ? 'NEW' : `SPIKE (${meta.occurrenceCount}x)`;
  const text = [
    `[${badge}] [${sanitized.severity}] ${sanitized.title}`,
    `ID: #${sanitized.reportId} | v${sanitized.versionName} (${sanitized.versionCode}) ${sanitized.abi || ''}`.trim(),
    `Device: ${sanitized.manufacturer} ${sanitized.model} (SDK ${sanitized.sdkInt ?? '?'}) | Net: ${sanitized.networkTransport} (valid=${sanitized.networkValidated})`,
    sanitized.userNote ? `Note: ${sanitized.userNote}` : '',
    sanitized.payloadJson.error?.message ? `Error: ${sanitized.payloadJson.error.message.slice(0, 180)}` : '',
  ]
    .filter(Boolean)
    .join('\n');

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 2800);
  try {
    if (discordUrl) {
      await fetch(discordUrl, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          content: text.slice(0, 1900),
        }),
        signal: controller.signal,
      });
    }
    if (tgToken && tgChat) {
      await fetch(`https://api.telegram.org/bot${tgToken}/sendMessage`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          chat_id: tgChat,
          text: text.slice(0, 3900),
          disable_web_page_preview: true,
        }),
        signal: controller.signal,
      });
    }
    return true;
  } catch {
    return false;
  } finally {
    clearTimeout(timer);
  }
}

module.exports = {
  ALLOWED_KINDS,
  ALLOWED_SEVERITIES,
  ALLOWED_CATEGORIES,
  ALLOWED_STATUSES,
  redactString,
  redactObject,
  sha256Short,
  safeEqualToken,
  validateAndSanitizeReport,
  shouldSendAlert,
  sendAlertNotification,
};
