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
      <div className="relative z-10 flex items-center justify-center gap-7 sm:gap-9">
        <TiltCard maxDeg={5} className="w-[168px] shrink-0 sm:w-[190px]">
          <div className="overflow-hidden rounded-[22px] bg-[#0b0e12] p-1.5 shadow-[0_22px_52px_rgba(0,0,0,0.62)]">
            <img
              src="/screenshots/home.webp"
              alt="Cadence Music personalized Home feed"
              loading="lazy"
              className="aspect-[9/16] w-full rounded-[17px] object-cover object-top"
            />
          </div>
        </TiltCard>

        {/* Open borderless stat block directly on deck surface (zero nested card) */}
        <div className="flex flex-col border-l border-[rgba(192,132,252,0.3)] pl-5">
          <div className="relative mb-3 h-10 w-18" aria-hidden="true">
            <motion.div
              initial={prefersReduced ? { x: 0 } : { x: -10 }}
              animate={inView ? { x: 0 } : undefined}
              transition={{ type: 'spring', stiffness: 110, damping: 18 }}
              className="absolute left-0 top-0 h-10 w-10 rounded-full bg-[#1ed760]/75"
            />
            <motion.div
              initial={prefersReduced ? { x: 0 } : { x: 10 }}
              animate={inView ? { x: 0 } : undefined}
              transition={{ type: 'spring', stiffness: 110, damping: 18, delay: 0.08 }}
              className="absolute left-6 top-0 h-10 w-10 rounded-full bg-[#a855f7]/75 mix-blend-screen"
            />
          </div>
          <div className="text-[12px] font-medium text-[#b3b3b3]">Playlists matched</div>
          <div className="mt-1 text-[36px] font-extrabold leading-none tracking-[-0.035em] text-white tabular-slashed">
            <NumberTicker value={87} start={64} durationMs={1500} suffix="%" />
          </div>
          <div className="mt-2 text-[12px] font-medium text-[#1ed760]">Spotify · YT Music</div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <h3 className="text-[clamp(26px,3.6vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          Bring your Spotify and YouTube Music library
        </h3>
        <p className="max-w-[420px] text-[16px] leading-[1.58] text-[#b3b3b3]">
          Keep your saved songs and favorite artists synced smoothly without rebuilding your playlists from scratch.
        </p>
      </div>
    </div>
  );
}
