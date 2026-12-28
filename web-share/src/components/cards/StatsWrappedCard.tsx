import { useRef } from 'react';
import { motion, useInView, useReducedMotion } from 'motion/react';
import { NumberTicker } from '../ui/NumberTicker';
import { TiltCard } from '../ui/TiltCard';

const SAMPLE_BARS = [0.38, 0.62, 0.48, 0.86, 0.7, 1, 0.74] as const;

export function StatsWrappedCard() {
  const ref = useRef<HTMLDivElement>(null);
  const inView = useInView(ref, { once: true, amount: 'some' });
  const prefersReduced = useReducedMotion();

  return (
    <div
      ref={ref}
      className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1.05fr_0.95fr] md:gap-12"
    >
      <div className="relative z-10 flex items-center justify-center">
        <div className="relative flex w-full max-w-[390px] items-center justify-center gap-4">
          <TiltCard maxDeg={5} className="w-[178px] shrink-0 sm:w-[196px]">
            <div className="overflow-hidden rounded-[22px] border border-[rgba(196,181,253,0.16)] bg-[#0a0c10] p-1.5 shadow-[0_24px_56px_rgba(0,0,0,0.62)]">
              <img
                src="/screenshots/stats.webp"
                alt="Cadence Music listening stats"
                loading="eager"
                decoding="async"
                className="aspect-[9/16] w-full rounded-[17px] object-cover object-top"
              />
            </div>
          </TiltCard>

          {/* Explicitly labeled sample preview card (never fake live metrics) */}
          <div className="flex flex-col justify-between rounded-[22px] border border-[#1ed760]/22 bg-[#0e1416]/95 p-5 shadow-[0_20px_48px_rgba(0,0,0,0.5)]">
            <div className="font-mono-meta text-[10.5px] font-medium uppercase text-[#1ed760]">
              Sample year
            </div>
            <div className="mt-4 text-[12px] font-medium text-[#9b96ad]">
              Minutes listened
            </div>
            <div className="mt-1 text-[32px] font-extrabold leading-none tracking-[-0.04em] text-white tabular-slashed sm:text-[36px]">
              <NumberTicker value={92876} start={92100} durationMs={1600} />
            </div>
            <div className="mt-4 flex h-10 items-end gap-1.5" aria-hidden="true">
              {SAMPLE_BARS.map((h, i) => (
                <motion.span
                  key={i}
                  initial={prefersReduced ? { scaleY: h } : { scaleY: 0.08 }}
                  animate={inView ? { scaleY: h } : undefined}
                  transition={
                    prefersReduced
                      ? { duration: 0 }
                      : {
                          type: 'spring',
                          stiffness: 220,
                          damping: 24,
                          delay: 0.1 + i * 0.04,
                        }
                  }
                  className="h-full flex-1 origin-bottom rounded-full"
                  style={{
                    background:
                      i === 5
                        ? 'linear-gradient(180deg, #1ed760 0%, #14532d 100%)'
                        : 'rgba(196,181,253,0.2)',
                  }}
                />
              ))}
            </div>
            <div className="mt-2.5 font-mono-meta text-[10px] uppercase text-[#9b96ad]/80">
              On-device only
            </div>
          </div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <span className="text-[13.5px] font-semibold text-[#1ed760]">Private analytics</span>
        <h3 className="text-[clamp(26px,3.4vw,40px)] font-extrabold leading-[1.08] tracking-[-0.032em] text-white">
          Your listening year, kept private
        </h3>
        <p className="max-w-[44ch] text-[16px] leading-[1.6] text-[#c4c0d2]">
          See your top artists, favorite songs, and weekly streaks — all calculated right on your own phone.
        </p>
      </div>
    </div>
  );
}
