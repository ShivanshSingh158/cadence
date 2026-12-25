const manifest = require('../updates/latest.json');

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

  // Defer full visual /download page to the unified React SPA
  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.setHeader('Cache-Control', 'public, max-age=60, s-maxage=120');
  res.status(200).send(`<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <meta name="theme-color" content="#09080e" />
  <meta http-equiv="refresh" content="0;url=/download" />
  <title>Download Cadence Music</title>
  <style>
    body{margin:0;min-height:100svh;display:grid;place-items:center;background:#09080e;color:#fff;font-family:system-ui,-apple-system,sans-serif;text-align:center}
    a{display:inline-flex;margin-top:16px;padding:12px 24px;border-radius:9999px;background:#1ed760;color:#000;font-weight:700;text-decoration:none}
  </style>
</head>
<body>
  <main>
    <p style="color:#c084fc;font-size:13px;font-weight:600;margin:0 0 6px">Cadence Music</p>
    <h1 style="margin:0;font-size:28px">Opening download hub…</h1>
    <a href="${apkUrl ? '/download?direct=1' : '/'}">${apkUrl ? 'Download APK directly' : 'Go home'}</a>
  </main>
</body>
</html>`);
};
