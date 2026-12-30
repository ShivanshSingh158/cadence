const zlib = require('zlib');

const REQUIRE_ENV_KEYS = process.env.REQUIRE_ENV_KEYS === '1';
const SUPABASE_URL = process.env.SUPABASE_URL || (REQUIRE_ENV_KEYS ? '' : 'https://rjehzqrubwrenyctfjcf.supabase.co');
const SUPABASE_ANON_KEY =
  process.env.SUPABASE_ANON_KEY || (REQUIRE_ENV_KEYS ? '' : 'sb_publishable_02elDc5wKOpU54YOf3yDxw_spoZb7Dy');

function isSafeHttpsUrl(rawUrl) {
  if (!rawUrl || typeof rawUrl !== 'string') return false;
  try {
    const parsed = new URL(rawUrl.trim());
    return parsed.protocol === 'https:' && parsed.hostname.length > 0;
  } catch {
    return false;
  }
}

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
  if (!Number.isFinite(n) || n <= 0) return 0;
  // Backward-compatible: treat values < 10_000 as seconds (legacy app builds), >= 10_000 as ms.
  return n < 10_000 ? Math.floor(n * 1000) : Math.floor(n);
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

const ALLOWED_PLATFORM_HOSTS = new Set([
  'music.youtube.com',
  'open.spotify.com',
  'music.apple.com',
  'tidal.com',
  'listen.tidal.com'
]);

function normalizeMatchText(str) {
  return String(str || '')
    .toLowerCase()
    .replace(/\([^)]*(?:feat\.?|ft\.?|official|video|audio|lyrics?)[^)]*\)/gi, ' ')
    .replace(/[^\p{L}\p{N}]+/gu, ' ')
    .trim();
}

function primaryArtistToken(artist) {
  return normalizeMatchText(String(artist || '').split(/[,&•;/]/)[0] || '');
}

function isAllowedPlatformUrl(rawUrl, expectedHost) {
  if (!isSafeHttpsUrl(rawUrl)) return false;
  try {
    const parsed = new URL(rawUrl.trim());
    const host = parsed.hostname.toLowerCase();
    if (!ALLOWED_PLATFORM_HOSTS.has(host)) return false;
    return expectedHost ? host === expectedHost : true;
  } catch {
    return false;
  }
}

function cleanArtistDisplay(name) {
  return String(name || '')
    .replace(/\s*-\s*Topic$/i, '')
    .replace(/VEVO$/i, '')
    .trim();
}

function isOpaqueId(str) {
  const s = String(str || '').trim();
  if (!s) return true;
  if (/^[A-Za-z0-9]{22}$/.test(s)) return true; // Spotify ID
  if (/^(?:PL|OLAK5uy_|RD|UU|FL|MPREb_|UC|ytv:|ytc_ep:|ytch:|SP_)/i.test(s)) return true;
  if (/^[A-Za-z0-9_-]{11}$/.test(s)) return true; // YouTube video ID
  if (!/\s/.test(s) && s.length >= 16 && /[A-Z]/.test(s) && /[a-z0-9]/.test(s)) return true;
  return false;
}

function upgradeItunesArtwork(rawUrl) {
  const s = String(rawUrl || '').trim();
  if (!s || !isSafeHttpsUrl(s)) return '';
  return s.replace(/\/[0-9]+x[0-9]+bb\.(jpg|jpeg|png|webp)$/i, '/600x600bb.$1');
}

async function fetchSpotifyOembed(kind, id, timeoutMs = 4200) {
  const cleanId = String(id || '').replace(/^SP_(?:ALB_|ART_)?/i, '').trim();
  if (!/^[A-Za-z0-9]{22}$/.test(cleanId)) return null;
  const spType =
    kind === 'album' ? 'album' :
    kind === 'artist' ? 'artist' :
    (kind === 'playlist' || kind === 'p') ? 'playlist' :
    kind === 'song' ? 'track' :
    null;
  if (!spType) return null;
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    const target = `https://open.spotify.com/oembed?url=${encodeURIComponent(`https://open.spotify.com/${spType}/${cleanId}`)}`;
    const resp = await fetch(target, {
      headers: {
        'User-Agent': 'Mozilla/5.0 (compatible; CadenceShareBot/1.0)',
        Accept: 'application/json'
      },
      signal: controller.signal
    });
    clearTimeout(timer);
    if (!resp.ok) return null;
    const data = await resp.json();
    const thumb = isSafeHttpsUrl(data && data.thumbnail_url) ? data.thumbnail_url.trim() : '';
    const spTitle = String((data && data.title) || '').trim();
    return {
      title: spTitle,
      thumbnailUrl: thumb,
      providerName: String((data && data.provider_name) || '').trim()
    };
  } catch {
    return null;
  }
}

async function fetchCleanYoutubeThumb(rawVid, timeoutMs = 2500) {
  if (!/^[A-Za-z0-9_-]{11}$/.test(String(rawVid || ''))) return '';
  const maxRes = `https://i.ytimg.com/vi/${rawVid}/maxresdefault.jpg`;
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    const resp = await fetch(maxRes, { method: 'HEAD', signal: controller.signal });
    clearTimeout(timer);
    if (resp.ok) return maxRes;
  } catch {
    // ignore timeout, fall through to mqdefault (16:9 with zero baked-in black bars)
  }
  return `https://i.ytimg.com/vi/${rawVid}/mqdefault.jpg`;
}

async function fetchStrictAppleMusicMatch({ kind, title, creator }, timeoutMs = 2800) {
  const cleanedCreator = cleanArtistDisplay(creator);
  if (!title || !cleanedCreator || (kind !== 'song' && kind !== 'album')) return null;
  const wantTitle = normalizeMatchText(title);
  const wantArtist = primaryArtistToken(cleanedCreator);
  if (!wantTitle || !wantArtist) return null;

  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    const entity = kind === 'album' ? 'album' : 'song';
    const term = `${title} ${cleanedCreator}`.trim();
    const resp = await fetch(
      `https://itunes.apple.com/search?term=${encodeURIComponent(term)}&entity=${entity}&limit=5`,
      {
        headers: { Accept: 'application/json' },
        signal: controller.signal
      }
    );
    clearTimeout(timer);
    if (!resp.ok) return null;
    const data = await resp.json();
    const results = Array.isArray(data && data.results) ? data.results : [];
    for (const item of results) {
      const gotTitle = normalizeMatchText(kind === 'album' ? item.collectionName : item.trackName);
      const gotArtist = primaryArtistToken(item.artistName);
      if (gotTitle !== wantTitle) continue;
      if (!gotArtist || !(gotArtist === wantArtist || gotArtist.includes(wantArtist) || wantArtist.includes(gotArtist))) {
        continue;
      }
      const rawUrl = kind === 'album' ? item.collectionViewUrl : item.trackViewUrl;
      const artworkUrl = upgradeItunesArtwork(item.artworkUrl100);
      if (isAllowedPlatformUrl(rawUrl, 'music.apple.com')) {
        return {
          url: rawUrl.trim(),
          artworkUrl,
          artistName: String(item.artistName || '').trim(),
          collectionName: String(item.collectionName || '').trim()
        };
      }
    }
    return null;
  } catch {
    return null;
  }
}

async function fetchOptionalResolverLinks(sourceUrl, timeoutMs = 2000) {
  const apiUrl = process.env.CROSS_LINK_API_URL || '';
  const apiKey = process.env.CROSS_LINK_API_KEY || '';
  if (!apiUrl || !apiKey || !isSafeHttpsUrl(apiUrl) || !isSafeHttpsUrl(sourceUrl)) return [];
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    const sep = apiUrl.includes('?') ? '&' : '?';
    const resp = await fetch(`${apiUrl}${sep}url=${encodeURIComponent(sourceUrl)}`, {
      headers: {
        Accept: 'application/json',
        Authorization: `Bearer ${apiKey}`
      },
      signal: controller.signal
    });
    clearTimeout(timer);
    if (!resp.ok) return [];
    const data = await resp.json();
    const links = data && typeof data.linksByPlatform === 'object' ? data.linksByPlatform : {};
    const out = [];
    if (links.spotify && isAllowedPlatformUrl(links.spotify.url, 'open.spotify.com')) {
      out.push({ id: 'spotify', label: 'Spotify', url: links.spotify.url.trim() });
    }
    if (links.appleMusic && isAllowedPlatformUrl(links.appleMusic.url, 'music.apple.com')) {
      out.push({ id: 'apple', label: 'Apple Music', url: links.appleMusic.url.trim() });
    }
    if (links.tidal && isAllowedPlatformUrl(links.tidal.url)) {
      out.push({ id: 'tidal', label: 'Tidal', url: links.tidal.url.trim() });
    }
    return out;
  } catch {
    return [];
  }
}

async function resolveVerifiedPlatformLinks({ kind, rawSlug, resolvedSlug, title, creator, extra, precomputedAppleMatch = null }) {
  if (kind !== 'song' && kind !== 'album') return [];
  const byId = new Map();

  // 1. Exact YouTube Music link (zero network call, guaranteed exact track)
  const ytCandidate = String(resolvedSlug || rawSlug || '').replace(/^ytv:/, '').trim();
  if (kind === 'song' && /^[A-Za-z0-9_-]{11}$/.test(ytCandidate)) {
    byId.set('ytmusic', {
      id: 'ytmusic',
      label: 'YouTube Music',
      url: `https://music.youtube.com/watch?v=${ytCandidate}`
    });
  }

  // 2. Exact Spotify ID if stored in share_links.extra_json or SP_ALB_ prefix
  const rawSpotifyId = String(
    (extra && extra.spotifyId) ||
    (kind === 'album' && String(rawSlug || '').startsWith('SP_ALB_') ? String(rawSlug).slice(7) : '') ||
    (kind === 'song' && String(rawSlug || '').startsWith('SP_') ? String(rawSlug).slice(3) : '') ||
    ''
  ).trim();
  if (/^[A-Za-z0-9]{22}$/.test(rawSpotifyId)) {
    const spPath = kind === 'album' ? 'album' : 'track';
    byId.set('spotify', {
      id: 'spotify',
      label: 'Spotify',
      url: `https://open.spotify.com/${spPath}/${rawSpotifyId}`
    });
  }

  // 3. Strict-matched Apple Music URL (reuses precomputed match to avoid double iTunes calls)
  const appleMatch = precomputedAppleMatch || (await fetchStrictAppleMusicMatch({ kind, title, creator }));
  if (appleMatch && appleMatch.url) {
    byId.set('apple', { id: 'apple', label: 'Apple Music', url: appleMatch.url });
  }

  // 4. Optional server-side managed resolver (only when env vars are set)
  if (!byId.has('spotify') || !byId.has('apple')) {
    const seedUrl = byId.get('ytmusic')?.url || byId.get('spotify')?.url || '';
    const extraLinks = await fetchOptionalResolverLinks(seedUrl);
    for (const item of extraLinks) {
      if (!byId.has(item.id)) byId.set(item.id, item);
    }
  }

  return Array.from(byId.values());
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
      return { badge: 'SONG', fallbackTitle: 'Listen in Cadence Music', cta: 'Play in Cadence Music' };
    case 'album':
      return { badge: 'ALBUM', fallbackTitle: 'Album on Cadence Music', cta: 'Open Album in Cadence Music' };
    case 'artist':
      return { badge: 'ARTIST', fallbackTitle: 'Artist on Cadence Music', cta: 'Open Artist in Cadence Music' };
    case 'playlist':
      return { badge: 'PLAYLIST', fallbackTitle: 'Playlist on Cadence Music', cta: 'Open Playlist in Cadence Music' };
    case 'p':
      return { badge: 'SHARED PLAYLIST', fallbackTitle: 'Curated Cadence Playlist', cta: 'Open Playlist in Cadence' };
    case 'e':
      return { badge: 'EPISODE', fallbackTitle: 'Podcast Episode on Cadence', cta: 'Play Episode in Cadence' };
    case 'm':
      return { badge: 'CURATED MIX', fallbackTitle: 'Personalized Mix', cta: 'Open Mix in Cadence Music' };
    case 's': {
      const isChannel = slug.startsWith('ytch:') || slug.startsWith('ch/');
      const isBook = slug.startsWith('yts:') || slug.startsWith('rss:');
      if (isChannel) return { badge: 'PODCAST', fallbackTitle: 'Podcast & Creator', cta: 'Open Podcast in Cadence' };
      if (isBook) return { badge: 'AUDIOBOOK', fallbackTitle: 'Audiobook Series', cta: 'Open in Cadence' };
      return { badge: 'SERIES', fallbackTitle: 'Podcast Series', cta: 'Open Series in Cadence' };
    }
    default:
      return { badge: 'CADENCE MUSIC', fallbackTitle: 'Cadence Music', cta: 'Open Cadence Music' };
  }
}

module.exports = async (req, res) => {
  const host = req.headers['x-forwarded-host'] || req.headers.host || 'cadenceplay.vercel.app';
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
  let imageUrl = isSafeHttpsUrl(imgParam) ? imgParam.trim() : '';
  feedUrl = isSafeHttpsUrl(feedUrl) ? feedUrl.trim() : '';
  let description = 'Open directly in Cadence Music for ad-free streaming, Canvas, synced lyrics, video podcasts, and offline playback.';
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
      if (!imageUrl && isSafeHttpsUrl(shortRow.image_url)) imageUrl = shortRow.image_url.trim();
      if (!feedUrl && isSafeHttpsUrl(shortRow.feed_url)) feedUrl = shortRow.feed_url.trim();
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
      if (!imageUrl && isSafeHttpsUrl(dbRow.cover_url)) imageUrl = dbRow.cover_url.trim();
      tracks = Array.isArray(dbRow.tracks_json) ? dbRow.tracks_json : [];
      const itemWord = tracks.length === 1 ? 'track' : 'tracks';
      const descPart = dbRow.description ? `${dbRow.description} • ` : '';
      description = `${descPart}${tracks.length} ${itemWord} curated by ${creator}.`;
    } else if (compact) {
      title = title || compact.n || meta.fallbackTitle;
      creator = creator || compact.c || 'Cadence Listener';
      if (!imageUrl && isSafeHttpsUrl(compact.img)) imageUrl = compact.img.trim();
      tracks = Array.isArray(compact.tr) ? compact.tr : [];
      const itemWord = tracks.length === 1 ? 'track' : 'tracks';
      description = `${tracks.length} ${itemWord} curated by ${creator}. Open to save a copy to your Library.`;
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
      if (!imageUrl && isSafeHttpsUrl(discEp.thumbnail_url)) imageUrl = discEp.thumbnail_url.trim();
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
      if (!imageUrl && isSafeHttpsUrl(discSeries.artwork_url)) imageUrl = discSeries.artwork_url.trim();
    }
  }

  let isSquareArtwork = false;
  let precomputedAppleMatch = null;

  // Resolve Spotify playlists / albums / artists / tracks directly via public oEmbed (zero auth)
  if ((kind === 'playlist' || kind === 'p' || kind === 'album' || kind === 'artist' || kind === 'song') && (!title || !imageUrl)) {
    const spCandidate = String(resolvedSlug || rawSlug || '').replace(/^SP_(?:ALB_|ART_)?/i, '').trim();
    if (/^[A-Za-z0-9]{22}$/.test(spCandidate)) {
      const sp = await fetchSpotifyOembed(kind, spCandidate);
      if (sp) {
        if (!title && sp.title) title = sp.title;
        if (!imageUrl && sp.thumbnailUrl) {
          imageUrl = sp.thumbnailUrl;
          isSquareArtwork = true;
        }
      }
    }
  }

  let ytFallbackThumb = '';
  if ((kind === 'song' || kind === 'e' || kind === 's') && rawSlug) {
    const rawVid = resolvedSlug.replace(/^ytv:/, '').replace(/^ytc_ep:/, '').split(':')[0];
    const isYtId = (kind === 'song' || resolvedSlug.startsWith('ytv:') || resolvedSlug.startsWith('ytc_ep:')) &&
      /^[A-Za-z0-9_-]{11}$/.test(rawVid);
    if (isYtId) {
      if (!title || !creator) {
        const oe = await fetchYoutubeOembed(rawVid);
        if (oe) {
          title = title || oe.title || '';
          creator = creator || cleanArtistDisplay(oe.author_name || '');
        }
      }
      // Never use YouTube's 4:3 hqdefault.jpg (it has baked-in black bars top & bottom!)
      if (!imageUrl) {
        ytFallbackThumb = await fetchCleanYoutubeThumb(rawVid);
        imageUrl = ytFallbackThumb;
      }
      // For songs, use iTunes artwork ONLY when the match is unambiguous so we never swap a collab cover.
      if (kind === 'song' && title && creator) {
        precomputedAppleMatch = await fetchStrictAppleMusicMatch({ kind: 'song', title, creator });
        const wantNormArtist = normalizeMatchText(creator);
        const gotNormArtist = precomputedAppleMatch ? normalizeMatchText(precomputedAppleMatch.artistName) : '';
        const isExactUnambiguousArtist =
          Boolean(precomputedAppleMatch) &&
          (gotNormArtist === wantNormArtist ||
            (wantNormArtist.split(' ').length >= 2 && gotNormArtist.startsWith(wantNormArtist)));
        if (isExactUnambiguousArtist && precomputedAppleMatch.artworkUrl && (!imageUrl || imageUrl === ytFallbackThumb)) {
          imageUrl = precomputedAppleMatch.artworkUrl;
          isSquareArtwork = true;
        }
      }
    }
  }

  creator = cleanArtistDisplay(creator);

  if (!title) {
    if (resolvedSlug && !isOpaqueId(resolvedSlug)) {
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
      if (meta.badge === 'PODCAST' || meta.badge === 'CHANNEL') return 'Podcast';
      if (meta.badge === 'AUDIOBOOK') return 'Audiobook';
      return 'Series';
    }
    if (kind === 'p' || kind === 'playlist') {
      return tracks.length > 0 ? `Playlist · ${tracks.length} ${tracks.length === 1 ? 'track' : 'tracks'}` : 'Playlist';
    }
    if (kind === 'm') return 'Curated Mix';
    if (kind === 'song') return 'Song';
    if (kind === 'album') return 'Album';
    if (kind === 'artist') return 'Artist';
    return 'Cadence Music';
  })();

  if (extra.quote) {
    description = `“${String(extra.quote).slice(0, 140)}” — ${creator || title || 'Cadence Music'}`;
  } else if (kind === 'p' && tracks.length > 0) {
    description = `${creator || 'Cadence Music'} · ${tracks.length} ${tracks.length === 1 ? 'track' : 'tracks'}`;
  } else if (creator && creator.toLowerCase() !== `${typeLabel.toLowerCase()} on cadence music`) {
    description = `${creator} · ${typeLabel}`;
  } else {
    description = `${typeLabel} · Cadence Music`;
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
  cleanedSearchParams.delete('v');
  cleanedSearchParams.delete('list');
  // Strip unsafe image URLs so schemes like javascript: never enter intent:// deep links
  if (cleanedSearchParams.has('img') && !isSafeHttpsUrl(cleanedSearchParams.get('img') || '')) {
    cleanedSearchParams.delete('img');
  }
  const querySuffix = cleanedSearchParams.toString() ? `?${cleanedSearchParams.toString()}` : '';
  const safeSlugPath = rawSlug.split('/').filter(Boolean).map(encodeURIComponent).join('/');
  const canonicalUrl = (() => {
    if (kind === 'song') return `${proto}://${host}/watch?v=${encodeURIComponent(rawSlug)}${querySuffix ? `&${querySuffix.slice(1)}` : ''}`;
    if (kind === 'playlist') return `${proto}://${host}/playlist?list=${encodeURIComponent(rawSlug)}`;
    if (kind === 'album' || kind === 'artist') return `${proto}://${host}/${kind}/${safeSlugPath}`;
    if (kind) return `${proto}://${host}/${kind}/${safeSlugPath}${querySuffix}`;
    return `${proto}://${host}/`;
  })();

  // Route ALL links to Cadence Music (com.oshostream.music) with graceful fallback to /download
  const targetPkg = 'com.oshostream.music';
  const fallbackUrl = encodeURIComponent(`${proto}://${host}/download`);
  const intentUrl = canonicalUrl.startsWith('https://')
    ? `intent://${canonicalUrl.slice('https://'.length)}#Intent;scheme=https;package=${targetPkg};S.browser_fallback_url=${fallbackUrl};end`
    : `${proto}://${host}/download`;

  const ogParams = new URLSearchParams();
  if (title) ogParams.set('title', title);
  if (creator) ogParams.set('creator', creator);
  ogParams.set('badge', meta.badge);
  if (imageUrl) ogParams.set('img', imageUrl);
  if (atParam) ogParams.set('at', atParam);
  else if (tParam) ogParams.set('t', tParam);
  const platformLinks = wantsJson
    ? []
    : await resolveVerifiedPlatformLinks({ kind, rawSlug, resolvedSlug, title, creator, extra, precomputedAppleMatch });

  const platformLinksHtml = platformLinks.length > 0
    ? `<div class="platforms">
        <div class="platforms-label">Also available on</div>
        <div class="platforms-row">
          ${platformLinks.map((p) => `<a class="platform-pill" href="${escapeHtml(p.url)}" target="_blank" rel="noopener noreferrer">${escapeHtml(p.label)}</a>`).join('')}
        </div>
      </div>`
    : '';

  const ogCardUrl = kind ? `${proto}://${host}/api/og?${ogParams.toString()}` : '';

  // Use crisp full-bleed square artwork for Messaging apps (exact Spotify parity, zero black bars!).
  // If a YouTube 16:9 Art Track thumb is used for a song, center-crop it cleanly to 600x600 via /api/og?mode=cover.
  const useRenderedOgBanner = Boolean(ogCardUrl && (extra.quote || !imageUrl));
  const needsSquareCrop =
    !useRenderedOgBanner &&
    !isSquareArtwork &&
    kind === 'song' &&
    Boolean(imageUrl) &&
    /^https:\/\/i\.ytimg\.com\//i.test(imageUrl);
  const previewImageUrl = useRenderedOgBanner
    ? ogCardUrl
    : needsSquareCrop
      ? `${proto}://${host}/api/og?mode=cover&img=${encodeURIComponent(imageUrl)}`
      : imageUrl;
  const ogIsSquare = !useRenderedOgBanner && (isSquareArtwork || needsSquareCrop);
  const ogImageTag = previewImageUrl
    ? useRenderedOgBanner
      ? `<meta property="og:image" content="${escapeHtml(previewImageUrl)}" />
       <meta property="og:image:width" content="1200" />
       <meta property="og:image:height" content="630" />
       <meta name="twitter:image" content="${escapeHtml(previewImageUrl)}" />`
      : ogIsSquare
        ? `<meta property="og:image" content="${escapeHtml(previewImageUrl)}" />
       <meta property="og:image:width" content="600" />
       <meta property="og:image:height" content="600" />
       <meta name="twitter:image" content="${escapeHtml(previewImageUrl)}" />`
        : `<meta property="og:image" content="${escapeHtml(previewImageUrl)}" />
       <meta name="twitter:image" content="${escapeHtml(previewImageUrl)}" />`
    : '';
  const twitterCardType = useRenderedOgBanner ? 'summary_large_image' : 'summary';

  const trackListHtml = tracks.length > 0
    ? `<div class="tracks">
        <div class="tracks-label">Playlist preview (${tracks.length})</div>
        ${tracks.slice(0, 6).map((tr, idx) => {
          const tTitle = escapeHtml(tr.t || tr.episodeTitle || tr.title || `Track ${idx + 1}`);
          const tCreator = escapeHtml(tr.s || tr.seriesTitle || tr.creatorName || '');
          return `<div class="track-row"><span class="idx">${idx + 1}</span><div class="tmeta"><div class="ttitle">${tTitle}</div>${tCreator ? `<div class="tsub">${tCreator}</div>` : ''}</div></div>`;
        }).join('')}
        ${tracks.length > 6 ? `<div class="more-tracks">+ ${tracks.length - 6} more inside Cadence Music</div>` : ''}
      </div>`
    : '';

  const playWaveSvg = `<svg viewBox="0 0 100 100" width="24" height="24" fill="none" aria-hidden="true"><path d="M10,16.5 C10,7.2 20.1,1.6 28.1,6.3 L85.5,39.7 C87.8,41.0 89.4,42.8 90.2,44.8 C75.2,52.8 64.5,60.5 52.8,56.5 C40.5,52.2 31.5,36.8 10,44.5 Z" fill="#a855f7"/><path d="M10,54.8 C30.8,46.8 40.2,61.6 53.0,66.2 C66.2,70.9 77.2,62.4 90.8,53.8 C90.4,56.8 88.6,59.6 85.5,61.4 L28.1,94.7 C20.1,99.4 10,93.8 10,84.5 Z" fill="#1ed760"/></svg>`;
  const artClass = kind === 'artist' ? 'art art-round' : (kind === 'song' || kind === 'e' ? 'art art-wide' : 'art art-square');

  const html = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover" />
  <meta name="theme-color" content="#09080e" />
  <title>${escapeHtml(title)} — Cadence Music</title>
  <meta name="description" content="${escapeHtml(description)}" />
  <meta property="og:site_name" content="Cadence Music" />
  <meta property="og:type" content="website" />
  <meta property="og:title" content="${escapeHtml(title)}" />
  <meta property="og:description" content="${escapeHtml(description)}" />
  <meta property="og:url" content="${escapeHtml(canonicalUrl)}" />
  ${ogImageTag}
  <meta name="twitter:card" content="${twitterCardType}" />
  <meta name="twitter:title" content="${escapeHtml(title)}" />
  <meta name="twitter:description" content="${escapeHtml(description)}" />
  <link rel="icon" type="image/svg+xml" href="/icon.svg" />
  <link rel="apple-touch-icon" href="/icon.svg" />
  <link rel="preconnect" href="https://fonts.googleapis.com" />
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
  <link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap" rel="stylesheet" />
  <style>
    :root {
      color-scheme: dark;
      --bg: #09080e;
      --card: rgba(15, 13, 24, 0.84);
      --line: rgba(192, 132, 252, 0.22);
      --line-soft: rgba(255, 255, 255, 0.08);
      --ink: #ffffff;
      --muted: #a6a0b8;
      --accent: #1ed760;
      --violet: #a855f7;
      --lavender: #c084fc;
    }
    * { box-sizing: border-box; margin: 0; padding: 0; }
    html { background: var(--bg); }
    body {
      position: relative;
      min-height: 100svh;
      font-family: 'Plus Jakarta Sans', -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
      background: var(--bg);
      color: var(--ink);
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      padding: 20px 16px;
      overflow-x: clip;
      -webkit-font-smoothing: antialiased;
    }
    .skip-link {
      position: fixed;
      top: 12px;
      left: 12px;
      z-index: 50;
      background: var(--accent);
      color: #000;
      font-size: 14px;
      font-weight: 700;
      padding: 10px 16px;
      border-radius: 9999px;
      text-decoration: none;
      transform: translateY(-220%);
    }
    .skip-link:focus-visible { transform: translateY(0); outline: 3px solid #fff; outline-offset: 2px; }
    :where(a, button):focus-visible { outline: 3px solid var(--accent); outline-offset: 3px; }
    .sr-status {
      position: fixed;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip-path: inset(50%);
      white-space: nowrap;
    }
    .ambient-bg {
      position: fixed;
      inset: -40px;
      z-index: 0;
      overflow: hidden;
      pointer-events: none;
    }
    .ambient-bg img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      filter: blur(56px) saturate(1.35);
      opacity: 0.34;
      transform: scale(1.16);
    }
    .ambient-fallback {
      width: 100%;
      height: 100%;
      background:
        radial-gradient(circle at 22% 24%, rgba(168, 85, 247, 0.34), transparent 52%),
        radial-gradient(circle at 78% 74%, rgba(30, 215, 96, 0.18), transparent 50%),
        var(--bg);
    }
    .ambient-scrim {
      position: absolute;
      inset: 0;
      background: linear-gradient(
        180deg,
        rgba(18, 18, 18, 0.38) 0%,
        rgba(18, 18, 18, 0.62) 48%,
        rgba(18, 18, 18, 0.88) 82%,
        #09080e 100%
      );
    }
    .card {
      position: relative;
      z-index: 1;
      width: 100%;
      max-width: 430px;
      background: var(--card);
      border: 1px solid var(--line);
      border-radius: 28px;
      padding: 22px;
      backdrop-filter: blur(28px);
      -webkit-backdrop-filter: blur(28px);
      box-shadow: 0 32px 84px rgba(0, 0, 0, 0.72), 0 0 64px rgba(168, 85, 247, 0.14), inset 0 1px 0 rgba(255, 255, 255, 0.14);
    }
    .brand {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      margin-bottom: 18px;
    }
    .brand-link {
      display: inline-flex;
      align-items: center;
      gap: 9px;
      text-decoration: none;
      color: var(--ink);
      font-size: 15px;
      font-weight: 700;
      letter-spacing: -0.02em;
    }
    .kind-label {
      font-size: 12px;
      font-weight: 600;
      color: var(--muted);
    }
    .art-wrap {
      position: relative;
      margin-bottom: 18px;
      display: flex;
      justify-content: center;
    }
    .art {
      display: block;
      object-fit: cover;
      background: #242424;
      border: 1px solid rgba(255, 255, 255, 0.12);
      box-shadow: 0 20px 44px rgba(10, 6, 28, 0.55);
    }
    .art-wide { width: 100%; aspect-ratio: 16 / 9; border-radius: 18px; }
    .art-square { width: 100%; max-width: 280px; aspect-ratio: 1 / 1; border-radius: 18px; }
    .art-round { width: 196px; height: 196px; border-radius: 9999px; }
    h1 {
      font-size: clamp(22px, 5.2vw, 26px);
      font-weight: 800;
      line-height: 1.18;
      letter-spacing: -0.03em;
      color: #ffffff;
      margin-bottom: 6px;
      overflow-wrap: break-word;
    }
    .creator {
      font-size: 15px;
      font-weight: 600;
      color: #e6e2f2;
      margin-bottom: 10px;
    }
    .time-chip {
      display: inline-flex;
      align-items: center;
      margin-bottom: 12px;
      font-size: 12.5px;
      font-weight: 700;
      color: #000000;
      background: var(--accent);
      padding: 5px 12px;
      border-radius: 9999px;
      font-variant-numeric: slashed-zero tabular-nums;
    }
    .desc {
      font-size: 14px;
      line-height: 1.55;
      color: var(--muted);
      margin-bottom: 18px;
    }
    .tracks {
      background: rgba(18, 18, 18, 0.42);
      border: 1px solid var(--line-soft);
      border-radius: 16px;
      padding: 12px 14px;
      margin-bottom: 18px;
    }
    .tracks-label {
      font-size: 12px;
      font-weight: 700;
      color: var(--muted);
      margin-bottom: 8px;
      font-variant-numeric: slashed-zero tabular-nums;
    }
    .track-row {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 7px 0;
      border-bottom: 1px solid rgba(255, 255, 255, 0.05);
    }
    .track-row:last-child { border-bottom: none; }
    .idx {
      width: 20px;
      font-size: 12px;
      font-weight: 700;
      color: var(--accent);
      text-align: center;
      font-variant-numeric: slashed-zero tabular-nums;
      flex-shrink: 0;
    }
    .tmeta { min-width: 0; flex: 1; }
    .ttitle {
      font-size: 13.5px;
      font-weight: 600;
      color: var(--ink);
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
    .tsub {
      font-size: 12px;
      color: var(--muted);
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
    .more-tracks {
      font-size: 12.5px;
      font-weight: 600;
      color: var(--accent);
      padding-top: 8px;
    }
    .btn-primary {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      width: 100%;
      min-height: 50px;
      border-radius: 9999px;
      background: var(--accent);
      color: #000000;
      text-decoration: none;
      font-size: 15px;
      font-weight: 800;
      margin-bottom: 10px;
      transition: transform 150ms ease, filter 150ms ease;
    }
    .btn-primary:hover { filter: brightness(1.06); }
    .btn-primary:active { transform: scale(0.98); }
    .sec-row {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 10px;
    }
    .btn-sec {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 6px;
      width: 100%;
      min-height: 44px;
      border-radius: 9999px;
      border: 1px solid var(--line);
      background: rgba(255, 255, 255, 0.04);
      color: var(--ink);
      font-family: inherit;
      font-size: 13.5px;
      font-weight: 600;
      text-decoration: none;
      cursor: pointer;
      transition: background 150ms ease, border-color 150ms ease;
    }
    .btn-sec:hover { background: rgba(255, 255, 255, 0.1); border-color: rgba(255, 255, 255, 0.28); }
    .foot {
      margin-top: 18px;
      padding-top: 14px;
      border-top: 1px solid var(--line-soft);
      text-align: center;
      font-size: 12.5px;
      color: var(--muted);
      line-height: 1.5;
    }
    .foot-links {
      margin-top: 8px;
      display: flex;
      justify-content: center;
      flex-wrap: wrap;
      gap: 16px;
    }
    .foot-links a {
      color: var(--accent);
      text-decoration: none;
      font-weight: 600;
    }
    .foot-links a.muted-link { color: var(--lavender); }
    .platforms {
      margin-top: 14px;
      padding-top: 12px;
      border-top: 1px solid var(--line-soft);
      text-align: center;
    }
    .platforms-label {
      font-size: 11.5px;
      font-weight: 600;
      color: var(--muted);
      margin-bottom: 8px;
    }
    .platforms-row {
      display: flex;
      justify-content: center;
      flex-wrap: wrap;
      gap: 8px;
    }
    .platform-pill {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      padding: 6px 12px;
      border-radius: 9999px;
      border: 1px solid var(--line-soft);
      background: rgba(255, 255, 255, 0.05);
      color: var(--ink);
      font-size: 12px;
      font-weight: 600;
      text-decoration: none;
      transition: background 150ms ease, border-color 150ms ease;
    }
    .platform-pill:hover { background: rgba(255, 255, 255, 0.12); border-color: rgba(255, 255, 255, 0.25); }
    @media (prefers-reduced-motion: reduce) {
      .btn-primary, .btn-sec { transition: none; }
    }
  </style>
</head>
<body>
  <a href="#share-heading" class="skip-link">Skip to main content</a>
  <span class="sr-status" role="status" aria-live="polite" data-status></span>

  <div class="ambient-bg" aria-hidden="true">
    ${imageUrl ? `<img src="${escapeHtml(imageUrl)}" alt="" />` : '<div class="ambient-fallback"></div>'}
    <div class="ambient-scrim"></div>
  </div>

  <main class="card">
    <div class="brand">
      <a class="brand-link" href="/">
        ${playWaveSvg}
        <span>Cadence Music</span>
      </a>
      <span class="kind-label">${escapeHtml(meta.badge.charAt(0) + meta.badge.slice(1).toLowerCase())}</span>
    </div>

    ${imageUrl ? `<div class="art-wrap"><img class="${artClass}" src="${escapeHtml(imageUrl)}" alt="${escapeHtml(title)}" /></div>` : ''}

    <h1 id="share-heading" tabindex="-1">${escapeHtml(title)}</h1>
    ${creator ? `<div class="creator">${escapeHtml(creator)}</div>` : ''}
    ${timeChip ? `<div class="time-chip">${escapeHtml(timeChip)}</div>` : ''}
    <p class="desc">${escapeHtml(description)}</p>

    ${trackListHtml}

    <a class="btn-primary" href="${escapeHtml(intentUrl)}">${escapeHtml(meta.cta)}</a>
    <div class="sec-row">
      <button type="button" class="btn-sec" data-copy-url="${escapeHtml(canonicalUrl)}">${timeChip ? escapeHtml('Copy at ' + formatMs(tsMs)) : 'Copy link'}</button>
      <a class="btn-sec" href="/download">Download APK</a>
    </div>
    ${timeChip ? `<div style="margin-top:8px;"><button type="button" class="btn-sec" data-copy-url="${escapeHtml(canonicalUrl.split('?')[0] + (reqUrl.searchParams.get('v') ? '?v=' + reqUrl.searchParams.get('v') : ''))}">Copy link without timestamp</button></div>` : ''}

    ${platformLinksHtml}

    <div class="foot">
      Tap Play on Android to open straight inside Cadence Music.
      <div class="foot-links">
        <a href="/verify" class="muted-link">Link not opening?</a>
        <a href="/">Explore Cadence Music →</a>
      </div>
    </div>
  </main>

  <script>
    (function () {
      var btns = document.querySelectorAll('[data-copy-url]');
      var status = document.querySelector('[data-status]');
      if (!btns || !btns.length) return;
      btns.forEach(function (btn) {
        btn.addEventListener('click', function () {
          var url = btn.getAttribute('data-copy-url') || window.location.href;
          if (!navigator.clipboard) return;
          navigator.clipboard.writeText(url).then(function () {
            var prev = btn.textContent;
            btn.textContent = 'Copied';
            if (status) status.textContent = 'Share link copied to clipboard.';
            setTimeout(function () { btn.textContent = prev; }, 1800);
          }).catch(function () {
            if (status) status.textContent = 'Could not copy share link.';
          });
        });
      });
    })();
  </script>
</body>
</html>`;

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.setHeader('Cache-Control', 'public, s-maxage=120, stale-while-revalidate=600');
  res.status(200).send(html);
};
