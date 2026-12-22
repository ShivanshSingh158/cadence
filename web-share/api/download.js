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

  const versionName = escapeHtml(manifest.latestVersionName || '1.4.13');
  const releaseDate = formatDate(manifest.releaseDate || '');
  const sizeMb = escapeHtml(manifest.sizeMb || '');
  const isForced = Boolean(manifest.forceUpdate);

  const subhead = escapeHtml(
    manifest.message ||
      'Direct Android release for Cadence Music. Fast, dark, and ad-free.'
  );

  const statusColor = isForced ? '#E5B567' : '#5EEAD4';
  const statusPillLabel = isForced
    ? `Update required · v${versionName}`
    : apkUrl
      ? `New release · v${versionName}`
      : `v${versionName}`;

  const metaParts = [`v${versionName}`];
  if (sizeMb) metaParts.push(`${sizeMb} MB`);
  if (releaseDate) metaParts.push(releaseDate);
  const metaLineHtml = metaParts
    .map((part) => `<span>${escapeHtml(part)}</span>`)
    .join('<span class="meta-sep" aria-hidden="true">·</span>');

  const changelogSections = Array.isArray(manifest.changelog) ? manifest.changelog : [];
  const changelogHtml = changelogSections.length
    ? `<section class="notes" aria-label="What's new">
        ${changelogSections
          .map((section) => {
            const title = escapeHtml(section.title || "What's new");
            const items = Array.isArray(section.items) ? section.items : [];
            return `<div class="note-group">
              <h2 class="notes-title">${title}</h2>
              <ul class="notes-list">
                ${items.map((item) => `<li>${escapeHtml(item)}</li>`).join('')}
              </ul>
            </div>`;
          })
          .join('')}
      </section>`
    : '';

  const primaryActionHtml = apkUrl
    ? `<a class="btn-primary" href="/download?direct=1">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M12 3v12" />
          <path d="m7 10 5 5 5-5" />
          <path d="M5 20h14" />
        </svg>
        Download APK
      </a>`
    : `<div class="btn-unavailable" role="status">
        APK release pending
      </div>`;

  const html = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover" />
  <meta name="theme-color" content="#09090B" />
  <title>Cadence Music — v${versionName}</title>
  <meta name="description" content="${subhead}" />
  <link rel="icon" type="image/svg+xml" href="/icon.svg" />
  <link rel="preconnect" href="https://fonts.googleapis.com" />
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
  <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet" />
  <style>
    :root {
      --bg: #09090B;
      --surface: rgba(255, 255, 255, 0.045);
      --hairline: rgba(255, 255, 255, 0.08);
      --ink: #F4F4F5;
      --ink-secondary: #A1A1AA;
      --ink-muted: #71717A;
      --status: ${statusColor};
      --ease: cubic-bezier(0.22, 1, 0.36, 1);
    }

    *, *::before, *::after {
      box-sizing: border-box;
      margin: 0;
      padding: 0;
    }

    html, body {
      background: var(--bg);
      color: var(--ink);
      font-family: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
      -webkit-font-smoothing: antialiased;
      text-rendering: optimizeLegibility;
    }

    .shell {
      min-height: 100svh;
      max-width: 960px;
      margin: 0 auto;
      padding: 0 24px;
      padding-top: env(safe-area-inset-top);
      padding-bottom: max(18px, env(safe-area-inset-bottom));
      display: flex;
      flex-direction: column;
    }

    /* Header — single logo instance across the entire page */
    .topbar {
      height: 58px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      border-bottom: 1px solid var(--hairline);
      flex-shrink: 0;
    }

    .wordmark {
      display: inline-flex;
      align-items: center;
      gap: 10px;
      font-size: 15px;
      font-weight: 600;
      letter-spacing: -0.015em;
      color: var(--ink);
      text-decoration: none;
    }

    .wordmark img {
      width: 22px;
      height: 22px;
      display: block;
    }

    .top-version {
      display: inline-flex;
      align-items: center;
      gap: 7px;
      font-size: 12px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      color: var(--ink-muted);
    }

    .status-dot {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: var(--status);
      display: inline-block;
      flex-shrink: 0;
    }

    /* Main */
    .main {
      flex: 1;
      display: flex;
      flex-direction: column;
      justify-content: space-between;
      gap: 24px;
      padding: 28px 0 16px;
      animation: rise 320ms var(--ease) both;
    }

    @keyframes rise {
      from {
        opacity: 0;
        transform: translateY(6px);
      }
      to {
        opacity: 1;
        transform: translateY(0);
      }
    }

    @media (prefers-reduced-motion: reduce) {
      .main {
        animation: none;
      }
    }

    .content-grid {
      display: flex;
      flex-direction: column;
      gap: 20px;
    }

    .hero {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 12px;
    }

    .status-pill {
      display: inline-flex;
      align-items: center;
      gap: 7px;
      height: 26px;
      padding: 0 11px;
      border-radius: 999px;
      background: var(--surface);
      font-size: 12px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      color: var(--ink-secondary);
    }

    h1 {
      font-size: 32px;
      line-height: 1.08;
      font-weight: 700;
      letter-spacing: -0.03em;
      color: var(--ink);
    }

    .subhead {
      font-size: 14.5px;
      line-height: 1.5;
      color: var(--ink-secondary);
      max-width: 440px;
    }

    .meta-line {
      display: inline-flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 8px;
      font-size: 12.5px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      color: var(--ink-muted);
      padding-top: 2px;
    }

    .meta-sep {
      opacity: 0.45;
    }

    /* Soft-surface What's new card */
    .notes {
      background: var(--surface);
      border-radius: 16px;
      padding: 18px 20px;
    }

    .note-group + .note-group {
      margin-top: 16px;
    }

    .notes-title {
      font-size: 13px;
      font-weight: 600;
      letter-spacing: -0.01em;
      color: var(--ink);
      margin-bottom: 12px;
    }

    .notes-list {
      list-style: none;
      display: flex;
      flex-direction: column;
      gap: 10px;
    }

    .notes-list li {
      position: relative;
      padding-left: 14px;
      font-size: 13px;
      line-height: 1.48;
      color: var(--ink-secondary);
    }

    .notes-list li::before {
      content: '';
      position: absolute;
      left: 0;
      top: 0.62em;
      width: 4px;
      height: 4px;
      border-radius: 50%;
      background: var(--ink-muted);
    }

    /* Actions */
    .actions-desktop {
      display: none;
    }

    .action-rail {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 6px;
    }

    .btn-primary {
      height: 48px;
      width: 100%;
      border-radius: 999px;
      background: #FFFFFF;
      color: #09090B;
      font-size: 14.5px;
      font-weight: 600;
      text-decoration: none;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      transition: transform 140ms var(--ease), opacity 140ms var(--ease);
    }

    .btn-primary:hover {
      opacity: 0.92;
    }

    .btn-primary:active {
      transform: scale(0.985);
    }

    .btn-unavailable {
      height: 48px;
      width: 100%;
      border-radius: 999px;
      background: var(--surface);
      color: var(--ink-muted);
      font-size: 14px;
      display: flex;
      align-items: center;
      justify-content: center;
    }

    .btn-link {
      height: 34px;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      font-size: 13px;
      font-weight: 500;
      color: var(--ink-secondary);
      text-decoration: none;
      padding: 0 10px;
      border-radius: 999px;
      transition: color 140ms var(--ease);
    }

    .btn-link:hover {
      color: var(--ink);
    }

    /* Footer — single balanced 3-part row on both desktop & mobile */
    .footer {
      border-top: 1px solid var(--hairline);
      padding-top: 14px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      font-size: 12px;
      color: var(--ink-muted);
      flex-shrink: 0;
    }

    .footer a {
      color: var(--ink-muted);
      text-decoration: none;
      transition: color 140ms var(--ease);
    }

    .footer a:hover {
      color: var(--ink-secondary);
    }

    .footer-credit {
      color: var(--ink-secondary);
      white-space: nowrap;
    }

    /* Desktop / Laptop (>= 760px) */
    @media (min-width: 760px) {
      .shell {
        padding: 0 36px 24px;
      }

      .main {
        justify-content: center;
        padding: 40px 0;
      }

      .content-grid {
        display: grid;
        grid-template-columns: minmax(0, 1.12fr) minmax(0, 0.88fr);
        align-items: center;
        gap: 64px;
      }

      .hero {
        gap: 16px;
      }

      h1 {
        font-size: 46px;
        line-height: 1.04;
      }

      .subhead {
        font-size: 16px;
      }

      .meta-line {
        font-size: 13px;
      }

      .actions-desktop {
        display: flex;
        align-items: center;
        gap: 16px;
        padding-top: 10px;
      }

      .actions-desktop .btn-primary,
      .actions-desktop .btn-unavailable {
        width: auto;
        min-width: 180px;
        padding: 0 24px;
      }

      .action-rail {
        display: none;
      }

      .notes {
        padding: 22px 24px;
      }
    }

    /* Mobile (< 760px) — clean zero-scroll 100dvh frame */
    @media (max-width: 759px) {
      .shell {
        height: 100dvh;
        min-height: 100svh;
        max-height: 100dvh;
        padding: 0 20px;
        padding-top: env(safe-area-inset-top);
        padding-bottom: max(12px, env(safe-area-inset-bottom));
        overflow: hidden;
      }

      .topbar {
        height: 50px;
      }

      .main {
        min-height: 0;
        gap: 16px;
        padding: 18px 0 10px;
      }

      .content-grid {
        flex: 1;
        min-height: 0;
        gap: 16px;
        overflow: hidden;
      }

      .hero {
        gap: 9px;
        flex-shrink: 0;
      }

      h1 {
        font-size: 30px;
        line-height: 1.08;
      }

      .subhead {
        font-size: 13.5px;
        line-height: 1.45;
      }

      .meta-line {
        font-size: 12px;
      }

      .notes {
        flex: 1;
        min-height: 0;
        overflow-y: auto;
        padding: 15px 16px 24px;
        -webkit-overflow-scrolling: touch;
        mask-image: linear-gradient(to bottom, #000 0%, #000 calc(100% - 20px), transparent 100%);
        -webkit-mask-image: linear-gradient(to bottom, #000 0%, #000 calc(100% - 20px), transparent 100%);
      }

      .notes-title {
        font-size: 12.5px;
        margin-bottom: 10px;
      }

      .notes-list {
        gap: 8px;
      }

      .notes-list li {
        font-size: 12.5px;
        line-height: 1.42;
      }

      .action-rail {
        flex-shrink: 0;
        gap: 4px;
      }

      .btn-primary,
      .btn-unavailable {
        height: 46px;
        font-size: 14px;
      }

      .btn-link {
        height: 30px;
        font-size: 12.5px;
      }

      .footer {
        padding-top: 10px;
        font-size: 11px;
        gap: 8px;
      }
    }
  </style>
</head>
<body>
  <div class="shell">
    <header class="topbar">
      <a class="wordmark" href="/">
        <img src="/icon.svg" alt="" width="22" height="22" />
        <span>Cadence Music</span>
      </a>
      <span class="top-version">
        <span class="status-dot" aria-hidden="true"></span>
        v${versionName}
      </span>
    </header>

    <main class="main">
      <div class="content-grid">
        <section class="hero">
          <span class="status-pill">
            <span class="status-dot" aria-hidden="true"></span>
            ${statusPillLabel}
          </span>
          <h1>Listen without clutter</h1>
          <p class="subhead">${subhead}</p>
          <div class="meta-line" aria-label="Release details">
            ${metaLineHtml}
          </div>
          <div class="actions-desktop">
            ${primaryActionHtml}
            <a class="btn-link" href="${OPEN_APP_INTENT}">Open installed app</a>
          </div>
        </section>

        ${changelogHtml}
      </div>

      <div class="action-rail">
        ${primaryActionHtml}
        <a class="btn-link" href="${OPEN_APP_INTENT}">Open installed app</a>
      </div>
    </main>

    <footer class="footer">
      <span>Android 8.0+</span>
      <span class="footer-credit">Made with ❤️ by Shivansh</span>
      <a href="/api/version">Version JSON</a>
    </footer>
  </div>
</body>
</html>`;

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.setHeader('Cache-Control', 'public, max-age=60, s-maxage=120, stale-while-revalidate=300');
  res.status(200).send(html);
};
