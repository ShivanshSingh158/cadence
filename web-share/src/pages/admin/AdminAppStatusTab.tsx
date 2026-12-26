import { useEffect, useState } from 'react';
import { CheckCircle2, Cloud, Gauge, Radio, ShieldCheck, XCircle } from 'lucide-react';
import { BorderBeam } from '../../components/ui/BorderBeam';
import { SpotlightCard } from '../../components/ui/SpotlightCard';
import { AnimatedCopyButton } from '../../components/ui/AnimatedCopyButton';

interface VersionData {
  latestVersionName?: string;
  latestVersionCode?: number;
  minSupportedVersionCode?: number;
  forceUpdate?: boolean;
  releaseDate?: string;
  sizeMb?: number;
  sha256?: string;
  changelog?: string[];
  variants?: Record<string, { sizeMb?: number }>;
}

interface RemoteDiagnostics {
  enabled?: boolean;
  autoUploadEnabled?: boolean;
  maxReportsPerDay?: number;
  dedupWindowHours?: number;
  maxPayloadKb?: number;
  sampleRate?: number;
  minVersionCode?: number;
}

interface HealthCheck {
  label: string;
  ok: boolean;
  ms: number;
}

interface AdminAppStatusTabProps {
  onAnnounce: (msg: string) => void;
}

export function AdminAppStatusTab({ onAnnounce }: AdminAppStatusTabProps) {
  const [loading, setLoading] = useState(true);
  const [version, setVersion] = useState<VersionData | null>(null);
  const [diag, setDiag] = useState<RemoteDiagnostics | null>(null);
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

      const [verData, cfgData] = await Promise.all([
        timedFetch('/api/version', 'Version API'),
        timedFetch('/api/config', 'Remote Config API'),
      ]);

      if (!active) return;
      setVersion(verData);
      setDiag(cfgData?.diagnostics || null);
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
        <div className="film-grain relative overflow-hidden rounded-2xl border border-[rgba(196,181,253,0.14)] bg-[#111018]/94 p-5">
          <BorderBeam durationSeconds={9} className="opacity-55" />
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
        <SpotlightCard className="film-grain rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/92 p-5">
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
                value: `${diag?.maxReportsPerDay ?? '—'} reports`,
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
      <SpotlightCard className="film-grain rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/92 p-5">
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
    </div>
  );
}
