import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { motion, useInView } from 'motion/react';
import { Music, Play } from 'lucide-react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { CadenceLogo } from '../CadenceLogo';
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
      className="grid h-full grid-cols-1 items-center gap-10 md:grid-cols-[1.05fr_0.95fr] md:gap-12"
    >
      {/* Left: Real 3D-flipping screenshot device stage (zero spinning border gimmick) */}
      <div className="perspective-stage flex flex-col items-center justify-center gap-5">
        <div className="relative w-full max-w-[260px]">
          <TiltCard className="w-full" maxDeg={5.5}>
            <div className="relative mx-auto aspect-[9/16] max-h-[340px] w-full">
              <motion.div
                animate={{ rotateY: mode === 'audio' ? 180 : 0 }}
                transition={
                  prefersReduced
                    ? { duration: 0 }
                    : { type: 'spring', stiffness: 150, damping: 20, mass: 0.95 }
                }
                className="preserve-3d relative h-full w-full"
              >
                {/* FRONT FACE — REAL PODCAST VIDEO SCREENSHOT */}
                <div className="backface-hidden absolute inset-0 flex items-center justify-center">
                  <div className="relative h-full w-full overflow-hidden rounded-[22px] border border-[rgba(196,181,253,0.18)] bg-[#0b0912] p-1.5 shadow-[0_24px_60px_rgba(0,0,0,0.62)]">
                    <div className="relative h-full w-full overflow-hidden rounded-[17px]">
                      <img
                        src="/screenshots/podcast-video.webp"
                        alt="Cadence Music video podcast player"
                        loading="eager"
                        decoding="async"
                        className="h-full w-full object-cover object-top"
                      />
                    </div>
                  </div>
                </div>

                {/* BACK FACE — REAL NOW PLAYING AUDIO SCREENSHOT */}
                <div className="backface-hidden rotate-y-180 absolute inset-0 flex items-center justify-center">
                  <div className="relative h-full w-full overflow-hidden rounded-[22px] border border-[rgba(30,215,96,0.28)] bg-[#0b0912] p-1.5 shadow-[0_24px_60px_rgba(0,0,0,0.62)]">
                    <div className="relative h-full w-full overflow-hidden rounded-[17px]">
                      <img
                        src="/screenshots/now-playing.webp"
                        alt="Cadence Music audio player"
                        loading="eager"
                        decoding="async"
                        className="h-full w-full object-cover object-top"
                      />
                    </div>
                  </div>
                </div>
              </motion.div>
            </div>
          </TiltCard>
        </div>

        <div className="flex flex-col items-center gap-2">
          <button
            type="button"
            onClick={toggleMode}
            aria-label={mode === 'video' ? 'Switch preview to audio' : 'Switch preview to video'}
            className="sheen-pill tactile-press inline-flex min-h-[42px] items-center gap-2 rounded-full border border-[rgba(196,181,253,0.2)] bg-white/[0.06] px-5 text-[13.5px] font-semibold text-white transition-[background-color,border-color,transform] duration-200 hover:border-[#1ed760]/45 hover:bg-white/[0.11]"
          >
            {mode === 'video' ? (
              <>
                <Music size={15} strokeWidth={2.2} className="text-[#1ed760]" aria-hidden="true" />
                <span>Switch to audio</span>
              </>
            ) : (
              <>
                <Play size={14} strokeWidth={2.2} className="fill-[#c084fc] text-[#c084fc]" aria-hidden="true" />
                <span>Switch to video</span>
              </>
            )}
          </button>
          <span className="inline-flex items-center gap-1.5 font-mono-meta text-[11px] uppercase text-[#9b96ad]">
            <span
              className={`h-1.5 w-1.5 rounded-full ${
                mode === 'audio' ? 'bg-[#1ed760]' : 'bg-[#c084fc]'
              }`}
              aria-hidden="true"
            />
            {mode === 'video' ? 'Video mode' : 'Audio mode'}
          </span>
        </div>
      </div>

      {/* Right: Crisp calm obsidian copy */}
      <div className="relative z-10 flex flex-col gap-3.5">
        <div className="inline-flex items-center gap-2 text-[13.5px] font-semibold text-[#c084fc]">
          <CadenceLogo size={18} />
          <span>Cadence Podcasts</span>
        </div>
        <h3 className="text-[clamp(26px,3.4vw,40px)] font-extrabold leading-[1.08] tracking-[-0.032em] text-white">
          Watch where you listen with just one tap
        </h3>
        <p className="max-w-[44ch] text-[16px] leading-[1.6] text-[#c4c0d2]">
          Switch between pocket audio and fullscreen video in one tap. Same timestamp, no second audio track.
        </p>
      </div>
    </div>
  );
}
