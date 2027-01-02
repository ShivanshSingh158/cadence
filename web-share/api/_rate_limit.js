const localBuckets = new Map();

function checkMemoryLimit(key, windowMs, maxHits) {
  const now = Date.now();
  const hits = (localBuckets.get(key) || []).filter((t) => now - t < windowMs);
  if (hits.length >= maxHits) {
    localBuckets.set(key, hits);
    return false;
  }
  hits.push(now);
  localBuckets.set(key, hits);
  if (localBuckets.size > 2000) {
    for (const [k, v] of localBuckets) {
      if (v.every((t) => now - t >= windowMs)) localBuckets.delete(k);
    }
  }
  return true;
}

/**
 * Cross-region atomic distributed rate limiter backed by Supabase Postgres RPC
 * (`check_and_increment_rate_limit`), with graceful bounded in-memory fallback
 * if the RPC hasn't been applied yet or momentarily times out.
 */
async function checkDistributedRateLimit({
  supabaseUrl,
  supabaseKey,
  bucket,
  windowSec,
  maxHits,
  timeoutMs = 1200,
}) {
  const safeWindowSec = Math.max(1, Number(windowSec) || 60);
  const safeMaxHits = Math.max(1, Number(maxHits) || 10);

  if (supabaseUrl && supabaseKey) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    const authHeaders = supabaseKey.startsWith('eyJ')
      ? { apikey: supabaseKey, Authorization: `Bearer ${supabaseKey}` }
      : { apikey: supabaseKey };
    try {
      const resp = await fetch(`${supabaseUrl}/rest/v1/rpc/check_and_increment_rate_limit`, {
        method: 'POST',
        headers: {
          ...authHeaders,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          p_bucket: String(bucket).slice(0, 128),
          p_window_sec: safeWindowSec,
          p_max_hits: safeMaxHits,
        }),
        signal: controller.signal,
      });
      if (resp.ok) {
        const allowed = await resp.json();
        if (typeof allowed === 'boolean') return allowed;
      }
    } catch {
      // Fall back gracefully to local bounded window so brief RPC hiccups don't block valid users
    } finally {
      clearTimeout(timer);
    }
  }

  return checkMemoryLimit(bucket, safeWindowSec * 1000, safeMaxHits);
}

/** Opportunistic best-effort cleanup of expired rate-limit rows (1% sample rate). */
async function maybePurgeExpiredRateLimits({ supabaseUrl, supabaseKey }) {
  if (!supabaseUrl || !supabaseKey || Math.random() >= 0.01) return;
  const authHeaders = supabaseKey.startsWith('eyJ')
    ? { apikey: supabaseKey, Authorization: `Bearer ${supabaseKey}` }
    : { apikey: supabaseKey };
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 1500);
    await fetch(`${supabaseUrl}/rest/v1/rpc/purge_expired_rate_limits`, {
      method: 'POST',
      headers: {
        ...authHeaders,
        'Content-Type': 'application/json',
      },
      body: '{}',
      signal: controller.signal,
    });
    clearTimeout(timer);
  } catch {
    // Non-fatal
  }
}

module.exports = {
  checkDistributedRateLimit,
  maybePurgeExpiredRateLimits,
};
