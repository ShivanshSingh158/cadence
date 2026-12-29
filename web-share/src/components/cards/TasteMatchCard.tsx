import { useRef } from 'react';
import { motion, useInView, useReducedMotion } from 'motion/react';
import { NumberTicker } from '../ui/NumberTicker';
import { TiltCard } from '../ui/TiltCard';

export function TasteMatchCard() {
  const ref = useRef<HTMLDivElement>(null);
  const inView = useInView(ref, { once: true, amount: 'some' });
  const prefersReduced = useReducedMotion();

  return (
    <div
      ref={ref}
      className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1.05fr_0.95fr] md:gap-12"
    >
      <div className="relative z-10 flex items-center justify-center gap-4">
        <TiltCard maxDeg={5} className="w-[178px] shrink-0 sm:w-[196px]">
          <div className="overflow-hidden rounded-[22px] border border-[rgba(196,181,253,0.16)] bg-[#0b0e12] p-1.5 shadow-[0_24px_56px_rgba(0,0,0,0.65)]">
            <img
              src="/screenshots/home.webp"
              alt="Cadence Music personalized Home feed"
              loading="eager"
              decoding="async"
              className="aspect-[9/16] w-full rounded-[17px] object-cover object-top"
            />
          </div>
        </TiltCard>

        {/* Explicitly labeled sample match card */}
        <div className="relative flex w-[176px] flex-col items-start overflow-hidden rounded-[22px] border border-[#1ed760]/22 bg-[#0e1518]/95 p-5">
          <div className="relative mb-3 h-14 w-24" aria-hidden="true">
            <motion.div
              initial={prefersReduced ? { x: 0 } : { x: -14 }}
              animate={inView ? { x: 0 } : undefined}
              transition={{ type: 'spring', stiffness: 240, damping: 24 }}
              className="absolute left-0 top-1 h-12 w-12 rounded-full border border-[#1ed760]/75 bg-[#1ed760]/20"
            />
            <motion.div
              initial={prefersReduced ? { x: 0 } : { x: 14 }}
              animate={inView ? { x: 0 } : undefined}
              transition={{ type: 'spring', stiffness: 240, damping: 24, delay: 0.06 }}
              className="absolute left-7 top-1 h-12 w-12 rounded-full border border-[#c084fc]/75 bg-[#a855f7]/22"
            />
          </div>
          <div className="font-mono-meta text-[10.5px] uppercase text-[#9b96ad]">
            Example match
          </div>
          <div className="mt-1 text-[36px] font-extrabold leading-none tracking-[-0.04em] text-white tabular-slashed">
            <NumberTicker value={87} start={64} durationMs={1500} suffix="%" />
          </div>
          <div className="mt-2 font-mono-meta text-[10.5px] uppercase text-[#1ed760]">
            Spotify · YT Music
          </div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <span className="text-[13.5px] font-semibold text-[#1ed760]">Two-way sync</span>
        <h3 className="text-[clamp(26px,3.4vw,40px)] font-extrabold leading-[1.08] tracking-[-0.032em] text-white">
          Bring your Spotify &amp; YouTube taste with you
        </h3>
        <p className="max-w-[44ch] text-[16px] leading-[1.6] text-[#c4c0d2]">
          Keep your saved songs and favorite artists synced smoothly without rebuilding your library from scratch.
        </p>
      </div>
    </div>
  );
}
