export interface ReleaseManifest {
  latestVersionName: string;
  latestVersionCode: number;
  minSupportedVersionCode?: number;
  forceUpdate?: boolean;
  releaseDate: string;
  sizeMb: string;
  apkUrl: string;
  sha256?: string;
  title?: string;
  message: string;
  changelog: Array<{ title: string; items: string[] }>;
}

export const FALLBACK_RELEASE: ReleaseManifest = {
  latestVersionName: '1.4.26',
  latestVersionCode: 187,
  minSupportedVersionCode: 187,
  forceUpdate: true,
  releaseDate: '2026-12-25',
  sizeMb: '40.2',
  apkUrl:
    'https://github.com/ShivanshSingh158/cadence/releases/download/v1.4.26/cadence-music-v1.4.26-v123.apk',
  sha256: '718a0e58f3b44d78cabaca585083a09ca566f6a2d2cbc86cf8c879b18b3e7ab4',
  title: 'Update required',
  message:
    'Tighter docked navigation spacing, reliable local-first Spotify and podcast saving, offline playlist caching, visible feedback snackbars, and compact bottom sheets.',
  changelog: [
    {
      title: "What's new",
      items: [
        'Tighter docked Mini Player and bottom navigation spacing',
        'Library and Queue confirmation messages always display cleanly above the player',
        'Local-first Spotify playlist saving with offline tracklist caching and automatic bookmark healing',
        'Fixed the Saved in playlist sheet so it always reflects the tapped song',
        'Reactive checkmarks on saved podcast episodes and cleaner Follow updates',
        'Compact bottom sheets that expand smoothly when dragged up',
      ],
    },
  ],
};

export interface ChapterNavItem {
  num: string;
  id: string;
  label: string;
}

export const CHAPTERS: ChapterNavItem[] = [
  { num: '00', id: 'hero', label: 'Intro' },
  { num: '01', id: 'experience', label: 'Experience' },
  { num: '02', id: 'principles', label: 'Principles' },
  { num: '03', id: 'studio-deck', label: 'Listening Room' },
  { num: '04', id: 'releases', label: 'Releases' },
  { num: '05', id: 'roadmap', label: 'Roadmap' },
];

export interface AppScreen {
  id: string;
  label: string;
  meta: string;
  file: string;
}

export const APP_SCREENS: AppScreen[] = [
  { id: 'home', label: 'Home', meta: 'Daily mixes', file: 'home.webp' },
  { id: 'now-playing', label: 'Now Playing', meta: 'Motion cover', file: 'now-playing.webp' },
  { id: 'lyrics', label: 'Lyrics', meta: 'Line-by-line', file: 'lyrics.webp' },
  { id: 'library', label: 'Library', meta: 'Unified saves', file: 'library.webp' },
  { id: 'recents', label: 'Recents', meta: 'By day', file: 'recents.webp' },
  { id: 'podcast-video', label: 'Podcasts', meta: 'Audio / Video', file: 'podcast-video.webp' },
  { id: 'stats', label: 'Insights', meta: 'On-device', file: 'stats.webp' },
  { id: 'search', label: 'Search', meta: 'Instant browse', file: 'search.webp' },
];

export interface ShowcaseItem {
  id: string;
  index: string;
  title: string;
  summary: string;
  details: string[];
  images: Array<{ label: string; src: string }>;
  imageFit?: 'portrait' | 'pair';
}

export const SHOWCASES: ShowcaseItem[] = [
  {
    id: 'podcasts',
    index: '01.1',
    title: 'Video podcasts, one tap between watch and listen',
    summary:
      'Switch smoothly between fullscreen video and background audio while keeping your exact timestamp.',
    details: [
      'Edge gestures adjust brightness and volume without leaving playback',
      'Floating mini window lets you browse while watching an episode',
      'Chapters, captions, and saved resume bars stay synced automatically',
    ],
    images: [{ label: 'Podcast Video', src: '/screenshots/podcast-video.webp' }],
    imageFit: 'portrait',
  },
  {
    id: 'lyrics',
    index: '01.2',
    title: 'Live synced lyrics and motion artwork',
    summary:
      'Follow every line right on beat with a quiet blurred backdrop and artwork that never flashes blank.',
    details: [
      'Tap any lyric line to jump straight to that moment in the track',
      'Crisp cover art remains visible until motion artwork finishes loading',
      'Designed for late-night reading without harsh glare or visual noise',
    ],
    images: [
      { label: 'Lyrics', src: '/screenshots/lyrics.webp' },
      { label: 'Player', src: '/screenshots/now-playing.webp' },
    ],
    imageFit: 'portrait',
  },
  {
    id: 'library',
    index: '01.3',
    title: 'Your Spotify and YouTube library, side by side',
    summary:
      'Keep saved playlists, liked songs, and podcast episodes cached locally in one calm space.',
    details: [
      'Local-first playlist saves keep working even on flaky mobile signal',
      'Recents grouped cleanly by today and yesterday across music and shows',
      'Compact bottom sheets keep controls clear of Android gesture bars',
    ],
    images: [
      { label: 'Library', src: '/screenshots/library.webp' },
      { label: 'Recents', src: '/screenshots/recents.webp' },
    ],
    imageFit: 'pair',
  },
  {
    id: 'stats',
    index: '01.4',
    title: 'Private listening reflections on your phone',
    summary:
      'Weekly and monthly top songs, artists, and minutes listened — computed locally with zero uploads.',
    details: [
      'Fast local database queries with smooth scrolling across history',
      'No ad SDKs, no remote analytics trackers, no account selling',
      'Clear separation between music stats and podcast listening time',
    ],
    images: [{ label: 'Insights', src: '/screenshots/stats.webp' }],
    imageFit: 'portrait',
  },
];

export interface PrincipleRow {
  num: string;
  title: string;
  body: string;
}

export const PRINCIPLES: PrincipleRow[] = [
  {
    num: '01',
    title: 'Zero ads or pop-ups',
    body: 'No pre-rolls, no mid-song breaks, and no upsell sheets interrupting what you played.',
  },
  {
    num: '02',
    title: 'Audio and video stay in sync',
    body: 'Switching between listening and watching always remembers your exact timestamp.',
  },
  {
    num: '03',
    title: 'Covers never flash blank',
    body: 'Crisp album artwork stays visible until motion artwork finishes loading.',
  },
  {
    num: '04',
    title: 'One library, saved offline',
    body: 'Playlists, likes, and episodes stick locally so signal drops never stop your music.',
  },
  {
    num: '05',
    title: 'Stats never leave your phone',
    body: 'Every listening insight is computed right on your device with zero tracking uploads.',
  },
  {
    num: '06',
    title: 'Updates keep everything intact',
    body: 'Signed releases install cleanly over your existing copy with your library untouched.',
  },
];

export interface VerifiedRelease {
  version: string;
  build: number;
  date: string;
  tag: string;
  note: string;
  live?: boolean;
}

export const VERIFIED_RELEASES: VerifiedRelease[] = [
  {
    version: '1.4.13',
    build: 174,
    date: '22 Dec 2026',
    tag: 'FEATURE',
    note: 'New Artist menu, upgraded Spotify recommendations, and smoother playback.',
  },
  {
    version: '1.4.17',
    build: 178,
    date: '23 Dec 2026',
    tag: 'STABILITY',
    note: 'Stability improvements, playback polish, and updated release build.',
  },
  {
    version: '1.4.20',
    build: 181,
    date: '24 Dec 2026',
    tag: 'UX',
    note: 'Auto-scrolling Queue, draggable modals, Spotify Library tabs, moods, and faster fallback.',
  },
  {
    version: '1.4.22',
    build: 183,
    date: '24 Dec 2026',
    tag: 'IDENTITY',
    note: 'Launcher icon and name switcher, YouTube Music search parity, Saved in sheet, and redesigned Settings.',
  },
  {
    version: '1.4.25',
    build: 186,
    date: '25 Dec 2026',
    tag: 'MOTION',
    note: 'Silky Mini Player swiping, dynamic Spotify & YT Music Home, New Release hero cards, and search fixes.',
  },
  {
    version: '1.4.26',
    build: 187,
    date: '25 Dec 2026',
    tag: 'LIVE',
    note: 'Tighter docked navigation spacing, local-first Spotify & podcast saving, offline caching, and compact bottom sheets.',
    live: true,
  },
];

export const ROADMAP_COLUMNS = [
  {
    label: 'NOW',
    sub: 'Shipped in v1.4.26',
    items: [
      'Unified Home, Library, and day-grouped Recents',
      'Ad-free audio and one-tap video podcasts',
      'Live synced lyrics with smooth cover fallback',
      'Midnight Rose-Copper website, share cards, and OG previews',
    ],
  },
  {
    label: 'NEXT',
    sub: 'Planned Android unification',
    items: [
      'Optional Studio Rose-Copper theme preset inside the app',
      'Matching Play-Wave share cards with web footer links',
      'What’s new action in update notifications opening /changelog',
      'App Links check shortcut in Settings → About',
    ],
  },
  {
    label: 'VISION',
    sub: 'Long term direction',
    items: [
      'The calmest personal listening room on Android',
      'Faster offline library portability between phones',
      'Richer private listening reflections kept on device',
      'Zero ads, zero clutter, zero dark patterns',
    ],
  },
] as const;

export const KARAOKE_SAMPLE = [
  'Turn the static down tonight',
  'City lights drift past the glass',
  'Every chord sits warm and low',
  'Stay inside the track a little longer',
  'Nothing else interrupts the room',
  'Let the chorus carry home',
];

export const RIBBON_ONE =
  'SOUND WITHOUT THE NOISE  —  NO ADS, EVER  —  OFFLINE READY  —  SYNCED LYRICS  —  VIDEO PODCASTS  —  ';

export const RIBBON_TWO =
  'REAL BUILDS  —  SHIPPED IN THE OPEN  —  EVERY UPDATE SIGNED  —  NOTHING HIDDEN  —  ';
