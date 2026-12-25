import { Heart, ListMusic, Radio } from 'lucide-react';

export function LibraryRecentsCard() {
  return (
    <div className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1fr_1fr] md:gap-12">
      <div className="relative z-10 flex min-h-[260px] items-center justify-center">
        <div className="relative h-[252px] w-full max-w-[380px]">
          <div className="absolute left-0 top-2 w-[78%] rounded-2xl border border-white/20 bg-black/30 p-4 backdrop-blur-md">
            <div className="flex items-center justify-between">
              <span className="inline-flex items-center gap-2 text-[14px] font-semibold text-white">
                <Heart size={16} className="fill-[#2dd4bf] text-[#2dd4bf]" aria-hidden="true" />
                Liked Songs
              </span>
              <div className="flex h-4 items-end gap-0.5" aria-hidden="true">
                <span className="eq-bar-1 h-3 w-1 rounded-full bg-[#2dd4bf]" />
                <span className="eq-bar-2 h-4 w-1 rounded-full bg-[#2dd4bf]" />
                <span className="eq-bar-3 h-2.5 w-1 rounded-full bg-[#2dd4bf]" />
              </div>
            </div>
            <div className="mt-3 h-2 w-32 rounded-full bg-white/20" />
          </div>

          <div className="absolute right-0 top-[76px] w-[82%] rounded-2xl border border-white/24 bg-black/38 p-4 backdrop-blur-lg">
            <span className="inline-flex items-center gap-2 text-[14px] font-semibold text-white">
              <ListMusic size={16} className="text-white" aria-hidden="true" />
              Saved Playlists
            </span>
            <p className="mt-1.5 text-[12px] text-white/80">
              Spotify and YouTube Music together
            </p>
          </div>

          <div className="absolute bottom-2 left-6 right-6 rounded-2xl border border-white/28 bg-[#2b051f]/82 p-4 backdrop-blur-xl">
            <span className="inline-flex items-center gap-2 text-[14px] font-semibold text-white">
              <Radio size={16} className="text-[#c084fc]" aria-hidden="true" />
              Your Episodes
            </span>
            <p className="mt-1.5 text-[12px] text-white/82">
              Grouped cleanly by today and yesterday
            </p>
          </div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3">
        <h3 className="text-[clamp(28px,3.8vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          One calm library for everything you save
        </h3>
        <p className="max-w-[400px] text-[16px] leading-[1.55] text-white/90">
          Keep playlists, albums, likes, and podcast episodes together so you never jump between apps.
        </p>
      </div>
    </div>
  );
}
