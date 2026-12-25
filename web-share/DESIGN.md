# Cadence Music — DESIGN.md (V5 Midnight Rose-Copper Studio)

Single-source style contract for `web-share/` (`https://cadenceplay.vercel.app`, alias `https://cadence-share.vercel.app`).

## Identity & Direction
- **Product:** Cadence Music — ad-free Android player for music, synced lyrics, video podcasts, and saved libraries.
- **Character:** Quiet, tactile, nocturnal, studio-crafted. Zero Spotify green copy, zero rainbow decks, zero template pills.
- **World:** Late-night listening room bathed in warm rose-copper studio light over obsidian glass.
- **Signature Details:**
  - Persistent `72px` left-side vertical chapter rail (`00–05`) on desktop + slide-in left drawer on mobile.
  - One-shot glyph-scramble display headline (`"Sound, without the noise."`).
  - Full-width hairline principle rows with a single luminous rose-copper sliding highlight bar (`layoutId`).
  - Music-native 6-mode interactive Studio Listening Deck (`Audio`, `Video`, `Lyrics`, `Offline`, `Queue`, `Stats`).
  - Pinned horizontal scroll-driven timeline of **real verified releases** (`v1.4.13` → `v1.4.26`).
  - Colossal edge-to-edge `CADENCE MUSIC` wordmark rising inside a glowing rose-copper arch.

## Palette — Single-Hue Warm Midnight Obsidian (`~325°`)
| Role | Token | Value | Contrast |
|---|---|---|---|
| Canvas | `--bg-canvas` | `#09070a` | Base |
| Elevated | `--bg-elevated` | `#110d13` | Subtle deck surface |
| Surface | `--bg-surface` | `#18121b` | Hovered control |
| Hairline | `--line-subtle` | `rgba(248, 224, 236, 0.08)` | Quiet structure |
| Line Default | `--line-default` | `rgba(248, 224, 236, 0.14)` | Controls & frames |
| Line Active | `--line-strong` | `rgba(244, 114, 182, 0.36)` | Hover & active edge |
| Text Primary | `--ink-primary` | `#f8f4f6` | `> 19:1` |
| Text Secondary | `--ink-secondary` | `#cfc5cc` | `> 11.5:1` |
| Text Muted | `--ink-muted` | `#9a8f98` | `> 6.0:1` |
| Accent Rose | `--accent-rose` | `#f472b6` | Signature highlight |
| Accent Copper | `--accent-copper` | `#fb923c` | Warm gradient partner |
| On Accent | `--on-accent` | `#09070a` | `> 8.8:1` |

## Typography (Strictly 2 Families)
- **Display & Body:** `'Plus Jakarta Sans'` (`400`, `500`, `600`, `700`, `800`) — matches Android `AppFont.PLUS_JAKARTA_SANS`.
- **Indices, Meta, Hashes:** `'JetBrains Mono'` (`400`, `500`, `600`) with `font-variant-numeric: slashed-zero tabular-nums`.
- **Forbidden:** thin weights (`100–300`), `100vh`/`100dvh` (use `100svh`), `outline: none`, `outline: 0`.

## Strict Zero-Pill Policy
- Hairline borders (`6px–10px` radius) for buttons & actions with a `5px` glowing dot and arrow (`• DOWNLOAD APK →`).
- Underline `layoutId` indicators for active tabs.
- Plain monospace middot-separated metadata (`v1.4.26 · 40.2 MB · ANDROID 8.0+`).
- Circles reserved strictly for the 4 closing Action Dock buttons and `5px` indicator dots.

## App ↔ Website Unification Roadmap (Phase 2 — Android)
Zero APK edits during Phase 1 web deploys. When preparing the next APK release (`AGENTS.md` workflow):
1. Add optional **Studio Rose-Copper** preset to `cadence-music/app/src/main/kotlin/com/music/echo/ui/theme/Theme.kt`.
2. Update `SongCardRenderer.kt` fallback glow to `#F472B6` → `#FB923C`, draw the two-path Play-Wave mark, and add `cadenceplay.vercel.app` footer.
3. Add `"What's new"` action to `UpdateNotificationHelper.kt` opening `https://cadenceplay.vercel.app/changelog`.
4. Add `Changelog`, `Verify & App Links`, and `Website` rows to `AboutScreen.kt`.
5. Keep all outbound share links on `https://cadenceplay.vercel.app/*` + optional QR code share sheet.
