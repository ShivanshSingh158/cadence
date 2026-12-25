import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { motion, useInView } from 'motion/react';
import { Music, Play } from 'lucide-react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { CadenceLogo } from '../CadenceLogo';
import { BorderBeam } from '../ui/BorderBeam';
import { TiltCard } from '../ui/TiltCard';

export function AudioVideoFlipCard({
  onAnnounce,
}: {
  onAnnounce: (msg: string) => void;
}) {
  const [mode, setMode] = useState<'video' | 'audio'>('video');
  const [hovered, setHovered] = useState(false);
  const stageRef = useRef<HTMLDivElement>(null);
  const inView = useInView(stageRef, { amount: 0.45 });
  const { isPlaying, prefersReduced } = useMotionPlayback();

  useEffect(() => {
    if (!inView || hovered || !isPlaying || prefersReduced) return;
    const id = window.setInterval(() => {
      setMode((prev) => (prev === 'video' ? 'audio' : 'video'));
    }, 4500);
    return () => window.clearInterval(id);
  }, [inView, hovered, isPlaying, prefersReduced]);

  const toggleMode = () => {
    const next = mode === 'video' ? 'audio' : 'video';
    setMode(next);
    onAnnounce(
      next === 'video' ? 'Switched preview to Video mode.' : 'Switched preview to Audio mode.'
    );
  };

  const handleKeyDown = (e: KeyboardEvent<HTMLDivElement>) => {
    if (e.key === 'ArrowRight' || e.key === 'ArrowLeft') {
      e.preventDefault();
      toggleMode();
    }
  };

  return (
    <div
      ref={stageRef}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onKeyDown={handleKeyDown}
      className="grid h-full grid-cols-1 items-center gap-10 md:grid-cols-[1.15fr_0.85fr] md:gap-12"
    >
      {/* Left: Clean frosted 3D card + ONE overlapping corner toggle pill (matches Spotify) */}
      <div className="perspective-stage flex min-h-[290px] items-center justify-center sm:min-h-[320px]">
        <div className="relative w-full max-w-[440px]">
          <TiltCard className="w-full" maxDeg={4.5}>
            <motion.div
              animate={{ rotateY: mode === 'audio' ? 180 : 0 }}
              transition={
                prefersReduced
                  ? { duration: 0 }
                  : { type: 'spring', stiffness: 130, damping: 18, mass: 0.9 }
              }
              className="preserve-3d relative min-h-[250px] w-full sm:min-h-[268px]"
            >
              {/* FRONT FACE — VIDEO (clean, zero clutter pills) */}
              <div className="backface-hidden absolute inset-0 flex items-center justify-center">
                <div className="relative flex aspect-[16/10] w-full items-center justify-center overflow-hidden rounded-[22px] border border-white/25 bg-[#6c1e04]/55 backdrop-blur-md">
                  <BorderBeam durationSeconds={7} />
                  <div className="relative z-10 flex h-16 w-16 items-center justify-center rounded-2xl border-2 border-white/80 bg-white/10">
                    <Play
                      size={28}
                      strokeWidth={2}
                      className="ml-0.5 fill-white text-white"
                      aria-hidden="true"
                    />
                  </div>
                </div>
              </div>

              {/* BACK FACE — AUDIO (clean, zero technical badges) */}
              <div className="backface-hidden rotate-y-180 absolute inset-0 flex items-center justify-center">
                <div className="relative flex h-full w-[224px] flex-col items-center justify-center gap-4 overflow-hidden rounded-[26px] border border-white/25 bg-[#531703]/65 backdrop-blur-md">
                  <BorderBeam durationSeconds={7} />
                  <div className="relative z-10 flex h-16 w-16 items-center justify-center rounded-2xl border-2 border-white/80 bg-white/10">
                    <Music size={28} strokeWidth={2} className="text-white" aria-hidden="true" />
                  </div>
                  <div className="relative z-10 flex h-5 items-end gap-1.5" aria-hidden="true">
                    <span className="eq-bar-1 h-4 w-1 rounded-full bg-white" />
                    <span className="eq-bar-2 h-5 w-1 rounded-full bg-white" />
                    <span className="eq-bar-3 h-3.5 w-1 rounded-full bg-white" />
                  </div>
                </div>
              </div>
            </motion.div>
          </TiltCard>

          {/* Single overlapping corner toggle pill */}
          <button
            type="button"
            onClick={toggleMode}
            aria-label={mode === 'video' ? 'Switch preview to audio' : 'Switch preview to video'}
            className={`sheen-pill absolute -bottom-4 z-20 inline-flex min-h-[44px] items-center gap-2 rounded-full bg-[#ffccb6] px-5 text-[14px] font-bold text-[#190a04] shadow-[0_12px_28px_rgba(68,16,0,0.45)] transition-[left,right,transform,filter] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] hover:brightness-105 active:scale-[0.97] ${
              mode === 'video' ? 'right-4 sm:right-6' : 'left-1/2 -translate-x-1/2'
            }`}
          >
            {mode === 'video' ? (
              <>
                <Music size={16} strokeWidth={2.2} aria-hidden="true" />
                <span>Switch to audio</span>
              </>
            ) : (
              <>
                <Play size={15} strokeWidth={2.2} className="fill-current" aria-hidden="true" />
                <span>Switch to video</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Right: Clean Spotify-style copy with tiny Cadence emblem */}
      <div className="relative z-10 flex flex-col gap-3">
        <div className="inline-flex items-center gap-2 text-[14px] font-semibold text-white">
          <CadenceLogo size={18} />
          <span>Cadence Podcasts</span>
        </div>
        <h3 className="text-[clamp(28px,3.8vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          Watch where you listen with just one tap
        </h3>
        <p className="max-w-[400px] text-[16px] leading-[1.55] text-white/90">
          Move smoothly between background audio and fullscreen video without ever losing your place.
        </p>
      </div>
    </div>
  );
}
