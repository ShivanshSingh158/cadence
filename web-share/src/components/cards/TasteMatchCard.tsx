import { useRef } from 'react';
import { motion, useInView, useReducedMotion } from 'motion/react';
import { NumberTicker } from '../ui/NumberTicker';
import { TiltCard } from '../ui/TiltCard';

export function TasteMatchCard() {
  const ref = useRef<HTMLDivElement>(null);
  const inView = useInView(ref, { once: true, amount: 0.35 });
  const prefersReduced = useReducedMotion();

  return (
    <div
      ref={ref}
      className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1fr_1fr] md:gap-12"
    >
      <div className="relative z-10 flex items-center justify-center gap-4">
        <TiltCard maxDeg={5} className="w-[178px] shrink-0 sm:w-[196px]">
          <div className="overflow-hidden rounded-[22px] border border-white/[0.14] bg-[#0b0e12] p-1.5 shadow-[0_24px_56px_rgba(0,0,0,0.65)]">
            <img
              src="/screenshots/home.webp"
              alt="Cadence Music personalized Home feed"
              loading="lazy"
              className="aspect-[9/16] w-full rounded-[17px] object-cover object-top"
            />
          </div>
        </TiltCard>

        <div className="relative flex w-[176px] flex-col items-start overflow-hidden rounded-[22px] border border-[#1ed760]/25 bg-[#0e1518]/92 p-5 backdrop-blur-xl">
          <div className="relative mb-3 h-14 w-24" aria-hidden="true">
            <motion.div
              initial={prefersReduced ? { x: 0 } : { x: -16 }}
              animate={inView ? { x: 0 } : undefined}
              transition={{ type: 'spring', stiffness: 100, damping: 16 }}
              className="absolute left-0 top-1 h-12 w-12 rounded-full bg-[#1ed760]/75 blur-[1px]"
            />
            <motion.div
              initial={prefersReduced ? { x: 0 } : { x: 16 }}
              animate={inView ? { x: 0 } : undefined}
              transition={{ type: 'spring', stiffness: 100, damping: 16, delay: 0.08 }}
              className="absolute left-7 top-1 h-12 w-12 rounded-full bg-[#a855f7]/75 mix-blend-screen blur-[1px]"
            />
          </div>
          <div className="text-[12px] font-medium text-[#b3b3b3]">Playlists matched</div>
          <div className="mt-1 text-[38px] font-extrabold leading-none tracking-[-0.04em] text-white tabular-slashed">
            <NumberTicker value={87} start={64} durationMs={1500} suffix="%" />
          </div>
          <div className="mt-2 text-[11.5px] font-medium text-[#1ed760]">Spotify · YT Music</div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <span className="text-[13.5px] font-semibold text-[#1ed760]">Two-way sync</span>
        <h3 className="text-[clamp(28px,3.8vw,42px)] font-extrabold leading-[1.07] tracking-[-0.03em] text-white">
          Bring your Spotify &amp; YouTube taste with you
        </h3>
        <p className="max-w-[420px] text-[16px] leading-[1.58] text-[#b3b3b3]">
          Keep your saved songs and favorite artists synced smoothly without rebuilding your library from scratch.
        </p>
      </div>
    </div>
  );
}
