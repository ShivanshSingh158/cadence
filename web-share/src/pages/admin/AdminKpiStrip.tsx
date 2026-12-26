import { AlertOctagon, Flame, Smartphone, Sparkles } from 'lucide-react';
import { BlurFade } from '../../components/ui/BlurFade';
import { SpotlightCard } from '../../components/ui/SpotlightCard';
import { NumberTicker } from '../../components/ui/NumberTicker';
import { categoryLabel, type DiagnosticSummary } from './adminTypes';

interface AdminKpiStripProps {
  summary: DiagnosticSummary;
  loading: boolean;
}

export function AdminKpiStrip({ summary, loading }: AdminKpiStripProps) {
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
              className="film-grain h-full rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/92 p-4 transition-colors hover:border-[rgba(196,181,253,0.24)] sm:p-5"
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
  );
}
