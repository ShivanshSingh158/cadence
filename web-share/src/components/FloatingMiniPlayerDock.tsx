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

const HIDE_OVER_SECTION_IDS = ['features', 'release'] as const;

export function FloatingMiniPlayerDock() {
  const { isPlaying, togglePlaying, prefersReduced } = useMotionPlayback();
  const [visible, setVisible] = useState(false);
  const [hiddenBySection, setHiddenBySection] = useState(false);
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
    const nearBottom = docH - (latest + winH) < 220;
    setVisible(latest > 380 && !nearBottom);
  });

  useEffect(() => {
    if (typeof window === 'undefined' || !('IntersectionObserver' in window)) return;
    const hideEls = HIDE_OVER_SECTION_IDS.map((id) => document.getElementById(id)).filter(
      (el): el is HTMLElement => Boolean(el)
    );
    if (hideEls.length === 0) return;

    const overlapping = new Set<string>();
    const hideObs = new IntersectionObserver(
      (entries) => {
        for (const e of entries) {
          if (e.isIntersecting) overlapping.add(e.target.id);
          else overlapping.delete(e.target.id);
        }
        setHiddenBySection(overlapping.size > 0);
      },
      { rootMargin: '-10% 0px -15% 0px', threshold: 0.05 }
    );

    hideEls.forEach((el) => hideObs.observe(el));
    return () => hideObs.disconnect();
  }, []);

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
      {visible && !hiddenBySection && !dismissed && (
        <motion.aside
          aria-label="Scroll-synced mini player"
          initial={prefersReduced ? { opacity: 0 } : { opacity: 0, y: 24, scale: 0.96 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: 24, scale: 0.96 }}
          transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
          className="fixed bottom-3 left-1/2 z-[95] w-[calc(100%-24px)] max-w-[380px] -translate-x-1/2 overflow-hidden rounded-full border border-[rgba(255,255,255,0.16)] bg-[#0e0c16]/82 backdrop-blur-xl shadow-[0_16px_42px_rgba(0,0,0,0.62)] sm:bottom-4"
        >
          <div className="flex h-[46px] items-center justify-between gap-2 pl-2.5 pr-1.5">
            <div className="flex min-w-0 flex-1 items-center gap-2">
              <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full border border-[rgba(255,255,255,0.14)] bg-[#171521]">
                <CadenceLogo size={16} />
              </div>
              <div className="min-w-0">
                <AnimatePresence mode="wait">
                  <motion.div
                    key={current.id}
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 5 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 1 } : { opacity: 0, y: -5 }}
                    transition={{ duration: 0.18, ease: [0.22, 1, 0.36, 1] }}
                    className="truncate text-[12.5px] font-semibold tracking-[-0.01em] text-[#f5f3ff]"
                  >
                    {current.label}
                  </motion.div>
                </AnimatePresence>
              </div>

              <div
                aria-hidden="true"
                className="ml-0.5 hidden h-3.5 items-end gap-[2px] sm:flex"
              >
                <span
                  className={`h-2.5 w-[2px] rounded-full bg-[#c084fc] ${
                    isPlaying ? 'eq-bar-1' : 'scale-y-[0.35]'
                  }`}
                />
                <span
                  className={`h-3.5 w-[2px] rounded-full bg-[#1ed760] ${
                    isPlaying ? 'eq-bar-2' : 'scale-y-[0.5]'
                  }`}
                />
                <span
                  className={`h-2 w-[2px] rounded-full bg-[#1ed760] ${
                    isPlaying ? 'eq-bar-3' : 'scale-y-[0.3]'
                  }`}
                />
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-0.5">
              <button
                type="button"
                aria-label="Previous section"
                disabled={activeIdx === 0}
                onClick={() => jumpTo(activeIdx - 1)}
                className="inline-flex h-7 w-7 items-center justify-center rounded-full text-[#b3b3b3] transition-colors hover:bg-[rgba(255,255,255,0.1)] hover:text-[#ffffff] disabled:opacity-30"
              >
                <SkipBack size={13} strokeWidth={2} />
              </button>

              <button
                type="button"
                onClick={togglePlaying}
                aria-pressed={!isPlaying}
                aria-label={isPlaying ? 'Pause site animations' : 'Play site animations'}
                className="inline-flex h-8 w-8 items-center justify-center rounded-full bg-[#1ed760] text-[#000000] transition-[transform,filter] hover:brightness-105 active:scale-95"
              >
                {isPlaying ? (
                  <Pause size={13} strokeWidth={2.4} className="fill-current" />
                ) : (
                  <Play size={13} strokeWidth={2.4} className="ml-0.5 fill-current" />
                )}
              </button>

              <button
                type="button"
                aria-label="Next section"
                disabled={activeIdx === TRACK_SECTIONS.length - 1}
                onClick={() => jumpTo(activeIdx + 1)}
                className="inline-flex h-7 w-7 items-center justify-center rounded-full text-[#b3b3b3] transition-colors hover:bg-[rgba(255,255,255,0.1)] hover:text-[#ffffff] disabled:opacity-30"
              >
                <SkipForward size={13} strokeWidth={2} />
              </button>

              <button
                type="button"
                aria-label="Dismiss mini player"
                onClick={() => setDismissed(true)}
                className="inline-flex h-6 w-6 items-center justify-center rounded-full text-[#9b96ad] transition-colors hover:bg-[rgba(255,255,255,0.1)] hover:text-[#ffffff]"
              >
                <X size={12} strokeWidth={2.2} />
              </button>
            </div>
          </div>

          <div className="relative h-[2px] w-full bg-white/10">
            <motion.div
              className="absolute inset-0 origin-left"
              style={{
                scaleX: progress,
                background: 'linear-gradient(90deg, #a855f7 0%, #c084fc 45%, #1ed760 100%)',
              }}
            />
          </div>
        </motion.aside>
      )}
    </AnimatePresence>
  );
}
