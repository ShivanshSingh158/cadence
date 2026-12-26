const SUPABASE_URL = process.env.SUPABASE_URL || 'https://rjehzqrubwrenyctfjcf.supabase.co';
const SUPABASE_ANON_KEY = process.env.SUPABASE_ANON_KEY || 'sb_publishable_02elDc5wKOpU54YOf3yDxw_spoZb7Dy';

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
  const host = req.headers['x-forwarded-host'] || req.headers.host || 'cadenceplay.vercel.app';
  const proto = req.headers['x-forwarded-proto'] || 'https';
  const reqUrl = new URL(req.url, `${proto}://${host}`);

  const code = (reqUrl.searchParams.get('code') || '').trim();
  let title = (reqUrl.searchParams.get('title') || '').trim();
  let creator = (reqUrl.searchParams.get('creator') || '').trim();
  let badge = (reqUrl.searchParams.get('badge') || 'CADENCE').trim();
  let img = sanitizeOgImageUrl(reqUrl.searchParams.get('img') || '');
  const tsLabel = parseTimestampLabel(reqUrl.searchParams.get('at'), reqUrl.searchParams.get('t'));

  if (code && (!title || !img)) {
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
          img = img || sanitizeOgImageUrl(row.image_url || '');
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

    const logoMark = el(
      'svg',
      { viewBox: '0 0 100 100', width: 38, height: 38, fill: 'none' },
      el('path', {
        d: 'M10,16.5 C10,7.2 20.1,1.6 28.1,6.3 L85.5,39.7 C87.8,41.0 89.4,42.8 90.2,44.8 C75.2,52.8 64.5,60.5 52.8,56.5 C40.5,52.2 31.5,36.8 10,44.5 Z',
        fill: '#1db954'
      }),
      el('path', {
        d: 'M10,54.8 C30.8,46.8 40.2,61.6 53.0,66.2 C66.2,70.9 77.2,62.4 90.8,53.8 C90.4,56.8 88.6,59.6 85.5,61.4 L28.1,94.7 C20.1,99.4 10,93.8 10,84.5 Z',
        fill: '#1ed760'
      })
    );

    const monogramMark = el(
      'svg',
      { viewBox: '0 0 100 100', width: 112, height: 112, fill: 'none' },
      el('path', {
        d: 'M10,16.5 C10,7.2 20.1,1.6 28.1,6.3 L85.5,39.7 C87.8,41.0 89.4,42.8 90.2,44.8 C75.2,52.8 64.5,60.5 52.8,56.5 C40.5,52.2 31.5,36.8 10,44.5 Z',
        fill: '#1db954'
      }),
      el('path', {
        d: 'M10,54.8 C30.8,46.8 40.2,61.6 53.0,66.2 C66.2,70.9 77.2,62.4 90.8,53.8 C90.4,56.8 88.6,59.6 85.5,61.4 L28.1,94.7 C20.1,99.4 10,93.8 10,84.5 Z',
        fill: '#1ed760'
      })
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
          padding: '54px 62px',
          background: 'linear-gradient(135deg, #1b0f35 0%, #09080e 52%, #0a1f17 100%)',
          border: '1px solid rgba(255, 255, 255,0.18)',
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
              letterSpacing: '-0.5px',
              color: '#ffffff'
            }
          },
          logoMark,
          'Cadence Music'
        ),
        el(
          'div',
          {
            style: {
              display: 'flex',
              fontSize: '18px',
              fontWeight: 700,
              letterSpacing: '1.2px',
              color: '#1ed760',
              backgroundColor: 'rgba(29, 185, 84,0.14)',
              border: '1px solid rgba(30, 215, 96,0.28)',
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
            gap: '44px'
          }
        },
        img
          ? el('img', {
              src: img,
              width: 264,
              height: 264,
              style: {
                width: '264px',
                height: '264px',
                borderRadius: '26px',
                objectFit: 'cover',
                border: '1px solid rgba(255, 255, 255,0.24)',
                boxShadow: '0 24px 56px rgba(22, 101, 52,0.34)'
              }
            })
          : el(
              'div',
              {
                style: {
                  width: '248px',
                  height: '248px',
                  borderRadius: '34px',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  background: 'linear-gradient(145deg, #1b1530 0%, #111018 100%)',
                  border: '1px solid rgba(30, 215, 96,0.28)',
                  boxShadow: '0 24px 56px rgba(22, 101, 52,0.32)'
                }
              },
              monogramMark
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
                fontSize: '27px',
                fontWeight: 500,
                color: '#b3b3b3'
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
                    fontSize: '21px',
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
            borderTop: '1px solid rgba(255, 255, 255,0.14)',
            paddingTop: '20px',
            fontSize: '21px',
            color: '#b3b3b3'
          }
        },
        el('span', null, 'Open directly in Cadence Music'),
        el('span', { style: { color: '#1ed760', fontWeight: 700 } }, host)
      )
    );

    const imgResp = new ImageResponse(rootTree, { width: 1200, height: 630 });
    const arrBuf = await imgResp.arrayBuffer();
    res.setHeader('Content-Type', 'image/png');
    res.setHeader('Cache-Control', 'public, s-maxage=3600, stale-while-revalidate=86400');
    res.status(200).send(Buffer.from(arrBuf));
  } catch {
    if (img) {
      res.writeHead(302, { Location: img });
      res.end();
      return;
    }
    res.status(204).end();
  }
};
