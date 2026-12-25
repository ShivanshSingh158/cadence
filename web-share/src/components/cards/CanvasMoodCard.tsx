import { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { CANVAS_MOODS } from '../../data/siteContent';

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
      <div className="relative z-10 flex items-center justify-center">
        <div className="relative w-full max-w-[320px] overflow-hidden rounded-[26px] border border-white/22 bg-[#160a38]/65 p-5 backdrop-blur-xl">
          <div className="relative flex aspect-square w-full flex-col justify-end overflow-hidden rounded-[18px] border border-white/15 bg-[#0a061c] p-6">
            <AnimatePresence mode="wait">
              <motion.div
                key={current.id}
                aria-hidden="true"
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                exit={{ opacity: 0 }}
                transition={{ duration: 0.7, ease: [0.22, 1, 0.36, 1] }}
                className="pointer-events-none absolute inset-0"
                style={{ background: current.accent }}
              />
            </AnimatePresence>

            <AnimatePresence mode="wait">
              <motion.div
                key={current.id}
                initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                animate={{ opacity: 1, y: 0 }}
                exit={prefersReduced ? { opacity: 1 } : { opacity: 0, y: -10 }}
                transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}
                className="relative z-10"
              >
                <div className="text-[26px] font-extrabold leading-[1.12] tracking-[-0.03em] text-white">
                  {current.mood}
                </div>
                <p className="mt-2 text-[14px] font-medium text-white/82">
                  {current.lyric}
                </p>
              </motion.div>
            </AnimatePresence>
          </div>

          <div className="mt-4 flex items-center gap-2">
            {CANVAS_MOODS.map((m, i) => (
              <button
                key={m.id}
                type="button"
                aria-label={`Preview ${m.mood}`}
                aria-pressed={i === idx}
                onClick={() => setIdx(i)}
                className={`h-1.5 flex-1 rounded-full transition-colors ${
                  i === idx ? 'bg-white' : 'bg-white/25 hover:bg-white/45'
                }`}
              />
            ))}
          </div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3">
        <h3 className="text-[clamp(28px,3.8vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          Soundtrack your mood with live lyrics
        </h3>
        <p className="max-w-[400px] text-[16px] leading-[1.55] text-white/90">
          Looping motion art plays smoothly whenever ready and keeps crisp album cover art visible if data slows down.
        </p>
      </div>
    </div>
  );
}
