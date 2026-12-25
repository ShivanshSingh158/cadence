# Cadence Music — Web Design System Specification

> See [DESIGN.md](./DESIGN.md) for the concise AI-readable style lock and anti-slop rules.

## 1. Architecture & Stack
- **Landing Page (`/`):** Vite 6 + React 19 + TypeScript + Tailwind CSS v4 + **Motion (`motion/react`)** + **Lenis** inertial smooth scroll.
- **Release Hub & Share Cards (`/download`, `/changelog`, `/watch`, `/playlist`, `/album/*`, `/artist/*`, `/api/og`):** Node.js 22 CommonJS serverless functions inside `api/`.
- **Single Source of Truth:** `updates/latest.json` powers `api/version.js`, `api/download.js`, and the Vite `closeBundle` asset copy into `dist/`.
- **Branded Error Page:** `404.html` served at `min-height: 100svh` for unmatched paths (no catch-all SPA rewrite in `vercel.json`).

## 2. Color System — Violet-Obsidian (`260°`)
All dark neutrals share the `260°` hue for visual cohesion, anchored by Cadence's electric-violet Play-Wave emblem (`#A855F7` / `#C084FC`) and Android app primary green (`#1ED760`, matching `Theme.kt`):
- Base canvas: `#07060b`
- Strong card surface: `#111018`
- Elevated surface: `#171521`
- Raised interactive surface: `#221f30`
- Text primary: `#f8f7fc` (`> 19:1` on `#07060b`)
- Text muted: `#a7a3b8` (`> 7.4:1` on `#07060b`, `> 6.6:1` on `#111018`)
- Accent CTA / focus ring: `#1ed760` (`10.6:1` with `#000000` ink)
- Tinted shadows replace raw muddy black shadows (`--shadow-neutral`, `--shadow-violet`, `--shadow-emerald`, `--shadow-orange`, `--shadow-magenta`).

## 3. Typography
- **Primary font:** `'Plus Jakarta Sans'` (400, 500, 600, 700, 800) matching `AppFont.PLUS_JAKARTA_SANS` in `cadence-music/.../Theme.kt`.
- **Forbidden:** `Inter`, thin weights (`100–300`), italics for emphasis.
- **Numbers & Hashes:** `font-variant-numeric: slashed-zero tabular-nums;` + `overflow-wrap: anywhere;` on `code`, SHA-256 digests, and version metadata.

## 4. Key Components & Motion
1. **Ambient Aurora Hero:** Full-bleed `<canvas>` soundwave ribbon backdrop with Pause/Play toggle, live version pill, WordStagger display headline, and Magnetic `Download APK` CTA.
2. **Verifiable Trust Strip & Problem Contrast:** Real, checkable security/release badges (zero invented numbers) plus 3-card friction comparison.
3. **Infinite Tilted Phone Marquee:** 8 real screenshot slots (`public/screenshots/*.webp` → `.png` → branded fallback), pauses cleanly on `:hover`, `:focus-within`, and pointer hold; duplicate clone track carries `aria-hidden="true"` + `inert`.
4. **3D-Lit Play-Wave Orb Bridge:** 120 fps layered CSS/SVG Play-Wave emblem with scroll-linked depth and specular highlight.
5. **Sticky Stacked Deck (5 Film-Grained Cards):** Orange **3D Audio ↔ Video Flip** (clickable + arrow keys + auto-cycle + BorderBeam + locked height), Green **On-Device Stats** (`NumberTicker`), Purple **Looping Canvas & Lyrics**, Magenta **Library & Split-Pill Recents**, Emerald **Taste / Sync Match** (overlapping circles + `NumberTicker`).
6. **Spotlight Bento Grid:** 8 asymmetric tiles with cursor-following sheen (`SpotlightCard`) and uniform `lucide-react` outline icons.
7. **Electric-Violet Staggered Moments Band:** 3 parallax cards at varied heights.
8. **How It Works (3 Steps):** Download → Connect (optional) → Stream & cache.
9. **Glowing Play-Wave Centerpiece + Live Release Panel:** BorderBeam card hydrated live from `/api/version`.
10. **7-Item FAQ Accordion + 4-Column Dark Footer:** Smooth expand/collapse, GitHub-only links, dynamic copyright year.

## 5. QA Checklist
- [ ] `npm run typecheck` passes cleanly.
- [ ] `npm run build` copies `updates/latest.json`, `.well-known/assetlinks.json`, `discovery/*`, `styles.css`, `app.js`, `icon.svg`, and `404.html` into `dist/`.
- [ ] `node --check` passes on `app.js` and all `api/*.js` files.
- [ ] Zero `100vh`, `100dvh`, `outline: none`, `outline: 0`, or font weights `100–300`.
- [ ] Zero horizontal overflow at `360×800`, `390×844`, and `1440×900`.
- [ ] `prefers-reduced-motion: reduce` disables Lenis, canvas loop, BorderBeam sweep, marquee auto-scroll, auto-flip, and parallax.
