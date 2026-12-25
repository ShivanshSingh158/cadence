const crypto = require('crypto');

const SUPABASE_URL = process.env.SUPABASE_URL || 'https://rjehzqrubwrenyctfjcf.supabase.co';
const SUPABASE_KEY =
  process.env.SUPABASE_SERVICE_ROLE_KEY ||
  process.env.SUPABASE_ANON_KEY ||
  'sb_publishable_02elDc5wKOpU54YOf3yDxw_spoZb7Dy';

const ALPHABET = 'abcdefghjkmnpqrstuvwxyz23456789';
const DIGITS = '23456789';

function deterministicCode(kind, slug, idempotencyKey = '') {
  const seed = idempotencyKey
    ? `cadence_sl_idem:${kind}:${idempotencyKey}`
    : `cadence_sl:${kind}:${slug.trim()}`;
  const hash = crypto
    .createHash('sha256')
    .update(seed)
    .digest();
  let out = '';
  for (let i = 0; i < 8; i++) {
    out += ALPHABET[hash[i] % ALPHABET.length];
  }
  if (!/[2-9]/.test(out)) {
    out = DIGITS[hash[8] % DIGITS.length] + out.slice(1);
  }
  return out;
}

async function readJsonBody(req) {
  if (req.body && typeof req.body === 'object') return req.body;
  const chunks = [];
  for await (const ch of req) {
    chunks.push(typeof ch === 'string' ? Buffer.from(ch) : ch);
  }
  const raw = Buffer.concat(chunks).toString('utf8').trim();
  if (!raw) return {};
  return JSON.parse(raw);
}

module.exports = async (req, res) => {
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  let payload;
  try {
    payload = await readJsonBody(req);
  } catch {
    res.status(400).json({ error: 'Invalid JSON body' });
    return;
  }

  const kind = String(payload.kind || '').toLowerCase().trim();
  const slug = String(payload.slug || '').trim();
  if (!['e', 's', 'p', 'm'].includes(kind) || !slug) {
    res.status(400).json({ error: 'Invalid kind or slug' });
    return;
  }

  const idempotencyKey = String(req.headers['idempotency-key'] || '').trim().slice(0, 128);
  const requestedCode = String(payload.preferredCode || '').trim().toLowerCase();
  const shortCode = /^[a-z0-9]{6,16}$/.test(requestedCode)
    ? requestedCode
    : deterministicCode(kind, slug, idempotencyKey);

  const row = {
    short_code: shortCode,
    kind,
    target_slug: slug.slice(0, 260),
    series_slug: String(payload.seriesSlug || '').trim().slice(0, 200),
    title: String(payload.title || '').trim().slice(0, 140),
    creator: String(payload.creator || '').trim().slice(0, 90),
    image_url: String(payload.imageUrl || '').trim().slice(0, 360),
    feed_url: String(payload.feedUrl || '').trim().slice(0, 360),
    extra_json: payload.extra && typeof payload.extra === 'object' ? payload.extra : {},
    created_at: Date.now()
  };

  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 3200);
    const resp = await fetch(`${SUPABASE_URL}/rest/v1/share_links?on_conflict=short_code`, {
      method: 'POST',
      headers: {
        apikey: SUPABASE_KEY,
        Authorization: `Bearer ${SUPABASE_KEY}`,
        'Content-Type': 'application/json',
        Prefer: 'resolution=ignore-duplicates,return=minimal'
      },
      body: JSON.stringify([row]),
      signal: controller.signal
    });
    clearTimeout(timer);

    if (!resp.ok && resp.status !== 409) {
      const errText = await resp.text().catch(() => '');
      res.status(502).json({ error: 'Registry write failed', detail: errText.slice(0, 160) });
      return;
    }

    const host = req.headers['x-forwarded-host'] || req.headers.host || 'cadenceplay.vercel.app';
    const proto = req.headers['x-forwarded-proto'] || 'https';
    res.status(200).json({
      shortCode,
      url: `${proto}://${host}/${kind}/${shortCode}`
    });
  } catch (err) {
    res.status(504).json({ error: 'Upstream timeout', detail: String(err && err.message || err) });
  }
};
