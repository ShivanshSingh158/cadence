import { NumberTicker } from '../ui/NumberTicker';
import { TiltCard } from '../ui/TiltCard';

export function StatsWrappedCard() {
  return (
    <div className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1fr_1fr] md:gap-12">
      <div className="relative z-10 flex items-center justify-center gap-7 sm:gap-9">
        <TiltCard maxDeg={5} className="w-[168px] shrink-0 sm:w-[190px]">
          <div className="overflow-hidden rounded-[22px] bg-[#0a0c10] p-1.5 shadow-[0_22px_52px_rgba(0,0,0,0.62)]">
            <img
              src="/screenshots/stats.webp"
              alt="Cadence Music listening stats"
              loading="lazy"
              className="aspect-[9/16] w-full rounded-[17px] object-cover object-top"
            />
          </div>
        </TiltCard>

        {/* Open borderless stat block directly on deck surface (zero nested card) */}
        <div className="flex flex-col border-l border-[rgba(30,215,96,0.3)] pl-5">
          <div className="text-[12px] font-medium text-[#b3b3b3]">
            On-device minutes
          </div>
          <div className="mt-1.5 text-[34px] font-extrabold leading-none tracking-[-0.035em] text-white tabular-slashed sm:text-[42px]">
            <NumberTicker value={92876} start={92100} durationMs={1600} />
          </div>
          <div className="mt-4 flex h-10 w-[124px] items-end gap-1.5" aria-hidden="true">
            {[38, 62, 48, 86, 70, 100, 74].map((h, i) => (
              <span
                key={i}
                className="flex-1 rounded-sm"
                style={{
                  height: `${h}%`,
                  backgroundColor: i === 5 ? '#1ed760' : 'rgba(255,255,255,0.16)',
                }}
              />
            ))}
          </div>
          <p className="mt-3 text-[12px] font-medium text-[#1ed760]">
            Stored locally only
          </p>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <h3 className="text-[clamp(26px,3.6vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          Private listening stats
        </h3>
        <p className="max-w-[420px] text-[16px] leading-[1.58] text-[#b3b3b3]">
          See your top songs, favorite artists, and podcast episodes — calculated entirely on your own phone with zero tracking SDKs.
        </p>
      </div>
    </div>
  );
}
