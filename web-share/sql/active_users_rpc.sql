-- Cadence Music — Exact Deduplicated Active Users RPC (Supabase / Postgres)
-- Safe to run multiple times (idempotent). RLS stays locked to service_role only.

create or replace function public.get_active_user_stats()
returns jsonb
language sql
security definer
set search_path = public
stable
as $$
  with per_phone_7d as (
    select distinct on (install_hash)
      install_hash,
      version_code,
      version_name,
      abi,
      sdk_int
    from public.diagnostic_daily_installs
    where day_utc >= (current_date - 6)
    order by install_hash, day_utc desc, version_code desc, updated_at desc
  ),
  crash_7d as (
    select
      install_hash,
      bool_or(had_crash or had_anr) as had_issue
    from public.diagnostic_daily_installs
    where day_utc >= (current_date - 6)
    group by install_hash
  ),
  counts as (
    select
      (select count(distinct install_hash)::int
         from public.diagnostic_daily_installs
        where day_utc = current_date) as dau,
      (select count(distinct install_hash)::int
         from public.diagnostic_daily_installs
        where day_utc >= (current_date - 6)) as wau,
      (select count(distinct install_hash)::int
         from public.diagnostic_daily_installs
        where day_utc >= (current_date - 29)) as mau,
      (select count(distinct install_hash)::int from (
         select install_hash from public.diagnostic_daily_installs
         union
         select install_hash from public.diagnostic_reports
       ) all_phones) as total_seen,
      (select count(distinct install_hash)::int
         from public.diagnostic_reports
        where created_at >= (now() - interval '7 days')) as affected_phones_7d,
      (select count(*)::int from public.user_profiles) as synced_accounts,
      (select count(*)::int from crash_7d where not had_issue) as crash_free_7d
  ),
  days as (
    select generate_series(current_date - 13, current_date, interval '1 day')::date as d
  ),
  daily_agg as (
    select
      d.d::text as day,
      count(distinct i.install_hash)::int as active,
      count(distinct i.install_hash) filter (where not i.had_crash and not i.had_anr)::int as crash_free
    from days d
    left join public.diagnostic_daily_installs i on i.day_utc = d.d
    group by d.d
    order by d.d
  ),
  ver_agg as (
    select
      case when nullif(version_name, '') is not null then 'v' || version_name else 'Build ' || version_code::text end as label,
      max(version_code)::int as version_code,
      count(*)::int as count
    from per_phone_7d
    group by 1
    order by count(*) desc, max(version_code) desc
    limit 8
  )
  select jsonb_build_object(
    'dau', c.dau,
    'wau', c.wau,
    'mau', c.mau,
    'totalSeen', c.total_seen,
    'affectedPhones7d', c.affected_phones_7d,
    'syncedAccounts', c.synced_accounts,
    'crashFree7dInstalls', c.crash_free_7d,
    'crashFree7dPct', case when c.wau > 0 then round((c.crash_free_7d::numeric * 100.0) / c.wau::numeric, 1) else null end,
    'dailySeries', coalesce((select jsonb_agg(jsonb_build_object('day', day, 'active', active, 'crashFree', crash_free) order by day) from daily_agg), '[]'::jsonb),
    'versionAdoption', coalesce((
      select jsonb_agg(
        jsonb_build_object(
          'label', label,
          'versionCode', version_code,
          'count', count,
          'pct', case when c.wau > 0 then round((count::numeric * 100.0) / c.wau::numeric)::int else 0 end
        )
        order by count desc, version_code desc
      )
      from ver_agg
    ), '[]'::jsonb)
  )
  from counts c;
$$;

revoke execute on function public.get_active_user_stats() from public, anon, authenticated;
grant execute on function public.get_active_user_stats() to service_role;
