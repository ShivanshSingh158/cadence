import { useEffect, useState } from 'react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';

interface MoodPreset {
  primary: string;
  secondary: string;
}

const SECTION_MOODS: Record<string, MoodPreset> = {
  top: {
    primary: 'rgba(29, 185, 84, 0.16)',
    secondary: 'rgba(30, 215, 96, 0.09)',
  },
  showcase: {
    primary: 'rgba(29, 185, 84, 0.14)',
    secondary: 'rgba(22, 101, 52, 0.11)',
  },
  features: {
    primary: 'rgba(29, 185, 84, 0.12)',
    secondary: 'rgba(29, 185, 84, 0.10)',
  },
  bento: {
    primary: 'rgba(30, 215, 96, 0.09)',
    secondary: 'rgba(29, 185, 84, 0.10)',
  },
  highlights: {
    primary: 'rgba(22, 101, 52, 0.18)',
    secondary: 'rgba(30, 215, 96, 0.11)',
  },
  'studio-deck': {
    primary: 'rgba(29, 185, 84, 0.16)',
    secondary: 'rgba(30, 215, 96, 0.11)',
  },
  'how-it-works': {
    primary: 'rgba(30, 215, 96, 0.11)',
    secondary: 'rgba(29, 185, 84, 0.08)',
  },
  releases: {
    primary: 'rgba(30, 215, 96, 0.13)',
    secondary: 'rgba(30, 215, 96, 0.08)',
  },
  release: {
    primary: 'rgba(29, 185, 84, 0.17)',
    secondary: 'rgba(30, 215, 96, 0.09)',
  },
  roadmap: {
    primary: 'rgba(22, 101, 52, 0.12)',
    secondary: 'rgba(30, 215, 96, 0.08)',
  },
  faq: {
    primary: 'rgba(22, 101, 52, 0.10)',
    secondary: 'rgba(30, 215, 96, 0.06)',
  },
};

const WATCH_IDS = Object.keys(SECTION_MOODS);

/**
 * Seamless ambient mood wash that crossfades softly as the visitor scrolls
 * through each chapter of Cadence Music.
 */
export function AmbientBackdrop() {
  const { prefersReduced } = useMotionPlayback();
  const [moodKey, setMoodKey] = useState<string>('top');

  useEffect(() => {
    if (prefersReduced || typeof window === 'undefined' || !('IntersectionObserver' in window)) {
      return;
    }

    const els = WATCH_IDS.map((id) => document.getElementById(id)).filter(
      (el): el is HTMLElement => Boolean(el)
    );
    if (els.length === 0) return;

    const obs = new IntersectionObserver(
      (entries) => {
        const visible = entries
          .filter((e) => e.isIntersecting)
          .sort((a, b) => b.intersectionRatio - a.intersectionRatio);
        const id = visible[0]?.target.id;
        if (id && SECTION_MOODS[id]) {
          setMoodKey(id);
        }
      },
      { rootMargin: '-25% 0px -45% 0px', threshold: [0.05, 0.2, 0.45] }
    );

    els.forEach((el) => obs.observe(el));
    return () => obs.disconnect();
  }, [prefersReduced]);

  if (prefersReduced) return null;

  const active = SECTION_MOODS[moodKey] ?? SECTION_MOODS.top;

  return (
    <div
      aria-hidden="true"
      className="pointer-events-none fixed inset-0 -z-10 overflow-hidden"
    >
      <div
        className="absolute -left-[12%] top-[8%] h-[62vw] w-[62vw] max-h-[760px] max-w-[760px] rounded-full blur-[124px] transition-[background-color,opacity] duration-[1100ms] ease-out"
        style={{ backgroundColor: active.primary }}
      />
      <div
        className="absolute -right-[10%] bottom-[10%] h-[56vw] w-[56vw] max-h-[700px] max-w-[700px] rounded-full blur-[124px] transition-[background-color,opacity] duration-[1100ms] ease-out"
        style={{ backgroundColor: active.secondary }}
      />
    </div>
  );
}
