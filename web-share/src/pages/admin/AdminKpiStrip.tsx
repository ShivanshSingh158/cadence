import { AlertOctagon, ShieldCheck, Smartphone, Sparkles, TrendingUp, Users } from 'lucide-react';
import { categoryLabel, type ActiveUsersStats, type DiagnosticSummary } from './adminTypes';

interface AdminKpiStripProps {
  summary: DiagnosticSummary;
  activeUsers: ActiveUsersStats | null;
  activeUsersLoading: boolean;
  loading: boolean;
  onOpenUsers?: () => void;
}

export function AdminKpiStrip({
  summary,
  activeUsers,
  activeUsersLoading,
  loading,
  onOpenUsers,
}: AdminKpiStripProps) {
  const uniqueAffected7d =
    typeof activeUsers?.affectedPhones7d === 'number'
      ? activeUsers.affectedPhones7d
      : summary.affectedInstalls7d;

  const userLoading = activeUsersLoading && !activeUsers;

  return (
    <section
      aria-label="Live metrics"
      className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[rgba(196,181,253,0.12)] bg-[#111018] px-3 py-2 sm:px-4"
    >
      {/* Left: Live Active Users (compact inline pills) */}
      <div className="flex flex-wrap items-center gap-x-4 gap-y-1.5">
        <button
          type="button"
          onClick={onOpenUsers}
          title="View 14-day active user trend & version adoption"
          className="group inline-flex items-center gap-1.5 text-[12px] font-semibold text-[#1ed760] hover:underline"
        >
          <Users size={14} strokeWidth={2.2} aria-hidden="true" />
          <span>Users</span>
          <TrendingUp size={12} className="opacity-70 group-hover:opacity-100" aria-hidden="true" />
        </button>

        <MetricPill label="Today" value={activeUsers?.dau} loading={userLoading} accent="#1ed760" />
        <MetricPill label="7d" value={activeUsers?.wau} loading={userLoading} accent="#c084fc" />
        <MetricPill label="30d" value={activeUsers?.mau} loading={userLoading} accent="#a855f7" />
        <MetricPill label="All" value={activeUsers?.totalSeen} loading={userLoading} accent="#ffffff" />
        <MetricPill label="Cloud" value={activeUsers?.syncedAccounts} loading={userLoading} accent="#c084fc" />

        {activeUsers?.crashFree7dPct != null && (
          <span className="font-mono-code inline-flex items-center gap-1 rounded-full bg-[rgba(30,215,96,0.12)] px-2 py-0.5 text-[11.5px] font-semibold text-[#1ed760]">
            <ShieldCheck size={12} aria-hidden="true" />
            {activeUsers.crashFree7dPct}% crash-free
          </span>
        )}
      </div>

      {/* Divider on wide screens */}
      <div className="hidden h-4 w-px bg-[rgba(196,181,253,0.14)] xl:block" aria-hidden="true" />

      {/* Right: Issues Summary */}
      <div className="flex flex-wrap items-center gap-x-4 gap-y-1.5">
        <span className="inline-flex items-center gap-1.5 text-[12px] text-[#b3b3b3]">
          <Sparkles size={13} className="text-[#c084fc]" aria-hidden="true" />
          <span>Open</span>
          <strong className="font-mono-code text-[13px] font-bold text-white">
            {loading ? '–' : summary.openCount}
          </strong>
        </span>

        <span className="inline-flex items-center gap-1.5 text-[12px] text-[#b3b3b3]">
          <AlertOctagon
            size={13}
            className={summary.fatal24h > 0 ? 'live-pulse text-[#ff5c6c]' : 'text-[#1ed760]'}
            aria-hidden="true"
          />
          <span>Crashes 24h</span>
          <strong
            className={`font-mono-code text-[13px] font-bold ${
              summary.fatal24h > 0 ? 'text-[#ff5c6c]' : 'text-[#1ed760]'
            }`}
          >
            {loading ? '–' : summary.fatal24h}
          </strong>
        </span>

        <span
          className="inline-flex items-center gap-1.5 text-[12px] text-[#b3b3b3]"
          title="Deduplicated unique phones that sent at least one error report in the last 7 days"
        >
          <Smartphone size={13} className="text-[#a855f7]" aria-hidden="true" />
          <span>Hit 7d</span>
          <strong className="font-mono-code text-[13px] font-bold text-white">
            {loading && userLoading ? '–' : uniqueAffected7d}
          </strong>
        </span>

        <span className="hidden text-[12px] text-[#9b94ab] sm:inline">
          Top:{' '}
          <strong className="font-semibold text-[#e5e2ee]">
            {loading ? '–' : categoryLabel(summary.topCategory)}
          </strong>
        </span>
      </div>
    </section>
  );
}

function MetricPill({
  label,
  value,
  loading,
  accent,
}: {
  label: string;
  value?: number;
  loading: boolean;
  accent: string;
}) {
  return (
    <span className="inline-flex items-baseline gap-1.5 text-[12px] text-[#9b94ab]">
      <span>{label}</span>
      <strong
        className="font-mono-code text-[13.5px] font-bold"
        style={{ color: accent }}
      >
        {loading ? '–' : value ?? 0}
      </strong>
    </span>
  );
}
