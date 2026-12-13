# Part 1: Product and UI system

**Document:** 1 of 3

**Status:** Source-verified visual and component specification. No application code is changed.

**Purpose:** Define the mature product operating model, trust language, information architecture and visual system every Cadence surface must share before implementation begins.

**Primary readers:** Product, design, Android UI platform, trust and personalization review, accessibility review and engineers reviewing component anatomy.

**Canonical ownership:** This part owns the product operating model, information architecture, content and trust language, theme, typography, spacing, component appearance, card anatomy, overflow placement, modal visual structure, optical alignment, design-system governance and visual acceptance. Part 2 owns lifecycle continuity, platform behavior, loading, motion, controls, localization, experiments and runtime interaction. Part 3 owns source evidence, architecture and delivery.

**Companion documents:** [Programme index](00-index.md), [Part 2: Surface implementation](02-surface-implementation.md), [Part 3: Technical audit and delivery](03-technical-audit-and-delivery.md).

## How to use this part

1. Read the operating model, priority summary and experience target to understand the product decisions.
2. Use information architecture, content language and navigation rules before reviewing individual screens.
3. Use the global interface, theme and component sections as the visual contract.
4. Use card, overflow and alignment sections when reviewing screens or implementing shared components.
5. Use design-system governance, the theme code plan and industry-level product acceptance during migration.
6. When a visual decision changes, update this part first and then check the dependent loading and implementation rules in Part 2.

This part does not try to repeat every screen-specific loading layout, motion rule or source finding. Those belong to Parts 2 and 3 so the visual contract stays readable.

## Executive decision

Cadence does not need another cosmetic layer over the current structure. It needs five foundation fixes first:

1. Make Home deterministic and atomic so a refresh does not rotate the whole page, punish visible content as "soft skipped" or republish several incomplete shelves.
2. Make playback start from the cached or selected item immediately, then enrich metadata in the background. The first audible frame should not wait for premature buffering state, waveform decoding, synchronous queue persistence, or blocking track/mode round-trips.
3. Replace the mixed detail stack, local modal flags and separate player state with one typed, restorable navigation and presentation stack.
4. Treat transcript provenance as product data. Description text and voice-activity placeholders must never be presented or persisted as a transcript.
5. Standardise the interaction system: one row, one collection header, one sheet contract, one motion owner, one content inset, one feedback owner and one set of touch-target rules.

The visual result should feel quieter and more focused, with Spotify-like speed in the sense of predictable playback and continuity, not with a wall of controls. The app should expose a small common path and keep technical audio, recommendation and diagnostic controls behind progressive disclosure.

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
| 1 | Stable Home snapshot protocol | Current refresh clears several caches, marks visible items, advances the epoch and publishes many partial states. | `MainViewModel.kt:929-998`, `MainViewModel.kt:1174-1198`, `RecommendationEngine.kt:1924-1945`, `RecommendationEngine.kt:2268-2749` |
| 2 | Fast playback path | Selection is set immediately but `isBuffering = true` starts before media resolution, waveform decoding and `persistQueueSnapshot`, and media commands are issued late. | `PlayerController.kt:1206`, `PlayerController.kt:1377`, `PlayerController.kt:1395`, `PlayerController.kt:1403-1416`, `PlayerController.kt:1528-1531` |
| 3 | Typed navigation and one motion owner | The manual detail stack, modal booleans and multiple transform owners create a brittle presentation model. | `MainActivity.kt:350-397`, `MainActivity.kt:529-556`, `MainActivity.kt:583-650`, `MainActivity.kt:742-800` |
| 4 | Transcript provenance and quote search | Descriptions and synthetic VAD passages are currently persisted as transcripts. | `TranscriptRepository.kt:115-137`, `TranscriptRepository.kt:279-327`, `MediaProcessingUtils.kt:291-356` |
| 5 | Sponsor event slot | The five-second skip banner lives inside the scrubber stack and changes nearby geometry. | `MiniPlayerAndSheet.kt:2080-2116`, `PlayerController.kt:960-979` |
| 6 | Shared component contracts | One-line rows, 36 dp chips, unowned insets and non-bounded sheets spread the same defects across screens. | `OshoDesignKit.kt:1421-1524`, `OshoDesignKit.kt:1741-1812`, `OshoDesignKit.kt:2874-2906` |
| 7 | Search and recommendation quality | Source-tier boosts, internal labels and broad cache invalidation weaken relevance and explainability. | `MainViewModel.kt:1766-1775`, `MainViewModel.kt:1927-1969`, `RecommendationEngine.kt:2287-2749` |
| 8 | Share and media URL cleanup | Public links expose metadata, use legacy routes and can exceed useful length. | `ShareLinkBuilder.kt:161-215`, `AndroidManifest.xml:44-52` |
| 9 | Performance and device proof | The codebase has unit tests but no device UI, macrobenchmark or accessibility automation in this checkout. | `app/src/test`, absence of `app/src/androidTest` and benchmark module |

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

## Mature consumer audio app operating model

Premium audio apps do not feel mature because they contain more screens or more controls. They feel mature because the same few promises hold in every state:

1. The user reaches content or playback quickly.
2. The app remembers what the user was doing.
3. Navigation and Back behave predictably.
4. Local content remains usable while remote work happens.
5. The current playable item and queue behave as one session.
6. Personalization is explained and controllable.
7. Failure is isolated to the affected content or source.
8. Platform controls, interruptions and offline use are treated as first-class product states.
9. The visual system is calm enough that exceptions are meaningful.
10. Every important behavior is measurable and safe to roll back.

This is the operating standard for Cadence. It is inspired by the clarity and continuity of mature music and spoken-audio products, not by copying their brand or exact screen layouts.

### System behaviors and anti-patterns

| System behavior | User experience it creates | Cadence implementation | Industry anti-pattern to avoid |
| --- | --- | --- | --- |
| Fast first value | The app feels responsive immediately | Cached shell, cached identity and local content render before network enrichment | Blank screen or full-page loading bar while cached data exists |
| Persistent session | Listening feels continuous across screens and relaunch | Player, queue, playback position and source remain a durable session | Player resets or queue disappears when a detail route closes |
| Stable information architecture | The user always knows where they are | Three root tabs, typed detail routes, persistent player and bounded task sheets | Content destination disguised as a temporary modal |
| Action economy | The next action is obvious | One primary action and at most one secondary action per row/card | Play, Save, Share and More competing on every item |
| Progressive enrichment | Slow metadata does not block the product | Artwork, title and play state first; transcript, sponsor, chapters and recommendations later | Waiting for every subsystem before first audio |
| Honest state | The user understands what is happening | Fresh, stale, partial, empty, offline and failure are visually and semantically distinct | Empty state used for failure or skeleton used forever |
| Controlled personalization | Recommendations feel useful, not mysterious | Reasons in listener language plus follow, hide and reset controls | Internal scores, tier language or sudden page rotation |
| Platform continuity | Controls work beyond the app screen | Media notification, lock screen, Bluetooth, calls, Assistant, Cast, PiP and automotive adapters map to one session | In-app state disagreeing with lock screen or headset controls |
| Local-first resilience | Weak networks do not erase progress | Cache-first reads, bounded retries, stale preservation and explicit offline actions | Clearing good content before a replacement is ready |
| Inclusive operation | More users can complete the same journey | TalkBack, switch access, captions, 200% font, reduced motion and localized layouts are part of acceptance | Accessibility review left until visual polish is finished |
| Safe evolution | The app improves without surprising users | Feature flags, staged rollout, comparison fixtures and reversible migrations | A UI or ranking experiment silently changes the whole feed |
| System governance | Components stay coherent as the app grows | Versioned tokens, component maturity states, owned contracts and migration rules | Every team creates another card, sheet, color or spacing scale |

### Time-horizon quality model

| Horizon | What the user judges | Required product response |
| --- | --- | --- |
| First 100 ms | Did my input register? | Immediate press, focus, selected or pending feedback |
| First second | Did the app open the right thing? | Correct route, cached identity and stable layout |
| First interaction | Can I understand and act? | One primary action, no hidden mandatory control and working Back |
| First session | Can I browse, play, queue and leave without losing context? | Durable player session, stable tabs and clear source truth |
| First failure | Does the app protect my data and explain recovery? | Preserve content, isolate error and provide one recovery action |
| Repeated use | Does the app remain predictable and personalized? | Stable ordering, controllable recommendations and consistent action meaning |
| Long-term trust | Does the product respect time, privacy and control? | Transparent provenance, honest technical language and reversible choices |

### Product success statement

Cadence should feel **fast before it feels animated**, **personal before it feels algorithmic**, **capable before it feels technical** and **premium before it feels decorated**. When these conflict, preserve speed, truth, user control and accessibility before adding visual expression.

## Information architecture and navigation model

### Root structure

```text
App shell
  Home
  Search
  Library
  Shared detail route
    Series / Channel / Playlist / Mix / About
  Persistent player session
    Mini player
    Full player
    Queue / Transcript / Chapters / Audio / Video modes
  Task sheets
    Add to playlist / Share / Sort / Confirm / Settings
  System entries
    Deep link / Widget / Resume tile / Notification / Assistant / Cast / PiP
```

The three root tabs answer three different user intentions:

| Root tab | Primary intention | Must not become |
| --- | --- | --- |
| Home | Discover and continue | An unstable feed controlled by every recommendation worker |
| Search | Find a known or related item | A permanent catalog dashboard |
| Library | Return to saved, followed, downloaded or completed content | A duplicate Home feed |

### Navigation contracts

1. **Content destination:** use a route. Series, Channel, Playlist, Mix, About and settings pages are destinations, not sheets.
2. **Bounded task:** use a sheet. Add to playlist, share, sorting, confirmation and short option selection fit a sheet.
3. **Persistent playback:** the player is an app-level surface, not a fourth tab and not a detail-page child.
4. **One top owner:** exactly one route or overlay receives Back at a time.
5. **Predictive return:** closing a detail route returns to the exact parent tab, filter, scroll position and selected item.
6. **No surprise destination:** refresh, recommendation or sync can update content but cannot open a page or move the user.
7. **No duplicate history:** tapping the same content repeatedly updates the current route instead of pushing identical copies.
8. **Tab reselect:** on a root tab, reselect may scroll to top only when it does not discard a query, filter or unsaved draft. At the top it is a no-op.
9. **Detail Back:** returns to the previous route before changing tabs. Tapping the parent tab from a detail may return to that root only according to one documented rule, not two competing handlers.
10. **Player Back:** closes the top player mode, then the full player, then leaves the underlying page intact.
11. **Deep links:** resolve into the same typed routes as in-app navigation and preserve a safe Back path.
12. **System entry:** notification, widget, Resume tile, Assistant or Cast intent opens the exact content or player state rather than the app home.

### Route versus sheet decision

| User task | Presentation | Reason |
| --- | --- | --- |
| Inspect a series, channel, playlist, mix or About page | Route | It is a durable content destination that can be linked and restored |
| Play or pause current content | Persistent player action | It must remain available across routes |
| Open full player | App-level overlay | It represents the now-playing session |
| Select a playlist destination | Sheet | The task is bounded and returns to the same route |
| Search within a picker | Sheet with fixed search | It is part of the picker task |
| Confirm removal or overwrite | Confirmation | The decision is explicit and destructive |
| Change audio preset | Settings sheet or mode | It is a bounded operational task |
| Browse recommendations | Route, section or dedicated mode | It is content, not a transient choice |
| Read a transcript | Player mode or detail section | It supports the current listening session and retains playback context |

### Shell behavior

- The bottom navigation remains stable and never covers content, player controls or a sheet footer.
- The mini player is one persistent session surface. Its information region expands the player; its single visible transport action is Play/Pause.
- Page scrolling reserves the measured dock height from one scaffold-owned inset.
- Status bars, navigation bars, gesture insets, IME and landscape cutouts are resolved at the route shell.
- The shell may reflow between phone, foldable and tablet widths, but destination identity and Back behavior stay the same.
- Tablet and foldable layouts may use list-detail presentation, but the list selection, detail route and restored item must remain one semantic destination.

### Information density

| Surface | Density rule |
| --- | --- |
| Home | Fewer, stronger shelves with clear editorial hierarchy |
| Search | Dense rows after the query, quiet idle hierarchy before it |
| Library | Higher density with stable sections and visible management |
| Detail | Identity-rich hero, then scannable rows |
| Player | Lowest density; one dominant play action and no engineering dashboard |
| Queue and transcript | Information-rich but one clear reading/action column |

## Content design, trust and personalization language

### Voice and label rules

1. Use direct listener language: `Play`, `Pause`, `Resume`, `Save`, `Saved`, `Follow`, `Following`, `Download`, `Downloaded`, `Retry`.
2. A label describes the outcome, not the implementation: `Could not load this channel`, not `API 503`.
3. Button labels stay stable when possible. Use state text only when the meaning genuinely changes.
4. Do not use internal ranking, provider or technical audio terms in the common path.
5. Counts state what they count: `12 talks`, `4 hr 18 min`, `Downloaded`, `Unavailable offline`.
6. Time expressions use one system for elapsed, remaining, duration and release age.
7. Source labels use recognizable provenance: channel, show, publisher or provider name in listener language.
8. Recommendation reasons are short and truthful: `Because you follow this channel`, `More from this show`, `Popular in this topic`.
9. Technical terms such as normalization, center-channel processing or source strategy appear only inside Advanced and include a plain-language effect.
10. Do not use copy to compensate for a hidden or non-working control.

### Empty, loading and error copy

| State | Required structure | Example |
| --- | --- | --- |
| First load | One concise loading description, not per-block narration | `Loading your library` |
| Empty library | Reason plus one useful action | `Nothing saved yet` / `Browse Home` |
| No search results | Query context plus adjustment | `No talks found for "..."` / `Clear filters` |
| Offline with cache | Availability plus continued action | `Offline. Downloaded talks are still available.` |
| Source failure | Affected region plus Retry | `Could not load recommendations` / `Retry` |
| Session expired | Consequence plus sign-in recovery | `Sign in again to sync your library` |
| Unavailable content | Truth plus safe alternative | `This talk is no longer available` / `Open channel` |
| Permission denied | Specific permission plus Settings action | `Allow notifications to receive new releases` / `Open settings` |
| Destructive failure | Preserve data and explain what changed | `Playlist was not deleted. Nothing was removed.` |

### Personalization and trust

- Every recommendation surface must have a defensible source category: followed channel, related channel, saved topic, listening history, editorial or explicit user action.
- A recommendation can be hidden or dismissed without hiding the channel or changing unrelated Home sections.
- Following a channel must have a visible state and immediate explanation of what changes.
- Personalized order must not silently rewrite the committed Home feed during reading.
- The user needs a route to reset or inspect personalization where account or sync settings exist.
- Listening progress, account merge and recommendation data are scoped to the signed-in identity and privacy policy.
- Sponsor skip is disclosed as a service action with Undo, not as unexplained audio manipulation.
- Transcript origin must be visible when it affects trust: captions, generated transcript or unavailable.
- Analytics may record categories and outcomes, not raw transcript content, search text in unrestricted logs or unnecessary personal identifiers.

### Content safety and recovery language

- Never claim success before the operation is durable.
- Never say `Deleted`, `Merged`, `Saved` or `Downloaded` when only a request began.
- Keep unsaved user input after recoverable failure.
- Destructive copy names the object: `Remove download`, `Delete playlist`, `Discard changes`.
- Undo language names what returns: `Undo sponsor skip`, `Undo bookmark removal`.
- Offline copy distinguishes `not downloaded` from `download failed`.
- A stale result says when useful: `Showing saved results from 09:42`.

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
| Channel discovery card | `DK:1051-1158` uses a 54 dp vertical avatar (up to two subtitle lines) or 52 dp horizontal avatar (one subtitle line), a one-line name and a Follow pill. | The identity is readable, but the card lacks a stable provider or handle line, the Follow target is smaller than 48 dp, and every Follow tap triggers haptics. |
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
| Full player | `MP:1198-1231` adds an artwork-derived ambient glow; `MP:2295-3065` combines inline Save Bookmark (audio) or Follow/Save strip (video), quick speed, five transport keys, Sleep, Clarity, Share and Queue. | The player reads as an audio control panel rather than a listening surface, and technical controls compete with playback. |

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
| Library playlist row | Play (or chevron when empty) plus long-press management. | Visible More; optional current Play/Pause replaces nothing else. | Remove long press as the sole manager and remove the empty-state chevron. Tapping row opens playlist. |
| Library collection row | 34 dp Play plus long-press management. | 48 dp More; optional 48 dp current Play/Pause. | Add discoverable management. Use full target sizes. |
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
| Full player identity | Inline bookmark button in audio mode (`MP:2300`) and creator strip Follow/Save pill in video mode (`MP:2354-2429`). | Creator name as a text destination only. | Follow, Save and Bookmark belong on the channel/series page or in More, not inside the listening identity. |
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
| `Less Like This (Mute Topic)` | `Less like this` with consequence explained in the sheet |
| `Block Channel Forever` | `Hide this channel from recommendations` |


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

## Design system operating model

A design system is not complete when a token file exists. It needs a controlled lifecycle, clear ownership and measurable adoption rules.

### Three token layers

| Layer | Cadence examples | Change authority | Rule |
| --- | --- | --- | --- |
| Primitive | Neutral scale, spacing scale, type scale, radius scale, duration scale | Design-system owner | Raw values live here and almost nowhere else |
| Semantic | Canvas, surface, text primary, text secondary, destructive, selected, playing, disabled, offline | Design-system owner with product review | Screens consume meaning, not raw values |
| Component | Media-row title size, action-slot width, sheet header height, player control size | Component owner | Component aliases reference semantic tokens |

The theme must expose every reusable decision through one API: `CadenceTheme.colors`, `CadenceTheme.typography`, `CadenceTheme.spacing`, `CadenceTheme.shapes`, `CadenceTheme.motion` and `CadenceTheme.icons`. A component must not invent a local color, radius or duration scale because the existing token is close enough.

### Component maturity lifecycle

| Stage | Meaning | Allowed use | Exit criteria |
| --- | --- | --- | --- |
| Candidate | A real repeated need has been identified | One pilot screen behind local extraction | Anatomy, states and accessibility documented |
| Experimental | API and visuals are being validated | Limited feature usage, never broad migration | Screenshot, large-font, RTL and interaction tests pass |
| Stable | Approved default implementation | Any production use | Owner, migration notes, examples and deprecation path exist |
| Deprecated | Still supported for migration | Existing call sites only | Replacement, deadline and lint rule exist |
| Removed | No call sites remain | None | Test and source search confirm removal |

A screen must not promote a local layout into a second shared component because it wants one exception. The design-system owner either adds a documented variant or rejects the variation.

### Component API rules

1. Components accept immutable UI models and typed callbacks, not the whole ViewModel or mutable app state.
2. Loading and error belong to the owning route/region, not to independent children that can create competing spinners.
3. Trailing action slots are part of layout even when the action is absent.
4. State is explicit: selected, playing, buffering, failed, stale, unavailable and disabled are not inferred from color.
5. Text roles and line counts are enforced by the component.
6. Every interactive component owns its minimum touch target and accessibility semantics.
7. Local overrides require a named variant, not an arbitrary `Modifier` chain.
8. Components must support 200% font and long localized text before they become Stable.
9. Multiple icon-only actions are prohibited unless the component is specifically designed as an action toolbar.
10. Deprecation is planned before a component is widely adopted. Do not leave two permanent row or sheet systems.

### Component coverage

The stable system must cover more than buttons and cards:

| Family | Required stable components |
| --- | --- |
| App structure | App scaffold, top bar, bottom navigation, mini-player reserve, snackbar host |
| Typography | Page title, section title, item title, metadata, numeric time, status label |
| Artwork | Square talk art, video art, channel avatar, playlist collage, stable fallback |
| Content | Media row, shelf card, collection grid item, collection header, section header |
| Actions | Primary, secondary, destructive, icon button, More menu, chip, segmented control |
| Sheets | Scaffold sheet, action row, selection row, search body, fixed footer, confirmation |
| Feedback | Inline status, skeleton region, empty state, error state, undo host |
| Player | Mini player, full player shell, transport control, timeline, event rail, mode body |
| Forms | Text field, helper/error text, switch, radio row, numeric option list |

### Design-system governance

| Role | Responsibility |
| --- | --- |
| Design-system owner | Tokens, component anatomy, versions, deprecation and visual consistency |
| Product design reviewer | Information hierarchy, action economy, content language and product truth |
| Android platform owner | Compose API, accessibility semantics, performance and release safety |
| Accessibility reviewer | Touch, screen reader, large text, reduced motion, localization and contrast |
| Feature owner | Consumes stable contracts, supplies screen evidence and does not fork components |
| QA owner | Maintains screenshot, state and interaction regression fixtures |

### Change workflow

1. Describe the user problem and affected screens.
2. Confirm an existing component or token cannot solve it.
3. Prototype one Candidate usage with final geometry and states.
4. Review normal, stale, loading, empty, error, disabled, 200% font and reduced-motion variants.
5. Approve the API and semantic token changes.
6. Add screenshot and Compose accessibility tests.
7. Mark the component Experimental, then Stable after device verification.
8. Migrate one screen family, record adoption and remove obsolete aliases.

### Design-system source of truth

- Version the token and component specification with the app.
- Every component page states purpose, anatomy, variants, state, keyboard or remote behavior, TalkBack behavior and prohibited usage.
- Preview fixtures use real long titles, real provider names and representative artwork.
- The design system does not use a perfect one-word mock title to hide wrapping defects.
- Production components must render in the actual app environment, not only in a preview.
- New raw font-size, radius, color or duration values fail lint after the migration window.

### Design-system acceptance

- Every primary screen consumes stable shared components.
- No component contains a local typography or color scale.
- Loading, error and interaction states are part of the component, not patched at call sites.
- Token and component changes have one named owner.
- Deprecated components have a replacement and removal condition.
- Screenshot fixtures prove that shared components survive real content.

## Industry-level product operation acceptance

Mature consumer audio products feel simple because strict product contracts hide internal complexity. Cadence should adopt that operating level before it expands the number of settings, controls or home modules. The following checklist is the minimum cross-product bar for calling a surface industry-ready.

### Navigation and continuity

- Home, Search, Library, detail routes and player surfaces have one stable information hierarchy.
- Every route has a clear parent, Back behavior and direct-link fallback.
- Tab reselect restores the tab's remembered root instead of creating an unexplained duplicate.
- A system entry, notification, widget, share link, headset action or Assistant request enters through the same navigation model as an in-app action.
- Rotation, backgrounding and process death preserve only state that still reflects current user intent.
- One player identity and one queue identity are shared by all app and system surfaces.

### Action economy

- Every screen has one obvious primary action and only actions with real context.
- Cards expose Play and, where justified, one secondary action plus a menu with at least two useful commands.
- Technical audio controls are grouped under one understandable mode, with one active preset and an explicit bypass.
- Sponsor skip is a non-blocking event action and never competes with transport, navigation or the page composition.
- Repeated, unavailable or unsupported controls are removed rather than shown as dead UI.
- More menus follow one placement, focus and dismissal contract.

### Visual hierarchy

- Artwork, title and creator identity establish content recognition before utility controls.
- Typography has a small, fixed set of roles. Screen-specific font scales and arbitrary emphasis are rejected.
- The interface uses opaque, semantic surfaces with restrained contrast and no decorative glass, blur or glow.
- One clear focus exists per viewport. Cards do not become the default container for every page section.
- Spacing, gutters, control heights, action slots and title line counts remain stable across content and states.
- Long names, missing artwork, localized text and 200% font reflow without moving neighboring controls.

### State and feedback

- Every data region distinguishes first load, warm cache, stale refresh, partial data, empty, offline, denied, recoverable failure and terminal failure.
- The shell remains visible while content loads. Skeletons use final artwork and text geometry instead of a generic full-screen loader.
- Refresh keeps valid content usable and limits progress feedback to the affected region.
- Every destructive action states its scope and provides safe cancellation or undo where possible.
- Success is durable. A toast or spinner cannot be the only evidence that a download, follow, save or account change completed.
- Errors name the failed object and the next useful action without leaking internals.

### Motion and input

- Each route, sheet, player and menu transition has one owner.
- Open and close motion reverse on a consistent axis and never replay unrelated loading animation.
- Progress, waveform, sponsor and transcript updates do not relayout transport or row geometry.
- Reduced motion and animation scale zero preserve the full task without spatial animation.
- Touch, keyboard, TalkBack, media buttons, predictive Back and external-device controls operate the same actions.
- Focus returns to the initiating control after a menu, sheet or modal dismissal.

### Content and trust

- Recommendation reasons are specific, truthful and connected to a signal the user can understand or control.
- Sponsored, generated, verified and user-provided content are disclosed at the level where the distinction matters.
- Transcript origin, search excerpt origin and unavailable states are explicit.
- Clear-history, personalization, download and privacy controls have observable and durable effects.
- Saved, followed, downloaded and completed language is used consistently and only when the state is confirmed.
- Notification, lock-screen, share and deep-link text remains meaningful outside the app.

### Personalization and privacy

- Recommendations combine explicit intent, recent behavior, long-term affinity, freshness, diversity and negative feedback under a bounded ranking policy.
- No single event causes a fragile whole-feed reorder while the user is reading.
- Account-scoped personalization changes atomically on account switch or sign-out.
- Search history, transcripts and listening history have a defined analytics classification.
- Analytics events are typed, documented and free of unrestricted personal content.
- A user can reset or reduce personalization without losing local playback or downloads unexpectedly.

### Performance perception

- First visual response appears before network completion.
- Cached content renders without a skeleton and without waiting for enrichment.
- The player reaches first audible playback independently of artwork, transcript, chapters, waveform, sponsor and recommendations.
- Visible artwork wins over offscreen prefetch, with one request owner per content identity.
- Search cancels obsolete work, preserves the current query and explains partial remote failure.
- Lists use stable keys and fixed final geometry so loading, image decode and progress updates do not cause visible jumping.

### Accessibility and localization

- Every action is reachable, named and at least 48 x 48 dp.
- Selected, playing, expanded, loading and unavailable states are expressed semantically, not only by color.
- Screen-reader order follows visual and task order, and decorative skeleton elements are hidden.
- Every screen passes 200% font and representative right-to-left layouts.
- Strings, counts, dates, durations and plural forms use locale-aware resources.
- Accessibility and localization review is mandatory for a component before it becomes Stable.

### Design-system governance

- Semantic tokens and stable components are the production source of truth.
- Every component has an owner, maturity state, supported variants and prohibited usage.
- Loading, error, selected, disabled, large-text and reduced-motion states are part of the component contract.
- Migrations remove old paths instead of leaving two permanent visual systems.
- Raw production colors, font sizes, radii and durations fail lint after the migration window.
- Adoption is proven by code coverage, screenshot fixtures and cross-device tests, not by a component gallery.

### Operating acceptance

A surface is industry-ready only when it passes the relevant Part 2 release gates and the evidence is retained. A polished static screen is not enough. The team must be able to demonstrate navigation recovery, stale-content behavior, player-platform agreement, accessibility, localization, privacy-safe analytics, experiment rollback and design-system ownership for the same release candidate.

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

