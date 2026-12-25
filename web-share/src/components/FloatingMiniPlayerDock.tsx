import { useEffect, useRef, useState } from 'react';
import {
  AnimatePresence,
  motion,
  useMotionValueEvent,
  useScroll,
  useSpring,
} from 'motion/react';
import { Pause, Play, Volume2, VolumeX, X } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { CadenceLogo } from './CadenceLogo';

const HIDE_OVER_SECTION_IDS = ['features', 'highlights', 'studio-deck', 'release'] as const;

// Lush warm late-night chord progression (Am9 -> Fmaj7 -> Cmaj7 -> G6)
const CHORD_FREQS = [
  [110.0, 164.81, 220.0, 261.63, 329.63], // Am9
  [87.31, 130.81, 174.61, 220.0, 261.63], // Fmaj7
  [130.81, 164.81, 196.0, 246.94, 293.66], // Cmaj7
  [98.0, 146.83, 196.0, 246.94, 329.63], // G6
];

const AMBIENT_TRACK_NAME = 'Midnight Echo';
const AMBIENT_TRACK_SUB = 'Live ambient preview';

interface SynthEngine {
  ctx: AudioContext;
  masterGain: GainNode;
  analyser: AnalyserNode;
  chordTimer: number;
  pulseTimer: number;
}

export function FloatingMiniPlayerDock() {
  const { prefersReduced } = useMotionPlayback();
  const [visible, setVisible] = useState(false);
  const [hiddenBySection, setHiddenBySection] = useState(false);
  const [dismissed, setDismissed] = useState(false);

  const [audioPlaying, setAudioPlaying] = useState(false);
  const [volume, setVolume] = useState(0.45);
  const [muted, setMuted] = useState(false);
  const [bars, setBars] = useState<number[]>([0.28, 0.45, 0.34, 0.22]);

  const engineRef = useRef<SynthEngine | null>(null);
  const rafRef = useRef<number>(0);

  const { scrollY, scrollYProgress } = useScroll();
  const progress = useSpring(scrollYProgress, {
    stiffness: 200,
    damping: 32,
    restDelta: 0.001,
  });

  useMotionValueEvent(scrollY, 'change', (latest) => {
    const docH = document.documentElement.scrollHeight;
    const winH = window.innerHeight;
    const nearBottom = docH - (latest + winH) < 340;
    setVisible(latest > 420 && !nearBottom);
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
      { rootMargin: '-8% 0px -12% 0px', threshold: 0.05 }
    );

    hideEls.forEach((el) => hideObs.observe(el));
    return () => hideObs.disconnect();
  }, []);

  const stopEngine = () => {
    if (rafRef.current) {
      cancelAnimationFrame(rafRef.current);
      rafRef.current = 0;
    }
    const eng = engineRef.current;
    if (!eng) return;
    window.clearInterval(eng.chordTimer);
    window.clearInterval(eng.pulseTimer);
    try {
      const now = eng.ctx.currentTime;
      eng.masterGain.gain.cancelScheduledValues(now);
      eng.masterGain.gain.setTargetAtTime(0.0001, now, 0.08);
      window.setTimeout(() => {
        void eng.ctx.close();
      }, 280);
    } catch {
      void eng.ctx.close();
    }
    engineRef.current = null;
    setAudioPlaying(false);
    setBars([0.28, 0.45, 0.34, 0.22]);
  };

  const ensureEngineAndPlay = async () => {
    if (engineRef.current) {
      await engineRef.current.ctx.resume();
      const now = engineRef.current.ctx.currentTime;
      engineRef.current.masterGain.gain.setTargetAtTime(muted ? 0 : volume * 0.28, now, 0.14);
      setAudioPlaying(true);
      return;
    }

    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;

    const ctx = new AudioCtx();
    const masterGain = ctx.createGain();
    masterGain.gain.value = 0.0001;

    const lowpass = ctx.createBiquadFilter();
    lowpass.type = 'lowpass';
    lowpass.frequency.value = 1150;
    lowpass.Q.value = 0.7;

    const analyser = ctx.createAnalyser();
    analyser.fftSize = 64;
    analyser.smoothingTimeConstant = 0.8;

    lowpass.connect(masterGain);
    masterGain.connect(analyser);
    analyser.connect(ctx.destination);

    let chordIdx = 0;
    const playChord = (idx: number) => {
      const now = ctx.currentTime;
      const freqs = CHORD_FREQS[idx % CHORD_FREQS.length];
      freqs.forEach((f, i) => {
        const osc = ctx.createOscillator();
        const env = ctx.createGain();
        osc.type = i === 0 ? 'sine' : 'triangle';
        osc.frequency.setValueAtTime(f, now);
        osc.detune.setValueAtTime((i % 2 === 0 ? 1 : -1) * (3 + i), now);

        const peak = i === 0 ? 0.24 : 0.085;
        env.gain.setValueAtTime(0.0001, now);
        env.gain.linearRampToValueAtTime(peak, now + 0.9);
        env.gain.exponentialRampToValueAtTime(0.0001, now + 4.3);

        osc.connect(env);
        env.connect(lowpass);
        osc.start(now);
        osc.stop(now + 4.4);
      });
    };

    const playSoftPulse = () => {
      const now = ctx.currentTime;
      const osc = ctx.createOscillator();
      const env = ctx.createGain();
      osc.type = 'sine';
      osc.frequency.setValueAtTime(105, now);
      osc.frequency.exponentialRampToValueAtTime(42, now + 0.22);

      env.gain.setValueAtTime(0.0001, now);
      env.gain.linearRampToValueAtTime(0.18, now + 0.015);
      env.gain.exponentialRampToValueAtTime(0.0001, now + 0.34);

      osc.connect(env);
      env.connect(masterGain);
      osc.start(now);
      osc.stop(now + 0.36);
    };

    playChord(chordIdx);
    playSoftPulse();
    const chordTimer = window.setInterval(() => {
      chordIdx = (chordIdx + 1) % CHORD_FREQS.length;
      playChord(chordIdx);
    }, 3800);
    const pulseTimer = window.setInterval(playSoftPulse, 950);

    await ctx.resume();
    masterGain.gain.setTargetAtTime(muted ? 0 : volume * 0.28, ctx.currentTime, 0.25);

    engineRef.current = { ctx, masterGain, analyser, chordTimer, pulseTimer };
    setAudioPlaying(true);

    const data = new Uint8Array(analyser.frequencyBinCount);
    const sample = () => {
      if (!engineRef.current) return;
      engineRef.current.analyser.getByteFrequencyData(data);
      const nextBars = [
        Math.max(0.18, Math.min(1, data[1] / 180)),
        Math.max(0.24, Math.min(1, data[3] / 160)),
        Math.max(0.2, Math.min(1, data[6] / 150)),
        Math.max(0.16, Math.min(1, data[9] / 140)),
      ];
      setBars(nextBars);
      rafRef.current = requestAnimationFrame(sample);
    };
    rafRef.current = requestAnimationFrame(sample);
  };

  useEffect(() => {
    const eng = engineRef.current;
    if (!eng) return;
    eng.masterGain.gain.setTargetAtTime(muted ? 0 : volume * 0.28, eng.ctx.currentTime, 0.06);
  }, [volume, muted]);

  useEffect(() => {
    return () => {
      stopEngine();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const toggleAudio = () => {
    if (audioPlaying) {
      stopEngine();
    } else {
      void ensureEngineAndPlay();
    }
  };

  const handleDismiss = () => {
    stopEngine();
    setDismissed(true);
  };

  return (
    <AnimatePresence>
      {visible && !hiddenBySection && !dismissed && (
        <motion.aside
          aria-label="Ambient audio preview player"
          initial={prefersReduced ? { opacity: 0 } : { opacity: 0, y: 24, scale: 0.96 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: 24, scale: 0.96 }}
          transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
          className="fixed bottom-4 left-1/2 z-[95] w-[calc(100%-24px)] max-w-[430px] -translate-x-1/2 overflow-hidden rounded-full border border-[rgba(255,255,255,0.16)] bg-[#0e0c16]/86 backdrop-blur-xl shadow-[0_18px_46px_rgba(0,0,0,0.68)]"
        >
          <div className="flex h-[50px] items-center justify-between gap-2.5 pl-2.5 pr-2">
            {/* Play/Pause + Art */}
            <div className="flex min-w-0 flex-1 items-center gap-2.5">
              <button
                type="button"
                onClick={toggleAudio}
                aria-pressed={audioPlaying}
                aria-label={audioPlaying ? 'Pause ambient preview' : 'Play ambient preview'}
                className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-[#1ed760] text-[#000000] transition-[transform,filter] hover:brightness-105 active:scale-95"
              >
                {audioPlaying ? (
                  <Pause size={14} strokeWidth={2.4} className="fill-current" />
                ) : (
                  <Play size={14} strokeWidth={2.4} className="ml-0.5 fill-current" />
                )}
              </button>

              <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full border border-[rgba(255,255,255,0.14)] bg-[#171521]">
                <CadenceLogo size={15} />
              </div>

              <div className="min-w-0">
                <div className="truncate text-[12.5px] font-semibold leading-tight text-[#f5f3ff]">
                  {AMBIENT_TRACK_NAME}
                </div>
                <div className="truncate text-[10.5px] leading-tight text-[#9b96ad]">
                  {AMBIENT_TRACK_SUB}
                </div>
              </div>

              {/* Live audio-reactive EQ bars */}
              <div
                aria-hidden="true"
                className="ml-auto hidden h-4 items-end gap-[2.5px] sm:flex"
              >
                {bars.map((val, i) => (
                  <span
                    key={i}
                    className="w-[2.5px] origin-bottom rounded-full transition-transform duration-75"
                    style={{
                      height: '100%',
                      transform: `scaleY(${audioPlaying ? val : 0.25 + (i % 2) * 0.14})`,
                      background:
                        i % 2 === 0
                          ? 'linear-gradient(180deg, #c084fc, #a855f7)'
                          : 'linear-gradient(180deg, #1ed760, #16a34a)',
                    }}
                  />
                ))}
              </div>
            </div>

            {/* Volume + Mute + Dismiss */}
            <div className="flex shrink-0 items-center gap-1.5">
              <button
                type="button"
                aria-label={muted ? 'Unmute preview' : 'Mute preview'}
                onClick={() => setMuted((m) => !m)}
                className="inline-flex h-7 w-7 items-center justify-center rounded-full text-[#b3b3b3] transition-colors hover:bg-[rgba(255,255,255,0.1)] hover:text-[#ffffff]"
              >
                {muted || volume === 0 ? (
                  <VolumeX size={14} strokeWidth={2} />
                ) : (
                  <Volume2 size={14} strokeWidth={2} />
                )}
              </button>

              <label htmlFor="dock-volume" className="sr-only">
                Preview volume
              </label>
              <input
                id="dock-volume"
                type="range"
                min={0}
                max={1}
                step={0.01}
                value={muted ? 0 : volume}
                onChange={(e) => {
                  const v = Number(e.target.value);
                  setVolume(v);
                  if (v > 0 && muted) setMuted(false);
                }}
                className="hidden h-1 w-14 cursor-pointer accent-[#1ed760] sm:block"
              />

              <button
                type="button"
                aria-label="Close preview player"
                onClick={handleDismiss}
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
