# Cadence Music — Design System Specification (V5)

See [DESIGN.md](./DESIGN.md) for the locked **Deep Midnight Rose-Copper Studio** token contract, typography hierarchy, strict Zero-Pill policy, and Phase 2 Android unification roadmap.

## Architecture
- **Frontend (`/` `/download` `/changelog` `/verify`):** Vite 6 + React 19 + TypeScript + Tailwind CSS v4 + **Motion (`motion/react`)** + **Lenis** (`lerp: 0.085`).
- **Serverless (`api/*.js`):** Node.js 22 CommonJS functions (`version.js`, `download.js`, `share.js`, `og.js`, `shorten.js`).
- **Single Source of Truth:** `updates/latest.json` feeds `/api/version`, `/download?direct=1`, and Vite `closeBundle` asset copying into `dist/`.
- **Real Assets:** 8 optimized `.webp` screenshots (`web-share/public/screenshots/*.webp`, `456 KB` total).
- **Branded Error Page:** `404.html` (`min-height: 100svh`, real HTTP `404` on unknown paths).

## QA Gate
- `npm run typecheck` passes with `0` errors.
- `npm run build` emits clean `dist/` with all shared files & 8 `.webp` screenshots.
- `node --check` passes on `app.js` and all `api/*.js`.
- Zero `100vh`, `100dvh`, `outline: none`, `outline: 0`, weights `100–300`, or legacy `#1ed760` leaks.
- Verified at `360×800`, `390×844`, `768×1024`, `1024×768`, and `1440×900`.
