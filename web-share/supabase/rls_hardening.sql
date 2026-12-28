-- Cadence Music — Supabase Row-Level Security (RLS) Hardening
-- Run in Supabase Dashboard -> SQL Editor for project rjehzqrubwrenyctfjcf

-- 1) share_links: public read, validated insert only via service_role (or strict anon insert), no update/delete
ALTER TABLE IF EXISTS public.share_links ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "share_links_public_read" ON public.share_links;
CREATE POLICY "share_links_public_read"
  ON public.share_links
  FOR SELECT
  TO anon, authenticated
  USING (true);

DROP POLICY IF EXISTS "share_links_public_insert" ON public.share_links;
DROP POLICY IF EXISTS "share_links_no_anon_update" ON public.share_links;
DROP POLICY IF EXISTS "share_links_no_anon_delete" ON public.share_links;

-- Once SUPABASE_SERVICE_ROLE_KEY is configured in Vercel, /api/shorten writes as service_role
-- (which bypasses RLS safely after rate-limiting & URL validation).
-- Revoke direct anonymous mutations:
REVOKE UPDATE, DELETE, TRUNCATE ON public.share_links FROM anon, authenticated;

-- Optional defensive CHECK constraints:
ALTER TABLE IF EXISTS public.share_links
  DROP CONSTRAINT IF EXISTS share_links_kind_check;
ALTER TABLE IF EXISTS public.share_links
  ADD CONSTRAINT share_links_kind_check CHECK (kind IN ('e', 's', 'p', 'm'));

ALTER TABLE IF EXISTS public.share_links
  DROP CONSTRAINT IF EXISTS share_links_code_len_check;
ALTER TABLE IF EXISTS public.share_links
  ADD CONSTRAINT share_links_code_len_check CHECK (char_length(short_code) BETWEEN 6 AND 16);

-- 2) shared_playlists: public read-only from anonymous clients
ALTER TABLE IF EXISTS public.shared_playlists ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "shared_playlists_public_read" ON public.shared_playlists;
CREATE POLICY "shared_playlists_public_read"
  ON public.shared_playlists
  FOR SELECT
  TO anon, authenticated
  USING (true);
REVOKE UPDATE, DELETE, TRUNCATE ON public.shared_playlists FROM anon, authenticated;

-- 3) discovery_catalog & discovery_episodes: strictly read-only public catalog
ALTER TABLE IF EXISTS public.discovery_catalog ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "discovery_catalog_public_read" ON public.discovery_catalog;
CREATE POLICY "discovery_catalog_public_read"
  ON public.discovery_catalog
  FOR SELECT
  TO anon, authenticated
  USING (true);
REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON public.discovery_catalog FROM anon, authenticated;

ALTER TABLE IF EXISTS public.discovery_episodes ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "discovery_episodes_public_read" ON public.discovery_episodes;
CREATE POLICY "discovery_episodes_public_read"
  ON public.discovery_episodes
  FOR SELECT
  TO anon, authenticated
  USING (true);
REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON public.discovery_episodes FROM anon, authenticated;
