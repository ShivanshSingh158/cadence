import { useEffect, useState, type KeyboardEvent } from 'react';
import { AnimatePresence, motion } from 'motion/react';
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
import { BorderBeam } from './ui/BorderBeam';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';
import { TiltCard } from './ui/TiltCard';

type StudioTabId = 'player' | 'video' | 'lyrics' | 'library' | 'recents' | 'stats';

interface StudioMode {
  id: StudioTabId;
  label: string;
  eyebrow: string;
  headline: string;
  description: string;
  facts: readonly [string, string, string];
  screenshot: string;
  alt: string;
  glowA: string;
  glowB: string;
  accent: string;
  Icon: typeof Play;
}

const AUTO_ADVANCE_MS = 6000;

const STUDIO_MODES: readonly StudioMode[] = [
  {
    id: 'player',
    label: 'Player',
    eyebrow: 'Now playing',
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
    glowA: 'rgba(168, 85, 247, 0.34)',
    glowB: 'rgba(30, 215, 96, 0.24)',
    accent: '#c084fc',
    Icon: Play,
  },
  {
    id: 'video',
    label: 'Video',
    eyebrow: 'Podcast video',
    headline: 'Watch podcasts your way.',
    description:
      'Flip seamlessly between audio and video with exact resume timestamps and mini-window support.',
    facts: [
      'Edge gestures for brightness & volume',
      'Per-episode playback speed memory',
      'Instant resume right where you paused',
    ],
    screenshot: '/screenshots/podcast-video.webp',
    alt: 'Cadence Music podcast video player screen',
    glowA: 'rgba(30, 215, 96, 0.30)',
    glowB: 'rgba(228, 90, 37, 0.22)',
    accent: '#1ed760',
    Icon: TvMinimalPlay,
  },
  {
    id: 'lyrics',
    label: 'Lyrics',
    eyebrow: 'Live lyrics',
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
    glowA: 'rgba(192, 132, 252, 0.32)',
    glowB: 'rgba(30, 215, 96, 0.22)',
    accent: '#c084fc',
    Icon: Mic2,
  },
  {
    id: 'library',
    label: 'Library',
    eyebrow: 'Your library',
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
    glowA: 'rgba(215, 30, 143, 0.28)',
    glowB: 'rgba(168, 85, 247, 0.26)',
    accent: '#f472b6',
    Icon: Library,
  },
  {
    id: 'recents',
    label: 'Recents',
    eyebrow: 'History',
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
    glowA: 'rgba(56, 189, 248, 0.26)',
    glowB: 'rgba(30, 215, 96, 0.24)',
    accent: '#38bdf8',
    Icon: History,
  },
  {
    id: 'stats',
    label: 'Stats',
    eyebrow: 'Privacy first',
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
    glowA: 'rgba(30, 215, 96, 0.30)',
    glowB: 'rgba(99, 102, 241, 0.28)',
    accent: '#1ed760',
    Icon: BarChart3,
  },
];

interface StudioDeckSectionProps {
  release: ReleaseManifest;
  onNavigate?: (href: string) => void;
}

export function StudioDeckSection({ release, onNavigate }: StudioDeckSectionProps) {
  const { isPlaying: globalPlaying, prefersReduced } = useMotionPlayback();
  const [activeIndex, setActiveIndex] = useState(0);
  const [direction, setDirection] = useState(1);
  const [hovered, setHovered] = useState(false);
  const [focused, setFocused] = useState(false);
  const [offlineActive, setOfflineActive] = useState(true);

  const active = STUDIO_MODES[activeIndex];
  const canAutoAdvance = globalPlaying && !prefersReduced && !hovered && !focused;

  // Preload all 6 real screenshots once so tab switches never flicker.
  useEffect(() => {
    STUDIO_MODES.forEach((mode) => {
      const img = new Image();
      img.src = mode.screenshot;
    });
  }, []);

  useEffect(() => {
    if (!canAutoAdvance) return;
    const timer = window.setTimeout(() => {
      setDirection(1);
      setActiveIndex((idx) => (idx + 1) % STUDIO_MODES.length);
    }, AUTO_ADVANCE_MS);
    return () => window.clearTimeout(timer);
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
            className="group inline-flex min-h-[46px] items-center gap-2 rounded-full border border-[rgba(255,255,255,0.2)] bg-[#171521]/90 px-6 text-[14.5px] font-semibold text-[#ffffff] transition-colors hover:border-[#38bdf8]/45 hover:bg-[#1f1c2b]"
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
        <BlurFade>
          <p className="text-[13px] font-semibold text-[#c084fc]">Inside the app</p>
        </BlurFade>
        <h2 className="mt-2.5 text-[clamp(30px,4.8vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[
              { text: 'Real screens.' },
              { text: 'Zero fluff.', accent: true },
            ]}
          />
        </h2>
        <BlurFade delay={0.08}>
          <p className="mt-3.5 text-[16px] leading-[1.58] text-[#b3b3b3]">
            Six real views from Cadence Music on Android.
          </p>
        </BlurFade>
      </div>

      {/* Top horizontal pill switcher */}
      <BlurFade delay={0.1}>
        <div className="mb-6 flex justify-center">
          <div
            role="tablist"
            aria-label="Cadence Music real screens"
            className="inline-flex max-w-full items-center gap-1 overflow-x-auto rounded-full border border-[rgba(255,255,255,0.12)] bg-[#111018]/85 p-1.5 backdrop-blur-xl [scrollbar-width:none] [&::-webkit-scrollbar]:hidden"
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
                  className={`relative flex min-h-[42px] shrink-0 items-center gap-2 overflow-hidden rounded-full px-4 text-[13.5px] font-semibold whitespace-nowrap transition-colors sm:px-5 ${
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
                          : { type: 'spring', stiffness: 380, damping: 32 }
                      }
                      className="absolute inset-0 -z-10 rounded-full border border-[rgba(255,255,255,0.16)] bg-[#1d1a2a]"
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

      {/* Unified Split Showcase Stage */}
      <BlurFade delay={0.14}>
        <div
          id={`studio-panel-${active.id}`}
          role="tabpanel"
          aria-labelledby={`studio-tab-${active.id}`}
          onMouseEnter={() => setHovered(true)}
          onMouseLeave={() => setHovered(false)}
          onFocusCapture={() => setFocused(true)}
          onBlurCapture={() => setFocused(false)}
          className="relative overflow-hidden rounded-[28px] border border-[rgba(255,255,255,0.14)] bg-[#0d0c14]/92 backdrop-blur-xl"
          style={{ boxShadow: '0 28px 80px rgba(0, 0, 0, 0.56)' }}
        >
          <BorderBeam durationSeconds={11} />

          {/* Dynamic radial glow that shifts smoothly per tab */}
          <motion.div
            aria-hidden="true"
            animate={{
              opacity: 1,
            }}
            className="pointer-events-none absolute inset-0"
          >
            <AnimatePresence mode="wait">
              <motion.div
                key={active.id}
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                exit={{ opacity: 0 }}
                transition={{ duration: prefersReduced ? 0 : 0.45 }}
                className="absolute inset-0"
                style={{
                  background: `radial-gradient(circle at 74% 48%, ${active.glowA} 0%, transparent 48%), radial-gradient(circle at 58% 82%, ${active.glowB} 0%, transparent 46%)`,
                }}
              />
            </AnimatePresence>
          </motion.div>

          <div className="relative z-10 grid grid-cols-1 items-center gap-10 px-6 py-10 sm:px-10 sm:py-12 lg:grid-cols-[1.08fr_0.92fr] lg:gap-12 lg:px-14 lg:py-14">
            {/* Left column: honest copy + 3 crisp facts + 1 real action */}
            <AnimatePresence mode="wait" custom={direction}>
              <motion.div
                key={active.id}
                custom={direction}
                initial={
                  prefersReduced
                    ? { opacity: 1 }
                    : { opacity: 0, x: direction * 18, filter: 'blur(4px)' }
                }
                animate={{ opacity: 1, x: 0, filter: 'blur(0px)' }}
                exit={
                  prefersReduced
                    ? { opacity: 0 }
                    : { opacity: 0, x: direction * -14, filter: 'blur(4px)' }
                }
                transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                className="flex flex-col items-start"
              >
                <div className="inline-flex items-center gap-2 text-[13px] font-semibold" style={{ color: active.accent }}>
                  <span
                    aria-hidden="true"
                    className="h-1.5 w-1.5 rounded-full"
                    style={{ backgroundColor: active.accent }}
                  />
                  <span>{active.eyebrow}</span>
                </div>

                <h3 className="mt-3 text-[clamp(28px,3.8vw,42px)] font-extrabold leading-[1.08] tracking-[-0.035em] text-[#ffffff]">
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

            {/* Right column: real Cadence Android screenshot inside ambient-lit tilted phone */}
            <div className="flex flex-col items-center justify-center">
              <TiltCard maxDeg={7} className="relative">
                <motion.div
                  animate={
                    globalPlaying && !prefersReduced && !hovered
                      ? { y: [0, -6, 0] }
                      : { y: 0 }
                  }
                  transition={{ duration: 5.2, repeat: Infinity, ease: 'easeInOut' }}
                  className="relative w-[248px] rounded-[34px] border border-[rgba(255,255,255,0.2)] bg-[#09080e] p-[8px] sm:w-[272px] sm:rounded-[38px]"
                  style={{
                    boxShadow:
                      '0 28px 68px rgba(0, 0, 0, 0.72), inset 0 1px 0 rgba(255,255,255,0.22)',
                  }}
                >
                  <div className="relative aspect-[9/19.5] w-full overflow-hidden rounded-[26px] bg-[#09080e] sm:rounded-[30px]">
                    <AnimatePresence mode="wait" custom={direction}>
                      <motion.img
                        key={active.id}
                        src={active.screenshot}
                        alt={active.alt}
                        custom={direction}
                        initial={
                          prefersReduced
                            ? { opacity: 1 }
                            : { opacity: 0, x: direction * 20, scale: 0.97, filter: 'blur(3px)' }
                        }
                        animate={{ opacity: 1, x: 0, scale: 1, filter: 'blur(0px)' }}
                        exit={
                          prefersReduced
                            ? { opacity: 0 }
                            : { opacity: 0, x: direction * -16, scale: 0.97, filter: 'blur(3px)' }
                        }
                        transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
                        className="h-full w-full object-cover object-top"
                      />
                    </AnimatePresence>
                  </div>
                </motion.div>
              </TiltCard>

              <p className="mt-5 text-[12px] font-medium text-[#9b96ad] tabular-slashed">
                Real Android app · v{release.latestVersionName}
              </p>
            </div>
          </div>
        </div>
      </BlurFade>
    </section>
  );
}
