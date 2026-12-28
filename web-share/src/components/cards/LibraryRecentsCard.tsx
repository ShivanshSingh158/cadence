import { useState } from 'react';
import { motion } from 'motion/react';
import { Heart, ListMusic, Radio } from 'lucide-react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { TiltCard } from '../ui/TiltCard';

const LIBRARY_PILLS = [
  { icon: Heart, label: 'Liked Songs', sub: 'Instant sync', color: '#1ed760', shift: 8 },
  { icon: ListMusic, label: 'Saved Playlists', sub: 'Spotify + YT Music', color: '#c084fc', shift: 14 },
  { icon: Radio, label: 'Your Episodes', sub: 'Offline ready', color: '#a855f7', shift: 8 },
] as const;

export function LibraryRecentsCard() {
  const { prefersReduced } = useMotionPlayback();
  const [hovered, setHovered] = useState(false);

  return (
    <div
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1.05fr_0.95fr] md:gap-12"
    >
      <div className="relative z-10 flex flex-col items-center justify-center gap-4 sm:flex-row">
        <TiltCard maxDeg={5} className="w-[178px] shrink-0 sm:w-[196px]">
          <div className="overflow-hidden rounded-[22px] border border-[rgba(196,181,253,0.16)] bg-[#0c0a12] p-1.5 shadow-[0_24px_56px_rgba(0,0,0,0.65)]">
            <img
              src="/screenshots/library.webp"
              alt="Cadence Music unified library"
              loading="eager"
              decoding="async"
              className="aspect-[9/16] w-full rounded-[17px] object-cover object-top"
            />
          </div>
        </TiltCard>

        {/* Desktop fanned stack */}
        <div className="hidden flex-col gap-3 sm:flex">
          {LIBRARY_PILLS.map(({ icon: Icon, label, sub, color, shift }, i) => (
            <motion.div
              key={label}
              animate={{ x: hovered && !prefersReduced ? shift : 0 }}
              transition={{ type: 'spring', stiffness: 280, damping: 24, delay: i * 0.03 }}
              className="w-[184px] rounded-[16px] border border-[rgba(196,181,253,0.14)] bg-[#14111c]/95 p-3.5"
            >
              <div className="flex items-center gap-2 text-[13.5px] font-semibold text-white">
                <Icon size={15} style={{ color }} aria-hidden="true" />
                <span>{label}</span>
              </div>
              <p className="mt-1 text-[11.5px] text-[#9b96ad]">{sub}</p>
            </motion.div>
          ))}
        </div>

        {/* Compact mobile chip strip so <640px never feels asymmetric */}
        <div className="flex flex-wrap justify-center gap-2 sm:hidden">
          {LIBRARY_PILLS.map(({ icon: Icon, label, color }) => (
            <span
              key={label}
              className="inline-flex items-center gap-1.5 rounded-full border border-[rgba(196,181,253,0.14)] bg-[#14111c] px-3 py-1.5 text-[12px] font-medium text-[#e7e5ee]"
            >
              <Icon size={13} style={{ color }} aria-hidden="true" />
              <span>{label}</span>
            </span>
          ))}
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <span className="text-[13.5px] font-semibold text-[#c084fc]">Unified library</span>
        <h3 className="text-[clamp(26px,3.4vw,40px)] font-extrabold leading-[1.08] tracking-[-0.032em] text-white">
          One calm library for everything you save
        </h3>
        <p className="max-w-[44ch] text-[16px] leading-[1.6] text-[#c4c0d2]">
          Keep playlists, albums, likes, and podcast episodes together so you never jump between apps.
        </p>
      </div>
    </div>
  );
}
