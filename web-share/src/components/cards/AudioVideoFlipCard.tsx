import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { motion, useInView } from 'motion/react';
import { Music, Play } from 'lucide-react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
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
      <div className="perspective-stage flex flex-col items-center justify-center gap-5">
        <div className="relative w-full max-w-[290px]">
          <TiltCard className="w-full" maxDeg={5.5}>
            <motion.div
              animate={{ rotateY: mode === 'audio' ? 180 : 0 }}
              transition={
                prefersReduced
                  ? { duration: 0 }
                  : { type: 'spring', stiffness: 135, damping: 19, mass: 0.9 }
              }
              className="preserve-3d relative mx-auto aspect-[9/16] max-h-[340px] w-full"
            >
              <div className="backface-hidden absolute inset-0 flex items-center justify-center">
                <div className="relative h-full w-full overflow-hidden rounded-[22px] bg-[#0b0912] p-1.5 shadow-[0_22px_52px_rgba(0,0,0,0.6)]">
                  <div className="relative h-full w-full overflow-hidden rounded-[17px]">
                    <img
                      src="/screenshots/podcast-video.webp"
                      alt="Cadence Music video podcast player"
                      loading="lazy"
                      className="h-full w-full object-cover object-top"
                    />
                    <div className="pointer-events-none absolute inset-x-0 bottom-0 h-16 bg-gradient-to-t from-[#09080e]/90 to-transparent" />
                    <span className="absolute bottom-3 left-3 inline-flex items-center gap-1.5 rounded-full bg-black/80 px-2.5 py-1 text-[11px] font-semibold text-white">
                      <span className="h-1.5 w-1.5 rounded-full bg-[#fb923c]" />
                      Video mode
                    </span>
                  </div>
                </div>
              </div>

              <div className="backface-hidden rotate-y-180 absolute inset-0 flex items-center justify-center">
                <div className="relative h-full w-full overflow-hidden rounded-[22px] bg-[#0b0912] p-1.5 shadow-[0_22px_52px_rgba(0,0,0,0.6)]">
                  <div className="relative h-full w-full overflow-hidden rounded-[17px]">
                    <img
                      src="/screenshots/now-playing.webp"
                      alt="Cadence Music audio player"
                      loading="lazy"
                      className="h-full w-full object-cover object-top"
                    />
                    <div className="pointer-events-none absolute inset-x-0 bottom-0 h-16 bg-gradient-to-t from-[#09080e]/90 to-transparent" />
                    <span className="absolute bottom-3 left-3 inline-flex items-center gap-1.5 rounded-full bg-black/80 px-2.5 py-1 text-[11px] font-semibold text-[#1ed760]">
                      <span className="h-1.5 w-1.5 rounded-full bg-[#1ed760]" />
                      Audio mode
                    </span>
                  </div>
                </div>
              </div>
            </motion.div>
          </TiltCard>
        </div>

        <button
          type="button"
          onClick={toggleMode}
          aria-label={mode === 'video' ? 'Switch preview to audio' : 'Switch preview to video'}
          className="inline-flex min-h-[44px] items-center gap-2 rounded-full border border-[rgba(196,181,253,0.2)] bg-[#1d1a29] px-5 text-[13.5px] font-semibold text-white transition-[background-color,border-color,transform] duration-200 hover:border-[#1ed760]/45 hover:bg-[#252135] active:scale-[0.97]"
        >
          {mode === 'video' ? (
            <>
              <Music size={15} strokeWidth={2.2} className="text-[#1ed760]" aria-hidden="true" />
              <span>Switch to audio</span>
            </>
          ) : (
            <>
              <Play size={14} strokeWidth={2.2} className="fill-[#fb923c] text-[#fb923c]" aria-hidden="true" />
              <span>Switch to video</span>
            </>
          )}
        </button>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <h3 className="text-[clamp(26px,3.6vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          Watch or listen with one tap
        </h3>
        <p className="max-w-[420px] text-[16px] leading-[1.58] text-[#b3b3b3]">
          Move between background audio and fullscreen video podcasts without losing your exact timestamp.
        </p>
      </div>
    </div>
  );
}
