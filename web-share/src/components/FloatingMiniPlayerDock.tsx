import { useEffect, useState } from 'react';
import {
  AnimatePresence,
  motion,
  useMotionValueEvent,
  useScroll,
  useSpring,
} from 'motion/react';
import { Pause, Play, SkipBack, SkipForward, X } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { CadenceLogo } from './CadenceLogo';

const TRACK_SECTIONS = [
  { id: 'top', label: 'Cadence Music' },
  { id: 'showcase', label: 'App previews' },
  { id: 'features', label: 'Fresh ways' },
  { id: 'bento', label: 'Everyday essentials' },
  { id: 'highlights', label: 'Listening moments' },
  { id: 'studio-deck', label: 'Studio Deck' },
  { id: 'how-it-works', label: 'Three steps' },
  { id: 'releases', label: 'Release history' },
  { id: 'release', label: 'Latest release' },
  { id: 'roadmap', label: 'Roadmap' },
  { id: 'faq', label: 'FAQ' },
] as const;

export function FloatingMiniPlayerDock() {
  const { isPlaying, togglePlaying, prefersReduced } = useMotionPlayback();
  const [visible, setVisible] = useState(false);
  const [dismissed, setDismissed] = useState(false);
  const [activeIdx, setActiveIdx] = useState(0);

  const { scrollY, scrollYProgress } = useScroll();
  const progress = useSpring(scrollYProgress, {
    stiffness: 200,
    damping: 32,
    restDelta: 0.001,
  });

  useMotionValueEvent(scrollY, 'change', (latest) => {
    const docH = document.documentElement.scrollHeight;
    const winH = window.innerHeight;
    const nearBottom = docH - (latest + winH) < 180;
    setVisible(latest > 340 && !nearBottom);
  });

  useEffect(() => {
    if (typeof window === 'undefined' || !('IntersectionObserver' in window)) return;
    const els = TRACK_SECTIONS.map((s) => document.getElementById(s.id)).filter(
      (el): el is HTMLElement => Boolean(el)
    );
    if (els.length === 0) return;

    const obs = new IntersectionObserver(
      (entries) => {
        const hit = entries
          .filter((e) => e.isIntersecting)
          .sort((a, b) => b.intersectionRatio - a.intersectionRatio)[0];
        if (!hit?.target.id) return;
        const found = TRACK_SECTIONS.findIndex((s) => s.id === hit.target.id);
        if (found >= 0) setActiveIdx(found);
      },
      { rootMargin: '-28% 0px -48% 0px', threshold: [0.05, 0.25, 0.5] }
    );

    els.forEach((el) => obs.observe(el));
    return () => obs.disconnect();
  }, []);

  const jumpTo = (index: number) => {
    const clamped = Math.max(0, Math.min(TRACK_SECTIONS.length - 1, index));
    const target = document.getElementById(TRACK_SECTIONS[clamped].id);
    if (!target) return;
    setActiveIdx(clamped);
    target.scrollIntoView({
      behavior: prefersReduced ? 'auto' : 'smooth',
      block: 'start',
    });
  };

  const current = TRACK_SECTIONS[activeIdx] ?? TRACK_SECTIONS[0];

  return (
    <AnimatePresence>
      {visible && !dismissed && (
        <motion.aside
          aria-label="Scroll-synced mini player"
          initial={prefersReduced ? { opacity: 0 } : { opacity: 0, y: 28, scale: 0.96 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: 28, scale: 0.96 }}
          transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
          className="fixed bottom-3 left-1/2 z-[95] w-[calc(100%-20px)] max-w-[520px] -translate-x-1/2 overflow-hidden rounded-2xl border border-[rgba(255, 255, 255,0.2)] bg-[#181818]/94 backdrop-blur-xl shadow-[0_20px_56px_rgba(18, 18, 18,0.72)] sm:bottom-4 sm:w-[calc(100%-32px)]"
        >
          <div className="flex h-[56px] items-center justify-between gap-2 px-3 sm:h-[58px] sm:gap-2.5 sm:px-4">
            <div className="flex min-w-0 flex-1 items-center gap-2.5">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border border-[rgba(255, 255, 255,0.18)] bg-[#242424]">
                <CadenceLogo size={20} />
              </div>
              <div className="min-w-0">
                <div className="hidden text-[11px] font-medium text-[#b3b3b3] sm:block">
                  Now viewing
                </div>
                <AnimatePresence mode="wait">
                  <motion.div
                    key={current.id}
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 6 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 1 } : { opacity: 0, y: -6 }}
                    transition={{ duration: 0.2, ease: [0.22, 1, 0.36, 1] }}
                    className="truncate text-[13.5px] font-bold text-[#ffffff]"
                  >
                    {current.label}
                  </motion.div>
                </AnimatePresence>
              </div>

              <div
                aria-hidden="true"
                className="ml-1 hidden h-4 items-end gap-[2px] sm:flex"
              >
                <span
                  className={`h-3 w-[2.5px] rounded-full bg-[#1db954] ${
                    isPlaying ? 'eq-bar-1' : 'scale-y-[0.35]'
                  }`}
                />
                <span
                  className={`h-4 w-[2.5px] rounded-full bg-[#1ed760] ${
                    isPlaying ? 'eq-bar-2' : 'scale-y-[0.5]'
                  }`}
                />
                <span
                  className={`h-2.5 w-[2.5px] rounded-full bg-[#1ed760] ${
                    isPlaying ? 'eq-bar-3' : 'scale-y-[0.3]'
                  }`}
                />
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-1">
              <button
                type="button"
                aria-label="Previous section"
                disabled={activeIdx === 0}
                onClick={() => jumpTo(activeIdx - 1)}
                className="inline-flex h-8 w-8 items-center justify-center rounded-full text-[#b3b3b3] transition-colors hover:bg-[rgba(255, 255, 255,0.1)] hover:text-[#ffffff] disabled:opacity-35"
              >
                <SkipBack size={15} strokeWidth={2} />
              </button>

              <button
                type="button"
                onClick={togglePlaying}
                aria-pressed={!isPlaying}
                aria-label={isPlaying ? 'Pause site animations' : 'Play site animations'}
                className="inline-flex h-9 w-9 items-center justify-center rounded-full bg-[#1ed760] text-[#000000] transition-[transform,filter] hover:brightness-105 active:scale-95"
              >
                {isPlaying ? (
                  <Pause size={15} strokeWidth={2.4} className="fill-current" />
                ) : (
                  <Play size={15} strokeWidth={2.4} className="ml-0.5 fill-current" />
                )}
              </button>

              <button
                type="button"
                aria-label="Next section"
                disabled={activeIdx === TRACK_SECTIONS.length - 1}
                onClick={() => jumpTo(activeIdx + 1)}
                className="inline-flex h-8 w-8 items-center justify-center rounded-full text-[#b3b3b3] transition-colors hover:bg-[rgba(255, 255, 255,0.1)] hover:text-[#ffffff] disabled:opacity-35"
              >
                <SkipForward size={15} strokeWidth={2} />
              </button>

              <button
                type="button"
                aria-label="Dismiss mini player"
                onClick={() => setDismissed(true)}
                className="ml-0.5 inline-flex h-7 w-7 items-center justify-center rounded-full text-[#b3b3b3] transition-colors hover:bg-[rgba(255, 255, 255,0.1)] hover:text-[#ffffff]"
              >
                <X size={13} strokeWidth={2.2} />
              </button>
            </div>
          </div>

          <div className="relative h-[2.5px] w-full bg-white/10">
            <motion.div
              className="absolute inset-0 origin-left"
              style={{
                scaleX: progress,
                background: 'linear-gradient(90deg, #1db954 0%, #1ed760 50%, #1ed760 100%)',
              }}
            />
          </div>
        </motion.aside>
      )}
    </AnimatePresence>
  );
}
