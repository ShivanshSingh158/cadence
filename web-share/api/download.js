const fs = require('fs');
const path = require('path');

function escapeHtml(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function readManifest() {
  const filePath = path.join(process.cwd(), 'updates', 'latest.json');
  const raw = fs.readFileSync(filePath, 'utf8');
  return JSON.parse(raw);
}

function isSafeHttpsUrl(rawUrl) {
  if (!rawUrl || typeof rawUrl !== 'string') return false;
  try {
    const parsed = new URL(rawUrl);
    return parsed.protocol === 'https:';
  } catch {
    return false;
  }
}

module.exports = (req, res) => {
  let manifest;
  try {
    manifest = readManifest();
  } catch {
    res.status(500).send('Unable to load release info');
    return;
  }

  const apkUrl = isSafeHttpsUrl(manifest.apkUrl) ? manifest.apkUrl : '';
  const direct = String((req.query && req.query.direct) || '') === '1';

  if (direct) {
    if (!apkUrl) {
      res.status(404).json({ error: 'No APK download URL configured yet.' });
      return;
    }
    res.setHeader('Cache-Control', 'no-store');
    res.redirect(302, apkUrl);
    return;
  }

  const versionName = escapeHtml(manifest.latestVersionName || '1.4.12');
  const releaseDate = escapeHtml(manifest.releaseDate || '');
  const sizeMb = escapeHtml(manifest.sizeMb || '');
  const isForced = Boolean(manifest.forceUpdate);
  const heading = isForced
    ? escapeHtml(manifest.title || 'Update Required')
    : 'Cadence Music';
  const message = escapeHtml(
    manifest.message || 'Clean, fast Android music streaming. Get the latest build below.'
  );
  const changelogSections = Array.isArray(manifest.changelog) ? manifest.changelog : [];

  const metaParts = [`v${versionName}`];
  if (sizeMb) metaParts.push(`${sizeMb} MB`);
  if (releaseDate) metaParts.push(releaseDate);

  const changelogHtml = changelogSections.length
    ? `<div class="changelog">
        ${changelogSections
          .map((section) => {
            const sTitle = escapeHtml(section.title || "What's new");
            const items = Array.isArray(section.items) ? section.items : [];
            return `
              <div class="section">
                <div class="section-title">${sTitle}</div>
                <ul>
                  ${items.map((item) => `<li>${escapeHtml(item)}</li>`).join('')}
                </ul>
              </div>`;
          })
          .join('')}
      </div>`
    : '';

  const primaryCtaHtml = apkUrl
    ? `<a class="btn-primary" href="/download?direct=1">
         <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
           <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
           <polyline points="7 10 12 15 17 10"/>
           <line x1="12" y1="15" x2="12" y2="3"/>
         </svg>
         Download APK
       </a>`
    : `<div class="btn-primary disabled">Latest APK coming soon</div>`;

  const statusPill = isForced
    ? `<span class="pill-required">Required</span>`
    : `<span class="pill-latest">Latest</span>`;

  const html = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover" />
  <meta name="theme-color" content="#0A0A0C" />
  <title>Cadence Music — Download v${versionName}</title>
  <meta name="description" content="Download Cadence Music v${versionName} for Android." />
  <meta property="og:site_name" content="Cadence Music" />
  <meta property="og:title" content="Cadence Music v${versionName}" />
  <meta property="og:description" content="Download the latest Android release directly." />
  <style>
    :root {
      color-scheme: dark;
      --bg: #0a0a0c;
      --card: #121517;
      --surface: #181c1f;
      --border: rgba(255, 255, 255, 0.08);
      --text: #f3f7f8;
      --muted: #94a0a6;
      --teal: #5eead4;
      --teal-soft: rgba(94, 234, 212, 0.14);
      --positive: #74d6a6;
      --warn: #ffb74d;
    }
    * { box-sizing: border-box; margin: 0; padding: 0; }
    html, body {
      min-height: 100%;
      background:
        radial-gradient(ellipse 70% 45% at 50% -10%, rgba(94, 234, 212, 0.16), transparent 60%),
        var(--bg);
      color: var(--text);
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Inter, Roboto, sans-serif;
      -webkit-font-smoothing: antialiased;
    }
    body {
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px 16px;
    }
    .wrap {
      width: 100%;
      max-width: 400px;
      animation: enter 420ms cubic-bezier(0.2, 0, 0, 1) both;
    }
    @keyframes enter {
      from { opacity: 0; transform: translateY(10px) scale(0.985); }
      to { opacity: 1; transform: translateY(0) scale(1); }
    }
    .card {
      background: var(--card);
      border: 1px solid var(--border);
      border-radius: 26px;
      padding: 24px 22px 22px;
      box-shadow: 0 28px 70px rgba(0, 0, 0, 0.55);
    }
    .topbar {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 22px;
    }
    .brand {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      font-size: 12px;
      font-weight: 800;
      letter-spacing: 1.4px;
      color: var(--teal);
    }
    .pill-latest, .pill-required {
      font-size: 11px;
      font-weight: 700;
      letter-spacing: 0.3px;
      padding: 4px 10px;
      border-radius: 999px;
    }
    .pill-latest {
      color: var(--positive);
      background: rgba(116, 214, 166, 0.14);
    }
    .pill-required {
      color: var(--warn);
      background: rgba(255, 183, 77, 0.14);
    }
    .hero {
      text-align: center;
      margin-bottom: 20px;
    }
    .logo-wrap {
      position: relative;
      width: 68px;
      height: 68px;
      margin: 0 auto 16px;
      display: grid;
      place-items: center;
    }
    .logo-halo {
      position: absolute;
      inset: -6px;
      border-radius: 26px;
      background: var(--teal-soft);
      filter: blur(12px);
      opacity: 0.7;
    }
    .logo {
      position: relative;
      width: 64px;
      height: 64px;
      border-radius: 20px;
      background: var(--surface);
      border: 1px solid var(--border);
      display: grid;
      place-items: center;
    }
    h1 {
      font-size: 24px;
      font-weight: 700;
      letter-spacing: -0.025em;
      color: #ffffff;
      margin-bottom: 8px;
    }
    .meta {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      font-size: 12px;
      font-weight: 600;
      color: #c2cfd5;
      background: rgba(255, 255, 255, 0.06);
      border-radius: 999px;
      padding: 4px 12px;
      margin-bottom: 12px;
    }
    .message {
      font-size: 14px;
      line-height: 1.5;
      color: var(--muted);
    }
    .changelog {
      background: rgba(255, 255, 255, 0.03);
      border: 1px solid var(--border);
      border-radius: 16px;
      padding: 14px 16px;
      margin-bottom: 18px;
      max-height: 190px;
      overflow-y: auto;
    }
    .section + .section { margin-top: 12px; }
    .section-title {
      font-size: 12px;
      font-weight: 700;
      color: var(--text);
      margin-bottom: 7px;
      letter-spacing: 0.2px;
    }
    .changelog ul {
      list-style: none;
      display: grid;
      gap: 6px;
    }
    .changelog li {
      font-size: 13px;
      color: var(--muted);
      line-height: 1.4;
      padding-left: 13px;
      position: relative;
    }
    .changelog li::before {
      content: "";
      width: 5px;
      height: 5px;
      border-radius: 50%;
      background: var(--teal);
      position: absolute;
      left: 0;
      top: 6px;
      opacity: 0.85;
    }
    .actions {
      display: grid;
      gap: 9px;
    }
    .btn-primary, .btn-secondary {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      width: 100%;
      height: 48px;
      border-radius: 999px;
      font-size: 15px;
      font-weight: 700;
      text-decoration: none;
      transition: transform 150ms cubic-bezier(0.2, 0, 0, 1), opacity 150ms ease;
    }
    .btn-primary {
      background: #ffffff;
      color: #0a0a0c;
    }
    .btn-secondary {
      height: 44px;
      font-size: 13.5px;
      font-weight: 600;
      background: var(--surface);
      color: var(--text);
      border: 1px solid var(--border);
    }
    .btn-primary:active, .btn-secondary:active {
      transform: scale(0.97);
    }
    .btn-primary.disabled {
      background: var(--surface);
      color: var(--muted);
      border: 1px solid var(--border);
      pointer-events: none;
    }
    .foot {
      margin-top: 14px;
      text-align: center;
      font-size: 11.5px;
      color: rgba(255, 255, 255, 0.36);
    }
    .foot a {
      color: rgba(255, 255, 255, 0.52);
      text-decoration: none;
    }
    .foot a:hover { color: var(--teal); }
  </style>
</head>
<body>
  <div class="wrap">
    <main class="card">
      <div class="topbar">
        <span class="brand">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M9 18V5l12-2v13"/>
            <circle cx="6" cy="18" r="3"/>
            <circle cx="18" cy="16" r="3"/>
          </svg>
          CADENCE
        </span>
        ${statusPill}
      </div>

      <section class="hero">
        <div class="logo-wrap" aria-hidden="true">
          <div class="logo-halo"></div>
          <div class="logo">
            <svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="#ffffff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M9 18V5l12-2v13"/>
              <circle cx="6" cy="18" r="3"/>
              <circle cx="18" cy="16" r="3"/>
            </svg>
          </div>
        </div>
        <h1>${heading}</h1>
        <div class="meta">${metaParts.join(' · ')}</div>
        <p class="message">${message}</p>
      </section>

      ${changelogHtml}

      <div class="actions">
        ${primaryCtaHtml}
        <a class="btn-secondary" href="oshostream://resume">Open Cadence App</a>
      </div>
    </main>

    <p class="foot">
      Android APK · <a href="/api/version">Version JSON</a>
    </p>
  </div>
</body>
</html>`;

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.setHeader('Cache-Control', 'public, max-age=60, s-maxage=120, stale-while-revalidate=300');
  res.status(200).send(html);
};
