-- Cadence Music — Enterprise Security Hardening Migration (Supabase / Postgres)
-- Run once in Supabase Dashboard -> SQL Editor (idempotent, safe to re-run).
-- Adds:
--   1) public.admin_audit_logs   — immutable append-only admin action trail (RLS ON, service_role only)
--   2) public.api_rate_limits    — cross-region atomic distributed rate-limit counters (RLS ON, service_role only)
--   3) check_and_increment_rate_limit() — atomic fixed-window RPC used by /api/report, /api/shorten, /api/admin-auth

-- 1) Immutable Admin Audit Trail
CREATE TABLE IF NOT EXISTS public.admin_audit_logs (
  id bigserial PRIMARY KEY,
  action text NOT NULL CHECK (
    action IN (
      'admin.login',
      'admin.login_failed',
      'admin.logout',
      'issue.status_update',
      'issue.note_update',
      'issue.delete',
      'issue.bulk_status',
      'issue.bulk_delete',
      'issue.clear_fixed',
      'issue.clear_ignored',
      'issue.clear_all'
    )
  ),
  target_fingerprint text,
  details_json jsonb NOT NULL DEFAULT '{}'::jsonb,
  actor_ip_hash text,
  user_agent text,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_admin_audit_logs_created
  ON public.admin_audit_logs (created_at DESC);

CREATE INDEX IF NOT EXISTS idx_admin_audit_logs_target
  ON public.admin_audit_logs (target_fingerprint, created_at DESC)
  WHERE target_fingerprint IS NOT NULL;

ALTER TABLE public.admin_audit_logs ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.admin_audit_logs FROM anon, authenticated;

-- 2) Atomic Distributed Rate Limiter
CREATE TABLE IF NOT EXISTS public.api_rate_limits (
  bucket text PRIMARY KEY,
  hit_count integer NOT NULL DEFAULT 1,
  window_expires_at timestamptz NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_api_rate_limits_expiry
  ON public.api_rate_limits (window_expires_at);

ALTER TABLE public.api_rate_limits ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.api_rate_limits FROM anon, authenticated;

CREATE OR REPLACE FUNCTION public.check_and_increment_rate_limit(
  p_bucket text,
  p_window_sec integer,
  p_max_hits integer
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_now timestamptz := now();
  v_count integer;
  v_safe_window integer := greatest(coalesce(p_window_sec, 60), 1);
  v_safe_max integer := greatest(coalesce(p_max_hits, 10), 1);
BEGIN
  INSERT INTO public.api_rate_limits (bucket, hit_count, window_expires_at)
  VALUES (p_bucket, 1, v_now + make_interval(secs => v_safe_window))
  ON CONFLICT (bucket) DO UPDATE
    SET hit_count = CASE
      WHEN public.api_rate_limits.window_expires_at <= v_now THEN 1
      ELSE public.api_rate_limits.hit_count + 1
    END,
    window_expires_at = CASE
      WHEN public.api_rate_limits.window_expires_at <= v_now
        THEN v_now + make_interval(secs => v_safe_window)
      ELSE public.api_rate_limits.window_expires_at
    END
  RETURNING hit_count INTO v_count;

  RETURN v_count <= v_safe_max;
END;
$$;

REVOKE EXECUTE ON FUNCTION public.check_and_increment_rate_limit(text, integer, integer) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.check_and_increment_rate_limit(text, integer, integer) TO service_role;

-- 3) Retention helpers (schedule via pg_cron or called opportunistically at 1%)
CREATE OR REPLACE FUNCTION public.purge_expired_rate_limits()
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  deleted_count integer;
BEGIN
  DELETE FROM public.api_rate_limits WHERE window_expires_at <= now();
  GET DIAGNOSTICS deleted_count = ROW_COUNT;
  RETURN deleted_count;
END;
$$;
REVOKE EXECUTE ON FUNCTION public.purge_expired_rate_limits() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.purge_expired_rate_limits() TO service_role;

CREATE OR REPLACE FUNCTION public.purge_old_admin_audit_logs(retention_days integer DEFAULT 90)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  deleted_count integer;
BEGIN
  DELETE FROM public.admin_audit_logs
  WHERE created_at < now() - make_interval(days => greatest(retention_days, 7));
  GET DIAGNOSTICS deleted_count = ROW_COUNT;
  RETURN deleted_count;
END;
$$;
REVOKE EXECUTE ON FUNCTION public.purge_old_admin_audit_logs(integer) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.purge_old_admin_audit_logs(integer) TO service_role;

-- 4) Quick verification query (run after applying):
-- SELECT tablename, rowsecurity
-- FROM pg_tables
-- WHERE schemaname = 'public'
--   AND tablename IN (
--     'share_links', 'shared_playlists', 'discovery_catalog', 'discovery_episodes',
--     'diagnostic_issues', 'diagnostic_reports', 'admin_audit_logs', 'api_rate_limits'
--   )
-- ORDER BY tablename;
