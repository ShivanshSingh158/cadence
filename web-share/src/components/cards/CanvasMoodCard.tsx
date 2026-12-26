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
    <div className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1fr_1fr] md:gap-12">
      <div className="relative z-10 flex flex-col items-center justify-center gap-3">
        <TiltCard maxDeg={5} className="w-full max-w-[260px]">
          <div className="relative overflow-hidden rounded-[22px] bg-[#0c0916] p-1.5 shadow-[0_22px_52px_rgba(0,0,0,0.62)]">
            <div className="relative aspect-[9/16] max-h-[340px] w-full overflow-hidden rounded-[17px]">
              <img
                src="/screenshots/lyrics.webp"
                alt="Cadence Music live synced lyrics"
                loading="lazy"
                className="h-full w-full object-cover object-top"
              />
              <div className="pointer-events-none absolute inset-x-0 bottom-0 bg-gradient-to-t from-[#09080e]/95 via-[#09080e]/60 to-transparent p-4">
                <AnimatePresence mode="wait">
                  <motion.div
                    key={current.id}
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 8 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 1 } : { opacity: 0, y: -8 }}
                    transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <div className="text-[16px] font-bold text-white">{current.mood}</div>
                    <p className="mt-0.5 text-[12px] text-white/80">{current.lyric}</p>
                  </motion.div>
                </AnimatePresence>
              </div>
            </div>
          </div>
        </TiltCard>

        <div className="flex w-full max-w-[260px] items-center gap-1" role="group" aria-label="Preview lyric mood">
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
                className={`block h-1.5 w-full rounded-full transition-colors duration-200 ${
                  i === idx ? 'bg-[#c084fc]' : 'bg-white/20 group-hover:bg-white/40'
                }`}
              />
            </button>
          ))}
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <h3 className="text-[clamp(26px,3.6vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          Synced lyrics and Canvas
        </h3>
        <p className="max-w-[420px] text-[16px] leading-[1.58] text-[#b3b3b3]">
          Looping motion art plays smoothly whenever ready and keeps crisp album cover art visible when data slows down.
        </p>
      </div>
    </div>
  );
}
