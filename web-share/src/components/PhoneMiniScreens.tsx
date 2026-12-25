import { useEffect, useState } from 'react';
import {
  Check,
  Heart,
  Home,
  Library,
  Pause,
  Play,
  Radio,
  Search,
  SkipBack,
  SkipForward,
} from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';

function MiniBottomNav({ active }: { active: 'home' | 'search' | 'podcast' | 'library' }) {
  const items = [
    { key: 'home', Icon: Home, label: 'Home' },
    { key: 'search', Icon: Search, label: 'Search' },
    { key: 'podcast', Icon: Radio, label: 'Podcast' },
    { key: 'library', Icon: Library, label: 'Library' },
  ] as const;

  return (
    <div className="mt-auto grid grid-cols-4 border-t border-white/10 bg-[#121212]/90 px-1 pt-2 pb-1.5">
      {items.map(({ key, Icon, label }) => {
        const on = active === key;
        return (
          <div
            key={key}
            className={`flex flex-col items-center gap-0.5 text-[8.5px] font-semibold ${
              on ? 'text-white' : 'text-white/45'
            }`}
          >
            <Icon size={13} strokeWidth={on ? 2.2 : 1.7} aria-hidden="true" />
            <span>{label}</span>
          </div>
        );
      })}
    </div>
  );
}

const MINI_LYRICS = [
  'City lights blur past',
  'Stay on this frequency',
  'Turn the static down',
  'Every beat feels right',
  'Let the chorus breathe',
];

export function PhoneMiniScreen({ id }: { id: string }) {
  const { isPlaying } = useMotionPlayback();
  const [lyricIdx, setLyricIdx] = useState(1);

  useEffect(() => {
    if (id !== 'lyrics' || !isPlaying) return;
    const t = window.setInterval(() => {
      setLyricIdx((p) => (p + 1) % MINI_LYRICS.length);
    }, 2400);
    return () => window.clearInterval(t);
  }, [id, isPlaying]);

  if (id === 'home') {
    return (
      <div className="flex h-full flex-col bg-gradient-to-b from-[#0b3d28] via-[#0d0c14] to-[#121212] pt-8">
        <div className="px-3.5">
          <div className="flex gap-1.5">
            <span className="rounded-full bg-[#1ed760] px-2.5 py-0.5 text-[9px] font-bold text-[#000000]">
              All
            </span>
            <span className="rounded-full bg-white/12 px-2.5 py-0.5 text-[9px] font-semibold text-white">
              Music
            </span>
            <span className="rounded-full bg-white/12 px-2.5 py-0.5 text-[9px] font-semibold text-white">
              Podcasts
            </span>
          </div>

          <div className="mt-3.5 grid grid-cols-2 gap-1.5">
            {[
              ['Liked', 'from-[#6d28d9] to-[#1ed760]'],
              ['Focus', 'from-[#14532d] to-[#1ed760]'],
              ['Drive', 'from-[#c93b0b] to-[#e45a25]'],
              ['Indie', 'from-[#a10b6e] to-[#d71e8f]'],
            ].map(([name, grad]) => (
              <div
                key={name}
                className="flex items-center gap-1.5 overflow-hidden rounded-md bg-white/10 pr-1.5"
              >
                <div className={`h-8 w-8 shrink-0 bg-gradient-to-br ${grad}`} />
                <span className="truncate text-[9px] font-bold text-white">{name}</span>
              </div>
            ))}
          </div>

          <div className="mt-4 text-[11px] font-extrabold text-white">Your mixes</div>
          <div className="mt-2 grid grid-cols-2 gap-2">
            <div>
              <div className="aspect-square rounded-lg bg-gradient-to-br from-[#166534] via-[#1db954] to-[#181818]" />
              <div className="mt-1 text-[9px] font-semibold text-white">Late Night</div>
            </div>
            <div>
              <div className="aspect-square rounded-lg bg-gradient-to-br from-[#14532d] via-[#1ed760] to-[#0a1c17]" />
              <div className="mt-1 text-[9px] font-semibold text-white">Daily Flow</div>
            </div>
          </div>

          <div className="mt-4 flex items-center gap-2 rounded-lg bg-[#211d30] p-1.5">
            <div className="h-7 w-7 rounded bg-gradient-to-br from-[#1db954] to-[#1ed760]" />
            <div className="min-w-0 flex-1">
              <div className="truncate text-[9px] font-bold text-white">Night Drive</div>
              <div className="text-[7.5px] text-white/60">Playing now</div>
            </div>
            <Pause size={11} className="mr-1 fill-white text-white" aria-hidden="true" />
          </div>
        </div>
        <MiniBottomNav active="home" />
      </div>
    );
  }

  if (id === 'now-playing') {
    return (
      <div className="flex h-full flex-col justify-between bg-gradient-to-b from-[#4c1d95] via-[#1a0d36] to-[#121212] px-4 pt-9 pb-5">
        <div className="text-center text-[8.5px] font-semibold text-white/75">
          Playing from mix
        </div>

        <div className="my-3 aspect-square w-full overflow-hidden rounded-2xl bg-gradient-to-tr from-[#1db954] via-[#1ed760] to-[#1ed760]/70 p-3 shadow-[0_14px_30px_rgba(22, 101, 52,0.4)]">
          <div className="flex h-full w-full items-end rounded-xl bg-black/20 p-2.5">
            <div className="flex h-5 items-end gap-0.5" aria-hidden="true">
              <span className={`h-3.5 w-1 rounded-full bg-white ${isPlaying ? 'eq-bar-1' : ''}`} />
              <span className={`h-5 w-1 rounded-full bg-white ${isPlaying ? 'eq-bar-2' : ''}`} />
              <span className={`h-2.5 w-1 rounded-full bg-white ${isPlaying ? 'eq-bar-3' : ''}`} />
            </div>
          </div>
        </div>

        <div>
          <div className="flex items-center justify-between">
            <div>
              <div className="text-[13px] font-extrabold text-white">Night Drive</div>
              <div className="text-[9.5px] text-white/65">Midnight Tape</div>
            </div>
            <Heart size={14} className="fill-[#1ed760] text-[#1ed760]" aria-hidden="true" />
          </div>

          <div className="mt-3 h-1 overflow-hidden rounded-full bg-white/20">
            <div
              className="h-full w-3/5 rounded-full bg-white transition-all duration-700"
            />
          </div>
          <div className="mt-1 flex justify-between text-[8px] text-white/55 tabular-slashed">
            <span>1:42</span>
            <span>3:28</span>
          </div>

          <div className="mt-3 flex items-center justify-center gap-5 text-white">
            <SkipBack size={15} className="fill-current" aria-hidden="true" />
            <div className="flex h-10 w-10 items-center justify-center rounded-full bg-white text-black">
              <Pause size={16} className="fill-current" aria-hidden="true" />
            </div>
            <SkipForward size={15} className="fill-current" aria-hidden="true" />
          </div>
        </div>
      </div>
    );
  }

  if (id === 'lyrics') {
    return (
      <div className="flex h-full flex-col justify-between bg-gradient-to-b from-[#6d1965] via-[#310d42] to-[#0a0614] px-4 pt-9 pb-5">
        <div className="text-center text-[8.5px] font-semibold text-white/75">
          Lyrics · Night Drive
        </div>

        <div className="flex flex-col gap-3 py-4">
          {MINI_LYRICS.map((line, i) => {
            const active = i === lyricIdx;
            return (
              <p
                key={line}
                className={`font-extrabold leading-tight tracking-[-0.02em] transition-all duration-500 ${
                  active
                    ? 'scale-[1.03] origin-left text-[15px] text-white opacity-100'
                    : 'text-[12px] text-white/40 blur-[0.5px]'
                }`}
              >
                {line}
              </p>
            );
          })}
        </div>

        <div className="flex items-center justify-between border-t border-white/12 pt-3">
          <div className="h-1 flex-1 overflow-hidden rounded-full bg-white/20">
            <div className="h-full w-2/3 rounded-full bg-white" />
          </div>
          <div className="ml-3 flex h-7 w-7 items-center justify-center rounded-full bg-white text-black">
            <Pause size={11} className="fill-current" aria-hidden="true" />
          </div>
        </div>
      </div>
    );
  }

  if (id === 'library') {
    return (
      <div className="flex h-full flex-col bg-[#0b0a12] pt-8">
        <div className="px-3.5">
          <div className="text-[14px] font-extrabold text-white">Your Library</div>
          <div className="mt-2 flex gap-1.5">
            <span className="rounded-full bg-[#1ed760] px-2 py-0.5 text-[8.5px] font-bold text-[#000000]">
              Playlists
            </span>
            <span className="rounded-full bg-white/12 px-2 py-0.5 text-[8.5px] font-semibold text-white">
              Podcasts
            </span>
            <span className="rounded-full bg-white/12 px-2 py-0.5 text-[8.5px] font-semibold text-white">
              Albums
            </span>
          </div>

          <div className="mt-3.5 flex flex-col gap-2.5">
            {[
              ['Liked Songs', 'Pinned playlist', 'from-[#6d28d9] to-[#1ed760]', true],
              ['Late Focus', 'Spotify playlist', 'from-[#14532d] to-[#1ed760]', true],
              ['Roadtrip Mix', 'Saved offline', 'from-[#c93b0b] to-[#e45a25]', true],
              ['Deep Talks', 'Podcast show', 'from-[#a10b6e] to-[#d71e8f]', false],
              ['Sunday Tape', 'Album · 12 tracks', 'from-[#1d4ed8] to-[#38bdf8]', false],
            ].map(([title, sub, grad, saved]) => (
              <div key={String(title)} className="flex items-center gap-2.5">
                <div className={`h-9 w-9 shrink-0 rounded-md bg-gradient-to-br ${grad}`} />
                <div className="min-w-0 flex-1">
                  <div className="truncate text-[10px] font-bold text-white">{title}</div>
                  <div className="text-[8px] text-white/55">{sub}</div>
                </div>
                {saved && (
                  <Check size={11} strokeWidth={2.5} className="text-[#1ed760]" aria-hidden="true" />
                )}
              </div>
            ))}
          </div>
        </div>
        <MiniBottomNav active="library" />
      </div>
    );
  }

  if (id === 'recents') {
    return (
      <div className="flex h-full flex-col bg-[#0b0a12] pt-8">
        <div className="px-3.5">
          <div className="text-[14px] font-extrabold text-white">Recents</div>
          <div className="mt-2 inline-flex items-center gap-1.5 rounded-full bg-[#1ed760] px-2.5 py-0.5 text-[8.5px] font-bold text-[#000000]">
            <span>Music</span>
            <span className="h-2 w-px bg-black/30" aria-hidden="true" />
            <span>Played</span>
          </div>

          <div className="mt-3.5 text-[9.5px] font-bold text-white/80">Today</div>
          <div className="mt-2 flex flex-col gap-2">
            {[
              ['Midnight Echo', 'from-[#1db954] to-[#166534]'],
              ['Quiet Rain', 'from-[#14532d] to-[#1ed760]'],
              ['City Lights', 'from-[#e45a25] to-[#facc15]'],
            ].map(([t, grad]) => (
              <div key={t} className="flex items-center gap-2">
                <div className={`h-8 w-8 rounded bg-gradient-to-br ${grad}`} />
                <div className="min-w-0">
                  <div className="truncate text-[9.5px] font-bold text-white">{t}</div>
                  <div className="text-[7.5px] text-white/55">Song</div>
                </div>
              </div>
            ))}
          </div>

          <div className="mt-4 text-[9.5px] font-bold text-white/80">Yesterday</div>
          <div className="mt-2 flex flex-col gap-2">
            {[
              ['Warm Tape', 'from-[#d71e8f] to-[#a10b6e]'],
              ['Design Talk Ep. 8', 'from-[#3b0be8] to-[#1ed760]'],
            ].map(([t, grad]) => (
              <div key={t} className="flex items-center gap-2">
                <div className={`h-8 w-8 rounded bg-gradient-to-br ${grad}`} />
                <div className="min-w-0">
                  <div className="truncate text-[9.5px] font-bold text-white">{t}</div>
                  <div className="text-[7.5px] text-white/55">Played</div>
                </div>
              </div>
            ))}
          </div>
        </div>
        <MiniBottomNav active="library" />
      </div>
    );
  }

  if (id === 'podcast-video') {
    return (
      <div className="flex h-full flex-col bg-gradient-to-b from-[#6e2107] via-[#1b0e12] to-[#121212] pt-9">
        <div className="px-3.5">
          <div className="text-center text-[8.5px] font-semibold text-white/75">
            Podcast Video
          </div>
          <div className="mt-3 flex aspect-video w-full items-center justify-center rounded-xl border border-white/15 bg-gradient-to-tr from-[#c93b0b] to-[#166534]">
            <div className="flex h-9 w-9 items-center justify-center rounded-full bg-white text-black">
              <Play size={14} className="ml-0.5 fill-current" aria-hidden="true" />
            </div>
          </div>

          <div className="mt-3 flex gap-1.5">
            <span className="rounded-full bg-white px-2.5 py-0.5 text-[8.5px] font-bold text-black">
              Video
            </span>
            <span className="rounded-full bg-white/12 px-2.5 py-0.5 text-[8.5px] font-semibold text-white">
              Chapters
            </span>
          </div>

          <div className="mt-3 text-[12px] font-extrabold text-white">
            Creative Focus Ep. 14
          </div>
          <div className="mt-0.5 text-[8.5px] text-white/60">24 min left</div>

          <div className="mt-3 h-1 overflow-hidden rounded-full bg-white/20">
            <div className="h-full w-1/2 rounded-full bg-[#1ed760]" />
          </div>

          <div className="mt-4 flex flex-col gap-1.5 rounded-xl bg-white/8 p-2.5">
            <div className="text-[8.5px] font-bold text-white">Up next</div>
            <div className="h-1.5 w-3/4 rounded-full bg-white/25" />
            <div className="h-1.5 w-1/2 rounded-full bg-white/15" />
          </div>
        </div>
        <MiniBottomNav active="podcast" />
      </div>
    );
  }

  if (id === 'stats') {
    return (
      <div className="flex h-full flex-col bg-gradient-to-b from-[#2f5d00] via-[#121a0d] to-[#121212] px-3.5 pt-8">
        <div className="text-[14px] font-extrabold text-white">Insights</div>
        <div className="mt-0.5 text-[8.5px] text-white/65">Kept private on device</div>

        <div className="mt-3 rounded-xl bg-[#f4f3ef] p-3 text-[#181818]">
          <div className="text-[8.5px] font-semibold text-[#524e62]">This month</div>
          <div className="mt-0.5 text-[22px] font-extrabold leading-none tracking-[-0.04em] tabular-slashed">
            1,420 min
          </div>
          <div className="mt-3 flex h-12 items-end gap-1.5" aria-hidden="true">
            {[42, 68, 54, 88, 62, 95, 72].map((h, i) => (
              <span
                key={i}
                className={`flex-1 rounded-t-sm ${i === 5 ? 'bg-[#1ed760]' : 'bg-[#181818]/25'}`}
                style={{ height: `${h}%` }}
              />
            ))}
          </div>
        </div>

        <div className="mt-3 grid grid-cols-2 gap-2">
          <div className="rounded-xl bg-white/10 p-2.5">
            <div className="h-6 w-6 rounded-full bg-gradient-to-br from-[#1db954] to-[#1ed760]" />
            <div className="mt-2 text-[9px] font-bold text-white">Top Artist</div>
          </div>
          <div className="rounded-xl bg-white/10 p-2.5">
            <div className="h-6 w-6 rounded bg-gradient-to-br from-[#1ed760] to-[#14532d]" />
            <div className="mt-2 text-[9px] font-bold text-white">6 wk streak</div>
          </div>
        </div>
        <MiniBottomNav active="home" />
      </div>
    );
  }

  // Search
  return (
    <div className="flex h-full flex-col bg-[#0b0a12] pt-8">
      <div className="px-3.5">
        <div className="text-[14px] font-extrabold text-white">Search</div>
        <div className="mt-2.5 flex items-center gap-2 rounded-lg bg-white px-2.5 py-1.5 text-[9.5px] font-medium text-[#27272a]">
          <Search size={11} strokeWidth={2.2} aria-hidden="true" />
          <span>Songs, artists, shows</span>
        </div>

        <div className="mt-3.5 grid grid-cols-2 gap-2">
          {[
            ['Pop', 'bg-[#a10b6e]'],
            ['Lo-fi', 'bg-[#166534]'],
            ['Focus', 'bg-[#14532d]'],
            ['Podcasts', 'bg-[#c93b0b]'],
            ['Indie', 'bg-[#3b0be8]'],
            ['Workout', 'bg-[#3f7a00]'],
          ].map(([label, cls]) => (
            <div
              key={label}
              className={`${cls} flex h-14 items-start rounded-lg p-2 text-[10px] font-extrabold text-white`}
            >
              {label}
            </div>
          ))}
        </div>
      </div>
      <MiniBottomNav active="search" />
    </div>
  );
}
