import { useState } from 'react';
import { motion } from 'motion/react';
import { Heart, ListMusic, Radio } from 'lucide-react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { TiltCard } from '../ui/TiltCard';

export function LibraryRecentsCard() {
  const { prefersReduced } = useMotionPlayback();
  const [hovered, setHovered] = useState(false);

  return (
    <div
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1fr_1fr] md:gap-12"
    >
      <div className="relative z-10 flex items-center justify-center gap-4">
        <TiltCard maxDeg={5} className="w-[176px] shrink-0 sm:w-[196px]">
          <div className="overflow-hidden rounded-[22px] border border-white/[0.14] bg-[#0c0a12] p-1.5 shadow-[0_24px_56px_rgba(0,0,0,0.65)]">
            <img
              src="/screenshots/library.webp"
              alt="Cadence Music unified library"
              loading="lazy"
              className="aspect-[9/16] w-full rounded-[17px] object-cover object-top"
            />
          </div>
        </TiltCard>

        <div className="hidden flex-col gap-3 sm:flex">
          {[
            { icon: Heart, label: 'Liked Songs', sub: 'Instant sync', color: '#1ed760', x: hovered && !prefersReduced ? 8 : 0 },
            { icon: ListMusic, label: 'Saved Playlists', sub: 'Spotify + YT Music', color: '#f472b6', x: hovered && !prefersReduced ? 14 : 0 },
            { icon: Radio, label: 'Your Episodes', sub: 'Offline ready', color: '#c084fc', x: hovered && !prefersReduced ? 8 : 0 },
          ].map(({ icon: Icon, label, sub, color, x }, i) => (
            <motion.div
              key={label}
              animate={{ x }}
              transition={{ type: 'spring', stiffness: 260, damping: 24, delay: i * 0.03 }}
              className="w-[180px] rounded-2xl border border-white/[0.12] bg-[#14111c]/88 p-3.5 backdrop-blur-xl"
            >
              <div className="flex items-center gap-2 text-[13.5px] font-semibold text-white">
                <Icon size={15} style={{ color }} aria-hidden="true" />
                <span>{label}</span>
              </div>
              <p className="mt-1 text-[11.5px] text-[#b3b3b3]">{sub}</p>
            </motion.div>
          ))}
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <span className="text-[13.5px] font-semibold text-[#f472b6]">Unified library</span>
        <h3 className="text-[clamp(28px,3.8vw,42px)] font-extrabold leading-[1.07] tracking-[-0.03em] text-white">
          One calm library for everything you save
        </h3>
        <p className="max-w-[420px] text-[16px] leading-[1.58] text-[#b3b3b3]">
          Keep playlists, albums, likes, and podcast episodes together so you never jump between apps.
        </p>
      </div>
    </div>
  );
}
