# Cadence Music — Web Design System Specification

## 1. Context & Design Intent
Deliver a token-driven, WCAG 2.2 AA design system for **Cadence Music** (`cadenceplay.vercel.app`) that pairs the pure-black editorial rhythm and crisp semantic foundations of our design tokens with Cadence's own electric-violet Play-Wave brand mark (`#A855F7` / `#C084FC`), concise original copy, and compositor-driven scroll motion.

- **Product:** Cadence Music (Android music & podcast player)
- **Primary URL:** `https://cadenceplay.vercel.app` (alias preserved: `https://cadence-share.vercel.app`)
- **Surface:** Marketing site, release hub (`/download`), and shared-content preview cards (`/watch`, `/playlist`, `/album/*`, `/artist/*`, `/e/v/*`, `/s/ch/*`)
- **Writing Tone:** Concise, confident, clutter-free, direct. Never imitate competitor taglines; speak to the habit ("Same clean habit. None of the clutter.").

---

## 2. Design Tokens & Foundations
All component rules **must** reference semantic CSS custom properties (`--color-*`, `--space-*`, `--radius-*`, `--font-*`, `--motion-*`) rather than raw hex values. Raw values **must** live only in `:root`.

### Color Tokens
| Semantic Token | Value | Purpose |
|---|---|---|
| `--color-surface-base` | `#000000` | Primary page & footer canvas |
| `--color-surface-strong` | `#121212` | Secondary cards, FAQ rows, release panel |
| `--color-surface-raised` | `#222326` | Interactive surfaces, chips, hover fill, phone shell |
| `--color-text-primary` | `#ffffff` | Primary headings, labels, body emphasis |
| `--color-text-secondary` | `#1ed760` | Accent highlights, active states, primary CTA fill |
| `--color-text-inverse` | `#919496` | Muted metadata, subtitles, footer links (6.8:1 on `#000000`, 6.0:1 on `#121212`) |
| `--color-on-accent` | `#000000` | Text/icons rendered on `--color-text-secondary` (10.6:1 contrast) |
| `--color-brand-violet` | `#a855f7` | Cadence Play-Wave logo upper path & ambient glow |
| `--color-brand-lavender` | `#c084fc` | Cadence Play-Wave logo lower path & secondary highlight |
| `--color-band-orange` | `#c93b0b` | Showcase band: audio ↔ video podcast switcher |
| `--color-band-violet` | `#5b2be0` | Showcase band: Canvas & synced lyrics |
| `--color-band-magenta` | `#ad0c76` | Showcase band: unified Library & split-pill Recents |
| `--color-band-emerald` | `#006e50` | Showcase band: stats & high-bitrate playback |
| `--color-focus-ring` | `#1ed760` | Keyboard `:focus-visible` outline (`3px`, offset `3px`) |

### Typography Tokens
- `--font-family-primary`: `'SpotifyMixUI'` (falls back gracefully to `'Plus Jakarta Sans'`, `'Inter'`, `SpotifyMixUI-Arab`, `DevanagariFallback`, `sans-serif`)
- Scale:
  - `--font-size-xs`: `12px`
  - `--font-size-sm`: `13.33px`
  - `--font-size-md`: `14px`
  - `--font-size-base`: `16px` (`--font-size-lg`: `16px`)
  - `--font-size-xl`: `18px`
  - `--font-size-2xl`: `20px`
  - `--font-size-3xl`: `24px`
  - `--font-size-4xl`: `32px`
  - Display hero (responsive fluid): `clamp(36px, 6.2vw, 68px)`

### Spacing Scale Tokens
`--space-1: 1px` · `--space-2: 4px` · `--space-3: 6px` · `--space-4: 8px` · `--space-5: 10px` · `--space-6: 12px` · `--space-7: 16px` · `--space-8: 20px`

### Radius & Motion Tokens
- `--radius-xs: 6px` · `--radius-sm: 48px` · `--radius-md: 50px` · `--radius-lg: 500px` · `--radius-xl: 9999px`
- `--motion-duration-instant: 150ms` · `--motion-duration-fast: 200ms`
- Scroll-driven animations **must** be wrapped in `@supports ((animation-timeline: ...) and (animation-range: ...))` with progressive JS fallback when unsupported, and **must** honor `prefers-reduced-motion: reduce`.

---

## 3. Component Rules (States & Interactions)
Every interactive component **must** define `default`, `hover`, `focus-visible`, `active`, `disabled`, `loading`, and `error` states:

- **Buttons (`.btn`, `.btn-primary`, `.btn-secondary`):**
  - Minimum touch target `>= 48px` height (`>= 24x24` WCAG 2.5.8).
  - Keyboard: native `<a>` / `<button>` (`Enter` and `Space` where applicable).
  - `focus-visible`: `3px solid var(--color-focus-ring)` with `3px` offset.
  - `disabled` / `[aria-disabled="true"]`: reduced opacity, pointer disabled, remains readable.
  - `loading` (`[data-state="loading"]`): subtle inline spinner / muted copy without layout shift.
  - `error` (`[data-state="error"]`): explicit fallback message with retry link.
- **Sticky Shrinking Header (`.topbar`):**
  - Uses CSS scroll-driven `scroll(block root)` over `0px 140px` to smoothly compact height and increase backdrop opacity, plus a `scaleX(0→1)` scroll progress bar (violet → lavender → green).
  - Sets `scroll-padding-top` on `html` so keyboard-focused elements are never hidden behind the header (WCAG 2.4.11).
- **Phone Showcase Fan (`.phone-fan`):**
  - Uses `view-timeline: --phone-fan` with staggered `translateY` parallax on compositor `transform` only, clipped via `overflow: clip`.
  - Falls back to `IntersectionObserver` + passive scroll listener on browsers without scroll-driven animation support.
  - Horizontal touch scroll on mobile uses `touch-action: pan-x pan-y` so vertical page scrolling is never blocked.
- **FAQ Accordion (`.accordion details`):**
  - Native `<details>` + `<summary>` (never put `<h1>–<h6>` inside `<summary>`).
  - Animated `::details-content` using `interpolate-size: allow-keywords`, `contain: layout`, and `transition-behavior: allow-discrete`.
  - Marker icon sits directly **before** the summary text via `::before` and rotates on `[open]`.

---

## 4. Accessibility Acceptance Criteria (Testable)
- **Pass/Fail — Landmarks:** Exactly one `<main>`, distinguishable `aria-label` on each `<nav>`, single `<header>` and `<footer>`.
- **Pass/Fail — Skip Link:** First focusable element is a visible-on-focus skip link targeting `<h1 id="main-heading" tabindex="-1">`.
- **Pass/Fail — Contrast:** Primary text (`#ffffff` on `#000000` = `21:1`), muted text (`#919496` on `#000000` = `6.8:1`, on `#121212` = `6.0:1`), CTA (`#000000` on `#1ed760` = `10.6:1`) — all exceed WCAG 2.2 AA `4.5:1`.
- **Pass/Fail — Focus Visible:** Every link, button, and `<summary>` shows a high-contrast `3px` outline on keyboard `:focus-visible`.
- **Pass/Fail — Reduced Motion:** Enabling `prefers-reduced-motion: reduce` disables parallax, progress scaling, equalizer pulse, and accordion transitions.

---

## 5. Anti-Patterns & Prohibited Implementations
- Do **not** use raw hex values inside component CSS rules (only inside `:root`).
- Do **not** nest heading tags (`<h2>–<h6>`) inside `<summary>`.
- Do **not** copy third-party brand logos, stripes, or copyrighted font files.
- Do **not** hijack vertical page scrolling with `touch-action: none`.
- Do **not** ship placeholder buttons without explicit `disabled`/`loading`/`error` state styles.

---

## 6. QA Checklist
- [ ] All `:root` tokens declared once and referenced semantically everywhere.
- [ ] Header shrinks smoothly on scroll and keeps focused links unobstructed.
- [ ] 5-phone fan animates cleanly via `view-timeline` (and JS fallback works).
- [ ] Cadence Play-Wave logo (`#A855F7` / `#C084FC`) is prominent in header, hero, glowing centerpiece, and footer.
- [ ] `/api/version` live hydration updates version pill, APK size, release date, and changelog dynamically.
- [ ] `index.html`, `/download`, `/styles.css`, `/app.js`, `vercel.json`, and `assetlinks.json` pass validation cleanly.
