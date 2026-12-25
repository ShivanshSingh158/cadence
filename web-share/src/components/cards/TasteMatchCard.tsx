import { useRef } from 'react';
import { motion, useInView, useReducedMotion } from 'motion/react';
import { NumberTicker } from '../ui/NumberTicker';

export function TasteMatchCard() {
  const ref = useRef<HTMLDivElement>(null);
  const inView = useInView(ref, { once: true, amount: 0.35 });
  const prefersReduced = useReducedMotion();

  return (
    <div
      ref={ref}
      className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1fr_1fr] md:gap-12"
    >
      <div className="relative z-10 flex min-h-[260px] items-center justify-center">
        <div className="relative flex w-full max-w-[380px] items-center justify-end overflow-hidden rounded-[24px] border border-white/18 bg-[#004c37]/65 p-6">
          <div className="relative h-44 w-56" aria-hidden="true">
            <motion.div
              initial={prefersReduced ? { x: 0 } : { x: -34 }}
              animate={inView ? { x: 0 } : undefined}
              transition={{ type: 'spring', stiffness: 90, damping: 16 }}
              className="absolute left-2 top-5 h-32 w-32 rounded-full bg-[#facc15]/88"
            />
            <motion.div
              initial={prefersReduced ? { x: 0 } : { x: 34 }}
              animate={inView ? { x: 0 } : undefined}
              transition={{ type: 'spring', stiffness: 90, damping: 16, delay: 0.08 }}
              className="absolute right-2 top-1 h-32 w-32 rounded-full bg-[#fb6338]/86 mix-blend-screen"
            />
          </div>

          <div className="absolute left-5 top-5 rounded-2xl bg-[#c9f8e4] px-5 py-4 text-[#07241a]">
            <div className="text-[12px] font-semibold">Playlists matched</div>
            <div className="mt-1 text-[38px] font-extrabold leading-none tracking-[-0.04em]">
              <NumberTicker value={87} start={64} durationMs={1500} suffix="%" />
            </div>
            <div className="mt-2 flex items-center -space-x-2" aria-hidden="true">
              <span className="h-6 w-6 rounded-full border-2 border-[#c9f8e4] bg-[#facc15]" />
              <span className="h-6 w-6 rounded-full border-2 border-[#c9f8e4] bg-[#fb6338]" />
            </div>
          </div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3">
        <h3 className="text-[clamp(28px,3.8vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          Bring your Spotify &amp; YouTube taste with you
        </h3>
        <p className="max-w-[400px] text-[16px] leading-[1.55] text-white/90">
          Keep your saved songs and favorite artists synced smoothly without rebuilding your library from scratch.
        </p>
      </div>
    </div>
  );
}
