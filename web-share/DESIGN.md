# Cadence Music — DESIGN.md

Single-source style contract for `web-share/` (`https://cadenceplay.vercel.app`, alias `https://cadence-share.vercel.app`). Any future UI edit or AI agent change must follow these rules.

## Direction
- **Product:** Cadence Music — ad-free Android client for music, synced lyrics, looping Canvas, video podcasts, Spotify & YouTube Music sync, and local Room-indexed stats.
- **Character:** Calm, crisp, tactile, zero clutter.
- **World:** Late-night listening room — deep violet-obsidian (`260°`) surfaces with warm studio card accents and crisp emerald play indicators.
- **Signature:** The two-path Cadence Play-Wave mark (`#A855F7` / `#C084FC`) and the tactile Audio ↔ Video glass flip card.
- **Moments:** Color and visual richness live inside the **sticky showcase deck**, **phone marquee**, **Bento feature cards**, and **electric-violet moments band**. Navigation and page chrome stay quiet.

## Palette — Single-Hue Violet-Obsidian (`260°`)
| Role | Token | Value | Notes |
|---|---|---|---|
| Canvas | `--color-surface-base` | `#07060b` | Page & footer background |
| Surface | `--color-surface-strong` | `#111018` | Release panel, FAQ rows, trust cards |
| Elevated | `--color-surface-elevated` | `#171521` | Hovered panels, mobile drawer |
| Raised | `--color-surface-raised` | `#221f30` | Phone shell, chips, secondary controls |
| Hairline | `--color-hairline` | `rgba(196, 181, 253, 0.14)` | Subtle borders |
| Text Primary | `--color-text-primary` | `#f8f7fc` | Headings & primary labels (`> 19:1`) |
| Text Muted | `--color-text-muted` | `#a7a3b8` | Metadata & subtitles (`> 7.4:1` on base, `> 6.6:1` on surface) |
| Accent CTA | `--color-text-secondary` | `#1ed760` | Primary download CTA, active indicator, focus ring |
| On Accent | `--color-on-accent` | `#000000` | Text/icons on `#1ed760` (`10.6:1`) |
| Play-Wave Upper | `--color-brand-violet` | `#a855f7` | Emblem upper curve & subtle glow |
| Play-Wave Lower | `--color-brand-lavender` | `#c084fc` | Emblem lower curve & highlight |

### Editorial Card Palette (Moments Only)
- Orange (Podcasts Audio ↔ Video): `#c93b0b` → `#e85d26`
- Green (On-Device Stats): `#3d7a00` → `#5da300`
- Violet (Looping Canvas & Lyrics): `#5b2be0` → `#7d54ff`
- Magenta (Library & Split-Pill Recents): `#a10b6e` → `#db1f93`
- Emerald (Taste / Sync Match): `#006e50` → `#009a70`
- Electric Violet (Staggered Moments Band): `#3c0cf0` → `#4e22ff`

### Tinted Elevation Shadows (Never Raw Muddy Black)
- `--shadow-neutral: 0 24px 56px rgba(24, 16, 48, 0.56)`
- `--shadow-violet: 0 26px 60px rgba(91, 43, 224, 0.34)`
- `--shadow-emerald: 0 26px 60px rgba(0, 110, 80, 0.30)`
- `--shadow-orange: 0 26px 60px rgba(201, 59, 11, 0.30)`
- `--shadow-magenta: 0 26px 60px rgba(173, 12, 118, 0.28)`

## Typography
- **Primary font:** `'Plus Jakarta Sans'` (weights `400`, `500`, `600`, `700`, `800`) — matches Android `AppFont.PLUS_JAKARTA_SANS` in `Theme.kt`.
- **Forbidden weights:** `100`, `200`, `300`.
- **Numeric rules:** `font-variant-numeric: slashed-zero tabular-nums` on checksums, version numbers, sizes, and animated counters.
- **Wrapping:** `overflow-wrap: anywhere` on `code`, SHA-256 hashes, and long metadata tokens.
- **Quotes:** `hanging-punctuation: first` on editorial pull quotes.

## Layout & Spacing Rules
- 4px base grid (`4, 8, 12, 16, 20, 24, 32, 40, 48, 64, 80, 96`).
- Use `min-height: 100svh` (never `100vh` or `100dvh`).
- Highlight bleed (`margin-inline: -10px; padding-inline: 10px`) on hover/active nav & drawer links.
- Eased multi-stop gradients (5–6 stops) for dark scrims and marquee edge masks (zero banding).
- Group opacity on composite elements so overlapping layers never turn muddy during fade-in.
- Nested radii: inner radius = outer radius − padding (min `6px`).

## Motion & Micro-Interactions
- Primary engine: **`motion` (`motion/react`)** + CSS keyframes + **Lenis** inertial scroll (`lerp: 0.09`).
- Compositor-only properties (`transform`, `opacity`, `clip-path`). No animating `width`, `height`, `top`, `left`, or large blurs continuously.
- Owned primitives (`src/components/ui/`):
  - `BorderBeam`: traveling rim light reserved strictly for the Audio↔Video frosted glass card and Live Release Panel.
  - `NumberTicker`: live count-up for Stats (`92,876`) and Taste Match (`87%`).
  - `BlurFade`: subtle scroll-up wrapper reveal.
  - `SpotlightCard`: cursor-following radial sheen inside Bento tiles (fine pointers only).
  - `TiltCard`: subtle `±6deg` spring tilt on interactive visuals.
  - `MagneticButton`: gentle `±6px` pull on the desktop primary `Download APK` pill.
  - `WordStagger`: understated hero headline rise.
- `prefers-reduced-motion: reduce` disables Lenis, ambient `<canvas>` loop, marquee auto-scroll, auto-flip, BorderBeam sweep, and parallax.

## Accessibility & Anti-Slop Checklist
- Never use `outline: none` or `outline: 0`. Global `:focus-visible` ring: `3px solid #1ed760`, offset `3px`.
- Skip link targeting `<h1 tabindex="-1">`.
- Duplicated marquee clones carry `aria-hidden="true"` and `inert`.
- Live announcements via `role="status" aria-live="polite"`.
- Zero emojis inside UI chrome/labels — use crisp `lucide-react` outline icons at uniform stroke (`1.85`).
- Zero fake testimonials, fake download counts, or unverified claims.
- Zero hype words ("supercharge", "seamless", "magic", "revolutionize", "game-changing") and no exclamation marks in UI copy.
- No meteors, shooting sparkles, matrix rain, rainbow text, or generic SaaS vector illustrations.
- No catch-all SPA rewrite in `vercel.json` — unknown paths must return HTTP `404` with branded `404.html`.

## App ↔ Website Unification Roadmap (Next Android Release)
No APK edits are made during web-only deploys. Apply these 5 safe steps in `cadence-music/` during your next app update:
1. **Unify `SongCardRenderer.kt`:** Align fallback brand glow to `#A855F7` / `#C084FC` and draw the two-path Play-Wave mark on exported 9:16 share cards.
2. **Share Sheet Consistency:** Ensure song, album, artist, playlist, and podcast shares emit `https://cadenceplay.vercel.app/*` links so every share renders the ambient frosted web card (`api/share.js`) and Violet-Obsidian OG preview (`api/og.js`).
3. **In-App Update Dialog Sync:** Match the website’s `#07060b` / `#111018` / `#1ed760` palette and add a `"View full changelog"` action pointing to `https://cadenceplay.vercel.app/changelog`.
4. **App Links Health Shortcut:** Add a row under Settings → About linking to `https://cadenceplay.vercel.app/verify` to guide users through Android *Open by default → Add links*.
5. **QR Code Share Option:** Optional QR code on playlist/song share sheets encoding the `cadenceplay.vercel.app` link for instant phone-to-phone sharing.
