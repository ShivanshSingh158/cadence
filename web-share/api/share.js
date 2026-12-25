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

function parseTimestampMs(atParam, tParam) {
  const raw = String(atParam || '').trim().toLowerCase();
  if (raw) {
    const match = raw.match(/^(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?$/);
    if (match && (match[1] || match[2] || match[3])) {
      const h = Number(match[1] || 0);
      const m = Number(match[2] || 0);
      const s = Number(match[3] || 0);
      return ((h * 3600) + (m * 60) + s) * 1000;
    }
  }
  const n = Number(tParam || '0');
  return Number.isFinite(n) && n > 0 ? Math.floor(n) : 0;
}

const MAX_ENCODED_D_CHARS = 32768;
const MAX_INFLATED_D_BYTES = 256 * 1024;

function decodeCompactPlaylistPayload(rawD) {
  if (!rawD || String(rawD).length > MAX_ENCODED_D_CHARS) return null;
  try {
    const b64 = String(rawD).replace(/-/g, '+').replace(/_/g, '/');
    const pad = b64.length % 4 === 0 ? b64 : b64 + '='.repeat(4 - (b64.length % 4));
    const buf = Buffer.from(pad, 'base64');
    if (buf.length > MAX_INFLATED_D_BYTES) return null;
    const isGzip = buf.length >= 2 && buf[0] === 0x1f && buf[1] === 0x8b;
    const jsonStr = isGzip
      ? zlib.gunzipSync(buf, { maxOutputLength: MAX_INFLATED_D_BYTES }).toString('utf8')
      : buf.toString('utf8');
    return JSON.parse(jsonStr);
  } catch {
    return null;
  }
}

async function supabaseGetFirst(table, queryString, timeoutMs = 2400) {
  if (!SUPABASE_URL || !SUPABASE_ANON_KEY) return null;
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    const resp = await fetch(`${SUPABASE_URL}/rest/v1/${table}?${queryString}`, {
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
    const timer = setTimeout(() => controller.abort(), 3800);
    const target = `https://www.youtube.com/oembed?url=${encodeURIComponent(`https://www.youtube.com/watch?v=${videoId}`)}&format=json`;
    const resp = await fetch(target, {
      headers: {
        'User-Agent': 'Mozilla/5.0 (compatible; CadenceShareBot/1.0)',
        Accept: 'application/json'
      },
      signal: controller.signal
    });
    clearTimeout(timer);
    if (!resp.ok) return null;
    return await resp.json();
  } catch {
    return null;
  }
}

function normalizeCanonicalSlug(kind, rawSlug) {
  if (!rawSlug) return '';
  if (kind === 'e' && rawSlug.startsWith('v/')) {
    return `ytv:${rawSlug.slice(2)}`;
  }
  if (kind === 's' && rawSlug.startsWith('ch/')) {
    return `ytch:${rawSlug.slice(3)}`;
  }
  if (kind === 's' && rawSlug.startsWith('o/')) {
    return rawSlug.slice(2);
  }
  return rawSlug;
}

function kindMeta(kind, slug) {
  switch (kind) {
    case 'song':
      return { badge: 'SONG', fallbackTitle: 'Listen in Cadence Music', cta: 'Play Song in Cadence' };
    case 'album':
      return { badge: 'ALBUM', fallbackTitle: 'Album on Cadence Music', cta: 'Open Album in Cadence' };
    case 'artist':
      return { badge: 'ARTIST', fallbackTitle: 'Artist on Cadence Music', cta: 'Open Artist in Cadence' };
    case 'playlist':
      return { badge: 'PLAYLIST', fallbackTitle: 'Playlist on Cadence Music', cta: 'Open Playlist in Cadence' };
    case 'p':
      return { badge: 'SHARED PLAYLIST', fallbackTitle: 'Curated Cadence Playlist', cta: 'Open Playlist in Cadence' };
    case 'e':
      return { badge: 'SPOKEN TALK', fallbackTitle: 'Listen in Cadence', cta: 'Play Episode in Cadence' };
    case 'm':
      return { badge: 'CURATED MIX', fallbackTitle: 'Personalized Mix', cta: 'Open Mix in Cadence' };
    case 's': {
      const isChannel = slug.startsWith('ytch:') || slug.startsWith('ch/');
      const isBook = slug.startsWith('yts:') || slug.startsWith('rss:');
      if (isChannel) return { badge: 'CHANNEL', fallbackTitle: 'Podcast & Creator', cta: 'Open Channel in Cadence' };
      if (isBook) return { badge: 'AUDIOBOOK', fallbackTitle: 'Audiobook Series', cta: 'Open in Cadence' };
      return { badge: 'SERIES', fallbackTitle: 'Spoken Series', cta: 'Open Series in Cadence' };
    }
    default:
      return { badge: 'CADENCE', fallbackTitle: 'Cadence — Spoken Audio', cta: 'Open Cadence App' };
  }
}

module.exports = async (req, res) => {
  const host = req.headers['x-forwarded-host'] || req.headers.host || 'cadence-share.vercel.app';
  const proto = req.headers['x-forwarded-proto'] || 'https';
  const reqUrl = new URL(req.url, `${proto}://${host}`);

  const kind = (reqUrl.searchParams.get('kind') || '').toLowerCase();
  const rawSlug = decodeURIComponent(
    reqUrl.searchParams.get('slug') ||
      (kind === 'song' ? reqUrl.searchParams.get('v') : '') ||
      (kind === 'playlist' ? reqUrl.searchParams.get('list') : '') ||
      ''
  );
  const ti = reqUrl.searchParams.get('ti') || '';
  const creatorParam = reqUrl.searchParams.get('c') || '';
  const imgParam = reqUrl.searchParams.get('img') || '';
  const atParam = reqUrl.searchParams.get('at') || '';
  const tParam = reqUrl.searchParams.get('t') || '';
  const compactDataParam = reqUrl.searchParams.get('d') || '';
  const wantsJson = reqUrl.searchParams.get('format') === 'json';

  let resolvedSlug = normalizeCanonicalSlug(kind, rawSlug);
  let seriesSlug = reqUrl.searchParams.get('s') || '';
  let feedUrl = reqUrl.searchParams.get('src') || '';
  let extra = {};
  let title = ti;
  let creator = creatorParam;
  let imageUrl = imgParam;
  let description = 'Open directly in Cadence for distraction-free spoken audio, chapters, transcripts, and offline listening.';
  let tracks = [];

  // 1. Check unified short-links registry first when rawSlug looks like a short code
  if (kind && rawSlug && /^[a-z0-9]{6,16}$/i.test(rawSlug)) {
    const shortRow = await supabaseGetFirst(
      'share_links',
      `short_code=eq.${encodeURIComponent(rawSlug.toLowerCase())}&select=*&limit=1`
    );
    if (shortRow) {
      resolvedSlug = shortRow.target_slug || resolvedSlug;
      seriesSlug = shortRow.series_slug || seriesSlug;
      title = title || shortRow.title || '';
      creator = creator || shortRow.creator || '';
      imageUrl = imageUrl || shortRow.image_url || '';
      feedUrl = feedUrl || shortRow.feed_url || '';
      extra = (shortRow.extra_json && typeof shortRow.extra_json === 'object') ? shortRow.extra_json : {};
    }
  }

  const meta = kindMeta(kind, resolvedSlug);

  // 2. Kind-specific enrichment (shared_playlists, discovery_catalog/episodes, YouTube oEmbed)
  if (kind === 'p') {
    const dbRow = await supabaseGetFirst('shared_playlists', `share_code=eq.${encodeURIComponent(rawSlug)}&select=*&limit=1`);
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
  } else if (kind === 'e' && resolvedSlug && (!title || !imageUrl)) {
    const discEp = await supabaseGetFirst(
      'discovery_episodes',
      `slug=eq.${encodeURIComponent(resolvedSlug)}&select=title,creator_name,thumbnail_url,series_slug&limit=1`,
      1600
    );
    if (discEp) {
      title = title || discEp.title || '';
      creator = creator || discEp.creator_name || '';
      imageUrl = imageUrl || discEp.thumbnail_url || '';
      seriesSlug = seriesSlug || discEp.series_slug || '';
    }
  } else if (kind === 's' && resolvedSlug && (!title || !imageUrl)) {
    const discSeries = await supabaseGetFirst(
      'discovery_catalog',
      `slug=eq.${encodeURIComponent(resolvedSlug)}&select=title,author_or_host,artwork_url&limit=1`,
      1600
    );
    if (discSeries) {
      title = title || discSeries.title || '';
      creator = creator || discSeries.author_or_host || '';
      imageUrl = imageUrl || discSeries.artwork_url || '';
    }
  }

  if ((kind === 'song' || kind === 'e' || kind === 's') && rawSlug) {
    const rawVid = resolvedSlug.replace(/^ytv:/, '').replace(/^ytc_ep:/, '').split(':')[0];
    const isYtId = kind === 'song' || resolvedSlug.startsWith('ytv:') || resolvedSlug.startsWith('ytc_ep:');
    if (isYtId && rawVid) {
      if (!imageUrl) {
        imageUrl = `https://i.ytimg.com/vi/${rawVid}/hqdefault.jpg`;
      }
      if (!title || !creator) {
        const oe = await fetchYoutubeOembed(rawVid);
        if (oe) {
          title = title || oe.title || '';
          creator = creator || oe.author_name || '';
          imageUrl = imageUrl || oe.thumbnail_url || '';
        }
      }
    }
  }

  if (!title) {
    if (resolvedSlug && !resolvedSlug.startsWith('yt')) {
      title = resolvedSlug.replace(/[-_]+/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
    } else {
      title = meta.fallbackTitle;
    }
  }

  const tsMs = parseTimestampMs(atParam, tParam);
  const timeChip = tsMs >= 5000 ? `Starts at ${formatMs(tsMs)}` : '';
  const typeLabel = (() => {
    if (kind === 'e') return timeChip ? `Episode · ${timeChip}` : 'Episode';
    if (kind === 's') {
      if (meta.badge === 'CHANNEL') return 'Podcast';
      if (meta.badge === 'AUDIOBOOK') return 'Audiobook';
      return 'Series';
    }
    if (kind === 'p') return tracks.length > 0 ? `Playlist · ${tracks.length} talk${tracks.length === 1 ? '' : 's'}` : 'Playlist';
    if (kind === 'm') return 'Curated Mix';
    return 'Cadence';
  })();

  if (extra.quote) {
    description = `“${String(extra.quote).slice(0, 140)}” — ${creator || title || 'Cadence'}`;
  } else if (kind === 'p' && tracks.length > 0) {
    description = `${creator || 'Cadence'} · ${tracks.length} talk${tracks.length === 1 ? '' : 's'}`;
  } else if (creator) {
    description = `${creator} · ${typeLabel}`;
  } else {
    description = `${typeLabel} · Cadence`;
  }

  if (wantsJson) {
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    res.setHeader('Cache-Control', 'public, s-maxage=120, stale-while-revalidate=600');
    res.status(200).json({
      kind,
      shortCode: rawSlug,
      slug: resolvedSlug,
      seriesSlug,
      title,
      creator,
      imageUrl,
      feedUrl,
      extra,
      timestampMs: tsMs
    });
    return;
  }

  const cleanedSearchParams = new URLSearchParams(reqUrl.search);
  cleanedSearchParams.delete('kind');
  cleanedSearchParams.delete('slug');
  const querySuffix = cleanedSearchParams.toString() ? `?${cleanedSearchParams.toString()}` : '';
  const safeSlugPath = rawSlug.split('/').filter(Boolean).map(encodeURIComponent).join('/');
  const isMusicKind = kind === 'song' || kind === 'album' || kind === 'artist' || kind === 'playlist';
  const canonicalUrl = (() => {
    if (kind === 'song') return `${proto}://${host}/watch?v=${encodeURIComponent(rawSlug)}${querySuffix ? `&${querySuffix.slice(1)}` : ''}`;
    if (kind === 'playlist') return `${proto}://${host}/playlist?list=${encodeURIComponent(rawSlug)}`;
    if (kind === 'album' || kind === 'artist') return `${proto}://${host}/${kind}/${safeSlugPath}`;
    if (kind) return `${proto}://${host}/${kind}/${safeSlugPath}${querySuffix}`;
    return `${proto}://${host}/`;
  })();

  const customSchemeUrl = kind
    ? `oshostream://open/${kind}/${safeSlugPath}${querySuffix}`
    : `oshostream://resume`;
  const targetPkg = isMusicKind ? 'com.oshostream.music' : 'com.oshostream.app';
  const intentUrl = canonicalUrl.startsWith('https://')
    ? `intent://${canonicalUrl.slice('https://'.length)}#Intent;scheme=https;package=${targetPkg};end`
    : `intent://resume#Intent;scheme=oshostream;package=${targetPkg};end`;

  const ogParams = new URLSearchParams();
  if (title) ogParams.set('title', title);
  if (creator) ogParams.set('creator', creator);
  ogParams.set('badge', meta.badge);
  if (imageUrl) ogParams.set('img', imageUrl);
  if (atParam) ogParams.set('at', atParam);
  else if (tParam) ogParams.set('t', tParam);
  const ogCardUrl = kind ? `${proto}://${host}/api/og?${ogParams.toString()}` : '';

  // Use crisp direct artwork for Messaging apps (compact Spotify-style side thumbnail card),
  // reserving the rendered /api/og banner card for quotes or links without artwork.
  const useRenderedOgBanner = Boolean(ogCardUrl && (extra.quote || !imageUrl));
  const previewImageUrl = useRenderedOgBanner ? ogCardUrl : imageUrl;
  const ogImageTag = previewImageUrl
    ? useRenderedOgBanner
      ? `<meta property="og:image" content="${escapeHtml(previewImageUrl)}" />
       <meta property="og:image:width" content="1200" />
       <meta property="og:image:height" content="630" />
       <meta name="twitter:image" content="${escapeHtml(previewImageUrl)}" />`
      : `<meta property="og:image" content="${escapeHtml(previewImageUrl)}" />
       <meta name="twitter:image" content="${escapeHtml(previewImageUrl)}" />`
    : '';
  const twitterCardType = useRenderedOgBanner ? 'summary_large_image' : 'summary';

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
  <meta name="twitter:card" content="${twitterCardType}" />
  <meta name="twitter:title" content="${escapeHtml(title)}" />
  <meta name="twitter:description" content="${escapeHtml(description)}" />
  <style>
    :root { color-scheme: dark; }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      min-height: 100vh;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
      background: radial-gradient(circle at 20% 0%, #173430 0%, #0b0c0c 58%);
      color: #f3f7f8;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 20px;
    }
    .card {
      width: 100%;
      max-width: 420px;
      background: #121517;
      border: 1px solid rgba(255,255,255,0.08);
      border-radius: 24px;
      padding: 22px;
      box-shadow: 0 24px 60px rgba(0,0,0,0.58);
    }
    .brand { display: flex; align-items: center; justify-content: space-between; margin-bottom: 18px; }
    .brand-name { font-size: 13px; font-weight: 800; letter-spacing: 1.4px; color: #5eead4; }
    .badge { font-size: 10.5px; font-weight: 700; letter-spacing: 0.7px; color: #b4c0c7; background: rgba(255,255,255,0.07); padding: 4px 10px; border-radius: 999px; }
    .art { width: 100%; aspect-ratio: 16 / 9; object-fit: cover; border-radius: 14px; margin-bottom: 16px; background: #1c2224; display: block; }
    h1 { font-size: 21px; line-height: 1.24; margin: 0 0 8px 0; color: #ffffff; letter-spacing: -0.3px; }
    .sub { color: #9ba5ab; font-size: 14px; line-height: 1.45; margin: 0 0 14px 0; }
    .time-pill { display: inline-block; margin-bottom: 14px; font-size: 12px; font-weight: 700; color: #071412; background: #5eead4; padding: 5px 11px; border-radius: 999px; }
    .tracks { background: rgba(255,255,255,0.03); border-radius: 14px; padding: 12px; margin-bottom: 18px; }
    .tracks-label { font-size: 10.5px; font-weight: 700; letter-spacing: 0.8px; color: #7d8990; margin-bottom: 8px; }
    .track-row { display: flex; align-items: center; gap: 10px; padding: 6px 0; border-bottom: 1px solid rgba(255,255,255,0.04); }
    .track-row:last-child { border-bottom: none; }
    .idx { width: 18px; font-size: 12px; color: #5eead4; font-weight: 700; text-align: center; }
    .tmeta { min-width: 0; flex: 1; }
    .ttitle { font-size: 13px; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .tsub { font-size: 11.5px; color: #8c969c; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .more-tracks { font-size: 12px; color: #5eead4; padding-top: 6px; font-weight: 600; }
    .btn { display: block; width: 100%; text-align: center; text-decoration: none; font-weight: 700; font-size: 15px; padding: 13px 16px; border-radius: 999px; background: #ffffff; color: #0b0c0c; margin-bottom: 10px; }
    .btn-sec { display: block; width: 100%; text-align: center; text-decoration: none; font-weight: 600; font-size: 13.5px; padding: 11px 16px; border-radius: 999px; background: #1b2022; color: #e4ecef; }
    .foot { margin-top: 14px; text-align: center; font-size: 12px; color: #707b82; }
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
    <div class="foot">Tap Open above on Android to jump straight into playback.<br /><a href="/download" style="color:#5eead4;text-decoration:none;font-weight:600;display:inline-block;margin-top:8px;">Don't have Cadence? Download APK →</a></div>
  </main>
</body>
</html>`;

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.setHeader('Cache-Control', 'public, s-maxage=120, stale-while-revalidate=600');
  res.status(200).send(html);
};
