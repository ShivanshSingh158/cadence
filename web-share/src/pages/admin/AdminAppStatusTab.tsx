import { useEffect, useState } from 'react';
import { Activity, AlertTriangle, CheckCircle2, Cloud, Gauge, Radio, ShieldCheck, XCircle } from 'lucide-react';
import { SpotlightCard } from '../../components/ui/SpotlightCard';
import { AnimatedCopyButton } from '../../components/ui/AnimatedCopyButton';
import type { ActiveUsersStats } from './adminTypes';

interface VersionData {
  latestVersionName?: string;
  latestVersionCode?: number;
  minSupportedVersionCode?: number;
  forceUpdate?: boolean;
  releaseDate?: string;
  sizeMb?: string | number;
  sha256?: string;
  changelog?: Array<{ title?: string; items?: string[] }>;
  variants?: Record<string, { apkUrl?: string; sizeMb?: string | number; sha256?: string }>;
}

interface RemoteDiagnostics {
  enabled?: boolean;
  autoUploadEnabled?: boolean;
  heartbeatEnabled?: boolean;
  maxReportsPerDay?: number;
  fatalMaxReportsPerDay?: number;
  nonFatalMaxReportsPerDay?: number;
  dedupWindowHours?: number;
  maxPayloadKb?: number;
  sampleRate?: number;
  minVersionCode?: number;
}

interface HealthSummary {
  dbOk?: boolean;
  dbLatencyMs?: number;
  dailyTableReady?: boolean;
  rateBucketsActive?: number;
  activeUsers?: ActiveUsersStats;
  heartbeat7d?: {
    totalInstalls: number;
    crashFreeInstalls: number;
    crashFreePct: number | null;
    versionAdoption: { label: string; count: number; pct: number }[];
  };
}

interface HealthCheck {
  label: string;
  ok: boolean;
  ms: number;
}

interface CanaryService {
  id: string;
  name: string;
  group: string;
  status: 'up' | 'degraded' | 'down';
  httpStatus?: number | null;
  latencyMs: number;
  lastCheckedAt: string;
  lastFailureAt?: string | null;
  lastError?: string | null;
}

interface CanarySnapshot {
  schemaVersion?: number;
  checkedAt?: string;
  intervalMinutes?: number;
  overall?: 'up' | 'degraded' | 'down';
  counts?: { total: number; up: number; degraded: number; down: number };
  services?: CanaryService[];
}

interface AdminAppStatusTabProps {
  onAnnounce: (msg: string) => void;
}

export function AdminAppStatusTab({ onAnnounce }: AdminAppStatusTabProps) {
  const [loading, setLoading] = useState(true);
  const [version, setVersion] = useState<VersionData | null>(null);
  const [diag, setDiag] = useState<RemoteDiagnostics | null>(null);
  const [health, setHealth] = useState<HealthSummary | null>(null);
  const [canary, setCanary] = useState<CanarySnapshot | null>(null);
  const [checks, setChecks] = useState<HealthCheck[]>([]);

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      const nextChecks: HealthCheck[] = [];

      const timedFetch = async (url: string, label: string) => {
        const t0 = performance.now();
        try {
          const resp = await fetch(url, { cache: 'no-store' });
          const ms = Math.round(performance.now() - t0);
          nextChecks.push({ label, ok: resp.ok, ms });
          return resp.ok ? await resp.json() : null;
        } catch {
          nextChecks.push({ label, ok: false, ms: Math.round(performance.now() - t0) });
          return null;
        }
      };

      const [verData, cfgData, healthData, canaryData] = await Promise.all([
        timedFetch('/api/version', 'Version API'),
        timedFetch('/api/config', 'Remote Config API'),
        timedFetch('/api/admin-reports?view=health', 'Supabase DB'),
        fetch('/status/api_status.json', { cache: 'no-store' })
          .then((r) => (r.ok ? r.json() : null))
          .catch(() => null),
      ]);

      if (!active) return;
      setVersion(verData);
      setDiag(cfgData?.diagnostics || null);
      setHealth(healthData);
      setCanary(canaryData);
      setChecks(nextChecks);
      setLoading(false);
    }
    load();
    return () => {
      active = false;
    };
  }, []);

  if (loading) {
    return (
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <div className="admin-shimmer h-64 rounded-2xl" />
        <div className="admin-shimmer h-64 rounded-2xl" />
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        {/* Live Release Card */}
        <div className="relative overflow-hidden rounded-2xl border border-[rgba(196,181,253,0.14)] bg-[#111018] p-5">
          <div className="relative z-10">
            <div className="flex items-center justify-between gap-2">
              <span className="inline-flex items-center gap-1.5 text-[13px] font-semibold text-[#1ed760]">
                <Cloud size={15} aria-hidden="true" />
                <span>Latest app release</span>
              </span>
              <span className="rounded-full bg-[rgba(30,215,96,0.14)] px-2.5 py-0.5 text-[11.5px] font-semibold text-[#1ed760]">
                {version?.forceUpdate ? 'Required update' : 'Silent background'}
              </span>
            </div>

            <div className="mt-3 flex flex-wrap items-baseline gap-3">
              <span className="text-[34px] font-extrabold tracking-[-0.03em] text-white">
                v{version?.latestVersionName || '—'}
              </span>
              <span className="font-mono-code text-[13.5px] text-[#c084fc]">
                Build {version?.latestVersionCode || '—'}
              </span>
            </div>

            <dl className="mt-4 grid grid-cols-2 gap-3 text-[13px] sm:grid-cols-3">
              <div className="rounded-xl bg-white/[0.04] p-3">
                <dt className="text-[11.5px] text-[#9b94ab]">Published</dt>
                <dd className="font-mono-code mt-0.5 font-semibold text-white">
                  {version?.releaseDate || '—'}
                </dd>
              </div>
              <div className="rounded-xl bg-white/[0.04] p-3">
                <dt className="text-[11.5px] text-[#9b94ab]">App size</dt>
                <dd className="font-mono-code mt-0.5 font-semibold text-white">
                  {version?.variants?.['arm64-v8a']?.sizeMb ?? version?.sizeMb ?? '—'} MB
                </dd>
              </div>
              <div className="rounded-xl bg-white/[0.04] p-3">
                <dt className="text-[11.5px] text-[#9b94ab]">Min build</dt>
                <dd className="font-mono-code mt-0.5 font-semibold text-white">
                  {version?.minSupportedVersionCode || '—'}
                </dd>
              </div>
            </dl>

            {version?.sha256 && (
              <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[rgba(196,181,253,0.08)] pt-3.5">
                <code className="font-mono-code max-w-[260px] truncate text-[11.5px] text-[#9b94ab]">
                  {version.sha256}
                </code>
                <AnimatedCopyButton
                  value={version.sha256}
                  label="Copy checksum"
                  copiedLabel="Copied"
                  announceLabel="APK checksum"
                  onAnnounce={onAnnounce}
                  className="min-h-[32px] text-[12px]"
                />
              </div>
            )}
          </div>
        </div>

        {/* Remote Diagnostics Switches */}
        <SpotlightCard className="rounded-2xl border border-[rgba(196,181,253,0.12)] bg-[#111018] p-5">
          <div className="flex items-center gap-1.5 text-[13px] font-semibold text-[#c084fc]">
            <ShieldCheck size={15} aria-hidden="true" />
            <span>Automatic reporting settings</span>
          </div>
          <p className="mt-1 text-[12.5px] text-[#9b94ab]">
            Live rules read from <code className="font-mono-code text-[#d8b4fe]">/api/config</code>
          </p>

          <dl className="mt-4 space-y-2.5 text-[13.5px]">
            {[
              {
                label: 'Bug reporting master switch',
                value: diag?.enabled ? 'On' : 'Paused',
                ok: Boolean(diag?.enabled),
              },
              {
                label: 'Automatic background sending',
                value: diag?.autoUploadEnabled ? 'On' : 'Off',
                ok: Boolean(diag?.autoUploadEnabled),
              },
              {
                label: 'Daily limit per phone',
                value: `${diag?.fatalMaxReportsPerDay ?? 5} crash · ${diag?.nonFatalMaxReportsPerDay ?? diag?.maxReportsPerDay ?? 10} error`,
              },
              {
                label: 'Daily anonymous heartbeat',
                value: diag?.heartbeatEnabled ? 'On' : 'Off',
                ok: Boolean(diag?.heartbeatEnabled),
              },
              {
                label: 'Ignore duplicates for',
                value: `${diag?.dedupWindowHours ?? '—'} hours`,
              },
              {
                label: 'Starts from build',
                value: `Build ${diag?.minVersionCode ?? '—'}+`,
              },
              {
                label: 'Sample rate',
                value: `${Math.round((diag?.sampleRate ?? 1) * 100)}% of phones`,
              },
            ].map((row) => (
              <div
                key={row.label}
                className="flex items-center justify-between gap-3 rounded-xl bg-white/[0.03] px-3.5 py-2.5"
              >
                <dt className="text-[#c5bfd4]">{row.label}</dt>
                <dd
                  className={`font-mono-code text-[12.5px] font-bold ${
                    row.ok === true
                      ? 'text-[#1ed760]'
                      : row.ok === false
                      ? 'text-[#ff5c6c]'
                      : 'text-white'
                  }`}
                >
                  {row.value}
                </dd>
              </div>
            ))}
          </dl>
        </SpotlightCard>
      </div>

      {/* Live API Latency */}
      <SpotlightCard className="rounded-2xl border border-[rgba(196,181,253,0.12)] bg-[#111018] p-5">
        <div className="flex items-center gap-2 text-[14px] font-bold text-white">
          <Gauge size={16} className="text-[#1ed760]" aria-hidden="true" />
          <span>Server health</span>
        </div>
        <div className="mt-3 flex flex-wrap gap-3">
          {checks.map((c) => (
            <div
              key={c.label}
              className="inline-flex items-center gap-2 rounded-full border border-[rgba(196,181,253,0.12)] bg-[#171521] px-4 py-2 text-[13px]"
            >
              {c.ok ? (
                <CheckCircle2 size={15} className="text-[#1ed760]" aria-hidden="true" />
              ) : (
                <XCircle size={15} className="text-[#ff5c6c]" aria-hidden="true" />
              )}
              <span className="font-semibold text-white">{c.label}</span>
              <span className="font-mono-code text-[12px] text-[#9b94ab]">{c.ms}ms</span>
            </div>
          ))}
        </div>
        <p className="mt-3 flex items-center gap-1.5 text-[12.5px] text-[#9b94ab]">
          <Radio size={13} className="text-[#c084fc]" aria-hidden="true" />
          <span>
            To change reporting switches without rebuilding the APK, edit{' '}
            <code className="font-mono-code text-[#d8b4fe]">web-share/config/remote_v1.json</code>{' '}
            and push to <code className="font-mono-code text-[#d8b4fe]">main</code>.
          </span>
        </p>
      </SpotlightCard>

      {/* Upstream API Canary (hourly GitHub Action) */}
      <SpotlightCard className="rounded-2xl border border-[rgba(196,181,253,0.12)] bg-[#111018] p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <div className="flex items-center gap-2 text-[14px] font-bold text-white">
              <Activity size={16} className="text-[#c084fc]" aria-hidden="true" />
              <span>Upstream API Canary</span>
            </div>
            <p className="mt-0.5 text-[12px] text-[#9b94ab]">
              {canary?.checkedAt
                ? `Last probed ${new Date(canary.checkedAt).toLocaleString()} · every ${canary.intervalMinutes ?? 60} min via GitHub Actions`
                : 'Waiting for the first hourly GitHub Actions canary run'}
            </p>
          </div>
          {canary?.overall && (
            <span
              className={`font-mono-code rounded-full px-3 py-1 text-[12px] font-bold ${
                canary.overall === 'up'
                  ? 'bg-[rgba(30,215,96,0.14)] text-[#1ed760]'
                  : canary.overall === 'degraded'
                  ? 'bg-[rgba(250,204,21,0.16)] text-[#facc15]'
                  : 'bg-[rgba(255,92,108,0.16)] text-[#ff5c6c]'
              }`}
            >
              {canary.overall === 'up'
                ? `All ${canary.counts?.total ?? canary.services?.length ?? 0} UP`
                : canary.overall === 'degraded'
                ? `${canary.counts?.degraded ?? 0} degraded`
                : `${canary.counts?.down ?? 0} down`}
            </span>
          )}
        </div>

        {(canary?.services?.length ?? 0) > 0 && (
          <div className="mt-4 grid grid-cols-1 gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
            {canary!.services!.map((svc) => (
              <div
                key={svc.id}
                className="flex flex-col justify-between gap-1.5 rounded-xl border border-[rgba(196,181,253,0.08)] bg-white/[0.03] px-3.5 py-3"
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0">
                    <div className="truncate text-[13px] font-semibold text-white">{svc.name}</div>
                    <div className="text-[11px] text-[#9b94ab]">{svc.group}</div>
                  </div>
                  <span
                    className={`inline-flex shrink-0 items-center gap-1 rounded-full px-2 py-0.5 text-[10.5px] font-bold uppercase ${
                      svc.status === 'up'
                        ? 'bg-[rgba(30,215,96,0.14)] text-[#1ed760]'
                        : svc.status === 'degraded'
                        ? 'bg-[rgba(250,204,21,0.16)] text-[#facc15]'
                        : 'bg-[rgba(255,92,108,0.16)] text-[#ff5c6c]'
                    }`}
                  >
                    {svc.status === 'up' ? (
                      <CheckCircle2 size={11} aria-hidden="true" />
                    ) : svc.status === 'degraded' ? (
                      <AlertTriangle size={11} aria-hidden="true" />
                    ) : (
                      <XCircle size={11} aria-hidden="true" />
                    )}
                    {svc.status}
                  </span>
                </div>
                <div className="font-mono-code flex items-center justify-between gap-2 text-[11.5px] text-[#9b94ab]">
                  <span>{svc.latencyMs}ms</span>
                  <span>{svc.httpStatus != null ? `HTTP ${svc.httpStatus}` : 'no resp'}</span>
                </div>
                {(svc.lastError || svc.lastFailureAt) && (
                  <div className="truncate text-[11px] text-[#fca5a5]" title={svc.lastError || ''}>
                    {svc.lastError || `Last fail ${new Date(svc.lastFailureAt!).toLocaleDateString()}`}
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </SpotlightCard>

      {/* Active Users Trend, Crash-Free % & Unique Version Adoption */}
      <SpotlightCard className="rounded-2xl border border-[rgba(196,181,253,0.12)] bg-[#111018] p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="text-[14px] font-bold text-white">
              Active Users (14-Day) &amp; Version Adoption
            </h3>
            <p className="mt-0.5 text-[12px] text-[#9b94ab]">
              {health?.dailyTableReady
                ? `${health.activeUsers?.wau ?? health.heartbeat7d?.totalInstalls ?? 0} unique phones (7d) · ${health.activeUsers?.totalSeen ?? 0} all-time · ${health.rateBucketsActive ?? 0} active rate buckets`
                : 'Run web-share/sql/diagnostics_v2.sql in Supabase to enable heartbeat metrics'}
            </p>
          </div>
          <span className="font-mono-code rounded-full bg-[rgba(30,215,96,0.14)] px-3 py-1 text-[13px] font-bold text-[#1ed760]">
            {health?.heartbeat7d?.crashFreePct != null
              ? `${health.heartbeat7d.crashFreePct}% crash-free`
              : 'Waiting for v1.4.35+ pings'}
          </span>
        </div>

        {(health?.activeUsers?.dailySeries?.length ?? 0) > 0 && (() => {
          const series = health!.activeUsers!.dailySeries;
          const maxActive = Math.max(1, ...series.map((d) => d.active));
          return (
            <div className="mt-5">
              <div className="mb-2 flex items-center justify-between text-[11.5px] text-[#9b94ab]">
                <span>Daily unique phones (UTC)</span>
                <span className="font-mono-code text-white">Peak: {maxActive}</span>
              </div>
              <div className="grid h-28 grid-cols-14 items-end gap-1.5 rounded-xl bg-white/[0.025] p-3">
                {series.map((pt) => {
                  const heightPct = pt.active > 0 ? Math.max(12, Math.round((pt.active / maxActive) * 100)) : 4;
                  const shortDate = pt.day.slice(5);
                  return (
                    <div
                      key={pt.day}
                      className="group relative flex h-full flex-col items-center justify-end"
                      title={`${pt.day}: ${pt.active} active · ${pt.crashFree} crash-free`}
                    >
                      <span className="font-mono-code mb-1 text-[10px] font-semibold text-white/80">
                        {pt.active > 0 ? pt.active : ''}
                      </span>
                      <div
                        className={`w-full rounded-t-md transition-colors ${
                          pt.active > 0
                            ? 'bg-[#1ed760] group-hover:bg-[#3be477]'
                            : 'bg-white/[0.08]'
                        }`}
                        style={{ height: `${heightPct}%` }}
                      />
                      <span className="font-mono-code mt-1.5 text-[9.5px] text-[#9b94ab]">
                        {shortDate.slice(3)}
                      </span>
                    </div>
                  );
                })}
              </div>
            </div>
          );
        })()}

        {(health?.heartbeat7d?.versionAdoption?.length ?? 0) > 0 && (
          <div className="mt-5 space-y-2.5 border-t border-[rgba(196,181,253,0.08)] pt-4">
            <div className="text-[12px] font-medium text-[#b3b3b3]">
              Latest version per unique phone (last 7 days)
            </div>
            {health!.heartbeat7d!.versionAdoption.map((row) => (
              <div key={row.label}>
                <div className="mb-1 flex items-center justify-between text-[12.5px]">
                  <span className="font-mono-code font-semibold text-white">{row.label}</span>
                  <span className="font-mono-code text-[#9b94ab]">
                    {row.count} {row.count === 1 ? 'phone' : 'phones'} ({row.pct}%)
                  </span>
                </div>
                <div className="h-2 w-full overflow-hidden rounded-full bg-white/[0.06]">
                  <div
                    className="h-full rounded-full bg-[#1ed760]"
                    style={{ width: `${Math.max(4, row.pct)}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        )}
      </SpotlightCard>
    </div>
  );
}
