const zlib = require('zlib');

const SUPABASE_URL = process.env.SUPABASE_URL || 'https://rjehzqrubwrenyctfjcf.supabase.co';
const SUPABASE_ANON_KEY = process.env.SUPABASE_ANON_KEY || 'sb_publishable_02elDc5wKOpU54YOf3yDxw_spoZb7Dy';

function escapeHtml(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function formatMs(ms) {
  const sec = Math.max(0, Math.floor((Number(ms) || 0) / 1000));
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  if (h > 0) return `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  return `${m}:${String(s).padStart(2, '0')}`;
}

function decodeCompactPlaylistPayload(rawD) {
  if (!rawD) return null;
  try {
    const b64 = rawD.replace(/-/g, '+').replace(/_/g, '/');
    const pad = b64.length % 4 === 0 ? b64 : b64 + '='.repeat(4 - (b64.length % 4));
    const buf = Buffer.from(pad, 'base64');
    let jsonStr;
    try {
      jsonStr = zlib.gunzipSync(buf).toString('utf8');
    } catch {
      jsonStr = buf.toString('utf8');
    }
    return JSON.parse(jsonStr);
  } catch {
    return null;
  }
}

async function fetchSharedPlaylist(shareCode) {
  if (!shareCode || !SUPABASE_URL || !SUPABASE_ANON_KEY) return null;
  try {
    const url = `${SUPABASE_URL}/rest/v1/shared_playlists?share_code=eq.${encodeURIComponent(shareCode)}&select=*&limit=1`;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 2800);
    const resp = await fetch(url, {
      headers: {
        apikey: SUPABASE_ANON_KEY,
        Authorization: `Bearer ${SUPABASE_ANON_KEY}`,
        Accept: 'application/json'
      },
      signal: controller.signal
    });
    clearTimeout(timer);
    if (!resp.ok) return null;
    const rows = await resp.json();
    return Array.isArray(rows) && rows.length > 0 ? rows[0] : null;
  } catch {
    return null;
  }
}

async function fetchYoutubeOembed(videoId) {
  if (!videoId) return null;
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 2000);
    const target = `https://www.youtube.com/oembed?url=${encodeURIComponent(`https://www.youtube.com/watch?v=${videoId}`)}&format=json`;
    const resp = await fetch(target, { signal: controller.signal });
    clearTimeout(timer);
    if (!resp.ok) return null;
    return await resp.json();
  } catch {
    return null;
  }
}

function kindMeta(kind, slug) {
  switch (kind) {
    case 'p':
      return { badge: 'SHARED PLAYLIST', fallbackTitle: 'Curated Cadence Playlist', cta: 'Open Playlist in Cadence' };
    case 'e':
      return { badge: 'SPOKEN TALK', fallbackTitle: 'Listen in Cadence', cta: 'Play Episode in Cadence' };
    case 'm':
      return { badge: 'CURATED MIX', fallbackTitle: 'Personalized Mix', cta: 'Open Mix in Cadence' };
    case 's': {
      const isChannel = slug.startsWith('ytch:');
      const isBook = slug.startsWith('yts:') || slug.startsWith('rss:');
      if (isChannel) return { badge: 'CHANNEL', fallbackTitle: 'Podcast & Creator', cta: 'Open Channel in Cadence' };
      if (isBook) return { badge: 'AUDIOBOOK & SERIES', fallbackTitle: 'Audiobook Series', cta: 'Open in Cadence' };
      return { badge: 'SERIES', fallbackTitle: 'Spoken Series', cta: 'Open Series in Cadence' };
    }
    default:
      return { badge: 'CADENCE AUDIO', fallbackTitle: 'Cadence — Long-Form Spoken Audio', cta: 'Open Cadence App' };
  }
}

module.exports = async (req, res) => {
  const host = req.headers['x-forwarded-host'] || req.headers.host || 'cadence-share.vercel.app';
  const proto = req.headers['x-forwarded-proto'] || 'https';
  const reqUrl = new URL(req.url, `${proto}://${host}`);

  const kind = (reqUrl.searchParams.get('kind') || '').toLowerCase();
  const slug = decodeURIComponent(reqUrl.searchParams.get('slug') || '');
  const ti = reqUrl.searchParams.get('ti') || '';
  const creatorParam = reqUrl.searchParams.get('c') || '';
  const imgParam = reqUrl.searchParams.get('img') || '';
  const tParam = Number(reqUrl.searchParams.get('t') || '0');
  const compactDataParam = reqUrl.searchParams.get('d') || '';

  const meta = kindMeta(kind, slug);
  let title = ti;
  let creator = creatorParam;
  let imageUrl = imgParam;
  let description = 'Open directly in Cadence for distraction-free spoken audio, chapters, transcripts, and offline listening.';
  let tracks = [];

  if (kind === 'p') {
    const dbRow = await fetchSharedPlaylist(slug);
    const compact = !dbRow ? decodeCompactPlaylistPayload(compactDataParam) : null;
    if (dbRow) {
      title = title || dbRow.title || meta.fallbackTitle;
      creator = creator || dbRow.creator_label || 'Cadence Listener';
      imageUrl = imageUrl || dbRow.cover_url || '';
      tracks = Array.isArray(dbRow.tracks_json) ? dbRow.tracks_json : [];
      const descPart = dbRow.description ? `${dbRow.description} • ` : '';
      description = `${descPart}${tracks.length} talk${tracks.length === 1 ? '' : 's'} curated by ${creator}.`;
    } else if (compact) {
      title = title || compact.n || meta.fallbackTitle;
      creator = creator || compact.c || 'Cadence Listener';
      imageUrl = imageUrl || compact.img || '';
      tracks = Array.isArray(compact.tr) ? compact.tr : [];
      description = `${tracks.length} talk${tracks.length === 1 ? '' : 's'} curated by ${creator}. Open to save a copy to your Library.`;
    }
  } else if ((kind === 'e' || kind === 's') && (slug.startsWith('ytv:') || slug.startsWith('ytc_ep:'))) {
    const rawVid = slug.replace(/^ytv:/, '').replace(/^ytc_ep:/, '').split(':')[0];
    if (!imageUrl && rawVid) {
      imageUrl = `https://i.ytimg.com/vi/${rawVid}/hqdefault.jpg`;
    }
    if ((!title || !creator) && rawVid) {
      const oe = await fetchYoutubeOembed(rawVid);
      if (oe) {
        title = title || oe.title || '';
        creator = creator || oe.author_name || '';
        imageUrl = imageUrl || oe.thumbnail_url || '';
      }
    }
  }

  if (!title) {
    if (slug && !slug.startsWith('yt')) {
      title = slug.replace(/[-_]+/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
    } else {
      title = meta.fallbackTitle;
    }
  }

  const timeChip = tParam >= 5000 ? `Starts at ${formatMs(tParam)}` : '';
  if (kind === 'e' && timeChip) {
    description = `${creator ? `${creator} • ` : ''}${timeChip} on Cadence.`;
  } else if (creator && description.startsWith('Open directly')) {
    description = `${creator} — Listen on Cadence with synced chapters, transcripts & offline downloads.`;
  }

  const rawPath = kind ? `/${kind}/${encodeURIComponent(slug)}${reqUrl.search}` : '/';
  const cleanedSearchParams = new URLSearchParams(reqUrl.search);
  cleanedSearchParams.delete('kind');
  cleanedSearchParams.delete('slug');
  const querySuffix = cleanedSearchParams.toString() ? `?${cleanedSearchParams.toString()}` : '';
  const canonicalUrl = kind
    ? `${proto}://${host}/${kind}/${encodeURIComponent(slug)}${querySuffix}`
    : `${proto}://${host}/`;

  const customSchemeUrl = kind
    ? `oshostream://open/${kind}/${encodeURIComponent(slug)}${querySuffix}`
    : `oshostream://resume`;
  const intentUrl = kind
    ? `intent://${host}/${kind}/${encodeURIComponent(slug)}${querySuffix}#Intent;scheme=https;package=com.oshostream.app;end`
    : `intent://resume#Intent;scheme=oshostream;package=com.oshostream.app;end`;

  const trackListHtml = tracks.length > 0
    ? `<div class="tracks">
        <div class="tracks-label">PLAYLIST PREVIEW (${tracks.length})</div>
        ${tracks.slice(0, 6).map((tr, idx) => {
          const tTitle = escapeHtml(tr.t || tr.episodeTitle || tr.title || `Talk ${idx + 1}`);
          const tCreator = escapeHtml(tr.s || tr.seriesTitle || tr.creatorName || '');
          return `<div class="track-row"><span class="idx">${idx + 1}</span><div class="tmeta"><div class="ttitle">${tTitle}</div>${tCreator ? `<div class="tsub">${tCreator}</div>` : ''}</div></div>`;
        }).join('')}
        ${tracks.length > 6 ? `<div class="more-tracks">+ ${tracks.length - 6} more inside Cadence</div>` : ''}
      </div>`
    : '';

  const ogImageTag = imageUrl
    ? `<meta property="og:image" content="${escapeHtml(imageUrl)}" />
       <meta name="twitter:image" content="${escapeHtml(imageUrl)}" />`
    : '';

  const html = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>${escapeHtml(title)} • Cadence</title>
  <meta name="description" content="${escapeHtml(description)}" />
  <meta property="og:site_name" content="Cadence" />
  <meta property="og:type" content="website" />
  <meta property="og:title" content="${escapeHtml(title)}" />
  <meta property="og:description" content="${escapeHtml(description)}" />
  <meta property="og:url" content="${escapeHtml(canonicalUrl)}" />
  ${ogImageTag}
  <meta name="twitter:card" content="${imageUrl ? 'summary_large_image' : 'summary'}" />
  <meta name="twitter:title" content="${escapeHtml(title)}" />
  <meta name="twitter:description" content="${escapeHtml(description)}" />
  <style>
    :root { color-scheme: dark; }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      min-height: 100vh;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
      background: radial-gradient(circle at 20% 0%, #132826 0%, #0b0c0c 55%);
      color: #f3f7f8;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 20px;
    }
    .card {
      width: 100%;
      max-width: 440px;
      background: #131618;
      border: 1px solid rgba(255,255,255,0.09);
      border-radius: 22px;
      padding: 22px;
      box-shadow: 0 24px 60px rgba(0,0,0,0.55);
    }
    .brand {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 18px;
    }
    .brand-name {
      font-size: 15px;
      font-weight: 800;
      letter-spacing: 0.4px;
      color: #5eead4;
    }
    .badge {
      font-size: 11px;
      font-weight: 700;
      letter-spacing: 0.6px;
      color: #5eead4;
      background: rgba(94, 234, 212, 0.12);
      border: 1px solid rgba(94, 234, 212, 0.25);
      padding: 4px 9px;
      border-radius: 999px;
    }
    .art {
      width: 100%;
      aspect-ratio: 16 / 9;
      object-fit: cover;
      border-radius: 14px;
      margin-bottom: 16px;
      background: #1c2224;
      display: block;
    }
    h1 {
      font-size: 21px;
      line-height: 1.25;
      margin: 0 0 8px 0;
      color: #ffffff;
    }
    .sub {
      color: #9ba5ab;
      font-size: 14px;
      line-height: 1.45;
      margin: 0 0 14px 0;
    }
    .time-pill {
      display: inline-block;
      margin-bottom: 14px;
      font-size: 12px;
      font-weight: 600;
      color: #e6fffa;
      background: rgba(94,234,212,0.16);
      padding: 5px 11px;
      border-radius: 999px;
    }
    .tracks {
      background: rgba(255,255,255,0.03);
      border: 1px solid rgba(255,255,255,0.06);
      border-radius: 14px;
      padding: 12px;
      margin-bottom: 18px;
    }
    .tracks-label {
      font-size: 10.5px;
      font-weight: 700;
      letter-spacing: 0.8px;
      color: #7d8990;
      margin-bottom: 8px;
    }
    .track-row {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 6px 0;
      border-bottom: 1px solid rgba(255,255,255,0.04);
    }
    .track-row:last-child { border-bottom: none; }
    .idx { width: 18px; font-size: 12px; color: #5eead4; font-weight: 700; text-align: center; }
    .tmeta { min-width: 0; flex: 1; }
    .ttitle { font-size: 13px; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .tsub { font-size: 11.5px; color: #8c969c; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .more-tracks { font-size: 12px; color: #5eead4; padding-top: 6px; font-weight: 600; }
    .btn {
      display: block;
      width: 100%;
      text-align: center;
      text-decoration: none;
      font-weight: 700;
      font-size: 15px;
      padding: 13px 16px;
      border-radius: 999px;
      background: #ffffff;
      color: #0b0c0c;
      margin-bottom: 10px;
    }
    .btn-sec {
      display: block;
      width: 100%;
      text-align: center;
      text-decoration: none;
      font-weight: 600;
      font-size: 13.5px;
      padding: 11px 16px;
      border-radius: 999px;
      background: #1d2225;
      color: #e4ecef;
      border: 1px solid rgba(255,255,255,0.1);
    }
    .foot {
      margin-top: 14px;
      text-align: center;
      font-size: 12px;
      color: #707b82;
    }
  </style>
</head>
<body>
  <main class="card">
    <div class="brand">
      <span class="brand-name">CADENCE</span>
      <span class="badge">${escapeHtml(meta.badge)}</span>
    </div>
    ${imageUrl ? `<img class="art" src="${escapeHtml(imageUrl)}" alt="${escapeHtml(title)}" />` : ''}
    <h1>${escapeHtml(title)}</h1>
    ${creator ? `<div class="sub" style="color:#d2dde2;font-weight:600;margin-bottom:6px;">${escapeHtml(creator)}</div>` : ''}
    ${timeChip ? `<div class="time-pill">${escapeHtml(timeChip)}</div>` : ''}
    <p class="sub">${escapeHtml(description)}</p>
    ${trackListHtml}
    <a class="btn" href="${escapeHtml(intentUrl)}">${escapeHtml(meta.cta)}</a>
    <a class="btn-sec" href="${escapeHtml(customSchemeUrl)}">Launch via Cadence App Scheme</a>
    <div class="foot">Tap Open above on Android to jump straight into playback.</div>
  </main>
</body>
</html>`;

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.setHeader('Cache-Control', 'public, s-maxage=120, stale-while-revalidate=600');
  res.status(200).send(html);
};
