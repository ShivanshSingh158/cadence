import { useEffect, useState } from 'react';
import { motion, useScroll, useSpring } from 'motion/react';
import { Download, Pause, Play } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { CHAPTERS } from '../data/siteContent';
import type { AppRoute } from '../hooks/useRoute';
import { AppLink } from './AppLink';
import { CadenceLogo } from './CadenceLogo';

interface StudioRailProps {
  route: AppRoute;
  onNavigate: (href: string) => void;
}

/**
 * Full persistent left-side vertical chapter rail (desktop lg+):
 * Play-Wave monogram, clickable 00–05 index with live scroll line, global motion toggle.
 */
export function StudioRail({ route, onNavigate }: StudioRailProps) {
  const { isPlaying, togglePlaying, prefersReduced } = useMotionPlayback();
  const [activeId, setActiveId] = useState('hero');
  const [hoveredId, setHoveredId] = useState<string | null>(null);

  const { scrollYProgress } = useScroll();
  const lineScale = useSpring(scrollYProgress, {
    stiffness: 180,
    damping: 30,
    restDelta: 0.001,
  });

  useEffect(() => {
    if (route !== '/') {
      setActiveId('');
      return;
    }
    const els = CHAPTERS.map((c) => document.getElementById(c.id)).filter(
      (el): el is HTMLElement => Boolean(el)
    );
    if (els.length === 0 || !('IntersectionObserver' in window)) return;

    const obs = new IntersectionObserver(
      (entries) => {
        const hit = entries
          .filter((e) => e.isIntersecting)
          .sort((a, b) => b.intersectionRatio - a.intersectionRatio)[0];
        if (hit?.target.id) setActiveId(hit.target.id);
      },
      { rootMargin: '-25% 0px -45% 0px', threshold: [0.05, 0.25, 0.5] }
    );

    els.forEach((el) => obs.observe(el));
    return () => obs.disconnect();
  }, [route]);

  return (
    <aside
      aria-label="Chapter index"
      className="fixed bottom-0 left-0 top-0 z-[110] hidden w-[72px] flex-col items-center justify-between border-r border-[var(--line-subtle)] bg-[#09070a]/82 py-5 backdrop-blur-md lg:flex"
    >
      {/* Top: Brand monogram */}
      <AppLink
        href="/"
        onNavigate={onNavigate}
        aria-label="Cadence Music home"
        className="flex h-11 w-11 items-center justify-center rounded-lg border border-transparent transition-colors hover:border-[var(--line-default)] hover:bg-[var(--bg-elevated)]"
      >
        <CadenceLogo size={26} />
      </AppLink>

      {/* Center: Vertical chapter index + live progress line */}
      <nav aria-label="Chapters" className="relative flex flex-col items-center gap-4">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute bottom-2 top-2 left-1/2 w-px -translate-x-1/2 bg-[var(--line-subtle)]"
        >
          <motion.div
            className="h-full w-full origin-top"
            style={{
              scaleY: prefersReduced ? scrollYProgress : lineScale,
              background: 'var(--accent-gradient)',
            }}
          />
        </div>

        {CHAPTERS.map((ch) => {
          const isActive = route === '/' && activeId === ch.id;
          const isHovered = hoveredId === ch.id;
          return (
            <div
              key={ch.id}
              className="relative flex items-center justify-center"
              onMouseEnter={() => setHoveredId(ch.id)}
              onMouseLeave={() => setHoveredId(null)}
            >
              <AppLink
                href={`/#${ch.id}`}
                onNavigate={onNavigate}
                aria-label={`${ch.num} ${ch.label}`}
                aria-current={isActive ? 'true' : undefined}
                className={`relative z-10 flex h-8 w-8 items-center justify-center rounded-md font-mono text-[10.5px] font-medium tabular-slashed transition-colors ${
                  isActive
                    ? 'bg-[#18121b] text-[var(--accent-rose)] border border-[var(--line-strong)]'
                    : 'bg-[#09070a] text-[var(--ink-muted)] border border-[var(--line-subtle)] hover:border-[var(--line-default)] hover:text-[var(--ink-primary)]'
                }`}
              >
                {ch.num}
              </AppLink>

              {/* Slide-out hairline label */}
              <div
                aria-hidden="true"
                className={`pointer-events-none absolute left-[46px] whitespace-nowrap rounded-md border border-[var(--line-default)] bg-[#110d13]/96 px-2.5 py-1 font-mono text-[11px] font-medium tracking-[0.08em] uppercase text-[var(--ink-primary)] backdrop-blur-md transition-all duration-150 ease-[cubic-bezier(0.22,1,0.36,1)] ${
                  isHovered
                    ? 'translate-x-0 opacity-100'
                    : '-translate-x-2 opacity-0'
                }`}
              >
                {ch.label}
              </div>
            </div>
          );
        })}
      </nav>

      {/* Bottom: Motion toggle + quick download */}
      <div className="flex flex-col items-center gap-2.5">
        <button
          type="button"
          onClick={togglePlaying}
          aria-pressed={!isPlaying}
          aria-label={isPlaying ? 'Pause site motion' : 'Play site motion'}
          className="flex h-10 w-10 items-center justify-center rounded-lg border border-[var(--line-subtle)] text-[var(--ink-muted)] transition-colors hover:border-[var(--line-strong)] hover:text-[var(--ink-primary)]"
        >
          {isPlaying ? <Pause size={15} strokeWidth={2} /> : <Play size={15} strokeWidth={2} />}
        </button>

        <AppLink
          href="/download"
          onNavigate={onNavigate}
          aria-label="Open Download Hub"
          className="flex h-10 w-10 items-center justify-center rounded-lg border border-[var(--line-subtle)] text-[var(--accent-rose)] transition-colors hover:border-[var(--line-strong)] hover:bg-[rgba(244,114,182,0.1)]"
        >
          <Download size={15} strokeWidth={2} />
        </AppLink>
      </div>
    </aside>
  );
}
