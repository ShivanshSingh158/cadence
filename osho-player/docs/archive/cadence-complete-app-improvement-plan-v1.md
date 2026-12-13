# Cadence complete app improvement plan

**Status:** Source-verified implementation report. No application code is changed by this document.

**Audit date:** 12 December 2026

**Report revision:** 13 December 2026, expanded with complete module coverage, surface-level skeleton specifications, motion ownership, latency controls and release gates. This revision does not change the verified finding count.

**Scope:** Cadence Android app: navigation, player, Home, Search, Library, detail screens, recommendations, transcript, sponsor skipping, audio settings, queue, sharing, account surfaces, accessibility, performance, architecture and verification.

## Executive decision

Cadence does not need another cosmetic layer over the current structure. It needs five foundation fixes first:

1. Make Home deterministic and atomic so a refresh does not rotate the whole page, punish visible content as "soft skipped" or republish several incomplete shelves.
2. Make playback start from the cached or selected item immediately, then enrich metadata in the background. The first audible frame should not wait for transcript, sponsor, chapter, waveform, recommendation and prewarm work.
3. Replace the mixed detail stack, local modal flags and separate player state with one typed, restorable navigation and presentation stack.
4. Treat transcript provenance as product data. Description text and voice-activity placeholders must never be presented or persisted as a transcript.
5. Standardise the interaction system: one row, one collection header, one sheet contract, one motion owner, one content inset, one feedback owner and one set of touch-target rules.

The visual result should feel quieter and more focused, with Spotify-like speed in the sense of predictable playback and continuity, not with a wall of controls. The app should expose a small common path and keep technical audio, recommendation and diagnostic controls behind progressive disclosure.

## What this report contains

This is a standalone report. It retains the useful parts of the earlier 84-finding audit, verifies current code, refines claims that have become stale and adds the missing systems-level findings. It contains:

- 84 legacy findings with a current disposition.
- 220 additional verified architecture, interaction, playback, data, accessibility and quality findings.
- 304 total findings.
- Detailed target specifications for the highest-risk flows.
- A full Cadence Quiet Premium visual blueprint covering theme, type, color, spacing, components, modals, alignment, code migration and visual acceptance.
- Exact playlist and channel card anatomy, three-dot placement, action economy, mini-player and full-player cleanup, large-text behavior and responsive acceptance criteria.
- A module-by-module remaining-work matrix covering every tab, detail route, player surface, sheet, account screen, startup state, widget and external entry point.
- A complete skeleton system with final-shape artwork and text geometry for every pending surface, plus transition, reduced-motion and accessibility rules.
- A Compose runtime, image, data, playback and startup optimization plan with surface-level latency budgets and industry release gates.
- A phased implementation plan, performance budgets, test matrix and release metrics.
- Source locations for every problem area.

The count is not a padding target. Every current-code finding identifies an affected area, the user or engineering effect, a proposed senior-level solution and an acceptance condition. Source-only findings are not presented as measured device failures. No emulator or physical device was available during this audit, so motion smoothness, touch target bounds, cold-start latency, audio output and gesture conflicts still require device verification.

## Priority summary

| Priority | Meaning | Release rule |
| --- | --- | --- |
| P0 | Data loss, consent, destructive migration or a release-blocking trust failure. | Fix before any build is distributed. |
| P1 | Wrong playback, unstable primary content, unreachable workflow, playback failure or major access barrier. | Fix before the next public release. |
| P2 | Recurring friction, misleading UI, inconsistent state or a meaningful performance cost. | Fix in the UI and reliability programme. |
| P3 | Polish, maintenance and future-proofing. | Schedule after P0-P2 regression coverage exists. |

### Highest-value sequence

| Order | Outcome | Why it comes first | Primary evidence |
| --- | --- | --- | --- |
| 1 | Data-choice and account merge safety | A defensive sheet dismissal must never start a destructive merge. | `AuthScreens.kt:1028-1052`, `MainActivity.kt:870`, `MainViewModel.kt:596` |
| 2 | Stable Home snapshot protocol | Current refresh clears several caches, marks visible items, advances the epoch and publishes many partial states. | `MainViewModel.kt:929-998`, `MainViewModel.kt:1174-1198`, `RecommendationEngine.kt:1924-1945`, `RecommendationEngine.kt:2268-2749` |
| 3 | Fast playback path | Selection is set immediately but buffering starts before media resolution and media commands are issued late. | `PlayerController.kt:1377`, `PlayerController.kt:1403-1416`, `PlayerController.kt:1528-1531` |
| 4 | Typed navigation and one motion owner | The manual detail stack, modal booleans and multiple transform owners create a brittle presentation model. | `MainActivity.kt:350-397`, `MainActivity.kt:529-556`, `MainActivity.kt:583-650`, `MainActivity.kt:742-800` |
| 5 | Transcript provenance and quote search | Descriptions and synthetic VAD passages are currently persisted as transcripts. | `TranscriptRepository.kt:115-137`, `TranscriptRepository.kt:279-327`, `MediaProcessingUtils.kt:291-356` |
| 6 | Sponsor event slot | The five-second skip banner lives inside the scrubber stack and changes nearby geometry. | `MiniPlayerAndSheet.kt:2080-2116`, `PlayerController.kt:960-979` |
| 7 | Shared component contracts | One-line rows, 36 dp chips, unowned insets and non-bounded sheets spread the same defects across screens. | `OshoDesignKit.kt:1421-1524`, `OshoDesignKit.kt:1741-1812`, `OshoDesignKit.kt:2874-2906` |
| 8 | Search and recommendation quality | Source-tier boosts, internal labels and broad cache invalidation weaken relevance and explainability. | `MainViewModel.kt:1766-1775`, `MainViewModel.kt:1927-1969`, `RecommendationEngine.kt:2287-2749` |
| 9 | Share and media URL cleanup | Public links expose metadata, use legacy routes and can exceed useful length. | `ShareLinkBuilder.kt:161-215`, `AndroidManifest.xml:44-52` |
| 10 | Performance and device proof | The codebase has unit tests but no device UI, macrobenchmark or accessibility automation in this checkout. | `app/src/test`, absence of `app/src/androidTest` and benchmark module |

## Experience target

The target experience is a calm listening app, not a dashboard of audio engineering controls. The common path should be:

```text
Select content -> player opens -> audible first frame -> artwork and title settle
-> queue, transcript and recommendations enrich progressively
```

The user should never wonder whether the app is loading, replaying the last item, refreshing Home, searching remotely, opening a detail page or showing an unrelated message. Every visible transition should preserve context: selected tab, scroll position, filter, query, queue source, playback position and modal parent.

### Product principles

1. **Playback before metadata.** Audio is the primary promise. Decorative or analytical processing cannot delay the first play command.
2. **Stable context.** Refresh and enrichment may change one slot, but not the order of unrelated content or the user's scroll position.
3. **One action, one meaning.** Play, preview, resume, queue, bookmark, follow and save must have one label and one result everywhere.
4. **Progressive disclosure.** Common controls stay visible. Technical audio settings, diagnostics and source explanations live in an Advanced section.
5. **Visible truth.** If a transcript is unavailable, say so. Never turn a description or a VAD placeholder into fake timed speech.
6. **Source transparency in listener language.** Say "Because you follow this channel" or "From Acme Podcast", not "Tier 0 Trusted Source".
7. **Accessibility is part of state.** Disabled, selected, loading, buffering, skipped and unavailable states need semantic names, not only visual styling.
8. **No accidental motion.** Motion indicates spatial change, never decorates a press by combining scale, pop, translation, fade and haptic feedback.

## Evidence scope and confidence

| Confidence | Evidence type | Treatment |
| --- | --- | --- |
| High | Direct source control flow, persisted schema, static dimensions and explicit state transitions. | Finding can be implemented from this report. |
| Medium | Source-derived interaction or performance risk without runtime measurement. | Implement with a device test that can falsify the design. |
| Device required | Motion smoothness, actual bounds, audio latency, image decoding, TalkBack order and gesture recognition. | Track as an acceptance gate, not as a proven current failure. |

### Source map

The issue register uses these short names. Line numbers refer to the audited source snapshot and should be rechecked after the first structural patch.

| Short name | File |
| --- | --- |
| `MA` | `app/src/main/java/com/oshostream/app/MainActivity.kt` |
| `APP` | `app/src/main/java/com/oshostream/app/OshoStreamApp.kt` |
| `VM` | `app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt` |
| `PC` | `app/src/main/java/com/oshostream/app/player/PlayerController.kt` |
| `RE` | `app/src/main/java/com/oshostream/app/data/local/RecommendationEngine.kt` |
| `TR` | `app/src/main/java/com/oshostream/app/data/remote/TranscriptRepository.kt` |
| `MPU` | `app/src/main/java/com/oshostream/app/data/local/MediaProcessingUtils.kt` |
| `YT` | `app/src/main/java/com/oshostream/app/data/remote/YouTubeSpokenClient.kt` |
| `DK` | `app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt` |
| `MP` | `app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt` |
| `HOME` | `app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt` |
| `SEARCH` | `app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt` |
| `LIB` | `app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt` |
| `DETAIL` | `app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt` |
| `PLAYLIST` | `app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt` |
| `MIX` | `app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt` |
| `SHARE` | `app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt` |
| `LINK` | `app/src/main/java/com/oshostream/app/ui/util/ShareLinkBuilder.kt` |
| `THEME` | `app/src/main/java/com/oshostream/app/ui/theme/Theme.kt` |
| `ENT` | `app/src/main/java/com/oshostream/app/data/local/Entities.kt` |
| `DAO` | `app/src/main/java/com/oshostream/app/data/local/OshoDao.kt` |

### Measured source baseline

| Signal | Current observation | Interpretation |
| --- | --- | --- |
| Large files | `MiniPlayerAndSheet.kt` 6,226 lines; `MainViewModel.kt` 4,913; `YouTubeSpokenClient.kt` 4,522; `RecommendationEngine.kt` 4,294; `HomeScreen.kt` 3,986; `OshoDesignKit.kt` 3,946; `LibraryScreen.kt` 3,723; `PlayerController.kt` 3,622. | Too many responsibilities per file make state ownership, review, testing and incremental Compose changes expensive. |
| Styling drift | Earlier source scan found 165 single-value rounded shapes, 476 direct font-size assignments across 29 sizes and 93 eight-digit color literals across 53 values. | Tokens exist, but adoption is incomplete. The fix is not more token declarations; it is call-site migration and lint rules. |
| Home publication | Cache, disk snapshot, catalog and recommendation callbacks repeatedly write `_recommendations`. | The feed can visibly reorder several times during one load. |
| Player startup | `isBuffering = true` before controller, media and progress resolution; `setMediaItem`, `prepare` and `play` occur later. | Loading feedback precedes the first media command and does not represent what is happening. |
| Transcript truth | Description text and VAD labels are stored through the same `TranscriptCacheEntity` as captions. | UI cannot distinguish real captions from synthetic content. |
| Test surface | Only JVM tests exist under `app/src/test`; no `androidTest`, macrobenchmark or screenshot test module was found. | Critical device behavior is currently protected by manual inspection only. |

## Root causes

### R1. Presentation state is split across incompatible owners

Navigation exists as a manual `detailStack`, a pager tab, several local `show...` booleans and independent ViewModel state. Back priority is hardcoded. This causes duplicate histories, lost parent tabs, overlays that disagree with the visible top surface and detail destinations that can be covered by later draws. Evidence: `MA:350-397`, `MA:529-545`, `MA:637-739`, `MA:742-800`.

**Decision:** introduce a typed `AppRoute` and `OverlayRoute` stack with `mainTab`, arguments, previous scroll key and restoration. A single navigator owns push, pop, replace and deep-link normalization.

### R2. Home is treated as a live workbench rather than a committed feed

`loadHome()` cancels and restarts, loads memory and disk caches, applies a two-minute rotation, publishes initial and partial recommendations, and later persists a final snapshot. `refreshHome()` adds destructive cache clearing and soft-skip penalties. Evidence: `VM:929-998`, `VM:1174-1198`, `RE:1924-1945`, `RE:2268-2749`.

**Decision:** separate `HomeSnapshot`, `HomeRefreshIntent` and `HomePublication`. A refresh replaces only eligible discovery slots and commits one new snapshot atomically. Partial publication is allowed only into pre-reserved placeholders with stable item IDs and must never reorder the committed feed.

### R3. Player selection and player readiness are conflated

The UI state changes to the selected episode immediately, but media resolution, controller acquisition, progress lookup and source preparation are serialized before the player receives media. Sponsor and recommendation work follow playback, which is the right direction, but the first-frame path is still too broad. Evidence: `PC:1266-1416`, `PC:1528-1535`, `PC:1617-1637`, `PC:1981-1991`.

**Decision:** split `selectedItem` from `playableItem` and `audibleSession`. Show the selected title immediately, delay the formal buffering overlay by 250 ms, issue a cached media command first, and attach secondary metadata after the first audible frame.

### R4. Shared components expose minimum contracts instead of enforcing them

`OshoUnifiedMediaRow` hardcodes a one-line title. `OshoSelectableChip` has a 36 dp minimum. `OshoBottomSheet` provides a scrolling column but no fixed header/footer contract. Those choices propagate to many screens. Evidence: `DK:1421-1524`, `DK:1741-1812`, `DK:2874-2906`.

**Decision:** make the shared component the only place that defines title lines, trailing-action limits, minimum heights, selected semantics and sheet insets.

### R5. Source identity is inferred from string prefixes

Slug prefixes such as `ytv:`, `ytch:`, `rss:`, `rss_ep:` and `mix:` are used across playback, search, recommendation and sharing. The app lacks a first-class `ContentRef` that carries kind, provider, stable ID, parent ID and source URL. Evidence: `PC:1618-1620`, `VM:1549-1553`, `VM:2249-2270`, `LINK:255-307`.

**Decision:** introduce a serializable `ContentRef` and migrate at boundaries. Keep legacy slug parsing only in an adapter with exhaustive tests.

### R6. Errors are strings and success is inferred from partial state

Search providers catch failures into empty lists, player errors become transient global messages, and offline refresh actions are encoded as booleans. Evidence: `VM:1986-2144`, `PC:666-693`, `MA:399-410`, `VM:1658`.

**Decision:** use typed `LoadState<T>` and `AppError` variants throughout. A failure must preserve prior valid data and expose Retry, stale time and source scope.

### R7. Performance work lacks budgets and release gates

The app has optimization code, baseline profile assets and prefetching, but no end-to-end proof for first frame, Home stability, image load or recommendation latency. Evidence: `HOME:1171-1199`, `APP:225-243`, `PC:1981-1991`, test tree.

**Decision:** adopt budgets and block releases on macrobenchmark, Compose UI and accessibility regression results.

## Global interface system

### Layout and density

| Contract | Target |
| --- | --- |
| Screen gutter | 16 dp on phones, 24 dp when width is at least 600 dp, one named inset supplied by the route scaffold. |
| Section gap | 24 dp between major shelves; 12 dp between a heading and its content; 8 dp between repeated rows. |
| Main row | 72 dp minimum, 84 dp preferred when two title lines or a second metadata line is needed. |
| Compact row | 56 dp only for settings or non-media list items, never for a talk title that can wrap. |
| Touch target | 48 x 48 dp for every interactive icon or text action, including visible 24 dp icons. |
| Chip | 40 dp minimum visual height and 48 dp semantic target; 36 dp is not acceptable as the default. |
| Bottom content inset | One scaffold-owned value derived from the measured mini player plus navigation bar, never a repeated 148 dp literal. |

### Type hierarchy

| Role | Target | Rule |
| --- | --- | --- |
| Page title | 24 sp, semibold | One per destination; no screen-specific override unless it is a hero title. |
| Hero title | 28-32 sp, bold, maximum three lines | Only collection identity, never metadata or action labels. |
| Section title | 17-18 sp, semibold | Same component everywhere. |
| Item title | 15-16 sp, medium or semibold | Up to two lines in media rows; up to three in detail headers. |
| Metadata | 12-13 sp, regular or medium | One meaningful line; never used for essential instructions. |
| Micro badge | 10-11 sp, bold | Only for short status, not internal ranking tiers. |
| Numeric time | 12-13 sp tabular | Stable width while ticking. |

### Color and contrast

1. Keep white as the primary call-to-action fill and obsidian as `onPrimary`, which is now correctly paired in the theme.
2. Increase secondary and tertiary text only where contrast is measured against the actual surface. Alpha-blended text must pass 4.5:1 for body and 3:1 for essential non-text indicators.
3. Use semantic colors for success, warning, destructive and offline states. Do not use amber as a general accent when it could mean a warning.
4. Do not communicate selection with fill alone. Pair it with a label, selected semantics and a stable indicator.
5. Images must never be the only carrier of source, current state or availability.

### Shape families

| Family | Radius | Usage |
| --- | --- | --- |
| Control | 8 dp | Buttons, compact rows, chips only if the component contract says pill. |
| Artwork | 8 dp | Talk or video thumbnail. |
| Card | 12 dp | Page-level content cards; never nested inside another card. |
| Collection | 16 dp | Large collection artwork and identity surfaces. |
| Person | Circle | Channel avatar or profile image. |
| Sheet | 24 dp top corners | Modal sheets and player stage. |

The outer clip, image clip, border and overlay must all use the same shape for one component.

### Motion rules

| Interaction | Standard duration | Reduced-motion behavior |
| --- | --- | --- |
| Press feedback | 90-120 ms, scale no lower than 0.97 | Color or alpha only. |
| State crossfade | 120-160 ms | Instant crossfade. |
| Sheet open | 240-280 ms | Fade only. |
| Sheet close | 180-220 ms | Fade only. |
| Player open | 280 ms single vertical translation and fade | Fade only. |
| Player close | 220 ms single vertical translation and fade | Fade only. |
| Tab content switch | 150-200 ms | No scale. |

Use one `MotionPreferences` state derived from system animator duration scale, accessibility settings and local override. One transition owner should animate the route or overlay. Content inside the route must not independently scale during the same navigation.

### Component contracts

#### Media row

Required slots: 56 dp artwork, two-line title, one metadata line, optional progress, maximum one primary trailing action and one More action. The entire row opens the primary destination. A trailing Play starts playback without opening detail. A trailing More must have a 48 dp target and a full accessibility label.

#### Collection header

Required slots: artwork, content type, title, creator or source, count or runtime, primary action and optional Follow/Share. Action order is Play or Resume first, then Follow, Save, Download and More. Do not change the main button label based on an unrelated queue.

#### Modal sheet

Required structure: fixed drag handle and title, optional subtitle, one bounded lazy body, optional fixed footer, IME padding, navigation-bar padding and one dismiss reason. Destructive actions require an explicit confirm callback. A swipe or system Back is always a dismissal, never a commit.

#### Feedback surface

One feedback host per frontmost surface. Actionable messages remain for at least eight seconds or until accessibility announcement completion, whichever is later. A message never changes row geometry. Sponsor, undo, download and deletion feedback use a stable event slot.

#### Player surface

The player has three visible layers: identity and transport, timeline with event slot, and optional mode body. Queue, transcript, audio settings, chapters and video settings are modes in the same modal stack. Opening one closes the previous mutually exclusive mode and preserves the player's playback state.

### Inset ownership

`MainActivity` should measure the actual bottom dock and publish `LocalBottomDockInset`. Home, Search, Library and every detail route consume that value. Snackbars use the same inset plus one spacing token. A detail route does not add another hardcoded 48 dp.

## Premium UI refinement blueprint

This section defines the visual and interaction quality bar requested after the first audit pass. It is an original Cadence direction informed by the clarity and speed of premium music apps, not a copy of Spotify, Apple Music or their brand assets.

Working name: **Cadence Quiet Premium**.

The feeling should be: calm, intimate, editorial, fast, confident and durable. It should feel like a beautifully made listening room, not a translucent dashboard, not a collection of floating cards and not a showcase for audio-engineering controls.

### What changes visually

| Move toward | Move away from |
| --- | --- |
| Opaque graphite surfaces with one clear tonal step per layer. | Frosted glass, blurred artwork behind text and stacked translucent panels. |
| Strong cover art as the main visual object. | Decorative gradients, glow, orbs and ornamental backgrounds. |
| One clear accent color and a few semantic state colors. | Accent color applied to every icon, border and label. |
| Generous but disciplined whitespace. | Random card gaps, nested cards and mixed 6-24 dp spacing. |
| Crisp typography with few sizes and weights. | Dozens of direct `sp` values and competing bold labels. |
| Flat rows separated by rhythm and fine dividers. | Every section and row wrapped in its own card. |
| Subtle motion that explains space. | Scale, pop, bounce, shimmer and haptic feedback on every tap. |
| Opaque modal sheets with clear structure. | Glass sheets, nested scrolling panels and floating buttons. |
| A focused common path with Advanced disclosure. | Technical audio telemetry taking up the primary player experience. |

### Screen character

| Screen | Desired character | Main visual device |
| --- | --- | --- |
| Home | Warm, curated and current | Large artwork, a small number of editorial shelves, channel-led discovery. |
| Search | Fast, precise and quiet | One strong field, clear result groups, no visual noise around filters. |
| Library | Personal and organized | Dense but readable rows, stable sections, visible storage and download facts. |
| Series and Channel | Identity-rich and trustworthy | Strong cover identity, provider attribution, clear episode hierarchy. |
| Now Playing | Immersive and focused | Artwork, title, transport, timeline and modes. No engineering dashboard. |
| Queue | Predictable and reorderable | Two-line rows, one primary action, one More menu. |
| Transcript | Reading-first | Calm line spacing, current-line emphasis, strict provenance. |
| Audio Settings | Human language first | Three presets, clear device profile, collapsed Advanced. |
| About and Channel | Editorial and factual | Identity, description, source facts, recent releases, related channels. |
| Modals | Direct and composed | Fixed header, one scroll region, fixed footer and shared alignment. |

## Premium theme architecture

### Foundation colors

Use a neutral-cool dark foundation. Values below are starting proposals and must be checked against actual Compose rendering, contrast and OLED behavior.

| Role | Starting value | Usage |
| --- | --- | --- |
| `Canvas` | `#09090B` | App background and full-screen player base. |
| `Surface1` | `#121214` | Primary grouped section or card. |
| `Surface2` | `#19191D` | Selected row, pressed state, elevated control. |
| `Surface3` | `#202025` | Sheet and modal body. |
| `SurfaceInverse` | `#F4F4F5` | Primary call-to-action fill. |
| `Divider` | `#2A2A30` | 0.5-0.75 dp separators and control outline. |
| `TextPrimary` | `#F7F7F8` | Titles and important values. |
| `TextSecondary` | `#B6B6BE` | Metadata and supporting copy. |
| `TextMuted` | `#8D8D96` | Nonessential labels, never below 4.5:1 where text is meaningful. |
| `Accent` | `#8DB7FF` | One product accent for focus, progress and selected mode. |
| `AccentMuted` | `#243249` | Opaque selected-state background. |
| `Success` | `#74D6A6` | Downloaded, synced and completed. |
| `Warning` | `#E5B96B` | Offline or attention state. |
| `Error` | `#FF7B86` | Destructive and failure state. |

Do not apply a colored glow to these roles. The accent earns emphasis through placement and contrast, not bloom.

### Dynamic artwork color

A dynamic color system may be used only in Now Playing and a collection hero:

1. Extract one muted dominant color from the artwork off the main thread.
2. Clamp saturation and luminance into a safe range.
3. Apply it as a flat opaque header surface or a very subtle two-stop tonal wash.
4. Never blur or magnify artwork behind controls.
5. Never let dynamic color change semantic success, warning, error or button meaning.
6. Fall back immediately to `Canvas` while extraction runs.

This creates the impression of Apple Music's artwork-responsive identity without using glass or uncontrolled gradients.

### Surface rules

| Layer | Rule |
| --- | --- |
| App canvas | No border, no shadow. |
| Repeated item | Optional `Surface1` or transparent; never both card and border plus shadow. |
| Selected item | One `Surface2` fill and one selected indicator. |
| Sheet | Opaque `Surface3`, 24 dp top corners, 0.75 dp divider at header. |
| Primary action | White fill, dark text, no border. |
| Secondary action | Transparent or `Surface2`, one hairline border, white text. |
| Destructive action | Error text/icon on neutral surface until confirmation. |

No more than two neutral surface steps should appear in one compact section.

### Typography system

| Role | Size/line height | Weight | Usage |
| --- | --- | --- | --- |
| Display | 30/36 sp | Semibold | Collection or full-player title only when truly large. |
| Page title | 24/30 sp | Semibold | Home, Search, Library. |
| Section title | 18/24 sp | Semibold | Shelf and modal section headings. |
| Media title | 15/20 sp | Medium | Row and card title, up to two lines. |
| Body | 14/21 sp | Regular | About copy and descriptions. |
| Metadata | 12/16 sp | Regular or medium | Creator, source, duration. |
| Micro label | 10/12 sp | Semibold | Short badges only, never essential instructions. |
| Numeric | 12/16 sp | Medium, tabular | Time, count, progress. |

Rules:

- Letter spacing remains 0 unless a functional uppercase badge requires it.
- No negative tracking.
- Use weights to establish hierarchy before increasing size.
- Use one font family for interface and content. Keep display typography available only for editorial hero titles.
- Use max two weights in one row.
- Use two title lines for media rows rather than shrinking text.

### Spacing and alignment grid

Use a 4 dp base grid:

```text
4, 8, 12, 16, 20, 24, 32, 40, 48, 64
```

| Relationship | Spacing |
| --- | --- |
| Icon to label | 8 dp |
| Metadata to title | 4 dp |
| Row horizontal padding | 16 dp |
| Row vertical padding | 10-12 dp |
| Adjacent rows | 4-8 dp |
| Card inner padding | 12-16 dp |
| Section header to content | 12 dp |
| Major sections | 28-32 dp |
| Screen gutter | 16 dp phone, 24 dp wide |
| Bottom action breathing room | 24 dp above dock inset |

Optical alignment rules:

1. The left edge of section titles, row artwork and content titles forms one vertical line.
2. Trailing actions use a shared 48 dp right alignment column.
3. Icons center within their target, not within their visible glyph box.
4. Text baselines align across adjacent metadata columns.
5. Time values use tabular numerals so the timeline does not jitter.
6. Buttons in one group share height and baseline.
7. A title and its first metadata line remain together during wrapping.
8. Empty-state icons center with the text block, not the full screen.

### Shape and elevation

| Role | Radius |
| --- | ---: |
| Small control | 8 dp |
| Artwork | 8-12 dp |
| Content card | 12 dp |
| Large collection | 16 dp |
| Sheet top | 24 dp |
| Person | Circle |

Elevation is expressed by surface tone and one hairline border, not drop shadow. Disable decorative shadows unless a floating system element requires them. Do not nest rounded cards inside rounded cards.

### Iconography

- Use one icon family consistently.
- Use outline icons for utility and filled icons for active state where the family supports it.
- Standard visible size: 20-24 dp.
- Standard target: 48 x 48 dp.
- Pair unfamiliar icons with text in primary actions.
- Provide tooltips or accessibility labels for icon-only actions.
- Do not use emoji or hand-drawn icons in main navigation.
- Use source-specific iconography for video, podcast, book and Osho content, but keep shape and optical weight consistent.

### Motion language

Motion should feel like settled, physical objects rather than a game interface.

- Press: one 0.98 scale or alpha change, 90-120 ms.
- Page route: 180-220 ms fade and 12-20 dp horizontal shift.
- Detail push: one shared-axis motion; no background depth scale.
- Full player open: one vertical rise from the mini player, 280 ms.
- Full player close: reverse the same axis, 220 ms.
- Mode switch: 140 ms crossfade.
- Selection: color or indicator change, 120 ms.
- Loading skeleton: static or very low-amplitude alpha change, never glass shimmer.
- Haptics: only for destructive confirmation and reorder detents.

Reduced motion replaces every transform with either immediate state or a 120 ms fade.

## Premium component specifications

### Navigation shell

**Bottom navigation**

- Height 72-76 dp plus system inset.
- Three destinations with 24 dp icon and 10-11 sp label.
- Selected item uses one filled icon and a small indicator, not a background pill and glow.
- Unselected labels pass contrast.
- The bar is opaque `Canvas` or `Surface1` with a single hairline divider.
- It never floats over content like glass.

**Top header**

- 56-64 dp content height.
- Screen title at one consistent left gutter.
- One optional primary action and one profile or utility action.
- Collapse behavior only on Home and Search; title should scroll away once and not re-animate on every state change.
- Detail pages use Back, overflow and one identity action. No duplicate More buttons in the body.

### Media row

```text
[artwork 56]  Title line 1                         [trailing action 48]
              Title line 2
              creator, duration, source
              progress line, optional
```

- Minimum height 72 dp; preferred 84 dp when two lines are used.
- Artwork 56 x 56 for audio, 64 x 40 for video thumbnails.
- Title max two lines.
- Metadata max one line with ellipsis.
- Primary row tap is obvious from row context.
- At most one primary trailing action and one More action.
- Selected or playing row uses a subtle fill and explicit playing indicator.

### Shelf card

- Artwork ratio: 1:1 for series/channel, 16:9 for video, 2:3 for books.
- Title max two lines.
- Subtitle max one line.
- No text overlay on artwork unless contrast is guaranteed.
- Card surface optional. For shelf items, artwork plus text on canvas is usually cleaner than a bordered card around every item.
- Use 12 dp vertical gap between card art and title.

### Collection header

```text
[large artwork]
CHANNEL / SERIES
Collection title up to 3 lines
Creator, episode count, source
[Play]  [Follow]
```

- One primary action.
- Follow is adjacent to identity. Share belongs in the page-level More menu.
- Remove redundant actions from the episode list.
- If a channel owns identity, show provider and handle here.
- Detail top bars keep Back and More only; additional utilities live with the content they affect.

### Buttons

| Type | Height | Usage |
| --- | ---: | --- |
| Primary | 48-52 dp | Play, Resume, Save, Apply. |
| Secondary | 40-44 dp | Follow, Download, Secondary options. |
| Text | 48 dp target | Clear, Skip, More. |
| Icon | 48 dp target | Transport, overflow, close. |
| Destructive | 48-52 dp | Delete or replace after confirmation. |

No all-caps button labels. No multiple white primary buttons in one section. Loading replaces the label with a short status and preserves width.

### Chips and segments

- Use a segmented control for mutually exclusive choices.
- Use chips for multi-select filters.
- Use tabs for peer views.
- Recommended segment height: 40 dp visual and 48 dp target.
- Selected state: white or `Surface2` fill plus bold label and selected semantics.
- Do not cycle sort values through repeated taps; use a menu.

### Player shell

**Mini player**

- Height 64-68 dp plus progress line.
- Artwork 44-48 dp.
- One title line and one metadata line.
- Play/Pause and one expand affordance.
- No extra settings, download and queue controls in the default bar.
- Tap expands; vertical drag movement uses the same transition axis.

**Full player**

Order:

1. Collapse and overflow row.
2. Mode selector only when Audio, Video or Transcript choices actually apply.
3. Artwork or video surface.
4. Title, creator and source.
5. Scrubber and time.
6. Fixed event rail for chapter, source, sleep or sponsor status.
7. Three-slot transport row.
8. Secondary utilities: Speed, Chapters and Queue.
9. Optional secondary content such as About or Up next.

Artwork target: square audio uses `min(available width - 48 dp, available height x 0.42)`; video uses 16:9 within the same bounds. No enclosing card around the player. No glass panel behind controls. A flat artwork-derived tint may sit only in the top region.

### Queue sheet

- Fixed header: Queue, source label and count.
- Segment or tabs: Up next, History, Suggestions.
- Rows 72-84 dp, two-line titles and 56 dp artwork.
- One More menu per row.
- Drag handle appears only in edit mode.
- Edit mode exposes accessible Move earlier/later.
- Empty queue state includes the correct next action.
- The mini player remains visible or the current item is pinned in the header.

### Audio settings sheet

- Fixed header: Audio settings.
- Three large presets at the top with one-sentence descriptions.
- Device profile row.
- Playback controls grouped below.
- Advanced collapsed by default.
- No live pipeline graph on the first screen.
- One Reset sound settings action at the bottom of Advanced.

### Transcript pane

- Header: Transcript, provenance and language.
- Reader line height 24-28 sp equivalent for comfortable scanning.
- Current line uses a quiet surface fill and left marker.
- Find bar is sticky below header.
- Auto-scroll toggle is visible, not hidden in gestures.
- Share quote and seek actions live in line selection.
- Unavailable state explains why and offers Generate when supported.

### Search screen

- 56 dp search field with one clear focus state.
- No title scaling animation on every scroll.
- Idle state: Recent, Pinned, Browse categories.
- Results: direct match, one top result when confidence is high, then grouped rows.
- Filter and sort controls use menus, not repeated cycling.
- Result rows use the canonical media row with one primary action.
- Show source and reason without internal tier language.

### Home screen

- Header and compact search entry.
- One first-viewport editorial lead, not several competing spotlights.
- Continue listening row.
- Followed-channel releases.
- Related channels/topics.
- Books and Osho shelves.
- Section spacing 28-32 dp.
- No more than one tinted editorial module in the first three sections.
- Skeleton slots preserve final dimensions.
- Pull to refresh does not rotate the whole page.

### Library screen

- Tabs or sections remain stable when switching layout.
- Global sort and grid controls appear only where they work.
- Filter state is visible as removable chips.
- Download facts use file size, duration and episode count correctly.
- Rows use one action plus More.
- Bulk edit mode has a fixed bottom action bar above the dock.

### About and Channel screen

- Identity header first.
- Follow near identity; Share lives in the page-level More menu.
- Short description with Show more.
- Facts grid uses one metric per tile.
- Recent releases.
- Related channels.
- Related talks.
- Source attribution and last synced.
- External links use explicit verbs.

### Loading and empty states

- Use opaque tonal skeletons with fixed geometry.
- Delay skeleton by 150-250 ms for work that commonly completes quickly.
- Preserve previous content while refreshing.
- Empty state includes one reason and one valid action.
- Error state uses inline Retry.
- No spinner inside every button and row at the same time.
- No global full-screen loader after the app shell is visible.

## Premium card anatomy and action economy

This section is the canonical component contract for cards, rows, collection headers and overflow actions. Where an earlier premium component bullet is less specific, this section takes precedence. It does not add findings to the 304-item register; it turns the existing UI findings into an exact implementation specification.

### Source evidence

| Surface | Current implementation | UI consequence |
| --- | --- | --- |
| Channel discovery card | `DK:1051-1158` uses a 54 dp vertical avatar or 52 dp horizontal avatar, a one-line name, up to two subtitle lines and a Follow pill. | The identity is readable, but the card lacks a stable provider or handle line, the Follow target is smaller than 48 dp, and every Follow tap triggers haptics. |
| Follow control | `DK:1161-1203` uses 11.5 sp text, 11 x 6 dp padding, press scale and `hapticOnTap = true`. | Follow looks like a decorative pill rather than a state control, and its width changes between states. |
| Library collection row | `LIB:2970-3072` uses 48 dp artwork, a one-line title, a 34 dp play target and long-press-only management. | Management is not discoverable, the play target is too small, and long titles cannot wrap. |
| Library collection grid | `LIB:3076-3203` always chunks entries into two columns and overlays a 30 dp play control on every tile. | Narrow phones become cramped, every tile carries an unnecessary action, and long text has no room to breathe. |
| Library playlist row | `LIB:3541-3665` uses 52 dp artwork, a one-line name, one metadata line, a play button and long-press management. | The row is quieter than the grid but still provides no visible More action. |
| Playlist detail top bar | `PLAYLIST:776-850` places Back, Search, Share and More in a 38 dp icon strip. | Four controls compete, target sizes fail, and Share is duplicated in the More sheet at `PLAYLIST:929-1005`. |
| Playlist management sheet | `PLAYLIST:929-1005` presents eight equally weighted actions. | Share, Add, Edit, Reorder, Pin, Download, Duplicate and Delete have no hierarchy or grouping. |
| Search result card | `SEARCH:2715-2768` can show Save, More and Play together; Save and More are 32 dp. | Three trailing controls crowd the title and the labels `Save` and `Result options` are not object-specific. |
| Channel detail top bar | `DETAIL:1991-2091` places Back, filter, Share and More in 36 dp controls. | Share is duplicated, filter competes with the page title, and no action has a full target. |
| Home recommendation menus | `HOME:2617-2807` expose provenance such as `Tier 0`, `Audited Discovery` and purity percentages inside item menus. | Internal ranking language leaks into listener UI and makes a simple recommendation feel technical. |
| Mini player | `MP:620-800` combines artwork, title, status, a long-press bookmark action, rewind and Play/Pause. | The mini player has hidden interactions and more than the two visible controls needed for continuity. |
| Full player | `MP:1198-1231` adds an artwork-derived ambient glow; `MP:2329-3050` combines Follow, quick speed, five transport keys, Sleep, Clarity, Share and Queue. | The player reads as an audio control panel rather than a listening surface, and technical controls compete with playback. |

### Non-negotiable card rules

1. A card or row has one destination. Tapping the main region opens the object or performs its one clearly labelled primary action.
2. A card or row has at most one secondary action. That action is usually More or Follow, not both plus Play plus Save.
3. Discovery cards should not contain three-dot menus when the only useful action is already Follow.
4. Play is not a universal card decoration. Show Play/Pause only when the object is current, or when direct play is the measured primary action for that exact surface.
5. Do not make long press the only route to management. Long press may duplicate a visible More action, but cannot replace it.
6. Do not place hidden actions on artwork. Artwork is for identity, state and a current-playing indicator.
7. Do not overlay badges, controls and text on the same artwork corner. At most one state badge is allowed.
8. Use a real card surface only for repeated objects or genuinely framed tools. A library list can be a set of rows on the canvas, not ten cards inside a page card.
9. The artwork-to-text gap is fixed at 12 dp. The text-to-action gap is fixed at 8 dp, followed by a 48 dp action slot.
10. Titles are allowed two lines in cards and rows, and three lines in collection heroes. Metadata is one line with ellipsis.
11. Cards do not contain chips, progress bars and multiple buttons at the same time unless the card is a true collection hero.
12. No card press haptic. Press feedback is a quiet tonal change or a maximum 0.98 press scale; it is not scale plus haptic plus glow.
13. Every icon-only control reserves a 48 x 48 dp target even when the visible glyph is 20-24 dp.
14. All actions must have an object-specific TalkBack label. `More`, `Save` and `Options` alone are not acceptable when the card title is known.

### Universal media-row anatomy

```text
16 dp gutter
[artwork 56]  12  Title line 1                         8  [More 48]
                   Title line 2                            icon 22
                   creator / talk count / duration
                   optional 2 dp progress line
```

- Phone row minimum height: 76 dp for one title line, 84-92 dp for two title lines.
- Artwork: 56 x 56 dp for spoken audio; 64 x 40 dp for 16:9 video.
- Artwork shape: square with 8 dp corners for talks and playlists; circle only for a person or channel avatar; 16:9 rectangle for video.
- The artwork left edge and title left edge align on the shared grid. Artwork is not centered independently in the row.
- The text block has `weight(1f)`. It must never flow under the action slot.
- The action slot is 48 dp wide. Its icon is optically centered, not pushed against the screen edge.
- If there is no secondary action, the text may use the reclaimed width; do not render an empty action slot.
- One progress line may sit below the text block. It starts at the title edge and ends before the action slot; it does not sit under the artwork.
- A playing row uses one state signal: title color, a compact equalizer or a quiet row fill. Do not combine all three with an artwork border.

### Responsive card geometry

| Variant | Container width | Artwork | Title | Metadata | Maximum visible actions | Surface |
| --- | --- | --- | --- | --- | --- | --- |
| Discovery playlist shelf card | 148-168 dp | 148-168 dp square | 2 lines | 1 line | 1 More at most | Artwork plus text on canvas; no enclosing card by default |
| Compact collection grid item | 152-220 dp | 1:1 | 2 lines | 1 line | 1 More only if management applies | No card border unless selection requires it |
| Library collection row | Full width minus 32 dp | 48-56 dp | 2 lines | 1 line | 1 optional current Play/Pause plus 1 More | Transparent row; current selection may use one tonal fill |
| Channel rail card | 148-184 dp | 64-72 dp circle | 2 lines | 1 line | 1 Follow | Canvas; no card around every channel |
| Channel result row | Full width minus 32 dp | 52-56 dp circle | 2 lines | 1 line | 1 Follow | Row divider only |
| Playlist detail hero artwork | 168-224 dp | 1:1 | n/a | n/a | 0 | Flat artwork, no frame card |
| Collection picker row | Full width minus sheet gutters | 48-56 dp | 2 lines | 1 line | 0-1 selection check | Single row, no inner surface |

Phone grids use adaptive columns, not fixed `chunked(2)`:

- Below 360 dp available width: one column, or a compact horizontal tile if the content is explicitly a shelf.
- 360-599 dp: two columns.
- 600-839 dp: three columns.
- 840 dp and wider: four columns or a list-detail layout.
- A grid item never becomes narrower than 152 dp. If it would, reduce the column count.

### Playlist card system

#### A. Discovery playlist shelf card

```text
[playlist cover or stable 2 x 2 collage]

Playlist title, up to 2 lines                  [More 48]
12 talks / 4 hr 18 min
```

- Artwork is square, edge to edge, with 8 dp corners.
- Cover selection is deterministic. Use the user cover when present; otherwise use a stable collage ordered by saved track order, not by whichever image loaded first.
- Show a 12 dp gap between artwork and title.
- Reserve the title row for the title and one trailing More action. The More icon is vertically centered on the combined title and metadata block.
- Metadata is exactly one line: talk count and total duration. Do not add `Playlist` as a redundant type label when the section already identifies playlists.
- Entire card tap opens the playlist. Do not add Play, Shuffle, Download, Share or Pin to the card.
- Show More only when the viewer can change the playlist or when the object is a saved collection. Community discovery cards without management actions omit More entirely.
- Current playlist state is a small playing indicator near the title, not a Play overlay on the cover.
- Empty cover uses one stable branded fallback with the playlist initials or playlist icon. It does not change between recompositions.
- Loading uses the final artwork box and two text slots. Do not show a button skeleton where the final card has no button.

#### B. Library playlist row

```text
[art 52]  Playlist name, up to 2 lines                 [More 48]
          12 talks / 4 hr 18 min
```

- Use this row instead of `LibraryPlaylistRow` when the playlist is already inside the Library.
- The row is transparent by default. A pinned or current state may use a quiet `Surface1` fill.
- Tapping the row opens the playlist detail. It does not sometimes play and sometimes open.
- If the playlist is currently playing, the single secondary slot can show Play/Pause. Otherwise the secondary slot is More.
- More is visible at all times. Long press may open the same menu for power users but is never required.
- Do not show a chevron, Play button and More button together. A chevron adds no information when the entire row is obviously touchable.
- Pinned state appears as a 14 dp pin icon before the title or as a quiet `Pinned` metadata token. It is not a floating badge over the artwork.

#### C. Library grid playlist item

- Use adaptive grid columns from the responsive table.
- Cover is 1:1, follows the playlist cover policy, and uses the same fallback in every view.
- Title has two lines; metadata has one.
- The title row contains one More action only for owned playlists. Discovery and read-only items omit it.
- Do not overlay Play on every tile. A current playlist can show a 16-20 dp equalizer badge inside the lower artwork edge.
- At 200% font, card height grows vertically. Artwork size stays stable, actions stay at the trailing edge, and no text enters the More target.

#### D. Playlist detail top bar

```text
[Back 48]  Playlist title when collapsed                 [More 48]
```

- The top bar has three slots only.
- The title fades in once the hero title leaves the viewport. It does not animate on every scroll tick.
- Back is a 48 dp target. More is a 48 dp target.
- Remove the visible Share icon. Share is inside More.
- Remove the visible search icon from the top bar. Filtering belongs in the list control row near the first track and appears only when the playlist has tracks.
- Do not place a second More in the hero.

#### E. Playlist detail hero

```text
                          [artwork]
                     Playlist title, 1-3 lines
              Owner / 24 talks / 1 hr 52 min
                    [Play]  [Shuffle]
```

- On phone, artwork is 168-208 dp and remains the strongest visual.
- Playlist title uses 26-30 sp, maximum three lines, balanced wrapping and no automatic font shrinking.
- Metadata is one line. If the owner is not present, do not render a placeholder profile name.
- Play is the only filled primary action. Shuffle is secondary.
- Add talks is a visible secondary action near the start of the track list only when the playlist is owned and empty or nearly empty. For a populated owned playlist, it can remain in More to avoid a third hero button.
- Download All, Share, Pin, Duplicate and Delete do not appear in the hero.
- Sorting and reorder controls belong in the list toolbar, not the hero. Show them only when the list has enough tracks for the action to matter.

#### F. Playlist picker row

- Used by `Add to playlist`, save, and move workflows.
- Artwork 48-56 dp, title two lines, metadata one line.
- The only trailing control is a selection check or radio state.
- Do not use a three-dot menu inside a picker. The destination is selection, not management.
- A 100-item picker uses a fixed header and footer, one body scroll owner and a visible selected count.

#### Playlist menu grouping

The current eight-action sheet should become grouped, progressively disclosed content:

1. **Playback:** Play all, Shuffle.
2. **Edit:** Add talks, Edit details, Manage order, Pin or Unpin.
3. **Offline:** Download all or Remove downloads.
4. **Share:** Share playlist.
5. **More:** Duplicate playlist.
6. **Delete playlist:** separated, destructive and last.

For a simple card with fewer than six applicable actions, use an anchored dropdown containing only the actions that apply. Do not open a full sheet merely to show two items. For complex playlists or destructive workflows, use the structured sheet with the grouped order above.

#### Playlist states

| State | Visual | Behaviour and semantics |
| --- | --- | --- |
| Default | Stable cover, title and factual metadata | Whole card opens detail or playlist picker selects it |
| Pressed | Surface or artwork overlay changes by 4-8% for 120 ms | No scale above 0.98, no haptic |
| Current playing | Small equalizer or `Playing` token, optional Play/Pause as the one trailing action | TalkBack announces `Playing [playlist name]` |
| Pinned | One pin token near title | Semantics `Pinned playlist`; pin removal lives in More |
| Offline ready | One compact check or device badge on artwork | Semantics `Available offline`; no extra button |
| Downloading | One progress state in the action or badge area | Progress announced in coarse steps, not every frame |
| Missing cover | Stable collage or branded fallback with final dimensions | Decorative image is skipped; title is announced once |
| Empty | Final card geometry with `0 talks` only when useful | No disabled Play button; opening the detail exposes Add talks |
| Filter empty | Existing card remains; inline empty result appears in list | Do not replace the playlist with a fabricated recommendation grid |
| Error | Preserve cached title and cover; one inline Retry where the failed content would be | Never render a blank skeleton card indefinitely |

### Channel card system

#### A. Channel discovery rail card

```text
                         [avatar 68]

Channel name, up to 2 lines                         [Follow]
Podcast / handle / latest release
```

- The avatar is a 64-72 dp circle with a stable 1 px neutral ring only when the image needs separation from the canvas.
- Name has two lines. It is never truncated to one line when the channel title is long.
- Metadata has one line. Choose the most useful declaration in this order: provider or handle, follower count, newest release date. Do not concatenate all four.
- Follow is the only visible action. It uses a 48 dp target and a 40 dp visual height.
- Keep Follow width stable between states. `Follow` and `Following` should share a fixed minimum width; do not animate the card width when state changes.
- Do not add More to a discovery card whose only extra actions are Share or Open. Opening the card reveals the channel page and its More menu.
- Entire card tap opens the channel. Follow is a nested action and must not also open the channel.
- No Play button on a channel card.
- If the channel is followed, the primary action reads `Following` with one check icon. It does not become a large white secondary CTA.

#### B. Channel result row

```text
[avatar 52]  Channel name, up to 2 lines                [Follow 48]
             Podcast / provider / 24 new
```

- Use one metadata line with source identity. If freshness matters, append one short fact such as `3 new`; do not render a paragraph.
- Only Follow is visible. Do not also show Save, More and Play.
- If the channel is blocked or hidden from recommendations, ordinary follow state still remains understandable. Destructive management is on the channel page.
- A provider badge belongs in metadata, not as a chip over the avatar.

#### C. Channel detail header

```text
[Back 48]                                               [More 48]
                       [avatar 88]
                    Channel name, 2-3 lines
              Podcast / handle / 1.2K followers
                    [Play latest]  [Follow]
```

- The identity group is centered only in the header. The rest of the page returns to the common left gutter.
- Avatar is 80-96 dp on phone and may grow to 112 dp at tablet width.
- Channel name uses the collection-title role, maximum three lines.
- One metadata line carries provider, handle, follower count or new count. Additional facts go into About.
- Play latest is primary. Follow is secondary.
- More in the top bar contains Share, Refresh releases, Unfollow or Follow and Hide from suggestions. Do not duplicate Share as a visible icon.
- Search and sort appear in the episode-list toolbar below the hero. They are not top-bar utilities.
- Subscribe/follow status can be represented in both the hero button and More label, but only one is the controlling action at a time. Use `Unfollow` in More only for discoverability; it invokes the same state change.

#### D. Channel detail body

- Tabs are stable: Episodes or Videos, About and Related when data exists.
- A missing optional field does not remove the About tab. About always contains identity, source and freshness.
- Episode rows use the universal media row. They do not each repeat Follow, Share, Download and More.
- Related content is split into `Related channels` and `Related talks`. Never mix circular avatars and episode thumbnails in one undifferentiated rail.
- `More like this` may influence recommendations without adding technical language. User-facing reasons say `Because you follow this channel`, `From this podcast` or `Popular in this topic`.
- Do not display tier numbers, purity percentages, audit labels, pipeline names or model names in a listener card or menu.
- The recent releases section has three items maximum on the first screen, with dates and a clear open action. It does not become a second full episode list.

#### Channel states

| State | Required visual | Required semantics |
| --- | --- | --- |
| Not followed | `Follow` button on neutral surface | Button, `Follow [channel name]` |
| Followed | Check plus `Following`, stable width | Toggle button, selected/on state, `Unfollow [channel name]` action label |
| Follow in progress | Preserve button width, small progress or `Following` pending label | Busy state, blocks duplicate taps |
| Current release playing | Small playing marker in metadata or artwork edge | `Playing` state on channel object, not a second play button |
| Offline sync | One compact metadata token | `Latest releases unavailable offline`, no generic spinner in the card |
| Missing avatar | Stable monogram fallback | Decorative image, channel name still announced once |
| Empty channel | Identity remains; empty state says no releases or sync failure | One valid Retry or browse action, not a fake related-channel grid |
| Blocked or hidden | Hidden from discovery rails | Existing follow state remains editable from channel detail |

### Search and recommendation card policy

- A search result row shows one primary content destination and no more than one trailing action.
- The row tap opens the result. The single trailing action is More for play, queue, save, share and source actions.
- If an episode already has an explicit high-confidence direct-play contract, More remains the only secondary action. Do not show Save, More and Play together as `SEARCH:2715-2768` does.
- Current playing result may replace More with Play/Pause while playback controls are visible elsewhere. The title still opens the detail if the row tap is specified that way; do not mix Play and Open based on whether the item appears in a different section.
- Channel search results use Follow as the only trailing action.
- Playlist search results use More only when manageable; otherwise no trailing action.
- Search result labels are object-specific: `More options for [title]`, `Follow [channel]`, `Play [talk]`.
- Recommendation cards use listener reasons, never internal source tiers.
- Item-level feedback belongs in a `Recommendation` group at the bottom of More: `More like this`, `Less like this`, `Not interested`.
- `Customize Home sections` is a page-level setting. It does not belong in every recommendation item's menu.

## Overflow menu and action placement contract

### Visual and target specification

- Use the platform `MoreVert` glyph from the component icon set.
- Visible glyph size: 22 dp, with a 20-24 dp range for optical matching.
- Touch and semantic target: 48 x 48 dp minimum.
- Suggested container: 48 dp wide by 48 dp high. The icon is centered horizontally and shifted by at most 0.5 dp vertically if the paired text is optically high or low.
- The target has no persistent circle background on cards or rows. A pressed or focused state may add a neutral tonal fill.
- The icon color is secondary neutral, not accent. It becomes primary only when the menu is open.
- The icon never sits closer than 8 dp to the text block and never closer than 4 dp to the screen's trailing content edge.
- The trailing action column is shared across a card family. A More icon, Follow button and current Play/Pause occupy the same optical axis.
- Do not use `KeyboardArrowRight` as a second trailing ornament when More is present.
- Do not use a custom three-dot drawing that has different dot size, spacing or stroke from the rest of the icon set.

### Placement rules

| Surface | Horizontal alignment | Vertical alignment | Notes |
| --- | --- | --- | --- |
| Media row | Shared 48 dp trailing column | Center of the title and metadata block | Ignore a low progress line when computing the center |
| Playlist grid card | Right edge of title row | Center of title plus metadata block | Keep the icon outside the artwork |
| Channel card | n/a by default | n/a | Follow owns the action slot; omit More |
| Search result row | Shared 48 dp trailing column | Center of text block | Never stack Save and More |
| Collection detail top bar | 48 dp target, 8-12 dp from screen edge | Vertical center of 56-64 dp header | Back and More are the only icon actions |
| Queue row | 48 dp trailing column | Center of title and metadata block | Drag handle appears only in edit mode |
| Pick-a-track row | Trailing selection control | Center of text block | No More; the row's purpose is add or remove selection |
| Full player header | 48 dp target at trailing edge | Center of collapse row | Download progress may replace the glyph, not add a second control |

### When More must be omitted

Omit the three-dot control when:

1. The only additional action would be Open, and the whole card already opens the object.
2. A channel's only action is Follow.
3. The item is a picker destination and selection is the only valid interaction.
4. The object is currently unavailable and no management, retry or share action applies.
5. Showing More would create a trailing stack of Play, Follow, Save and More.

Do not show a permanently disabled More button. If there is genuinely nothing else to do, remove it.

### Presentation rules

| Menu complexity | Presentation | Examples |
| --- | --- | --- |
| 1-4 short actions | Anchored dropdown from the More button | Channel share and refresh; single talk save and queue |
| 5-7 actions | Anchored dropdown if it fits without scrolling, otherwise compact bottom sheet | Playlist card actions with edit and offline choices |
| 8 or more actions or grouped headers | Structured bottom sheet with fixed header, grouped body and fixed footer where needed | Playlist management, track management with recommendations feedback |
| Destructive action | Separated after a divider, destructive color, confirmation only when irreversible | Delete playlist, remove download with explicit confirmation if files are removed |
| Form or edit flow | Navigate from menu into a form route | Edit playlist details, edit bookmark note |

The menu is anchored to the More action, not to the whole card. It opens on the first tap; it does not require long press.

### Menu ordering

Use this order whenever the action applies:

1. **Playback:** Play, Play next, Add to queue.
2. **Organisation:** Save, Follow, Pin, Add to playlist.
3. **Content management:** Edit, Reorder, Add talks, Remove.
4. **Offline:** Download, Download all, Remove download.
5. **Sharing:** Share, Copy link, Share quote.
6. **Recommendation feedback:** More like this, Less like this, Not interested.
7. **Destructive:** Delete, Remove from library, Block channel.
8. **Close or Cancel:** only where a footer is required.

Actions with the same visual weight must have the same meaning. `Share` never saves, `Save` never follows, and `Remove` never deletes the source content.

### Playlist More example

```text
Playlist options
Morning Listening
24 talks / 1 hr 52 min
--------------------------------
Play all
Shuffle
--------------------------------
Add talks
Edit details
Manage order
Pin to Library
--------------------------------
Download all
Share playlist
Duplicate playlist
--------------------------------
Delete playlist
```

When the menu uses a sheet, headers `Playback`, `Edit`, `Offline` and `More` replace the dividers. Delete remains visually separated and last.

### Talk row More example

```text
Talk options
The Art of Attention
Osho / 28 min
--------------------------------
Play now
Play next
Add to queue
--------------------------------
Save to playlist
Bookmark at 12:14
Download offline
Share talk
--------------------------------
Open channel
More like this
Less like this
Not interested
--------------------------------
Remove from playlist
```

Only actions valid for the current context appear. For a downloaded talk, `Download offline` becomes `Remove download`. For an item outside the current playlist, `Remove from playlist` is absent.

### Channel More example

```text
Channel options
The Daily Contemplation
Podcast / 1.2K followers
--------------------------------
Share channel
Refresh releases
Notifications
--------------------------------
Unfollow channel
Hide from suggestions
```

Follow is the visible hero action. Unfollow in More is a discoverability duplicate, not a second independently persisted state. If the channel is already unfollowed, the menu does not show Unfollow.

### Accessibility and focus

- TalkBack label: `More options for [title]`.
- The button exposes button role, enabled state and popup semantics.
- Opening the menu moves accessibility focus to the menu title or first action.
- Closing returns focus to the exact More button that opened it.
- A menu does not merge its title, metadata and action into one unreadable announcement.
- Destructive items announce the consequence, not only the verb. Example: `Delete playlist Morning Listening`.
- A busy action such as follow or download keeps its label and busy state. It does not become an unlabeled spinner.
- TalkBack gesture and keyboard users can reach every action without long press or drag.

### Motion

- Menu open and close use one short fade and anchored scale from 0.98 to 1.0, 120-160 ms.
- Do not bounce the dots, rotate the icon or add a haptic.
- Continue with the system menu or sheet transition when the platform provides it.
- Reduced motion uses a 120 ms fade with no scale.

### Surface-by-surface control audit

The following table is the cleanup specification for the repeated controls that currently make cards and player screens feel crowded.

| Surface | Current controls or interaction | Target controls | Required movement |
| --- | --- | --- | --- |
| Home media shelf card | Artwork can carry play/current state; cards can open a large item-option sheet. | Whole card opens or plays according to one documented rule. No generic Play overlay unless current. | Move queue, save, share and feedback into the card's single optional More. Do not show More on every recommendation. |
| Home recommendation card | More opens a mixed sheet with playback, feedback, Home customization and technical provenance. | One optional More with Play, Queue, Share and Recommendation feedback. | Move `Customize Home sections` to the Home page header. Remove tier and purity language entirely. |
| Home channel rail or grid | Channel card has Follow and opens detail. | Follow only. | Keep the card tap for channel detail; omit More and Play. |
| Home spotlight or editorial module | Play and open actions can compete with multiple labels. | One primary action and one contextual More when genuinely needed. | Share and feedback live in More; no duplicate pill row. |
| Search channel result | Follow plus optional More at small sizes. | Follow only. | Share, refresh and hide belong on the channel detail page. |
| Search talk or series result | Save, More and Play can appear together. | One primary destination plus one trailing More. | Save, queue, share and open channel move into More. Current playing item may expose Play/Pause in the same one slot. |
| Search direct-link banner | Full card with arrow and label inside search results. | One compact inline banner with one Open action. | Do not treat a detected link as a permanent content card or place it among ranked results without grouping. |
| Library playlist row | Play plus long-press management. | Visible More; optional current Play/Pause replaces nothing else. | Remove long press as the sole manager. Tapping row opens playlist. |
| Library collection row | 34 dp Play plus long-press management. | 48 dp More; optional 48 dp current Play/Pause. | Remove chevron. Add discoverable management. Use full target sizes. |
| Library grid item | 30 dp Play overlay on every tile plus long press. | No generic Play overlay. One More in the title row where management applies. | Current tile may show a state badge. Open detail to play non-current content unless direct play is explicitly chosen as the row primary action. |
| Library active-playing row | Play/Pause plus management gesture. | Current Play/Pause plus More. | Two actions maximum. State badge, title emphasis and action remain visually distinct. |
| Playlist detail top bar | Back, Search, Share, More at 38 dp. | Back and More at 48 dp, plus collapsed title. | Remove top-bar Search and Share. Filter moves into track-list toolbar; Share moves to More. |
| Playlist detail hero | Download, sort, reorder and action buttons can accumulate. | Play and Shuffle only for populated playlist. | Move Download, Share, Pin, Duplicate and Delete to More. Move sort and reorder to list toolbar. |
| Playlist track row | Swipe queue, More, long press, plus row playback. | Row tap follows the playback contract; one 48 dp More. | Swipe may remain as a shortcut, but same action appears in More. Remove long-press-only path. |
| Playlist recommendation row | Entire row toggles membership through an Add circle. | One Add or Remove action with full target and explicit label. | Do not hide membership behind ambiguous tap on an entire recommendation row. |
| Channel detail top bar | Back, filter, Share, More at 36 dp. | Back and More at 48 dp, plus collapsed title. | Remove visible Share and top-bar filter. Search and sort become list controls. |
| Channel hero | Play latest, Follow, multiple chips and completion progress. | Play latest and Follow, one metadata line, up to three topic chips. | Move advanced stats to About. Keep progress only when it answers a current listening question. |
| About facts | Multiple cards and statistics can compete with identity. | Flat fact rows or one compact facts grid. | Remove nested cards. One fact per item. Source freshness remains visible. |
| Queue row | Drag handle, More and selection state can coexist outside edit mode. | More in browse mode; drag handle only in edit mode. | Move remove, move earlier/later and download into More. Do not show drag and More at the same time unless edit mode explicitly permits both. |
| Mini player | Rewind and hidden long-press bookmark plus Play/Pause. | One Play/Pause plus the expandable row. | Remove bookmark and rewind from the mini player. Put them in full-player transport and More. |
| Full player header | Collapse, mode tabs and More with custom press effects. | Collapse and More only, plus optional active-download state inside More. | Move mode control below identity, and only when more than one mode exists. |
| Full player transport | Speed, back skip, Play, forward skip and Sleep in one row. | One three-slot transport row. | Speed and Sleep leave the primary transport. Configure the outer slots for Back/Forward or Previous/Next, not both. |
| Full player utilities | Clarity, Share and Queue plus Chapters and speed elsewhere. | Speed, Chapters and Queue only. | Audio settings and Share move to More. Remove duplicate utility rows. |
| Full player identity | Creator avatar plus Follow/Save pill. | Creator name as a text destination only. | Follow or Save belongs on the channel or series page or in More, not inside the listening identity. |
| Player options sheet | Download, sleep, audio track, bookmark, share, transcript and other mixed actions. | Grouped Playback, Offline, Share and Audio sections. | Common items stay short. Technical DSP is advanced. |
| Audio settings first screen | Preset controls, route telemetry, EQ, mono, silence and advanced processing compete. | Three presets, device profile, skip silence and one Advanced row. | Move EQ graphs, telemetry, channel details and reset into Advanced. |
| Transcript surface | Mode tab plus request, generate, retry, calibration, auto-scroll and share. | Stable header, provenance, Find, Auto-scroll and line selection. | Put calibration and generation in More or Advanced. Never show unsupported transcript as successful content. |
| Sponsor event | Inline chip inside scrubber stack with small Undo target. | Fixed event rail below timeline with 48 dp Undo. | Never insert content between timeline and its time labels in a way that shifts playback controls. |
| Share sheet | Multiple share and copy readiness states. | One prepared Share state with Share and Copy together. | Disable or busy both from one state. Keep link options short and canonical. |
| All item menus | Mixed action meaning and raw internal labels. | Listener language, grouped action order and destructive separation. | Remove internal source tiers, diagnostics and implementation state names. |

### Labels that should be removed or replaced

| Current wording | Replacement |
| --- | --- |
| `Tier 0 Archive` | `Osho archive` only when source provenance is useful |
| `Tier 0 Following` | `Because you follow this channel` |
| `Tier 0 Sanctum` | `Curated channel` or omit |
| `Audited Discovery - Purity 87%` | `From a podcast channel` or another listener reason |
| `Clarity` | `Audio settings` |
| `Result options` | `More options for [title]` |
| `More` on every item | Remove when no further action exists; otherwise object-specific label |
| `Save Bookmark` | `Bookmark at [time]` |
| `Custom Order (Drag to Arrange)` | `Manage order` |
| `Download All Offline` | `Download all` |
| `Remove from Library` when follow is meant | `Unfollow channel` |
| `Less Like This (Mute Topic)` | `Less like this` with consequence explained in the sheet |
| `Block Channel Forever` | `Hide this channel from recommendations` |

## Mini player, full player and motion contract

The player must feel fast because playback starts, not because a loader animates quickly. The visual hierarchy follows one rule: artwork and identity establish what is playing, one transport row controls it, and everything technical stays outside the common listening path.

### Mini player

```text
[art 44]   Title, 1 line                                   [Play/Pause 48]
           Creator / status / chapter, 1 line
           2 dp progress line
```

- Height: 64 dp plus the progress line and the system navigation inset handled by the dock owner.
- Background: opaque graphite surface with one hairline top divider or a quiet tonal edge. No blur, glass or artwork glow.
- Artwork: 44 dp rounded square for audio and 64 x 36 dp for video. It does not animate its size between queue items.
- Title: one line, 13.5-14.5 sp. Creator or playback status: one line, metadata role. Both use ellipsis.
- The whole information area is one expand target. A 16 dp chevron may appear at the far end of the metadata line as a visual affordance, but it is decorative and not a separate control.
- The only visible action is a 48 x 48 dp Play/Pause target. It uses the same label and state as the full player.
- Progress is a 2 dp line at the bottom edge. It has no knob in the mini player.
- Remove rewind, skip forward, quick bookmark, queue, share, download, Follow and audio settings from the mini player.
- Remove the swipeable queue carousel from the mini player. One current object is enough; queue browsing is a full-player surface.
- When an error occurs, the metadata line changes to a concise error with `Tap to retry` and the whole information area retries. Do not add a second retry button.
- Offline, buffering, sleep timer and sponsor states may appear as short text in the metadata line or a tiny status dot. They do not add controls.
- Tapping artwork, title or background expands the full player. Tapping Play/Pause does not expand.
- Swipe up on the mini player expands it. Swipe down on the full player collapses it. Horizontal drag does not change queue selection.

Mini-player states:

| State | Visual | Interaction |
| --- | --- | --- |
| Idle with no item | Hidden | Nothing |
| Preparing | Artwork and cached title visible, Play target shows a restrained state only after the buffering delay | Tap information opens player without cancelling playback |
| Playing | Play becomes Pause, progress advances | Tap Pause stops at current position |
| Paused | Play icon, progress remains | Tap Play resumes |
| Buffering | Play target may show a small spinner after the delay; text says `Buffering` | Tap can pause or enter the player |
| Error | Metadata says `Playback failed - tap to retry` | Tap information retries |
| Sponsor skipped | Metadata may briefly say `Sponsor skipped`; no new button | Undo is only on the full-player event rail |
| Sleep active | Metadata may include `Sleep 18m` | No extra button |

### Full-player shell

Recommended order from top to bottom:

1. Collapse and More header.
2. Optional mode control when more than one mode exists.
3. Artwork or video surface.
4. Title and creator or source.
5. Timeline and tabular time labels.
6. Fixed event rail.
7. Three-slot transport.
8. Speed, Chapters and Queue utility row.
9. Optional secondary content after the first viewport, such as About or Up next.

```text
[Collapse 48]                                           [More 48]
                     [Audio / Video / Transcript]

                         [artwork or video]

                    Title, up to 2 lines
                   Creator / source, 1 line

                    00:00  [timeline]  28:14
                    [ event rail: chapter or sponsor status ]

                [Rewind 15]   [Play 64]   [Forward 30]

                   [Speed]  [Chapters]  [Queue]
```

### Full-player visual rules

- Background is an opaque neutral canvas. Use a flat, low-contrast artwork tint only in the artwork region if needed; no radial glow, breathing glow, blur or decorative gradient behind controls.
- Header uses 16-20 dp side gutters. Collapse and More occupy 48 dp targets. No logo, creator avatar or mode selector sits in this row.
- Artwork is square for talks and 16:9 for video. Recommended phone size is `min(available width - 48 dp, available height x 0.42)`. It never pushes the transport below the fold at common phone heights.
- On a 360 x 800 dp phone, artwork should settle around 312 dp rather than consuming most of the screen.
- Video is unframed and may use the available width. It does not sit inside a decorative card or glass preview.
- Title uses 22-26 sp, semibold, maximum two lines, balanced wrapping and no auto-sizing. A long title grows downward within a reserved two-line region.
- Creator or source uses 13-14 sp and one line. It is a text link to the channel or series and has no adjacent Follow or Save pill.
- The title and metadata left edge align to the artwork left edge. The More action in the header is not vertically centered against the large artwork.
- The full player is one scroll owner. Secondary About and Up next sections can appear after the primary controls, but the primary controls do not depend on scrolling to remain usable.

### Timeline and sponsor event rail

- Timeline visual track height: 2-3 dp. Touch height: at least 48 dp.
- Current time sits left, duration right, both with tabular figures. Do not animate numeric width.
- Chapter markers use 1 dp ticks and are not tappable in the scrubber unless the touch behavior distinguishes them clearly.
- Below the timeline, reserve a 36-40 dp event rail. Normal content can show the current chapter, playback source or nothing visual but stable height.
- A sponsor skip appears in this rail, for example: `Sponsor section skipped    Undo`.
- Undo has a 48 dp target and remains available for at least eight seconds. The rail does not shift the transport when the event appears.
- Do not insert the sponsor banner between the time row and transport controls.
- If the event rail is disabled because sponsor skipping is unavailable, remove it from layout rather than showing an empty box.

### Transport row

- The row has exactly three visual slots. No fourth or fifth equally weighted key.
- Center Play/Pause: 60-64 dp visual target and 64 dp touch target. White or strongest neutral fill.
- Outer slot: 48-52 dp target with a 24-28 dp glyph.
- Recommended default for a talk-first product: Back 15 seconds, Play/Pause, Forward 30 seconds.
- If the product decides item navigation is primary, replace the outer slots with Previous and Next. Never show Rewind, Previous, Play, Next and Forward together.
- Configured skip intervals drive the labels. A user setting of 10 seconds cannot leave the icon saying 15.
- Play/Pause is the only control with a filled white circle. Outer transport controls are icon-only.
- Play, Pause, Buffering and Retry are mutually exclusive semantic states on the same parent button.
- Press feedback is a quiet 0.96-0.98 scale or tonal change, not bounce, haptic, rotation and glow together.

### Secondary utility row

Exactly three utility controls remain visible:

1. **Speed:** opens the speed selection sheet. It does not expand an inline six-chip strip or open two different speed dialogs.
2. **Chapters:** opens the chapter list. Disabled or hidden when no chapter data exists.
3. **Queue:** opens the queue. Shows a small count or dot when suggestions or upcoming items exist.

Each utility has a 48 dp target, a 20 dp icon and a 12.5-13.5 sp label. A selected or active state is a tonal change, not a full white capsule. No utility is larger than the transport's Play button.

The following controls do not stay on the common player surface:

- Audio settings or Clarity.
- Audio track selection.
- Sleep timer. Show active sleep state in the event rail or More badge.
- Share.
- Download.
- Bookmark.
- Follow or Save creator.
- Auto-scroll and transcript calibration.
- Diagnostic route, EQ, mono, silence and DSP values.

### Full-player More menu

The header More control contains the low-frequency and technical actions in this order:

```text
Playback
Sleep timer
Bookmark at current time
Download or Remove download

Share
Share talk
Copy link

Creator
Open channel
Follow channel

Audio settings
Audio track
Advanced

Recommendation
Less like this
Not interested
```

- Only applicable groups appear. A downloaded item does not show Download twice.
- Sleep shows its current state in the menu, for example `Sleep timer - 18 min left`.
- Audio settings opens another structured route. It does not expand a second popup inside this menu.
- Follow channel is not shown inline in the player identity. If it is kept in More, it uses the same channel state as the channel page.
- Download progress is represented by a small progress ring around or beside More. It does not add a separate download button.
- The menu closes on selection, returns focus to More and preserves playback position.

### Mode selector and secondary panels

- Show Audio, Video and Transcript tabs only when more than one mode is available. If the item is audio-only and the transcript is unavailable, do not show a mode selector.
- Place the mode selector below the header and above the artwork, or directly below the identity. It is a quiet segmented row with 44 dp visual height and 48 dp targets.
- The selected indicator is a simple line or tonal segment. Do not use a separate floating pill for each mode.
- Switching mode crossfades only the stage body for 140 ms. The header, title identity and transport do not move.
- Transcript mode must show provenance in its header: `Transcript`, `Official captions`, `Generated transcript` or `Unavailable`.
- Queue, Chapters, Transcript and Audio settings are mutually exclusive primary panels. Do not stack two bottom sheets.
- The player's About section is secondary content after the controls. It is not a card nested inside the player or a second full player.
- Up next inside the player is a compact preview or a route to the Queue sheet, not a second scrollable queue with duplicate management controls.

### Queue surface refinements

- Fixed header: `Queue`, source name and upcoming count.
- Segments: `Up next`, `History`, `Suggestions` when each has content.
- Row: 56 dp artwork, title two lines, creator/chapter metadata one line, duration aligned right and one 48 dp More.
- A row title is not allowed to run under the duration or More control. At 200% font, the row grows rather than clipping the second line.
- More contains Play next, Add or remove, Move earlier/later, Download and Share as applicable.
- Drag handle appears only after explicit `Edit` or `Manage order` activation.
- Selection and reordering use stable IDs. Visual indices are never persisted as playback identity.
- Empty queue explains why it is empty and offers one relevant action such as `Browse channels` or `Play next talk`.
- Current item remains visible in a pinned row while browsing History or Suggestions.

### Player cleanup summary

| Current player element | Final placement |
| --- | --- |
| Ambient artwork glow | Remove |
| Collapse button | Header, 48 dp |
| Player options | Header More, 48 dp |
| Audio/Video/Transcript tabs | Quiet mode control only when applicable |
| Creator avatar | Remove from common player |
| Follow/Save creator | Channel page or More |
| Quick speed strip | Speed sheet from utility row |
| Back skip | Outer transport slot if choose-forward/rewind variant is active |
| Forward skip | Outer transport slot if choose-forward/rewind variant is active |
| Play/Pause | Center transport, 64 dp |
| Sleep | More; active state in event rail or More badge |
| Clarity or Audio settings | More > Audio settings > Advanced |
| Share | More > Share |
| Queue | Utility row |
| Chapters | Utility row |
| Download | More; progress badge on More |
| Bookmark | More and transcript/player secondary actions |
| Sponsor event | Fixed event rail below timeline |
| About | Secondary content below primary player controls |

### Playback-start-to-motion contract

The player should feel immediate because the start command is issued before decorative enrichment. Required order:

1. User selects a playable object.
2. Selection appears in the mini player using cached title and artwork within the same frame or next frame.
3. A cached playable source is resolved and the media command is issued without waiting for transcript, sponsor, chapters, waveform, recommendations or prewarm work.
4. The full player opens immediately from the mini player while playback preparation continues.
5. Artwork and text render immediately. No full-screen skeleton is required for the player shell.
6. Buffering appears only when the player has actually remained without audible output for 250 ms.
7. Secondary metadata attaches after first audible frame without moving the primary art, title or transport.

Use the existing budgets in this report:

- Cached source command P50 under 150 ms and P95 under 350 ms.
- First audible cached playback P50 under 500 ms and P95 under 1.2 seconds.
- Remote source command P50 under 700 ms and P95 under 1.8 seconds on healthy Wi-Fi, with first audible measured separately.

No player-wide progress bar is shown for normal preparation. The only loading indicator is the Play button's buffering state, after the delay, plus one inline error if preparation fails.

### Open and close motion

- Full player open: one vertical rise from the mini player's bounds, 280 ms, decelerating. If a shared artwork transform is stable, it may move with the container; otherwise use one container translation plus an artwork fade.
- Full player close: reverse the same vertical axis, 220 ms. The mini player returns in its final position without a second bounce.
- Backdrop: no scale, rotate, blur or parallax. It may dim once.
- Content within the player shell crossfades or fades up no more than 120 ms after the shell begins moving. Content does not independently spring.
- Drag: the player follows the finger vertically. Release completes close when drag exceeds 25% of player height or downward velocity crosses the product threshold; otherwise it returns with one spring.
- Predictive Back uses the same vertical progress as drag. The release result matches the previewed destination.
- Mini-player expand and collapse use the same route and state. Do not implement two independent animation owners.
- System animation scale zero or reduced motion replaces transforms with an immediate state change or a 120 ms fade.
- No haptic on open, close, mode changes or ordinary Play/Pause.

### Player acceptance criteria

- Mini player exposes exactly one transport action and one whole-row expand destination.
- Full player exposes one collapse action, one More action, one three-slot transport row and three utilities.
- No ambient glow, glass, blurred backdrop or decorative bounce is present.
- Title wraps to two lines without colliding with metadata or transport controls.
- Queue title wraps to two lines without running under duration or More.
- Sponsor Undo is reachable for at least eight seconds with a 48 dp target and does not move the timeline.
- Playback command begins before full-player entrance animation completes.
- Cached content that becomes audible under 250 ms shows no buffering indicator.
- Closing the player returns to the same scroll position, tab and mini-player state.
- TalkBack announces collapse, More, Play/Pause, Rewind or Previous, Forward or Next, Speed, Chapters and Queue with contextual labels.

## Optical alignment, large text and responsive behavior

### Shared optical grid

| Item | Phone value | Tablet value | Rule |
| --- | --- | --- | --- |
| Page gutter | 16 dp | 24-32 dp | One scaffold-owned left and right gutter |
| Card gap | 12 dp | 16 dp | No arbitrary 10/14 dp differences within one family |
| Artwork-to-text gap | 12 dp | 12-16 dp | Text begins at the same x for every row type |
| Text-to-action gap | 8 dp | 8-12 dp | Action column never overlaps text |
| Action target | 48 x 48 dp | 48 x 48 dp | Target does not grow with font scale |
| Text top/bottom rhythm | 4/8 dp | 4/8 dp | Use 4 dp for title-to-meta, 8 dp between groups |
| Card corner | 8 dp | 8-12 dp | Shapes do not alternate by destination |
| Hero corner | 8 dp | 12-16 dp | Playlist and channel artwork keep one family |

### Text alignment

- Row titles and metadata are left aligned. Do not center card text in a grid or library row.
- A one-line title and its metadata share the same left edge. A two-line title uses the same first-line baseline across adjacent cards.
- The More icon is vertically centered on the combined title and metadata group. Do not align it to the artwork center, the progress line or the row center when the text block is offset.
- The text block reserves the action column before wrapping. Text never runs underneath the three dots.
- Duration and time labels use tabular figures and right alignment. They do not animate their width as numbers change.
- Quantity labels use singular and plural correctly: `1 talk`, `2 talks`, `1 download`, `2 downloads`.
- Metadata separators are a single centered dot with consistent spaces on both sides. Do not mix slash, pipe, bullet and comma in one surface family.
- Do not center-align descriptive paragraphs except in empty states, confirmations and the channel hero identity.
- Metadata that may be missing uses an ordered optional-slot model. Do not render fake `0 minutes`, `Unknown creator`, `0 subscribers` or an empty dot.

### Button and icon alignment

- All button rows share one height family: 40 dp secondary visual height, 48 dp target; 48-52 dp primary; 48 dp icon control.
- Icons and labels use an 8 dp gap unless the component is explicitly compact.
- A button's visible height may be 40 dp but its semantic target is at least 48 dp.
- Do not mix a 34 dp Play button, 36 dp chip, 38 dp top bar icon and 40 dp More button on one screen family.
- Play glyphs may be optically shifted 1 dp right because a triangle's visual mass is left-heavy.
- Chevron, More, play and close icons share vertical optical centers with their paired text.
- Icon-only actions have tooltip or visible adjacent label on first use where meaning is not universal.
- No icon is the only way to understand a destructive action. Pair it with explicit text.

### Long-title and large-font behavior

The following limits are fixed and apply to every device and font scale:

| Text role | Maximum lines | Overflow | Container behavior |
| --- | ---: | --- | --- |
| Mini-player title | 1 | Ellipsis | Information area expands only vertically within fixed mini height |
| Mini-player metadata | 1 | Ellipsis | Status text yields before title |
| Card title | 2 | Ellipsis | Card grows vertically; artwork size remains stable |
| Card metadata | 1 | Ellipsis | One optional fact is retained; trailing facts are dropped first |
| Row title | 2 | Ellipsis | Row grows to 84-96 dp |
| Queue title | 2 | Ellipsis | Duration and More remain reserved |
| Full-player title | 2 | Ellipsis | Reserved two-line region, no auto-shrink |
| Collection hero title | 3 | Ellipsis | Hero grows downward; actions move below it |
| Sheet title | 2 | Ellipsis | Subtitle may be one line; body scrolls |
| Toast or snackbar | 2 | Ellipsis | Action remains reachable on its own line if needed |

Large-text examples that must pass:

- A talk or channel title such as `Sony WH-1000XM5 - The Art of Listening` wraps to two lines without pushing the More target out of the card.
- A Bluetooth device label such as `Sennheiser Momentum 4 Wireless` occupies at most two lines in Audio settings and never overlaps its selected state or chevron.
- A queue title with a long episode name wraps to two lines while duration remains visible or moves to the metadata line at compact width.
- A playlist name at 200% font uses three lines in the hero and does not shrink the font to fit one line.
- A selected chip with a long language name grows to two lines or scrolls horizontally as a group; it does not clip the selected state.

Do not use automatic font shrinking to solve overflow. Use the documented maximum lines, width reservation, row-height growth and ellipsis.

### Responsive layouts

| Width class | Card behavior | Collection behavior | Player behavior |
| --- | --- | --- | --- |
| Compact under 360 dp | One grid column or horizontal shelf; 16 dp gutters; title two lines | Hero artwork 152-176 dp; actions wrap into two rows | Artwork capped by both width and height; utilities remain three 48 dp targets |
| Regular 360-599 dp | Two grid columns; 152 dp minimum item | Hero artwork 168-208 dp; Play and secondary action fit one row | Transport centered; title and event rail remain above fold |
| Medium 600-839 dp | Three grid columns; wider rails | Hero can use horizontal art plus identity block | Player uses wider art and may place About beside primary controls |
| Expanded 840 dp+ | Four grid columns or list-detail | Hero art 224-280 dp; actions align under identity | Player may use split layout with queue or transcript pane, but no nested cards |

Additional constraints:

- At 320 dp width, never force two 138 dp playlist cards. Use one column or a compact horizontal item.
- At landscape 480 x 320 dp, the player uses `min(width, height)` constraints for artwork and keeps transport reachable without scrolling.
- On foldables, the player does not draw controls across the hinge. The primary player stays in one pane unless the app explicitly supports dual-pane media.
- On tablets, the mini player aligns to the content pane and does not stretch into an empty full-width bar if navigation is in a side rail.
- At 200% font, buttons may wrap or grow vertically but their semantic target does not shrink below 48 dp.
- No card, button, chip or metric tile may clip text, reduce line height below the token value or place two labels on the same baseline.

### 200% font acceptance pass

Run every core surface at 1.0, 1.3, 1.5 and 2.0 font scale with width 320, 360, 411, 600 and 840 dp. The following must remain true:

1. More and Follow targets remain 48 x 48 dp or larger.
2. Titles wrap within the documented line limit and never enter the action column.
3. Card grids change column count before text becomes unreadable.
4. Metadata ellipsizes at word or semantic boundaries rather than clipping a single glyph.
5. Playlist hero actions move below the title rather than overlapping it.
6. Queue duration and More remain visible; the title uses the remaining width.
7. Mini-player status remains one line and does not grow the dock unpredictably.
8. Full-player transport remains reachable without horizontal scrolling.
9. Sheet footer actions remain fixed above the keyboard and system inset.
10. TalkBack traversal order remains card title, metadata, secondary action, then next item.

## Motion and loading refinement

### Motion roles

Only these motion roles should exist in the migrated common UI:

| Role | Duration | Use |
| --- | ---: | --- |
| Press | 100-120 ms tonal change | Buttons, cards and rows |
| Selection | 120-140 ms color or indicator transition | Tabs, chips, Follow state |
| Menu | 120-160 ms fade with optional 0.98 scale | Overflow and small selection menus |
| Sheet | 220-260 ms vertical container motion | Standard sheets and pickers |
| Page push | 180-220 ms shared-axis motion | Detail navigation |
| Player open | 280 ms vertical container motion | Mini player to full player |
| Player close | 220 ms reverse motion | Full player to mini player |
| Loading reveal | 150-200 ms fade after delay | Skeleton or buffering state |

No component may invent a separate spring for the same role.

### Motion cleanup rules

- Do not combine scale, haptic, glow and color transition on a normal card press.
- Do not animate Follow button width. Reserve a fixed minimum width for `Follow` and `Following`.
- Do not animate a card container height when filtering unless the card list itself is changing. Use stable slot geometry.
- Do not run `animateContentSize` around loading lists that are still receiving content. It compounds layout work and makes sheets breathe.
- Do not rotate or bounce three dots, chips, search icons or playback icons during ordinary state changes.
- Do not add parallax to text, artwork, card rails or page headers.
- Do not auto-rotate Home shelves, channel rails or recommendation modules. Manual horizontal scrolling and explicit refresh only.
- Do not fade or translate every list item independently when scrolling. The list itself is the motion.
- Do not animate time labels by width. Use tabular figures and update the text only.
- Do not make the mini player expand with one transform owner and the full player enter with another. One route owns the transition.

### Stable loading behavior

- Use opaque, flat skeleton blocks that exactly match final artwork and text geometry. No glass shimmer or moving highlight.
- Delay a skeleton for work that often completes in under 150-250 ms.
- Preserve stale cards while refreshing. A refresh may update content within fixed slots but must not flash a blank page.
- Never hide a playable cached item behind a Home or Search loading state.
- For a card image, keep the branded fallback visible until the image decode succeeds. Crossfade to the real image once.
- The player uses cached artwork and title immediately. It does not wait for fresh detail metadata.
- One loading owner per surface. A page does not show a full-screen loader, card skeletons, global progress and button spinners at once.
- Loading state animations respect reduced motion and screen-reader reading pace.

### Smoothness acceptance

- Player open and close hold the target refresh rate through the transition on supported mid-range devices; no frame longer than 32 ms in the measured P95 trace.
- A Home refresh does not move unrelated shelf positions.
- Scrolling a shelf does not start nested scale, alpha and translation work on every card.
- Opening More does not recompose an entire media list.
- The mini player does not change height when title, status or sponsor text changes.
- A follow, save or download state change does not resize the surrounding card.
- A sheet loading list does not resize its header or footer on each page of results.
- No automatic content movement occurs with reduced motion or TalkBack enabled.

## Card and player implementation sequence

### New component contracts

Add these before editing individual screens:

| Contract | Responsibility |
| --- | --- |
| `CadenceActionSlot` | 48 dp target, optical icon alignment, trailing column ownership |
| `CadenceOverflowButton` | More icon, contextual TalkBack label, expanded state, menu route |
| `CadenceOverflowMenu` | Anchored dropdown or structured sheet selection, action grouping and focus return |
| `CadenceArtwork` | Stable fallback, target dimensions, crossfade and playback badge |
| `CadenceMediaRow` | Two-line title, one-line metadata, optional progress, one action slot |
| `CadenceCollectionCard` | Playlist cover, two-line title, metadata and one optional More |
| `CadenceChannelCard` | Avatar, two-line name, one metadata line and one Follow action |
| `CadenceCollectionHero` | Artwork, title, metadata, Play and one secondary action |
| `CadenceTopBar` | Back, collapsed title and More with 48 dp targets |
| `CadencePlayerHeader` | Collapse and More, optional progress badge |
| `CadenceTransportRow` | Exactly three transport slots with semantic state |
| `CadencePlayerEventRail` | Fixed chapter, source, sponsor and sleep status slot |
| `CadenceUtilityRow` | Speed, Chapters and Queue with consistent states |

### Migration order

1. Define action target, typography, line limits, artwork shape and trailing-column tokens.
2. Implement `CadenceOverflowButton` and one menu presentation adapter.
3. Migrate playlist cards and rows, then validate two-line titles and 48 dp More targets.
4. Migrate channel cards and Follow controls, then validate fixed width and TalkBack state.
5. Migrate Search results to one trailing action.
6. Migrate Library collection rows and grid to adaptive columns and visible More.
7. Migrate Home recommendation actions and remove technical provenance from item menus.
8. Migrate playlist and channel top bars and heroes.
9. Migrate mini player to one transport action and one expand destination.
10. Migrate full player header, mode control, event rail, transport and utility row.
11. Move audio processing, share, sleep, download and creator state into More or their owning pages.
12. Add screenshot, accessibility, large-font and macrobenchmark gates before deleting old components.

### Files expected to change during implementation

| File | Planned responsibility |
| --- | --- |
| `Theme.kt` and new design files | Semantic colors, type roles, shape, motion and target sizes |
| `OshoDesignKit.kt` | Temporary adapters and new shared card, row, action and menu components |
| `LibraryScreen.kt` | Playlist rows, adaptive collection grid, visible More and current-state actions |
| `PlaylistDetailScreen.kt` | Three-slot top bar, restrained hero, grouped menu and track-row cleanup |
| `SearchScreen.kt` | One-action result rows and cleaner source hierarchy |
| `HomeScreen.kt` | Card action economy, listener-language menus and stable shelf geometry |
| `SeriesDetailScreen.kt` | Channel hero, stable tabs, More ownership and About cleanup |
| `MiniPlayerAndSheet.kt` | Mini-player simplification, full-player shell, event rail, transport and utility split |
| `app/src/androidTest` and benchmark module | Geometry, TalkBack, large-font, screenshot and motion verification |

No source file is changed by this report. The implementation should be separated into visual-system, card, navigation, player and test commits so each change can be rolled back independently.

## Card and player final acceptance checklist

### Cards and rows

- [ ] Every card has one clear destination.
- [ ] Every card has no more than one secondary action.
- [ ] Long press is never the only management route.
- [ ] More is hidden when no applicable action exists.
- [ ] More uses a 48 dp target and a 22 dp optical icon.
- [ ] More is centered on the title and metadata block, not the artwork or progress line.
- [ ] Play is absent from non-current discovery cards.
- [ ] Follow is absent as a trailing chip beside another action on the same row.
- [ ] Titles allow two lines in cards and rows.
- [ ] Metadata remains one line.
- [ ] Artwork and title align to the shared grid.
- [ ] No text enters the action column.
- [ ] No badge or action is overlaid on artwork without an explicit state role.
- [ ] Playlist covers use deterministic collages and fallbacks.
- [ ] Channel avatars use stable person or channel fallbacks.
- [ ] Current state has one clear indicator.
- [ ] Pinned state has one clear token.
- [ ] Follow state keeps stable width.
- [ ] Card press has no haptic.
- [ ] Card loading geometry matches final geometry.
- [ ] No nested card inside a page card.
- [ ] No internal source tier or purity language is visible.

### Playlist and channel screens

- [ ] Playlist top bar contains Back and More only.
- [ ] Playlist hero contains one filled primary action.
- [ ] Playlist Share is not duplicated.
- [ ] Playlist sort and reorder live in the list toolbar.
- [ ] Playlist management is grouped and destructive action is last.
- [ ] Playlist picker uses selection controls, not More.
- [ ] Channel top bar contains Back and More only.
- [ ] Channel hero has Play latest and Follow.
- [ ] Channel filter and sort live with the episode list.
- [ ] About is always available and uses source language, not diagnostics.
- [ ] Related channels and related talks are separated.
- [ ] Channel empty state distinguishes no releases from sync failure.

### Search and Home

- [ ] Search result exposes one trailing action.
- [ ] Search result labels include the object title.
- [ ] Save, queue and share do not duplicate the row's direct play action.
- [ ] Direct-link detection is a grouped banner, not a ranked content card.
- [ ] Home item menus do not include page customization.
- [ ] Recommendation reasons use listener language.
- [ ] Automatic rails do not rotate.
- [ ] Home refresh preserves unrelated positions.
- [ ] Thumbnail priority favors the first visible cards.

### Mini player

- [ ] Height is stable when text changes.
- [ ] Artwork is 44 dp for audio or 64 x 36 dp for video.
- [ ] Title and metadata are each one line.
- [ ] Only Play/Pause is a visible action.
- [ ] Whole information region expands the player.
- [ ] Hidden long-press bookmark is removed.
- [ ] Rewind and forward are removed from the mini player.
- [ ] Progress line does not move the dock height.
- [ ] Buffering appears only after the delay.
- [ ] Error uses one inline Retry interaction.

### Full player

- [ ] Header contains Collapse and More only.
- [ ] Mode control appears only when more than one mode exists.
- [ ] Artwork or video is the strongest visual.
- [ ] Title allows two lines and does not auto-shrink.
- [ ] Creator or source is a text destination without inline Follow.
- [ ] Timeline has a 48 dp touch region.
- [ ] Sponsor event uses the fixed event rail.
- [ ] Undo remains reachable for at least eight seconds.
- [ ] Transport has exactly three slots.
- [ ] Play/Pause is the strongest control.
- [ ] Speed, Chapters and Queue are the only utilities.
- [ ] Audio settings and technical DSP are behind More and Advanced.
- [ ] Share, Sleep, Download and Bookmark are behind More.
- [ ] Queue title wraps to two lines without clipping.
- [ ] No ambient glow, blur or translucent panel exists.
- [ ] Player opens from the mini-player position on one vertical axis.
- [ ] Close reverses the same axis.
- [ ] Reduced motion removes transforms.

### Modals

- [ ] One modal is visible at a time.
- [ ] Header, body and footer have distinct ownership.
- [ ] Long body lists have one scroll owner.
- [ ] Footer remains reachable with the keyboard open.
- [ ] Swipe, scrim and Back never commit destructive state.
- [ ] More returns focus to its trigger.
- [ ] Destructive action is separated and confirmed where needed.
- [ ] Technical actions use `Advanced`.

### Accessibility and large text

- [ ] Every action is at least 48 x 48 dp.
- [ ] Every icon has an object-specific label.
- [ ] Play/Pause states are announced on one clickable parent node.
- [ ] Selected chips and tabs expose selected state.
- [ ] Follow exposes selected state and the opposite action label.
- [ ] More exposes popup and expanded state.
- [ ] TalkBack order follows title, metadata, action and next item.
- [ ] No invisible covered content remains focusable.
- [ ] Text does not overlap at 200% font.
- [ ] Long device names, queue titles and playlist names wrap correctly.
- [ ] Reduced motion and animator scale zero are tested.

### Device verification

- [ ] Screenshot tests cover Home, Search, Library, Playlist, Channel, Queue, Transcript, Audio settings and full player at compact and regular widths.
- [ ] Large-font tests cover the same surfaces at 200%.
- [ ] Macrobenchmark records player open and close frame timing.
- [ ] Macrobenchmark records tap-to-cached-audible playback.
- [ ] Tap-to-selection appears within one frame of input.
- [ ] Cached playback meets the report's P50 and P95 budgets.
- [ ] No buffering indicator appears for audible playback under 250 ms.
- [ ] Sponsor event does not create layout shift.
- [ ] Home refresh does not reorder unrelated slots.
- [ ] TalkBack manual script passes on at least one physical device.

## Complete module coverage and remaining implementation audit

This section is the completion map for the whole app. It prevents the redesign from ending at Home and the full player while account, Library, transcript, sharing, video and system surfaces remain inconsistent. It is a specification of remaining implementation work. It does not add new finding IDs and does not change the verified 304-item register.

### Completion meaning

A module is complete only when all of the following are true:

1. Its default, first-load, stale, partial, empty, offline, permission-denied, recoverable-error and terminal-error states are designed.
2. Its loading state uses the final artwork and text geometry rather than a generic full-page block.
3. It has one state owner, one route or overlay owner, one scroll owner and one motion owner.
4. Its primary action is obvious, secondary actions are limited and technical actions are inside Advanced.
5. Its compact width, regular width, landscape, 200% font, TalkBack and reduced-motion states pass.
6. Its warm-cache path shows usable content without a skeleton flash or unnecessary top progress bar.
7. Its slow-network and interrupted-network states preserve prior usable content.
8. Its screenshot and interaction acceptance tests are part of release gating.

### Module status matrix

The matrix describes remaining work after the shared foundation changes. "Surface-specific" means the module still needs its own final-shape loading geometry, even when it uses shared primitives.

| Module or surface | Current evidence | Remaining implementation work | Required proof |
| --- | --- | --- | --- |
| Startup and app shell | `MA`, `APP`, startup state in `VM` | Separate shell readiness from auth, cache and recommendation readiness. Render the bottom bar, safe insets and cached mini player identity before remote enrichment. Remove any full-screen spinner after the shell can be drawn. | Shell visible budget, no blank frame, no duplicate startup loader |
| Authentication | `AuthScreens.kt:106-734` | Add field-level pending states, preserve entered values on recoverable failure, place server setup under Advanced and ensure the merge decision cannot be dismissed into a destructive default. | Process-death, rotation, back, error and 200% font tests |
| Account merge and profile | `AuthScreens.kt:1023-1182`, `MA:870` | Make merge and restore one explicit decision sheet with Cancel, Keep local and Use account. Keep progress inside the sheet and never let Back or scrim commit. | Merge commits only after explicit positive action |
| Onboarding | `OnboardingScreen.kt` | Keep one idea per page, one primary continuation action and one Back. Do not animate whole pages with competing scale, slide and fade owners. Offer Skip only where it does not discard required account work. | First-run completion, Back, reduced motion and large text |
| Home | `HOME:323-2513`, `HOME:3881-3922` | Replace abstract loading blocks with a committed Home skeleton snapshot that matches lead, rows, shelves and card widths. Stabilize shelf order, preserve stale content and remove per-card motion from list publication. | First-frame geometry, zero reorder on refresh, warm-cache no skeleton |
| Search idle | `SEARCH:161-404` | Keep recent, pinned and browse categories in stable slots. Recent removals should animate only the affected row, not the whole page. | Search field and idle content usable within one frame |
| Search typing and results | `SEARCH:300-304`, `SEARCH:709-720` | Use local results immediately, debounce remote work, show per-source partial progress and final-shape result rows. Do not slide, scale and fade the entire results page for every mode change. | Local under 100 ms P50, no full-page mode flash |
| Search quote results | `SEARCH`, quote FTS path in `TR` and `DAO` | Distinguish quote, caption and synthetic text. Show group counts and the exact reason for no verified transcript results. | Verified-only result fixtures and FTS budget |
| Library overview | `LIB:212-701` | Define the first-view hierarchy before tabs: continue, playlists, channels, downloads and saved material. Add a screen-level skeleton only for unpainted groups while cached groups render immediately. | Stable tab selection and stale groups remain visible |
| Library playlists | `LIB:3075-3665` | Use adaptive columns, stable cover identity, two-line titles and one owned-playlist More action. Remove Play overlays from every tile and eliminate chunked fixed two-column layouts. | 320 dp width, 200% font and long playlist title |
| Library channels | `LIB` channel tabs and shared channel components | Separate followed channels from recommendations. Follow is one stateful action; share and management belong in page-level More. Use one stable avatar fallback. | Follow state survives refresh and process recreation |
| Library downloads | `LIB` download groups and `DownloadWorker` state | Show queued, preparing, downloading, paused, verifying, complete and failed as distinct rows. Reserve progress geometry and do not reorder rows on every progress tick. | No layout shift during progress, file-size truth |
| Library bookmarks, history and progress | `LIB` media tabs | Use one canonical media row, stable sort and a clear distinction between position, bookmark and completion. Undo actions must not compete with snackbar queue. | Resume position correctness and undo timing |
| Series and channel detail | `DETAIL:148-2197` | Render a cached hero immediately, then fill optional About facts. Replace generic hero skeleton with cover, title, creator, action slot and row-sized episode placeholders. Keep Share only in page More. | Full and partial metadata fixtures, large text title |
| Playlist detail | `PLAYLIST:118-450` | Treat this as a route, not an independently sliding card. Provide a final-shape hero and track skeleton when unavailable; preserve cached tracks during refresh; move Share into More. | Direct deep link, cached route, invalid playlist |
| Mix detail | `MIX:84-431` | Keep the mix identity and source channels visible while tracks are curated. Use track-row skeletons with channel attribution rather than a generic list. Explain source and fallback when a channel cannot contribute. | Partial-source and zero-track states |
| Channel About | `DETAIL:984-2091` | Use an identity header, compact facts grid, short description, recent releases, related channels and attribution. Missing facts reserve a small slot instead of creating fake values. | Incomplete metadata and external-link tests |
| Mini player | `MP:383-904` | Show cached identity instantly. Keep Play/Pause plus one More action visible. Move bookmark, rewind, forward and technical status out of the compact surface. Reserve progress height. | Cached player appears without skeleton or layout jump |
| Full audio player | `MP:904-4490` | Make artwork/title/timeline stable before secondary data. Use one open and close transition owned by the player surface. Group speed, chapters, queue, sleep, download, bookmark and sharing behind More. | First audible path, open/close jank, queue-title wrapping |
| Focus mode | `MP:5431-5945` | Remove ambient multi-layer motion that competes with reading. Keep one quiet background tone change and a single mode transition. Add explicit Exit and no hidden controls. | Reduced motion and OLED/low-end frame test |
| Video and PiP | `VideoPlayerSurface.kt`, `MP` video modes | Keep video controls off the content when paused, reserve subtitle space, consolidate quality and subtitle settings and define PiP, fullscreen, rotation and audio-only transitions. | Rotation, PiP, captions, background playback |
| Queue and history | `MP:4496-5300` | Use a fixed header, one lazy body, one anchored row menu and a fixed bottom action rail. Show recommended items as optional rows with reason and source. Do not expose edit, reorder and per-row More at the same time. | Queue reorder, History toggle, long-title and empty queue tests |
| Transcript | `SyncedTranscriptView.kt`, `MP` transcript stage | Use verified transcript only. Show transcript-shaped text skeletons, unavailable and synthetic reasons, and one active-line scroll owner. Keep quote actions inside selected lines. | Cached load, unavailable state, line calibration, TalkBack |
| Chapters, speed, sleep, loop, bookmark and audio clarity | `MP:5311-4490` | Define which are common, which are Advanced and which are mutually exclusive. Remove no-op or permanently disabled controls. Use menus for discrete options and fixed sheets for longer settings. | Only supported controls render, one sheet at a time |
| Audio settings | `MP` clarity, audio track and device sheets | Put Auto, Voice, Headphones and device profile first. Put language, silence trimming and DSP parameters under Advanced. Reset must be scoped and reversible. | No unsupported options, reset semantics, A/B playback test |
| Playlist picker and add tracks | `PlaylistDetailScreen`, `PlaylistAddTracksSheet.kt:54-185` | Use a final-shape search field, selectable rows and fixed selection footer. Replace centered spinner with row skeletons. Disable Apply only when selection is empty and preserve it during retry. | Multi-select, IME, keyboard, empty and retry |
| Share and shared-playlist preview | `SHARE:65-343`, `MA:869-890`, shared link preview | Preview exact title, count, visibility and URL form. Keep pending progress inside the sheet. Remove duplicate share entries in detail pages. | Short link, offline link, browser preview and cancel |
| App settings and profile | `MA:938-1055` | Group Playback, Downloads, Privacy and Appearance. Move server setup and diagnostic options out of the default path. Every setting must show its actual scope and immediate effect. | Persistence, defaults, reset and account-scoped settings |
| Widget, Resume tile and external links | `OshoWidgetProvider.kt`, `ResumeTileService.kt`, manifest entry points | Make each entry resolve to the selected content without redoing unrelated startup work. Respect signed-out, removed-content and unavailable-player states. | Cold entry, signed-out entry and missing-content fallback |

### Global remaining work

These are cross-module jobs that must be completed once rather than patched separately in every screen:

1. **State model:** adopt immutable route snapshots with `Fresh`, `Stale`, `Partial`, `Empty` and `Failure` states. A boolean named `isLoading` is not enough to represent modern app behavior.
2. **Navigation and overlays:** one typed stack for tab, detail, player, player mode, modal and feedback. This removes local boolean collisions such as a share sheet, queue sheet and full player competing for Back.
3. **Scaffold and insets:** one route scaffold supplies gutter, status-bar inset, navigation inset, mini-player reserve and snackbar placement.
4. **Media row:** one row handles title lines, trailing action slot, progress, playing state, semantics and long text.
5. **Collection identity:** one cover resolver gives the same fallback and stable collage across Home, Search, Library, detail and share.
6. **Skeleton system:** one static skeleton primitive and a matrix of final-shape layouts, not one generic full-page shimmer.
7. **Motion system:** one motion owner per surface, one set of duration and easing tokens and a reduced-motion mapping.
8. **Image system:** one request owner, one decode target and one prefetch coordinator for every content ID.
9. **Feedback system:** one snackbar or inline status queue. Corrective Undo outranks routine success.
10. **Quality system:** screenshot tests, Compose semantics tests, Macrobenchmark traces, startup traces and network-condition fixtures for every module above.

### Dependency-ordered implementation sequence

The sequence expands the delivery plan later in this report. It is ordered so that UI components do not have to be built twice.

1. Define semantic tokens for surface, skeleton, motion, spacing, typography and state.
2. Add the route, overlay and feedback stack with Back priority and restoration.
3. Extract the shared scaffold, media row, collection header, artwork and action menu.
4. Replace loading truth with immutable route state that preserves stale data.
5. Build the static skeleton primitive and one skeleton layout per module in this matrix.
6. Migrate Home first because it has the highest reorder and loading risk.
7. Migrate Search and Library while preserving query, tab, filter and scroll state.
8. Migrate Series, Playlist, Mix and About routes with direct-link and partial-data tests.
9. Migrate mini player, full player and all player modes after the fast-start path is stable.
10. Migrate auth, onboarding, share, settings, widget and external entries.
11. Run the motion, latency, accessibility, screenshot and macrobenchmark gates before release.

## Industry-level skeleton system

### Why the current loading approach needs replacement

The app already has loading code, but it is not a skeleton system:

- `DK:251-271` creates an infinite moving gradient transition inside `rememberOshoShimmerBrush()`. Every caller that invokes it owns another animation, so several pending groups can create independent shimmer loops.
- `DK:353-400` draws a generic 48 dp artwork, title and metadata row. It does not reserve the final More/action column, progress line, two-line title height or surface-specific metadata.
- `DK:403-435` draws a centered 196 dp hero and generic rows. That geometry does not automatically match Series, Channel, Playlist or Mix final layouts.
- `HOME:3881-3922` uses abstract tiles and cards. Their widths and heights do not communicate which final Home slot is arriving.
- `SEARCH:300-304` can replace the result page with a whole loading mode; `SEARCH:709-720` then adds a full-mode slide, scale and fade.
- `MIX:275-277` uses generic track rows while source channels and mix identity are more specific.
- `PLAYLIST:153` can return before a playlist-specific loading state is drawn.
- Library has no one authoritative screen skeleton for its grouped content.
- `PlaylistAddTracksSheet.kt:171-185`, `MP:5082-5101`, `SyncedTranscriptView.kt:165-168` and `SHARE:230` use small or full spinners where the final content has a known row shape.

The replacement principle is: **a skeleton is not a loading screen. It is the final layout with content tones substituted for artwork and text.**

### Skeleton design rules

1. Preserve the final container's outer width, aspect ratio, corner radius and spacing.
2. Artwork skeleton occupies the exact final artwork box. Never use one generic square for square covers, circles, 16:9 video and wide hero art.
3. Text skeleton uses the final line height and width rules. A two-line title gets two text lines; a one-line metadata field gets one.
4. Reserve the final action column even when no fake icon is shown. The loaded More button must not move the title when it appears.
5. Reserve optional progress, badge and duration areas only when the final row will always have them. Do not animate the row taller as metadata arrives.
6. Do not draw fake Play, More, Follow or checkbox controls. An empty action slot is more truthful and calmer.
7. Do not show a skeleton for information already available from cache, route arguments, deep-link preview or the current player session.
8. Use one skeleton owner per pending region. If a parent is showing final-shape skeletons, child buttons and rows must not also show spinners.
9. Use opaque tonal blocks. No glass, blur, moving highlight, moving border or animated gradient sweep.
10. Use the loaded content's actual final height. Skeleton cards must not use arbitrary fixed heights that differ by viewport.

### Skeleton visual tokens

The values below should be semantic tokens in the design system. They map to existing theme surfaces rather than adding unrelated hard-coded colors.

| Token | Purpose | Target relationship |
| --- | --- | --- |
| `SkeletonSurface` | Main artwork and large block fill | One quiet step above the page background, opaque |
| `SkeletonTextPrimary` | Title-sized placeholder | Slightly stronger than secondary skeleton text but still below real text |
| `SkeletonTextSecondary` | Metadata placeholder | Lower contrast than title placeholder |
| `SkeletonControlSlot` | Optional reserved action/progress area | Same tone as the page or skeleton text at reduced weight; never a fake control |
| `SkeletonDivider` | Placeholder for a known divider | Existing hairline color at normal divider weight |

Contrast between skeleton tones should be visible enough to convey structure but not read as disabled content. Skeleton elements have `clearAndSetSemantics {}`; the region owner exposes one loading description and `busy` state.

### Skeleton motion

**Default:** static, opaque skeletons with no animation.

If product testing proves a pulse is useful:

- Use one shared animation owner per visible loading region, not one transition per block.
- Animate only alpha, not gradient position.
- Use a slow 1,800-2,200 ms two-way alpha change with a narrow range such as 0.96 to 1.0.
- Disable the pulse when reduced motion, animator duration scale zero, TalkBack or other accessibility reading mode is active.
- Stop the animation when the app is not resumed or the region is outside the viewport.
- Remove the pulse if it causes skipped frames, battery drain or visual distraction.

There is no moving shimmer in the target design.

### Skeleton timing and state machine

| Time or state | Behavior |
| --- | --- |
| Cached content available | Render it immediately. Do not show a skeleton or blocking progress bar. |
| First 0-180 ms | Keep the previous stable slot or an empty reserved slot. Do not flash a loader. |
| 180 ms and still pending | Fade in the final-shape skeleton over about 120 ms. |
| Content arrives | Replace the skeleton in place with a 100-140 ms crossfade. Do not artificially hold the skeleton. |
| Partial content arrives | Reveal only that region. Keep other reserved slots in their final geometry. |
| Stale content exists | Keep stale content visible and show one unobtrusive updating state. Do not cover it with skeletons. |
| Offline or terminal failure | Stop the skeleton and show one inline explanation plus Retry. Do not leave an infinite skeleton. |
| Slow request beyond about 8-10 s | Keep geometry stable and optionally show one plain status line such as "Taking longer than usual" with Retry. Do not create a second loader. |
| Warm navigation within cache lifetime | No skeleton on entry. Refresh may happen behind the committed content. |

Loading is a state machine, not a timer:

```text
Cached -> Fresh
Uncached -> Reserved -> DelayedSkeleton -> Partial -> Fresh
                         |                  |
                         +-> Failure <------+
Stale -> Fresh
Stale -> Failure(stale remains visible)
```

### Shared skeleton primitives

Create these primitives in the design system and make screen code compose them. They must not contain their own state owners.

```text
CadenceSkeletonBox(
    width, height or aspectRatio,
    shape,
    tone
)

CadenceSkeletonText(
    lineHeight,
    widthFraction or width,
    tone
)

CadenceSkeletonArtwork(
    shape, aspectRatio or exact size,
    optional state badge reserve
)

CadenceSkeletonMediaRow(
    artworkSize,
    titleLines,
    metadataLine,
    optionalActionSlot,
    optionalProgressSlot
)

CadenceSkeletonShelf(
    itemCount,
    itemRenderer
)

CadenceSkeletonHero(
    variant
)
```

Required variants:

| Variant | Artwork | Text and slots |
| --- | --- | --- |
| Talk row | 56 dp square, 8 dp corners | Two title lines maximum, one metadata line, optional 48 dp action slot and optional progress line |
| Video row | 64 x 40 dp, 8 dp corners | Two title lines, source and duration line, optional action slot |
| Channel row | 52-56 dp circle | Two title lines, handle/provider line, Follow slot |
| Audio shelf card | Final card width square, 8 dp corners | Two title lines, one metadata line, optional More slot |
| Channel shelf card | 64-72 dp circle | Two title lines, one metadata line, Follow slot |
| Playlist hero | 168-224 dp square | Three title lines maximum, owner/count line, primary and secondary action slots |
| Channel hero | Circle or final wide identity art | Title, creator/handle, facts row, Follow and More slots |
| Transcript line | No artwork | One to three text bars matching line height and speaker gutter |
| Queue row | 48-56 dp artwork | Two title lines, source line and 48 dp More slot |
| Share preview | Final thumbnail ratio | Title, count, visibility and action slot |

### Distance from the current implementation

1. Retire `rememberOshoShimmerBrush()` after all callers move to the static skeleton primitive.
2. Split the current generic media-row skeleton into final variants rather than adding parameters that still do not reserve the loaded geometry.
3. Replace `HomeLoadingSkeleton()` with a fixed editorial composition: one lead, one action slot, two horizontal shelf rows and two continuation rows.
4. Add a Series skeleton that includes cover, title, two metadata lines, two action buttons and episode rows at the final width.
5. Add a Playlist skeleton that includes hero, title, owner/count, Primary and More positions, and playlist track rows.
6. Add a Channel/About skeleton that includes identity, follow slot, facts and three content groups.
7. Add a Library skeleton that preserves the current selected tab and paints only uncached groups.
8. Add row skeletons to add-tracks, transcript, share, queue recommendations and player utility sheets.
9. Use one semantics announcement per loading region and mark every child decorative.
10. Add screenshot fixtures for skeleton and loaded states with identical outer geometry.

### Skeleton acceptance

- A screenshot overlay of skeleton and loaded state shows no movement in outer card, row, hero, action-slot or section boundaries.
- Warm cached navigation shows zero skeleton frames.
- A load completing before 180 ms shows zero skeleton frames.
- Skeleton exposure uses one animation owner or none.
- Reduced motion produces static skeletons.
- TalkBack announces one meaningful loading state per region, not one message per bar.
- No skeleton remains visible after terminal failure or offline state.
- No page shows a full-screen skeleton after the app shell has rendered.
- No skeleton contains glass, blur, gradient sweep or fake controls.

## Skeleton matrix by module

### Matrix rules

- The skeleton describes only content that is genuinely unavailable.
- A screen shell, route title, selected tab, Back control, search field and cached mini player render immediately.
- Each block below is a region, not necessarily a separate accessibility announcement.
- If data arrives partially, replace the corresponding block only.
- Cover skeletons use the final image size and shape at compact, regular and large widths.
- Text slots mirror the final typography, not arbitrary bars. A 16 sp title line reserves about 20-22 dp; body and metadata reserve their actual line heights.

### Surface-by-surface skeleton specification

| Surface | Skeleton composition | Reveal and replacement | Must not happen |
| --- | --- | --- | --- |
| Startup shell | No content skeleton after the shell is drawable. Show a static launch surface only for the unavoidable process/first-frame period. | Replace launch surface with the app scaffold and cached mini player. Auxiliary data uses region skeletons later. | Full-screen spinner while the user could already navigate or resume cached audio |
| Auth form | Form labels, inputs and primary button are real immediately. Only button label swaps to an inline pending label during submission. | Keep all fields and values mounted. Use a button-local progress state and inline error. | Skeletonizing the whole sign-in page or replacing user-entered text |
| Onboarding | Native page content and primary action are real. A small illustration slot may use a tonal placeholder only if an asset is being decoded. | Asset fades under the already-stable page copy. | Full-screen onboarding skeleton or auto-advancing placeholder |
| Home lead | Hero artwork at final width and ratio, two title lines, one source line, one metadata line and reserved primary action area. | Cover and text fade in together; action appears in its reserved slot. | A centered generic block or a different hero width before/after load |
| Home shelf card | Final card width, square cover, two title lines, one metadata line and optional More slot. | Cards paint in stable positions. Optional images can settle inside their cover boxes. | Cards sliding upward one by one or placeholders changing width |
| Home continuation row | 56 dp artwork, two title lines, one metadata query row, progress-line reserve and one action slot. | Reuse the last committed continuation rows while refresh runs. | Covering stale continuation data with skeletons |
| Search idle | Real search field and selected filter. Recent/pinned rows use final media-row geometry; Browse tiles use final category size. | Each group fades independently after the delay. | Full-page skeleton for an idle screen that should be usable |
| Search local pending | Search field remains active. Show up to six result-shaped rows in the first group, with source and action slots. | Local database results replace the group first; remote groups append by fixed section. | A single page-level `skeleton` mode that wipes idle and recent context |
| Search remote group | One heading bar plus three final result rows for that exact source. | Keep previous results and show the group's inline updating state. | Replacing all results because one remote source is pending |
| Search quote group | Speaker/verse gutter, two or three text-line bars and timestamp reserve. | Quote geometry stays fixed while verified matches arrive. | Mixing synthetic and verified quote skeletons without labels |
| Library overview | Stable tabs and visible cached groups. Each unavailable grouping card uses final collection-card geometry. | Populate groups independently; do not reconstruct the entire tab. | Screen-wide loader on tab switch when local cache is present |
| Library playlist grid | Adaptive final cover size, two title lines, one metadata line and optional More slot. | Use stable cover fallback until image loads. New rows fill reserved grid positions. | Fixed two-column chunking or a Play overlay on every skeleton |
| Library playlist row | 52 dp cover, two title lines, one metadata line and one 48 dp action slot. | Reveal image inside the artwork box without resizing the row. | One-line placeholder followed by a two-line loaded row |
| Library channel row/card | Final avatar circle, two title lines, handle/source line and Follow slot. | Follow control appears in reserved width, not as extra width added to the title. | Circular cover skeleton followed by square fallback or opposite |
| Library download row | 56 dp artwork, two title lines, progress track reserve, one status line and trailing action slot. | Keep progress geometry constant from queued through complete. | Reordering on every progress update or showing a spinner for queued state |
| Library bookmark/history/progress | Canonical media-row skeleton with explicit position or completed-state reserve where final content has it. | Render local groups as soon as queried; leave empty state if query completes empty. | Skeleton used as an empty state |
| Series hero | Cover at final 168-224 dp, three-line title reserve, creator line, facts row, primary and secondary action slots. | Cached identity appears first; optional facts and description fill later. | Centering every hero regardless of final alignment and action layout |
| Series episode list | Episode rows matching 64 x 40 video art or channel-specific art, title lines, duration and action slot. | Append into reserved rows with stable keys. | Generic 48 dp square for 16:9 episodes |
| Playlist hero | Final square cover, two or three title lines, owner/count line, primary action slot and More slot. | If route arguments contain title/cover, show them immediately and skeleton only missing facts/tracks. | Returning a blank page while playlist lookup is pending |
| Playlist tracks | Talk rows with 56 dp cover, two title lines, creator/duration line and action slot. | Preserve cached rows during refresh and reveal only added/removed positions. | Generic shimmer list replacing the playlist hero and toolbar |
| Mix hero | Final mix art, two title lines, source-channel line and action slot. | Identity arrives from route cache; track curation uses separate rows. | Describing the mix as an unknown generic list while sources are known |
| Mix source channels | Compact horizontal or row channel identity with stable avatar, name and contribution state. | Show channel identity before track ranking is complete. | Hiding known source channels behind the track loader |
| Queue current item | Real player identity is visible immediately; there is no queue skeleton for the current item. | Queue body can load below the fixed current/title area. | Skeletonizing playback controls or current title |
| Queue upcoming rows | 48-56 dp art, two title lines, source line and More slot. | Preserve existing queue while recommendations load underneath. | Per-row spinners for remote recommendation refresh |
| Queue recommendations | Row-shaped placeholders plus one reason/source slot; group label remains real. | Reveal recommended rows progressively inside a stable group. | Text plus small spinner replacing row geometry |
| Transcript pane | Header and playback identity real. Lines use speaker gutter, two or three text bars and timestamp reserve. | Existing cached transcript renders immediately; loading affects only the line body. | Generic full-pane spinner, especially when captions are unavailable rather than pending |
| Audio player shell | No skeleton for cached current item. Art, title, source, play state and timeline render immediately. | Secondary chapters, sponsor, transcript and queue metadata fill independently. | Full-player skeleton after the user has already selected a playable item |
| Video player shell | Poster at final 16:9 or selected aspect, title and controls real. Optional chapters/quality use sheet-local placeholders. | Video surface replaces poster without changing its frame. | Resizing the player frame when metadata arrives |
| Playlist picker | Search field and fixed footer are real. List rows use 52 dp art, two title lines and selection-check reserve. | Selection updates in place; new playlists append into stable rows. | Centered spinner instead of picker rows |
| Add-tracks sheet | Search field real, selectable track rows shaped like final content, footer shows selected count. | Selection check and count update without row movement. | Footer appearing late and covering already selected rows |
| Share sheet | Real title, final preview thumbnail, two text lines, visibility and action rows. | Pending link preparation appears inside the primary action or URL slot. | Centered spinner replacing share choices |
| Shared playlist preview | Final hero/title/count and first track rows are available from link data. | Resolve remote playlist into stable slots; keep preview identity on retry. | Blank modal with only a spinner |
| App settings | Section labels are real; only remote value rows may show small inline pending values. | Controls appear with their final dimensions. | Whole settings sheet skeleton or disabled controls with no explanation |

### Home skeleton composition

The first skeletons must look like Home, not like an inventory of boxes:

```text
[real compact header and search entry]

[hero art: final width and ratio]
[title line 1                         ]
[title line 2, shorter                ]
[source line                          ]
[play action reserve] [metadata line  ]

[section heading                      ] [See all reserve]
[square cover] [square cover] [square cover]
[2 title lines][2 title lines][2 title lines]
[metadata     ][metadata     ][metadata     ]

[section heading                      ]
[56 art] [2 title lines] [metadata] [action slot]
[56 art] [2 title lines] [metadata] [action slot]
```

Rules:

1. Use the actual shelf item width from the current device, not a fixed universal width.
2. Do not show a horizontal carousel of skeletons that immediately becomes a different number of full cards.
3. Preserve heading and section spacing exactly.
4. If Home has cached slots, keep them and skeleton only the missing slots.
5. If the whole feed is uncached, commit one complete skeleton composition and replace regions in place rather than publishing several different loading layouts.

### Detail-page skeleton composition

Series, Channel, Playlist and Mix should share an outer detail scaffold but not a generic body skeleton:

```text
[real Back] [real page action slots]

[final artwork shape]  [title line 1]
                       [title line 2, optional]
                       [owner / source / count line]
                       [facts reserve where permanent]
                       [primary action] [secondary action]

[real tabs or real section label]
[final-shape content rows or cards]
```

The outer scaffold, Back control and page action positions render immediately. Cover, text and rows are replaced inside their stable regions. For a direct-link preview, known title, cover and source render before the full detail request finishes.

### Library skeleton composition

Library must preserve context during load:

1. Keep the current tab, filter chips and sort state visible.
2. Keep local playlists, downloads and channels visible if already queried.
3. Add a compact inline updating indicator for the current group, if needed.
4. Skeleton only groups with no cached content.
5. Never replace a completed empty group with an indefinite skeleton.
6. Never change grid column count when items finish loading.

### Player and sheet skeleton composition

- The player is identity-first. If title, artwork or source are known from the selected item, they are never skeletonized.
- A queue recommendation section can use row skeletons below real queue content.
- Transcript lines use text skeletons only after the request is known to be slow.
- Playlist picker and add-tracks use media rows, not a full-sheet loader.
- Share uses its final preview layout, not a centered progress indicator.
- The footer remains in place while content loads or retries.

### Skeleton screenshot fixtures

Create paired fixtures for:

1. Home empty cache versus committed Home.
2. Search local-pending versus grouped results.
3. Library group-pending versus populated tab.
4. Series partial hero versus complete hero.
5. Playlist route-known skeleton versus loaded playlist.
6. Queue with real current item and pending recommendations.
7. Transcript pending versus verified transcript.
8. Playlist picker loading versus loaded.
9. Share preparing versus share ready.

For each pair, overlay the images and assert that external boundaries and interaction slots do not move.

## Sheet, playlist, card and player motion

### Motion diagnosis

The current code has good animation ingredients but too many independent owners:

- `THEME:269-285` defines navigation and player timings including 340 ms entry and 280 ms exit, while other surfaces choose their own 80-700 ms values and large decorative loops.
- `DK:1741-1808` applies `animateContentSize` to the entire common sheet, so loading and content growth can move the header and footer.
- `PLAYLIST:226-227` scales and fades hero artwork during scroll while the page also owns route and list motion.
- `SEARCH:709-720` combines full-mode slide, scale and fade.
- `LIB:695-701` combines horizontal slide, fade and scale during tab changes.
- `MP:1489-1492` combines fade and scale across player mode changes.
- The source scan found 36 spring calls, 33 `AnimatedVisibility` usages, eight `animateContentSize` usages and four `animateItem` usages. The issue is not the number alone; it is that many of them represent the same spatial change at different layers.

Target motion should feel quick because the UI acknowledges input immediately and then settles without fighting itself. It should not feel fast because every element is bouncing, scaling or sliding at once.

### Motion ownership

| Event | Sole owner | Effect allowed |
| --- | --- | --- |
| Bottom-tab change | App navigation scaffold | Crossfade with a small shared-axis movement for the content body only |
| Home to detail | Detail route owner | One push transition and one reverse pop transition |
| Playlist picker or any bottom sheet | Sheet presentation owner | Vertical position and scrim opacity |
| Mini player to full player | Player surface owner | One vertical expansion from dock to full surface |
| Player mode change | Player mode body owner | Content crossfade only |
| Overflow menu | Anchored menu owner | Local fade and at most 0.98 scale |
| Card press | Shared card component | Quiet tonal press or 0.98 scale, never both plus haptic |
| Queue reorder | Queue list owner | Row translation based on measured position, only during explicit reorder |
| Sponsor skip | Sponsor event slot owner | In-place fade or state change with no page movement |
| Selected transcript line | Transcript list owner | One active-line scroll and one selection tone |

Screens must not animate the same event again. A detail screen cannot slide while the route slides. A sheet body cannot fade in while the sheet slides unless the body fade begins after the sheet has established its position. A full player cannot scale while its route also fades.

### Motion token contract

| Token | Target | Use |
| --- | --- | --- |
| `PressMs` | 90-110 ms | Press/release tone or scale |
| `StateMs` | 120-160 ms | Selection, color, check and progress-state changes |
| `MenuMs` | 120-160 ms | Anchored menu and small popup |
| `ContentSwapMs` | 120-160 ms | Skeleton to content or mode-body crossfade |
| `TabMs` | 180-220 ms | Bottom-tab content transition |
| `SheetEnterMs` | 220-260 ms | Bottom-sheet vertical entry |
| `SheetExitMs` | 180-220 ms | Bottom-sheet vertical exit |
| `DetailEnterMs` | 240-280 ms | Main-to-detail route |
| `DetailExitMs` | 200-240 ms | Detail-to-main route |
| `PlayerEnterMs` | 260-300 ms | Mini-to-full player |
| `PlayerExitMs` | 220-260 ms | Full-to-mini player |
| `ReorderMs` | 160-220 ms | Explicit queue/list move |
| `FeedbackMs` | 120-180 ms | Snackbar/feedback entrance |

Use one decelerating curve for entry, one accelerating curve for exit and a smooth spring only where interaction velocity matters, such as sheet drag or reorder. Do not use medium-bouncy springs for layout, navigation, headers, artwork or cards.

### Player opening and closing

The target sequence:

```text
Tap mini player
-> dock is acknowledged immediately
-> full-player background begins from the dock area
-> cached artwork, title and controls appear in their final slots
-> player fills the screen on one vertical axis
-> secondary modes remain unmounted until requested
```

Rules:

1. The underlying Home, Search or Library page must not scale, blur or bounce.
2. Use one transform layer for the player surface. Do not animate every child independently.
3. Artwork may expand inside the player frame if the shared transition is stable, but title, metadata and controls must not scale from tiny to full-size text.
4. The player close gesture and Close button call the same state transition.
5. Closing reverses the same vertical axis and returns to the mini-player identity that initiated it.
6. Back, swipe down, system predictive Back and Close cannot trigger conflicting transitions.
7. Rapid open-close-open input reverses from the current progress rather than restarting from zero.
8. Playback commands are independent of the animation. Opening the player cannot delay audio control response.
9. Sponsor, transcript and queue loading must not change player geometry after the transition.
10. The full player avoids decorative background animation until the surface is otherwise performant.

### Bottom-sheet opening and closing

Use the sheet for playlist pickers, add-tracks, queue, chapters, audio settings, share, confirmations and long option sets.

Opening sequence:

1. Scrim fades in as the sheet begins moving.
2. Sheet translates upward on Y only.
3. Header appears at a fixed final position.
4. Body waits about 60-80 ms, then crossfades into the established frame.
5. Footer remains at its final position from the first visible frame.

Closing sequence:

1. Commit any explicit selection only before dismissal begins.
2. Body content does not slide a second time.
3. Scrim and sheet finish together, with the sheet allowed to finish slightly earlier.
4. Back and scrim dismissal use the same exit.
5. Destructive or dirty-state dismissal opens a confirmation instead of completing the close.

Geometry rules:

- Do not place `animateContentSize` on the full sheet container.
- Reserve sheet height before opening when the final collection size is known.
- For content-fit sheets, measure the final header/footer and use a stable body minimum while loading.
- Loading rows must not move the title, search field or footer.
- The keyboard changes body height, not the sheet's horizontal geometry.
- The footer remains reachable with the IME open.
- One body has one vertical scroll owner.

### Playlist interaction motion

There are two different playlist events:

**Opening a playlist detail route**

- Use the standard detail-route transition.
- The card, row or share preview remains the visual origin.
- The route header, hero frame and back control appear in final positions.
- Do not make the whole playlist card slide up as an independent modal inside a route.
- On close, restore the exact parent tab, scroll, filter and selected card.

**Opening a playlist picker or add-tracks sheet**

- Use the standard bottom-sheet vertical transition.
- The search field and fixed footer are stable from the first frame.
- Row selection checkmarks fade or change tone; rows do not jump.
- The selected count updates without resizing the footer.
- Creating a new playlist uses an in-sheet drill-down or replace route. It does not stack an unrelated modal behind the picker.

### Cards, shelves and lists

1. Cards appear in stable positions and fade content into their already-reserved boxes.
2. Do not stagger-animate every card during first load. At most, one section header and its content group may fade as a unit.
3. Do not animate list items on routine data refresh unless the user intentionally sorts or filters.
4. Use `animateItem` only for explicit user-driven moves such as queue reorder. Stable keys are mandatory.
5. A playing-state change may alter one row's tone or icon. It must not relayout the whole list.
6. Horizontal shelves scroll with user velocity. There is no automatic carousel motion during reading, TalkBack or reduced motion.
7. Cover image crossfade is off for cached images. Network images may fade inside the final cover box only.
8. Card press uses a quiet tonal response. Haptics are off by default and never accompany every three-dot or Play tap.
9. More menus open from the pressed item and do not cause the card grid to reflow.
10. Long titles reserve two lines in the final layout. The row height is calculated once from typography and width, not animated open when the title loads.

### Menu, three-dot and feedback motion

- The three-dot glyph itself is static.
- Menu entrance is a short fade with optional 0.98 scale anchored to the trigger.
- No bounce, rotation or haptic on menu open.
- More exposes expanded state and returns focus to the trigger on close.
- A menu closes before its destination sheet opens. Two overlays do not animate simultaneously through each other.
- Snackbar and undo feedback enter above the mini player without moving page content.
- Sponsor event and snackbar stay in separate occupied regions. They do not queue behind each other visually.

### Scroll-linked motion

- A detail toolbar may change background opacity as it becomes pinned.
- Optional hero artwork may fade under the toolbar, but does not continuously scale, rotate and parallax at the same time.
- Text never scales with scroll.
- One scroll offset drives the toolbar and hero. Separate effects derive from that same offset rather than starting independent animations.
- Recycled rows do not replay entrance animations when they return to the viewport.
- The active transcript line and its scroll anchor use one stable row height model. Playback ticks cannot trigger list-wide movement.

### Reduced-motion contract

When reduced motion or animator duration scale zero is active:

| Normal motion | Reduced motion |
| --- | --- |
| Detail route translation | 100-120 ms opacity change or immediate |
| Sheet vertical entry | 100-120 ms opacity change or immediate |
| Player expansion | 100-120 ms opacity change or immediate |
| Menu scale | Opacity only |
| Card press scale | Tone only or none |
| Hero scroll scale | No scale |
| Queue reorder translation | Immediate or 100 ms fade |
| Skeleton pulse | Off |
| Auto carousel | Off |

Playback continues normally. Reduced motion is not a reason to disable playback state feedback; it only removes unnecessary spatial movement.

### Motion performance rules

- Prefer `graphicsLayer` transforms over layout-affecting width, height or offset changes.
- Do not animate `height`, `width`, `weight` or full-sheet content size during ordinary interactions.
- A screen owns at most one persistent transition and one short local state transition at a time.
- Stop offscreen, paused and completed animations.
- Do not run infinite decorative animations on Home, cards, menus or the player.
- Keep one animation clock owner for skeleton pulsing if that optional design is adopted.
- Do not let motion work run on the critical first-audio path.
- Test stable IDs, item reuse and cancellation while navigating during an animation.

### Motion acceptance

1. Every navigation event has exactly one transform owner.
2. Interrupted player open and close reverses smoothly from current progress.
3. Sheet title, search field and footer do not move while rows load.
4. Playlist route open and close restores parent context.
5. No card slides independently during ordinary list load or refresh.
6. Queue title wrapping does not move neighboring rows during playback ticks.
7. Three-dot menus do not bounce, rotate or trigger haptics.
8. Sponsor event never changes timeline or transport geometry.
9. Reduced motion removes all translation and scale without breaking state.
10. Macrobenchmark shows no new frame-budget violations on player, sheet, Home scroll or route transitions.

## Runtime lag, latency and Compose optimization

### Latency model

The user experiences latency in five separate layers:

1. **Input acknowledgment:** a tap, tab or search key visibly changes state.
2. **Local content availability:** the app reads cache, database or route data.
3. **Network enrichment:** remote search, detail, recommendations or images arrive.
4. **Composition and rendering:** Compose builds and draws without jank.
5. **Playback availability:** media resolves, prepares and produces first audible output.

The interface should be correct at every layer instead of waiting for all five. A title can be visible while artwork loads; local search can be usable while one remote source is pending; the player can show identity while chapters or transcript load; and audio can start while secondary recommendation work continues.

### Current performance risks

- Large files combine state, data, layout and animation. `MP` is 6,226 lines, `VM` 4,913 and `HOME` 3,986 in the audited snapshot, making broad invalidation and safe refactoring harder.
- Home can publish several partial recommendation states during one load, causing broad list replacement. See `VM:929-998` and `RE:2268-2749`.
- Search can replace the page mode and animate the entire result surface while one remote source changes.
- Several screens calculate filtered, sorted or grouped lists during composition instead of consuming prepared immutable snapshots.
- Generic skeleton shimmer creates a separate infinite transition for each caller. See `DK:251-271`.
- `animateContentSize` is used on containers where body content or loading rows change. See `DK:1766-1772` and player/detail usages.
- Image presentation can be requested independently by Home cards, detail heroes, player artwork and share previews without one priority owner.
- Player selection state changes immediately, but media controller resolution, progress lookup and preparation can still serialize before media commands. See `PC:1266-1416` and `PC:1528-1535`.
- Device jank and first-audible latency are not currently proven by a Macrobenchmark module. The source report records this as a release risk, not a measured device failure.

### State and recomposition rules

1. Read state at the smallest leaf that needs it. The route scaffold must not recompose the whole Home feed for every playback tick.
2. Keep immutable `UiState` snapshots. Do not mutate lists in place or share mutable collections across screens.
3. Use `collectAsStateWithLifecycle()` and distinct state flows. A repeated equal snapshot must not invalidate Compose.
4. Use `derivedStateOf` for values that can change frequently but produce infrequent result changes. Do not use it to hide expensive work that belongs on a background dispatcher.
5. Filter, sort, group and search outside composition. Composable code renders prepared groups.
6. Avoid passing the entire app or view model state into every card. Pass a stable item UI model and typed action callbacks.
7. Use stable content identity. Do not use index-based identity for feed, queue, search, playlist or transcript rows.
8. Use stable Compose types for models. Lists, lambdas and mutable objects should be stabilized by architecture and immutable UI models, not suppressed by guesswork.
9. Do not key an effect to a large object when it only needs a stable ID or primitive.
10. Do not emit Toast or snackbar state from inside composition. Emit one typed feedback event from the action owner.
11. Separate playback progress, buffering, queue and recommendation state flows so a progress tick does not invalidate recommendations or detail metadata.
12. Coalesce rapidly changing download and playback progress updates. UI progress can update at a short frame interval without causing persistence or ranking work on every tick.

### Lazy list and scrolling rules

1. Use `LazyColumn`, `LazyRow` or grids for repeated content. Do not nest a large unbounded list inside a scrolling `Column`.
2. Provide stable `key` and explicit `contentType` for every lazy item.
3. Use one vertical scroll owner per screen or sheet. Video, transcript and nested lists must not create accidental nested vertical scrolling.
4. Preserve `LazyListState` across tab and route changes.
5. Do not animate every row on first composition. Recycled rows must not replay entrance motion.
6. Do not run per-row img transforms, equalizers or infinite transitions for offscreen rows.
7. Use measured movement and stable keys for explicit reorder. Do not run reorder animations for routine playback or recommendation updates.
8. Replace fixed two-column `chunked(2)` grids with adaptive columns so the app avoids unnecessary recomposition and layout changes at width transitions.
9. Sections should expose one stable list item per section or use controlled content types. A section must not be destroyed and recreated because its index changed.
10. Keep section headings real while their body skeletons load. The loaded row must occupy the same height as the skeleton row.

### Home performance

Home is a committed snapshot, not a sequence of events:

1. Load cached and disk snapshot candidates in parallel.
2. Rank, diversify and assemble the initial snapshot off the main thread.
3. Publish one immutable snapshot with stable slot IDs.
4. Keep committed cards visible during refresh.
5. Replace only eligible discovery slots.
6. Do not run a list diff that removes and reinserts unchanged items.
7. Do not use a newly generated random order for the same snapshot.
8. Prefetch only visible and near-viewport artwork.
9. Stop recommendation refresh work when Home leaves the foreground if the result is not needed for playback.
10. Record slot-level commit and visible-image timing so slow shelves are identifiable.

### Search performance

1. Update the query field synchronously and keep typing responsive.
2. Query local history and cached content immediately.
3. Debounce remote providers using one cancellable job. The target starting range is 220-300 ms after the last confirmed edit.
4. Cancel obsolete remote requests when the query changes.
5. Run independent providers concurrently with a bounded pool and independent timeout.
6. Publish each provider group separately without replacing the entire page.
7. Score, deduplicate and group off the main thread.
8. Reuse previously loaded result groups while a new remote request is pending when they are still relevant.
9. Do not rebuild filters or chips for every result row.
10. Use pagination or a bounded result count for each group. A remote source cannot monopolize the first screen.
11. Cancel image prefetch for queries that are no longer visible.

### Library and detail performance

1. Keep each Library tab behind its own immutable state and query.
2. Query only the selected tab plus a minimal adjacent prefetch; do not recompute all Library groups on every progress event.
3. Keep playlist covers deterministic and cached by playlist ID plus version.
4. Use paging for large bookmark, history or download collections.
5. Persist download progress out of band and update a compact UI status map.
6. Detail routes should consume a cached identity and cached first page before requesting enrichment.
7. Related-content calculations belong behind a use case with a result cache.
8. Large About descriptions should render a short preview until expanded, not create a massive composition on first open.
9. Keep route arguments in saved state so returning to a detail page does not repeat network resolution unnecessarily.
10. Cancel chapter, waveform, transcript and related-content work when the detail route is dismissed, unless an active player needs it.

### Image and thumbnail pipeline

Thumbnail visibility is a product priority, but it must be one coordinated pipeline:

```text
visible item ID
-> canonical image key
-> exact size/aspect request
-> memory cache
-> disk cache
-> bounded network fetch
-> sample/decode for target size
-> draw inside final artwork box
```

Rules:

1. One content ID has one canonical image request key across Home, Search, Library, detail, player, queue and share.
2. Do not let multiple composables launch duplicate requests for the same visible artwork.
3. Request decode dimensions from the actual measured artwork size. Never decode a full-resolution hero image for a 48 dp row.
4. Use aspect-ratio crop consistently for each artwork type.
5. Preserve a deterministic fallback from content identity, not from the first loaded item or image.
6. Prioritize visible artwork over nearby prefetch and over hidden route prewarm.
7. Prefetch the next viewport window with a small concurrency limit. A reasonable starting point is two screenfuls and three in-flight image requests, to be tuned by device tests.
8. Cancel prefetch that has left the viewport.
9. Do not crossfade cached images. Network images may fade within the stable cover box.
10. Text and card layout render before the image completes.
11. Keep memory and disk caches within platform-aware budgets. Do not grow disk cache without user-visible storage policy.
12. Avoid decoding full video frames for thumbnails when a deterministic remote poster or generated cached thumbnail is available.
13. If a Home card has no image, preserve a stable branded fallback rather than leaving the card as an indefinite skeleton.
14. Track visible-image P50/P95 and duplicate request count.

### Startup performance

Split startup into explicit phases:

```text
Process
-> first drawable shell
-> cached settings and player session
-> selected tab snapshot
-> network and recommendation enrichment
```

Rules:

1. Do not hold the shell for auth, remote recommendations, transcript checks or recommendation ranking.
2. Do not add a cosmetic minimum splash duration.
3. Read cached player identity and settings early enough to render the mini player and correct theme.
4. Run only required migrations on the critical path. Defer non-blocking maintenance.
5. Warm image and media caches off the startup frame path.
6. Cancel splash-only work when a direct deep link or widget entry provides a more specific route.
7. Add baseline profile coverage for startup, Home scroll, detail navigation and player open.
8. Measure startup per API level and device class, not only on a high-end emulator.

### Playback first-audible path

The complete fast-start specification appears earlier in the report. From a runtime perspective:

1. Selection and identity update immediately.
2. Resolve the selected media source with a timeout and cached fallback.
3. Issue cached or directly resolvable media commands as early as possible.
4. Do not await transcript, sponsor lookup, chapters, waveforms, share metadata, recommendations or image enrichment before play.
5. Cache controller/service readiness where safe.
6. Delay buffering UI until actual media buffering is confirmed, and never show it for sub-250 ms starts.
7. Prewarm at most the next likely item after first audible output. Prewarm cannot compete with current playback or visible scrolling.
8. Keep DSP setup off the main thread and fail open to normal playback if clarity processing cannot initialize.
9. Publish first-audible and first-stable-playback telemetry separately.

### Database and network concurrency

1. No database query or parsing on the main thread.
2. Use indexed projections and pages rather than loading an entire table for a card screen.
3. Use FTS for quote and transcript text search.
4. Bound parallel remote requests. A starting maximum of three or four providers is safer than firing every source at once.
5. Apply request timeout, cancellation and one classified retry policy with backoff where safe.
6. Deduplicate concurrent requests for the same cache key.
7. Respect lifecycle and connectivity. Do not keep refreshing a hidden tab.
8. Prefer local-first results and mark source freshness.
9. Preserve stale data on failure and expose Retry at the failed group.
10. Coalesce Worker progress and use transaction boundaries for queue or playlist mutations.

### Memory and battery

- Keep image, video-frame and transcript caches under explicit budgets.
- Release video surfaces and decoders when not visible.
- Do not retain duplicate episode lists for Home, queue, detail and recommendation feeds when they share a model table.
- Stop infinite animations when offscreen, paused or in reduced-motion mode.
- Avoid blur, large translucent overlays and repeated full-screen gradients.
- Avoid repeated high-frequency recomposition for playback progress.
- Keep macrobenchmark traces for cold start, Home scroll, search typing, detail open and player open/close.
- Record battery and network use for recommendation/image prefetch on cellular.

### Surface latency budgets

These budgets complement the release budgets later in the report. Measure at least 30 iterations on a supported low-end device and a current mid-range device.

| Interaction or state | P50 target | P95 target | Measurement rule |
| --- | --- | --- | --- |
| Tap acknowledgment | Under 50 ms | Under 100 ms | Pressed, selected or progress state visibly changes |
| Bottom-tab content acknowledgment | Under 80 ms | Under 180 ms | Selected indicator and stable content frame change |
| Cached mini-player identity | Under 50 ms | Under 120 ms | Existing session visibly appears after shell |
| Cached detail first frame | Under 150 ms | Under 400 ms | Header and known identity are drawable |
| Cached Home committed snapshot | Under 250 ms | Under 800 ms | First usable shelf appears |
| First network-enriched Home shelf | Under 800 ms | Under 2.5 s | First remote slot commits without feed reorder |
| Local search result group | Under 100 ms | Under 250 ms | Local matches visible after query |
| First remote search group | Under 800 ms | Under 2.5 s | One provider group visible without whole-page replacement |
| Search query cancellation | Under 40 ms | Under 100 ms | Obsolete result cannot replace current query |
| Sheet header visible | Under 80 ms | Under 140 ms | Header and scrim begin at final geometry |
| Sheet settled | 220-260 ms | Under 300 ms | Motion complete, header/footer stable |
| Cached player identity | Under 50 ms | Under 120 ms | Art/title/state appears in final player slots |
| Player surface settled | 260-300 ms | Under 340 ms | Full surface reaches final position |
| Cached audible playback | Under 500 ms | Under 1.2 s | Existing first-audible release budget |
| Remote first audible | Under 1.5 s | Under 3.0 s | Existing first-audible release budget |
| Cached queue body | Under 100 ms | Under 300 ms | Existing queue rows visible |
| Recommended queue group | Under 600 ms | Under 1.8 s | Recommended rows or explicit empty/failure |
| Cached transcript body | Under 100 ms | Under 300 ms | Verified cached lines visible |
| Share preview ready | Under 100 ms | Under 300 ms | Preview title/identity and choices are visible |
| Cached visible artwork | Under 80 ms | Under 250 ms | Image appears in final art box |
| Network visible artwork | Under 300 ms | Under 1.2 s | Image appears without layout change |
| Settings sheet usable | Under 80 ms | Under 180 ms | Controls visible, pending values are local only |
| Janky frames in committed scroll | Under 1% | Under 3% | Macrobenchmark or Perfetto frame timing |
| Slow-frame count during player open/close | Under 1% | Under 3% | Frame timing over repeated open/close |

The P95 target is a release gate; the P50 target is the design expectation. Do not trade correctness or stale-content availability to hit a cosmetic transition budget.

### Benchmark scenarios

Add a macrobenchmark or equivalent repeatable performance suite for:

1. Cold start to drawable shell with empty cache and warm cache.
2. Warm start from notification, widget and Resume tile.
3. Home first content and refresh with local cache, normal network and slow network.
4. Home scroll with mixed cached and network artwork.
5. Search typing, local query, remote grouped results and rapid query replacement.
6. Library tab switch with populated local groups.
7. Detail open from Home card, cached repeat open and direct deep link.
8. Playlist route open, playlist picker open and selection update.
9. Sheet open while body rows load.
10. Player open/close from the mini player at multiple artwork states.
11. Cached and remote first audible playback.
12. Queue open, row reorder, recommendation enrichment and history toggle.
13. Transcript cached load, active-line scroll and verified-search result.
14. Share preview preparation and cancellation.
15. Reduced motion and 200% font smoke runs.

Each benchmark records frame timing, first-content timing, trace sections, device model, API level, refresh rate and build type.

### Compose performance review

Before accepting a module migration:

- Inspect recomposition counts during playback ticks, scroll, query typing and image arrival.
- Confirm playback progress does not recompose Home, Search, Library, detail or unrelated player modes.
- Confirm one card image update does not recompose the containing shelf.
- Confirm a playback state tick does not rebuild the entire queue list.
- Confirm route and list keys remain stable through refresh.
- Confirm no composition contains list sorting, deduplication, network orchestration, database access or image decode.
- Confirm lazy item content types are explicit.
- Confirm `animateContentSize` is absent from the screen and sheet containers listed in this report.
- Confirm no repeated `remember` creates a new animation clock for each skeleton block.
- Confirm no hidden list is subscribed to high-frequency state.
- Run Compose compiler reports to detect unstable parameters introduced by the refactor.

### Trace and observability additions

Extend the trace list later in the report with:

- `shell.first.draw`
- `shell.cached.session`
- `home.snapshot.assemble`
- `home.slot.commit`
- `home.image.visible`
- `search.query.cancel`
- `search.group.commit`
- `library.group.query`
- `detail.identity.draw`
- `detail.enrich`
- `image.request.dedupe`
- `image.prefetch.cancel`
- `sheet.header.draw`
- `sheet.content.commit`
- `player.identity.draw`
- `player.surface.settle`
- `queue.recs.commit`
- `transcript.first.line`

Record counts and latency, not user content. Use privacy-safe screen, source and state categories.

### Runtime acceptance

- No main-thread disk, network, FTS, sorting or image decode.
- Warm cached navigation shows content without a skeleton flash.
- One image content ID produces at most one in-flight request.
- Home replaces only changed slots and does not reorder unrelated sections.
- Search cancels obsolete requests and retains current-query truth.
- Player first audible path contains no transcript, sponsor, chapter, waveform, related-content or recommendation dependency.
- Sheet rows loading cannot move the fixed header or footer.
- No measured regression above the published frame and latency budgets is accepted without a documented exception and owner.

## Remaining controls and options cleanup

### Control hierarchy

Every visible control belongs to exactly one level:

| Level | Meaning | Placement |
| --- | --- | --- |
| Primary | The main outcome of the current surface | One strong action in the expected position |
| Secondary | A common supporting action or current state | One adjacent control or More |
| Utility | Frequently useful while listening but not part of the primary flow | Full-player More or a fixed utility row |
| Advanced | Technical, infrequent or diagnostic | Advanced section inside More or Settings |
| Destructive | Removes, resets or overwrites | Separated confirmation |

If a control does not fit one of those levels, it should be removed from that surface.

### Visible action budgets

| Surface | Maximum visible controls | Required placement |
| --- | --- | --- |
| Home/discovery card | 0-1 secondary action | One More only when management actions exist; otherwise no action icon |
| Search result row | 1 primary result action | Entire row opens result; one More only when it has at least two secondary actions |
| Library playlist/channel row | 1 secondary action | More for owned/manageable content; current Play/Pause may replace it |
| Library grid item | 0-1 secondary action | More only for owned/manageable collections |
| Playlist detail toolbar | Back plus More | Search can appear in the fixed content toolbar if it is a core playlist action; Share belongs in More |
| Channel detail toolbar | Back plus More | Filter only when detail content has real filterable groups; Share belongs in More |
| Mini player | Play/Pause as the only visible action | Whole information region expands the player; no rewind, forward, Save or More in the compact surface |
| Full-player header | Collapse plus More | Mode switch only when more than one real mode exists |
| Full-player core utility area | At most three utilities | Queue, Chapters and Speed only when available and genuinely useful |
| Full-player transport | Previous, Play/Pause, Next | No extra visible transport controls |
| Queue row | One row action plus edit affordance | More opens a row menu; reorder controls appear only in explicit edit mode |
| Transcript line | Selection actions only after selection | Share quote, copy and seek; no global technical toolbar in the reading body |
| Sheet footer | One primary plus optional Cancel/secondary | Fixed, right-aligned, same geometry on every sheet |
| Auth form | One primary submit plus recovery links | Server/config options belong under Advanced or developer setup |
| Onboarding | One continuation action plus Back | Skip only if it does not break required setup |

### Consolidation map

| Current control area | Target common path | Target More path | Target Advanced path |
| --- | --- | --- | --- |
| Playback transport | Previous, Play/Pause, Next, timeline | Queue | None |
| Speed | Current speed text in playback area if already selected | Preset speed list | Custom speed only if truly supported |
| Chapters | No persistent chapter button when fewer than two chapters | Chapters sheet | None |
| Queue | Queue sheet accessible from player utility area | Shuffle, repeat, sort, clear while in queue | None |
| Sleep | No persistent sleep button | Sleep timer | None |
| Download | No duplicate download button in detail and player | Download or Remove download | Quality only when choice is supported |
| Bookmark | No hidden long-press-only bookmark on mini player | Add bookmark or View bookmark | Line calibration/diagnostics |
| Share | Page-level More | Share talk, episode or playlist | Offline export only if supported |
| Audio clarity | No permanent technical meter or several competing DSP buttons | Audio settings common presets | Mono, normalization, silence trim and exact processor parameters |
| Audio track/language | Only when alternate tracks exist | Audio track selection | Source diagnostics |
| Loop A/B | No persistent control on the main player | More or a loop menu | None |
| Account/profile | Sign in, profile name and account action | Manage account or merge | Supabase/server configuration |
| Playlists | Open playlist, Play if it has a real direct-play contract, More | Edit, reorder, pin, duplicate, delete | None |
| Channels | Follow near identity, page content | Share, mute, manage notifications | Source or diagnostic details |

### Full-player simplification

The full player should read as one clear listening surface:

```text
[Collapse]               [More]

              Artwork or video

Title, maximum two lines
Creator or source

Timeline
Elapsed                                      Remaining

[Sponsor event slot when active]

[Previous]          [Play/Pause]          [Next]

[Queue]             [Chapters]            [Speed]
```

Rules:

1. Play/Pause is the only large high-contrast control.
2. Previous and Next use the same visual weight.
3. Utility controls use the same 48 dp target and restrained icon weight. They do not become pill-shaped primary buttons.
4. Speed, Chapters and Queue disappear when unavailable instead of rendering disabled decoration.
5. Technical audio controls are not shown as a row of large buttons.
6. Share, Sleep, Download, Bookmark and source details live in More.
7. No control duplicates an action already present in More.
8. The mode switch appears only when audio, video or focus is actually available for the current item.
9. A sponsor skip event uses a reserved event slot and one Undo action. It cannot push the transport downward.
10. Queue title wrapping is independent of transport and timeline geometry.

### Three-dot rules

The three-dot button is a management affordance, not card decoration.

Show More only when:

1. At least two meaningful actions exist, or one management action cannot fit naturally elsewhere.
2. The object is owned, editable, queueable or otherwise actionable by the current user.
3. The menu can open from the current surface without accidentally stacking behind another modal.

Do not show More when:

1. The only action is opening the card.
2. The only action is Follow, which is already visible.
3. The item is a read-only discovery result with no secondary actions.
4. The row is currently playing and the same menu is reachable from the full player or queue.
5. It would create a More button on every Home card, every grid tile and every row without adding distinct value.

Placement:

- Reserve one 48 x 48 dp slot at the trailing edge.
- Align the glyph optical center, not an arbitrary fixed inset.
- Vertically center the slot against the title and metadata group.
- Never reduce title width by adding More dynamically. The final title layout includes the reserved slot.
- More has an object-specific TalkBack label and expanded state.
- Closing the menu returns focus to the same More button.

### Cards and row cleanup

Remove these patterns across the app:

- Play plus More plus Save on the same search row.
- Play overlay on every playlist cover.
- Chevron plus More plus Play in one media row.
- Follow pill plus inline Share inside a discovery channel card.
- Progress text that changes row width.
- Hidden long-press-only management.
- Equalizer, border, background fill and title color all indicating the same playing state.
- Multiple badge types on one artwork corner.
- An action slot rendered when there is no action.
- A disabled Play/More control with no explanation.

Keep:

- One destination in the main card/row region.
- One secondary management/state control when warranted.
- One current-playing signal.
- One stable progress line when progress is relevant.
- Two title lines where long names require them.
- One clear empty or unavailable state instead of a disabled control.

### Player option cleanup

The target hierarchy for audio processing:

```text
Audio settings
  [Off] [Voice] [Headphones]
  Device profile: Automatic

  Playback
  Audio language: available tracks only
  Skip silence: only if supported and verified
  Normalize volume: only if separately implemented

  Advanced
  Mono center
  Clarity strength
  Exact processor configuration
```

Rules:

1. A listener choosing Voice must not need to understand several DSP processors.
2. Only one preset is selected at a time.
3. Advanced controls are collapsed by default.
4. Unsupported controls are removed, not disabled with unexplained labels.
5. Reset is scoped to the current audio settings and never resets playback or personal data.
6. Any strong processor has an audible comparison method and a clear bypass.
7. Technical diagnostics never appear in the default player.

### Auth, onboarding and settings cleanup

- Authentication starts with one primary action and one recovery path.
- Account merge/restore is a decision, not a dismissible warning with a destructive default.
- Server configuration is not part of the ordinary signed-in settings path.
- Onboarding uses one message and one next action per page.
- App settings are grouped as Playback, Downloads, Notifications, Privacy, Appearance and Account.
- Reset actions use confirmation and exact scope.
- Diagnostic logging, cache internals and network endpoints live under Advanced or developer mode.
- No setting exists unless its effect is observable, persisted and user-scoped correctly.

### Sheet action cleanup

- Delete or Remove is visually separate from common actions.
- Cancel, Done or Apply is the single primary footer action.
- If loading prevents the action, preserve the footer and explain why.
- Do not show both Reset and Apply when the interaction can be immediate and reversible.
- Do not place a second More inside a sheet whose rows already have one anchored menu.
- Long option sets use a scroll body; short option sets use rows with no nested card.
- Every action label states the object or outcome, not just `OK` or `Options`.

### Control audit acceptance

1. No card or row has more than one secondary action.
2. No discovery card has an empty or decorative three-dot button.
3. The mini player has one visible transport action.
4. The full player has exactly three transport slots and one clear primary control.
5. Every technical audio option is under More and Advanced.
6. Every visible control performs a distinct, working action.
7. Every icon target is at least 48 x 48 dp.
8. Every menu closing returns focus to the trigger.
9. Long labels wrap or ellipsize without moving neighboring controls.
10. Large text causes actions to reflow by layout rules, not overlap or auto-shrink.

## Industry quality release gates

The following gates apply to every tab, detail route, player surface, sheet, account screen and system entry. A visually attractive screenshot is not evidence that a module is complete.

### Gate 1: State completeness

Every module must have reviewed and tested states for:

| State | Required behavior |
| --- | --- |
| First load, uncached | Final-shape skeleton after delay, with real shell and fixed interaction geometry |
| Refresh with stale data | Existing usable content remains visible, with one inline updating state |
| Partial data | Known groups and identity render; missing groups use local skeletons |
| Complete | Final content and actions, no loading residue |
| Empty | One cause, one useful next action and no fake placeholder |
| Signed out | Account context explained without destroying local listening where allowed |
| Offline | Cached content remains usable; uncached regions show failure plus Retry |
| Permission denied | Exact permission and recovery action, not a generic error |
| Recoverable failure | Prior content remains and the failed region exposes Retry |
| Terminal failure | Stable explanatory state with safe exit or recovery |
| Content removed | Clear unavailable state and no playback ghost |
| Queued or processing | Progress semantics, cancel where safe and stable row geometry |

Any module that uses an infinite skeleton for empty or terminal failure is release-blocked.

### Gate 2: Layout and visual system

Each module must pass:

1. Shared screen gutter and section spacing.
2. Shared typography roles with no arbitrary one-off sizes in the final implementation.
3. Semantic color tokens and opaque surfaces. No glass, blur or decorative glow.
4. One primary visual focus per screen.
5. Cards only for repeated items, modals or genuinely framed tools. No page section is a floating card.
6. No card nested inside another card.
7. Artwork-to-text and text-to-action spacing follows the component contract.
8. More, Play and Follow slots have stable final positions.
9. Two-line title behavior and one-line metadata are tested with long real names.
10. No interactive text or icon is hidden under the mini player, bottom navigation, snackbar or keyboard.
11. Buttons, chips, tabs, toggles, menus and numeric controls use the expected control type instead of text-shaped workarounds.
12. Theme surfaces, dividers and state tones remain readable in the supported appearance modes.

### Gate 3: Skeleton and loading

- Shell renders before data.
- Warm cache shows no skeleton.
- Fast work under 180 ms shows no skeleton.
- Skeleton geometry is paired with loaded screenshots.
- Text skeletons reserve final line count and line height.
- Artwork skeletons reserve final shape and aspect ratio.
- Action, progress and metadata slots are stable.
- One loading owner exists per region.
- No generic full-screen loader exists after the shell.
- No moving shimmer or per-block infinite animation.
- One accessible loading announcement per region.
- Offline and failure stop the skeleton.
- Skeletons are static under reduced motion.

### Gate 4: Motion

- One owner per spatial transition.
- Player open and close reverse on one axis.
- Sheet header and footer do not move during body load.
- Playlist route open and close restore exact parent context.
- Cards do not slide individually during normal load.
- Menus do not bounce or trigger haptics.
- Three-dot geometry is static.
- Queue title wrapping does not relayout during playback ticks.
- Sponsor event does not move timeline, transport or page content.
- Rapid repeated navigation cancels or reverses current work without duplicate overlays.
- Reduced motion and animation scale zero remove spatial transforms.
- Macrobenchmark finds no new jank regression.

### Gate 5: Runtime and latency

- No main-thread network, database, FTS, sorting or decode work.
- State is immutable and filtered/grouped outside composition.
- Stable keys and content types are present for every lazy list.
- One image content ID has one in-flight request owner.
- Visible artwork has priority over prefetch.
- Search cancels obsolete network work.
- Home commits stable slots without unrelated reordering.
- Player first-audible path is independent of transcript, sponsor, chapter, waveform, image and recommendation enrichment.
- Stale data remains usable through refresh failure.
- P50/P95 budgets in this report are instrumented and recorded.
- Startup, Home, Search, detail, sheet, player and transcript traces are available in release artifacts.

### Gate 6: Accessibility

- Every actionable node is at least 48 x 48 dp.
- Every icon has a specific accessible name.
- Play/Pause is one parent action with current state.
- Follow, selected tabs, chips and edit mode expose selected or checked state.
- More exposes popup and expanded state.
- Loading, buffering, sponsor skip, Undo and errors use correct live or status semantics without repetitive announcements.
- Skeleton children are decorative and the region announces loading once.
- Native focus order follows reading order.
- Back, predictive Back, sheet close and menu dismissal restore focus.
- No covered content remains focusable.
- Contrast meets 4.5:1 for normal text and 3:1 for large text and controls.
- 200% font has no clipped titles, hidden actions or overlapping metadata.
- Reduced motion and TalkBack can disable auto-advancing motion.

### Gate 7: Device and input coverage

Required viewport and device checks:

| Category | Required coverage |
| --- | --- |
| Phone width | 320, 360, 412 dp |
| Large phone or foldable width | 600, 700-840 dp |
| Tablet width | 840 dp and wider, including list-detail behavior |
| Landscape | Short-height player, detail and sheet layouts |
| Font scale | 100%, 150%, 200% |
| Motion | Standard, reduced motion, animator duration scale zero |
| API | Lowest supported API, API 29, API 31, API 35/36 |
| Refresh rate | 60 Hz and 120 Hz device where available |
| Input | Touch, TalkBack, hardware keyboard and IME |
| System UI | Gesture navigation, three-button navigation, PiP and predictive Back |

### Gate 8: Network, cache and failure

Test every network-dependent module with:

- Warm cache and fast network.
- Cold cache and fast network.
- Slow 3G-equivalent connection.
- High latency and packet loss.
- Provider timeout.
- One provider failing while another succeeds.
- Full offline.
- Captive portal or malformed response.
- Process death during loading.
- Route dismissal while loading.
- Query changes while remote search is pending.
- Image failure after text succeeds.
- Transcript unavailable versus transcript pending.
- Download interrupted and resumed.

The expected behavior is always the same: keep valid local content, isolate failure to the affected region and offer one recovery action.

### Gate 9: Visual regression suite

Screenshot tests must cover at minimum:

1. Home idle, loading, loaded, refreshing, stale, empty and error.
2. Search idle, typing, local results, partial remote groups, empty and quote results.
3. Library overview and each populated, loading and empty tab.
4. Playlist grid, playlist row, playlist detail, picker and add-tracks sheet.
5. Channel discovery card, channel detail, About, full and incomplete metadata.
6. Series detail, episode list and partial enrichment.
7. Mix detail, no tracks and partial channels.
8. Mini player, full audio player, Focus and video surface.
9. Queue, history, transcript, chapters, audio settings and share.
10. Auth, account merge, onboarding and settings.
11. Skeleton and loaded pair for every final-shape loading region.
12. 200% font at compact and regular widths.
13. Reduced-motion state where a transform is replaced.

Pull-request visual checks must fail on unintended geometry movement, not only pixel color changes.

### Gate 10: Release evidence

A release candidate is not ready until the build has:

- Passing unit, instrumentation, Compose UI and screenshot suites.
- Macrobenchmark output for startup, Home, Search, detail, sheet and player.
- Baseline profile verification.
- Frame-jank report on at least one low-end and one current device.
- Accessibility scan plus a manual TalkBack script result.
- Network-condition test report.
- Large-font and landscape screenshot report.
- Reduced-motion report.
- Crash-free and ANR metrics from the previous release or beta.
- No open P0 issue and no unexplained P1 issue affecting a primary flow.
- An owner, exception reason and expiry for any accepted budget miss.

### Release-blocking anti-patterns

Do not release with any of these:

- Full-screen skeleton or spinner after the app shell can be drawn.
- A card grid that changes column count or item size after images load.
- Home feed reordering unrelated shelves during refresh.
- A sheet whose header or footer moves while rows load.
- A mini player with hidden mandatory management actions.
- A full player whose second visible row of technical controls competes with Play/Pause.
- A three-dot button on every card despite no useful actions.
- A menu that opens behind another sheet or player mode.
- Sponsor skip moving the timeline or transport.
- Queue titles changing neighboring row geometry during playback progress.
- Transcript content that cannot identify verified, synthetic or unavailable origin.
- Playback first-audible path waiting on recommendation, image or transcript work.
- Search results from an obsolete query replacing current results.
- Skeletons that continue forever after a terminal failure.
- Unbounded animation loops on offscreen or hidden surfaces.
- An unmeasured performance claim presented as complete.

### Industry-ready completion statement

The app is complete when every row in the module matrix meets Gates 1-10, every skeleton matches its loaded geometry, every surface has one motion owner, every primary flow meets its latency budget, and warm-cache use is visibly faster and calmer than the current experience. The intended result is not a busier premium interface. It is a quiet, fast, predictable listening app where every control, cover and transition has a clear reason to exist.

## Premium modal system

### Modal types

| Type | Height | Structure |
| --- | --- | --- |
| Action sheet | Content-fit up to 55% | Title, optional subtitle, actions, safe bottom. |
| Selection sheet | 55-75% | Title, search/filter, list, fixed Apply if needed. |
| Settings sheet | 70-90% | Title, tabs, scroll body, fixed Reset/Apply. |
| Confirmation | Content-fit | Title, body, Cancel and destructive action. |
| Full player | Full screen | Player shell, mode body, shared events. |
| Media picker | 75-92% | Header, search, list, fixed selection footer. |

### Modal geometry

- Top corners: 24 dp.
- Drag handle: 36 x 4 dp, centered, 12 dp from top.
- Header: 56-64 dp, title left aligned, optional subtitle below.
- Close or overflow target: 48 dp trailing.
- Header divider: 0.5-0.75 dp.
- Body horizontal padding: 16-20 dp.
- Body bottom padding: 16 dp plus footer.
- Footer: 64-72 dp plus navigation inset.
- Scrim: opaque dark neutral, no blur.
- Maximum one vertical scroll owner.

### Standard modal header

```text
                      [drag handle]
Title                                           Close
Optional subtitle
------------------------------------------------------
```

If a Back arrow is required for drill-down, use Back rather than a close icon. Titles remain one line with ellipsis; long context belongs in the subtitle.

### Standard modal footer

```text
[secondary action]                 [primary action]
```

- Primary action aligns right.
- Destructive confirmation uses full-width or clearly separated red text/button.
- Footer never scrolls away.
- IME padding is applied to the footer and body.
- Disabled and loading states preserve button dimensions.

### Modal state rules

1. One modal stack.
2. One top modal receives Back.
3. Swipe/back/scrim dismissal never commits.
4. Dirty drafts show an explicit Keep editing or Discard dialog.
5. Opening a dependent modal replaces or pushes exactly one route, never toggles an unrelated boolean.
6. Feedback appears inside the top modal.
7. A bottom sheet does not open behind the full player.
8. Queue, transcript, chapters, audio settings and share are mutually exclusive modes unless explicitly designed as nested drill-down.

### Alignment examples

**Queue picker**

```text
Add to playlist                         Close
Choose where this talk will be saved
------------------------------------------------
[art] Playlist title
     12 talks, private
[art] Another playlist
     4 talks, shared
------------------------------------------------
                          [New playlist]
```

**Delete confirmation**

```text
Remove download?                        Close
This frees 84 MB. The talk remains in your library.
------------------------------------------------
[Cancel]                        [Remove download]
```

**Audio settings**

```text
Audio settings                          Close
Choose how spoken audio sounds
------------------------------------------------
[Off] [Voice] [Headphones]
Device profile                 Automatic >
------------------------------------------------
Playback
Audio language                 English >
Skip silence                   Off >
Advanced                       Collapsed >
------------------------------------------------
                         [Done]
```

## Alignment and polish pass

This is a required final screen-by-screen pass after components are migrated. It is not a layer of last-minute margins.

### Global checks

- Every screen uses one scaffold-supplied gutter.
- Every page title starts at the same x coordinate.
- Section headings share one y relationship to content.
- Tappable trailing actions share one right-edge alignment.
- All interactive nodes are at least 48 x 48 dp.
- All numeric time values use tabular figures.
- All icons have optical centers, not just geometric centers.
- All text roles come from the type system.
- All colors come from semantic tokens.
- All sheet headers and footers share height, padding and action alignment.
- No content is covered by the mini player, snackbar or keyboard.
- No text overlaps after 200% font scaling.
- No section uses more than one card nesting level.
- No blurred content appears behind text or controls.
- No decorative shadow is used to explain hierarchy that surface tone should explain.

### Optical alignment specifics

1. Artwork edge and title edge align; artwork is not centered against the entire row when trailing actions exist.
2. Play icons are nudged 1 dp toward the optical center where needed.
3. Single-line metadata aligns to title baseline, not icon center.
4. Progress bar starts at screen gutter, not under the artwork, unless the row is explicitly an inset card.
5. Primary buttons have equal visual weight across sheets.
6. Header icon and title centers share the same horizontal band.
7. Empty states sit approximately one third below the top, not dead-center behind the dock.
8. Nested text groups use 4/8 dp rhythm, not arbitrary 6/10/14 combinations.

### Motion polish

- Player open begins from the mini player's vertical position if technically practical.
- Backdrop does not scale.
- Sheet entrance uses one vertical translation and fade.
- Detail push uses one shared-axis motion.
- List reorder uses the actual measured row distance.
- Scroll image fade is subtle and optional; no parallax on text.
- Progress animation is continuous but never causes numeric labels to jitter.
- Selected tabs crossfade indicator and label color together.

## Theme and component code plan

### Design system files

Create the following structure inside the existing app package before a module split:

```text
ui/design/
  CadenceTheme.kt
  CadenceColors.kt
  CadenceTypography.kt
  CadenceSpacing.kt
  CadenceShape.kt
  CadenceMotion.kt
  CadenceIcons.kt
components/
  CadenceTopBar.kt
  CadenceBottomBar.kt
  CadenceMediaRow.kt
  CadenceShelfCard.kt
  CadenceCollectionHeader.kt
  CadenceButton.kt
  CadenceChip.kt
  CadenceSegment.kt
  CadenceScaffoldSheet.kt
  CadenceArtwork.kt
  CadenceFeedback.kt
```

The existing `Osho...` component names can remain as temporary adapters during migration. Do not maintain two permanently different component systems.

### Theme migration rules

1. Introduce semantic roles in `Theme.kt`.
2. Keep old aliases for one migration window.
3. Migrate one screen family at a time.
4. Remove raw color and radius literals from migrated files.
5. Add a lint or script that fails new raw values in production UI.
6. Screenshot the old and new state before deleting the adapter.
7. Do not change data or navigation in the same commit as a visual migration unless required.

### Component migration order

1. Theme colors, typography, spacing, shape and motion.
2. Artwork and fallback.
3. Buttons and icon buttons.
4. Chips and segments.
5. Media row.
6. Shelf card.
7. Collection header.
8. Top bar and bottom dock.
9. Scaffold sheet and confirmation dialog.
10. Player shell and timeline.
11. Queue, transcript and audio settings.
12. Screen-level cleanup.

### Screen migration order

1. Search, because it exposes the shared row, filters, empty and loading states.
2. Library, because it tests dense rows, selection and downloads.
3. Series and Channel, because it tests identity, About and related content.
4. Player and queue, because they have the highest behavioral risk.
5. Home, after atomic snapshot and image priority are implemented.
6. Settings, onboarding, auth and share surfaces.

## Premium UI acceptance criteria

### Visual

- No glass, blur, decorative glow, orb or arbitrary gradient is present in the common UI.
- Every screen uses the same gutters, title hierarchy and section rhythm.
- Artwork is the strongest visual element on media surfaces.
- Cards are used for repeated objects or true framed tools, not every section.
- The first viewport of every screen has one clear primary action or content focus.
- No text overlaps or clips at 200% font scale.
- Light and dark appearance checks are completed, even if the first release remains dark-only.

### Components

- Media rows support two-line titles and 48 dp actions.
- Modal headers and footers are fixed and aligned.
- Primary and secondary buttons share one height system.
- Segments and chips no longer cycle values accidentally.
- Selected, disabled, loading, failed and unavailable states all exist semantically.
- No component defines its own local font-size scale.

### Modals

- Every sheet has fixed header, one body scroll and safe footer.
- No modal opens behind another modal.
- Scrim, swipe and Back never commit.
- The keyboard does not cover the primary action.
- Long list, large font and landscape tests pass.

### Performance and motion

- Player open/close has one motion owner.
- Home scroll has no nested animation on content.
- Motion follows reduced-motion settings.
- No image blur or expensive backdrop effect runs during navigation.
- Image prefetch is viewport-first and deduplicated.

### Product clarity

- Common audio settings require no DSP knowledge.
- Internal source-tier terms and scores never appear.
- The user can identify the source and recommendation reason without opening details.
- A failed source does not look like an empty result.

## Legacy audit disposition

The 84 findings below are the accepted baseline from `docs/cadence-ui-audit.md`. `Keep` means the finding remains current. `Refine` means the risk is real but the old evidence or remedy needs narrowing. `Retire` means the exact old claim is no longer accurate and must not be implemented literally; a narrower replacement appears in the new register where needed.

| ID | Priority | Current disposition | Current action |
| --- | --- | --- | --- |
| G01 | P1 | Keep | Resolve with the typed navigation stack and playlist restoration test. |
| G02 | P2 | Keep | Route stack carries the parent tab and selection semantics. |
| G03 | P2 | Refine | Keep one measured dock inset, not another guessed constant. |
| G04 | P1 | Refine | The old white-on-white theme claim is fixed; measure remaining alpha text and inactive controls. |
| G05 | P2 | Keep | Migrate call sites to typography roles, not more raw sp values. |
| G06 | P2 | Keep | Adopt component shape families. |
| G07 | P1 | Keep | 48 dp semantic targets and complete action labels. |
| G08 | P2 | Keep | Selection semantics per filter, segment and tab family. |
| G09 | P2 | Retire | Old action-pill claim is stale; keep disabled/busy tests for callers but do not rewrite the component as if it lacks state. |
| G10 | P1 | Refine | Sheet now bounds some content, but still lacks a fixed header, body and footer contract. |
| G11 | P1 | Refine | Actionable timeout is now 7.5 seconds; frontmost-surface ownership and geometry remain unresolved. |
| G12 | P2 | Keep | Use window size class and font-scale-aware action wrapping. |
| G13 | P2 | Keep | Standardise Play next versus Add to queue. |
| G14 | P2 | Keep | Remove competing motion and haptic feedback. |
| G15 | P2 | Keep | One offline reason and action model across tabs. |
| G16 | P2 | Keep | Move display strings and accessibility labels into resources. |
| H01 | P2 | Keep | Add object-type affordances to Quick Jump. |
| H02 | P1 | Keep | Correct time, depth, new and unplayed predicates. |
| H03 | P2 | Keep | Show all active filters, not only genre. |
| H04 | P2 | Keep | A topic fallback must be labelled and must not broaden the whole feed silently. |
| H05 | P2 | Keep | Move Home customization into a stable page action. |
| H06 | P2 | Keep | Use one reversible Hide from Home model with Undo. |
| H07 | P2 | Keep | Expose profile name and real listening distribution. |
| H08 | P3 | Keep | Reduce editorial shelf competition and remove internal terms. |
| H09 | P2 | Keep | Distinguish followed-channel activity from suggested discovery. |
| S01 | P1 | Refine | The sort menu now exposes Fewest/Most talks; ensure labels match actual metrics and unsupported options stay hidden. |
| S02 | P1 | Keep | Apply one shared range predicate after remote merge. |
| S03 | P1 | Retire | The preview card body now calls preview in current source; keep tests for preview versus full talk but remove the old defect text. |
| S04 | P1 | Retire | The player now exposes Audio, Video and Transcript modes; replace with transcript provenance and unavailable-state findings. |
| S05 | P2 | Keep | Keep stale local hits and distinguish source failure from true zero results. |
| S06 | P2 | Keep | Give Back, field Clear and Reset separate semantics. |
| S07 | P2 | Keep | Carry source identity and downloaded episode count. |
| S08 | P2 | Keep | Reduce trailing actions and permit two title lines. |
| S09 | P2 | Keep | Distinguish category browsing from a seeded search. |
| S10 | P2 | Keep | Separate recent searches from pins and make clearing reversible. |
| S11 | P1 | Keep | Route Explore All to a real catalog destination and restore Search on Back. |
| L01 | P2 | Keep | Show layout and sort controls only when they have an effect. |
| L02 | P2 | Keep | Distinguish empty library, filtered empty and load failure. |
| L03 | P1 | Keep | Group downloads by stable series identity, not display title. |
| L04 | P1 | Keep | Use one destructive-confirm and Undo policy. |
| L05 | P2 | Keep | Separate Save, Pin, Follow and Bookmark by object. |
| L06 | P2 | Keep | Create and edit are forms, not search surfaces. |
| L07 | P2 | Keep | Validate before dismissal and keep failure in the form. |
| L08 | P2 | Keep | Move low-frequency actions into More. |
| L09 | P2 | Keep | One setting must have one switch owner. |
| L10 | P2 | Keep | Bulk operations must respect visible scope and disclose it. |
| L11 | P2 | Keep | Define Earlier using event time and calendar boundaries. |
| D01 | P1 | Keep | Playback must receive the selected stable track ID. |
| D02 | P1 | Keep | Reorder by stable IDs in an explicit custom-order view. |
| D03 | P1 | Keep | Collection transport uses queue-source identity. |
| D04 | P2 | Keep | Empty collections get one valid primary action and disabled semantics. |
| D05 | P2 | Keep | Unify episode and chapter row contracts. |
| D06 | P2 | Keep | One horizontal gesture owner per screen. |
| D07 | P1 | Keep | Resolve bookmarks by stable episode ID from storage. |
| D08 | P2 | Keep | Mark displayed range only with explicit wording and Undo. |
| D09 | P2 | Keep | Separate minimum length, error and true empty states. |
| D10 | P2 | Keep | Provide accessible move and remove actions with recovery. |
| D11 | P3 | Keep | Share a collection header contract across playlist and mix. |
| P01 | P1 | Keep | Configured seek values drive labels, icons, gestures and media actions. |
| P02 | P1 | Keep | Play, Pause and buffering names belong on the clickable parent. |
| P03 | P1 | Keep | Capture episode and position when the bookmark sheet opens. |
| P04 | P1 | Keep | One bookmark delete command with one recovery surface. |
| P05 | P1 | Keep | Use one caption preference and episode match in portrait and fullscreen. |
| P06 | P2 | Keep | PiP availability must be visible before invocation. |
| P07 | P2 | Keep | One speed set and one sleep formatter everywhere. |
| P08 | P2 | Keep | Clear history must change durable history or say session only. |
| P09 | P2 | Keep | Separate A-B activation from control visibility. |
| P10 | P2 | Keep | Preserve gestures only as shortcuts with visible equivalents. |
| P11 | P2 | Keep | Replace Clarity and DSP terminology with Audio settings and Advanced. |
| P12 | P2 | Refine | The reader is now wired, but filtered auto-scroll and no-match behavior still need tests. |
| P13 | P2 | Keep | Expose audio versus video download choice when supported. |
| P14 | P2 | Keep | Use a 48 dp interactive scrubber region around a slim visual track. |
| P15 | P3 | Keep | Name and persist interval chimes separately from sleep. |
| P16 | P1 | Keep | Keep player errors in the player with explicit Retry until recovery. |
| A01 | P0 | Keep | Dismiss never commits a cloud merge; require explicit verified choices. |
| A02 | P2 | Keep | Field-level errors, correct password labels and guest access. |
| A03 | P2 | Keep | State the real topic minimum and adapt tile layout. |
| A04 | P2 | Keep | Stop automatic welcome changes during reading and reduced motion. |
| A05 | P2 | Keep | Share and Copy use the same readiness state and local feedback. |
| A06 | P1 | Keep | Disclose partial portable playlist content or export all tracks. |
| A07 | P2 | Keep | Preview exact quote and attribution before image export. |
| A08 | P2 | Keep | Separate Restore backup, Import subscriptions and Export notes. |
| A09 | P3 | Keep | External entry points derive labels from the current player state. |
| A10 | P1 | Keep | Separate close-local-detail from dismiss-incoming-preview. |

## Additional findings register

The following 220 findings are current-source findings and required product gaps. They are deliberately split by ownership area so work can be assigned and verified without treating the app as one large redesign ticket.

### Architecture

- **AR-01 P1 - Core screens are too large to reason about safely.** Evidence `MP` 6,226 lines, `VM` 4,913, `YT` 4,522, `RE` 4,294, `HOME` 3,986, `DK` 3,946, `LIB` 3,723, `PC` 3,622. Gap: state, network, persistence and layout are intertwined. Fix: split by feature use case and extract presenters and stateless UI. Acceptance: no production Kotlin file above 1,200 lines except generated code; each extracted unit has a named owner and tests.
- **AR-02 P1 - Network, cache and UI decisions are mixed in `MainViewModel`.** Evidence `VM:929-998`, `VM:1986-2144`, `VM:2858-2872`. Gap: a ViewModel performs remote search, disk cache, ranking, merge and presentation decisions. Fix: move these into repositories and use cases returning typed results. Acceptance: ViewModel only maps actions to use cases and exposes immutable state.
- **AR-03 P1 - Navigation state is not a single serializable model.** Evidence `MA:350-397`. Gap: `detailStack`, active slugs, modal booleans and ViewModel state can disagree. Fix: create `AppNavigationState` with typed routes and one reducer. Acceptance: save and restore reproduces the same screen, overlay, tab and args after process death.
- **AR-04 P2 - Shared singletons hold mutable caches without ownership rules.** Evidence `VM:702`, `TR:49`, `RE:1916-1945`, `APP:225-243`. Gap: memory, disk and session caches have different eviction and invalidation rules. Fix: define cache scopes and invalidation keys per data type. Acceptance: every cache has owner, max size, TTL and clear trigger documented and tested.
- **AR-05 P1 - Recommendation orchestration performs remote discovery work inline.** Evidence `RE:2307-2352`, `RE:2578-2620`, `RE:2624-2749`. Gap: feed assembly waits on YouTube graph, RSS, avatars and scoring. Fix: split candidate producers, scoring and committed assembly. Acceptance: no network call directly publishes into the committed feed.
- **AR-06 P1 - Content identity is inferred from slugs and prefixes.** Evidence `PC:1618-1620`, `VM:1549-1553`, `LINK:311-313`. Gap: provider, kind and parent are encoded as string conventions. Fix: introduce `ContentRef(kind, provider, id, parentId, canonicalUrl)`. Acceptance: playback, share, search and recommendation pass `ContentRef` rather than parsing slugs.
- **AR-07 P1 - Transcript schema cannot represent provenance or availability.** Evidence `ENT:181-190`. Gap: only `isWordAligned` exists. Fix: add `SourceKind`, `Status`, `engineVersion`, `language`, `generatedAt`, `confidence`, `contentHash` and `isSynthetic`. Acceptance: no synthetic content can load without a visible provenance label.
- **AR-08 P2 - Important modes and filters are stringly typed.** Evidence `HOME:1347-1369`, `SEARCH:573-629`, `MP:1320-1352`. Gap: arbitrary strings drive playback, scope and tab behavior. Fix: replace with sealed types or enums at feature boundaries. Acceptance: invalid mode cannot compile or is rejected at one adapter.
- **AR-09 P1 - Playback start has no explicit staged use case.** Evidence `PC:1266-1416`. Gap: selection, resolution, preparing, first frame, enrichment and persistence are one method. Fix: extract `ResolvePlayback`, `StartPlayback` and `EnrichPlayback`. Acceptance: each stage is independently testable and first frame does not await enrichment.
- **AR-10 P2 - Result and error contracts are inconsistent.** Evidence `VM:1986-2144`, `PC:666-693`, `MA:399-410`. Gap: empty lists, null, strings and booleans stand in for failures. Fix: adopt `Success`, `Stale`, `Partial`, `Failure` and typed errors. Acceptance: UI never displays a zero-result state when at least one required source failed.
- **AR-11 P2 - Architecture rules are not enforced.** Evidence project source tree and mixed imports across `VM`, `RE`, `MA`, `MP`. Gap: UI, player, network and storage dependencies can cross any boundary. Fix: add module or package dependency rules plus static checks. Acceptance: forbidden imports fail CI.

### Navigation and history

- **NV-01 P1 - Back priority is a hardcoded `when` chain.** Evidence `MA:529-545`. Gap: behavior depends on source order rather than the actual visual stack. Fix: reduce one typed stack top-to-bottom. Acceptance: system Back and visible Back call the same pop operation for every state.
- **NV-02 P1 - Detail stack entries omit restoration state.** Evidence `MA:353-397`. Gap: route identity exists, but filter, scroll, selected tab and source context are external. Fix: route args include `restoreKey` and `sourceTab`. Acceptance: Library -> playlist -> series -> Back returns to the same row and scroll.
- **NV-03 P1 - Modal visibility is distributed across local booleans.** Evidence `MP:1006-1029`, `MA:400-401`, `DETAIL:2623`. Gap: overlays can stack or outlive their parent. Fix: one presentation stack with mutually exclusive `ModalRoute` entries. Acceptance: opening a second modal closes or pauses the first according to explicit policy.
- **NV-04 P1 - Parent tab is not intrinsic to detail routes.** Evidence `MA:637-739`; legacy G02. Gap: detail screen has no provenance. Fix: `DetailRoute(parentTab, contentRef, args)`. Acceptance: tab bar retains the originating selection and reselect returns to its saved root.
- **NV-05 P2 - Process restoration is not defined for player and search mode.** Evidence `MA:350-400`, `SEARCH:236-256`. Gap: local remembered values depend on composition lifetime. Fix: hoist durable route state to `SavedStateHandle`. Acceptance: process recreation restores query, scope, open player and selected modal.
- **NV-06 P2 - Duplicate routes are filtered by ad hoc slug checks.** Evidence `MA:354-356`, `MA:379-396`. Gap: route equality is partial and may drop another instance with different restoration state. Fix: compare complete route keys. Acceptance: opening two distinct playlists or a repeated series preserves the intended history.
- **NV-07 P2 - Internal callbacks and external deep links use different route paths.** Evidence `MA:558-563`, `VM:3724`, `LINK:255-307`. Gap: deep links are normalized late. Fix: normalize every intent into `AppRoute` before dispatch. Acceptance: cold launch, warm launch and in-app tap produce the same stack.
- **NV-08 P2 - Player stage mode is local and can desynchronize from playback.** Evidence `MP:1013-1029`, `MP:1320-1352`. Gap: transcript/video/audio mode is not part of route state. Fix: represent `PlayerMode` in presentation state. Acceptance: rotation, process restore and track change resolve one explicit mode.
- **NV-09 P2 - Share routes are legacy and not canonical.** Evidence `LINK:161-213`, `AndroidManifest.xml:44-52`. Gap: `/s`, `/e`, `/p`, `/m` routes carry metadata and constrain future migration. Fix: canonical ID routes with server redirects plus legacy adapters. Acceptance: every canonical link resolves on cold launch and opens the exact object.
- **NV-10 P2 - Search Back performs a destructive clear.** Evidence `SEARCH:281-288`. Gap: Back from editing clears the query instead of stepping through focus, drill-down and search state. Fix: ordered `backTargets`: keyboard, filter sheet, category, query edit, root. Acceptance: one Back action changes one state only; Clear remains explicit.
- **NV-11 P2 - Navigation callbacks destroy context instead of replacing one surface.** Evidence `MA:659-664`, `MA:776-788`. Gap: creator/genre actions call `clearAllDetails` and switch tabs, losing the prior stack. Fix: push context routes or replace only the intended top surface. Acceptance: Back from creator search can return to the source player or detail.

### Motion and visual stability

- **MT-01 P1 - Multiple owners animate the same navigation event.** Evidence `MA:547-600`, `MA:637-650`, `MA:742-800`. Gap: backdrop scale, tab depth, detail translation, player slide and fade all run together. Fix: one route transition owner. Acceptance: one navigation action creates one spatial transition and no nested scale on the same frame.
- **MT-02 P2 - Opening the player scales and rounds the entire app behind it.** Evidence `MA:547-580`. Gap: extra scale and clipping make the app look receding while the player already slides vertically. Fix: keep the background fixed or use a scrim and small dim. Acceptance: no background geometry changes during player open.
- **MT-03 P2 - Focus mode uses slide, scale and fade simultaneously.** Evidence `MA:794-801`. Gap: three effects compete and may feel slower than the state change. Fix: one fade and a 16 dp vertical offset. Acceptance: Focus settles within 240 ms and reduced motion disables transforms.
- **MT-04 P2 - Tab selection combines many feedback channels.** Evidence `MA:340-347`, `MA:583-600`; legacy G14. Gap: haptic, scale, pop and content motion can compete. Fix: one pressed state and one selected indicator. Acceptance: rapid tab tapping produces no overlapping transforms or repeated haptics.
- **MT-05 P1 - There is no reduced-motion adaptation.** Evidence `MA:547-800`, `MP:1486-1493`, `MP:2080-2083`. Gap: system animation preference and TalkBack do not change transition behavior. Fix: `LocalReducedMotion` and motion specs that collapse to fade. Acceptance: animator scale zero yields immediate stable layouts.
- **MT-06 P2 - Player close can be perceptually harder than open.** Evidence `MA:744-749` verses `MA:796-801`. Gap: different spring and tween durations across root and Focus. Fix: one enter/exit family. Acceptance: open and close use documented durations and no exit content is clipped early.
- **MT-07 P2 - Stage transitions scale content inside a player that is already moving.** Evidence `MP:1486-1493`. Gap: two animation systems affect the same visual area. Fix: crossfade stage body only. Acceptance: switching Audio/Video/Transcript does not move the outer player header.
- **MT-08 P2 - Predictive Back progress is not visibly reconciled on release.** Evidence `MA:529-545`, `MA:637-650`, `MA:756-761`. Gap: gesture progress drives transforms, then state changes abruptly. Fix: animate release to the final stack state or snap predictably. Acceptance: cancel returns to zero progress and commit has no visual jump.
- **MT-09 P2 - Motion values are spread across screens and components.** Evidence `THEME:269-283`, `MA:547-800`, `MP:1486-1493`, `MP:2080-2083`. Gap: local durations and springs make the product inconsistent. Fix: named motion roles for press, state, sheet and route. Acceptance: style lint rejects raw animation duration in feature UI.
- **MT-10 P2 - Common sheet animates its content height while loading.** Evidence `DK:1766-1772`. Gap: `animateContentSize` can cause repeated resizing as rows arrive. Fix: reserve body minimum or use stable skeleton slots. Acceptance: loading rows do not move the title or footer.
- **MT-11 P3 - Haptics are attached to ordinary selection and reorder events.** Evidence `MP:1338`, `MP:4940`; legacy G14. Gap: repeated buzz competes with accessibility and device preferences. Fix: reserve haptics for destructive or exceptional confirmation. Acceptance: normal navigation and list reorder are silent by default.

### Shared UI and layout

- **UI-01 P1 - Design tokens exist but call sites still use literals.** Evidence source scan: 165 rounded-shape and 93 color declarations; examples `HOME:1357-1359`, `MP:2087-2089`, `DETAIL:2590-2594`. Gap: themes cannot change consistently. Fix: migrate by component, then add lint. Acceptance: no new raw radius or color outside theme/component definitions.
- **UI-02 P1 - Typography remains screen-specific.** Evidence scan: 476 direct font-size assignments across 29 sizes; `HOME:1382-1389`, `SEARCH:1154-1205`, `MP:4690-4703`. Gap: similar information has different visual weight. Fix: use named text roles and migrate active call sites. Acceptance: only hero and numeric display styles may specify raw size.
- **UI-03 P1 - The canonical media row forbids a second title line.** Evidence `DK:1462-1470`. Gap: meaningful talk and channel names truncate. Fix: `maxLines = 2`, stable 72-84 dp height and one metadata line. Acceptance: long English and Hindi titles remain understandable at 200% font scale.
- **UI-04 P1 - The default chip is only 36 dp high.** Evidence `DK:2884-2903`. Gap: small target and dense settings. Fix: 40 dp visual, 48 dp touch and adaptive wrapping. Acceptance: every chip passes a 48 dp semantic bounds check.
- **UI-05 P1 - Bottom insets are guessed independently.** Evidence `HOME:1393`, `SEARCH:1741`, `LIB:711`, `PLAYLIST:202`, `MIX:144`, `MA:1392`. Gap: content, snackbar and sheet spacing diverge. Fix: scaffold-owned dock inset. Acceptance: no screen contains a raw 148 dp dock padding.
- **UI-06 P2 - Cards are nested inside cards without a necessary frame role.** Evidence `DETAIL:1037-1047` and inner sections around `DETAIL:1049+`; similar settings groupings in `MP:3975-4003`. Gap: hierarchy becomes visually noisy. Fix: use full-width sections and dividers; reserve cards for repeated items or true framed tools. Acceptance: no page section is styled as a floating card inside another card.
- **UI-07 P2 - Top headers vary by screen.** Evidence `DK:608`, `HOME:1347-1382`, `SEARCH:375-390`, `LIB:550`. Gap: title collapse, gutter and action slots are inconsistent. Fix: one `ScreenHeader` with optional collapsing behavior. Acceptance: Home, Search and Library align at the same gutter and title baseline.
- **UI-08 P2 - Action bars can exceed available width.** Evidence legacy G12; actions at `DETAIL:1438-1466`, `SEARCH:2626-2657`, `MP:2490+`. Gap: long labels and font scale crowd primary play. Fix: max one secondary row action and More menu. Acceptance: 320 dp width at 200% font scale preserves primary action and title.
- **UI-09 P2 - Shape roles are not distinct for art, card, control and person.** Evidence `DK:1455`, `HOME:3560`, `LIB:2896`, `LIB:2991`. Gap: the same object changes shape by destination. Fix: shape families from the global system. Acceptance: snapshot tests show one family per object type.
- **UI-10 P2 - Icon-only controls do not consistently explain novelty.** Evidence `MA:1873-1926`, `SEARCH:1113-1122`, `DETAIL:1446-1465`. Gap: repeated utility icons have different meanings and target sizes. Fix: standard icon button component with tooltip/accessibility label. Acceptance: every icon-only action has one contextual label and 48 dp target.
- **UI-11 P2 - Fixed dimensions can clip dynamic text.** Evidence `SEARCH:1146-1155`, `MP:4686-4704`, `DETAIL:2581-2617`. Gap: 152 x 204, 56 x 38 and chunked three-column layouts do not adapt to font scale. Fix: responsive min/max and wrapping rules. Acceptance: no text overlaps or clips in the large-font and narrow-width test matrix.

### Accessibility

- **AX-01 P1 - Several actions are below the Android touch-target minimum.** Evidence `SEARCH:1113-1116` 26 dp, `DETAIL:1446-1465` 36 dp, `DK:2888` 36 dp, speaker Undo `MP:2103-2111` with 1-4 dp padding. Gap: motor-access users miss controls. Fix: 48 dp semantic bounds even when the icon remains small. Acceptance: every clickable node meets 48 x 48 dp in accessibility inspection.
- **AX-02 P1 - Primary transport buttons can lack a spoken action.** Evidence legacy P02; canvas transport around `MP:2441`, `MP:2760`. Gap: icon painting does not automatically provide semantics. Fix: parent `clickable` uses role Button and state-dependent label. Acceptance: TalkBack announces Play, Pause or Buffering and one activation.
- **AX-03 P1 - Selected filters are not consistently semantic.** Evidence `HOME:1356-1379`, `SEARCH:590-620`, `DK:2889-2893`. Gap: visual fill can change without `selected` or checked state. Fix: central filter and segment semantics. Acceptance: TalkBack reports selected state for every single- and multi-choice group.
- **AX-04 P1 - Sponsor Undo is small and not a stable accessibility event.** Evidence `MP:2080-2116`. Gap: a time-sensitive correction is difficult to focus before it disappears. Fix: fixed event slot, 48 dp action and live-region announcement. Acceptance: TalkBack can discover and activate Undo for at least eight seconds.
- **AX-05 P1 - Focus order is not proven across animated route changes.** Evidence `MA:637-800`, `MP:1486-1520`. Gap: invisible or outgoing content may remain focusable. Fix: clear focus on pop, move focus to the new screen title and mark outgoing content invisible to accessibility. Acceptance: TalkBack never lands on covered detail or player content.
- **AX-06 P1 - Auto-updating content ignores reduced motion and reading pace.** Evidence legacy A04; Home rotating discoveries `RE:2287-2290`, `RE:2364-2366`. Gap: content may move while being read. Fix: manual pagination and respect animator/accessibility preferences. Acceptance: no automatic carousel motion when reduced motion or screen reader is active.
- **AX-07 P1 - Caption state can diverge between portrait and fullscreen.** Evidence legacy P05; `MP:1521-1528`. Gap: the fullscreen path receives different preference inputs. Fix: one caption controller and one transcript match keyed by stable content ID. Acceptance: Off remains Off through rotation, fullscreen and track change.
- **AX-08 P2 - Repeating row icons use generic labels.** Evidence `DETAIL:1446-1465`, `SEARCH:1117-1122`, `DK:1502-1506`. Gap: "Remove" or "Add" does not include the affected item. Fix: contextual labels from one component API. Acceptance: each control announces action plus item title.
- **AX-09 P1 - Drag reordering has no complete accessible alternative.** Evidence `MP:4926-4946`; legacy D10. Gap: drag thresholds and handles exclude switch and keyboard users. Fix: Move up/down and Remove actions in row menu. Acceptance: queue and playlist order can be changed without dragging.
- **AX-10 P2 - RTL and mixed-language text rules are incomplete.** Evidence many inline English strings in `HOME`, `SEARCH`, `LIB`, `MP`; legacy G16. Gap: pinned arrows, punctuation and line breaking are not locale-aware. Fix: resources, `AutoMirrored` icons and bidi-safe formatting. Acceptance: English, Devanagari and RTL pseudo-locale UI tests pass without clipped text.
- **AX-11 P2 - Contrast and focus can be lost in alpha overlays.** Evidence `THEME:84-110`, `HOME:1374`, `SEARCH:450-465`, `MP:2087-2102`. Gap: alpha text and image overlays are not tested against each artwork. Fix: semantic colors plus tested scrim and focus ring. Acceptance: automated contrast checks pass on all declared solid surfaces and screenshot masks catch unreadable overlays.

### Home stability and discovery layout

- **HM-01 P1 - Refresh penalises currently visible content as a soft skip.** Evidence `VM:1176-1186`. Gap: explicit refresh is interpreted as dislike of the visible items. Fix: refresh intent only rotates eligible discovery slots and records no negative preference. Acceptance: two consecutive refreshes do not change profile affinity or mark visible followed content as skipped.
- **HM-02 P1 - One Home load publishes multiple incomplete snapshots.** Evidence `VM:941-998`; `RE:2266-2274` and publish calls at `RE:2339`, `RE:2397`, `RE:2500`, `RE:2513`, `RE:2521`, `RE:2527`, `RE:2573`, `RE:2620`, `RE:2733`. Gap: shelves arrive in different orders and can move the feed under the user. Fix: publish only into predeclared skeleton slots or commit one versioned snapshot. Acceptance: item keys and shelf order are stable from first visible frame to completion.
- **HM-03 P1 - A disk snapshot is rotated after only two minutes.** Evidence `VM:975-980`, `RE:1924-1945`. Gap: returning to Home after a short break can produce a different order. Fix: deterministic daily or user-triggered seed. Acceptance: leaving and returning without refresh produces identical order.
- **HM-04 P1 - Refresh clears broad caches before a replacement is ready.** Evidence `VM:1187-1197`. Gap: the app discards good data and can show skeleton or stale failure. Fix: stage new data and swap atomically; keep last-good snapshot until commit. Acceptance: network failure during refresh leaves the entire previous feed usable.
- **HM-05 P2 - Refresh nonce and session epoch both force unrelated variation.** Evidence `VM:1189-1191`, `RE:1924-1945`. Gap: several knobs change content at once. Fix: one `FeedSeed` model with daily, session and explicit-refresh components. Acceptance: deterministic tests show only intended slots change per seed component.
- **HM-06 P1 - There is no snapshot version or commit ID.** Evidence `HomeRecommendations` publication in `VM:929-998` and `RE:2266-2749`. Gap: UI cannot tell whether a callback is newer or complete. Fix: `snapshotId`, `generatedAt`, `schemaVersion`, `status` and `shelfRevision`. Acceptance: stale callbacks are ignored by snapshot ID.
- **HM-07 P1 - List identity can change during enrichment.** Evidence `HOME:1171-1199`, `HOME:1347-1353`, combined feed assembly elsewhere in file. Gap: new shelf objects can create new keys or positions. Fix: stable `ContentRef` keys and immutable shelf IDs. Acceptance: no visible item receives a new key during one load.
- **HM-08 P1 - Thumbnail prefetch is shelf-count driven, not viewport-first.** Evidence `HOME:1171-1199`. Gap: first cards and actual next cards are not explicitly prioritised; scroll-ahead runs after scrolling stops. Fix: visible-first frame-priority queue and scroll-ahead during scroll. Acceptance: first viewport images are requested before below-fold shelves.
- **HM-09 P2 - Quick Jump cards do not communicate object type.** Evidence legacy H01; `HOME:1426-1437`. Gap: mix, series, episode and resume share one visual. Fix: type label and icon/glyph. Acceptance: user test identifies the tap result from the card before opening it.
- **HM-10 P2 - Home filter state can be hidden or broadened.** Evidence legacy H03-H04; `HOME:1347-1369`, `HOME:1850-1905`. Gap: format and language combine with fallback pools. Fix: visible removable filter summary and labelled empty fallback. Acceptance: no result outside active filters appears without a "Discover more" label.
- **HM-11 P2 - Shelf-level loading and failure are not first-class states.** Evidence `HOME:1171-1199` and recommendation partial publication. Gap: separate shelves can appear, disappear or fail without disclosure. Fix: per-shelf `Loading`, `Ready`, `Stale`, `Failed` state. Acceptance: one failed channel shelf does not blank or reorder unrelated shelves.

### Search relevance and result UX

- **SR-01 P1 - Search exposes internal trust tiers and purity scoring.** Evidence `VM:1766-1775`, `VM:1951-1966`. Gap: "Tier 0 Trusted Source" and "Audited Match" have no listener meaning. Fix: rank internally but explain with source, follow and exact-match language. Acceptance: no internal tier or score string is visible or announced.
- **SR-02 P1 - Artwork presence adds ranking score.** Evidence `VM:1957`. Gap: visual completeness can outrank text relevance. Fix: ranking by intent, exactness, field match, source affinity and quality; use artwork only as tie balance. Acceptance: removing artwork from a result changes position by no more than one tie group.
- **SR-03 P2 - Search prefetch ignores viewport and interaction intent.** Evidence `SEARCH:247-256`. Gap: first 18 results and several hidden shelves are fetched together. Fix: visible first result, first screen, then scroll-ahead. Acceptance: first visible thumbnail request precedes all below-fold requests.
- **SR-04 P1 - Instant and remote result publication is not one atomic search state.** Evidence `VM:1514-1610`, `VM:1986-2144`. Gap: instant, quote, channel and final results overwrite different fields. Fix: immutable `SearchSnapshot(generation, query, groups, sourceStates)`. Acceptance: each generation commits once; stale generation cannot mutate UI.
- **SR-05 P2 - The default remote search waits for all providers before publishing.** Evidence `VM:2108-2126`. Gap: fast local and Osho results wait for slower providers. Fix: publish local immediately, then source groups as they settle. Acceptance: local results are visible within 100 ms on warm cache and remote groups add without reordering committed groups.
- **SR-06 P1 - Quote search uses a case-sensitive LIKE scan.** Evidence `DAO:216-217`, `VM:2147-2150`. Gap: large transcript cache slows and misses ranking/word matching. Fix: Room FTS4/FTS5 table with snippet and bm25 ordering. Acceptance: 10,000-line synthetic corpus returns ranked matches under 100 ms on target device.
- **SR-07 P2 - The top result chooses the first nonempty result when no exact title exists.** Evidence `SEARCH:1741-1745`. Gap: an arbitrary first item gets oversized treatment. Fix: only promote when intent/exactness threshold is met; otherwise use grouped results. Acceptance: weak queries do not produce a misleading top-result card.
- **SR-08 P2 - Search lacks source and scope facets that explain mixed results.** Evidence `SEARCH:573-620`, `VM:1986-2144`. Gap: channels, books, series, talks and quotes mix into generic scopes. Fix: grouped result sections plus source chips with counts. Acceptance: user can see where each group came from and filter one group.
- **SR-09 P2 - Recent and pinned searches do not have a clean ownership model.** Evidence legacy S10; `SEARCH:1090-1125`, `VM:2097`. Gap: clearing combines history and pins. Fix: separate "Clear recent searches" and "Unpin all" with Undo. Acceptance: clearing recent does not remove pins.
- **SR-10 P2 - Matched query terms are not visually explained.** Evidence `SEARCH:2626-2654`, `VM:1927-1969`. Gap: rows show title and metadata but not why they matched. Fix: highlight exact title/channel match and show a listener-facing reason. Acceptance: each non-obvious result has one truthful reason line.
- **SR-11 P1 - Length and source filters can diverge across merge boundaries.** Evidence `VM:2039-2041`, `VM:2066-2070`, `VM:2113-2117`; legacy S02. Gap: filter logic is called in some branches but not one central final reducer. Fix: one `SearchFilterSpec.apply()` after all candidates are normalized. Acceptance: property tests cover 10/11/35/36 and unknown counts across sources.

### Recommendation balance and explainability

- **RC-01 P1 - The feed has no explicit source quota.** Evidence `RE:2581-2599`, `RE:2624-2739`, `RE:2760-2784`. Gap: Osho, followed channels, related YouTube, books and editorial pools compete through mixed scores. Fix: quota by followed channel, related creator/topic, adjacent discovery and Osho/editorial. Acceptance: each committed Home feed has at least the configured followed/related share when candidates exist.
- **RC-02 P1 - Diversity is enforced mostly by creator caps, not cross-item similarity.** Evidence `RE:2494-2497` and later assembly. Gap: related themes can still dominate adjacent items. Fix: MMR or topic/source diversity on the final candidate set. Acceptance: no creator appears more than twice in a 20-item feed and no single theme exceeds its cap.
- **RC-03 P1 - Recommendation reasons use implementation labels.** Evidence legacy H08; `RE:2929` "Curated from cache". Gap: users cannot understand the recommendation. Fix: reason enum rendered as "Because you follow", "More from this creator", "Because you listened to". Acceptance: every reason is generated from source evidence and is localisable.
- **RC-04 P1 - Followed channels do not consistently lead discovery.** Evidence `RE:2581-2592` merges followed and allowed handles, then ranks later. Gap: platform discovery can crowd out explicit follows. Fix: followed-channel feed tier first, related creators second, broad discovery last. Acceptance: newly released followed-channel items appear before unrelated trending content.
- **RC-05 P1 - Re-ranking a cached snapshot only rotates whole lists.** Evidence `RE:1924-1945`. Gap: no per-slot replacement, no freshness check and no diversity outcome. Fix: deterministic slot-level re-ranking. Acceptance: at most configured discovery slots change after refresh and all injected items are unseen.
- **RC-06 P2 - YouTube discovery queries are partly hardcoded editorial strings.** Evidence `RE:2287-2290`, `RE:2407-2410`. Gap: content breadth depends on static English queries. Fix: derive queries from followed channels, recent creators, language and topics; keep editorial as a capped seed set. Acceptance: Hindi and English profiles produce distinct, explainable candidate sources.
- **RC-07 P2 - Cache rotation ignores item quality and freshness.** Evidence `RE:1926-1943`. Gap: old weak content can return simply because it is next in the list. Fix: score after rotation and drop expired or low-quality candidates. Acceptance: repeated refreshes never reintroduce completed, hidden or stale items.
- **RC-08 P1 - Impressions are recorded from partial snapshots.** Evidence `VM:988-998` and `RE:2266-2749`. Gap: exposure analytics can overcount transient shelves. Fix: record only committed items that were actually visible for one dwell threshold. Acceptance: analytics event references committed `snapshotId` and visible slot ID.
- **RC-09 P2 - Session soft skips are reused as a refresh mechanism.** Evidence `VM:1178-1186`, `RE:1271-1278`, `RE:1916-1921`. Gap: temporary display choices become preference signals. Fix: separate `sessionDismissed` from `tastePenalty`. Acceptance: explicit refresh changes zero durable affinity weights.
- **RC-10 P2 - A failed followed-channel feed has no visible source state.** Evidence `RE:2593-2599` catches to empty list. Gap: the user sees an apparently complete feed. Fix: retain cached channel items and mark source stale. Acceptance: failed refresh leaves old followed items visible with a Stale indicator.
- **RC-11 P2 - Osho and editorial content use several overlapping spotlight slots.** Evidence `RE:2256-2265`, `RE:2340-2401`, `VM:976-982`; legacy H08. Gap: one viewport can feel like several competing promotions. Fix: one editorial spotlight, one personal highlight and ordinary shelves. Acceptance: only one oversized editorial module appears in the first three shelves.

### Playback lifecycle and transport

- **PL-01 P1 - The formal buffering state appears before the first media request.** Evidence `PC:1369-1377`, `PC:1403-1416`, `PC:1528-1531`. Gap: the spinner promises loading while the app is still resolving controller, URL and progress. Fix: show an optimistic selected state immediately and delay buffering UI by 250 ms. Acceptance: cached start that reaches audible state before 250 ms never flashes a spinner.
- **PL-02 P1 - Controller acquisition blocks media resolution through the same startup job.** Evidence `PC:1403-1416`. Gap: controller and URL work can serialize. Fix: overlap cached media selection, controller acquisition and cheap metadata lookup. Acceptance: cold cached start issues `setMediaItem` immediately after controller readiness, not after unrelated requests.
- **PL-03 P1 - Progress lookup is part of the pre-play path.** Evidence `PC:1416` calls `resolveEpisodeMedia(..., fetchProgress = true)`. Gap: playback can wait for persistence or network-adjacent resolution. Fix: read resume position from a synchronous in-memory snapshot first and reconcile later. Acceptance: missing progress store cannot delay first play beyond the media URL resolution budget.
- **PL-04 P1 - No explicit cached-media fast path is proven.** Evidence `PC:1416-1531`; Exo cache setup elsewhere. Gap: the flow does not contractually prefer a cached source before remote enrichment. Fix: `PlaybackSourceResolver` returns `Cached`, `Local`, `ResolvedRemote`, `NeedsNetwork` with timing. Acceptance: downloaded and recently cached media start without sponsor, transcript, chapter or waveform work.
- **PL-05 P2 - Next-track prefetch waits 300 ms and is not source-prioritised.** Evidence `PC:1981-1991`. Gap: prefetch can start during first playback and compete for bandwidth and CPU. Fix: prefetch after first audible frame, low priority and only the next likely item. Acceptance: no prefetch starts while the current item is below `READY`.
- **PL-06 P2 - Queue prewarm may compete with first-frame media.** Evidence `PC:1603-1637`, especially chapter warm and video head prewarm. Gap: several background tasks launch immediately after prepare. Fix: stage enrichment after `onIsPlayingChanged(true)` with budgets and cancellation. Acceptance: cold start trace shows first audio before chapter/video/waveform fetches.
- **PL-07 P2 - Audio and video mode changes can re-prepare media.** Evidence `PC:3406-3429`, `PC:3494-3496`. Gap: mode switch is implemented as a new media lifecycle. Fix: keep one playback session and switch selected tracks without losing position. Acceptance: audio to video and back preserves position, play state and captions without a full loading screen.
- **PL-08 P1 - Player errors are converted to transient global feedback.** Evidence `PC:666-693`, `MA:399-410`; legacy P16. Gap: inline failure and Retry can disappear. Fix: persistent episode-scoped error state. Acceptance: player error remains until Retry, dismissal or content change and reloads the intended media.
- **PL-09 P2 - Audio track changes force buffering before success is known.** Evidence `PC:2466`, `PC:2515-2518`. Gap: changing a track immediately shows buffering and may lose prior state. Fix: transactional track switch with rollback. Acceptance: failed switch restores old track and does not leave permanent buffering.
- **PL-10 P2 - Crossfade and volume ramp modify source startup without a single policy.** Evidence `PC:1523-1535`. Gap: volume behavior depends on preference and can slow perceived start. Fix: separate startup fade from track crossfade and expose testable policy. Acceptance: first frame starts at the configured audible gain and no silent interval exceeds 150 ms.
- **PL-11 P2 - Playback transport labels are not derived from one state object.** Evidence `PC:666-693`, `MA:216`, `MP:2488`; legacy P01/P07. Gap: icons, labels, widget and gestures can disagree. Fix: `TransportState` provides backward/forward, speed, sleep and play labels. Acceptance: all surfaces show identical values in a screenshot and TalkBack matrix.

### Sponsor skip

- **SP-01 P1 - The sponsor banner changes scrubber geometry.** Evidence `MP:2080-2116`; it is inserted inside the scrubber column before the time row. Gap: timeline labels move when skipped, and nearby actions can shift. Fix: dedicated fixed-height event slot outside the timeline. Acceptance: showing and hiding the event causes zero layout movement in the scrubber and queue.
- **SP-02 P2 - The skip action expires after five seconds.** Evidence `PC:973-976`. Gap: users may miss a time-sensitive Undo. Fix: eight seconds for normal use and longer under accessibility announcement. Acceptance: Undo remains stable for the configured accessibility-aware duration.
- **SP-03 P1 - Undo has a tiny target and no full action label.** Evidence `MP:2103-2111`. Gap: the text is roughly 11.5 sp with 1-4 dp padding. Fix: 48 dp start/end target, label "Undo sponsor skip" and visible action text. Acceptance: touch and TalkBack tests pass.
- **SP-04 P1 - Sponsor skip is not announced as a live event.** Evidence `PC:962-976`, `MP:2080-2116`. Gap: screen-reader users may not know playback jumped. Fix: `liveRegion = Polite`, announce segment type and Undo availability. Acceptance: one concise announcement occurs per skip, not per recomposition.
- **SP-05 P1 - Sponsor segments are fetched only after playback begins and have no visible lookup state.** Evidence `PC:1617-1632`. Gap: during the first seconds a sponsor can play before the skip policy is known. Fix: bounded prefetch keyed by content ID, with late-arrival reposition rules and a timeout. Acceptance: first-segment lookup completes within 1.5 seconds on a healthy network or is reported as unavailable.
- **SP-06 P2 - Auto-skip fires only while `isPlaying` and only after segment arrival.** Evidence `PC:960-979`. Gap: a segment beginning during buffering can be entered before skip logic runs. Fix: evaluate against position on every player update and immediately after segment arrival. Acceptance: segment from 0-20 seconds is handled whenever metadata arrives.
- **SP-07 P2 - Sponsor category controls are technical and not paired with a simple default.** Evidence sponsor preferences consumed at `PC:1625`; UI locations not reviewed on a device. Gap: category strings such as sponsor and self-promotion are not listener language. Fix: "Skip sponsor reads", "Skip intros" and "Show what was skipped" in Advanced. Acceptance: defaults are safe and every category has a plain-language description.
- **SP-08 P2 - Overlapping or invalid sponsor segments have no explicit merge rule.** Evidence `PC:962-969`. Gap: overlapping segments can produce repeated jumps or ambiguous undo. Fix: normalize, merge and reject invalid ranges before storing. Acceptance: property tests with overlapping, zero-length and out-of-bound segments produce one deterministic range.
- **SP-09 P2 - Ignored sponsor UUIDs exist only in memory.** Evidence `PC:272`. Gap: process recreation can skip an item the user explicitly undid. Fix: persist ignore decisions by content and segment hash with TTL. Acceptance: Undo survives process restart for the same episode.
- **SP-10 P2 - Sponsor feedback can collide with queue, transcript and settings modes.** Evidence `MP:2080-2116` versus modal booleans `MP:1006-1029`. Gap: event UI has no owner per active surface. Fix: event slot in the player header, above mode body, with one modal event host. Acceptance: skip event remains visible in Audio, Video, Transcript, Queue and settings without overlapping.
- **SP-11 P3 - Sponsor skipping has no quality metrics.** Evidence `PC:960-979`. Gap: false positives and failures are invisible. Fix: privacy-safe counters for lookup outcome, skip, undo and manual replay. Acceptance: release dashboard reports segment lookup success, Undo rate and first-skip latency without user identifiers.

### Transcript truth and lifecycle

- **TR-01 P0 - Description text is persisted as a transcript.** Evidence `TR:115-137`, `TR:279-327`. Gap: a synopsis with estimated timings is labelled synced transcript. Fix: classify as `DESCRIPTION_ONLY` and never expose it through transcript or captions. Acceptance: any episode with only a description reports Transcript unavailable.
- **TR-02 P0 - Universal fallback invents timestamps by character proportion.** Evidence `TR:308-327`. Gap: start and end times do not represent speech. Fix: remove proportional timing from transcript; optionally show untimed notes separately. Acceptance: no line from description fallback can drive seek or caption display.
- **TR-03 P0 - VAD placeholders are persisted as transcript lines.** Evidence `MPU:291-350`. Gap: "Spoken passage N" is content, not speech recognition. Fix: store only a `SpeechMap` status unless a real recognizer returns text. Acceptance: no placeholder text enters `fullText`, quote search or exports.
- **TR-04 P1 - Transcript cache has no provenance or status discriminator.** Evidence `ENT:181-190`. Gap: real captions, ASR and fallback are indistinguishable. Fix: schema migration with source kind and state. Acceptance: every transcript row declares exactly one provenance and one status.
- **TR-05 P1 - Quote search scans cached text with LIKE.** Evidence `DAO:216-217`. Gap: slow, case-sensitive broad matching and no snippets. Fix: FTS index over verified transcript lines only. Acceptance: quotes from descriptions and VAD never appear; ranked search returns snippets.
- **TR-06 P2 - Transcript memory cache has no bound.** Evidence `TR:49-65`. Gap: full text can accumulate for the process lifetime. Fix: LRU keyed by content and source version. Acceptance: cache size stays under a configured limit and evicts oldest entries.
- **TR-07 P1 - Ordinary track loading clears the current transcript without a durable lifecycle.** Evidence `VM:4310-4331`. Gap: the player can show empty/unavailable while a request is in progress. Fix: transcript state keyed by content ID with `Idle`, `Loading`, `Ready`, `Unavailable`, `Failed`. Acceptance: late results for another track cannot replace the current transcript.
- **TR-08 P1 - Unavailable, loading and failure are visually merged.** Evidence `MP:1505-1518`, `SyncedTranscriptView` state inputs. Gap: a missing transcript can look like an empty one. Fix: distinct empty, unavailable, retry and generation states. Acceptance: TalkBack and visible copy name each state.
- **TR-09 P1 - The offline transcription path can claim transcript success while producing labels only.** Evidence `MPU:313-354`. Gap: `modelMissing` does not match the persisted content type. Fix: return `SpeechMap` when model is unavailable and disable transcript actions. Acceptance: UI never says "transcript ready" for a VAD-only result.
- **TR-10 P1 - Quote indexing accepts synthetic content.** Evidence `TR:133-136` and `DAO:216-217`. Gap: descriptions and VAD labels can be quote-search hits. Fix: index only `CAPTIONS` or `ASR` with text provenance and confidence. Acceptance: fixture data proves synthetic rows are excluded.
- **TR-11 P2 - Timing integrity is not validated.** Evidence `TR:57-65`, `TR:315-327`. Gap: overlapping, zero-length or out-of-bounds lines can desynchronize. Fix: parser validation, monotonic ordering and a calibration warning. Acceptance: invalid transcript fixtures are rejected or repaired with warnings, never rendered as truth.

### Audio settings and output

- **AU-01 P1 - DSP telemetry refreshes every 250 ms while the sheet is open.** Evidence `MP:3933-3939`. Gap: frequent state updates can recompose a large sheet. Fix: 1 second poll or event-driven snapshots, paused when not visible. Acceptance: no recomposition from telemetry when values are unchanged.
- **AU-02 P1 - Engineering terms lead the listening experience.** Evidence `MP:3946-4002`; labels such as "32-bit Float DSP" and sample rate. Gap: users must understand implementation details to choose a sound. Fix: Off, Voice, Headphones, Device profile; move all pipeline terms to Advanced Diagnostics. Acceptance: common settings screen contains no sample-rate or bit-depth text above Advanced.
- **AU-03 P1 - Clarity, EQ, normalization, trim and language are mixed into one modal.** Evidence `MP:3933-4290`. Gap: primary listening choice is buried. Fix: three top-level groups: Sound, Playback, Advanced. Acceptance: Voice preset can be changed in one tap from player settings.
- **AU-04 P1 - Audio language is grouped with audio quality.** Evidence `MP:1009-1010`, `showAudioTrackDialog` references. Gap: language is a track choice, not a DSP effect. Fix: place it in Playback options near captions and video track. Acceptance: changing language does not require opening EQ.
- **AU-05 P2 - Too many chips and presets are exposed at once.** Evidence `MP:4230-4238`, `MP:4259-4287`. Gap: long horizontal choice rows and nested detail compete. Fix: single mutually exclusive segmented choice plus one More. Acceptance: current selection is readable without horizontal guessing.
- **AU-06 P2 - Loudness normalization can be enabled automatically.** Evidence `PC:1610-1614`. Gap: a sound-changing effect may switch without clear notice. Fix: opt-in device profile or a one-time suggestion with Undo. Acceptance: no DSP state changes without visible confirmation.
- **AU-07 P2 - Trim silence behavior is complex during video.** Evidence `MP:4184-4227`. Gap: explanation is long and state is partially disabled. Fix: hide unsupported setting in video or show a compact "Audio only" badge. Acceptance: no toggle appears active when it has no effect.
- **AU-08 P2 - Advanced settings have no formal disclosure contract.** Evidence `MP:3941-4290`. Gap: diagnostics, resets and vendor profiles are scattered. Fix: collapsed Advanced section with summary chips. Acceptance: common path fits one screen at normal font size and remains keyboard/TalkBack navigable.
- **AU-09 P2 - There is no single reset or explain action for sound processing.** Evidence settings actions throughout `MP:3933-4290`. Gap: users cannot confidently return to neutral. Fix: "Reset sound settings" and one plain-language help sheet. Acceptance: reset restores neutral values and reports what changed.
- **AU-10 P2 - Audio state is spread across independent preferences and player state.** Evidence `PC:2466-2518`, `MP:3933-4290`. Gap: toggles can disagree with effect execution. Fix: `AudioSettingsState` owned by one controller and exposed as a single stream. Acceptance: UI always reflects effective output, including unsupported video cases.
- **AU-11 P3 - There is no device-profile model.** Evidence current audio UI and controls. Gap: headphones, speaker and Bluetooth need different practical defaults. Fix: optional named device profiles with remembered route IDs. Acceptance: switching output can recall a profile without exposing technical internals.

### Queue and listening list

- **QU-01 P1 - Queue titles are forced to one line.** Evidence `MP:4690-4696`, `MP:4735-4741`, `MP:4877-4883`, `MP:5167-5173`. Gap: long titles are indistinguishable. Fix: two-line title, one metadata line and 72-84 dp rows. Acceptance: five long Hindi and English titles remain distinguishable at 200% font scale.
- **QU-02 P2 - Queue artwork is only 56 x 38 dp.** Evidence `MP:4686-4688`, `MP:4731-4733`, `MP:5163-5165`. Gap: talk and video recognition is weak. Fix: 56 x 56 or 64 x 40 with stable aspect for video and 56 x 56 for audio. Acceptance: one screen can distinguish show, episode and book artwork without opening rows.
- **QU-03 P2 - Reorder threshold is hardcoded to 110 pixels.** Evidence `MP:4935`. Gap: density and row height produce inconsistent drag behavior. Fix: threshold based on measured row height and arrangement direction. Acceptance: reorder behaves the same on 320 dpi, 480 dpi and large-font devices.
- **QU-04 P2 - Queue rows expose too many competing actions in edit mode.** Evidence `MP:4894-4946`. Gap: up/down, drag and play compete with title. Fix: one More menu plus primary tap; edit mode uses accessible up/down. Acceptance: no more than two trailing target groups per row.
- **QU-05 P2 - Clearing queue history is local to the open dialog.** Evidence `MP:4499-4502`; legacy P08. Gap: items return on reopen. Fix: durable `clearHistory` command with Undo. Acceptance: closed and reopened queue preserves the chosen scope.
- **QU-06 P2 - Queue identity relies on slugs without explicit item instance IDs.** Evidence queue operations throughout `MP:4496-5200`; playback state queue. Gap: duplicate or re-sourced items can alias. Fix: `QueueItemId` containing content ref and queue revision. Acceptance: adding the same content twice or changing source does not corrupt move/remove.
- **QU-07 P2 - Now Playing, upcoming, recommendations and history are visually mixed.** Evidence `MP:4510-4520` and sections starting `MP:4686`. Gap: users cannot always predict what autoplay will do. Fix: clear section labels with count and source reason. Acceptance: upcoming order and recommended additions are visually distinct.
- **QU-08 P2 - Queue limits are arbitrary and opaque.** Evidence `MP:4514` takes 14, `MP:4517-4518` limits recommendations. Gap: items can appear absent even when available. Fix: paginate and show counts. Acceptance: queue lists all upcoming items or explicitly says "Showing next 14".
- **QU-09 P1 - Queue-source identity is not consistently shown.** Evidence `PC:1553-1563`; legacy D03. Gap: playlist, mix and channel ownership can disagree with the transport. Fix: source label on queue header and one queue-source state. Acceptance: switching source updates player header, queue label and collection play button together.
- **QU-10 P2 - Manual queue items and recommendations can duplicate by text rather than identity.** Evidence queue shaping and recommendation filtering at `PC:1354-1384`. Gap: same title with different source can be mishandled. Fix: dedupe by canonical `ContentRef` plus configured cross-source policy. Acceptance: duplicate tests cover same provider, cross-provider and repeated queue add.
- **QU-11 P1 - Drag reorder is the only convenient reorder path in queue.** Evidence `MP:4926-4946`. Gap: TalkBack and switch users have a harder path. Fix: persistent move actions in each item menu. Acceptance: full reorder can be completed with accessibility actions alone.

### Series, channel and detail screens

- **DT-01 P1 - Tabs appear and disappear based on inferred content.** Evidence `DETAIL:483-494`. Gap: About can disappear for apparently valid content and return after enrichment. Fix: stable tabs with a meaningful unavailable state. Acceptance: tab count and order do not change during one detail load.
- **DT-02 P1 - Detail copy is synthesized when description is missing.** Evidence `DETAIL:984-990`. Gap: generated promotional text can look like creator bio. Fix: label generated summaries or show a neutral unavailable state. Acceptance: no synthetic text is presented as a creator quote or biography.
- **DT-03 P2 - Statistics mix counts, language, progress and duration roles.** Evidence `DETAIL:1003-1027`. Gap: "Format" can display a language and episode count may use catalog, series or loaded page values. Fix: typed facts with source and units. Acceptance: each stat has one metric, unit and source; unknown values are omitted.
- **DT-04 P2 - Collection headers differ across series, channel, playlist, book and mix.** Evidence `DETAIL:471-505`, legacy D11, `PLAYLIST:236-310`, `MIX:176-234`. Gap: user must relearn primary and secondary actions. Fix: shared collection header. Acceptance: only type-specific secondary actions differ.
- **DT-05 P1 - Channel follow, share, play and More do not have a fixed hierarchy.** Evidence detail actions around `DETAIL:1431-1490` and hero action strip. Gap: frequent and rare actions compete. Fix: Play/Resume first, Follow next, Share in utility area, More for rare actions. Acceptance: action rules remain stable across audio, video and book variants.
- **DT-06 P1 - Episode and chapter rows expose different action density.** Evidence legacy D05; `DETAIL:1438-1518`, chapter rows later in file. Gap: add, download, queue, more and play compete. Fix: one media row contract with More menu. Acceptance: at most one frequent trailing action and one More action per row.
- **DT-07 P1 - Filter and sort state is not guaranteed through navigation.** Evidence detail search/sort controls and `MA:353-397`. Gap: Back can reconstruct a detail route without its prior controls. Fix: route restoration snapshot. Acceptance: filter, sort, selection and scroll restore exactly.
- **DT-08 P2 - Multi-select and bulk download states are not centrally modelled.** Evidence download and selection actions throughout `DETAIL`, `LIB`, and `VM`. Gap: toolbar count, disabled state and completed result can diverge. Fix: `SelectionState` and bulk command result. Acceptance: 0, 1 and N selected states are tested with partial download failure.
- **DT-09 P1 - A bookmarked talk can depend on the currently loaded episode page.** Evidence `DETAIL:2390-2420`; legacy D07. Gap: saving sheet closes without a guaranteed item. Fix: repository lookup by stable episode ID. Acceptance: bookmark opens the right episode/timestamp even when not in current page.
- **DT-10 P1 - More Like This is not explicitly constrained to channel-derived recommendations.** Evidence `DETAIL:489-494` and related-section rendering later in file. Gap: generic Osho similarity can dominate even on an external channel. Fix: source-aware recommendation recipe: same channel releases, related channels, related topics, then editorial. Acceptance: external channel detail shows at least one same/related channel item when available.
- **DT-11 P2 - Long descriptions have no consistent expand/collapse contract.** Evidence About body `DETAIL:982-1060` and later description text. Gap: long biographies can dominate or be clipped. Fix: three-line preview plus Show more, preserving reading position. Acceptance: 200% font and 20,000-character biography remain navigable without layout breakage.

### About, channels and source identity

- **AB-01 P1 - Channel identity lacks a stable hero contract.** Evidence `DETAIL:471-505`, `DETAIL:1031-1060`. Gap: channel name, handle, platform and avatar are not consistently presented as identity. Fix: avatar, title, handle/platform, Follow/Share and verified source link in one header. Acceptance: a channel is identifiable without scrolling to About.
- **AB-02 P1 - Synthetic fallback text weakens source trust.** Evidence `DETAIL:984-990`. Gap: app-authored copy can appear as channel description. Fix: `Generated summary` label and edit/attribution policy. Acceptance: source text and generated summary are visually and semantically distinct.
- **AB-03 P2 - Follow and Share are not consistently adjacent to the channel identity.** Evidence detail action strip and tabs `DETAIL:471-505`, `DETAIL:1431-1490`. Gap: identity actions are separated from identity. Fix: place Follow/Share under hero identity. Acceptance: channel screen action order is identical across YouTube, RSS and Osho sources.
- **AB-04 P2 - Trust and quality labels replace source attribution.** Evidence `VM:1766-1775`, channel and About cards. Gap: users see "trusted" but not the actual platform/feed. Fix: show provider, canonical handle and last sync. Acceptance: every external channel displays provider and source link.
- **AB-05 P2 - External links are not given a safe, predictable action model.** Evidence About links and channel handles around `DETAIL:991-1060`. Gap: links may open inside or outside with unclear labels. Fix: `Open on YouTube`, `Open website`, `Copy link`, with URL validation. Acceptance: malformed or unsupported links are disabled with a reason.
- **AB-06 P2 - Recent releases are not a required About/Channel section.** Evidence dynamic tabs only Episodes/About/More Like This at `DETAIL:489-494`. Gap: About can be long without showing what is current. Fix: three latest releases with dates and play actions. Acceptance: About shows recent releases when feed data exists.
- **AB-07 P1 - Related channels are not clearly separated from related talks.** Evidence `DETAIL:489-494`, recommendations elsewhere. Gap: "More Like This" can blur creators, series and episodes. Fix: grouped Related channels and Related talks sections. Acceptance: creator cards and media rows never share an undifferentiated list.
- **AB-08 P2 - Followed channel state and feed freshness are not visible.** Evidence `VM:1180-1182`, `RE:2581-2599`. Gap: user cannot tell whether an empty channel is followed, syncing or stale. Fix: Follow state plus last synced and Retry. Acceptance: empty followed channel distinguishes no releases from sync failure.
- **AB-09 P2 - About availability depends on inferred data quality.** Evidence `DETAIL:483-488`. Gap: a channel with content but limited fields can lose About. Fix: About always exists with identity, source and availability. Acceptance: tab is stable and contains at least a source card.
- **AB-10 P2 - About has no compact empty state for incomplete channel metadata.** Evidence `DETAIL:984-1060`. Gap: missing image, handle and stats may produce uneven layout. Fix: ordered optional slots and skeleton facts. Acceptance: partial fixtures render without blank cards or fake values.
- **AB-11 P2 - Channel statistics are labeled inconsistently across formats.** Evidence `DETAIL:1003-1027`. Gap: Videos, Talks, Chapters and Subscribers can use different source freshness. Fix: one stat component with label, value, unit and as-of time. Acceptance: all source types pass the same visual and data contract.

### Sharing, links and deep entry

- **SH-01 P1 - Public URLs contain title, creator, image and feed hints.** Evidence `LINK:161-185`. Gap: links are long and expose metadata and feed URLs. Fix: canonical ID route with server-rendered Open Graph preview. Acceptance: series and episode links use `/c/{id}` or `/t/{id}` with only required state such as timestamp.
- **SH-02 P1 - Portable playlist links truncate to 20 tracks.** Evidence `LINK:216-229`; legacy A06. Gap: preview can promise a larger playlist than fallback provides. Fix: server-backed canonical playlist ID; fallback must be complete or explicitly partial. Acceptance: imported count equals stated count.
- **SH-03 P1 - Link routes are legacy and coupled to the Android manifest.** Evidence `LINK:161-213`, `LINK:255-307`, `AndroidManifest.xml:44-52`. Gap: canonical URLs cannot evolve without changing app routing. Fix: versioned route adapter and redirects. Acceptance: old links continue to resolve; new links never expose payload parameters.
- **SH-04 P1 - Canonical redirect and Open Graph behavior are not verified in this repository.** Evidence app link host use in `LINK` and manifest; no backend source inspected. Gap: HTTPS share may fail to produce a useful browser preview or app handoff. Fix: implement and test server redirect, association file and OG metadata. Acceptance: cold browser, cold app and installed-app flows pass on Android and web.
- **SH-05 P2 - Share host is a hardcoded Vercel domain.** Evidence `LINK` host helpers. Gap: production domain migration leaks into app code and tests. Fix: build-config canonical host plus aliases. Acceptance: no runtime URL contains `vercel.app`; debug builds can override echo host.
- **SH-06 P1 - Copy and Share readiness differ.** Evidence legacy A05; `SHARE:215-285`. Gap: one action can be enabled while another silently fails. Fix: one `SharePreparation` state and shared button contract. Acceptance: both actions disabled, busy or ready together.
- **SH-07 P2 - Quote exports can truncate content or substitute the title.** Evidence legacy A07; quote sharer around `QuoteCardSharer.kt:62-91`. Gap: exported quote may not match selection. Fix: preview generated card before share. Acceptance: user sees exact text, attribution and truncation warning.
- **SH-08 P1 - Incoming shared playlist preview can be cleared by local-detail dismissal.** Evidence `VM:3724`, `MA:463`, `VM:2933`; legacy A10. Gap: deep link competes with local playlist state. Fix: separate incoming preview route from local playlist. Acceptance: cold and warm shared-link previews remain until Play, Save or explicit Back.
- **SH-09 P2 - Deep-link behavior lacks source-specific failure states.** Evidence `LINK:255-307`, `VM:3888-3895`. Gap: invalid or unavailable content produces generic feedback. Fix: typed `LinkOpenResult` with invalid, unavailable, offline and retry. Acceptance: each case shows a stable screen state and preserves the original link for retry.
- **SH-10 P2 - Share fallback can place compressed content in the URL.** Evidence `LINK:199-229`, `LINK:292-295`. Gap: long or sensitive urls and browser limits. Fix: opaque server code; use local import only as an explicit offline export. Acceptance: copied public URL length stays under 120 characters for standard objects.
- **SH-11 P3 - Share analytics cannot distinguish source and outcome.** Evidence `SHARE` actions and preparation state. Gap: successful app handoff is not measured. Fix: privacy-safe events for prepared, copied, chooser opened and incoming resolved. Acceptance: funnel reports failures without storing raw share text.

### Modal, sheet and feedback ownership

- **MD-01 P1 - Dialog visibility is controlled by many local remembered booleans.** Evidence `MP:1006-1029`, `MA:400-401`, screen-local sheet flags. Gap: modal state is not restorable or mutually exclusive. Fix: presentation stack with modal route IDs. Acceptance: process restore returns to the same modal or dismisses it according to policy.
- **MD-02 P1 - The common sheet lacks fixed header and footer slots.** Evidence `DK:1741-1812`. Gap: body content can push title or actions out of reach. Fix: `OshoScaffoldSheet(header, lazyBody, footer)`. Acceptance: long lists, IME and 200% font keep one scrollable body and one reachable footer.
- **MD-03 P2 - Some sheets combine their own scrolling with the common sheet's scroll.** Evidence `DK:1803-1808`; profile and other screens add local scroll containers. Gap: nested vertical scrolling can conflict. Fix: one scroll owner per sheet. Acceptance: one continuous drag scrolls the body without focus loss.
- **MD-04 P1 - Global feedback can be visually behind player and sheets.** Evidence `MA:848-860` and root layers; legacy G11. Gap: actionable messages may be invisible. Fix: each presentation route owns a feedback overlay. Acceptance: Undo works from player, queue, transcript and settings.
- **MD-05 P0 - Sheet dismissal can represent a commit.** Evidence legacy A01 at `AuthScreens.kt:1028-1052`. Gap: swipe or Back can trigger an irreversible data choice. Fix: dismissal always cancels; destructive commit requires an explicit button. Acceptance: automation proves swipe, Back and scrim tap perform no merge or wipe.
- **MD-06 P2 - Keyboard and footer behavior is not uniform.** Evidence `DK:1769-1772`. Gap: IME padding exists, but no shared submit/footer contract. Fix: footer pinned above IME with validation state. Acceptance: form, search filter and note sheets remain operable in landscape with keyboard open.
- **MD-07 P2 - Large text and landscape sheet rules are not tested.** Evidence fixed row and button sizes across `MP`, `DETAIL`, `HOME`. Gap: labels and actions can overlap or become unreachable. Fix: responsive sheet max-height and wrapping action footer. Acceptance: 200% font and 480 x 320 dp viewport pass visual tests.
- **MD-08 P1 - Multiple modal flags can be true at once.** Evidence separate state for speed, sleep, clarity, audio track, bookmark, queue, chapters and filters. Gap: competing sheets may stack or race dismissal. Fix: mutually exclusive modal route state. Acceptance: a state-machine test rejects two exclusive modals.
- **MD-09 P2 - `remember` keys can retain stale draft data across items.** Evidence bookmark and transcript state around `MP:1006-1029`. Gap: a draft can follow a track change or persist after dismissal. Fix: route-scoped state keyed by content and open instance. Acceptance: switching tracks closes or invalidates unrelated drafts.
- **MD-10 P2 - Dismissal has inconsistent feedback and unsaved-change handling.** Evidence sheets across `MP`, `DETAIL`, `LIB`. Gap: Back can silently discard work or close after committing. Fix: `isDirty` and explicit discard confirmation only for meaningful drafts. Acceptance: bookmark notes and playlist edits follow one tested policy.
- **MD-11 P2 - Footer actions are not structurally protected from long lists.** Evidence legacy G10; sheet body `DK:1803-1808`. Gap: primary Save or Apply can be scrolled away. Fix: fixed sticky footer. Acceptance: Playlist picker with 100 items always exposes Save/Cancel at 200% font.

### Loading, empty, offline and error states

- **ST-01 P1 - Full-screen skeletons can appear for work that is already fast enough.** Evidence `SEARCH:300-304`, Home loading; analysis in `PC`. Gap: loading chrome flashes then disappears. Fix: delay loader by 150-250 ms and preserve stale content. Acceptance: warm cache navigation shows no skeleton.
- **ST-02 P1 - Buffering is displayed before the playback attempt is actually buffering.** Evidence `PC:1377`, `PC:1528-1531`. Gap: inaccurate loading state and perceived slowness. Fix: delayed buffering state tied to player output. Acceptance: cached content that becomes audible under 250 ms never shows buffering.
- **ST-03 P2 - Offline wording and actions differ by screen.** Evidence `HOME:1194`, `LIB:575`, `DK:2102`, `VM:1658`; legacy G15. Gap: "Reconnect" can turn off offline preference while Retry is expected. Fix: `OfflineBanner(reason, canPlayCached, action)`. Acceptance: same reason and action semantics on Home, Search, Library and player.
- **ST-04 P1 - Stale data and fresh data are not distinct.** Evidence cache paths `VM:929-980`, search source errors `VM:2046-2050`. Gap: old results can look current. Fix: `Stale(asOf, reason)` state with refresh indicator. Acceptance: failed refresh keeps items and displays last update time.
- **ST-05 P1 - Failure and true empty can still converge in some paths.** Evidence `RE:2593-2599`, search catch paths `VM:2024-2037`. Gap: provider failure becomes an empty successful pool. Fix: per-source `LoadResult`. Acceptance: a failed required source never renders "No matches" or "Nothing here" without failure disclosure.
- **ST-06 P2 - Search source progress is not visible.** Evidence `VM:1986-2144`. Gap: local results can appear while remote groups remain unresolved with no indication. Fix: source chips with Loading, Ready, Stale and Error states. Acceptance: user can tell why a group is still growing.
- **ST-07 P1 - Home can show switching shelf states rather than stable placeholders.** Evidence `VM:988-998`, `RE:2266-2749`. Gap: content jumps during loading. Fix: slot skeletons that preserve size. Acceptance: shelf positions do not change from load start to commit.
- **ST-08 P2 - Snackbar queue can collapse different priorities into one serial stream.** Evidence `MA:430-475`, `MA:848-860`. Gap: a later urgent Undo can wait behind routine messages. Fix: priorities and one frontmost host. Acceptance: destructive Undo is not delayed by routine feedback.
- **ST-09 P2 - Download progress and cancellation states are fragmented.** Evidence `DETAIL:1457-1518`, download dialogs across player and Library. Gap: active, failed, canceled and completed surfaces have different labels. Fix: shared `DownloadState` plus action row. Acceptance: identical state names and actions on every screen.
- **ST-10 P2 - External URL capabilities are not surfaced before action.** Evidence direct-link banner `SEARCH:2663+`; PiP legacy P06. Gap: unsupported action appears available. Fix: capability object per content/action. Acceptance: unavailable action is disabled with a reason, not a silent no-op.
- **ST-11 P2 - Initial app loading mixes data, auth and recommendation readiness.** Evidence `MainActivity` startup and `VM` initialization. Gap: one slow subsystem can hold an overly broad loading state. Fix: progressive shell with independent route readiness. Acceptance: shell and playable downloads appear before remote recommendations complete.

### Performance, images and resource use

- **PF-01 P1 - Large Compose files and state objects increase recomposition and build cost.** Evidence source sizes listed above; `MP`, `HOME`, `LIB`, `DK`. Gap: one state write can invalidate broad scopes. Fix: split routes and use stable state holders, derived state and stable keys. Acceptance: Compose compiler reports and macrobenchmark frame timings improve without behavior changes.
- **PF-02 P1 - Audio telemetry recompose path polls every 250 ms.** Evidence `MP:3933-3939`. Gap: high-frequency work while reading settings. Fix: event-driven or 1-second coalesced update. Acceptance: zero skipped frames during two minutes in Audio settings on target mid-range devices.
- **PF-03 P1 - Home thumbnail work is triggered from broad list dependencies.** Evidence `HOME:1171-1199`. Gap: any shelf update can restart a 24-28 image prefetch set. Fix: visible-first coordinator with in-flight dedupe and cancellation. Acceptance: each URL has one active request and below-fold work cancels on navigation.
- **PF-04 P2 - Coil decodes all artwork as RGB_565.** Evidence `APP:225-233`. Gap: gradients and text inside covers lose quality; memory cache fraction can still cause pressure. Fix: RGB_565 for thumbnails, ARGB_8888 or hardware bitmaps for hero/detail and adaptive memory cache. Acceptance: visual comparison passes and image memory stays under budget.
- **PF-05 P1 - Artwork has no explicit placeholder/error model in the async layer.** Evidence `MP:169-374`; fallback art is behind `AsyncImage` at `MP:329-353`, no error painter shown. Gap: loading and failed states can look blank or inconsistent. Fix: fallback remains visible until success, with explicit crossfade and error telemetry. Acceptance: offline, 404 and slow image fixtures all show stable branded art without layout shift.
- **PF-06 P1 - Recommendation work launches many remote fetches close together.** Evidence `RE:2307-2352`, `RE:2578-2620`, `RE:2624-2749`. Gap: CPU, network and database work compete with playback and scroll. Fix: bounded concurrency, source priorities and cancellation on route leave. Acceptance: Home load uses at most the configured parallel network budget and cancels remaining jobs on tab switch.
- **PF-07 P1 - LIKE quote search scales poorly.** Evidence `DAO:216-217`. Gap: full-table scan grows with transcript count. Fix: FTS and indexes. Acceptance: p95 query under 100 ms for 20,000 cached lines on a mid-range device.
- **PF-08 P2 - Queue and Home list work uses repeated linear scans.** Evidence queue index/filtering `MP:4505-4518`, recommendation list dedupe throughout `RE`. Gap: copies and scans on every state change. Fix: immutable indexed maps and stable derived state. Acceptance: 10,000-item synthetic stress tests stay below frame budget with no main-thread work.
- **PF-09 P2 - Prefetch runs after scrolling stops.** Evidence `HOME:1184-1199`. Gap: images are requested too late. Fix: scroll-ahead during fling/scroll with a small top-up after settle. Acceptance: no visible placeholder remains after 300 ms of scroll settle on typical network.
- **PF-10 P2 - Background sync and recommendation recompute schedules can stack.** Evidence `VM:2002`, `VM:2949`, `VM:3029`, worker classes. Gap: multiple triggers can overlap without a work coalescer. Fix: unique work names, debounce and idempotent snapshots. Acceptance: repeated app foreground/background cycles create one active recompute.
- **PF-11 P1 - There is no macrobenchmark proof for startup, Home and record navigation.** Evidence test tree. Gap: performance regressions are invisible until users report them. Fix: benchmark module with cold startup, first playback, Home refresh, Search typing and player open/close. Acceptance: P50/P95 results are stored per release and fail on budget regression.

### Tests, release gates and observability

- **TS-01 P1 - There is no Android instrumentation test suite in the checkout.** Evidence only `app/src/test` was found. Gap: navigation, insets, TalkBack, share and player UI are device-sensitive. Fix: add `androidTest` with Compose and Activity scenario tests. Acceptance: critical journeys run on emulator and at least two physical devices.
- **TS-02 P1 - There is no macrobenchmark or baseline-profile verification module.** Evidence test tree and source baseline profile asset. Gap: optimization claims cannot be measured. Fix: benchmark module and startup/scroll/jank traces. Acceptance: benchmark artifacts are retained for every release candidate.
- **TS-03 P2 - No screenshot or golden test exists.** Evidence test tree. Gap: font scale, dark theme, row overlap and shape regressions escape review. Fix: screenshot tests for core states at narrow and large fonts. Acceptance: snapshots cover Home, Search, player, queue, About, Share and sheets.
- **TS-04 P1 - No accessibility regression suite exists.** Evidence test tree. Gap: target, semantics, focus and reduced motion can regress. Fix: Compose accessibility assertions and TalkBack manual scripts. Acceptance: all critical nodes have roles, labels, states and 48 dp bounds.
- **TS-05 P1 - Playback startup and sponsor skip lack a device-level contract test.** Evidence `PC:1266-1637`. Gap: ordering and first-frame behavior are not protected. Fix: fake player and MediaSession integration tests with timestamps. Acceptance: tests assert cached start before enrichment and no spinner below 250 ms.
- **TS-06 P1 - Home determinism and atomic publication have no tests.** Evidence `VM:929-998`, `RE:1916-1945`. Gap: churn can return unnoticed. Fix: pure snapshot reducer tests and Compose key assertions. Acceptance: same input and seed produce identical order; refresh changes only eligible slots.
- **TS-07 P2 - Search ranking has no golden corpus.** Evidence `VM:1927-1969`. Gap: source-tier or artwork weights can change relevance accidentally. Fix: labelled query corpus for exact title, channel, quote, transliteration and mixed language. Acceptance: NDCG and top-result quality stay within approved bounds.
- **TS-08 P1 - Transcript provenance is untested.** Evidence `TR:115-137`, `MPU:291-356`. Gap: fake transcript regressions are likely during parser changes. Fix: fixture-backed provenance tests. Acceptance: description and VAD fixtures always resolve to non-transcript states.
- **TS-09 P1 - Sharing and deep links have no integration proof.** Evidence `LINK:255-307`, manifest. Gap: canonical, legacy, cold and warm flows can break. Fix: unit parser tests plus Android intent tests and a staging server matrix. Acceptance: all object types resolve exactly once without losing preview.
- **TS-10 P2 - Playlist filter and queue reorder property tests are missing.** Evidence legacy D01-D02; queue logic. Gap: index-based mutations can be wrong under filtering and duplicates. Fix: property-based tests with stable IDs. Acceptance: 10,000 randomized sequences preserve selected content and order intent.
- **TS-11 P2 - Release device coverage is not defined.** Evidence no benchmark/device test configuration. Gap: the app targets SDK 36 with Media3, audio DSP, PiP and variable device output. Fix: matrix for phone, foldable, low RAM, Bluetooth, downloaded/offline and large font. Acceptance: sign-off record covers every release-candidate build.

## Player fast-start specification

### Required state model

```text
Idle
  -> Selected(contentRef, optimisticPosition)
  -> ResolvingSource
  -> PreparingPlayer
  -> Audible(playWhenReady, firstFrameAt)
  -> Enriching(metadataJobs)
  -> Ready

Any active state -> Buffering(reason) -> Audible
Any active state -> Failed(error, canRetry)
Audible -> Paused / Ended / Next / Previous
```

`Selected` is immediate UI identity, not proof that playback has started. The visible player may open here, but the formal buffering indicator must wait. `Audible` is set by the actual player callback or observable playing/ready state, not by `play()` returning.

### Startup sequence

1. Validate and normalize the selected `ContentRef` and queue context.
2. Save the previous episode progress from the existing in-memory playback snapshot. Do not wait for remote work.
3. Publish the selected identity, artwork, queue source and optimistic resume position in one UI update.
4. Acquire or reuse the MediaController and resolve the fastest source in parallel.
5. Prefer a downloaded file, then an existing Exo cache entry, then a resolved remote stream.
6. Call `setMediaItem`, set speed, `prepare()` and `play()` as soon as the fastest playable source is known.
7. On `READY`/playing, mark the session audible and only then start low-priority enrichment.
8. Update the optimistic episode with resolved duration, audio tracks, subtitle tracks, artwork and canonical metadata without replacing its stable identity.
9. Persist the session and queue snapshot after first audible frame or failure, not before every metadata response.

### Work that must not block first play

- Transcript lookup and AI generation.
- Sponsor segment lookup.
- Chapter refresh.
- Waveform generation.
- Recommendation graph harvest.
- Next-track prefetch.
- Image prefetch.
- Cloud sync and impression recording.
- Analytics that are not required for crash-safe playback.

### Async budgets

| Stage | Target | Hard behavior |
| --- | --- | --- |
| Selected UI render | Next frame | Player identity must not show the previous item. |
| Cached source command | P50 under 150 ms, P95 under 350 ms | Prefer local/cache source without network discovery. |
| Remote source command | P50 under 700 ms, P95 under 1.8 s on healthy Wi-Fi | Show buffering only after 250 ms without audio. |
| Sponsor lookup | P50 under 500 ms, timeout 1.5 s | Playback continues; late segments apply only if safe. |
| Chapter/metadata enrichment | Under 3 s | Use cached values until replaced. |
| Transcript first result | Under 1 s cached, 4 s network | Distinct loading and unavailable states. |
| Image first visible | Under 300 ms cached, 1.2 s network | Show branded fallback immediately. |

These are targets to validate on device, not measured current results.

### Buffering contract

There should be one user-visible spinner or progress treatment, driven by `PlayerUiState.bufferingReason`:

| Reason | Copy | Action |
| --- | --- | --- |
| `Connecting` | Connecting | Cancel |
| `Buffering` | Buffering | Keep controls available |
| `Seeking` | Seeking | No full-screen spinner after initial settled state |
| `SwitchingTrack` | Switching audio | Roll back on failure |
| `SwitchingVideo` | Loading video | Preserve audio state if possible |
| `Recovering` | Reconnecting | Retry after bounded policy |

Do not set generic `isBuffering = true` on selection. Derive visible buffering as `activeReason != None && elapsedSinceSelection >= 250ms && !isAudible`.

### Start from a selected row

The tap must capture a `PlaybackRequest` synchronously:

```text
contentRef
sourceQueueId
selectedIndex
resumePositionMsAtTap
playMode (preview/full/radio)
originalRouteKey
```

This prevents a row from changing under a filter or queue update while the player is opening.

### Failure and retry

1. Keep the failing item visible in the player.
2. Show an inline error with a short reason that can be expanded for diagnostics.
3. Keep Retry until a new item is selected, the user dismisses the error, or the app exits.
4. Retry the same `PlaybackRequest`, not `togglePlayPause`.
5. If fallback source succeeds, mark `Recovered` and explain it only in Advanced diagnostics.
6. A global snackbar may mirror the event but must not own the only action.

### Cancellation

A new `PlaybackRequest` increments a generation. Source resolves, transcript intents, sponsor results and artwork responses from older generations are ignored. `playJob` cancellation must not overwrite the new item with `isBuffering = false` or an old error.

## Sponsor skip event specification

### Visual structure

Reserve one 48 dp event slot between the transport area and the timeline. The slot exists even when no event is showing, so the timeline does not jump.

```text
[transport controls]
[event slot: 48 dp fixed]
   Skipped sponsor, 32 s             Undo
[timeline]
[elapsed / duration / actions]
```

The event may visually be a 36-40 dp pill inside the slot. The Undo target is at least 48 x 48 dp and is the only correction action.

### Timing and accessibility

- Display for eight seconds normally.
- If TalkBack is enabled, keep it until the announcement completes and for at least eight seconds.
- Announce once: "Skipped 32 seconds of sponsor content. Undo available."
- Use a polite live region, not assertive interruption.
- Do not repeatedly announce position changes during the automatic jump.
- Undo sets an episode-plus-segment ignore decision, seeks to segment start and dismisses the event.

### Overlap rules

Normalize sponsor segments before use:

1. Reject missing UUIDs, invalid ordering, zero or negative duration and positions outside known duration.
2. Clamp to media duration.
3. Merge overlapping or adjacent segments of the same action category when the gap is under two seconds.
4. If categories differ, keep the higher-priority user preference and expose the final merged label.
5. Do not skip the same content twice after a manual replay or Undo.

### Placement ownership

The event belongs to the player surface, not to Queue, Transcript or Audio settings. If the player is in Transcript or Video mode, the event appears in the shared player header or immediately above the mode body. Opening Queue or Settings shows it in the sheet header event slot. It must never cover queue rows, a transcript line, captions or the timeline.

### Settings

Use a small preference set:

- Skip sponsor reads: On by default when the user enables SponsorBlock-style skipping.
- Skip intros: Off by default.
- Skip outros: Off by default.
- Show skip notice: On.
- Advanced categories: collapsed and labelled.

Keep original category identifiers in diagnostics only.

### Metrics

Emit privacy-safe counts for:

- segment lookup success, empty and timeout,
- skip applied, manually replayed and undone,
- first segment latency,
- false-positive reports submitted by the user,
- event visible duration.

## Transcript provenance, storage and search specification

### Truth model

```kotlin
enum class TranscriptSource {
    WORD_ALIGNED,
    PROVIDER_CAPTIONS,
    ASR_GENERATED,
    DESCRIPTION_ONLY,
    SPEECH_MAP,
    UNAVAILABLE
}

enum class TranscriptStatus {
    IDLE,
    LOADING,
    READY,
    STALE,
    FAILED,
    UNAVAILABLE
}
```

Only `WORD_ALIGNED`, `PROVIDER_CAPTIONS` and `ASR_GENERATED` may enter the transcript reader, captions or quote index. `DESCRIPTION_ONLY` may be shown as "About this talk" or "Notes", never with timing claims. `SPEECH_MAP` may power silence/chapter diagnostics but not text search.

### Schema

Extend `transcript_cache` with:

| Field | Purpose |
| --- | --- |
| `sourceKind` | One value from `TranscriptSource`. |
| `status` | Durable lifecycle and freshness. |
| `languageTag` | BCP-47 language and script hint. |
| `engineId` | Provider or recognizer identifier. |
| `engineVersion` | Reproducibility after model updates. |
| `contentHash` | Detect source/media drift. |
| `generatedAt` | Freshness. |
| `attemptedAt` | Retry policy. |
| `confidence` | Optional aggregate ASR confidence. |
| `isSynthetic` | Defensive guard for placeholder content. |
| `wordAlignmentVersion` | Support future alignment upgrades. |

Add FTS columns or a `transcript_fts` table for verified text only: line text, speaker, content ID, timestamp, source kind and normalized search text.

### Lookup order

1. Valid word-aligned local transcript for the current media hash.
2. Valid cached verified transcript.
3. Provider captions or VTT.
4. On-device ASR if model and policy are available.
5. `UNAVAILABLE` with a clear Generate transcript action when allowed.
6. Never description-as-transcript.

### Generation

- Run ASR as a bounded WorkManager job with progress, pause/cancel and user consent for data/space use.
- Store partial progress by media hash.
- Do not write placeholder passage text to `fullText`.
- If the model is missing, return `MODEL_UNAVAILABLE`; do not persist a transcript row.
- On completion, validate monotonic timestamps, non-empty text and duration bounds before `READY`.
- Keep older verified transcript as `STALE` until replacement passes validation.

### Reader and captions

- Header shows `Transcript`, provenance label and language.
- Captions use only verified timed lines and one shared preference.
- Find mode maps active playback line to the filtered list index.
- While the user is searching or selecting text, pause auto-follow and show Resume Auto-Scroll.
- No matches produces a dedicated `No matching lines` state with Clear.
- Unavailable copy: "No transcript is available for this talk." and an optional Generate action.
- Failed copy retains Retry and last-known verified data if present.

### Quote search

Use FTS with `bm25` or equivalent ranking and snippet generation. Apply exact phrase boost, same-language boost and provider trust as tie-breakers, not labels. A quote hit opens the player at the line timestamp, with Back returning to the same result group and scroll.

### Acceptance

1. Description-only, VAD-only, malformed VTT and valid word-aligned fixtures each render the correct state.
2. Synthetic rows are excluded from quote search.
3. Track switching cannot show another track's transcript.
4. Transcript unavailable is distinguishable from loading and network error.
5. Portrait and fullscreen captions use identical state.

## Search relevance and result experience specification

### Interaction model

Search is one screen with four explicit phases:

1. **Idle:** Browse categories, recent searches and pinned searches. Recent and pinned are separate sections.
2. **Editing:** Suggestions, direct-link detection and recent refinements. Back exits editing without clearing the query.
3. **Results:** Local results first, then source groups. Show the active query, source counts and filters.
4. **Drill-down:** Category, channel, series or quote context. Back returns one level and restores scroll.

The field has a visible Clear action. The root Back exits Search only after the keyboard, modal, drill-down and editing layers have been popped. "Reset filters" is neutral and separate from Clear query.

### Query processing

```text
raw query
-> normalize punctuation, width and whitespace
-> detect direct URL, content ID or quoted phrase
-> tokenize with language-aware analyzer
-> local FTS + exact entity match
-> immediate local snapshot
-> parallel remote providers
-> source snapshots
-> ranking and grouping
-> final generation commit
```

Persist query generation. Each provider response carries `generation`, `source`, `startedAt`, `completedAt` and `status`. The UI ignores any response from an older generation.

### Ranking model

Start with explicit components rather than one opaque score:

| Component | Suggested range | Rule |
| --- | --- | --- |
| Exact title | 50 | Exact normalized title or alias. |
| Title prefix | 32 | Query starts the title. |
| Channel exact | 40 | Search intent is a creator. |
| Token coverage | 0-24 | Proportion of meaningful query tokens matched. |
| Phrase proximity | 0-18 | Tokens occur close together. |
| Source affinity | 0-10 | User follows or recently listens to the source. |
| Freshness | 0-8 | Fresh content only when query asks for new/current. |
| Spoken quality | 0-8 | Internal quality as tie-breaker. |
| Artwork | 0 | Never a relevance signal. |

Intent detection should distinguish title, creator, topic, quote, book, series and pasted link. "Chanakya" and "Osho meditation" should not use the same source mix.

### Result groups

Recommended order:

1. Direct match answer card when confidence is high: exact channel, series, quote or link.
2. Top talk or episode.
3. Channels.
4. Series and discourses.
5. Books and audiobooks.
6. Quotes from verified transcripts.
7. Related topics.

Each group has a count, source facet and a clear Show more. A low-confidence result never receives the oversized top-result card.

### Progressive publication

- Publish local cached hits immediately.
- Publish a remote source group as soon as it validates; do not wait for every provider.
- Keep committed groups in stable positions.
- New items may append within their group until settled.
- A later result may replace a slot only if its explicit relevance rank is higher and the item has not been interacted with.
- Connect a settled state to the result list so the loader stops without removing data.

### Failure behavior

Each source has one state: `NotRequested`, `Loading`, `Ready`, `Stale`, `Failed`. If one source fails:

- Keep local and successful groups.
- Show a compact "Some sources did not refresh" line with source details.
- Offer Retry for failed sources.
- Never show the global "No Matches Found" unless all relevant sources succeeded and returned zero.

### Filtering

One `SearchFilterSpec` is applied after all candidates are normalized. Length ranges must be disjoint: for example `1`, `2-10`, `11-35`, `36+`, `Unknown`. Labels read Fewest talks and Most talks when sorting by episode count. Runtime sorting is a separate option.

### Acceptance

1. Typing five characters on a warm cache shows local hits within 100 ms.
2. Fast typing leaves only the final query visible.
3. Exact channel search surfaces the channel before a loosely related talk.
4. A failed YouTube provider does not hide local Osho results.
5. Back, Clear and Reset each perform one defined action.
6. Result titles support two lines and all primary actions remain visible at 200% font scale.

## Recommendation policy specification

### Source balance

Home should be channel and creator-led where the user has given explicit signals. A practical first-release target, measured by visible items rather than shelf count:

| Source type | Target share | Why |
| --- | --- | --- |
| Continue listening and saved items | 10% | Preserve current intent. |
| Followed channels | 30% | Highest-confidence explicit signal. |
| Related creators and topics | 25% | YouTube/channel graph and recent listening. |
| Adjacent discovery | 20% | Exploration without abandoning taste. |
| Osho and editorial | 15% | Brand and curated discovery, capped and labelled. |

When insufficient candidates exist, redistribute to the next tier in order: followed, related, adjacent, editorial. Show an empty or stale source state rather than silently filling with unrelated Osho content.

### Candidate hierarchy

1. New releases from followed channels since last sync.
2. Unfinished items from followed channels or accepted sources.
3. Related channels and creators from explicit follows, watch history and YouTube relation edges.
4. Topic-adjacent talks and books.
5. Osho editorial and graph-related content.
6. Broad trending only after the above.

### Diversity

- Maximum two items per creator in a 20-item committed feed.
- Maximum two items from one source family in a shelf unless the shelf is explicitly "from this channel".
- Maximum one item per identical topic cluster in a compact shelf.
- Vary media type across a mixed feed: talk, channel, book and quote only when useful.
- Use maximal marginal relevance with relevance, creator similarity and topic similarity. A starting formula is `0.72 * relevance - 0.18 * creatorSimilarity - 0.10 * topicSimilarity`, then clamp and tune from metrics.

### Reasons

Allowed listener-facing reasons:

- Because you follow this channel
- More from a creator you listened to
- Because you listened to [series]
- Related to [topic]
- A fresh release from [channel]
- Editor's pick
- Popular with listeners of [topic]

Do not show "Tier 0", "Audited", "Purity", "Cache", opaque scores or raw seed terms.

### Refresh semantics

Separate three actions:

- **Automatic enrichment:** fills missing slots and never reorders committed content.
- **Return visit:** reuses the same daily snapshot unless data is stale or the user changes filters.
- **Explicit refresh:** replaces up to N discovery slots with unseen candidates, preserves followed content and current scroll anchor, then commits atomically.

Do not call `markSessionSoftSkips` for refresh. Do not advance the full session epoch. Do not clear every cache.

### Impression analytics

Record an impression only when a committed item is at least 50% visible for at least one second. Include `snapshotId`, slot ID, content ref and reason. Record click and completion separately. Never infer preference from a transient skeleton or prewarm.

### Acceptance

1. Followed content is present when fresh candidates exist.
2. No creator dominates the committed feed.
3. Every non-obvious recommendation has a truthful reason.
4. Refresh changes only declared discovery slots.
5. Offline or failed source keeps cached items visible and marked stale.

## Atomic Home snapshot and thumbnail policy

### Snapshot contract

```kotlin
data class HomeSnapshot(
    val snapshotId: String,
    val schemaVersion: Int,
    val generatedAt: Long,
    val committedAt: Long?,
    val status: SnapshotStatus,
    val seed: FeedSeed,
    val shelves: List<HomeShelf>,
    val sourceStates: Map<RecommendationSource, SourceState>
)

data class HomeShelf(
    val shelfId: String,
    val kind: ShelfKind,
    val revision: Long,
    val slots: List<HomeSlot>
)
```

`HomeSlot` has a stable slot ID and either `LoadingPlaceholder`, `Ready(item)`, `Stale(item, asOf)` or `Unavailable(reason)`. `item.key` is derived from `ContentRef`, not title or array index.

### Load algorithm

1. Read last committed snapshot from memory or disk.
2. Validate schema and filter compatibility.
3. Display committed snapshot without a full-screen skeleton.
4. Launch source refresh jobs with bounded concurrency.
5. Score candidates off the main thread.
6. Build a candidate snapshot with stable shelf and slot IDs.
7. Validate quotas, diversity, filters and source state.
8. Commit once with a new snapshot ID.
9. Swap content with exact stable keys and preserve scroll anchor.

### Partial updates

Partial updates are only permitted into a placeholder that is already visible and sized. They may not:

- insert a new shelf above the current viewport,
- change the order of committed shelves,
- replace an item the user is interacting with,
- clear an existing per-shelf failure,
- change the full feed seed.

### Explicit refresh algorithm

1. Capture current scroll anchor and interaction generation.
2. Mark only refresh-eligible discovery slots as candidates for replacement.
3. Keep followed and current listening items fixed.
4. Request candidates in parallel without clearing last-good caches.
5. Score and enforce diversity.
6. Commit one revision.
7. Keep the same scroll anchor if it still exists; otherwise preserve position relative to the nearest visible shelf.
8. On failure, keep all old items and show `Refresh failed - showing previous feed`.

### Thumbnail priority

| Priority | Request set | Behavior |
| --- | --- | --- |
| P0 | First artwork in first viewport, hero and current player | Immediate, decode at exact target size. |
| P1 | Remaining first two viewport cards | Start after P0 requests are issued. |
| P2 | Next six visible rows during scroll | Start during scroll, deduplicated. |
| P3 | Below-fold shelves | Only after idle or explicit browse. |
| Cancelled | Routes left or items removed | Cancel queued work; keep completed cache. |

The image coordinator receives actual item IDs, not an index approximation. It deduplicates URL and target size, caps parallel requests and exposes source/fallback state.

### Coil policy

- Use memory cache for thumbnails and a larger config only for hero/detail artwork.
- Decode at the rendered size with explicit width and height.
- Use RGB_565 for non-critical thumbnails only.
- Use hardware bitmaps where supported and ARGB_8888 for large hero art with gradients/text.
- Keep `DiscourseArtwork` fallback visible underneath loading and failure states.
- Add `placeholder`, `error` and telemetry equivalents through the shared artwork component.
- Do not prefetch every shelf on every recommendation object change.

### Home acceptance

1. Same user, same day, no refresh: identical shelf order and item order.
2. Explicit refresh: unchanged followed and listening items; changed eligible slots only.
3. Full network failure: last committed feed remains visible and operational.
4. Process recreation during load: one final snapshot commits, not every intermediate one.
5. First visible thumbnail request precedes below-fold requests.
6. No scroll jump when source groups resolve.

## Queue and audio settings design

### Queue row contract

- 72 dp minimum height, 84 dp at 200% font or two title lines.
- 56 x 56 dp square artwork for audio; 64 x 40 dp video frame where aspect is meaningful.
- Title: two lines maximum.
- Metadata: creator or series, duration and source state, one line.
- Primary row tap plays or opens the item according to the section contract.
- Trailing area: one 48 dp More target. Edit mode adds accessible move earlier/later.
- Current item uses a clear playing indicator and label, not only accent color.
- Recommended items have a short reason such as "Because you follow this channel".

### Queue sections

1. Now playing: identity and current source.
2. Up next: ordered upcoming queue with count.
3. Suggestions: optional additions, clearly separate.
4. History: explicit recent items and durable Clear history.

Do not mix suggestions into the same ordered list without a divider. If the UI says "Next", every item below it must actually play next.

### Reorder implementation

- Use `QueueItemId` with content ref and insertion instance.
- Move by stable ID, never displayed index.
- Use measured row height for drag threshold.
- Provide Move earlier, Move later and Remove in each menu.
- Announce "Moved [title] to position 3 of 12" and offer Undo for destructive changes.
- Preserve order while filtering is separate; queue itself should not be filtered by a screen search unless explicitly labelled.

### Audio settings target

The first screen should contain:

```text
Sound
  [Off] [Voice] [Headphones]
  Device profile: Automatic / Headphones / Car

Playback
  Audio language
  Mono for one earbud
  Skip silence (Audio only)

Advanced
  Loudness normalization
  Equalizer
  AutoEq profile
  Audio diagnostics
  Reset sound settings
```

`Voice` should be a safe preset combining the relevant clarity and normalization choices. `Headphones` can use an appropriate profile if a trusted one exists. The user never needs to interpret "32-bit Float DSP" to choose a good result.

### Audio technical safeguards

- Telemetry updates at most once per second and only while the sheet is visible.
- All DSP changes are transactional; failed effects roll back to the last working state.
- Video mode hides or labels unsupported trimming and DSP.
- Auto-normalization is opt-in or shows a visible one-time notice with Undo.
- Language track selection belongs with Playback, not EQ.
- "Off" must mean actual bypass and the UI must say whether any effect is active.

### Acceptance

1. Queue title and metadata remain distinguishable for long names at 200% font.
2. Reorder is correct with duplicates and source changes.
3. TalkBack can complete reorder without drag.
4. Audio settings common path fits one screen.
5. No effect state changes silently.
6. Telemetry does not cause repeated layout animation or skip frames.

## About and Channel page specification

### Stable tabs

Use:

```text
Episodes / Chapters | About | Related
```

For a channel, label Related as Channels & Talks. Tabs stay present for valid content and show meaningful empty or failure content instead of disappearing during enrichment.

### Identity header

Required information:

- Artwork or avatar with source-aware shape.
- Type badge: Channel, Podcast, Discourse Series, Audiobook or Playlist.
- Canonical title, up to three lines.
- Creator/owner and handle.
- Provider: YouTube, RSS, Osho World or local.
- Follow/Following and Share.
- Primary Resume or Play.

The header should not mix "Play" from the current queue if another collection owns playback. Collection transport uses queue-source identity from the player state.

### About body

Order:

1. Source description, preview three lines with Show more.
2. Generated summary only if labelled `Generated summary`.
3. Facts grid: episodes, average length, language, provider, last synced.
4. Links: Open website, Open on YouTube, Copy source link.
5. Recent releases.
6. Related channels.
7. Related talks.
8. Source attribution and data freshness.

No fabricated biography. No "trusted tier" copy. If a fact is unknown, omit it rather than filling it with a different metric.

### Channel freshness and follow

When the user follows a channel:

- Show Following immediately.
- Create or refresh the channel source.
- Show last synced time in About.
- Empty channel state distinguishes "No releases yet", "No connection" and "Sync failed".
- Follow state persists across profiles and cloud sync according to one ownership rule.

### Related content

For a YouTube or RSS channel, recommendations should flow through:

1. Same channel recent releases.
2. Related channels from graph and explicit signals.
3. Related talks from those channels.
4. Topic-adjacent Osho and editorial items.

The user should see why an item is related and which provider it belongs to.

### Acceptance

1. About exists for every valid detail item.
2. No synthetic description is presented as source text.
3. Channel identity and source link are visible within the first viewport.
4. Related channels and related talks are separate.
5. Long biography and partial metadata render without blank cards.

## Canonical share-link specification

### Route model

| Object | Canonical path | Required query |
| --- | --- | --- |
| Content/series | `/c/{id}` | None |
| Talk/episode | `/t/{id}` | Optional `t` timestamp |
| Playlist | `/p/{id}` | None |
| Queue or mix | `/q/{id}` | None |
| Invite/portable playlist | `/i/{id}` | None |

The server resolves IDs to display metadata, Open Graph tags and app association. Public links must not contain titles, creators, images, feed URLs or compressed playlist payloads.

### Server requirements

1. Redirect unsupported browsers to a stable web preview.
2. Return Open Graph title, description, image and canonical URL.
3. Publish `/.well-known/assetlinks.json` for Android app links.
4. Support old `/s`, `/e`, `/p` and `/m` routes through 301/302 adapters.
5. Decline deleted or private content with a human-readable page.
6. Never trust caller-supplied title or image for displayed preview.

The server was not available in this repository, so this is a required implementation contract, not a verified backend defect.

### App behavior

- Normalize every incoming route to `ContentRef` plus optional timestamp.
- If cached, display preview immediately.
- If remote, show a stable preview skeleton and keep the original URL for Retry.
- Save and Play are explicit actions. Back dismisses preview without clearing unrelated local detail.
- Resolve only once even if both external intent and share sheet are active.
- Legacy links remain accepted for at least two major app versions.

### Clipboard and sharing

A copied link should normally be under 120 characters. If a short link cannot be prepared, show one of:

- Copy canonical link
- Copy portable offline file
- Retry preparation

Do not silently substitute truncated content. Preview the exact exported quote text and playlist count before opening the Android share chooser.

### Acceptance

1. New links contain no metadata query parameters.
2. Old links still open.
3. Cold browser, cold app, warm app and no-app flows are tested.
4. Shared playlist count is exact.
5. Incoming preview survives local-detail state changes.
6. Link analytics do not store raw query text.

## Presentation, modal and motion contract

### Presentation stack

Use one ordered stack:

```text
MainRoute(tab, savedScroll)
DetailRoute(series/playlist/mix, parentTab, restoreKey)
PlayerRoute(active)
PlayerModeRoute(transcript/queue/audio/chapters/settings)
FeedbackEvent(slot)
```

Only one destructive confirm may exist above the current stack. Opening a mutually exclusive PlayerMode either replaces the previous mode or is rejected if a draft has unsaved changes.

### Sheet structure

```kotlin
OshoScaffoldSheet(
    title,
    subtitle,
    onDismiss,
    headerActions,
    footer
) {
    LazyColumn { ... }
}
```

The sheet owns:

- drag handle and title,
- optional subtitle,
- one scroll container,
- IME padding,
- navigation-bar padding,
- sticky footer,
- dismiss reason (`Back`, `Scrim`, `Action`),
- accessibility heading and focus restoration.

### Feedback priority

| Priority | Examples | Behavior |
| --- | --- | --- |
| Critical | Merge failure, failed restore, destructive error | Persistent until dismissed or repaired. |
| Corrective | Sponsor Undo, bookmark Undo, delete Undo | At least 8 seconds and accessible action. |
| Success | Saved, followed, queued | 2-4 seconds, non-blocking. |
| Progress | Preparing share, syncing | Inline, not a snackbar. |

No routine success message may delay a corrective action.

### Motion ownership

`AppNavigator` owns top-level route transitions. `PlayerSurface` owns open/close. Mode content owns only a crossfade. Shared components own press feedback. Screens must not add their own scale or translation to the same navigation event.

Reduced motion maps:

- route translation to opacity,
- scale to none,
- spring to immediate or 120 ms fade,
- tab pop to selected indicator,
- haptics to off by default.

### Geometry acceptance

1. Sponsor event does not move the timeline.
2. Sheet loading does not move title or footer.
3. Opening player does not resize the underlying page.
4. Queue row title wrapping does not move neighboring rows during playback ticks; only the affected row has stable calculated height.
5. Snackbar appears above the mini player and does not cover primary controls.
6. A 200% font scale test has no overlapping visible text in the critical screens.

## Architecture target

### Package and module boundaries

A full Gradle module split is beneficial but can be staged. Minimum safe boundaries:

```text
core:model
  ContentRef, Episode, Series, ShareTarget, Transcript, errors

core:design
  Theme, MotionPreferences, Artwork, MediaRow, CollectionHeader, Sheet, Feedback

core:data
  repositories, database, media cache, network clients

feature:navigation
  AppRoute, AppNavigator, route restoration, deep-link normalization

feature:home
  HomeSnapshot, candidate producers, ranking, publication reducer, stateless UI

feature:search
  SearchQuery, SearchSnapshot, source groups, filters, ranking, state reducer

feature:player
  PlaybackRequest, PlaybackSession, PlayerController facade, transport state,
  timeline, queue, transcript, sponsor events, audio settings

feature:library
feature:detail
feature:sharing
```

### File decomposition priorities

| Current file | Required extraction |
| --- | --- |
| `MiniPlayerAndSheet.kt` | `PlayerSurface`, `PlayerHeader`, `PlayerTransport`, `Timeline`, `SponsorEventSlot`, `QueueSheet`, `AudioSettingsSheet`, `TranscriptPane`, `VideoPane`, `PlayerActions`. |
| `MainViewModel.kt` | Home, Search, Library and Share actions delegated to focused state holders/use cases. |
| `PlayerController.kt` | `SourceResolver`, `PlaybackSession`, `PlayerErrorCoordinator`, `SponsorCoordinator`, `QueueController`, `AudioEffectsCoordinator`. |
| `RecommendationEngine.kt` | Candidate producers, feature extraction, ranking, diversity, quota, snapshot reducer and persistence. |
| `HomeScreen.kt` | route shell, committed snapshot renderer, shelf renderers and image coordinator hook. |
| `SearchScreen.kt` | search field, idle browse, result groups, filters and direct-link preview as separate stateless components. |
| `OshoDesignKit.kt` | tokens, text roles, buttons, rows, cards, sheets, feedback and artwork packages. |
| `SeriesDetailScreen.kt` | hero, tabs, episode list, About, chapters, bookmarks, playback rules and related content. |
| `ShareLinkBuilder.kt` | canonical link builder, legacy adapter and offline export. |

### State rules

1. Use immutable state for every screen.
2. Send events into one reducer or state holder per route.
3. Persist stable IDs, not transient list indices.
4. Use `SavedStateHandle` for route args, query, tab, filter and modal identity.
5. Use `Flow` or StateFlow for data; no UI state mutation from background threads.
6. Use `separate loading, stale and error state from content.
7. Add stable `key` to every lazy item.
8. Do not call navigation from a ViewModel formatting layer; emit typed route intents.

### Data migration sequence

1. Add new nullable transcript provenance fields and backfill only known verified rows.
2. Add a synthetic flag default false, but mark known description/VAD rows during migration by engine metadata where available.
3. Introduce FTS shadow table and compare query results offline.
4. Switch readers to verified rows behind a feature flag.
5. Remove fallback persistence only after rollback window.
6. Add `ContentRef` mapping at serialization boundaries before replacing legacy slug fields.

## Performance budgets and mechanics

### Release budgets

Targets should be measured on a low-end supported API 26/29 device and a current mid-range API 35/36 device. Use P50 and P95 over at least 30 iterations.

| Metric | P50 target | P95 target |
| --- | --- | --- |
| Cold app shell visible | Under 1.2 s | Under 2.5 s |
| Warm shell visible | Under 350 ms | Under 900 ms |
| Cached playback first audible | Under 500 ms | Under 1.2 s |
| Remote playback first audible | Under 1.5 s | Under 3.0 s |
| Player open frame settle | 280 ms | 320 ms |
| Home refresh commit | Under 1.5 s for local/cache | Under 5 s with network and stale fallback |
| Search local results | Under 100 ms | Under 250 ms |
| Search first remote group | Under 800 ms | Under 2.5 s |
| Transcript cached load | Under 100 ms | Under 300 ms |
| Quote FTS query | Under 50 ms for cached device corpus | Under 100 ms |
| Visible image loaded | Under 300 ms cached | Under 1.2 s network |
| Janky frame rate on committed Home scroll | Under 1% janky frames | Under 3% |
| Player open/close jank | Under 1% | Under 3% |
| Crash-free sessions | 99.8% | Release gate |
| ANR rate | Under 0.05% | Release gate |

These are proposed budgets. Current values are unmeasured because no device session was available.

### CPU and memory

- No network, disk or full-list sorting on the main thread.
- Home candidate generation uses bounded parallelism and cancellation.
- Image memory stays below Android's reported available cache budget; no hard-coded 250 MB disk growth without user-visible storage policy.
- Transcript memory cache is LRU and size-accounted in characters or bytes.
- Player prewarm has a concurrency limit and does not compete with visible playback.
- Database queries use indexes and FTS where text search is involved.

### Instrumentation

Add trace sections:

- `app.startup.shell`
- `home.load.cache`
- `home.load.network`
- `home.rank`
- `home.commit`
- `home.image.prefetch`
- `search.local`
- `search.remote.<source>`
- `search.commit`
- `player.source.resolve`
- `player.prepare`
- `player.first.audible`
- `player.enrich.sponsor`
- `player.enrich.transcript`
- `queue.reorder`
- `share.prepare`
- `transcript.query`

Trace names are stable and should be visible in Macrobenchmark and systrace output.

## Delivery plan

The sequence below is intentionally dependency-ordered. Do not start with a wholesale visual restyle, because the data and navigation contracts will change under it.

### Phase 0: Safety, baselines and test harness

**Size:** M

**Deliverables**

- Fix the P0 account merge dismissal behavior first.
- Add `androidTest`, macrobenchmark module and screenshot test scaffold.
- Add source-level design lint for raw radius/color/font-size where practical.
- Download or otherwise run the existing unit tests successfully on the project toolchain.
- Add device checklist for API 26, API 29, API 31, API 35/36 and a foldable/tablet.

**Exit criteria**

- Account merge dismissal cannot commit.
- Startup, Home refresh and player start have baseline traces.
- CI runs unit tests and at least one instrumentation smoke test.

### Phase 1: Typed navigation, insets and motion owner

**Size:** L

**Deliverables**

- Create `AppRoute`, `DetailRoute`, `PlayerModeRoute`, `AppNavigator`.
- Replace local detail and modal visibility flags.
- Add saved route state and restoration tests.
- Add `LocalBottomDockInset` and remove hardcoded 148 dp from Home, Search, Library, Playlist and Mix.
- Replace tab/detail/player transform stack with a single transition owner.
- Add reduced-motion adapter.

**Exit criteria**

- Back and predictive Back follow one stack.
- Main tab, scroll and filter restore after process death.
- No visible page jump when mini player appears/disappears.
- Motion tests pass with animator duration scale 0, 1 and 2.

### Phase 2: Shared components and visual system

**Size:** L

**Deliverables**

- Implement `MediaRow`, `CollectionHeader`, `ScaffoldSheet`, `ActionButton`, `FilterChip`, `Artwork`, `FeedbackHost`.
- Adopt 48 dp action targets and two-line media titles.
- Move text strings and accessibility labels to resources.
- Normalize shape families and screen gutters.
- Add screenshot and accessibility assertions.

**Exit criteria**

- Home, Search, Library, detail, player and modal screens use the same row/header/sheet contracts.
- 200% font and narrow width test matrix passes.
- No repeated raw style values in newly changed call sites.

### Phase 3: Player fast start and error ownership

**Size:** L

**Deliverables**

- `PlaybackRequest`, `PlaybackSession`, source resolver cache-first path.
- Delayed buffering indicator.
- Inline persistent player error and true Retry.
- Priority and cancellation rules for prefetch, sponsor, transcript, artwork and chapters.
- Instrumentation for first-frame latency.

**Exit criteria**

- Cached playback first audible meets budget.
- Enrichment work starts after audible state.
- No spinner flash for fast starts.
- Failed playback remains actionable.

### Phase 4: Home snapshot and recommendation policy

**Size:** XL

**Deliverables**

- `HomeSnapshot` immutable model and commit reducer.
- Candidate producers separated from scoring and rendering.
- Followed/related/adjacent/editorial quotas and diversity caps.
- Atomic refresh with deterministic daily seed.
- Stable slot IDs and preserved scroll anchor.
- Correct impression recording.

**Exit criteria**

- Same-session Home order is stable.
- Refresh does not soft-skip visible content.
- Followed channel content is prioritised.
- Failure keeps last-good feed.

### Phase 5: Search relevance and progressive results

**Size:** L

**Deliverables**

- `SearchQuery` normalization and intent detection.
- `SearchSnapshot` generation and per-source state.
- Local-first progressive publication.
- FTS quote search.
- New result groups, source facets and visible explanation.
- Back/Clear/Reset separation.

**Exit criteria**

- Exact channel/title queries rank correctly in a golden corpus.
- One provider failure does not create a false empty state.
- Warm local results meet budget.

### Phase 6: Transcript truth and sponsor events

**Size:** L

**Deliverables**

- Transcript provenance migration and verified-only reader.
- Remove description/VAD persistence as transcript.
- FTS over verified lines.
- Transcript state machine and captions parity.
- Sponsor event slot and bounded lookup, Undo and accessible announcement.

**Exit criteria**

- No synthetic transcript appears in reader or quote search.
- Sponsor banner does not move timeline or collide with player modes.
- Description-only talk reports unavailable clearly.

### Phase 7: Queue, audio settings, About, channels and sharing

**Size:** XL

**Deliverables**

- Two-line 72-84 dp queue rows.
- Accessible reorder and stable queue identities.
- Simplified audio settings with Advanced disclosure.
- About/Channel identity and source cards.
- Canonical short links plus legacy adapter and server contract.
- Incoming preview isolation.

**Exit criteria**

- Queue rows are readable at 200% font.
- Audio common path fits one screen.
- Channel page names provider and handle.
- New links are short, canonical and metadata-free.
- Old links still resolve.

### Phase 8: Performance verification and release

**Size:** M

**Deliverables**

- Full device matrix run.
- Macrobenchmark, accessibility, screenshot and intent tests.
- Crash/ANR dashboards and metric alerts.
- Rollout flags and rollback checklist.

**Exit criteria**

- All P0/P1 acceptance conditions pass.
- Performance budgets have no unexplained regression.
- Manual TalkBack and reduced-motion sign-off is complete.
- Rollback can restore old Home, transcript and link behavior without data loss during the first release window.

## File-by-file implementation map

| File or area | Required work | First acceptance gate |
| --- | --- | --- |
| `AuthScreens.kt` | Make all dismiss paths cancel-only. Add explicit merge and replace confirmations. | Swipe, Back, scrim and outside tap do not alter data. |
| `MainActivity.kt` | Introduce typed navigation, modal stack, measured dock inset, one player transition owner and reduced-motion support. | Back matrix and process restoration pass. |
| `OshoDesignKit.kt` | Split design system into tokens, text, artwork, rows, buttons, chips, sheets and feedback. Add contract parameters. | Shared component snapshots and semantics pass. |
| `MiniPlayerAndSheet.kt` | Extract player, timeline, sponsor slot, queue, transcript pane, audio settings and actions. Adopt stable event geometry and two-line queue rows. | Player and sheet screenshot tests pass on narrow and large-font devices. |
| `PlayerController.kt` | Add cache-first source resolver, playback request/session states, delayed buffering, inline error and enrichment priority. | Cached first-audio and error Retry tests pass. |
| `MainViewModel.kt` | Reduce to route/state orchestration; delegate Home, Search, Library, Share and playback actions. | No direct remote/ranking logic in route state holder. |
| `RecommendationEngine.kt` | Separate candidates, features, scoring, diversity, quotas and snapshot commit. | Deterministic seed and source-balance tests pass. |
| `HomeScreen.kt` | Render committed snapshot, stable slot keys and viewport-first image coordinator. | No order change during remote completion; first-screen images prioritized. |
| `SearchScreen.kt` | Add explicit phases, source groups, Back/Clear/Reset semantics, two-line rows and visible reasons. | Golden query and failure-state tests pass. |
| `SeriesDetailScreen.kt` | Stabilise tabs, shared collection header, About/Channel structure, related groups and row actions. | Partial metadata and 200% font tests pass. |
| `PlaylistDetailScreen.kt` and `MixDetailScreen.kt` | Adopt collection header, stable ID operations and queue-source transport. | Filtered playback and reorder tests pass. |
| `Entities.kt`, `OshoDao.kt`, `OshoDatabase.kt` | Add transcript provenance, status, generated metadata and FTS; add migration tests. | Synthetic rows excluded; FTS latency budget passes. |
| `TranscriptRepository.kt` | Remove description timing fallback from transcript, add verification and typed state. | Description-only fixture is unavailable, never a synced transcript. |
| `MediaProcessingUtils.kt` | Separate speech mapping from ASR text and stop persisting placeholders. | Model-missing path returns `SpeechMap` only. |
| `ShareLinkBuilder.kt` | Add canonical ID links, legacy parser adapter, compact timestamp and no metadata payload. | Old/new link matrix passes. |
| `AndroidManifest.xml` | Register canonical routes while retaining legacy paths during migration. | App-link verification succeeds on staging and production. |
| `OshoShareSheet.kt` | One preparation state, exact preview, explicit failure and no silent fallback. | Copy/Share parity test passes. |
| `OshoStreamApp.kt` | Adaptive Coil cache and bitmap policy. | Image quality and memory benchmark pass. |
| `Theme.kt` | Add motion preferences, adaptive artwork decode policy hooks and final semantic color checks. | Contrast and reduced-motion tests pass. |
| `app/src/androidTest` | Add Compose navigation, playback, share, accessibility and deep-link tests. | CI runs on emulator and one physical device. |
| `benchmark` module | Add cold start, Home scroll, Search and player open/close Macrobenchmarks. | P50/P95 artifacts retained per release. |

## Device and quality test matrix

### Device classes

| Class | Minimum verification |
| --- | --- |
| Low-memory phone, API 26 | Cold start, cached playback, Home, transcript search, audio effects, image pressure. |
| Mainstream phone, API 29 | Full functional suite, share links, offline and Bluetooth output. |
| Modern phone, API 35/36 | Predictive Back, reduced motion, TalkBack, PiP, 120 Hz motion and app links. |
| Foldable | Layout continuity, player resize, sheet rotation and keyboard. |
| Tablet or large window | Gutter, max-width, multi-column and touch targets. |
| No Google services / restricted network | RSS, local downloads, unavailable provider states and retry. |

### Network and content fixtures

- Fast Wi-Fi, slow 3G-equivalent, high latency, packet loss, captive portal and full offline.
- Cache warm, cache cold, downloaded audio, downloaded video and partially downloaded item.
- Osho World, YouTube channel, YouTube video, RSS podcast, LibriVox book and shared playlist.
- Transcript: word-aligned, provider captions, ASR, description-only, VAD-only, malformed, stale and failed.
- Sponsor: no segments, one segment at zero, overlapping segments, late segment, invalid segment and ignored segment.
- Images: cached, slow, missing, 404, redirect and low-quality 4:3 thumbnail.

### Accessibility matrix

- TalkBack reading order and action labels.
- Switch Access for queue and playlist reorder.
- Font scale 100%, 150%, 200% and maximum supported.
- Display size 100% and 150%.
- Reduced motion and animator duration scale 0.
- High contrast and color correction.
- English, Devanagari and RTL pseudo-locale.

### End-to-end scenarios

1. Home first launch, warm launch, explicit refresh, offline refresh and process recreation.
2. Search exact title, channel, quote, transliteration, pasted link, provider failure and true zero results.
3. Open Series from Home, Search, Library, Playlist and shared link; Back through every layer.
4. Start cached audio and remote audio; verify first visible state, first audible state and enrichment.
5. Skip a sponsor segment, wait, Undo, replay, rotate and reopen player.
6. Open transcript, no transcript, ASR generation, quote seek, find no match and caption fullscreen.
7. Reorder queue and playlist with filter, duplicate and large font.
8. Change audio language, preset, trim and output route while video/audio mode changes.
9. Follow a channel, refresh its feed, open About, open related channel and share it.
10. Create and consume a playlist share link; test canonical and legacy routes.

## Metrics and observability

### Product health

| Metric | Desired direction | Diagnostic use |
| --- | --- | --- |
| Home refresh success rate | Increase | Detect provider or snapshot failures. |
| Home item order changes per session | Decrease | Measure churn. |
| Followed-channel share of Home | Meet policy | Verify user intent is respected. |
| Search top-result click rate by query class | Increase | Evaluate relevance. |
| Search no-result rate after provider failure | Decrease | Separate failure from true empty. |
| Transcript unavailable rate | Measure, do not force down | Prevent false content. |
| Quote search click-through | Increase | Validate verified transcript index. |
| Sponsor skip undo rate | Decrease toward stable baseline | Detect false positives. |
| Audio settings open-to-change completion | Increase | Measure simplification. |
| Share link open success | Increase | Validate server/app links. |

### Performance and reliability

- Cold and warm start P50/P95.
- First visible and first audible playback latency.
- Home refresh commit latency and snapshot churn count.
- Search local and first remote group latency.
- Image hit rate, memory cache hit rate, decode size and placeholder duration.
- Frame jank during Home scroll and player open/close.
- ANR, crash and OOM rates.
- Transcript FTS latency and row count.
- Audio effect initialization errors and output route changes.

### Privacy

Do not store raw query text, raw share text, full transcript content or channel browsing history in analytics. Use bounded source IDs and content IDs where needed for debugging, or hashes only if a clearly documented retention policy exists.

## Risks, flags and rollback

| Risk | Mitigation | Rollback |
| --- | --- | --- |
| Navigation rewrite creates duplicate routes or lost scroll | Shadow route reducer tests, preserve old navigation adapter behind flag, restore keys in saved state. | Disable typed navigator and restore old stack while keeping route parsing tests. |
| Home ranking change reduces familiar content | Run offline replay on impression/click fixtures, cap quotas, compare before release. | Restore last committed snapshot schema and previous ranking weights. |
| Transcript migration accidentally hides valid data | Add nullable fields, shadow compare, keep last verified row. | Reader reads old verified path; migration remains additive. |
| Playback fast path skips required rights or source checks | Source resolver validates entitlement and fallback before command. | Feature flag cache-first resolver; retain legacy path. |
| Canonical links break existing shares | Accept old routes indefinitely through adapter and test browser/OG. | Keep legacy route registration and server redirects. |
| Audio processor changes destabilize playback | Roll back effect state transactionally; keep platform bypass path. | Disable new DSP profile; preserve user preference. |
| Account merge workflow causes data loss | Require explicit confirmation, backup snapshot and verified cloud pull before overwrite. | Keep local backup and restore entry point. |

Every high-risk change should be independently feature-flagged: `typed_navigation`, `atomic_home_snapshot`, `cache_first_playback`, `verified_transcripts`, `canonical_links`, `unified_sheets` and `viewport_image_priority`.

## Open questions before implementation

1. Confirm the canonical production share domain and who owns the redirect, Open Graph and `assetlinks.json` deployment.
2. Confirm whether transcript ASR is intended to ship on-device only or with explicit user consent for cloud processing.
3. Confirm the desired Home mix between followed channels, YouTube related creators, Osho editorial and books after the first experiment.
4. Confirm the minimum supported interaction target and whether the app must support external keyboards and switch access.
5. Confirm whether SponsorBlock categories are a user-facing preference or an advanced diagnostic setting.
6. Confirm whether the app needs to preserve a shared playlist preview across a full process death or only warm relaunch.
7. Confirm the exact release matrix of low-end Android 8/9 devices and foldables.

## Definition of done

### Player

- Optimistic selected state is immediate.
- Buffering is delayed and truthful.
- Cached playback starts before enrichment.
- Inline error and Retry persist.
- Sponsor event has a fixed slot and accessible Undo.
- Queue, transcript and audio settings do not overlap the primary transport.

### Home

- Committed snapshot has stable IDs, order and source state.
- Refresh preserves followed content and scroll anchor.
- No content is punished as disliked merely because refresh occurred.
- Images are requested viewport-first.
- Failure keeps last-good data.

### Search

- Exact matches and source groups are explainable.
- Provider failure is not empty success.
- Back, Clear and Reset are distinct.
- Quote search uses verified FTS content.

### Transcript

- Provenance is explicit.
- Description and VAD placeholders cannot masquerade as transcript.
- Reader and captions share one source and preference state.
- Unavailable, loading, stale and failed are visually and semantically different.

### Visual system

- One row, collection header, sheet, action and feedback contract.
- 48 dp targets.
- Two-line media titles where needed.
- No hardcoded bottom dock inset.
- Reduced motion and 200% font tests pass.
- No nested decorative cards.

### Release

- Unit, instrumentation, screenshot, accessibility and macrobenchmark gates pass.
- No P0 or P1 finding remains unreleased without a written exception.
- Rollback path is tested for each feature flag and migration.
- Device limitations and measured results are recorded against this report.

## Priority totals

| Priority | Legacy findings | Additional findings | Total |
| --- | ---: | ---: | ---: |
| P0 | 1 | 4 | 5 |
| P1 | 25 | 105 | 130 |
| P2 | 54 | 107 | 161 |
| P3 | 4 | 4 | 8 |
| **Total** | **84** | **220** | **304** |

The P0 duplicate risk is intentional where it appears in both the legacy account finding and the modal ownership finding: one identifies the concrete account flow, and the other establishes the reusable interaction contract that prevents recurrence.

## Final recommendation

Implement the programme in this order:

1. Remove the destructive dismissal path.
2. Add the instrumentation needed to prove first-audio, Home stability and image priority.
3. Replace navigation and modal booleans with one typed stack.
4. Build the shared row, header, sheet, motion, inset and feedback contracts.
5. Make playback cache-first and metadata-second.
6. Commit Home atomically and enforce channel-led recommendation balance.
7. Make Search progressive and explainable.
8. Make transcript provenance truthful and rebuild quote search on FTS.
9. Simplify audio settings and widen queue rows.
10. Standardise About, channels, share links and provider attribution.

The largest quality gain is not a new visual theme. It is removing uncertainty: one player state, one navigation stack, one committed Home snapshot, one transcript truth and one interaction system. Once those are in place, polish becomes predictable and the app feels fast because it stops doing unrelated work before the user's next intent.

## Verification limitation

This report is based on source inspection only. No Android emulator, physical device or backend deployment was available. Therefore:

- No cold-start, first-audio, frame-rate or memory number is claimed as current.
- No touch target or overlap is claimed as a rendered measurement, only as a source-derived risk.
- No account operation, cloud merge, share resolution or audio output path was executed.
- Backend canonical-link and Open Graph behavior remains a required implementation and test, not an observed backend defect.

The next engineering action should be the Phase 0 fixture and benchmark harness, followed by the account-safety fix. The UI redesign should not start until those safety and measurement foundations are in place.

