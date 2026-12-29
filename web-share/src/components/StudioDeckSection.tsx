import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { AnimatePresence, motion, useScroll, useTransform } from 'motion/react';
import {
  ArrowRight,
  BarChart3,
  Check,
  History,
  Library,
  Mic2,
  Play,
  TvMinimalPlay,
  Wifi,
  WifiOff,
} from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import type { ReleaseManifest } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';
import { TiltCard } from './ui/TiltCard';

type StudioTabId = 'player' | 'video' | 'lyrics' | 'library' | 'recents' | 'stats';

interface StudioMode {
  id: StudioTabId;
  label: string;
  headline: string;
  description: string;
  facts: readonly [string, string, string];
  screenshot: string;
  alt: string;
  Icon: typeof Play;
}

const AUTO_ADVANCE_MS = 6000;

const STUDIO_MODES: readonly StudioMode[] = [
  {
    id: 'player',
    label: 'Player',
    headline: 'Full-bleed playback.',
    description:
      'Switch between audio and video in one tap, with ad-free streaming and smooth queue control.',
    facts: [
      'Repeat One & All stay cleanly in sync',
      'Crossfade and best-part jump built in',
      'Sticky + actions for playlists & episodes',
    ],
    screenshot: '/screenshots/now-playing.webp',
    alt: 'Cadence Music Now Playing screen',
    Icon: Play,
  },
  {
    id: 'video',
    label: 'Video',
    headline: 'Watch podcasts your way.',
    description:
      'Switch in one tap. Your timestamp stays locked, with a single audio track and mini-window support.',
    facts: [
      'Edge gestures for brightness & volume',
      'Per-episode playback speed memory',
      'Instant resume right where you paused',
    ],
    screenshot: '/screenshots/podcast-video.webp',
    alt: 'Cadence Music podcast video player screen',
    Icon: TvMinimalPlay,
  },
  {
    id: 'lyrics',
    label: 'Lyrics',
    headline: 'Lyrics that stay in sync.',
    description:
      'Line-by-line timing synced straight from live providers so every verse stays easy to follow.',
    facts: [
      'Line-by-line synced highlighting',
      'Tap any line to jump straight there',
      'Multi-source fallback for better coverage',
    ],
    screenshot: '/screenshots/lyrics.webp',
    alt: 'Cadence Music synced lyrics screen',
    Icon: Mic2,
  },
  {
    id: 'library',
    label: 'Library',
    headline: 'Everything stays put.',
    description:
      'Spotify playlists, YouTube Music sync, saved episodes, and offline cache live under one roof.',
    facts: [
      'Spotify & YouTube Music library sync',
      'Dedicated Your Episodes view',
      'Local backup & restore anytime',
    ],
    screenshot: '/screenshots/library.webp',
    alt: 'Cadence Music Library screen',
    Icon: Library,
  },
  {
    id: 'recents',
    label: 'Recents',
    headline: 'Pick up where you stopped.',
    description:
      'Songs, playlists, and podcast episodes grouped cleanly by day with real cover artwork.',
    facts: [
      'Today & Yesterday grouping',
      'Real playlist covers across sources',
      'Shared episode detail sheets',
    ],
    screenshot: '/screenshots/recents.webp',
    alt: 'Cadence Music Recents history screen',
    Icon: History,
  },
  {
    id: 'stats',
    label: 'Stats',
    headline: 'On-device listening insights.',
    description:
      'See what you actually play — computed locally on your phone with zero ads or tracking SDKs.',
    facts: [
      'Stored locally inside your database',
      'Zero ads or analytics trackers',
      'Weekly & monthly listening summaries',
    ],
    screenshot: '/screenshots/stats.webp',
    alt: 'Cadence Music listening stats screen',
    Icon: BarChart3,
  },
];

interface StudioDeckSectionProps {
  release: ReleaseManifest;
  onNavigate?: (href: string) => void;
}

export function StudioDeckSection({ release, onNavigate }: StudioDeckSectionProps) {
  const { isPlaying: globalPlaying, prefersReduced } = useMotionPlayback();
  const stageRef = useRef<HTMLDivElement | null>(null);
  const { scrollYProgress: stageProgress } = useScroll({
    target: stageRef,
    offset: ['start end', 'center center'],
  });
  const phoneScale = useTransform(stageProgress, [0, 1], [0.94, 1]);
  const phoneOffsetY = useTransform(stageProgress, [0, 1], [28, 0]);
  const [activeIndex, setActiveIndex] = useState(0);
  const [direction, setDirection] = useState(1);
  const [hovered, setHovered] = useState(false);
  const [focused, setFocused] = useState(false);
  const [offlineActive, setOfflineActive] = useState(true);
  const [scrubSec, setScrubSec] = useState(0);

  const active = STUDIO_MODES[activeIndex];
  const canAutoAdvance = globalPlaying && !prefersReduced && !hovered && !focused;

  // Defer preloading the 6 screenshots until the section nears the viewport (never competes with hero LCP).
  useEffect(() => {
    const el = stageRef.current;
    if (!el || !('IntersectionObserver' in window)) return;
    let loaded = false;
    const obs = new IntersectionObserver(
      (entries) => {
        if (!loaded && entries[0]?.isIntersecting) {
          loaded = true;
          STUDIO_MODES.forEach((mode) => {
            const img = new Image();
            img.src = mode.screenshot;
          });
          obs.disconnect();
        }
      },
      { rootMargin: '420px 0px' }
    );
    obs.observe(el);
    return () => obs.disconnect();
  }, []);

  useEffect(() => {
    setScrubSec(0);
    if (!canAutoAdvance) return;
    const interval = window.setInterval(() => {
      setScrubSec((s) => Math.min(6, s + 1));
    }, 1000);
    const timer = window.setTimeout(() => {
      setDirection(1);
      setActiveIndex((idx) => (idx + 1) % STUDIO_MODES.length);
    }, AUTO_ADVANCE_MS);
    return () => {
      window.clearInterval(interval);
      window.clearTimeout(timer);
    };
  }, [activeIndex, canAutoAdvance]);

  const selectIndex = (nextIdx: number) => {
    const normalized = ((nextIdx % STUDIO_MODES.length) + STUDIO_MODES.length) % STUDIO_MODES.length;
    if (normalized === activeIndex) return;
    setDirection(normalized > activeIndex ? 1 : -1);
    setActiveIndex(normalized);
  };

  const selectById = (id: StudioTabId) => {
    const idx = STUDIO_MODES.findIndex((m) => m.id === id);
    if (idx !== -1) selectIndex(idx);
  };

  const handleTabKeyDown = (e: KeyboardEvent<HTMLButtonElement>) => {
    if (e.key === 'ArrowRight') {
      e.preventDefault();
      selectIndex(activeIndex + 1);
    } else if (e.key === 'ArrowLeft') {
      e.preventDefault();
      selectIndex(activeIndex - 1);
    } else if (e.key === 'Home') {
      e.preventDefault();
      selectIndex(0);
    } else if (e.key === 'End') {
      e.preventDefault();
      selectIndex(STUDIO_MODES.length - 1);
    }
  };

  const renderAction = () => {
    switch (active.id) {
      case 'player':
        return (
          <button
            type="button"
            onClick={() => selectById('video')}
            className="group inline-flex min-h-[46px] items-center gap-2 rounded-full bg-[#1ed760] px-6 text-[14.5px] font-bold text-[#000000] transition-[transform,filter,box-shadow] hover:brightness-105 hover:shadow-[0_12px_30px_rgba(30,215,96,0.32)] active:scale-[0.98]"
          >
            <span>Preview video mode</span>
            <ArrowRight size={15} className="transition-transform group-hover:translate-x-0.5" aria-hidden="true" />
          </button>
        );
      case 'video':
        return (
          <button
            type="button"
            onClick={() => selectById('player')}
            className="group inline-flex min-h-[46px] items-center gap-2 rounded-full border border-[rgba(255,255,255,0.2)] bg-[#171521]/90 px-6 text-[14.5px] font-semibold text-[#ffffff] transition-colors hover:border-[#1ed760]/45 hover:bg-[#1f1c2b]"
          >
            <span>Switch to player</span>
            <ArrowRight size={15} className="transition-transform group-hover:translate-x-0.5" aria-hidden="true" />
          </button>
        );
      case 'lyrics':
        return (
          <button
            type="button"
            onClick={() => selectById('player')}
            className="group inline-flex min-h-[46px] items-center gap-2 rounded-full border border-[rgba(255,255,255,0.2)] bg-[#171521]/90 px-6 text-[14.5px] font-semibold text-[#ffffff] transition-colors hover:border-[#c084fc]/45 hover:bg-[#1f1c2b]"
          >
            <span>Explore player</span>
            <ArrowRight size={15} className="transition-transform group-hover:translate-x-0.5" aria-hidden="true" />
          </button>
        );
      case 'library':
        return (
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={() => setOfflineActive((prev) => !prev)}
              className="inline-flex min-h-[46px] items-center gap-2 rounded-full border border-[rgba(255,255,255,0.2)] bg-[#171521]/90 px-5 text-[14px] font-semibold text-[#ffffff] transition-colors hover:border-[#1ed760]/45"
            >
              {offlineActive ? (
                <WifiOff size={15} className="text-[#1ed760]" aria-hidden="true" />
              ) : (
                <Wifi size={15} className="text-[#c084fc]" aria-hidden="true" />
              )}
              <span>{offlineActive ? 'Offline cache ready' : 'Streaming online'}</span>
            </button>
            <span className="text-[12.5px] text-[#9b96ad]">
              {offlineActive ? 'Tap to preview online state' : 'Tap to preview offline state'}
            </span>
          </div>
        );
      case 'recents':
        return (
          <button
            type="button"
            onClick={() => selectById('library')}
            className="group tactile-press inline-flex min-h-[46px] items-center gap-2 rounded-full border border-[rgba(255,255,255,0.2)] bg-[#171521]/90 px-6 text-[14.5px] font-semibold text-[#ffffff] transition-colors hover:border-[#c084fc]/45 hover:bg-[#1f1c2b]"
          >
            <span>Explore library</span>
            <ArrowRight size={15} className="transition-transform group-hover:translate-x-0.5" aria-hidden="true" />
          </button>
        );
      case 'stats':
        return onNavigate ? (
          <button
            type="button"
            onClick={() => onNavigate('/download')}
            className="group inline-flex min-h-[46px] items-center gap-2 rounded-full bg-[#1ed760] px-6 text-[14.5px] font-bold text-[#000000] transition-[transform,filter,box-shadow] hover:brightness-105 hover:shadow-[0_12px_30px_rgba(30,215,96,0.32)] active:scale-[0.98]"
          >
            <span>Download v{release.latestVersionName}</span>
            <ArrowRight size={15} className="transition-transform group-hover:translate-x-0.5" aria-hidden="true" />
          </button>
        ) : (
          <a
            href="/download?direct=1"
            className="group inline-flex min-h-[46px] items-center gap-2 rounded-full bg-[#1ed760] px-6 text-[14.5px] font-bold text-[#000000] transition-[transform,filter,box-shadow] hover:brightness-105 hover:shadow-[0_12px_30px_rgba(30,215,96,0.32)] active:scale-[0.98]"
          >
            <span>Download v{release.latestVersionName}</span>
            <ArrowRight size={15} className="transition-transform group-hover:translate-x-0.5" aria-hidden="true" />
          </a>
        );
    }
  };

  return (
    <section
      id="studio-deck"
      className="scroll-mt-24 mx-auto w-full max-w-[1160px] px-5 py-16 sm:px-6 sm:py-24"
    >
      {/* Clean section heading */}
      <div className="mx-auto mb-10 max-w-[640px] text-center">
        <h2 className="text-[clamp(30px,4.8vw,50px)] font-extrabold leading-[1.05] tracking-[-0.038em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[{ text: 'Explore the Android app' }]}
          />
        </h2>
        <BlurFade delay={0.08}>
          <p className="mt-3.5 text-[16px] leading-[1.58] text-[#b3b3b3]">
            Six real views from Cadence Music, right out of the box.
          </p>
        </BlurFade>
      </div>

      {/* Top horizontal tab switcher */}
      <BlurFade delay={0.1}>
        <div className="mb-6 flex justify-center">
          <div
            role="tablist"
            aria-label="Cadence Music real screens"
            className="isolate inline-flex max-w-full items-center gap-1 overflow-x-auto rounded-full border border-[rgba(196,181,253,0.14)] bg-[#111018] p-1.5 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden"
          >
            {STUDIO_MODES.map((item, idx) => {
              const isActive = idx === activeIndex;
              const TabIcon = item.Icon;
              return (
                <button
                  key={item.id}
                  id={`studio-tab-${item.id}`}
                  type="button"
                  role="tab"
                  aria-selected={isActive}
                  aria-controls={`studio-panel-${item.id}`}
                  tabIndex={isActive ? 0 : -1}
                  onClick={() => selectIndex(idx)}
                  onKeyDown={handleTabKeyDown}
                  className={`relative flex min-h-[44px] shrink-0 items-center gap-2 overflow-hidden rounded-full px-4 text-[13.5px] font-semibold whitespace-nowrap transition-colors sm:px-5 ${
                    isActive
                      ? 'text-[#ffffff]'
                      : 'text-[#b3b3b3] hover:text-[#ffffff]'
                  }`}
                >
                  {isActive && (
                    <motion.span
                      layoutId="studio-deck-pill"
                      transition={
                        prefersReduced
                          ? { duration: 0 }
                          : { type: 'spring', stiffness: 380, damping: 32, mass: 0.9 }
                      }
                      className="absolute inset-0 -z-10 rounded-full border border-[rgba(196,181,253,0.22)] bg-[#1d1a2a]"
                    />
                  )}
                  <TabIcon
                    size={15}
                    strokeWidth={2.1}
                    className={isActive ? 'text-[#1ed760]' : 'opacity-75'}
                    aria-hidden="true"
                  />
                  <span>{item.label}</span>
                  {isActive && canAutoAdvance && (
                    <motion.span
                      key={`${item.id}-${activeIndex}`}
                      aria-hidden="true"
                      initial={{ scaleX: 0 }}
                      animate={{ scaleX: 1 }}
                      transition={{ duration: AUTO_ADVANCE_MS / 1000, ease: 'linear' }}
                      className="pointer-events-none absolute inset-x-3 bottom-[3px] h-[2px] origin-left rounded-full"
                      style={{
                        background: 'linear-gradient(90deg, #a855f7 0%, #1ed760 100%)',
                      }}
                    />
                  )}
                </button>
              );
            })}
          </div>
        </div>
      </BlurFade>

      {/* Original boxed Split Showcase Stage */}
      <BlurFade delay={0.14}>
        <div
          ref={stageRef}
          id={`studio-panel-${active.id}`}
          role="tabpanel"
          aria-labelledby={`studio-tab-${active.id}`}
          onMouseEnter={() => setHovered(true)}
          onMouseLeave={() => setHovered(false)}
          onFocusCapture={() => setFocused(true)}
          onBlurCapture={() => setFocused(false)}
          className="relative overflow-hidden rounded-[28px] border border-[rgba(196,181,253,0.14)] bg-[#111018]"
          style={{ boxShadow: '0 28px 68px rgba(0, 0, 0, 0.56)' }}
        >
          <div className="relative z-10 grid grid-cols-1 items-center gap-10 px-6 py-10 sm:px-10 sm:py-12 lg:grid-cols-[1.08fr_0.92fr] lg:gap-12 lg:px-14 lg:py-14">
            {/* Left column: honest copy + 3 crisp facts + 1 real action */}
            <AnimatePresence mode="wait" custom={direction}>
              <motion.div
                key={active.id}
                custom={direction}
                initial={
                  prefersReduced
                    ? { opacity: 1 }
                    : { opacity: 0, x: direction * 18 }
                }
                animate={{ opacity: 1, x: 0 }}
                exit={
                  prefersReduced
                    ? { opacity: 0 }
                    : { opacity: 0, x: direction * -14 }
                }
                transition={{ duration: 0.24, ease: [0.16, 1, 0.3, 1] }}
                className="flex flex-col items-start"
              >
                <h3 className="text-[clamp(28px,3.8vw,42px)] font-extrabold leading-[1.07] tracking-[-0.035em] text-[#ffffff]">
                  {active.headline}
                </h3>

                <p className="mt-4 max-w-[46ch] text-[16px] leading-[1.6] text-[#c4c0d2]">
                  {active.description}
                </p>

                <ul className="mt-7 w-full max-w-[460px] divide-y divide-[rgba(255,255,255,0.09)] border-y border-[rgba(255,255,255,0.09)]">
                  {active.facts.map((fact) => (
                    <li
                      key={fact}
                      className="flex items-center gap-3 py-3.5 text-[14.5px] font-medium text-[#e7e5ee]"
                    >
                      <Check
                        size={15}
                        strokeWidth={2.5}
                        className="shrink-0 text-[#1ed760]"
                        aria-hidden="true"
                      />
                      <span>{fact}</span>
                    </li>
                  ))}
                </ul>

                <div className="mt-8">{renderAction()}</div>
              </motion.div>
            </AnimatePresence>

            {/* Right column: real Cadence Android screenshot with clip-path wipe + studio scrub rail */}
            <motion.div
              style={
                prefersReduced
                  ? undefined
                  : { scale: phoneScale, y: phoneOffsetY, willChange: 'transform' }
              }
              className="flex flex-col items-center justify-center"
            >
              <TiltCard maxDeg={6} className="relative">
                <div
                  className="relative w-[248px] rounded-[34px] border border-[rgba(196,181,253,0.18)] bg-[#09080e] p-[8px] sm:w-[272px] sm:rounded-[38px]"
                  style={{
                    boxShadow:
                      '0 28px 68px rgba(0, 0, 0, 0.72), inset 0 1px 0 rgba(255,255,255,0.18)',
                  }}
                >
                  <div className="relative aspect-[9/19.5] w-full overflow-hidden rounded-[26px] bg-[#09080e] sm:rounded-[30px]">
                    <AnimatePresence mode="wait" custom={direction}>
                      <motion.img
                        key={active.id}
                        src={active.screenshot}
                        alt={active.alt}
                        decoding="async"
                        custom={direction}
                        initial={
                          prefersReduced
                            ? { opacity: 1 }
                            : {
                                clipPath:
                                  direction >= 0
                                    ? 'inset(0 100% 0 0)'
                                    : 'inset(0 0 0 100%)',
                                scale: 1.02,
                              }
                        }
                        animate={{ clipPath: 'inset(0 0% 0 0%)', scale: 1 }}
                        exit={
                          prefersReduced
                            ? { opacity: 0 }
                            : { opacity: 0, scale: 0.99 }
                        }
                        transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
                        className="h-full w-full object-cover object-top"
                      />
                    </AnimatePresence>
                  </div>
                </div>
              </TiltCard>

              {/* Minimalist studio transport scrub footer */}
              <div className="mt-5 flex w-[248px] flex-col gap-2 sm:w-[272px]">
                <div className="relative h-[2px] w-full overflow-hidden rounded-full bg-white/[0.12]">
                  {canAutoAdvance ? (
                    <motion.span
                      key={`scrub-${active.id}-${activeIndex}`}
                      initial={{ scaleX: 0 }}
                      animate={{ scaleX: 1 }}
                      transition={{ duration: AUTO_ADVANCE_MS / 1000, ease: 'linear' }}
                      className="block h-full w-full origin-left bg-[#1ed760]"
                    />
                  ) : (
                    <span className="block h-full w-full origin-left scale-x-100 bg-[#c084fc]/50" />
                  )}
                </div>
                <div className="flex items-center justify-between font-mono-meta text-[11px] text-[#9b96ad]">
                  <span className="inline-flex items-center gap-2">
                    <span aria-hidden="true" className="inline-flex h-2.5 items-end gap-[2px]">
                      {[0.45, 0.9, 0.65, 1, 0.5].map((h, i) => (
                        <motion.span
                          key={i}
                          animate={
                            canAutoAdvance
                              ? { scaleY: [h * 0.4, h, h * 0.55] }
                              : { scaleY: h * 0.45 }
                          }
                          transition={{
                            duration: 0.9 + i * 0.14,
                            repeat: canAutoAdvance ? Infinity : 0,
                            repeatType: 'mirror',
                            ease: 'easeInOut',
                          }}
                          className="h-full w-[1.5px] origin-bottom rounded-full bg-[#1ed760]"
                        />
                      ))}
                    </span>
                    <span>v{release.latestVersionName}</span>
                  </span>
                  <span>
                    {canAutoAdvance ? `00:0${Math.min(scrubSec, 6)}` : 'PAUSED'} / 00:06
                  </span>
                </div>
              </div>
            </motion.div>
          </div>
        </div>
      </BlurFade>
    </section>
  );
}
