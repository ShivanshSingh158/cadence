const manifest = require('../updates/latest.json');

function escapeHtml(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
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

function formatDate(raw) {
  if (!raw) return '';
  const m = String(raw).match(/^(\d{4})-(\d{2})-(\d{2})$/);
  if (!m) return escapeHtml(raw);
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const monthName = months[Number(m[2]) - 1];
  if (!monthName) return escapeHtml(raw);
  return `${Number(m[3])} ${monthName} ${m[1]}`;
}

const OPEN_APP_INTENT =
  'intent://#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;package=com.oshostream.music;end';

module.exports = (req, res) => {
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

  const versionName = escapeHtml(manifest.latestVersionName || '1.4.26');
  const versionCode = escapeHtml(manifest.latestVersionCode || '');
  const releaseDate = formatDate(manifest.releaseDate || '');
  const sizeMb = escapeHtml(manifest.sizeMb || '');
  const sha256 = escapeHtml(manifest.sha256 || '');
  const isForced = Boolean(manifest.forceUpdate);
  const heading = escapeHtml(isForced ? 'Update required' : 'Download Cadence Music');
  const subhead = escapeHtml(
    manifest.message || 'Direct signed Android release for Cadence Music. Fast, dark, and ad-free.'
  );
  const currentYear = new Date().getFullYear();

  const dotClass = isForced ? 'dot warn' : 'dot';
  const statusLabel = isForced
    ? `Update required · v${versionName}`
    : `Latest release · v${versionName}`;

  const metaParts = [`v${versionName}${versionCode ? ` (${versionCode})` : ''}`];
  if (sizeMb) metaParts.push(`${sizeMb} MB`);
  if (releaseDate) metaParts.push(releaseDate);
  const metaLineHtml = metaParts
    .map((part) => `<span>${escapeHtml(part)}</span>`)
    .join('<span aria-hidden="true">·</span>');

  const changelogSections = Array.isArray(manifest.changelog) ? manifest.changelog : [];
  const changelogHtml = changelogSections.length
    ? changelogSections
        .map((section) => {
          const title = escapeHtml(section.title || "What's new");
          const items = Array.isArray(section.items) ? section.items : [];
          return `<div class="dl-note-group">
            <h2 class="dl-notes-title">${title}</h2>
            <ul class="notes-list">
              ${items.map((item) => `<li>${escapeHtml(item)}</li>`).join('')}
            </ul>
          </div>`;
        })
        .join('')
    : '<p class="dl-fallback">Performance improvements and bug fixes.</p>';

  const primaryActionHtml = apkUrl
    ? `<a class="btn btn-primary" href="/download?direct=1">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M12 3v12" />
          <path d="m7 10 5 5 5-5" />
          <path d="M5 20h14" />
        </svg>
        Download APK
      </a>`
    : `<span class="btn btn-secondary" aria-disabled="true">APK release pending</span>`;

  const shaBoxHtml = sha256
    ? `<div class="dl-sha">
        <div class="dl-sha-text">
          <div class="dl-sha-label">SHA-256 Checksum</div>
          <code class="dl-sha-code">${sha256}</code>
        </div>
        <button type="button" class="btn btn-secondary btn-sm" data-copy="${sha256}">Copy</button>
      </div>`
    : '';

  const ogImageUrl = `https://cadenceplay.vercel.app/api/og?badge=ANDROID+RELEASE&title=${encodeURIComponent(
    `Cadence Music v${manifest.latestVersionName || '1.4.26'}`
  )}&creator=${encodeURIComponent('Signed APK · SHA-256 verified · Ad-free')}`;

  const html = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover" />
  <meta name="theme-color" content="#09070a" />
  <title>Download Cadence Music v${versionName} | Release Hub</title>
  <meta name="description" content="${subhead}" />
  <meta property="og:site_name" content="Cadence Music" />
  <meta property="og:type" content="website" />
  <meta property="og:title" content="Download Cadence Music v${versionName}" />
  <meta property="og:description" content="${subhead}" />
  <meta property="og:url" content="https://cadenceplay.vercel.app/download" />
  <meta property="og:image" content="${ogImageUrl}" />
  <meta property="og:image:width" content="1200" />
  <meta property="og:image:height" content="630" />
  <meta name="twitter:card" content="summary_large_image" />
  <meta name="twitter:title" content="Download Cadence Music v${versionName}" />
  <meta name="twitter:description" content="${subhead}" />
  <meta name="twitter:image" content="${ogImageUrl}" />
  <link rel="icon" type="image/svg+xml" href="/icon.svg" />
  <link rel="apple-touch-icon" href="/icon.svg" />
  <link rel="preconnect" href="https://fonts.googleapis.com" />
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
  <link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap" rel="stylesheet" />
  <link rel="stylesheet" href="/styles.css" />
  <style>
    .dl-shell {
      min-height: calc(100svh - 160px);
      padding: 48px 0 72px;
      display: grid;
      grid-template-columns: 1fr;
      gap: 32px;
      align-items: start;
    }
    .dl-left {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 20px;
    }
    .dl-title {
      font-size: clamp(32px, 5vw, 52px);
      line-height: 1.05;
      letter-spacing: -0.04em;
      font-weight: 800;
      color: var(--color-text-primary);
    }
    .dl-sub {
      font-size: 16px;
      line-height: 1.55;
      color: var(--color-text-muted);
      max-width: 520px;
    }
    .dl-meta {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      font-size: 13px;
      color: var(--color-text-muted);
      font-variant-numeric: slashed-zero tabular-nums;
    }
    .dl-actions {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
      padding-top: 4px;
    }
    .dl-steps {
      display: flex;
      flex-direction: column;
      gap: 12px;
      padding-top: 8px;
    }
    .dl-step {
      display: flex;
      gap: 12px;
      font-size: 14px;
      color: var(--color-text-muted);
    }
    .dl-step strong.num {
      color: var(--color-text-secondary);
      font-variant-numeric: slashed-zero tabular-nums;
      flex-shrink: 0;
    }
    .dl-card {
      background: var(--color-surface-strong);
      border: 1px solid var(--color-hairline);
      border-radius: 20px;
      padding: 24px;
      box-shadow: var(--shadow-neutral);
    }
    .dl-note-group + .dl-note-group {
      margin-top: 20px;
    }
    .dl-notes-title {
      font-size: 15px;
      font-weight: 700;
      color: var(--color-text-primary);
      margin-bottom: 16px;
    }
    .dl-fallback {
      color: var(--color-text-muted);
      font-size: 14px;
    }
    .dl-sha {
      margin-top: 20px;
      padding: 16px;
      border-radius: 12px;
      background: var(--color-surface-base);
      border: 1px solid var(--color-hairline-subtle);
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 16px;
      flex-wrap: wrap;
    }
    .dl-sha-text {
      min-width: 0;
      flex: 1;
    }
    .dl-sha-label {
      font-size: 12px;
      font-weight: 700;
      letter-spacing: 0.04em;
      color: var(--color-text-muted);
      margin-bottom: 4px;
    }
    .dl-sha-code {
      display: block;
      font-size: 12px;
      color: var(--color-text-primary);
      overflow-wrap: anywhere;
      font-variant-numeric: slashed-zero tabular-nums;
    }
    @media (min-width: 860px) {
      .dl-shell {
        padding: 72px 0 80px;
        grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
        gap: 48px;
      }
    }
  </style>
</head>
<body>
  <a href="#download-heading" class="skip-link visually-hidden">Skip to main content</a>
  <div class="scroll-progress" aria-hidden="true"></div>
  <span class="sr-status" role="status" aria-live="polite" data-live-status></span>

  <header class="topbar is-stuck">
    <div class="container topbar-inner">
      <a class="brand" href="/">
        <img src="/icon.svg" alt="" width="28" height="28" />
        <span>Cadence Music</span>
      </a>
      <a class="btn btn-secondary btn-sm" href="/">← Home</a>
    </div>
  </header>

  <main class="container">
    <section class="dl-shell">
      <div class="dl-left">
        <span class="status-pill">
          <span class="${dotClass}" aria-hidden="true"></span>
          <span>${statusLabel}</span>
        </span>
        <h1 id="download-heading" tabindex="-1" class="dl-title">${heading}</h1>
        <p class="dl-sub">${subhead}</p>
        <div class="dl-meta" aria-label="Release details">
          ${metaLineHtml}
        </div>
        <div class="dl-actions">
          ${primaryActionHtml}
          <a class="btn btn-secondary" href="${OPEN_APP_INTENT}">Open installed app</a>
        </div>
        <div class="dl-steps" aria-label="Install instructions">
          <div class="dl-step"><strong class="num">01</strong><span>Tap <strong>Download APK</strong> above to save the signed release build.</span></div>
          <div class="dl-step"><strong class="num">02</strong><span>Open the file and allow <em>Install unknown apps</em> if Android prompts you.</span></div>
          <div class="dl-step"><strong class="num">03</strong><span>Tap <strong>Update</strong> — your library, playlists, and downloads stay intact.</span></div>
        </div>
      </div>

      <div class="dl-card">
        ${changelogHtml}
        ${shaBoxHtml}
      </div>
    </section>
  </main>

  <footer class="site-footer">
    <div class="container">
      <div class="footer-legal">
        <span>&copy; <span data-year>${currentYear}</span> Cadence Music</span>
        <span>Android 8.0+ · Signed APK</span>
        <a href="/api/version" style="color:var(--color-text-secondary);text-decoration:none;">Version JSON</a>
      </div>
    </div>
  </footer>

  <script src="/app.js" defer></script>
</body>
</html>`;

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.setHeader('Cache-Control', 'public, max-age=60, s-maxage=120, stale-while-revalidate=300');
  res.status(200).send(html);
};
