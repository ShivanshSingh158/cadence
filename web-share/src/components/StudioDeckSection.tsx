import { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  ArrowDown,
  ArrowUp,
  BarChart3,
  Check,
  Disc3,
  ListMusic,
  Mic2,
  Music,
  Pause,
  Play,
  TvMinimalPlay,
  Wifi,
  WifiOff,
} from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { KARAOKE_SAMPLE, type ReleaseManifest } from '../data/siteContent';
import { BorderBeam } from './ui/BorderBeam';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';

type DeckMode = 'audio' | 'video' | 'lyrics' | 'offline' | 'queue' | 'stats';

const DECK_TABS: Array<{ id: DeckMode; label: string; Icon: typeof Music }> = [
  { id: 'audio', label: 'Audio', Icon: Music },
  { id: 'video', label: 'Video', Icon: TvMinimalPlay },
  { id: 'lyrics', label: 'Lyrics', Icon: Mic2 },
  { id: 'offline', label: 'Offline', Icon: WifiOff },
  { id: 'queue', label: 'Queue', Icon: ListMusic },
  { id: 'stats', label: 'Stats', Icon: BarChart3 },
];

const INITIAL_QUEUE = [
  { id: 'q1', title: 'Midnight Echo', artist: 'After Hours Tape' },
  { id: 'q2', title: 'Quiet Rain', artist: 'Low Light Sessions' },
  { id: 'q3', title: 'Warm Analog', artist: 'Tape Room 04' },
  { id: 'q4', title: 'Window Glow', artist: 'Sunday Drift' },
];

const WAVEFORM_HEIGHTS = Array.from({ length: 28 }, (_, i) => {
  const norm = i / 27;
  const envelope = Math.sin(norm * Math.PI); // tapered edges, lush center
  const texture = 0.45 + 0.55 * Math.abs(Math.sin(i * 1.37 + 0.4));
  return Math.round(22 + envelope * texture * 76);
});

const WEEK_BARS = [
  { day: 'Mon', min: 38 },
  { day: 'Tue', min: 64 },
  { day: 'Wed', min: 52 },
  { day: 'Thu', min: 86 },
  { day: 'Fri', min: 71 },
  { day: 'Sat', min: 112 },
  { day: 'Sun', min: 68 },
];

export function StudioDeckSection({ release }: { release: ReleaseManifest }) {
  const { isPlaying: globalPlaying, prefersReduced } = useMotionPlayback();
  const [mode, setMode] = useState<DeckMode>('audio');
  const [statusLog, setStatusLog] = useState('Audio mode · uninterrupted playback active');

  const [audioPlay, setAudioPlay] = useState(true);
  const [progress, setProgress] = useState(42);
  const [videoPlay, setVideoPlay] = useState(true);
  const [lyricIdx, setLyricIdx] = useState(2);
  const [offlineOn, setOfflineOn] = useState(true);
  const [queue, setQueue] = useState(INITIAL_QUEUE);
  const [hoveredDay, setHoveredDay] = useState<number>(5);

  const runningAudio = audioPlay && globalPlaying && !prefersReduced;

  useEffect(() => {
    if (mode !== 'audio' || !runningAudio) return;
    const t = window.setInterval(() => {
      setProgress((p) => (p >= 100 ? 0 : p + 1));
    }, 900);
    return () => window.clearInterval(t);
  }, [mode, runningAudio]);

  useEffect(() => {
    if (mode !== 'lyrics' || !globalPlaying || prefersReduced) return;
    const t = window.setInterval(() => {
      setLyricIdx((i) => (i + 1) % KARAOKE_SAMPLE.length);
    }, 2400);
    return () => window.clearInterval(t);
  }, [mode, globalPlaying, prefersReduced]);

  const selectMode = (next: DeckMode) => {
    setMode(next);
    const messages: Record<DeckMode, string> = {
      audio: 'Audio mode · uninterrupted playback active',
      video: 'Video mode · timestamp synced between watch and listen',
      lyrics: 'Lyrics mode · tap any line to jump straight in',
      offline: `Offline mode · ${offlineOn ? 'cached playlists ready' : 'online streaming'}`,
      queue: 'Queue mode · move tracks up or down cleanly',
      stats: 'Stats mode · private on-device readouts only',
    };
    setStatusLog(messages[next]);
  };

  const moveQueueItem = (idx: number, dir: -1 | 1) => {
    const target = idx + dir;
    if (target < 0 || target >= queue.length) return;
    const next = [...queue];
    const [moved] = next.splice(idx, 1);
    next.splice(target, 0, moved);
    setQueue(next);
    setStatusLog(`Queue mode · moved "${moved.title}" to #${target + 1}`);
  };

  return (
    <section
      id="studio-deck"
      className="mx-auto w-full max-w-[1160px] px-5 py-14 sm:px-6 sm:py-16"
    >
      <div className="mx-auto mb-12 max-w-[680px] text-center">
        <BlurFade>
          <p className="text-[13px] font-semibold text-[#c084fc]">Interactive preview</p>
        </BlurFade>
        <h2 className="mt-2.5 text-[clamp(30px,4.8vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[
              { text: 'Six modes.' },
              { text: 'One calm deck.', accent: true },
            ]}
          />
        </h2>
        <BlurFade delay={0.08}>
          <p className="mt-3.5 text-[16px] leading-[1.58] text-[#b3b3b3]">
            Switch tabs below to try how Cadence handles audio, video podcasts, synced lyrics, offline cache, queue flow, and private stats.
          </p>
        </BlurFade>
      </div>

      <BlurFade delay={0.1}>
        <div
          className="relative overflow-hidden rounded-[26px] border border-[rgba(255,255,255,0.18)] bg-[#111018]/92 backdrop-blur-xl"
          style={{ boxShadow: 'var(--shadow-violet)' }}
        >
          <BorderBeam durationSeconds={10} />

          {/* Deck Header Strip */}
          <div className="relative z-10 flex items-center justify-between border-b border-[rgba(255,255,255,0.1)] bg-[#171521]/80 px-5 py-3.5">
            <div className="flex items-center gap-2.5">
              <span
                className="h-2.5 w-2.5 rounded-full bg-[#1ed760] shadow-[0_0_12px_rgba(30,215,96,0.85)]"
                aria-hidden="true"
              />
              <span className="text-[13px] font-bold tracking-[-0.01em] text-[#ffffff]">
                Cadence Studio Deck
              </span>
            </div>
            <span className="text-[12px] font-semibold text-[#1ed760] tabular-slashed">
              v{release.latestVersionName}
            </span>
          </div>

          <div className="relative z-10 grid grid-cols-1 md:grid-cols-[200px_1fr]">
            {/* Mode Tabs Rail */}
            <div
              role="tablist"
              aria-label="Cadence Studio Deck modes"
              className="flex overflow-x-auto border-b border-[rgba(255,255,255,0.1)] bg-[#141414]/75 md:flex-col md:border-b-0 md:border-r"
            >
              {DECK_TABS.map(({ id, label, Icon }) => {
                const active = mode === id;
                return (
                  <button
                    key={id}
                    type="button"
                    role="tab"
                    aria-selected={active}
                    onClick={() => selectMode(id)}
                    className={`relative flex shrink-0 items-center gap-3 px-5 py-3.5 text-[13.5px] font-semibold transition-colors md:w-full md:py-4 ${
                      active
                        ? 'text-[#ffffff]'
                        : 'text-[#b3b3b3] hover:bg-[rgba(255,255,255,0.06)] hover:text-[#ffffff]'
                    }`}
                  >
                    {active && (
                      <motion.span
                        layoutId="studio-deck-tab-active"
                        transition={
                          prefersReduced
                            ? { duration: 0 }
                            : { type: 'spring', stiffness: 360, damping: 32 }
                        }
                        className="absolute inset-x-0 bottom-0 h-[2.5px] md:inset-y-0 md:left-0 md:right-auto md:h-auto md:w-[3px]"
                        style={{ background: 'var(--accent-gradient)' }}
                      />
                    )}
                    <Icon
                      size={16}
                      strokeWidth={2}
                      className={active ? 'text-[#1ed760]' : ''}
                      aria-hidden="true"
                    />
                    <span>{label}</span>
                  </button>
                );
              })}
            </div>

            {/* Interactive Stage */}
            <div className="min-h-[340px] p-6 sm:p-10">
              <AnimatePresence mode="wait">
                {mode === 'audio' && (
                  <motion.div
                    key="audio"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                    className="flex h-full flex-col justify-between gap-8"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-6">
                      <div className="flex items-center gap-4">
                        <div
                          className="flex h-16 w-16 items-center justify-center rounded-2xl border border-[rgba(255,255,255,0.24)]"
                          style={{
                            background:
                              'linear-gradient(135deg, rgba(29,185,84,0.45), rgba(30,215,96,0.34))',
                          }}
                        >
                          <motion.div
                            animate={runningAudio ? { rotate: 360 } : { rotate: 0 }}
                            transition={{ duration: 12, repeat: Infinity, ease: 'linear' }}
                          >
                            <Disc3 size={28} className="text-[#ffffff]" aria-hidden="true" />
                          </motion.div>
                        </div>
                        <div>
                          <div className="text-[22px] font-bold tracking-[-0.025em] text-[#ffffff]">
                            Night Drive
                          </div>
                          <div className="text-[13px] text-[#b3b3b3]">
                            High quality · Ad-free stream
                          </div>
                        </div>
                      </div>

                      <button
                        type="button"
                        onClick={() => {
                          const next = !audioPlay;
                          setAudioPlay(next);
                          setStatusLog(
                            next ? 'Audio mode · playback resumed' : 'Audio mode · playback paused'
                          );
                        }}
                        className="sheen-pill inline-flex min-h-[42px] items-center gap-2 rounded-full bg-[#1ed760] px-5 text-[14px] font-bold text-[#000000] transition-[transform,filter] hover:brightness-105 active:scale-95"
                      >
                        {audioPlay ? <Pause size={15} className="fill-current" /> : <Play size={15} className="fill-current" />}
                        <span>{audioPlay ? 'Pause' : 'Play'}</span>
                      </button>
                    </div>

                    {/* Sleek 28-bar mirrored glowing waveform */}
                    <div className="relative py-2" aria-hidden="true">
                      <div className="flex h-20 items-center justify-between gap-[3px] sm:gap-1.5">
                        {WAVEFORM_HEIGHTS.map((baseH, i) => {
                          const active = i < Math.round((progress / 100) * WAVEFORM_HEIGHTS.length);
                          const duration = 0.9 + (i % 5) * 0.18;
                          const delay = (i % 7) * 0.09;
                          return (
                            <div
                              key={i}
                              className="flex h-full flex-1 flex-col items-center justify-center"
                            >
                              <motion.span
                                className="w-full max-w-[6px] origin-center rounded-full"
                                animate={
                                  runningAudio
                                    ? { scaleY: [0.58, 1.0, 0.72, 0.94, 0.58] }
                                    : { scaleY: active ? 0.82 : 0.48 }
                                }
                                transition={
                                  runningAudio
                                    ? {
                                        duration,
                                        delay,
                                        repeat: Infinity,
                                        ease: 'easeInOut',
                                      }
                                    : { duration: 0.35, ease: [0.22, 1, 0.36, 1] }
                                }
                                style={{
                                  height: `${baseH}%`,
                                  background: active
                                    ? 'linear-gradient(180deg, #c084fc 0%, #1ed760 55%, #16a34a 100%)'
                                    : 'rgba(255,255,255,0.14)',
                                  boxShadow: active
                                    ? '0 0 10px rgba(30,215,96,0.32)'
                                    : 'none',
                                }}
                              />
                            </div>
                          );
                        })}
                      </div>
                      {/* Subtle mirrored glow reflection */}
                      <div
                        className="pointer-events-none mx-auto mt-1 h-4 w-[92%] rounded-full opacity-35 blur-md"
                        style={{
                          background: `linear-gradient(90deg, rgba(168,85,247,0.45) 0%, rgba(30,215,96,0.5) ${progress}%, rgba(255,255,255,0.04) ${Math.min(100, progress + 6)}%)`,
                        }}
                      />
                    </div>

                    <div>
                      <label htmlFor="studio-scrubber" className="sr-only">
                        Track progress
                      </label>
                      <input
                        id="studio-scrubber"
                        type="range"
                        min={0}
                        max={100}
                        value={progress}
                        onChange={(e) => {
                          const v = Number(e.target.value);
                          setProgress(v);
                          setStatusLog(`Audio mode · scrubbed to ${v}%`);
                        }}
                        className="w-full cursor-pointer accent-[#1ed760]"
                      />
                    </div>
                  </motion.div>
                )}

                {mode === 'video' && (
                  <motion.div
                    key="video"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                    className="flex h-full flex-col justify-between gap-6"
                  >
                    <div className="relative flex aspect-[16/8] w-full items-center justify-center overflow-hidden rounded-2xl border border-[rgba(255,255,255,0.16)] bg-[#0b0a12]">
                      <img
                        src="/screenshots/podcast-video.webp"
                        alt=""
                        aria-hidden="true"
                        loading="lazy"
                        className="pointer-events-none absolute inset-0 h-full w-full scale-110 object-cover opacity-35 blur-2xl"
                      />
                      <img
                        src="/screenshots/podcast-video.webp"
                        alt="Cadence video podcast player preview"
                        loading="lazy"
                        className="pointer-events-none relative z-[1] h-[94%] w-auto rounded-xl border border-white/15 shadow-[0_18px_42px_rgba(0,0,0,0.65)]"
                      />
                      <div
                        aria-hidden="true"
                        className="pointer-events-none absolute inset-0 z-[2] bg-gradient-to-t from-[#09080e]/75 via-[#09080e]/20 to-[#09080e]/35"
                      />
                      <button
                        type="button"
                        onClick={() => {
                          const next = !videoPlay;
                          setVideoPlay(next);
                          setStatusLog(
                            next ? 'Video mode · playing episode' : 'Video mode · paused episode'
                          );
                        }}
                        aria-label={videoPlay ? 'Pause video preview' : 'Play video preview'}
                        className="relative z-[3] flex h-14 w-14 items-center justify-center rounded-full border border-white/30 bg-[#0e0c16]/80 text-white shadow-[0_12px_32px_rgba(0,0,0,0.6)] backdrop-blur-md transition-transform hover:scale-105 hover:bg-white hover:text-[#0e0c16]"
                      >
                        {videoPlay ? <Pause size={20} className="fill-current" /> : <Play size={20} className="ml-0.5 fill-current" />}
                      </button>

                      <motion.div
                        aria-hidden="true"
                        animate={
                          videoPlay && globalPlaying && !prefersReduced
                            ? { y: [0, -5, 0] }
                            : { y: 0 }
                        }
                        transition={{ duration: 4, repeat: Infinity, ease: 'easeInOut' }}
                        className="absolute bottom-3 right-3 z-[3] flex items-center gap-2 rounded-xl border border-[rgba(255,255,255,0.22)] bg-[#09080e]/85 px-3 py-1.5 text-[11px] font-semibold text-[#1ed760] backdrop-blur-md"
                      >
                        <span className="h-1.5 w-1.5 rounded-full bg-[#1ed760]" />
                        Mini window ready
                      </motion.div>
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-4">
                      <span className="text-[13.5px] text-[#b3b3b3]">
                        Edge gestures for brightness &amp; volume · exact resume timestamp
                      </span>
                      <button
                        type="button"
                        onClick={() => selectMode('audio')}
                        className="text-[13.5px] font-semibold text-[#1ed760] hover:underline underline-offset-4"
                      >
                        Switch to audio →
                      </button>
                    </div>
                  </motion.div>
                )}

                {mode === 'lyrics' && (
                  <motion.div
                    key="lyrics"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                    className="flex flex-col gap-3.5"
                  >
                    {KARAOKE_SAMPLE.map((line, i) => {
                      const active = i === lyricIdx;
                      return (
                        <button
                          key={line}
                          type="button"
                          onClick={() => {
                            setLyricIdx(i);
                            setStatusLog(`Lyrics mode · jumped to line ${i + 1}`);
                          }}
                          className={`origin-left text-left font-bold leading-snug tracking-[-0.025em] transition-all duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] ${
                            active
                              ? 'translate-x-1 text-[clamp(22px,3vw,30px)]'
                              : 'text-[clamp(16px,2vw,21px)] text-[#b3b3b3]/55 hover:text-[#ffffff]'
                          }`}
                        >
                          <span
                            style={
                              active
                                ? {
                                    backgroundImage:
                                      'linear-gradient(95deg, #ffffff 0%, #1ed760 48%, #1ed760 100%)',
                                    WebkitBackgroundClip: 'text',
                                    backgroundClip: 'text',
                                    color: 'transparent',
                                  }
                                : undefined
                            }
                          >
                            {line}
                          </span>
                        </button>
                      );
                    })}
                  </motion.div>
                )}

                {mode === 'offline' && (
                  <motion.div
                    key="offline"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                    className="flex h-full flex-col justify-between gap-6"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-4">
                      <div>
                        <div className="text-[22px] font-bold text-[#ffffff]">
                          {offlineOn ? 'Offline cache active' : 'Streaming online'}
                        </div>
                        <p className="mt-1 text-[14.5px] text-[#b3b3b3]">
                          Saved playlists and episodes stay playable even when your signal drops.
                        </p>
                      </div>
                      <button
                        type="button"
                        onClick={() => {
                          const next = !offlineOn;
                          setOfflineOn(next);
                          setStatusLog(
                            next
                              ? 'Offline mode · airplane simulated · cached playlists ready'
                              : 'Offline mode · online · library synced'
                          );
                        }}
                        className="inline-flex min-h-[40px] items-center gap-2 rounded-full border border-[rgba(255,255,255,0.24)] bg-[#171521] px-4 text-[13.5px] font-semibold text-[#ffffff] transition-colors hover:border-[#1ed760]/50"
                      >
                        {offlineOn ? <WifiOff size={14} className="text-[#1ed760]" /> : <Wifi size={14} className="text-[#1ed760]" />}
                        <span>{offlineOn ? 'Go online' : 'Test offline'}</span>
                      </button>
                    </div>

                    <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-3">
                      {['Liked Songs', 'Late Focus', 'Podcast Queue'].map((title) => (
                        <div
                          key={title}
                          className="flex items-center justify-between rounded-2xl border border-[rgba(255,255,255,0.16)] bg-[#171521]/85 p-4"
                        >
                          <span className="text-[14.5px] font-semibold text-[#ffffff]">
                            {title}
                          </span>
                          <Check size={16} strokeWidth={2.6} className="text-[#1ed760]" aria-hidden="true" />
                        </div>
                      ))}
                    </div>
                  </motion.div>
                )}

                {mode === 'queue' && (
                  <motion.ul
                    key="queue"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                    className="divide-y divide-[rgba(255,255,255,0.1)]"
                  >
                    {queue.map((track, idx) => (
                      <motion.li
                        key={track.id}
                        layout
                        transition={{ type: 'spring', stiffness: 320, damping: 28 }}
                        className="flex items-center justify-between gap-4 py-3.5"
                      >
                        <div className="flex min-w-0 items-center gap-4">
                          <span className="w-6 text-[13px] font-bold text-[#1ed760] tabular-slashed">
                            0{idx + 1}
                          </span>
                          <div className="min-w-0">
                            <div className="truncate text-[15px] font-semibold text-[#ffffff]">
                              {track.title}
                            </div>
                            <div className="truncate text-[12.5px] text-[#b3b3b3]">
                              {track.artist}
                            </div>
                          </div>
                        </div>
                        <div className="flex shrink-0 items-center gap-1.5">
                          <button
                            type="button"
                            disabled={idx === 0}
                            aria-label={`Move ${track.title} up`}
                            onClick={() => moveQueueItem(idx, -1)}
                            className="flex h-8 w-8 items-center justify-center rounded-lg border border-[rgba(255,255,255,0.16)] text-[#ffffff] transition-colors hover:border-[#1ed760]/50 disabled:opacity-30"
                          >
                            <ArrowUp size={14} />
                          </button>
                          <button
                            type="button"
                            disabled={idx === queue.length - 1}
                            aria-label={`Move ${track.title} down`}
                            onClick={() => moveQueueItem(idx, 1)}
                            className="flex h-8 w-8 items-center justify-center rounded-lg border border-[rgba(255,255,255,0.16)] text-[#ffffff] transition-colors hover:border-[#1ed760]/50 disabled:opacity-30"
                          >
                            <ArrowDown size={14} />
                          </button>
                        </div>
                      </motion.li>
                    ))}
                  </motion.ul>
                )}

                {mode === 'stats' && (
                  <motion.div
                    key="stats"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                    className="flex h-full flex-col justify-between gap-6"
                  >
                    <div>
                      <div className="text-[12.5px] font-medium text-[#b3b3b3]">
                        Sample week · On-device only
                      </div>
                      <div className="mt-1 text-[34px] font-extrabold tracking-[-0.04em] text-[#ffffff] tabular-slashed">
                        {WEEK_BARS[hoveredDay].min} min
                        <span className="ml-2.5 text-[16px] font-semibold text-[#1ed760]">
                          {WEEK_BARS[hoveredDay].day}
                        </span>
                      </div>
                    </div>

                    <div className="grid h-44 grid-cols-7 items-end gap-3">
                      {WEEK_BARS.map((bar, idx) => {
                        const active = hoveredDay === idx;
                        const pct = Math.round((bar.min / 120) * 100);
                        return (
                          <button
                            key={bar.day}
                            type="button"
                            onMouseEnter={() => {
                              setHoveredDay(idx);
                              setStatusLog(`Stats mode · ${bar.day} sample · ${bar.min} min`);
                            }}
                            onFocus={() => setHoveredDay(idx)}
                            onClick={() => setHoveredDay(idx)}
                            aria-label={`${bar.day}: ${bar.min} minutes`}
                            className="group flex h-full flex-col items-center justify-end gap-2"
                          >
                            <div
                              className="w-full rounded-t-lg transition-all duration-200"
                              style={{
                                height: `${pct}%`,
                                background: active
                                  ? 'linear-gradient(180deg, #1ed760 0%, #1db954 100%)'
                                  : 'rgba(255,255,255,0.16)',
                              }}
                            />
                            <span
                              className={`text-[12px] font-semibold ${
                                active ? 'text-[#ffffff]' : 'text-[#b3b3b3]'
                              }`}
                            >
                              {bar.day}
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          </div>

          <div className="relative z-10 flex items-center justify-between gap-4 border-t border-[rgba(255,255,255,0.1)] bg-[#141414]/80 px-5 py-3 text-[12.5px] text-[#b3b3b3]">
            <span className="truncate">{statusLog}</span>
            <span className="hidden shrink-0 font-semibold text-[#1ed760] sm:inline">Live preview</span>
          </div>
        </div>
      </BlurFade>
    </section>
  );
}
