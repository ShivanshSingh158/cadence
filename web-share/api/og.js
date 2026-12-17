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
  const ms = Number(tParam || '0');
  if (Number.isFinite(ms) && ms >= 5000) {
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
  const host = req.headers['x-forwarded-host'] || req.headers.host || 'cadence-share.vercel.app';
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

  title = (title || 'Cadence — Spoken Audio').slice(0, 88);
  creator = (creator || 'Long-form discourses, audiobooks & podcasts').slice(0, 60);
  badge = badge.toUpperCase().slice(0, 22);

  try {
    const ogMod = await import('@vercel/og');
    const ImageResponse = ogMod.ImageResponse || (ogMod.default && ogMod.default.ImageResponse);
    if (!ImageResponse) throw new Error('Missing ImageResponse');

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
          background: 'linear-gradient(145deg, #173430 0%, #0e1315 54%, #090b0c 100%)',
          color: '#f3f6f8',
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
              gap: '12px',
              fontSize: '24px',
              fontWeight: 700,
              letterSpacing: '3px',
              color: '#5eead4'
            }
          },
          'CADENCE'
        ),
        el(
          'div',
          {
            style: {
              display: 'flex',
              fontSize: '18px',
              fontWeight: 700,
              letterSpacing: '2px',
              color: '#a8b7be',
              backgroundColor: 'rgba(255,255,255,0.08)',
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
              width: 260,
              height: 260,
              style: {
                width: '260px',
                height: '260px',
                borderRadius: '22px',
                objectFit: 'cover',
                boxShadow: '0 24px 50px rgba(0,0,0,0.55)'
              }
            })
          : el(
              'div',
              {
                style: {
                  width: '240px',
                  height: '240px',
                  borderRadius: '22px',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  backgroundColor: '#1a2625',
                  color: '#5eead4',
                  fontSize: '64px',
                  fontWeight: 700
                }
              },
              'C'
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
                fontSize: title.length > 46 ? '42px' : '50px',
                fontWeight: 700,
                lineHeight: 1.15,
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
                color: '#b4c0c7'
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
                    color: '#071412',
                    backgroundColor: '#5eead4',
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
            borderTop: '1px solid rgba(255,255,255,0.12)',
            paddingTop: '20px',
            fontSize: '21px',
            color: '#8f9ca4'
          }
        },
        el('span', null, 'Open directly in Cadence'),
        el('span', { style: { color: '#5eead4' } }, host)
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
