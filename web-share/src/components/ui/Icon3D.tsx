import { useState, type ComponentType } from 'react';
import { motion } from 'motion/react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';

export type Icon3DName =
  | 'adfree'
  | 'bitrate'
  | 'offline'
  | 'queue'
  | 'lyrics'
  | 'sync'
  | 'podcasts'
  | 'stats'
  | 'datasaver'
  | 'step-download'
  | 'step-connect'
  | 'step-play';

interface Icon3DProps {
  name: Icon3DName;
  fallback: ComponentType<{ size?: number; strokeWidth?: number; className?: string; 'aria-hidden'?: boolean }>;
  size?: number;
  className?: string;
}

/**
 * Bespoke studio-lit frosted-glass 3D icon with seamless #09080e blend,
 * gentle violet/cyan-mint specular glow, and spring hover lift.
 */
export function Icon3D({ name, fallback: Fallback, size = 64, className = '' }: Icon3DProps) {
  const [failed, setFailed] = useState(false);
  const { prefersReduced } = useMotionPlayback();

  return (
    <motion.div
      whileHover={prefersReduced ? undefined : { y: -4, scale: 1.08, rotate: -2 }}
      transition={{ type: 'spring', stiffness: 320, damping: 22 }}
      style={{ width: size, height: size }}
      className={`relative shrink-0 select-none ${className}`}
      aria-hidden="true"
    >
      {/* Ambient violet + cyan-mint refraction halo behind the glass render */}
      <span
        className="pointer-events-none absolute inset-[-18%] rounded-full opacity-50 blur-xl transition-opacity duration-300 group-hover:opacity-90"
        style={{
          background:
            'radial-gradient(circle at 38% 35%, rgba(168, 85, 247,0.42), rgba(30, 215, 96,0.18) 56%, transparent 78%)',
        }}
      />

      {failed ? (
        <div className="relative z-10 flex h-full w-full items-center justify-center rounded-2xl border border-[rgba(255, 255, 255,0.22)] bg-[#171521]">
          <Fallback size={Math.round(size * 0.46)} strokeWidth={2} className="text-[#1ed760]" aria-hidden={true} />
        </div>
      ) : (
        <img
          src={`/icons-3d/${name}.webp`}
          alt=""
          width={size}
          height={size}
          loading="lazy"
          draggable={false}
          onError={() => setFailed(true)}
          className="icon-3d-img relative z-10 h-full w-full object-contain drop-shadow-[0_12px_22px_rgba(168, 85, 247,0.28)]"
        />
      )}
    </motion.div>
  );
}
