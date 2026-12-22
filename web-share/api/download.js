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

  const versionName = escapeHtml(manifest.latestVersionName || '1.4.12');
  const versionCode = Number(manifest.latestVersionCode || 0);
  const releaseDate = formatDate(manifest.releaseDate || '');
  const sizeMb = escapeHtml(manifest.sizeMb || '');
  const shaShort = manifest.sha256 ? escapeHtml(String(manifest.sha256).slice(0, 12)) : '';
  const isForced = Boolean(manifest.forceUpdate);

  const headline = isForced ? 'Update required' : 'Listen without clutter';
  const subhead = isForced
    ? escapeHtml(
        manifest.message ||
          'This release replaces older versions of Cadence Music. Download to keep listening.'
      )
    : escapeHtml(
        manifest.message && !/required to continue/i.test(manifest.message)
          ? manifest.message
          : 'Direct Android release for Cadence Music. Fast, dark, and ad-free.'
      );

  const statusText = isForced ? 'Required' : apkUrl ? 'Available' : 'Up to date';
  const statusColor = isForced ? '#e5b567' : '#5eead4';

  const ledgerRows = [
    { label: 'Version', value: `v${versionName}` },
    versionCode ? { label: 'Build', value: String(versionCode) } : null,
    sizeMb ? { label: 'Size', value: `${sizeMb} MB` } : null,
    releaseDate ? { label: 'Updated', value: releaseDate } : null,
    shaShort ? { label: 'SHA-256', value: shaShort } : null,
    { label: 'Status', value: statusText, dot: statusColor },
  ].filter(Boolean);

  const ledgerHtml = ledgerRows
    .map(
      (row) => `<div class="ledger-row">
        <span class="ledger-label">${escapeHtml(row.label)}</span>
        <span class="ledger-val">${
          row.dot
            ? `<span class="status-dot" style="background:${row.dot}"></span>`
            : ''
        }${escapeHtml(row.value)}</span>
      </div>`
    )
    .join('');

  const changelogSections = Array.isArray(manifest.changelog) ? manifest.changelog : [];
  const changelogHtml = changelogSections.length
    ? `<section class="notes" aria-label="Release notes">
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
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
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
  <meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover" />
  <meta name="theme-color" content="#0C0C0E" />
  <title>Cadence — Android release v${versionName}</title>
  <meta name="description" content="Direct Android download for Cadence Music v${versionName}." />
  <meta property="og:site_name" content="Cadence" />
  <meta property="og:title" content="Cadence v${versionName}" />
  <meta property="og:description" content="Direct Android release for Cadence Music." />
  <link rel="icon" type="image/svg+xml" href="/icon.svg" />
  <style>
    :root {
      color-scheme: dark;
      --bg: #0c0c0e;
      --surface: #141416;
      --surface-raised: #1c1c20;
      --hairline: rgba(255, 255, 255, 0.08);
      --ink: #f4f4f5;
      --ink-secondary: #a1a1aa;
      --ink-muted: #71717a;
      --accent: #5eead4;
      --ease: cubic-bezier(0.2, 0, 0, 1);
      --sans: -apple-system, BlinkMacSystemFont, "Inter", "Segoe UI", Roboto, sans-serif;
      --mono: ui-monospace, "JetBrains Mono", SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    }

    * {
      box-sizing: border-box;
      margin: 0;
      padding: 0;
    }

    html, body {
      min-height: 100%;
      background-color: var(--bg);
      color: var(--ink);
      font-family: var(--sans);
      -webkit-font-smoothing: antialiased;
      text-rendering: optimizeLegibility;
    }

    .shell {
      min-height: 100svh;
      max-width: 960px;
      margin: 0 auto;
      padding: 0 24px;
      padding-top: env(safe-area-inset-top);
      padding-bottom: max(20px, env(safe-area-inset-bottom));
      display: flex;
      flex-direction: column;
    }

    /* Top bar */
    .topbar {
      height: 56px;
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
      font-weight: 500;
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
      gap: 8px;
      font-family: var(--mono);
      font-size: 12px;
      font-weight: 400;
      font-variant-numeric: tabular-nums;
      color: var(--ink-muted);
    }

    .top-tick {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: ${statusColor};
      display: inline-block;
    }

    /* Main content */
    .main {
      flex: 1;
      display: flex;
      flex-direction: column;
      justify-content: space-between;
      gap: 28px;
      padding: 32px 0 20px;
      animation: rise 360ms var(--ease) both;
    }

    @keyframes rise {
      from {
        opacity: 0;
        transform: translateY(8px);
      }
      to {
        opacity: 1;
        transform: translateY(0);
      }
    }

    .content-grid {
      display: flex;
      flex-direction: column;
      gap: 28px;
    }

    /* Hero */
    .hero {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 16px;
    }

    .app-icon {
      width: 56px;
      height: 56px;
      padding: 8px;
      border-radius: 14px;
      background: var(--surface);
      border: 1px solid var(--hairline);
      display: grid;
      place-items: center;
    }

    .app-icon img {
      width: 100%;
      height: 100%;
      display: block;
    }

    h1 {
      font-size: 32px;
      line-height: 1.12;
      font-weight: 500;
      letter-spacing: -0.03em;
      color: var(--ink);
      max-width: 14ch;
    }

    .subhead {
      font-size: 15px;
      line-height: 1.5;
      font-weight: 400;
      color: var(--ink-secondary);
      max-width: 36ch;
    }

    /* Desktop actions (hidden on mobile; mobile uses anchored rail) */
    .actions-desktop {
      display: none;
    }

    /* Ledger card */
    .ledger-card {
      background: var(--surface);
      border: 1px solid var(--hairline);
      border-radius: 16px;
      overflow: hidden;
    }

    .ledger-row {
      height: 44px;
      padding: 0 16px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      border-bottom: 1px solid var(--hairline);
    }

    .ledger-row:last-child {
      border-bottom: none;
    }

    .ledger-label {
      font-size: 13px;
      font-weight: 400;
      color: var(--ink-muted);
    }

    .ledger-val {
      font-family: var(--mono);
      font-size: 13px;
      font-weight: 400;
      font-variant-numeric: tabular-nums;
      color: var(--ink);
      display: inline-flex;
      align-items: center;
      gap: 8px;
    }

    .status-dot {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      display: inline-block;
    }

    /* Release notes */
    .notes {
      display: flex;
      flex-direction: column;
      gap: 16px;
      padding-top: 4px;
    }

    .notes-title {
      font-size: 13px;
      font-weight: 500;
      color: var(--ink);
      margin-bottom: 8px;
    }

    .notes-list {
      list-style: none;
      display: flex;
      flex-direction: column;
      gap: 8px;
    }

    .notes-list li {
      font-size: 14px;
      line-height: 1.45;
      color: var(--ink-secondary);
      padding-left: 14px;
      position: relative;
    }

    .notes-list li::before {
      content: "";
      position: absolute;
      left: 0;
      top: 9px;
      width: 4px;
      height: 4px;
      border-radius: 50%;
      background: var(--ink-muted);
    }

    /* Mobile thumb-zone action rail */
    .action-rail {
      display: flex;
      flex-direction: column;
      gap: 12px;
      padding-top: 12px;
    }

    .btn-primary {
      height: 48px;
      width: 100%;
      border-radius: 12px;
      background: var(--ink);
      color: var(--bg);
      font-size: 14px;
      font-weight: 500;
      text-decoration: none;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      transition: background-color 160ms var(--ease), transform 140ms var(--ease), opacity 160ms var(--ease);
    }

    .btn-primary:hover {
      background: #e4e4e7;
    }

    .btn-primary:active {
      transform: scale(0.985);
    }

    .btn-primary:focus-visible,
    .btn-link:focus-visible {
      outline: 2px solid var(--accent);
      outline-offset: 2px;
    }

    .btn-unavailable {
      height: 48px;
      width: 100%;
      border-radius: 12px;
      background: var(--surface);
      border: 1px solid var(--hairline);
      color: var(--ink-muted);
      font-size: 14px;
      font-weight: 400;
      display: flex;
      align-items: center;
      justify-content: center;
    }

    .btn-link {
      height: 36px;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      font-size: 13px;
      font-weight: 400;
      color: var(--ink-secondary);
      text-decoration: none;
      border-radius: 8px;
      transition: color 160ms var(--ease);
    }

    .btn-link:hover {
      color: var(--ink);
    }

    /* Footer */
    .footer {
      border-top: 1px solid var(--hairline);
      padding-top: 16px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      font-size: 12px;
      color: var(--ink-muted);
      flex-shrink: 0;
    }

    .footer a {
      color: var(--ink-muted);
      text-decoration: none;
      transition: color 160ms var(--ease);
    }

    .footer a:hover {
      color: var(--ink-secondary);
    }

    /* Desktop asymmetric split */
    @media (min-width: 760px) {
      .shell {
        padding: 0 32px 24px;
      }

      .main {
        justify-content: center;
        padding: 48px 0;
      }

      .content-grid {
        display: grid;
        grid-template-columns: minmax(0, 1.15fr) minmax(0, 0.85fr);
        align-items: center;
        gap: 64px;
      }

      .hero-head {
        display: flex;
        flex-direction: column;
        align-items: flex-start;
        gap: 16px;
      }

      h1 {
        font-size: 44px;
        line-height: 1.08;
      }

      .subhead {
        font-size: 16px;
      }

      .actions-desktop {
        display: flex;
        align-items: center;
        gap: 16px;
        padding-top: 8px;
      }

      .actions-desktop .btn-primary,
      .actions-desktop .btn-unavailable {
        width: auto;
        min-width: 176px;
        padding: 0 22px;
      }

      .action-rail {
        display: none;
      }

      .right-col {
        display: flex;
        flex-direction: column;
        gap: 20px;
      }
    }

    @media (max-width: 759px) {
      .shell {
        height: 100svh;
        min-height: 100svh;
        max-height: 100dvh;
        padding: 0 18px;
        padding-top: env(safe-area-inset-top);
        padding-bottom: max(12px, env(safe-area-inset-bottom));
        overflow: hidden;
      }

      .topbar {
        height: 46px;
      }

      .main {
        min-height: 0;
        gap: 12px;
        padding: 14px 0 8px;
      }

      .content-grid {
        flex: 1;
        min-height: 0;
        gap: 12px;
        overflow: hidden;
      }

      .hero {
        gap: 8px;
      }

      .hero-head {
        display: flex;
        align-items: center;
        gap: 12px;
      }

      .app-icon {
        width: 44px;
        height: 44px;
        border-radius: 12px;
        flex-shrink: 0;
      }

      .app-icon img {
        width: 26px;
        height: 26px;
      }

      h1 {
        font-size: 26px;
        line-height: 1.1;
        letter-spacing: -0.025em;
      }

      .subhead {
        font-size: 13px;
        line-height: 1.4;
        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;
        overflow: hidden;
      }

      .right-col {
        flex: 1;
        min-height: 0;
        display: flex;
        flex-direction: column;
        gap: 12px;
        overflow: hidden;
      }

      .ledger-card {
        display: grid;
        grid-template-columns: repeat(2, minmax(0, 1fr));
        border-radius: 14px;
        overflow: hidden;
        flex-shrink: 0;
      }

      .ledger-row {
        flex-direction: column;
        align-items: flex-start;
        justify-content: center;
        gap: 2px;
        padding: 9px 12px;
        border-bottom: 1px solid var(--hairline);
      }

      .ledger-row:nth-child(odd) {
        border-right: 1px solid var(--hairline);
      }

      .ledger-row:nth-last-child(-n+2) {
        border-bottom: none;
      }

      .ledger-label {
        font-size: 10.5px;
      }

      .ledger-val {
        font-size: 12.5px;
      }

      .notes {
        flex: 1;
        min-height: 0;
        overflow-y: auto;
        padding: 12px 14px;
        border: 1px solid var(--hairline);
        border-radius: 14px;
        background: var(--surface);
        -webkit-overflow-scrolling: touch;
      }

      .notes-title {
        font-size: 12.5px;
        margin-bottom: 8px;
      }

      .notes-list {
        gap: 7px;
      }

      .notes-list li {
        font-size: 12px;
        line-height: 1.38;
      }

      .action-rail {
        flex-shrink: 0;
        gap: 6px;
        padding-top: 2px;
      }

      .btn-primary,
      .btn-unavailable {
        height: 46px;
      }

      .btn-link {
        height: 30px;
        font-size: 12.5px;
      }

      .footer {
        padding-top: 10px;
        font-size: 11px;
      }
    }
  </style>
</head>
<body>
  <div class="shell">
    <header class="topbar">
      <a class="wordmark" href="/">
        <img src="/icon.svg" alt="" width="22" height="22" />
        <span>Cadence</span>
      </a>
      <span class="top-version">
        <span class="top-tick" aria-hidden="true"></span>
        v${versionName}
      </span>
    </header>

    <main class="main">
      <div class="content-grid">
        <section class="hero">
          <div class="hero-head">
            <span class="app-icon">
              <img src="/icon.svg" alt="Cadence Music logo" width="40" height="40" />
            </span>
            <h1>${headline}</h1>
          </div>
          <p class="subhead">${subhead}</p>
          <div class="actions-desktop">
            ${primaryActionHtml}
            <a class="btn-link" href="intent://#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;package=com.oshostream.music;end">Open installed app</a>
          </div>
        </section>

        <div class="right-col">
          <section class="ledger-card" aria-label="Release details">
            ${ledgerHtml}
          </section>
          ${changelogHtml}
        </div>
      </div>

      <div class="action-rail">
        ${primaryActionHtml}
        <a class="btn-link" href="intent://#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;package=com.oshostream.music;end">Open installed app</a>
      </div>
    </main>

    <footer class="footer">
      <span>Android 8.0+</span>
      <span>Made with ❤️ by Shivansh</span>
      <a href="/api/version">Version JSON</a>
    </footer>
  </div>
</body>
</html>`;

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.setHeader('Cache-Control', 'public, max-age=60, s-maxage=120, stale-while-revalidate=300');
  res.status(200).send(html);
};
