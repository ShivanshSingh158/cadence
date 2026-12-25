import { NumberTicker } from '../ui/NumberTicker';
import { TiltCard } from '../ui/TiltCard';

export function StatsWrappedCard() {
  return (
    <div className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1fr_1fr] md:gap-12">
      <div className="relative z-10 flex items-center justify-center">
        <div className="relative flex w-full max-w-[390px] items-center justify-center gap-4">
          {/* Real Listening Stats screenshot */}
          <TiltCard maxDeg={5} className="w-[180px] shrink-0 sm:w-[196px]">
            <div className="overflow-hidden rounded-[22px] border border-white/[0.14] bg-[#0a0c10] p-1.5 shadow-[0_24px_56px_rgba(0,0,0,0.62)]">
              <img
                src="/screenshots/stats.webp"
                alt="Cadence Music listening stats"
                loading="lazy"
                className="aspect-[9/16] w-full rounded-[17px] object-cover object-top"
              />
            </div>
          </TiltCard>

          {/* Compact frosted metric card */}
          <div className="flex flex-col justify-between rounded-[22px] border border-[#1ed760]/25 bg-[#0e1416]/92 p-5 shadow-[0_20px_48px_rgba(0,0,0,0.5)] backdrop-blur-xl">
            <div className="text-[11.5px] font-semibold uppercase tracking-[0.06em] text-[#1ed760]">
              On-device only
            </div>
            <div className="mt-4 text-[12px] font-medium text-[#b3b3b3]">
              Minutes listened
            </div>
            <div className="mt-1 text-[34px] font-extrabold leading-none tracking-[-0.04em] text-white tabular-slashed sm:text-[38px]">
              <NumberTicker value={92876} start={92100} durationMs={1600} />
            </div>
            <div className="mt-4 flex h-10 items-end gap-1.5" aria-hidden="true">
              {[38, 62, 48, 86, 70, 100, 74].map((h, i) => (
                <span
                  key={i}
                  className="flex-1 rounded-full"
                  style={{
                    height: `${h}%`,
                    background:
                      i === 5
                        ? 'linear-gradient(180deg, #1ed760 0%, #0f766e 100%)'
                        : 'rgba(255,255,255,0.16)',
                  }}
                />
              ))}
            </div>
          </div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <span className="text-[13.5px] font-semibold text-[#1ed760]">Private analytics</span>
        <h3 className="text-[clamp(28px,3.8vw,42px)] font-extrabold leading-[1.07] tracking-[-0.03em] text-white">
          Your listening year, kept private
        </h3>
        <p className="max-w-[420px] text-[16px] leading-[1.58] text-[#b3b3b3]">
          See your top artists, favorite songs, and weekly streaks — all calculated right on your own phone.
        </p>
      </div>
    </div>
  );
}
