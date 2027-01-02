const crypto = require('crypto');
const { resolveSafePublicOrigin } = require('./_admin_auth');
const { checkDistributedRateLimit } = require('./_rate_limit');

const SUPABASE_URL = process.env.SUPABASE_URL || '';
const SUPABASE_ANON_KEY = process.env.SUPABASE_ANON_KEY || '';
const ALLOWED_COVER_HOST =
  /(?:^|\.)(?:ytimg\.com|googleusercontent\.com|mzstatic\.com|scdn\.co|spotifycdn\.com|supabase\.co)$/i;

function isAllowedCoverUrl(rawUrl) {
  if (!rawUrl) return false;
  try {
    const parsed = new URL(rawUrl);
    return parsed.protocol === 'https:' && ALLOWED_COVER_HOST.test(parsed.hostname);
  } catch {
    return false;
  }
}

function el(type, props, ...children) {
  const flat = [];
  for (const c of children) {
    if (Array.isArray(c)) {
      for (const n of c) if (n !== null && n !== undefined && n !== false) flat.push(n);
    } else if (c !== null && c !== undefined && c !== false) {
      flat.push(c);
    }
  }
  const nextProps = Object.assign({}, props || {});
  if (flat.length === 1) nextProps.children = flat[0];
  else if (flat.length > 1) nextProps.children = flat;
  return { type, props: nextProps };
}

function parseTimestampLabel(atParam, tParam) {
  const raw = String(atParam || '').trim().toLowerCase();
  if (raw) {
    const match = raw.match(/^(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?$/);
    if (match && (match[1] || match[2] || match[3])) {
      const h = Number(match[1] || 0);
      const m = Number(match[2] || 0);
      const s = Number(match[3] || 0);
      return h > 0
        ? `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
        : `${m}:${String(s).padStart(2, '0')}`;
    }
  }
  const rawT = Number(tParam || '0');
  const ms = Number.isFinite(rawT) && rawT > 0 ? (rawT < 10_000 ? rawT * 1000 : rawT) : 0;
  if (ms >= 5000) {
    const sec = Math.floor(ms / 1000);
    const h = Math.floor(sec / 3600);
    const m = Math.floor((sec % 3600) / 60);
    const s = sec % 60;
    return h > 0
      ? `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
      : `${m}:${String(s).padStart(2, '0')}`;
  }
  return '';
}

function sanitizeOgImageUrl(rawUrl) {
  const s = String(rawUrl || '').trim();
  if (!s || s.length > 500) return '';
  try {
    const parsed = new URL(s);
    if (parsed.protocol !== 'https:') return '';
    const host = parsed.hostname.toLowerCase();
    if (
      !host ||
      host === 'localhost' ||
      host.endsWith('.local') ||
      host.endsWith('.internal') ||
      /^\d{1,3}(?:\.\d{1,3}){3}$/.test(host) ||
      host.includes(':')
    ) {
      return '';
    }
    return parsed.toString();
  } catch {
    return '';
  }
}

module.exports = async (req, res) => {
  const { host, proto } = resolveSafePublicOrigin(req);
  const reqUrl = new URL(req.url || '/api/og', `${proto}://${host}`);

  const clientIp = String(req.headers?.['x-forwarded-for'] || req.socket?.remoteAddress || 'unknown')
    .split(',')[0]
    .trim();
  const ipHash = crypto.createHash('sha256').update(`og:${process.env.DIAG_INSTALL_SALT || 'ephemeral'}:${clientIp}`).digest('hex').slice(0, 20);
  const rateOk = await checkDistributedRateLimit({
    supabaseUrl: process.env.SUPABASE_URL || '',
    supabaseKey: process.env.SUPABASE_SERVICE_ROLE_KEY || '',
    bucket: `og_m:${ipHash}`,
    windowSec: 60,
    maxHits: 60,
  });
  if (!rateOk) {
    res.setHeader('Retry-After', '60');
    res.status(429).end();
    return;
  }

  const mode = (reqUrl.searchParams.get('mode') || '').trim().toLowerCase();
  const code = (reqUrl.searchParams.get('code') || '').trim();
  let title = (reqUrl.searchParams.get('title') || '').trim();
  let creator = (reqUrl.searchParams.get('creator') || '').trim();
  let badge = (reqUrl.searchParams.get('badge') || 'CADENCE').trim();
  const rawImgParam = sanitizeOgImageUrl(reqUrl.searchParams.get('img') || '');
  let img = isAllowedCoverUrl(rawImgParam) ? rawImgParam : '';
  const tsLabel = parseTimestampLabel(reqUrl.searchParams.get('at'), reqUrl.searchParams.get('t'));

  // Fast full-bleed 600x600 square cover crop (strips YouTube Art Track sidebars & letterbox bars!)
  if (mode === 'cover') {
    if (!img) {
      res.status(400).end();
      return;
    }
    try {
      const ogMod = await import('@vercel/og');
      const ImageResponse = ogMod.ImageResponse || (ogMod.default && ogMod.default.ImageResponse);
      if (!ImageResponse) throw new Error('Missing ImageResponse');
      const coverTree = el(
        'div',
        {
          style: {
            width: '600px',
            height: '600px',
            display: 'flex',
            overflow: 'hidden',
            background: '#09090b'
          }
        },
        el('img', {
          src: img,
          width: 600,
          height: 600,
          style: {
            width: '600px',
            height: '600px',
            objectFit: 'cover'
          }
        })
      );
      const coverResp = new ImageResponse(coverTree, { width: 600, height: 600 });
      const coverBuf = await coverResp.arrayBuffer();
      res.setHeader('Content-Type', 'image/png');
      res.setHeader('Cache-Control', 'public, max-age=86400, s-maxage=604800, stale-while-revalidate=604800');
      res.status(200).send(Buffer.from(coverBuf));
      return;
    } catch {
      res.writeHead(302, { Location: img });
      res.end();
      return;
    }
  }

  if (code && SUPABASE_URL && SUPABASE_ANON_KEY && (!title || !img)) {
    try {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 1800);
      const resp = await fetch(
        `${SUPABASE_URL}/rest/v1/share_links?short_code=eq.${encodeURIComponent(code)}&select=*&limit=1`,
        {
          headers: { apikey: SUPABASE_ANON_KEY, Authorization: `Bearer ${SUPABASE_ANON_KEY}` },
          signal: controller.signal
        }
      );
      clearTimeout(timer);
      if (resp.ok) {
        const rows = await resp.json();
        const row = Array.isArray(rows) ? rows[0] : null;
        if (row) {
          title = title || row.title || '';
          creator = creator || row.creator || '';
          const rowImg = sanitizeOgImageUrl(row.image_url || '');
          img = img || (isAllowedCoverUrl(rowImg) ? rowImg : '');
        }
      }
    } catch {
      // ignore fallback fetch error
    }
  }

  title = (title || 'Cadence Music').slice(0, 88);
  creator = (creator || 'Music, Canvas, synced lyrics & podcasts').slice(0, 60);
  badge = badge.toUpperCase().slice(0, 22);

  try {
    const ogMod = await import('@vercel/og');
    const ImageResponse = ogMod.ImageResponse || (ogMod.default && ogMod.default.ImageResponse);
    if (!ImageResponse) throw new Error('Missing ImageResponse');

    // Unified Cadence Music 4-bar equalizer mark (no legacy purple logo!)
    const eqMarkSmall = el(
      'div',
      { style: { display: 'flex', alignItems: 'center', gap: '4px' } },
      el('div', { style: { width: '5px', height: '14px', borderRadius: '99px', background: '#1ed760' } }),
      el('div', { style: { width: '5px', height: '26px', borderRadius: '99px', background: '#1ed760' } }),
      el('div', { style: { width: '5px', height: '18px', borderRadius: '99px', background: '#1ed760' } }),
      el('div', { style: { width: '5px', height: '28px', borderRadius: '99px', background: '#1ed760' } })
    );

    const eqMarkLarge = el(
      'div',
      { style: { display: 'flex', alignItems: 'center', gap: '12px' } },
      el('div', { style: { width: '16px', height: '46px', borderRadius: '99px', background: '#1ed760' } }),
      el('div', { style: { width: '16px', height: '86px', borderRadius: '99px', background: '#1ed760' } }),
      el('div', { style: { width: '16px', height: '60px', borderRadius: '99px', background: '#1ed760' } }),
      el('div', { style: { width: '16px', height: '94px', borderRadius: '99px', background: '#1ed760' } })
    );

    const rootTree = el(
      'div',
      {
        style: {
          width: '1200px',
          height: '630px',
          display: 'flex',
          flexDirection: 'column',
          justifyContent: 'space-between',
          padding: '56px 96px',
          background: 'linear-gradient(155deg, #163024 0%, #0d1210 52%, #09090b 100%)',
          color: '#ffffff',
          fontFamily: 'sans-serif'
        }
      },
      el(
        'div',
        {
          style: {
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center'
          }
        },
        el(
          'div',
          {
            style: {
              display: 'flex',
              alignItems: 'center',
              gap: '14px',
              fontSize: '28px',
              fontWeight: 700,
              letterSpacing: '-0.3px',
              color: 'rgba(255, 255, 255, 0.94)'
            }
          },
          eqMarkSmall,
          'Cadence Music'
        ),
        el(
          'div',
          {
            style: {
              display: 'flex',
              fontSize: '16px',
              fontWeight: 700,
              letterSpacing: '1.4px',
              color: 'rgba(255, 255, 255, 0.90)',
              backgroundColor: 'rgba(0, 0, 0, 0.30)',
              border: '1px solid rgba(255, 255, 255, 0.16)',
              padding: '8px 18px',
              borderRadius: '999px'
            }
          },
          badge
        )
      ),
      el(
        'div',
        {
          style: {
            display: 'flex',
            alignItems: 'center',
            gap: '48px'
          }
        },
        img
          ? el('img', {
              src: img,
              width: 268,
              height: 268,
              style: {
                width: '268px',
                height: '268px',
                borderRadius: '24px',
                objectFit: 'cover',
                border: '1px solid rgba(255, 255, 255, 0.16)',
                boxShadow: '0 24px 56px rgba(0, 0, 0, 0.52)'
              }
            })
          : el(
              'div',
              {
                style: {
                  width: '252px',
                  height: '252px',
                  borderRadius: '28px',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  background: 'rgba(255, 255, 255, 0.05)',
                  border: '1px solid rgba(255, 255, 255, 0.14)',
                  boxShadow: '0 24px 56px rgba(0, 0, 0, 0.45)'
                }
              },
              eqMarkLarge
            ),
        el(
          'div',
          {
            style: {
              display: 'flex',
              flexDirection: 'column',
              flex: 1,
              gap: '16px'
            }
          },
          el(
            'div',
            {
              style: {
                fontSize: title.length > 46 ? '44px' : '54px',
                fontWeight: 800,
                lineHeight: 1.12,
                letterSpacing: '-1px',
                color: '#ffffff'
              }
            },
            title
          ),
          el(
            'div',
            {
              style: {
                fontSize: '26px',
                fontWeight: 500,
                color: 'rgba(255, 255, 255, 0.72)'
              }
            },
            creator
          ),
          tsLabel
            ? el(
                'div',
                {
                  style: {
                    display: 'flex',
                    alignSelf: 'flex-start',
                    fontSize: '20px',
                    fontWeight: 700,
                    color: '#000000',
                    backgroundColor: '#1ed760',
                    padding: '8px 20px',
                    borderRadius: '999px'
                  }
                },
                `Starts at ${tsLabel}`
              )
            : null
        )
      ),
      el(
        'div',
        {
          style: {
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            borderTop: '1px solid rgba(255, 255, 255, 0.12)',
            paddingTop: '20px',
            fontSize: '20px',
            color: 'rgba(255, 255, 255, 0.62)'
          }
        },
        el('span', null, 'Listen on Cadence Music'),
        el('span', { style: { color: '#1ed760', fontWeight: 700 } }, host)
      )
    );

    const imgResp = new ImageResponse(rootTree, { width: 1200, height: 630 });
    const arrBuf = await imgResp.arrayBuffer();
    res.setHeader('Content-Type', 'image/png');
    res.setHeader('Cache-Control', 'public, max-age=3600, s-maxage=86400, stale-while-revalidate=86400');
    res.status(200).send(Buffer.from(arrBuf));
  } catch {
    if (img && isAllowedCoverUrl(img)) {
      res.writeHead(302, { Location: img });
      res.end();
      return;
    }
    res.status(204).end();
  }
};
