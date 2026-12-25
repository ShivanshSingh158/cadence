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

  const html = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover" />
  <meta name="theme-color" content="#000000" />
  <title>Download Cadence Music v${versionName} | Release Hub</title>
  <meta name="description" content="${subhead}" />
  <link rel="icon" type="image/svg+xml" href="/icon.svg" />
  <link rel="preconnect" href="https://fonts.googleapis.com" />
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
  <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap" rel="stylesheet" />
  <link rel="stylesheet" href="/styles.css" />
  <style>
    .dl-shell {
      padding: calc(var(--space-8) * 2) 0 calc(var(--space-8) * 3);
      display: grid;
      grid-template-columns: 1fr;
      gap: calc(var(--space-8) * 1.5);
      align-items: start;
    }
    .dl-left {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: var(--space-7);
    }
    .dl-title {
      font-size: clamp(var(--font-size-4xl), 5vw, 52px);
      line-height: 1.05;
      letter-spacing: -0.04em;
      font-weight: 800;
      color: var(--color-text-primary);
    }
    .dl-sub {
      font-size: var(--font-size-lg);
      line-height: 1.5;
      color: var(--color-text-inverse);
      max-width: 520px;
    }
    .dl-meta {
      display: flex;
      flex-wrap: wrap;
      gap: var(--space-4);
      font-size: var(--font-size-sm);
      color: var(--color-text-inverse);
      font-variant-numeric: tabular-nums;
    }
    .dl-actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--space-5);
      padding-top: var(--space-2);
    }
    .dl-steps {
      display: flex;
      flex-direction: column;
      gap: var(--space-5);
      padding-top: var(--space-4);
    }
    .dl-step {
      display: flex;
      gap: var(--space-5);
      font-size: var(--font-size-md);
      color: var(--color-text-inverse);
    }
    .dl-step strong.num {
      color: var(--color-text-secondary);
      font-variant-numeric: tabular-nums;
      flex-shrink: 0;
    }
    .dl-card {
      background: var(--color-surface-strong);
      border: var(--space-1) solid var(--color-hairline);
      border-radius: calc(var(--radius-xs) * 3);
      padding: var(--space-8);
    }
    .dl-note-group + .dl-note-group {
      margin-top: var(--space-7);
    }
    .dl-notes-title {
      font-size: var(--font-size-md);
      font-weight: 700;
      color: var(--color-text-primary);
      margin-bottom: var(--space-6);
    }
    .dl-fallback {
      color: var(--color-text-inverse);
      font-size: var(--font-size-md);
    }
    .dl-sha {
      margin-top: var(--space-7);
      padding: var(--space-6) var(--space-7);
      border-radius: calc(var(--radius-xs) * 2);
      background: var(--color-surface-base);
      border: var(--space-1) solid var(--color-hairline-subtle);
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: var(--space-6);
      flex-wrap: wrap;
    }
    .dl-sha-text {
      min-width: 0;
      flex: 1;
    }
    .dl-sha-label {
      font-size: var(--font-size-xs);
      font-weight: 700;
      letter-spacing: 0.06em;
      text-transform: uppercase;
      color: var(--color-text-inverse);
      margin-bottom: var(--space-2);
    }
    .dl-sha-code {
      display: block;
      font-size: var(--font-size-xs);
      color: var(--color-text-primary);
      word-break: break-all;
      font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    }
    @media (min-width: 860px) {
      .dl-shell {
        padding: calc(var(--space-8) * 3) 0;
        grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
        gap: calc(var(--space-8) * 2.5);
      }
    }
  </style>
</head>
<body>
  <a href="#download-heading" class="skip-link visually-hidden">Skip to main content</a>
  <div class="scroll-progress" aria-hidden="true"></div>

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
      <div class="footer-legal" style="border-top:none;margin-top:0;padding-top:0;">
        <span>Android 8.0+ · Signed APK</span>
        <span>Made with ❤️ by Shivansh</span>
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
