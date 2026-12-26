# Cadence Music — DESIGN.md (V4 De-Slopped Violet & Emerald)

Single-source style contract for `web-share/` (https://cadenceplay.vercel.app, alias https://cadence-share.vercel.app).

## Identity & Direction
- **Product:** Cadence Music — ad-free Android player for music, synced lyrics, video podcasts, and saved libraries (`com.oshostream.music`, currently **`v1.4.31` / build `192`**).
- **Character:** Quiet, tactile, studio-dark, honest. No fake audio players, no duplicate phone carousels, no rainbow gradients, no eyebrow kickers above headings.
- **Logo Mark:** Two-path Play-Wave mark in Violet/Lavender (`#A855F7` / `#C084FC`) everywhere — header, hero 3D glass centerpiece, release disc, `/admin`, `404.html`, and [`api/og.js`](api/og.js). Emerald (`#1ED760`) is reserved strictly for primary actions, live status dots, and keyboard focus rings.

## Palette — Single-Hue Violet-Obsidian (`260°`) + Emerald Action
| Role | Token | Value | Contrast |
|---|---|---|---|
| Canvas | `--color-surface-base` | `#09080e` | Base |
| Elevated | `--color-surface-strong` | `#111018` | Primary surface |
| Panel | `--color-surface-elevated` | `#171521` | Hover / nested panel |
| Raised | `--color-surface-raised` | `#221f30` | Active control |
| Hairline | `--color-hairline` | `rgba(196, 181, 253, 0.14)` | Borders & dividers |
| Ink Primary | `--color-text-primary` | `#ffffff` | `19.95:1` (AAA) |
| Ink Body | `--color-text-body` | `#c4c0d2` | `11.23:1` (AAA) |
| Ink Muted | `--color-text-muted` | `#b3b3b3` | `9.51:1` (AAA) |
| Ink Subtle | `--color-text-subtle` | `#9b96ad` | `6.31–6.99:1` (AA) |
| Brand Violet | `--color-brand-violet` | `#a855f7` | `5.04:1` (AA) |
| Brand Lavender | `--color-brand-lavender` | `#c084fc` | `7.55:1` (AAA) |
| Action Emerald | `--color-brand-mint` | `#1ed760` | `10.40:1` on base (`10.94:1` w/ `#000000`) |

## Typography
- **Display & Body:** `'Plus Jakarta Sans'` (`400`, `500`, `600`, `700`, `800`) — intentionally matches Android `AppFont.PLUS_JAKARTA_SANS`.
- **Technical / Data:** System monospace (`ui-monospace, SFMono-Regular, Menlo, Consolas, monospace`) with `font-variant-numeric: slashed-zero tabular-nums` for versions, build codes, checksums, and timestamps.
- **Rules:**
  - Tracking floor `-0.04em` on display headings.
  - Balanced headings (`text-wrap: balance`) and pretty body paragraphs (`text-wrap: pretty`).
  - Solid ink only — **no `background-clip: text` gradient headlines**.
  - **No kicker/eyebrow chips** directly above `<h1>`/`<h2>` headings.

## Craft Rules
- **Flat tonal hierarchy:** Distinguish sections with surface value steps (`#09080e` → `#111018` → `#171521`) and single hairline dividers — **never nest cards inside cards**.
- **Neutral offset shadows:** Use downward soft dark shadows (`0 24px 56px rgba(0, 0, 0, 0.56)`); **no zero-offset colored neon glows** or conic border spinners.
- **Lean glass & GPU budget:** Reserve `backdrop-blur` strictly for overlays (sticky header, drawer, modal); keep `HeroScene3D` bloom-free (`renderer.render(scene, camera)`) with capped DPR (`1.0` mobile / `1.25` desktop).
- **Touch targets:** Minimum **`44×44px`** on mobile interactive controls.
- **Focus rings:** `outline: 3px solid #1ed760; outline-offset: 3px` on `:focus-visible`.

## Routes & Architecture
- `/` — `AmbientHero` (`HeroScene3D`) → `StudioDeckSection` (single 6-screen interactive showcase) → flat `StickyDeck` → `CapabilitiesAndOrb` → `ReleaseCenterpiece` → `FaqSection` → `SiteFooter`.
- `/download` — Live release manifest, APK direct download (`/download?direct=1`), QR handoff, install steps, SHA-256 copy.
- `/changelog` — Live release notes + GitHub Releases archive.
- `/verify` — Live version verification, SHA-256 checksum, Android App Links (`/.well-known/assetlinks.json`).
- `/admin` — Lazy-loaded React Admin Studio (`AdminPage-*.js`), `noindex, nofollow`, `Cache-Control: no-store`.
- `/api/version`, `/api/config`, `/api/download`, `/api/og`, `/api/share`, `/api/shorten`, `/api/report`, `/api/admin-reports`.
