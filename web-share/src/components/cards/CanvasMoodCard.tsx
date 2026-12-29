import { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { CANVAS_MOODS } from '../../data/siteContent';
import { TiltCard } from '../ui/TiltCard';

export function CanvasMoodCard() {
  const [idx, setIdx] = useState(0);
  const { isPlaying, prefersReduced } = useMotionPlayback();

  useEffect(() => {
    if (!isPlaying || prefersReduced) return;
    const id = window.setInterval(() => {
      setIdx((prev) => (prev + 1) % CANVAS_MOODS.length);
    }, 3600);
    return () => window.clearInterval(id);
  }, [isPlaying, prefersReduced]);

  const current = CANVAS_MOODS[idx];

  return (
    <div className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1.05fr_0.95fr] md:gap-12">
      <div className="relative z-10 flex flex-col items-center justify-center gap-3">
        <TiltCard maxDeg={5} className="w-full max-w-[260px]">
          <div className="relative overflow-hidden rounded-[22px] border border-[#c084fc]/22 bg-[#0c0916] p-1.5 shadow-[0_26px_60px_rgba(0,0,0,0.65)]">
            <div className="relative aspect-[9/16] max-h-[340px] w-full overflow-hidden rounded-[17px]">
              <img
                src="/screenshots/lyrics.webp"
                alt="Cadence Music live synced lyrics"
                loading="eager"
                decoding="async"
                className="h-full w-full object-cover object-top"
              />
              <AnimatePresence mode="wait">
                <motion.div
                  key={current.id}
                  aria-hidden="true"
                  initial={{ opacity: 0, clipPath: 'inset(100% 0% 0% 0%)' }}
                  animate={{ opacity: 0.36, clipPath: 'inset(0% 0% 0% 0%)' }}
                  exit={{ opacity: 0 }}
                  transition={{ duration: 0.55, ease: [0.22, 1, 0.36, 1] }}
                  className="pointer-events-none absolute inset-0 mix-blend-screen"
                  style={{ background: current.accent }}
                />
              </AnimatePresence>
            </div>
          </div>
        </TiltCard>

        <div className="flex w-full max-w-[260px] flex-col gap-1">
          {/* 44px accessible touch targets wrapping crisp 4px visual indicator bars */}
          <div className="flex items-center gap-1.5">
            {CANVAS_MOODS.map((m, i) => (
              <button
                key={m.id}
                type="button"
                aria-label={`Preview ${m.mood}`}
                aria-pressed={i === idx}
                onClick={() => setIdx(i)}
                className="group flex min-h-[44px] flex-1 items-center"
              >
                <span
                  className={`block h-[4px] w-full rounded-full transition-colors duration-300 ${
                    i === idx ? 'bg-[#1ed760]' : 'bg-white/20 group-hover:bg-white/40'
                  }`}
                />
              </button>
            ))}
          </div>
          <div className="min-h-[38px] text-center">
            <AnimatePresence mode="wait">
              <motion.div
                key={current.id}
                initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 5 }}
                animate={{ opacity: 1, y: 0 }}
                exit={prefersReduced ? { opacity: 1 } : { opacity: 0, y: -5 }}
                transition={{ duration: 0.24, ease: [0.16, 1, 0.3, 1] }}
              >
                <div className="text-[13.5px] font-bold text-white">{current.mood}</div>
                <p className="mt-0.5 text-[12px] text-[#9b96ad]">{current.lyric}</p>
              </motion.div>
            </AnimatePresence>
          </div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <span className="text-[13.5px] font-semibold text-[#c084fc]">Live lyrics &amp; Canvas</span>
        <h3 className="text-[clamp(26px,3.4vw,40px)] font-extrabold leading-[1.08] tracking-[-0.032em] text-white">
          Soundtrack your mood with live lyrics
        </h3>
        <p className="max-w-[44ch] text-[16px] leading-[1.6] text-[#c4c0d2]">
          Looping motion art plays smoothly whenever ready and keeps crisp album cover art visible if data slows down.
        </p>
      </div>
    </div>
  );
}
