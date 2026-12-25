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
  apkUrl: 'https://github.com/ShivanshSingh158/cadence/releases/download/v1.4.26/cadence-music-v1.4.26-v123.apk',
  sha256: '718a0e58f3b44d78cabaca585083a09ca566f6a2d2cbc86cf8c879b18b3e7ab4',
  title: 'Update required',
  message:
    'Update to Cadence Music v1.4.26 for cleaner player navigation, reliable Spotify and podcast saving, offline playlists, and smoother bottom sheets.',
  changelog: [
    {
      title: "What's new",
      items: [
        'Cleaner spacing between the Mini Player and bottom navigation bar',
        'Library and Queue confirmation messages now always appear clearly above the player',
        'More reliable Spotify playlist saving with offline tracklists and automatic recovery',
        'Fixed the Saved in playlist sheet so it always matches the song you tapped',
        'Saved podcast episodes now show clear checkmarks right away',
        'Compact bottom sheets that expand smoothly when dragged up',
      ],
    },
  ],
};

export interface MarqueeSlot {
  id: string;
  title: string;
  caption: string;
  filename: string;
  tiltDeg: number;
  accentFrom: string;
  accentTo: string;
  hint: string;
}

export const MARQUEE_SLOTS: MarqueeSlot[] = [
  {
    id: 'home',
    title: 'Home',
    caption: 'Daily mixes and quick resume',
    filename: 'home.webp',
    tiltDeg: -3.5,
    accentFrom: '#1ed760',
    accentTo: '#14532d',
    hint: 'All · Music · Podcasts',
  },
  {
    id: 'now-playing',
    title: 'Now Playing',
    caption: 'Looping motion cover art',
    filename: 'now-playing.webp',
    tiltDeg: 2.5,
    accentFrom: '#1db954',
    accentTo: '#166534',
    hint: 'Full-bleed player view',
  },
  {
    id: 'lyrics',
    title: 'Synced Lyrics',
    caption: 'Tap any line to jump right in',
    filename: 'lyrics.webp',
    tiltDeg: -2,
    accentFrom: '#1ed760',
    accentTo: '#4d22ff',
    hint: 'Live highlighted lyrics',
  },
  {
    id: 'library',
    title: 'Your Library',
    caption: 'Playlists and shows in one place',
    filename: 'library.webp',
    tiltDeg: 3,
    accentFrom: '#d71e8f',
    accentTo: '#a10b6e',
    hint: 'Spotify & YouTube Music',
  },
  {
    id: 'recents',
    title: 'Recents',
    caption: 'Music and Played grouped by day',
    filename: 'recents.webp',
    tiltDeg: -3,
    accentFrom: '#1ed760',
    accentTo: '#14532d',
    hint: 'Today · Yesterday',
  },
  {
    id: 'podcast-video',
    title: 'Podcast Video',
    caption: 'Watch and listen with one tap',
    filename: 'podcast-video.webp',
    tiltDeg: 2,
    accentFrom: '#e45a25',
    accentTo: '#c93b0b',
    hint: 'Landscape & mini window',
  },
  {
    id: 'stats',
    title: 'Listening Stats',
    caption: 'Your year, kept private on device',
    filename: 'stats.webp',
    tiltDeg: -2.5,
    accentFrom: '#1db954',
    accentTo: '#14532d',
    hint: 'Weekly & monthly insights',
  },
  {
    id: 'search',
    title: 'Search',
    caption: 'Songs, albums, artists, podcasts',
    filename: 'search.webp',
    tiltDeg: 3.5,
    accentFrom: '#1db954',
    accentTo: '#1ed760',
    hint: 'Instant dark search',
  },
];

export const TRUST_ITEMS = [
  {
    id: 'signed',
    label: 'Signed APK',
    detail: 'Updates cleanly over your app',
  },
  {
    id: 'sha256',
    label: 'Verify checksum',
    detail: 'Full digest on the download page',
  },
  {
    id: 'cadence',
    label: 'Always updated',
    detail: 'Latest build ready anytime',
  },
  {
    id: 'privacy',
    label: 'Private & ad-free',
    detail: 'Zero ads or tracking uploads',
  },
] as const;

export const PROBLEM_CONTRAST = [
  {
    problem: 'Ads and noisy feeds',
    cost: 'Breaks and upsell pop-ups keep pulling you away from the music.',
    fix: 'Quiet dark playback with zero ads or clutter.',
  },
  {
    problem: 'Split playlists',
    cost: 'Liked songs sit in one app while podcasts live in another.',
    fix: 'Keep Spotify and YouTube Music together offline.',
  },
  {
    problem: 'Clunky video switches',
    cost: 'Switching to video loses your spot and flashes black screens.',
    fix: 'Switch smoothly with your exact timestamp saved.',
  },
] as const;

export const CAPABILITIES = [
  {
    id: 'ad-free',
    title: 'Ad-free music listening',
    description: 'All your music and podcasts without breaks, banners, or pop-ups.',
  },
  {
    id: 'bitrate',
    title: 'Very high audio quality',
    description: 'Hear every song clearly with automatic high-quality streaming.',
  },
  {
    id: 'offline',
    title: 'Offline listening',
    description: 'Save songs, playlists, and episodes for flights and low-signal days.',
  },
  {
    id: 'control',
    title: 'Full playback control',
    description: 'Swipe to queue, reorder easily, and jump right into synced lyrics.',
  },
] as const;

export const CANVAS_MOODS = [
  {
    id: 'night',
    mood: 'Night drive',
    lyric: 'City lights stretch past the windshield',
    accent: 'radial-gradient(circle at 28% 30%, rgba(30, 215, 96,0.72), rgba(22, 101, 52,0.22) 56%, transparent 80%)',
  },
  {
    id: 'focus',
    mood: 'Deep focus',
    lyric: 'Steady rhythm with zero interruptions',
    accent: 'radial-gradient(circle at 72% 35%, rgba(30, 215, 96,0.58), rgba(15,118,110,0.22) 58%, transparent 82%)',
  },
  {
    id: 'acoustic',
    mood: 'Sunday acoustic',
    lyric: 'Warm guitars, lyrics timed line by line',
    accent: 'radial-gradient(circle at 46% 68%, rgba(215,30,143,0.62), rgba(22, 101, 52,0.24) 56%, transparent 82%)',
  },
] as const;

export const FEATURE_LIST = [
  {
    id: 'offline',
    title: 'Offline playback',
    body: 'Download songs, playlists, and shows once to listen anywhere without data.',
  },
  {
    id: 'lyrics',
    title: 'Synced lyrics',
    body: 'Follow every line live and tap anywhere to jump straight to that moment.',
  },
  {
    id: 'adfree',
    title: 'Zero ads, forever',
    body: 'No pre-rolls, no mid-song interruptions, and no paywall pop-ups.',
  },
  {
    id: 'queue',
    title: 'Smart queue',
    body: 'Swipe any track to add it next and drag songs to reorder your flow.',
  },
  {
    id: 'sync',
    title: 'Spotify & YouTube sync',
    body: 'Bring your playlists and likes along so your library feels familiar on day one.',
  },
  {
    id: 'podcasts',
    title: 'Video podcasts',
    body: 'Move between background listening and fullscreen video without losing your place.',
  },
  {
    id: 'stats',
    title: 'Private listening stats',
    body: 'See your top artists, songs, and streaks kept entirely on your own phone.',
  },
  {
    id: 'datasaver',
    title: 'Data saver mode',
    body: 'Use less mobile data automatically when you leave Wi-Fi behind.',
  },
] as const;

export const MOMENTS_CARDS = [
  {
    id: 'podcasts',
    title: 'Watch & listen video podcasts anywhere',
    caption: 'Fullscreen landscape video with smooth brightness and volume gestures, plus a floating mini window.',
    aspect: 'aspect-[4/5]',
    screenshot: 'moment-podcasts.webp',
  },
  {
    id: 'sync',
    title: 'Your Spotify & YouTube Music library, kept offline',
    caption: 'Playlists, likes, and followed shows stay saved cleanly even when your signal drops.',
    aspect: 'aspect-[16/10]',
    screenshot: 'moment-sync.webp',
  },
  {
    id: 'lyrics',
    title: 'Live synced lyrics & looping Canvas',
    caption: 'Crisp cover art stays visible until motion artwork is ready, so playback never flashes blank.',
    aspect: 'aspect-[4/4]',
    screenshot: 'moment-lyrics.webp',
  },
] as const;

export const HOW_IT_WORKS_STEPS = [
  {
    num: '01',
    title: 'Download the APK',
    body: 'Grab the latest signed Android release straight from our download hub.',
  },
  {
    num: '02',
    title: 'Connect your library',
    body: 'Sign in with YouTube Music or Spotify to bring your saved playlists over.',
  },
  {
    num: '03',
    title: 'Play without clutter',
    body: 'Stream ad-free, save offline, read synced lyrics, and switch to video anytime.',
  },
] as const;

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
    label: 'Now',
    sub: 'Shipped in v1.4.26',
    items: [
      'Unified Home, Library, and day-grouped Recents',
      'Ad-free audio and one-tap video podcasts',
      'Live synced lyrics with smooth cover fallback',
      'Spotify Charcoal & Green website, share cards, and OG previews',
    ],
  },
  {
    label: 'Next',
    sub: 'Planned Android unification',
    items: [
      'Unified Spotify Green accent preset across app and web',
      'Matching Play-Wave share cards with web footer links',
      'What’s new action in update notifications opening /changelog',
      'App Links check shortcut in Settings → About',
    ],
  },
  {
    label: 'Vision',
    sub: 'Long-term direction',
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

export const FAQ_ITEMS = [
  {
    q: 'Is Cadence Music safe to install?',
    a: 'Yes. Every release is signed with the same private keystore and hosted directly on GitHub Releases. You can check the full checksum on our Download or Verify page.',
  },
  {
    q: 'Do I lose my playlists when updating?',
    a: 'No. Install the new APK over your existing copy — your playlists, likes, settings, and offline downloads stay intact.',
  },
  {
    q: 'How do updates work once installed?',
    a: 'Cadence checks for new builds automatically and shows a clean prompt whenever an update is ready.',
  },
  {
    q: 'Does switching between Audio and Video keep my spot?',
    a: 'Yes. Podcast episodes keep your exact playback position whether you listen in the background or watch fullscreen.',
  },
  {
    q: 'What happens if motion artwork fails or data is slow?',
    a: 'Your cover art stays crisp on screen until motion artwork finishes loading, so playback never flashes blank.',
  },
  {
    q: 'Are there ads, subscriptions, or tracking uploads?',
    a: 'None. Listening is ad-free and your listening stats stay right on your device.',
  },
  {
    q: 'Why didn’t a shared link open straight inside the app?',
    a: 'Check our Verify page for the quick Android App Links setup steps. Older cadence-share.vercel.app links continue to work too.',
  },
] as const;

export const FOOTER_COLUMNS = [
  {
    heading: 'Product',
    links: [
      { label: 'Preview', href: '/#showcase' },
      { label: 'Features', href: '/#features' },
      { label: 'Studio Deck', href: '/#studio-deck' },
      { label: 'How it works', href: '/#how-it-works' },
    ],
  },
  {
    heading: 'Releases',
    links: [
      { label: 'Download APK', href: '/download' },
      { label: 'Changelog', href: '/changelog' },
      { label: 'Verify & App Links', href: '/verify' },
    ],
  },
  {
    heading: 'Links',
    links: [
      { label: 'GitHub Releases', href: 'https://github.com/ShivanshSingh158/cadence/releases', external: true },
      { label: 'Report an issue', href: 'https://github.com/ShivanshSingh158/cadence/issues', external: true },
      { label: 'Raw Version JSON', href: '/api/version', external: false, raw: true },
    ],
  },
] as const;
