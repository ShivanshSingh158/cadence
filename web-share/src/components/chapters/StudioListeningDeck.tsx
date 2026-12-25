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
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { KARAOKE_SAMPLE, type ReleaseManifest } from '../../data/siteContent';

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

const WEEK_BARS = [
  { day: 'Mon', min: 38 },
  { day: 'Tue', min: 64 },
  { day: 'Wed', min: 52 },
  { day: 'Thu', min: 86 },
  { day: 'Fri', min: 71 },
  { day: 'Sat', min: 112 },
  { day: 'Sun', min: 68 },
];

export function StudioListeningDeck({ release }: { release: ReleaseManifest }) {
  const { isPlaying: globalPlaying, prefersReduced } = useMotionPlayback();
  const [mode, setMode] = useState<DeckMode>('audio');
  const [statusLog, setStatusLog] = useState('mode: audio · ready for quiet playback');

  // Audio state
  const [audioPlay, setAudioPlay] = useState(true);
  const [progress, setProgress] = useState(42);

  // Video state
  const [videoPlay, setVideoPlay] = useState(true);

  // Lyrics state
  const [lyricIdx, setLyricIdx] = useState(2);

  // Offline state
  const [offlineOn, setOfflineOn] = useState(true);

  // Queue state
  const [queue, setQueue] = useState(INITIAL_QUEUE);

  // Stats state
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
      audio: 'mode: audio · uninterrupted playback active',
      video: 'mode: video · timestamp synced between audio and video',
      lyrics: 'mode: lyrics · click any line to jump straight in',
      offline: `mode: offline · ${offlineOn ? 'cached playlists ready' : 'online streaming'}`,
      queue: 'mode: queue · move tracks up or down cleanly',
      stats: 'mode: stats · local device readouts only',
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
    setStatusLog(`mode: queue · moved "${moved.title}" to #${target + 1}`);
  };

  return (
    <section
      id="studio-deck"
      className="mx-auto w-full max-w-[1160px] px-5 py-24 sm:px-8 md:py-32"
    >
      <div className="mb-12 max-w-[680px]">
        <div className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] uppercase">
          03 / LISTENING ROOM
        </div>
        <h2 className="mt-4 text-[clamp(30px,4.8vw,54px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[var(--ink-primary)]">
          Six modes. One calm deck.
        </h2>
        <p className="mt-3.5 max-w-[52ch] text-[16px] leading-[1.6] text-[var(--ink-muted)]">
          Switch modes to try how Cadence handles every part of a track.
        </p>
      </div>

      {/* Hardware-inspired Studio Deck Frame (music-native, zero code editor look) */}
      <div
        className="overflow-hidden rounded-[18px] border border-[var(--line-default)] bg-[#0f0b12]"
        style={{ boxShadow: 'var(--shadow-studio)' }}
      >
        {/* Deck Header Strip */}
        <div className="flex items-center justify-between border-b border-[var(--line-subtle)] bg-[#140f17] px-5 py-3.5">
          <div className="flex items-center gap-2.5">
            <span
              className="h-2 w-2 rounded-full bg-[var(--accent-rose)]"
              style={{ boxShadow: '0 0 12px rgba(244,114,182,0.8)' }}
              aria-hidden="true"
            />
            <span className="font-mono text-[11px] font-medium tracking-[0.14em] text-[var(--ink-secondary)] uppercase">
              Cadence Studio Deck
            </span>
          </div>
          <span className="font-mono text-[11px] text-[var(--ink-muted)] tabular-slashed">
            V{release.latestVersionName}
          </span>
        </div>

        {/* Main Deck Body */}
        <div className="grid grid-cols-1 md:grid-cols-[200px_1fr]">
          {/* Mode Tabs Rail */}
          <div
            role="tablist"
            aria-label="Studio deck modes"
            className="flex overflow-x-auto border-b border-[var(--line-subtle)] bg-[#0b080e] md:flex-col md:border-b-0 md:border-r"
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
                  className={`relative flex shrink-0 items-center gap-3 px-5 py-3.5 font-mono text-[12px] font-medium tracking-[0.06em] uppercase transition-colors md:w-full md:py-4 ${
                    active
                      ? 'text-[var(--ink-primary)]'
                      : 'text-[var(--ink-muted)] hover:bg-[rgba(244,114,182,0.06)] hover:text-[var(--ink-secondary)]'
                  }`}
                >
                  {active && (
                    <motion.span
                      layoutId="deck-tab-active"
                      transition={prefersReduced ? { duration: 0 } : { type: 'spring', stiffness: 360, damping: 32 }}
                      className="absolute inset-x-0 bottom-0 h-[2px] md:inset-y-0 md:left-0 md:right-auto md:h-auto md:w-[2px]"
                      style={{ background: 'var(--accent-gradient)' }}
                    />
                  )}
                  <Icon
                    size={15}
                    strokeWidth={1.9}
                    className={active ? 'text-[var(--accent-rose)]' : ''}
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
                  transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                  className="flex h-full flex-col justify-between gap-8"
                >
                  <div className="flex flex-wrap items-center justify-between gap-6">
                    <div className="flex items-center gap-4">
                      <div
                        className="flex h-16 w-16 items-center justify-center rounded-xl border border-[var(--line-default)]"
                        style={{
                          background:
                            'linear-gradient(135deg, rgba(244,114,182,0.34), rgba(251,146,60,0.28))',
                        }}
                      >
                        <motion.div
                          animate={runningAudio ? { rotate: 360 } : { rotate: 0 }}
                          transition={{ duration: 12, repeat: Infinity, ease: 'linear' }}
                        >
                          <Disc3 size={28} className="text-[var(--ink-primary)]" aria-hidden="true" />
                        </motion.div>
                      </div>
                      <div>
                        <div className="text-[22px] font-bold tracking-[-0.025em] text-[var(--ink-primary)]">
                          Night Drive
                        </div>
                        <div className="font-mono text-[12px] text-[var(--ink-muted)]">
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
                          next ? 'mode: audio · playback resumed' : 'mode: audio · playback paused'
                        );
                      }}
                      className="studio-btn studio-btn-primary"
                    >
                      {audioPlay ? <Pause size={14} /> : <Play size={14} />}
                      <span>{audioPlay ? 'Pause' : 'Play'}</span>
                    </button>
                  </div>

                  {/* Live waveform bars */}
                  <div className="flex h-20 items-end gap-2" aria-hidden="true">
                    {Array.from({ length: 18 }, (_, i) => {
                      const cls = runningAudio
                        ? `eq-${(i % 5) + 1}`
                        : '';
                      const baseH = 30 + ((i * 29) % 66);
                      return (
                        <span
                          key={i}
                          className={`flex-1 rounded-sm ${cls}`}
                          style={{
                            height: `${baseH}%`,
                            background:
                              i < Math.round((progress / 100) * 18)
                                ? 'var(--accent-gradient)'
                                : 'rgba(248,224,236,0.14)',
                          }}
                        />
                      );
                    })}
                  </div>

                  {/* Draggable scrubber */}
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
                        setStatusLog(`mode: audio · scrubbed to ${v}%`);
                      }}
                      className="w-full cursor-pointer accent-[#f472b6]"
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
                  transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                  className="flex h-full flex-col justify-between gap-6"
                >
                  <div className="relative flex aspect-[16/8] w-full items-center justify-center overflow-hidden rounded-xl border border-[var(--line-default)] bg-gradient-to-tr from-[#261124] via-[#120d16] to-[#2b150c]">
                    <button
                      type="button"
                      onClick={() => {
                        const next = !videoPlay;
                        setVideoPlay(next);
                        setStatusLog(
                          next ? 'mode: video · playing episode' : 'mode: video · paused episode'
                        );
                      }}
                      aria-label={videoPlay ? 'Pause video preview' : 'Play video preview'}
                      className="flex h-16 w-16 items-center justify-center rounded-full border border-[var(--line-strong)] bg-[#09070a]/75 text-[var(--ink-primary)] transition-transform hover:scale-105"
                    >
                      {videoPlay ? <Pause size={22} /> : <Play size={22} className="ml-0.5" />}
                    </button>

                    {/* Floating PiP indicator */}
                    <motion.div
                      aria-hidden="true"
                      animate={
                        videoPlay && globalPlaying && !prefersReduced
                          ? { y: [0, -6, 0] }
                          : { y: 0 }
                      }
                      transition={{ duration: 4, repeat: Infinity, ease: 'easeInOut' }}
                      className="absolute bottom-3 right-3 rounded-md border border-[var(--line-strong)] bg-[#09070a]/85 px-3 py-1.5 font-mono text-[10px] tracking-[0.1em] text-[var(--accent-copper)] uppercase"
                    >
                      Mini window ready
                    </motion.div>
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <span className="font-mono text-[12px] text-[var(--ink-muted)]">
                      Brightness &amp; volume edge gestures · Exact resume timestamp
                    </span>
                    <button
                      type="button"
                      onClick={() => selectMode('audio')}
                      className="font-mono text-[11.5px] font-medium tracking-[0.08em] text-[var(--accent-rose)] uppercase hover:underline underline-offset-4"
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
                  transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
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
                          setStatusLog(`mode: lyrics · jumped to line ${i + 1}`);
                        }}
                        className={`origin-left text-left font-bold leading-snug tracking-[-0.025em] transition-all duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] ${
                          active
                            ? 'translate-x-1 text-[clamp(22px,3vw,30px)] text-[var(--ink-primary)]'
                            : 'text-[clamp(16px,2vw,21px)] text-[var(--ink-muted)]/60 hover:text-[var(--ink-secondary)]'
                        }`}
                      >
                        <span
                          className={
                            active ? 'text-transparent bg-clip-text' : ''
                          }
                          style={
                            active
                              ? {
                                  backgroundImage: 'var(--accent-gradient)',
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
                  transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                  className="flex h-full flex-col justify-between gap-6"
                >
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div>
                      <div className="text-[22px] font-bold text-[var(--ink-primary)]">
                        {offlineOn ? 'Airplane mode simulated' : 'Connected to network'}
                      </div>
                      <p className="mt-1 text-[14.5px] text-[var(--ink-muted)]">
                        Saved playlists and episodes stay playable either way.
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => {
                        const next = !offlineOn;
                        setOfflineOn(next);
                        setStatusLog(
                          next
                            ? 'mode: offline · airplane simulated · cached playlists ready'
                            : 'mode: offline · online · library synced'
                        );
                      }}
                      className="studio-btn"
                    >
                      {offlineOn ? <WifiOff size={14} /> : <Wifi size={14} />}
                      <span>{offlineOn ? 'Go online' : 'Test offline'}</span>
                    </button>
                  </div>

                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                    {['Liked Songs', 'Late Focus', 'Podcast Queue'].map((title) => (
                      <div
                        key={title}
                        className="flex items-center justify-between rounded-xl border border-[var(--line-default)] bg-[#140f17] p-4"
                      >
                        <span className="text-[14.5px] font-semibold text-[var(--ink-primary)]">
                          {title}
                        </span>
                        <Check size={16} className="text-[var(--accent-copper)]" aria-hidden="true" />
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
                  transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                  className="divide-y divide-[var(--line-subtle)]"
                >
                  {queue.map((track, idx) => (
                    <motion.li
                      key={track.id}
                      layout
                      transition={{ type: 'spring', stiffness: 320, damping: 28 }}
                      className="flex items-center justify-between gap-4 py-3.5"
                    >
                      <div className="flex min-w-0 items-center gap-4">
                        <span className="w-6 font-mono text-[12px] text-[var(--accent-rose)] tabular-slashed">
                          0{idx + 1}
                        </span>
                        <div className="min-w-0">
                          <div className="truncate text-[15px] font-semibold text-[var(--ink-primary)]">
                            {track.title}
                          </div>
                          <div className="truncate text-[12.5px] text-[var(--ink-muted)]">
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
                          className="flex h-8 w-8 items-center justify-center rounded-md border border-[var(--line-subtle)] text-[var(--ink-secondary)] hover:border-[var(--line-strong)] disabled:opacity-30"
                        >
                          <ArrowUp size={14} />
                        </button>
                        <button
                          type="button"
                          disabled={idx === queue.length - 1}
                          aria-label={`Move ${track.title} down`}
                          onClick={() => moveQueueItem(idx, 1)}
                          className="flex h-8 w-8 items-center justify-center rounded-md border border-[var(--line-subtle)] text-[var(--ink-secondary)] hover:border-[var(--line-strong)] disabled:opacity-30"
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
                  transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                  className="flex h-full flex-col justify-between gap-6"
                >
                  <div className="flex items-baseline justify-between gap-4">
                    <div>
                      <div className="font-mono text-[11px] tracking-[0.12em] text-[var(--ink-muted)] uppercase">
                        Sample week · On-device only
                      </div>
                      <div className="mt-1 text-[34px] font-extrabold tracking-[-0.04em] text-[var(--ink-primary)] tabular-slashed">
                        {WEEK_BARS[hoveredDay].min} min
                        <span className="ml-2 text-[16px] font-medium text-[var(--accent-copper)]">
                          {WEEK_BARS[hoveredDay].day}
                        </span>
                      </div>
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
                            setStatusLog(`mode: stats · ${bar.day} sample · ${bar.min} min`);
                          }}
                          onFocus={() => setHoveredDay(idx)}
                          onClick={() => setHoveredDay(idx)}
                          aria-label={`${bar.day}: ${bar.min} minutes`}
                          className="group flex h-full flex-col items-center justify-end gap-2"
                        >
                          <div
                            className="w-full rounded-t-md transition-all duration-200"
                            style={{
                              height: `${pct}%`,
                              background: active
                                ? 'var(--accent-gradient)'
                                : 'rgba(248,224,236,0.14)',
                            }}
                          />
                          <span
                            className={`font-mono text-[11px] ${
                              active ? 'text-[var(--ink-primary)]' : 'text-[var(--ink-muted)]'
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

        {/* Live Bottom Status Strip */}
        <div className="flex items-center justify-between gap-4 border-t border-[var(--line-subtle)] bg-[#0b080e] px-5 py-3 font-mono text-[11.5px] text-[var(--ink-muted)]">
          <span className="truncate">{statusLog}</span>
          <span className="hidden shrink-0 text-[var(--accent-rose)] sm:inline">ONLINE</span>
        </div>
      </div>
    </section>
  );
}
