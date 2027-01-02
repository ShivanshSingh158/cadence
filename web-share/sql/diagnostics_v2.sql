-- Cadence Music Diagnostics v2 Schema Upgrade (Supabase / Postgres)
-- Safe to run multiple times (idempotent). RLS stays locked to service_role only.

alter table public.diagnostic_issues
  add column if not exists regressed_from_version_code integer,
  add column if not exists regression_count integer not null default 0,
  add column if not exists last_build_type text,
  add column if not exists latest_version_name text;

create table if not exists public.diagnostic_daily_installs (
  day_utc date not null,
  install_hash text not null,
  version_code integer not null,
  version_name text not null default '',
  abi text not null default '',
  sdk_int integer,
  had_crash boolean not null default false,
  had_anr boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  primary key (day_utc, install_hash)
);

create index if not exists idx_diag_daily_day_ver
  on public.diagnostic_daily_installs(day_utc desc, version_code);

alter table public.diagnostic_daily_installs enable row level security;

-- Atomic upsert for cross-version diagnostics + race-free unique install counting
create or replace function public.upsert_diagnostic_report(
  p_report_id text,
  p_fingerprint text,
  p_install_hash text,
  p_kind text,
  p_severity text,
  p_category text,
  p_title text,
  p_version_name text,
  p_version_code integer,
  p_abi text,
  p_build_type text,
  p_manufacturer text,
  p_model text,
  p_sdk_int integer,
  p_network_transport text,
  p_network_validated boolean,
  p_user_note text,
  p_payload_json jsonb
)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
  v_existing public.diagnostic_issues%rowtype;
  v_seen boolean;
  v_status text;
  v_reopened boolean := false;
begin
  select * into v_existing from public.diagnostic_issues where fingerprint = p_fingerprint for update;

  if not found then
    insert into public.diagnostic_issues (
      fingerprint, category, severity, title, status,
      occurrence_count, affected_installs,
      first_version_code, last_version_code,
      last_build_type, latest_version_name,
      first_seen_at, last_seen_at
    ) values (
      p_fingerprint, p_category, p_severity, p_title, 'open',
      1, 1,
      p_version_code, p_version_code,
      p_build_type, p_version_name,
      now(), now()
    );
    v_status := 'new';
  else
    select exists(
      select 1 from public.diagnostic_reports
      where fingerprint = p_fingerprint and install_hash = p_install_hash
    ) into v_seen;

    v_reopened := (v_existing.status = 'fixed' and p_version_code > v_existing.last_version_code);

    update public.diagnostic_issues set
      occurrence_count = v_existing.occurrence_count + 1,
      affected_installs = v_existing.affected_installs + case when v_seen then 0 else 1 end,
      last_version_code = greatest(v_existing.last_version_code, p_version_code),
      last_build_type = coalesce(nullif(p_build_type, ''), v_existing.last_build_type),
      latest_version_name = case when p_version_code >= v_existing.last_version_code then p_version_name else v_existing.latest_version_name end,
      last_seen_at = now(),
      status = case when v_reopened then 'open' else v_existing.status end,
      regressed_from_version_code = case when v_reopened then v_existing.last_version_code else v_existing.regressed_from_version_code end,
      regression_count = case when v_reopened then v_existing.regression_count + 1 else v_existing.regression_count end
    where fingerprint = p_fingerprint;

    v_status := case when v_reopened then 'reopened' else 'grouped' end;
  end if;

  insert into public.diagnostic_reports (
    id, fingerprint, install_hash, kind, severity, category,
    version_name, version_code, abi, build_type,
    manufacturer, model, sdk_int,
    network_transport, network_validated, user_note, payload_json
  ) values (
    p_report_id, p_fingerprint, p_install_hash, p_kind, p_severity, p_category,
    p_version_name, p_version_code, p_abi, p_build_type,
    p_manufacturer, p_model, p_sdk_int,
    p_network_transport, p_network_validated, p_user_note, p_payload_json
  );

  return v_status;
end;
$$;

revoke execute on function public.upsert_diagnostic_report(
  text, text, text, text, text, text, text, text, integer, text, text, text, text, integer, text, boolean, text, jsonb
) from public, anon, authenticated;
grant execute on function public.upsert_diagnostic_report(
  text, text, text, text, text, text, text, text, integer, text, text, text, text, integer, text, boolean, text, jsonb
) to service_role;

-- Retention cleanup for daily heartbeat table (keep 45 days)
create or replace function public.purge_old_diagnostic_daily(retention_days integer default 45)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
  deleted_count integer;
begin
  delete from public.diagnostic_daily_installs
  where day_utc < (current_date - greatest(retention_days, 7));
  get diagnostics deleted_count = row_count;
  return deleted_count;
end;
$$;

revoke execute on function public.purge_old_diagnostic_daily(integer) from public, anon, authenticated;
grant execute on function public.purge_old_diagnostic_daily(integer) to service_role;
