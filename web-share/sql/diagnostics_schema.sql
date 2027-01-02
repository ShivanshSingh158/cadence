-- Cadence Music Admin Diagnostics & Error Telemetry Schema (Supabase / Postgres)
-- Run this once in Supabase SQL Editor. RLS is enabled with NO public anon policies:
-- all reads/writes go strictly through Vercel serverless functions using SUPABASE_SERVICE_ROLE_KEY.

create table if not exists public.diagnostic_issues (
  fingerprint text primary key,
  category text not null,
  severity text not null,
  title text not null,
  status text not null default 'open' check (status in ('open', 'investigating', 'fixed', 'ignored')),
  occurrence_count integer not null default 1,
  affected_installs integer not null default 1,
  first_version_code integer not null,
  last_version_code integer not null,
  first_seen_at timestamptz not null default now(),
  last_seen_at timestamptz not null default now(),
  last_alerted_at timestamptz,
  notes text not null default ''
);

create table if not exists public.diagnostic_reports (
  id text primary key,
  fingerprint text not null references public.diagnostic_issues(fingerprint) on delete cascade,
  install_hash text not null,
  kind text not null,
  severity text not null,
  category text not null,
  version_name text not null,
  version_code integer not null,
  abi text,
  build_type text,
  manufacturer text,
  model text,
  sdk_int integer,
  network_transport text,
  network_validated boolean,
  user_note text,
  payload_json jsonb not null,
  created_at timestamptz not null default now()
);

create index if not exists idx_diag_reports_fp on public.diagnostic_reports(fingerprint, created_at desc);
create index if not exists idx_diag_reports_created on public.diagnostic_reports(created_at desc);
create index if not exists idx_diag_reports_install on public.diagnostic_reports(fingerprint, install_hash);
create index if not exists idx_diag_issues_status on public.diagnostic_issues(status, last_seen_at desc);

alter table public.diagnostic_issues enable row level security;
alter table public.diagnostic_reports enable row level security;

-- Optional helper for periodic 30-day retention cleanup (can be scheduled via pg_cron)
create or replace function public.purge_old_diagnostic_reports(retention_days integer default 30)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
  deleted_count integer;
begin
  delete from public.diagnostic_reports
  where created_at < now() - make_interval(days => greatest(retention_days, 1));
  get diagnostics deleted_count = row_count;
  return deleted_count;
end;
$$;

revoke execute on function public.purge_old_diagnostic_reports(integer) from public, anon, authenticated;
grant execute on function public.purge_old_diagnostic_reports(integer) to service_role;
