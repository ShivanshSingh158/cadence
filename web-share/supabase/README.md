# Supabase & Vercel Security Migration Guide

## 1. Set Environment Variables in Vercel
In **Vercel Dashboard → Project (`cadence-share` / `cadenceplay`) → Settings → Environment Variables**, add:

- `SUPABASE_URL` — `https://<your-project>.supabase.co`
- `SUPABASE_ANON_KEY` — your publishable/anon key (used by `/api/share` for read-only lookups)
- `SUPABASE_SERVICE_ROLE_KEY` — your service role key (server-only, used by `/api/shorten` so anonymous clients cannot mutate `share_links` directly)
- `REQUIRE_ENV_KEYS` — set to `1` once the three variables above are saved and deployed (disables fallback literals cleanly with zero downtime)

## 2. Apply Row-Level Security (RLS)
Open **Supabase Dashboard → SQL Editor**, paste and run [rls_hardening.sql](./rls_hardening.sql).
This locks down `share_links`, `shared_playlists`, `discovery_catalog`, and `discovery_episodes` to least-privilege access (`SELECT` only for `anon`; writes only via `/api/shorten` using `SUPABASE_SERVICE_ROLE_KEY`).

## 3. Redeploy
Trigger a redeploy in Vercel (or push to `main`). Verify:
- `GET https://cadenceplay.vercel.app/api/version` returns `200`.
- `POST https://cadenceplay.vercel.app/api/shorten` with valid JSON returns `200` and short link URL.
