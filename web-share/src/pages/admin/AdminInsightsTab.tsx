import { useMemo } from 'react';
import { motion, useReducedMotion } from 'motion/react';
import { BarChart3 } from 'lucide-react';
import { SpotlightCard } from '../../components/ui/SpotlightCard';
import { NumberTicker } from '../../components/ui/NumberTicker';
import { categoryLabel, type DiagnosticIssue } from './adminTypes';

interface AdminInsightsTabProps {
  issues: DiagnosticIssue[];
  loading: boolean;
}

export function AdminInsightsTab({ issues, loading }: AdminInsightsTabProps) {
  const prefersReduced = useReducedMotion();

  const stats = useMemo(() => {
    const bySev = { FATAL: 0, ERROR: 0, WARN: 0 };
    const byCat: Record<string, number> = {};
    const byBuild: Record<string, number> = {};
    const byBuildType = { release: 0, debug: 0 };
    let solved = 0;

    for (const it of issues) {
      const count = it.occurrence_count || 1;
      if (it.severity === 'FATAL') bySev.FATAL += count;
      else if (it.severity === 'ERROR') bySev.ERROR += count;
      else bySev.WARN += count;

      byCat[it.category] = (byCat[it.category] || 0) + count;
      const bKey = it.version_name ? `v${it.version_name}` : `Build ${it.last_version_code}`;
      byBuild[bKey] = (byBuild[bKey] || 0) + count;

      if (String(it.build_type || '').toLowerCase() === 'debug') byBuildType.debug += count;
      else byBuildType.release += count;

      if (it.status === 'fixed') solved++;
    }

    const totalEvents = bySev.FATAL + bySev.ERROR + bySev.WARN;
    const catList = Object.entries(byCat).sort((a, b) => b[1] - a[1]).slice(0, 6);
    const buildList = Object.entries(byBuild).sort((a, b) => b[1] - a[1]).slice(0, 6);
    const solvedPct = issues.length ? Math.round((solved / issues.length) * 100) : 0;

    return { bySev, totalEvents, catList, buildList, byBuildType, solved, solvedPct };
  }, [issues]);

  if (loading) {
    return (
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        {[0, 1, 2, 3].map((i) => (
          <div key={i} className="admin-shimmer h-56 rounded-2xl" />
        ))}
      </div>
    );
  }

  if (issues.length === 0) {
    return (
      <div className="film-grain flex flex-col items-center justify-center rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/90 px-6 py-16 text-center">
        <div className="mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-[rgba(168,85,247,0.14)] text-[#c084fc]">
          <BarChart3 size={28} strokeWidth={2} aria-hidden="true" />
        </div>
        <h3 className="text-[19px] font-bold text-white">No chart data yet</h3>
        <p className="mt-1.5 max-w-[380px] text-[14.5px] leading-[1.55] text-[#9b94ab]">
          As soon as your first automatic crash or error report arrives, breakdowns will light up here automatically.
        </p>
      </div>
    );
  }

  const maxCat = Math.max(1, stats.catList[0]?.[1] || 1);
  const maxBuild = Math.max(1, stats.buildList[0]?.[1] || 1);
  const ringR = 54;
  const ringC = 2 * Math.PI * ringR;
  const segs = [
    { key: 'FATAL', label: 'Crashes', value: stats.bySev.FATAL, color: '#ff5c6c' },
    { key: 'ERROR', label: 'Errors', value: stats.bySev.ERROR, color: '#ff8c52' },
    { key: 'WARN', label: 'Warnings', value: stats.bySev.WARN, color: '#ffb020' },
  ];
  let offsetAcc = 0;

  return (
    <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
      {/* Severity Donut */}
      <SpotlightCard className="film-grain rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/92 p-5">
        <h3 className="text-[16px] font-bold text-white">How serious are they?</h3>
        <p className="mt-0.5 text-[12.5px] text-[#9b94ab]">Total events grouped by level</p>

        <div className="mt-5 flex flex-col items-center gap-6 sm:flex-row">
          <div className="relative h-[140px] w-[140px] shrink-0">
            <svg viewBox="0 0 140 140" className="h-full w-full -rotate-90">
              <circle
                cx="70"
                cy="70"
                r={ringR}
                fill="none"
                stroke="rgba(255,255,255,0.06)"
                strokeWidth="16"
              />
              {segs.map((seg) => {
                const frac = stats.totalEvents > 0 ? seg.value / stats.totalEvents : 0;
                const dash = frac * ringC;
                const currentOffset = offsetAcc;
                offsetAcc += dash;
                if (dash <= 0) return null;
                return (
                  <motion.circle
                    key={seg.key}
                    cx="70"
                    cy="70"
                    r={ringR}
                    fill="none"
                    stroke={seg.color}
                    strokeWidth="16"
                    strokeLinecap="butt"
                    strokeDasharray={`${dash} ${ringC}`}
                    initial={prefersReduced ? { strokeDashoffset: -currentOffset } : { strokeDasharray: `0 ${ringC}` }}
                    animate={{ strokeDasharray: `${dash} ${ringC}`, strokeDashoffset: -currentOffset }}
                    transition={{ duration: prefersReduced ? 0 : 0.7, ease: [0.22, 1, 0.36, 1] }}
                  />
                );
              })}
            </svg>
            <div className="absolute inset-0 flex flex-col items-center justify-center">
              <span className="text-[26px] font-extrabold text-white">
                <NumberTicker value={stats.totalEvents} durationMs={650} />
              </span>
              <span className="text-[11px] font-medium text-[#9b94ab]">events</span>
            </div>
          </div>

          <div className="w-full space-y-3">
            {segs.map((seg) => {
              const pct = stats.totalEvents
                ? Math.round((seg.value / stats.totalEvents) * 100)
                : 0;
              return (
                <div key={seg.key} className="flex items-center justify-between gap-3">
                  <span className="flex items-center gap-2 text-[13.5px] font-medium text-[#e5e2ee]">
                    <span
                      className="h-2.5 w-2.5 rounded-full"
                      style={{ backgroundColor: seg.color }}
                    />
                    {seg.label}
                  </span>
                  <span className="font-mono-code text-[13px] font-semibold text-white">
                    {seg.value} <span className="text-[#8d869f]">({pct}%)</span>
                  </span>
                </div>
              );
            })}
          </div>
        </div>
      </SpotlightCard>

      {/* Top Problem Types */}
      <SpotlightCard className="film-grain rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/92 p-5">
        <h3 className="text-[16px] font-bold text-white">Top problem types</h3>
        <p className="mt-0.5 text-[12.5px] text-[#9b94ab]">Which errors happen most often</p>

        <div className="mt-5 space-y-3.5">
          {stats.catList.map(([cat, count], i) => {
            const pct = Math.max(6, Math.round((count / maxCat) * 100));
            return (
              <div key={cat}>
                <div className="mb-1.5 flex items-center justify-between text-[13px]">
                  <span className="font-semibold text-[#e5e2ee]">{categoryLabel(cat)}</span>
                  <span className="font-mono-code font-semibold text-[#c084fc]">{count}</span>
                </div>
                <div className="h-2.5 w-full overflow-hidden rounded-full bg-white/[0.06]">
                  <motion.div
                    initial={prefersReduced ? { width: `${pct}%` } : { width: 0 }}
                    animate={{ width: `${pct}%` }}
                    transition={{
                      duration: prefersReduced ? 0 : 0.65,
                      delay: prefersReduced ? 0 : i * 0.06,
                      ease: [0.22, 1, 0.36, 1],
                    }}
                    className="h-full rounded-full"
                    style={{
                      background: 'linear-gradient(90deg, #a855f7 0%, #c084fc 55%, #1ed760 100%)',
                    }}
                  />
                </div>
              </div>
            );
          })}
        </div>
      </SpotlightCard>

      {/* By App Version */}
      <SpotlightCard className="film-grain rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/92 p-5">
        <h3 className="text-[16px] font-bold text-white">Reports by app version</h3>
        <p className="mt-0.5 text-[12.5px] text-[#9b94ab]">
          See whether new updates reduced bugs
        </p>

        <div className="mt-5 space-y-3.5">
          {stats.buildList.map(([label, count], i) => {
            const pct = Math.max(6, Math.round((count / maxBuild) * 100));
            return (
              <div key={label}>
                <div className="mb-1.5 flex items-center justify-between text-[13px]">
                  <span className="font-mono-code font-semibold text-[#e5e2ee]">{label}</span>
                  <span className="font-mono-code font-semibold text-[#1ed760]">{count}</span>
                </div>
                <div className="h-2.5 w-full overflow-hidden rounded-full bg-white/[0.06]">
                  <motion.div
                    initial={prefersReduced ? { width: `${pct}%` } : { width: 0 }}
                    animate={{ width: `${pct}%` }}
                    transition={{
                      duration: prefersReduced ? 0 : 0.65,
                      delay: prefersReduced ? 0 : i * 0.06,
                      ease: [0.22, 1, 0.36, 1],
                    }}
                    className="h-full rounded-full bg-[#1ed760]/85"
                  />
                </div>
              </div>
            );
          })}
        </div>
      </SpotlightCard>

      {/* Release vs Debug + Solved Rate */}
      <SpotlightCard className="film-grain rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/92 p-5">
        <h3 className="text-[16px] font-bold text-white">Progress &amp; build split</h3>
        <p className="mt-0.5 text-[12.5px] text-[#9b94ab]">
          Solved issues vs real users &amp; test builds
        </p>

        <div className="mt-5 space-y-5">
          <div>
            <div className="mb-2 flex items-center justify-between text-[13.5px]">
              <span className="font-semibold text-white">Issues solved</span>
              <span className="font-mono-code font-bold text-[#1ed760]">{stats.solvedPct}%</span>
            </div>
            <div className="h-3 w-full overflow-hidden rounded-full bg-white/[0.06]">
              <motion.div
                initial={prefersReduced ? { width: `${stats.solvedPct}%` } : { width: 0 }}
                animate={{ width: `${stats.solvedPct}%` }}
                transition={{ duration: prefersReduced ? 0 : 0.7, ease: [0.22, 1, 0.36, 1] }}
                className="h-full rounded-full bg-[#1ed760]"
              />
            </div>
            <p className="mt-1.5 text-[12px] text-[#9b94ab]">
              {stats.solved} of {issues.length} grouped issues marked solved
            </p>
          </div>

          <div className="grid grid-cols-2 gap-3 border-t border-[rgba(196,181,253,0.08)] pt-4">
            <div className="rounded-xl bg-white/[0.04] p-3.5">
              <span className="text-[12px] text-[#9b94ab]">Release phones</span>
              <div className="mt-1 text-[24px] font-extrabold text-[#1ed760]">
                <NumberTicker value={stats.byBuildType.release} durationMs={650} />
              </div>
            </div>
            <div className="rounded-xl bg-white/[0.04] p-3.5">
              <span className="text-[12px] text-[#9b94ab]">Debug / tests</span>
              <div className="mt-1 text-[24px] font-extrabold text-[#c084fc]">
                <NumberTicker value={stats.byBuildType.debug} durationMs={650} />
              </div>
            </div>
          </div>
        </div>
      </SpotlightCard>
    </div>
  );
}
