import { AlertOctagon, Flame, ShieldCheck, Smartphone, Sparkles, Users } from 'lucide-react';
import { BlurFade } from '../../components/ui/BlurFade';
import { SpotlightCard } from '../../components/ui/SpotlightCard';
import { NumberTicker } from '../../components/ui/NumberTicker';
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
  const userStats = [
    {
      label: 'Active today',
      value: activeUsers?.dau ?? 0,
      hint: 'Unique phones (UTC)',
      accent: '#1ed760',
    },
    {
      label: 'Last 7 days',
      value: activeUsers?.wau ?? 0,
      hint: 'Weekly active',
      accent: '#c084fc',
    },
    {
      label: 'Last 30 days',
      value: activeUsers?.mau ?? 0,
      hint: 'Monthly active',
      accent: '#a855f7',
    },
    {
      label: 'All-time seen',
      value: activeUsers?.totalSeen ?? 0,
      hint: 'Heartbeats + reports',
      accent: '#ffffff',
    },
    {
      label: 'Cloud accounts',
      value: activeUsers?.syncedAccounts ?? 0,
      hint: 'Signed-in profiles',
      accent: '#c084fc',
    },
  ];

  const cards = [
    {
      label: 'Needs attention',
      value: summary.openCount,
      sub: summary.openCount === 0 ? 'All caught up' : 'Open or in progress',
      icon: Sparkles,
      accent: '#c084fc',
      spot: 'rgba(168,85,247,0.2)',
    },
    {
      label: 'Crashes today',
      value: summary.fatal24h,
      sub: summary.fatal24h === 0 ? 'No crashes in 24h' : 'Needs a quick look',
      icon: AlertOctagon,
      accent: summary.fatal24h > 0 ? '#ff5c6c' : '#1ed760',
      spot: summary.fatal24h > 0 ? 'rgba(255,92,108,0.22)' : 'rgba(30,215,96,0.16)',
      pulse: summary.fatal24h > 0,
    },
    {
      label: 'Phones affected',
      value: summary.affectedInstalls7d,
      sub: 'Last 7 days',
      icon: Smartphone,
      accent: '#a855f7',
      spot: 'rgba(192,132,252,0.18)',
    },
    {
      label: 'Most common problem',
      textValue: categoryLabel(summary.topCategory),
      sub: summary.topCategory === 'NONE' ? 'Nothing reported yet' : 'Across all reports',
      icon: Flame,
      accent: '#1ed760',
      spot: 'rgba(30,215,96,0.18)',
    },
  ];

  return (
    <div className="space-y-3">
      {/* Live Active Users Strip */}
      <BlurFade delay={0} yOffset={10}>
        <section
          aria-label="Live active users"
          className="rounded-2xl border border-[rgba(30,215,96,0.22)] bg-[#111018] p-4 sm:p-5"
        >
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2.5">
              <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-[rgba(30,215,96,0.14)] text-[#1ed760]">
                <Users size={16} strokeWidth={2.1} aria-hidden="true" />
              </span>
              <div>
                <h2 className="text-[14px] font-bold text-white">Live app users</h2>
                <p className="text-[11.5px] text-[#9b94ab]">
                  Deduplicated anonymous daily check-ins (v1.4.35+) · refreshes every 30s
                </p>
              </div>
            </div>

            <div className="flex items-center gap-2">
              {activeUsers?.crashFree7dPct != null && (
                <span className="font-mono-code inline-flex items-center gap-1.5 rounded-full bg-[rgba(30,215,96,0.12)] px-3 py-1 text-[12px] font-semibold text-[#1ed760]">
                  <ShieldCheck size={13} aria-hidden="true" />
                  {activeUsers.crashFree7dPct}% crash-free (7d)
                </span>
              )}
              {onOpenUsers && (
                <button
                  type="button"
                  onClick={onOpenUsers}
                  className="rounded-full border border-[rgba(196,181,253,0.18)] bg-white/[0.04] px-3 py-1 text-[12px] font-semibold text-[#e5e0f5] transition-colors hover:border-[#1ed760] hover:text-white"
                >
                  View trend
                </button>
              )}
            </div>
          </div>

          <div className="mt-4 grid grid-cols-2 gap-2.5 sm:grid-cols-3 lg:grid-cols-5">
            {userStats.map((stat) => (
              <div
                key={stat.label}
                className="rounded-xl border border-[rgba(196,181,253,0.08)] bg-white/[0.03] px-3.5 py-3"
              >
                <div className="text-[12px] font-medium text-[#b3b3b3]">{stat.label}</div>
                {activeUsersLoading && !activeUsers ? (
                  <div className="admin-shimmer mt-2 h-7 w-14 rounded-md" />
                ) : (
                  <div
                    className="mt-1 text-[26px] font-extrabold leading-[1.1] tracking-[-0.03em]"
                    style={{ color: stat.accent }}
                  >
                    <NumberTicker value={stat.value} durationMs={650} />
                  </div>
                )}
                <div className="mt-1 text-[11px] text-[#9b94ab]">{stat.hint}</div>
              </div>
            ))}
          </div>
        </section>
      </BlurFade>

      <section
        aria-label="Summary metrics"
        className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4"
      >
      {cards.map((card, i) => {
        const Icon = card.icon;
        return (
          <BlurFade key={card.label} delay={i * 0.05} yOffset={14}>
            <SpotlightCard
              spotlightColor={card.spot}
              className="h-full rounded-2xl border border-[rgba(196,181,253,0.12)] bg-[#111018] p-4 transition-colors hover:border-[rgba(196,181,253,0.24)] sm:p-5"
            >
              <div className="relative z-10 flex items-start justify-between gap-3">
                <span className="text-[13px] font-medium text-[#b3b3b3]">{card.label}</span>
                <span
                  className="flex h-8 w-8 items-center justify-center rounded-xl bg-white/[0.05]"
                  style={{ color: card.accent }}
                >
                  <Icon
                    size={16}
                    strokeWidth={2.1}
                    className={card.pulse ? 'live-pulse' : ''}
                    aria-hidden="true"
                  />
                </span>
              </div>

              {loading ? (
                <div className="admin-shimmer relative z-10 mt-3 h-9 w-24 rounded-lg" />
              ) : 'textValue' in card ? (
                <div
                  className="relative z-10 mt-2.5 truncate text-[22px] font-extrabold tracking-[-0.025em] text-white"
                  title={card.textValue}
                >
                  {card.textValue}
                </div>
              ) : (
                <div
                  className="relative z-10 mt-1.5 text-[34px] font-extrabold leading-[1.1] tracking-[-0.03em]"
                  style={{ color: card.pulse ? '#ff5c6c' : '#ffffff' }}
                >
                  <NumberTicker value={card.value ?? 0} durationMs={700} />
                </div>
              )}

              <p className="relative z-10 mt-1.5 text-[12px] text-[#9b94ab]">{card.sub}</p>
            </SpotlightCard>
          </BlurFade>
        );
      })}
      </section>
    </div>
  );
}
