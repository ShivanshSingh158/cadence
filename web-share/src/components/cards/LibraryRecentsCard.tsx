import { Heart, ListMusic, Radio } from 'lucide-react';
import { TiltCard } from '../ui/TiltCard';

export function LibraryRecentsCard() {
  return (
    <div className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1fr_1fr] md:gap-12">
      <div className="relative z-10 flex items-center justify-center gap-7 sm:gap-9">
        <TiltCard maxDeg={5} className="w-[168px] shrink-0 sm:w-[190px]">
          <div className="overflow-hidden rounded-[22px] bg-[#0c0a12] p-1.5 shadow-[0_22px_52px_rgba(0,0,0,0.62)]">
            <img
              src="/screenshots/library.webp"
              alt="Cadence Music unified library"
              loading="lazy"
              className="aspect-[9/16] w-full rounded-[17px] object-cover object-top"
            />
          </div>
        </TiltCard>

        {/* Flat hairline-divided list directly on deck surface (zero nested cards) */}
        <ul className="hidden w-[190px] divide-y divide-[rgba(196,181,253,0.12)] sm:block">
          {[
            { icon: Heart, label: 'Liked Songs', sub: 'Instant sync', color: '#1ed760' },
            { icon: ListMusic, label: 'Saved Playlists', sub: 'Spotify + YT Music', color: '#f472b6' },
            { icon: Radio, label: 'Your Episodes', sub: 'Offline ready', color: '#c084fc' },
          ].map(({ icon: Icon, label, sub, color }) => (
            <li key={label} className="py-3.5 first:pt-0 last:pb-0">
              <div className="flex items-center gap-2 text-[14px] font-semibold text-white">
                <Icon size={15} style={{ color }} aria-hidden="true" />
                <span>{label}</span>
              </div>
              <p className="mt-0.5 pl-[23px] text-[12px] text-[#9b96ad]">{sub}</p>
            </li>
          ))}
        </ul>
      </div>

      <div className="relative z-10 flex flex-col gap-3.5">
        <h3 className="text-[clamp(26px,3.6vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          One calm library
        </h3>
        <p className="max-w-[420px] text-[16px] leading-[1.58] text-[#b3b3b3]">
          Keep playlists, albums, likes, and podcast episodes together so you never jump between apps.
        </p>
      </div>
    </div>
  );
}
