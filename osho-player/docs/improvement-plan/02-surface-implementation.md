# Part 2: Surface implementation

**Document:** 2 of 3

**Status:** Source-verified implementation specification. No application code is changed.

**Purpose:** Translate the product and visual system into dependable screen and platform behavior: continuity, operating journeys, media-session integration, offline and failure states, accessibility, localization, privacy, experiments, loading, skeletons, motion, latency, control placement and release-quality gates.

**Primary readers:** Android feature and media/platform engineers, motion, accessibility, localization and privacy reviewers, QA engineers validating state behavior and product reviewers checking surface completeness.

**Canonical ownership:** This part owns app-wide continuity, operating journeys, platform media integration, offline and failure behavior, accessibility and localization behavior, personalization privacy, experiment safety, module coverage, skeleton geometry and timing, motion ownership, control budgets, interaction latency, design-system adoption behavior and Gates 1-16. Part 1 owns product direction, visual tokens and component anatomy. Part 3 owns findings, architecture and delivery evidence.

**Companion documents:** [Programme index](00-index.md), [Part 1: Product and UI system](01-product-and-ui-system.md), [Part 3: Technical audit and delivery](03-technical-audit-and-delivery.md).

## How to use this part

1. Read the app-wide state, journey and platform contracts before changing a surface.
2. Find the target surface in the complete module matrix.
3. Read its loading and skeleton specification before writing UI code.
4. Read the motion owner and control budget for the same surface.
5. Use the runtime section to determine state scope, list keys, image ownership and data boundaries.
6. Close the surface only against the relevant Gates 1-16 and the detailed evidence in Part 3.

## Implementation order inside this part

The sections are intentionally ordered by implementation dependency:

1. App-wide state and operating journeys.
2. Media session, platform integration, offline and failure behavior.
3. Accessibility, localization, personalization privacy and experiment safety.
4. Player, sheet and motion contracts.
5. Motion and loading principles.
6. Card and player implementation sequence.
7. Complete module coverage.
8. Skeleton primitive and per-module skeleton matrix.
9. Surface motion and interaction behavior.
10. Compose, image and data optimization.
11. Control and option cleanup.
12. Industry-quality release Gates 1-16.

This part does not replace the detailed fast-start, sponsor, transcript, search, recommendation, Home, queue, About or share specifications in Part 3.

## App-wide state and continuity model

Industry-level apps make a clear distinction between what happened, what is saved and what is only on screen. Cadence needs the same separation before screens are migrated.

### State categories

| Category | Examples | Lifetime | Owner |
| --- | --- | --- | --- |
| Identity | Signed-in account, local profile, merge state | Until account change | Account/session domain |
| Route | Selected tab, detail route, overlay stack, Back destination | Until navigation replaces it; survives process death where valid | App navigator |
| Content | Home snapshot, search groups, detail data, library groups | Until invalidated by freshness, user action or schema change | Repository/state holder |
| Playback session | Current item, play state, position, source, speed, queue and output route | Across routes, backgrounding and normal relaunch | Player service/controller |
| Preference | Audio preset, download policy, appearance, larger mini-player video | Until user changes or account-scoped policy replaces it | Settings store |
| Task | Download, share preparation, merge, transcript generation, sync | Until success, cancel or terminal failure | Durable worker/task owner |
| Transient UI | Menu expanded, focus, current sheet, temporary reveal | Short-lived; restored only where meaningful | Presentation state |

### Persistence and restoration contract

| State | Configuration change | Background and resume | Process death | Fresh launch |
| --- | --- | --- | --- | --- |
| Selected root tab | Preserve | Preserve | Restore last valid tab | Default tab or deep-link destination |
| Detail route | Preserve | Preserve while valid | Restore route identity and first cached page | Deep link or none |
| Back stack | Preserve | Preserve active stack | Restore only safe user-visible routes, not transient confirmations | Empty |
| Search query | Preserve in field | Preserve until user clears it or session policy expires | Restore when it is user-visible context | Empty or recent-based idle |
| Filter and sort | Preserve | Preserve | Restore with query/tab | Stored default |
| List scroll | Preserve | Preserve | Restore by stable item key when possible | Start position |
| Current player item | Preserve | Preserve | Restore session from service snapshot | No item or last intentional session |
| Playback position | Preserve | Preserve | Restore from persisted session | Last intentional position |
| Queue and queue source | Preserve | Preserve | Restore if consistent with current item | Empty or saved intentional queue |
| Open full player | Preserve across configuration | Keep player state; choose presentation policy on resume | Restore mini player first, not a blocking full-screen modal | None |
| Player mode | Preserve top mode if safe | Preserve only when still relevant | Collapse to player; do not restore destructive or draft modes blindly | Closed |
| Audio preset | Preserve | Preserve | Restore scoped setting | Stored default |
| Download task | Observe persisted worker state | Continue through WorkManager/service | Restore from database | Available in Library |
| Share preparation | Preserve visible sheet when safe | Cancel or resume explicitly | Do not silently repeat share | Closed |
| Auth draft or merge decision | Preserve typed values when safe | Explain pending state | Never commit from restored default | Empty |

### Restoration order

Restore in this order so the first frame is useful and safe:

1. App theme and accessibility settings.
2. Last valid playback session shell and mini-player identity.
3. Selected root route and saved root context.
4. Cached content for that route.
5. Safe detail route or deep-link route.
6. Open overlay only if it is non-destructive and still valid.
7. Background refresh and enrichment.

Never restore a destructive confirmation, an obsolete share sheet, a completed download dialog or a stale error over newer valid content.

### State invariants

1. One playable item is the current session. Mini player, full player, notification, lock screen, Cast and automotive adapters all read that same identity.
2. One queue belongs to the session. Opening a new unrelated item follows an explicit replacement policy.
3. One route stack exists. Local booleans do not determine Back order.
4. One selected tab exists. Detail routes reference their parent rather than duplicating a tab.
5. One load state exists per content region. A parent and its child do not both own the same request.
6. One source of truth exists for a saved or followed object. Search, Home, detail and Library reflect the same persisted action.
7. A process-death restore is based on stable IDs, not serialized list indices.
8. A background completion cannot rotate, scroll or navigate the foreground screen.
9. A failed optional enrichment cannot invalidate usable identity, playback or cached content.
10. A user-initiated destructive operation commits only after explicit confirmation and durable success.

### Invalidation rules

| Event | Required invalidation | Must remain valid |
| --- | --- | --- |
| Follow or unfollow | Followed-channel groups and related recommendation inputs | Current playback, queue, downloads and unrelated Library items |
| Save or remove bookmark | Bookmark rows and affected progress state | Current playback and transient list position where keys remain |
| Complete download | Download row and storage totals | Player session and cached playback |
| Sign out | Account-scoped personal and sync content | Explicit local-only content according to product policy |
| Account merge | Refresh account-scoped identity, Library and recommendation state | Current safe playback session and unrelated local downloads |
| Content removed remotely | Detail availability and future recommendation eligibility | Cached download according to license and retention rules |
| Provider timeout | That provider group or detail enrichment only | Cached content and other provider groups |
| App update or migration | Only regions whose schema or contract changed | Valid settings, playback session and unaffected cache |

Background work is cancelled or retained by ownership:

- Cancel search and image prefetch when the query or viewport is gone.
- Retain active playback, download and durable sync work under their service or worker contract.
- Reuse transcript or chapter work only when it belongs to the active or imminent player item.
- Cancel detail enrichment when the route is gone unless the result is needed by the current session.

## End-to-end operating journeys

A screen can look correct while the end-to-end journey is broken. These journeys are the product-level acceptance model.

### Journey 1: Cold launch and resume

| Step | Required behavior | Failure or degradation |
| --- | --- | --- |
| Process starts | Drawable shell appears without waiting for remote data | Slow disk migration can delay shell only when required for correctness |
| Session restore | Theme, mini player and last intentional destination appear from cache | Corrupt session is discarded safely and reported only if user-visible |
| Root content | Selected cached tab renders first | Network failure preserves cached content |
| Enrichment | Current tab refreshes in the background | Other tabs and player remain usable |
| Interruption | Deep link, notification, widget or Resume tile wins over default restore | Missing target falls back to a safe root with explanation |

### Journey 2: Discover and play

| Step | Required behavior | Failure or degradation |
| --- | --- | --- |
| Browse | Home or Search shows stable content with visible source identity | One failed source leaves other groups usable |
| Select | Tapping content opens detail or starts only when the action explicitly says Play | No ambiguous tap behavior |
| Start | Mini player identity updates immediately and media command starts from cache when possible | Buffering state appears after real delay |
| Enrich | Artwork, transcript, sponsor, chapters and recommendations attach progressively | Optional failures do not interrupt playback |
| Leave and return | The same item and position remain available | Restore never starts a different item silently |

### Journey 3: Search to action

1. The field accepts input immediately.
2. Local results appear before remote groups.
3. Obsolete requests cannot replace current-query results.
4. A result row opens its destination or runs its one explicit action.
5. Follow, save or play state updates consistently across open result surfaces.
6. Empty and failed groups are distinguishable.
7. Back returns to the same query, filter and scroll position.

### Journey 4: Listening session and queue

1. The current item is the queue/session identity.
2. Next, Previous, completion and queue promotion follow one queue policy.
3. Manual queue changes survive navigation and normal relaunch.
4. Reordering or removal affects only the intended item and preserves current playback.
5. Recommended queue items are optional and labeled as recommendations.
6. New unrelated playback clearly replaces or keeps the existing queue according to one documented rule.
7. Sponsor skip, sleep timer and playback speed do not rewrite queue identity.

### Journey 5: Save, follow and manage

1. The action is visible, named and stateful.
2. The optimistic state is reversible and resolves against durable storage.
3. Failure restores the prior visual state and explains the result inside the current surface.
4. Home, Search, detail and Library agree after the operation.
5. Destructive operations name the object, confirm when needed and provide Undo only when semantically valid.
6. Management options are not hidden behind an undiscoverable long press.

### Journey 6: Download and offline

1. Download eligibility is explained before the action.
2. The row distinguishes queued, preparing, downloading, paused, complete and failed.
3. Progress does not reorder or resize the row.
4. Storage and network policy are visible where they affect the user.
5. Cached downloads remain playable offline and clearly identified.
6. An interrupted worker resumes safely or exposes Retry.
7. Removing a download distinguishes file removal from library deletion.

### Journey 7: Share and deep link

1. Share opens a preview with the exact object, count, visibility and link or export type.
2. Preparing one link does not block unrelated sharing choices.
3. The Android chooser opens once with the final content.
4. Incoming deep links resolve through the same typed route as in-app navigation.
5. Invalid, removed or signed-out targets receive a safe explanation and recovery path.
6. Shared preview preserves identity through local-detail or account-state changes.

### Journey 8: Sign-in, merge and account change

1. Signing in explains scope and preserves recoverable local state.
2. Account merge is an explicit decision with clear local/account outcomes.
3. Back, scrim or swipe cannot commit merge or delete.
4. Pending work is shown in the same sheet and does not cover the decision with a second modal.
5. Success refreshes account-scoped groups without erasing unrelated playback.
6. Sign-out states which content remains available locally.
7. Process death during authentication or merge never invents a positive decision.

### Journey 9: Background, interruption and return

1. Playback remains consistent with notification, lock screen and output route.
2. Incoming call or transient focus loss follows one pause/duck policy.
3. Becoming noisy and headset disconnect do not surprise the user with unexpected speaker playback.
4. Returning from background restores the visible route and player without replaying a full-page loader.
5. A completed background task updates its own state without moving the active screen.
6. Expired search or detail data may refresh, but current query context and safe scroll remain.

## Media session, audio focus and platform integration

The app is not the player's only control surface. Mature media apps keep one session across system and external surfaces.

### Session identity

Every platform surface reads the same fields:

| Field | Required truth |
| --- | --- |
| Media ID | Stable content identity from the current session |
| Title and creator | Listener-facing title and channel/show identity |
| Artwork | Canonical cached artwork or stable fallback |
| Play state | Playing, paused, buffering, ended or failed |
| Position and duration | Monotonic player truth, not a UI-only timer |
| Queue and index | Same queue used by in-app Queue |
| Actions | Play, Pause, Next, Previous, seek and supported custom actions |
| Output route | Speaker, wired, Bluetooth, USB, Cast or automotive destination |

The in-app mini player, full player, notification, lock screen, headset controls, Assistant, Cast and automotive adapter must not maintain separate play state.

### Audio focus and interruptions

| Event | Expected product behavior | Required evidence |
| --- | --- | --- |
| Incoming call or navigation prompt | Transient focus loss pauses or ducks according to one configured policy and resumes only when safe | Call/duck simulation and output test |
| Permanent focus loss | Pause and expose the same state in app and system controls | Focus loss fixture |
| Another app starts competing audio | Follow Android focus contract without fighting for playback | Multi-app focus test |
| Headphones disconnected | Pause before continuing on speaker unless a clearly configured alternative exists | Becoming-noisy physical test |
| Bluetooth route changes | Preserve playback unless routing failure requires pause and explanation | Bluetooth route test |
| Assistant or media button command | Execute through the same controller and update all surfaces | Media button test |
| Sleep timer expires | Fade or stop according to one documented behavior and update play state | Timer across background/lock screen |
| Sponsor skip | Seek using the same session and leave Undo available without changing focus or output policy | Skip plus interruption scenario |
| Playback error | Stop or retry according to error class and reflect failure in system controls | Provider failure fixture |

### Media notification and lock screen

1. Show canonical title, creator or source, artwork and current play state.
2. Expose only supported transport actions. Do not show technical controls.
3. Tapping the notification opens the correct content or player without duplicating the session.
4. The notification updates when queue identity or play state changes.
5. Buffering is visible only when it is real and persistent enough to matter.
6. Sponsor skip and Undo are not required to occupy the compact notification unless they are primary platform actions.
7. Notification permission denial must not break background playback; explain only where notification-dependent behavior matters.
8. Media controls remain usable on lock screen and through secure/foreground service policy.

### Cast, automotive and external devices

- Cast availability and connected state appear only when the transport supports the capability.
- Switching output does not reset the queue or playback position.
- When Cast or automotive control is active, in-app controls and external controls stay synchronized.
- Automotive presentation should prioritize Play/Pause, Previous, Next, queue context and safe large targets, with minimal browsing.
- If automotive browsing is not implemented, the app must still fail gracefully rather than expose unsupported controls.
- External media discovery must not bypass sign-in, content availability or source attribution rules.

### Picture-in-picture and video

1. Entering PiP preserves playback and subtitle preference.
2. The PiP surface uses final video aspect ratio and does not show decorative controls.
3. Returning from PiP restores the same player mode and control visibility policy.
4. PiP, full-screen video, audio-only mode and background playback have one explicit transition matrix.
5. Rotation and fold changes do not restart the video or reset the queue.
6. Captions remain readable and are not covered by controls.

## Connectivity, offline and cache experience

### Connectivity states

| State | UI behavior | Data behavior |
| --- | --- | --- |
| Online and healthy | Normal content, no persistent network chrome | Refresh according to freshness and priority |
| Slow network | Keep cached content; show progress only on affected actions | Long timeout and user-cancellable work |
| Metered or roaming | Respect download and prefetch policy | No large automatic prefetch unless allowed |
| Intermittent | Preserve content and retry with bounded backoff | Cancel stale work and retain last good state |
| Offline | Show compact availability status, not a blocking modal | Use cache/downloads and mark uncached regions |
| Captive portal or malformed response | Treat as classified failure, not empty content | Offer Retry and server-trust guidance where relevant |
| Reconnected | Refresh relevant visible regions without resetting route | Do not rotate committed content |

### Feature availability offline

| Feature | Offline behavior |
| --- | --- |
| Cached Home snapshot | Show stale snapshot with availability marker |
| Uncached Home shelf | Show compact unavailable state, not endless skeleton |
| Local search | Fully available |
| Remote search groups | Mark unavailable while preserving local results |
| Cached detail | Available with stale metadata |
| Download playback | Available and identified |
| Streaming-only playback | Disabled with clear explanation and Retry when online |
| Queue | Fully usable for available items; unavailable items remain visible with truth |
| Transcript | Available only when cached or generated locally; otherwise unavailable |
| Follow, save, playlist edit | Optimistic only if durable local queue/sync exists; otherwise explain |
| Share link | Use locally constructible canonical link when possible |
| Account merge or sync | Deferred or explicitly retryable; never pretend complete |

### Download operating model

1. Show the exact item, estimated size when known, network policy and destination scope before a large download.
2. Use durable worker state with queued, preparing, downloading, paused, verifying, complete, failed and cancelled.
3. Complete only after file verification and database commit.
4. Interrupted downloads resume from a validated offset or restart safely.
5. Storage ownership is visible: app cache, downloaded media and temporary files are distinct.
6. Automatic cleanup follows a user-visible storage policy.
7. Deleting a playlist does not silently delete downloaded files unless the confirmation says so.
8. Playback uses the downloaded source when available without a new network request.

### Cache rules

- Cache stale content with last-confirmed time where freshness matters.
- Do not clear a valid cache before its replacement passes validation.
- Cache keys include content identity, image variant or schema version.
- User-visible content and secrets are not stored in an unbounded generic cache.
- Cache eviction cannot remove the active playable item without a clear fallback.
- A cached error page is not equal to cached content.

## Error taxonomy and recovery playbook

Industry-level recovery treats every error by scope. One failed recommendation request cannot become a global modal, and one failed image cannot hide the playable item.

| Error class | Likely UI scope | Primary presentation | Retry or fallback |
| --- | --- | --- | --- |
| Input validation | Field | Inline field error with correction | Clear when valid |
| Authentication expired | Account-scoped route or action | Inline sign-in recovery | Preserve safe local content |
| Authorization denied | Specific action or source | Explain access and next step | No repeated automatic retry |
| Not found or removed | Content item or route | Unavailable state | Related channel or safe back |
| Provider timeout | Search group, shelf or detail enrichment | Inline status and Retry | Use other groups and cached data |
| No network | Affected remote action or region | Compact offline status | Local content continues |
| Playback source failure | Player | Inline error near source and transport | Retry, fallback source when valid |
| Buffering delay | Player | Delayed play-state indicator | No modal |
| Download failure | Download row | Row status plus Retry | Preserve existing file state |
| Storage full | Download or cache action | Specific storage recovery | Offer manage downloads |
| Permission denied | Feature entry | Explain exact permission and Settings action | Feature remains usable if possible |
| Data migration failure | Startup or account route | Persistent safe failure | Do not overwrite existing data |
| Sync conflict | Account or playlist surface | Merge/compare decision | Never choose silently without policy |
| Unknown failure | Affected region | Generic, honest region error | Retry and diagnostic-safe feedback |

Recovery rules:

1. Retry is local to the failed region.
2. Destructive recovery requires confirmation.
3. Error copy names the object and preserves trust.
4. The app does not loop on automatic retry.
5. Back and dismiss never commit a recovery action.
6. Logging records classified cause and scope without content-sensitive payloads.
7. Success after Retry clears only the error state that was retried.

## Accessibility, localization and inclusive operation

Accessibility is not a separate screen state. Every product state must remain operable through touch, screen reader, switch access, keyboard, captions and increased text size.

### Accessibility behavior by surface

| Surface | Required accessible behavior |
| --- | --- |
| App shell | One selected tab, stable reading order, no hidden covered controls, system Back works |
| Media row | One row action, one optional secondary action, two-line title, selected/playing state, object-specific More label |
| Collection card | Artwork label, title, source, metadata and action grouped without duplicate focus stops |
| Mini player | Information region expands player; Play/Pause is one stateful action; progress is described without constant announcements |
| Full player | Collapse, title, creator, timeline, sponsor event and three transport slots expose clear roles and state |
| Queue | Current item announced once, reorder controls explicit, row actions object-specific |
| Transcript | Speaker and timestamp context, active line not announced on every tick, selection actions reachable |
| Skeleton | Child shapes decorative; one loading announcement for the region |
| Snackbar or Undo | Announced without stealing focus repeatedly; corrective action remains reachable |
| Auth and settings | Visible labels, error association, switch/radio semantics, IME and Back behavior |

### Dynamic announcements

- Announce only meaningful state changes: playback started or paused, download completed, sponsor skipped, save failed, sign-in expired.
- Do not announce progress ticks, elapsed time or each skeleton block.
- An active transcript line announces once when selected or moved by explicit user action, not continuously from playback.
- Buffering announces after the visible delayed buffering state, not at selection.
- Error and success announcements identify the object and outcome.
- A live announcement cannot queue behind routine decorative feedback.

### Large text and focus

1. Test every screen at 100%, 150% and 200% font.
2. A media row grows in height or changes action layout before text is clipped.
3. Titles use line limits plus ellipsis, never automatic font shrink.
4. Fixed-format controls preserve their target size while labels reflow.
5. Sheet footer actions remain reachable with the keyboard and large text.
6. Focus order follows title, metadata, primary action, secondary action and next item unless the visual layout intentionally groups differently.
7. Closing a menu or sheet restores focus to the exact trigger.
8. Hidden, covered or offscreen content is removed from the active focus tree.

### Media accessibility

- Play/Pause, Next, Previous and seek have platform and in-app semantics.
- Headset and media button controls expose the same state as the app.
- Video supports captions, readable subtitle placement and a non-video transcript or audio path where available.
- Transcript availability distinguishes verified captions, generated text and unavailable text.
- Sponsor skip has an accessible event and Undo.
- Sleep timer, playback speed and output route expose current values in text.
- Haptics are optional, never required to understand state and off by default for decorative actions.

### Localization and internationalization

1. All user-facing strings move to resources.
2. Use auto-mirrored navigation and playback icons where direction changes in RTL.
3. Artwork text, badges and numeric labels are not baked into images unless localized variants exist.
4. Dates, times, durations, counts and plurals use locale-aware formatters.
5. Numeric time remains stable with locale-specific digits where supported.
6. Test pseudo-localization with 30-50% text expansion and a right-to-left pseudo-locale.
7. Source names, channel handles and mixed scripts can wrap without corrupting punctuation or ordering.
8. Do not concatenate translated sentence fragments. Use complete formatted resources.
9. Button and metadata layouts tolerate longer German, Hindi and RTL labels.
10. Shared links keep canonical semantics independent of device locale.

### Inclusive input and device behavior

- Touch, hardware keyboard, D-pad/remote, switch access and screen reader paths are tested where the app supports the device type.
- Focus indicators remain visible for keyboard and non-touch input.
- Hover is never required.
- Long press may duplicate a visible action but cannot be the only management path.
- Swipe or drag actions have a visible alternative.
- Color is never the only indication of error, selection, playback or download state.
- Minimum contrast is 4.5:1 for normal text and 3:1 for large text, UI boundaries and focus indicators.

## Personalization, privacy and user control

Recommendations are an operating system, not a surprise list mutation.

### Personalization pipeline

```text
Explicit user action + followed channels + listening history + saved topics + editorial inputs
-> candidate generation
-> eligibility and safety filters
-> ranking and diversity
-> committed snapshot with stable slots
-> impression and feedback
-> future candidate adjustment
```

Rules:

1. Candidate work occurs off the main thread and is bounded.
2. The active Home snapshot remains stable until an intentional refresh commit.
3. Each recommendation slot can carry a listener-facing reason and source.
4. Followed-channel and related-channel content are distinguished from generic similarity.
5. Diversity prevents one provider or one show from filling every discovery slot.
6. Hide, dismiss and unfollow have distinct meanings and effects.
7. Explicit playback, completion and skip signals are not interpreted equally.
8. A transient failed image or skeleton never becomes a negative preference signal.
9. Recommendation changes are account-scoped and reversible where the product offers reset controls.
10. Internal scores, source tiers and model names do not leak into ordinary UI.

### Privacy boundaries

- Search text, transcript content, listening position and account identifiers are sensitive.
- Analytics should record classified events, source categories and timing, not unrestricted content payloads.
- Share preparation must not include hidden metadata the user did not intend to expose.
- Screen capture, notifications, lock screen and PiP use the actual content privacy policy.
- Signed-out local state and signed-in cloud state are clearly separated.
- Cache and diagnostics expose a user-safe cleanup path without revealing internal paths or secrets.
- An account switch cannot visually reuse the prior account's personalized content while new data loads.

### User controls

Where the corresponding account system exists, the user should be able to:

1. See why a content group is recommended.
2. Hide one recommendation without losing the source channel.
3. Follow, unfollow and manage notification intent.
4. Reset personalized discovery or clear listening history.
5. Manage downloads and cache storage.
6. Choose network behavior for prefetch and downloads.
7. Control appearance, motion and text preferences in addition to system defaults.
8. Sign out without ambiguity about local availability.

## Experimentation, telemetry and safe change

Senior product teams test change without making the app feel unstable.

### Feature and experiment rules

1. Experiments use stable assignment scoped to the relevant account or install.
2. A visual experiment cannot bypass the component contract, accessibility or skeleton timing gates.
3. Ranking experiments cannot reorder the visible committed Home snapshot while the user is reading.
4. Player startup, sign-in, merge, destructive actions, downloads and media focus are not casual UI experiments.
5. Every experiment has one primary metric, guardrail metrics, stop conditions and rollback ownership.
6. A kill switch returns behavior to the safe default without requiring a new release.
7. An experiment cannot create a different meaning for Play, Save, Follow or More across variants.
8. Experiment exposure is recorded when the treatment is actually rendered, not when a user merely launches the app.
9. State restoration works for both control and treatment.
10. Experiments end; temporary flags do not become permanent architecture.

### Event contract

| Event family | Minimum useful fields | Privacy boundary |
| --- | --- | --- |
| App lifecycle | Build, API, cold/warm start, elapsed phase, outcome | No content payload |
| Screen and route | Stable route ID, source surface, restore or deep-link entry | No raw query in unrestricted logs |
| Playback | Content category, source type, prepare phase, first-audible time, state | Stable internal IDs only where policy allows |
| Search | Query length category, local/remote phase, result count, selected group | Avoid raw query in general analytics |
| Recommendation | Surface, source category, reason category, impression eligibility, action | No raw transcript or sensitivity data |
| Save, follow and queue | Object category, action result, failure class | No unnecessary personal content |
| Download | State transition, size band, network class, failure class | No file path or private URL |
| Error | Scope, classified cause, retry outcome, affected surface | Strip content and secrets |
| Accessibility | Supported feature usage and failure category where consented | Do not infer personal traits |

### Operating metrics

- Primary metric and guardrails are defined before launch.
- Latency, crash, ANR, jank, playback failure and recovery metrics are segmented by device class and network class.
- Skeleton exposure rate and duration reveal whether content truly loads slowly.
- Search zero-result rate is separated from remote failure.
- Recommendation hide and dismissal behavior is reviewed with completion and retention.
- State restoration failures are observable without storing user content.
- Experiments that worsen a P0 or P1 trust path stop before statistical debate.

### Rollout sequence

1. Internal build with state and performance fixtures.
2. Dogfood on representative devices and real accounts.
3. Small canary with full rollback ready.
4. Expanded rollout only when crash, ANR, playback and latency guardrails hold.
5. Post-release review compares the expected benefit with measured user cost.
6. Remove obsolete flags after the decision is durable.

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
- *(Implemented in Part 1: rewind, quick bookmark, and haptic feedback removed from the mini player; buffering delay, removal of the swipeable queue carousel and edge-to-edge 2 dp progress bar remain for Part 2.)*
- Remove the swipeable `HorizontalPager` queue carousel from the mini player. One current object is enough; queue browsing is a full-player surface.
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

Use the interaction budgets in this part and the release budgets in Part 3:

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

No source file is changed by this plan. The implementation should be separated into visual-system, card, navigation, player and test commits so each change can be rolled back independently.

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
- [ ] Cached playback meets the programme P50 and P95 budgets.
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
| Startup and app shell | `MainActivity.kt`, `OshoStreamApp.kt`, `MainViewModel.kt` | Separate shell readiness from auth, cache and recommendation readiness. Render the bottom bar, safe insets and cached mini player identity before remote enrichment; add `SavedStateHandle`/process-death restoration and single typed overlay Back arbitration. | Shell visible budget, no blank frame, no duplicate startup loader |
| Authentication | `AuthScreens.kt:107-732` | Add field-level validation/pending states, preserve entered values across process death (`rememberSaveable`), respect `reducedMotion`, and move server setup under `Advanced`. (`MergeLocalDataSheet` dismiss/replace safety is already implemented; keep pending progress inside the sheet until verified.) | Process-death, rotation, back, error and 200% font tests |
| Account merge and profile | `AuthScreens.kt:1024-1108`, `MainViewModel.kt:583-632` | Keep pending progress inside `MergeLocalDataSheet` during verification/sync so the decision sheet never closes optimistically before completion. (Dismiss/Cancel/two-step Replace confirmation are already implemented.) | Merge commits only after explicit positive action |
| Onboarding | `OnboardingScreen.kt:80-440` | Add `BackHandler`/Back control, break topics out of fixed `64.dp` chunked-2-column tiles for 200% font safety, and use shared `CadencePrimaryButton`/48 dp Skip actions. | First-run completion, Back, reduced motion and large text |
| Home | `HomeScreen.kt`, `MainViewModel.kt`, `RecommendationEngine.kt` | Replace `HomeLoadingSkeleton` with final-shape `CadenceSkeleton*` primitives + 180 ms delay, stop multi-partial snapshot spam (`computeHomeRecommendations`) and 2-minute disk-cache rotation, and preserve cached slots during manual refresh. | First-frame geometry, zero reorder on refresh, warm-cache no skeleton |
| Search idle | `SearchScreen.kt:373-1727` | Keep recent, pinned and browse categories in stable slots; move recent sorting out of composition; upgrade sub-48 dp clear/remove buttons; replace `chunked(2)` browse columns. | Search field and idle content usable within one frame |
| Search typing and results | `SearchScreen.kt:308-730`, `MainViewModel.kt:1509-2146` | Do not eagerly set `isSearching = true` before debounce or wipe idle/local results into a full-page `"skeleton"` mode; remove `AnimatedContent` slide/scale/fade across the results page; publish per-source progress cleanly. | Local under 100 ms P50, no full-page mode flash |
| Search quote results | `SearchScreen.kt:2156-2233`, `TranscriptRepository.kt`, `OshoDao.kt` | Distinguish official captions, synced transcripts and generated description notes with visible origin provenance (`TranscriptSource`); index verified transcript lines cleanly. | Verified-only result fixtures and FTS budget |
| Library overview | `LibraryScreen.kt` | Replace tab/mode `AnimatedContent` slide/scale/fade with reduced-motion-safe crossfade, add delayed group skeletons, and ensure every saved channel/collection exposes a 48 dp `CadenceOverflowButton`. | Stable tab selection and stale groups remain visible |
| Library playlists | `LibraryScreen.kt:2970-3690` | Unified 56 dp rows, 2-line titles, adaptive columns, and visible 48 dp `CadenceOverflowButton` (implemented in Part 1); migrate `chunked(columns)` row helpers inside `UnifiedCollectionGrid` to native grid layout and move Insights sorting off composition. | 320 dp width, 200% font and long playlist title |
| Library channels | `LibraryScreen.kt:1163-1190`, shared channel cards | Replace long-press-only `savedChannelMode == "series"` management with visible 48 dp `CadenceOverflowButton`; keep `Follow` fixed width (`CadenceFollowButton`). | Follow state survives refresh and process recreation |
| Library downloads | `LibraryScreen.kt:1326-1420`, `DownloadHelper.kt`, `DownloadWorker.kt` | Add granular durable download states (`QUEUED`, `PREPARING`, `DOWNLOADING`, `PAUSED`, `VERIFYING`, `COMPLETE`, `FAILED` with Retry), remove `.animateContentSize` on download group cards, and avoid row reordering on progress ticks. | No layout shift during progress, file-size truth |
| Library bookmarks, history and progress | `LibraryScreen.kt` media tabs | Keep `OshoUnifiedMediaRow` geometry stable, move in-composition list transforms off main composition, and keep Undo timing isolated from generic confirmations. | Resume position correctness and undo timing |
| Series and channel detail | `SeriesDetailScreen.kt` | Replace `OshoSeriesHeroSkeleton`/`OshoTrackRowSkeletonList` with final-shape `CadenceSkeletonHero`/`CadenceSkeletonMediaRow`, add explicit empty state distinguishing no releases vs sync error, remove whole-list swipe spring, and show About cleanly without fabricated copy. | Full and partial metadata fixtures, large text title |
| Playlist detail | `PlaylistDetailScreen.kt` | Replace `playlist ?: return` blank state with `CadenceSkeletonHero(PLAYLIST)` or missing-playlist fallback, remove hero scroll `artScale`/`artAlpha`, and move track filtering/sorting off the main composable body. | Direct deep link, cached route, invalid playlist |
| Mix detail | `MixDetailScreen.kt` | Replace generic `OshoTrackRowSkeletonList` with channel-attributed mix skeletons + Retry on empty failure, and remove hero scroll `artScale`/`artAlpha`. | Partial-source and zero-track states |
| Channel About | `SeriesDetailScreen.kt`, `MiniPlayerAndSheet.kt` | Reserve clean metadata slots instead of dropping About silently on partial data or fabricating marketing descriptions; remove haptic on Follow pill. | Incomplete metadata and external-link tests |
| Mini player | `MiniPlayerAndSheet.kt:387-859` | Part 1 removed Rewind, long-press Bookmark, chevron, and haptics; remaining work: remove `HorizontalPager` queue carousel and pull-down gesture, make progress bar 2 dp edge-to-edge, and delay buffering spinner past 250 ms. | Cached player appears without skeleton or layout jump |
| Full audio player | `MiniPlayerAndSheet.kt` | Part 1 removed radial glow, inline Follow/Bookmark, quick-speed strip, and 5-key transport; remaining work: change mode `AnimatedContent` to 140 ms crossfade-only, remove `animateContentSize` on stage/About card, and delay buffering spinner past 250 ms. | First audible path, open/close jank, queue-title wrapping |
| Focus mode | `MiniPlayerAndSheet.kt:4975-5477` | Respect `LocalReducedMotion.current`, pause infinite breathe/AGSL shader motion when paused or reduced-motion active, remove spin/bounce/haptics, and enforce a 48 dp Exit target. | Reduced motion and OLED/low-end frame test |
| Video and PiP | `VideoPlayerSurface.kt`, `MainActivity.kt`, `PlayerController.kt` | Upgrade 34 dp portrait/landscape buttons to 48 dp, keep readable captions visible in PiP when enabled, keep background/foreground video state synced cleanly, and hide unsupported PiP entries when paused/disabled. | Rotation, PiP, captions, background playback |
| Queue and history | `MiniPlayerAndSheet.kt:3951-4753` | Allow 2-line titles, upgrade 28-32 dp buttons/drag handles to 48 dp targets, show drag handles only in explicit Edit mode, organize Up Next / History / Suggestions cleanly, and replace recommendation spinner with row skeletons. | Queue reorder, History toggle, long-title and empty queue tests |
| Transcript | `SyncedTranscriptView.kt`, `TranscriptRepository.kt` | Disclose verified captions vs generated fallback vs unavailable state, replace loading spinner with `CadenceSkeletonTranscriptLines`, and upgrade 30 dp row icons to 48 dp. | Cached load, unavailable state, line calibration, TalkBack |
| Audio settings, speed, sleep, loop, bookmark | `MiniPlayerAndSheet.kt` | Keep common presets first (`Off` / `Voice` / `Headphones`) and move technical telemetry/DSP controls under a collapsed `Advanced` section inside Audio settings. | Only supported controls render, one sheet at a time |
| Playlist picker and add tracks | `PlaylistAddTracksSheet.kt`, `OshoDesignKit.kt:1894-1990` | Replace centered spinner with `CadenceSkeletonMediaRow` skeletons, anchor footer/Done above IME cleanly in the fixed sheet `footer` slot, and keep multi-select state clear. | Multi-select, IME, keyboard, empty and retry |
| Share and shared-playlist preview | `OshoShareSheet.kt`, `ShareLinkBuilder.kt`, `SharedPlaylistRepository.kt`, `MainViewModel.kt` | Keep Share card geometry fixed during link prep (no spinner replacing the preview box), strip user personal `displayName` / raw URL metadata by default, and default timestamps off unless toggled. | Short link, offline link, browser preview and cancel |
| App settings and profile | `LibraryScreen.kt:2523-2798`, `MainActivity.kt` | Unify single `OshoAppSettingsSheet`, group sections clearly (`Playback`, `Audio & Video`, `Downloads & Storage`, `Feed & Discovery`, `Advanced` with cache internals, backup/restore, and Cloud backend config), and add Reset defaults. | Persistence, defaults, reset and account-scoped settings |
| Widget, Resume tile and external links | `OshoWidgetProvider.kt`, `ResumeTileService.kt`, `MainActivity.kt` | Respect signed-out state, disable/hide dead empty-state transport controls in Widget, fix `sourceType` resolution and DB cold-start fallback in `ResumeTileService`, and keep external deep links from bypassing Auth/Onboarding. | Cold entry, signed-out entry and missing-content fallback |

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

The sequence expands the delivery plan in Part 3. It is ordered so that UI components do not have to be built twice.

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

The app still has generic loading blocks and spinner states that do not match final geometry:

- `rememberOshoShimmerBrush()` (`OshoDesignKit.kt:260-265`) was updated to return a static `SolidColor(CadenceTheme.colors.skeletonSurface)`, **however**, `CadenceSkeleton*` final-shape primitives do not exist yet and several infinite transitions remain in `AnimatedEqualizerBars` (`OshoDesignKit.kt:557-605`) and `FocusModeOverlay` (`MiniPlayerAndSheet.kt:5000, 5091`).
- `OshoTrackRowSkeletonList` (`OshoDesignKit.kt:356-403`) draws a generic 48 dp square, title bar and metadata bar. It does not reserve the final 48 dp More/action column, progress line, two-line title height or 16:9 video aspect ratio.
- `OshoSeriesHeroSkeleton` (`OshoDesignKit.kt:406-439`) draws a centered 196 dp square and generic rows rather than Series, Channel, Playlist or Mix hero layouts.
- `HomeLoadingSkeleton()` (`HomeScreen.kt:3812-3852`) draws abstract tiles and boxes with no 180 ms delay and no final-shape correspondence to QuickJump tiles, spotlights or shelves.
- `SearchScreen.kt:308, 725-730` switches the whole result mode to `"skeleton"` while `isSearching && results.isEmpty()`.
- `MixDetailScreen.kt:279-281` uses generic `OshoTrackRowSkeletonList` rows without channel attribution slots.
- `PlaylistDetailScreen.kt:159` returns blank (`playlist ?: return`) instead of drawing a playlist-specific loading or unavailable state.
- Library has no screen/group skeleton for initial uncached groups.
- `PlaylistAddTracksSheet.kt:172-185`, `MiniPlayerAndSheet.kt` queue recommendations (`:4537-4557`), `SyncedTranscriptView.kt:165-172` and `OshoShareSheet.kt:222-241` still use centered spinners instead of row skeletons or fixed link-slot feedback.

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

1. Migrate remaining `OshoTrackRowSkeletonList`, `OshoSeriesHeroSkeleton`, and `HomeLoadingSkeleton` callers to static final-shape `CadenceSkeleton*` primitives with the 180 ms delay guard (retiring legacy generic helpers once replaced).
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

The current code still contains competing motion owners that should be unified:

- `Theme.kt` (`OshoMotion`) and `CadenceMotion.kt` define navigation, sheet and player timings, while some legacy overlays still pick ad-hoc 80-700 ms values or `rememberInfiniteTransition` loops (`AnimatedEqualizerBars`, `FocusModeOverlay`).
- `CadenceScaffoldSheet` / `OshoBottomSheet` already removed sheet-wide `animateContentSize`, while `MiniPlayerAndSheet.kt` still applies `animateContentSize` on the stage `BoxWithConstraints` (`:2483, 2488`) and About card `Surface` (`:2671`), and `LibraryScreen.kt:1416` applies it to download group cards.
- `PlaylistDetailScreen.kt:233-253` and `MixDetailScreen.kt:181-196` scale and fade hero artwork on scroll while the page also owns route and list motion.
- `SearchScreen.kt:714-723` combines full-mode slide (`slideInVertically`), `scaleIn(0.99f)` and `fadeIn`.
- `LibraryScreen.kt:691-710` combines horizontal `slideInHorizontally`, `fadeIn` and `scaleIn(0.97f)` during tab and mode changes without checking `LocalReducedMotion.current`.
- `MiniPlayerAndSheet.kt:1342-1350` combines `fadeIn` and `scaleIn(0.96f)` across player mode changes instead of a 140 ms crossfade.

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

- Large files combine state, data, layout and animation (`MiniPlayerAndSheet.kt`, `MainViewModel.kt`, `HomeScreen.kt`), increasing recomposition blast radius across unrelated regions.
- Home can publish multiple partial recommendation states during one load (`MainViewModel.loadHome` -> `RecommendationEngine.computeHomeRecommendations`) and rotate cached shelves via `reRankCachedSnapshot` after 2 minutes.
- Search switches the entire result mode (`SearchScreen.kt:308, 714-723`) and animates the result surface while remote sources load.
- Several screens still run `.filter`, `.sortedByDescending`, `.distinctBy` or `.chunked(2)` during composition (`HomeScreen.kt`, `SearchScreen.kt`, `MainActivity.PlaylistDetailRoute`, `LibraryScreen` Insights/saved series) instead of prepared immutable snapshots.
- Remaining `animateContentSize` calls in `MiniPlayerAndSheet.kt` (`:2483, 2488, 2671`) and `LibraryScreen.kt` (`:1416`) plus infinite transitions in `AnimatedEqualizerBars` and `FocusModeOverlay` should be removed or gated behind `LocalReducedMotion`.
- Image presentation requests can still overlap between shelves, detail heroes, player artwork and share previews without a single prefetch priority coordinator.
- `PlayerController.playEpisode` still sets `isBuffering = true` eagerly at selection (`:1377`) and runs `refreshRecommendedQueue()`, `persistQueueSnapshot()`, `resolveEpisodeMedia(..., fetchProgress = true)` (with synchronous `decodeWaveformCsv`), and `applyVideoModeCommandSync` before `mc.setMediaItem`/`mc.prepare`/`mc.play()`.
- Device jank and first-audible latency are not currently measured by a Macrobenchmark module, which remains a verification gap rather than a proven device failure.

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

The complete fast-start specification appears in Part 3. From a runtime perspective:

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

These budgets complement the release budgets in Part 3. Measure at least 30 iterations on a supported low-end device and a current mid-range device.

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
- Confirm `animateContentSize` is absent from the screen and sheet containers listed in this part.
- Confirm no repeated `remember` creates a new animation clock for each skeleton block.
- Confirm no hidden list is subscribed to high-frequency state.
- Run Compose compiler reports to detect unstable parameters introduced by the refactor.

### Trace and observability additions

Extend the performance trace list in Part 3 with:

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

*(Remaining card/row violations still active after Part 1:)*
- `OshoListBMixedRow` (`OshoDesignKit.kt:2322`) title `maxLines = 1` instead of `2`, and trailing play button + `OshoSquirclePlayButton` + `OshoSegmentedPillSwitch` still triggering tap haptics.
- `ObsidianMixCoverTile` and `CadenceEpisodeSpotlightCard` (`maxLines = 2` metadata instead of `1`).
- `LibraryScreen` saved channels (`savedChannelMode == "series"`) using long-press-only context menus without `CadenceOverflowButton`, and `UnifiedCollectionGrid` using `chunked(columns)`.
- Multiple badge types or unguarded decorative animations (`AnimatedEqualizerBars` ignoring `LocalReducedMotion`).
- An action slot rendered when there is no action (`PlaylistAddTracksSheet`, Search small buttons, Queue `28.dp`–`32.dp` buttons).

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
- P50/P95 budgets in this part and Part 3 are instrumented and recorded.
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

### Gate 11: App-wide continuity and lifecycle

Continuity is a product contract, not a best-effort cache effect. The app must preserve the user's place and intent across configuration changes, backgrounding, process death, updates, account changes and external entry points.

Required rules:

1. Mini player, full player, notification, lock screen and system media controls derive from one canonical playback state. No surface maintains a second source of truth for title, artwork, play state, speed, queue position or sleep timer.
2. Route, selected tab, scroll anchor, active filter, search query, sheet identity, player surface, queue position, playback speed, transcript position and download intent are restorable when they still represent current valid intent.
3. Destructive or irreversible work is not restored and committed merely because the app process died. Merge, delete, purchase, download removal and account replacement require current visible intent or a recoverable confirmation.
4. A fresh launch, a configuration change, a return from background and a process restore are tested as separate scenarios with different expected behavior.
5. Session expiry preserves locally playable content and explains which actions need sign-in. It does not silently erase the listening surface.
6. A second task, notification, widget, headset, Assistant, Cast, deep link or shared link enters through the same route and overlay arbitration rules as an in-app action.
7. Rapidly repeated external intents are idempotent. Opening the same talk twice must not create duplicate players, sheets or queue entries.
8. Background refresh may update an offscreen source, but it must not replace or reorder the currently visible committed Home or Library snapshot without an explicit refresh state.
9. Account switch clears or scopes prior-account personal content, download entitlements, recommendation reasons, notifications and visible identity before the new account is presented.
10. Migration and restore failures produce a safe local state with diagnostics. They do not fall through to an empty screen that looks like lost data.

Required lifecycle matrix:

| Event | Required outcome |
| --- | --- |
| Rotation or window resize | Visual state, scroll anchor and playback remain stable |
| Background and return | Current content and audio control remain valid; stale regions refresh locally |
| Process death while browsing | Restore route only when it is safe and still meaningful |
| Process death during a destructive sheet | Reopen in a non-committed review state or return safely |
| Process death while playing | Restore playable identity and position according to policy, never a ghost item |
| App update | Cache and database migration completes before dependent UI claims readiness |
| Sign-out | Local content follows explicit policy; prior-account identity disappears |
| Account switch | Visible personalization and media-session metadata update atomically |
| Deep link to missing content | Stable unavailable state with a useful fallback path |
| Revoked permission or entitlement | Previously visible invalid action is removed and explained |

The gate fails if any user-visible state can disagree across app, notification, lock screen, widget or external media surface.

### Gate 12: Media session and platform integration

Playback must behave correctly when the user leaves the app. A screen-level implementation that only works while the full player is visible does not satisfy this gate.

Required rules:

1. Exactly one media session owns playback identity, queue metadata, transport commands, playback position, speed, artwork and supported custom actions.
2. Play, pause, skip, seek, speed, queue and stop commands are idempotent from touch, notification, lock screen, Bluetooth, headset, Assistant, Cast, automotive and hardware controls.
3. Audio focus loss, a phone call, alarm, another media app, headset disconnect, Bluetooth loss and becoming-noisy each follow an explicit pause, duck or stop policy.
4. A headset or Bluetooth disconnect never causes unexpected speaker playback. Resume after reconnection requires policy and, where appropriate, fresh user intent.
5. Resume-after-interruption is allowed only for transient loss where the platform and user settings permit it. Permanent audio focus loss remains paused until the user acts.
6. System controls expose only actions implemented across the current route, media type and device. Unsupported Cast, automotive, video or speed controls are absent, not shown as dead controls with generic errors.
7. Lock-screen and notification title, creator, artwork, progress, duration and live state remain consistent through player mode changes and queue transitions.
8. Media button and Assistant commands receive an immediate acknowledged state; unsupported natural-language actions receive a concise explanation through the supported platform channel.
9. Video PiP, background audio, screen-off playback and Cast transition have defined state, controls and restoration behavior. Audio never continues invisibly after a video surface claims exclusive playback.
10. Cast or external-device connection failure preserves local playback and explains the failed route. It does not strand the user in a remote-only shell.
11. Sleep timer, speed, skip interval, queue mutation and sponsor-skip behavior remain correct outside the app.
12. Session teardown removes stale notification and lock-screen state without stopping unrelated valid playback.

Required platform script:

- Start playback, background the app and control it from notification, lock screen and Bluetooth.
- Trigger an incoming call and verify pause, ducking and resume policy.
- Disconnect a headset while playing and verify the output route.
- Reconnect and verify that automatic resume does not violate intent.
- Seek and skip while the app process is in the background.
- Enter video and PiP, then return to audio without duplicate sessions.
- Open a deep link while media is active and verify one visible player state.
- Start Cast or an external route, fail it and verify local recovery.
- Verify that unsupported device controls are not advertised.

### Gate 13: Trust, personalization and privacy

The app must recommend, disclose, retain and delete information in a way the user can understand and trust. A relevant result is not acceptable if its explanation or privacy boundary is misleading.

Required rules:

1. Every recommendation reason maps to a real signal used for that user at that moment. The app does not invent social proof, rank labels or channel affinity.
2. Sponsored, promotional and editorial modules are visually and semantically distinguishable without competing with the primary listening action.
3. Sponsor skip is a state change attached to the current event rail. It never reorders shelves, moves transport controls, opens a modal or interrupts unrelated app behavior.
4. Recommendation ranking is bounded by explicit candidate sources, negative signals, diversity rules and safety or availability constraints. Offline fallback preserves a useful stable order.
5. Search history, query text, transcript position, listening history and personal identifiers are classified before analytics collection. Unrestricted free-form search or transcript content is release-blocked.
6. Consent, analytics preference, personalization preference and notification preference have observable effects and persist per account where required.
7. Account switch removes prior-account recommendation reasons, visible personal state and personalized notifications before the new account can act.
8. Delete, clear history, reset recommendations and disable personalization expose exact scope, progress and durable completion.
9. Transcripts identify verified, generated, user-provided and unavailable origin where that distinction affects trust. Transcript excerpts in search preserve the same disclosure.
10. Sensitive attributes are not inferred or presented as recommendation reasons unless explicitly provided and permitted by product policy.
11. Network provider errors do not leak internal endpoints, tokens, raw payloads or personal search terms into user-visible errors or diagnostics shared by default.
12. A user can understand why content appeared and reach a control that changes the relevant source or preference.

### Gate 14: Content design and localization

All user-visible text is product behavior. It must remain truthful, concise, translatable and usable at large text sizes and in right-to-left layouts.

Required rules:

1. Strings use resource files with named placeholders. Do not concatenate sentence fragments, plurals or dates in UI code.
2. Terminology is consistent for talk, series, channel, episode, playlist, queue, download, follow and save. One object does not receive several unrelated names.
3. Empty, loading, offline, permission, provider and destructive states name what happened and what the user can do next. Generic `Something went wrong` text is not a complete error state.
4. Error copy distinguishes retryable network failure, unavailable content, sign-in requirement, provider limitation, storage pressure and terminal deletion.
5. Counts, durations, relative dates and playback speed use locale-aware, testable formatting. Numeric and time labels retain stable width where progress updates.
6. Share previews, deep-link fallbacks, notification summaries and truncated metadata contain meaningful localized content rather than internal IDs or raw URLs.
7. Right-to-left layouts mirror navigation and directional controls while preserving media meaning, numeric timelines, artwork and channel identity.
8. Mixed-direction titles, creator names and Latin/non-Latin punctuation remain readable without moving action positions.
9. At 200% font, text wraps or reflows without clipping, overlap, hidden primary actions or an auto-shrunk equivalent of unreadable text.
10. Localized screenshots cover long German-style compounds, short East Asian labels, plural-sensitive strings and right-to-left navigation.
11. Destructive buttons use specific verbs and object names. `Yes`, `OK` or an unlabeled icon alone is not acceptable for a high-consequence action.
12. Accessibility labels, content descriptions and announcements use the same terminology as visible text.

### Gate 15: Experimentation and operating safety

Experiments are production behavior. They must not create state loss, accessibility regressions, privacy violations or unpredictable visual identity.

Required rules:

1. Assignment is stable by the approved subject, experiment and version. Route order, request completion, device clock and random recomposition are not assignment inputs.
2. Every experiment declares eligibility, audience, exposure event, primary metric, guardrails, owner, start date, end date and kill switch.
3. Experiments cannot bypass account-merge safety, deletion semantics, permissions, entitlement checks, state restoration, accessibility or media-focus policy.
4. A visual experiment cannot create a second component system or permanently fork card, player, navigation or modal anatomy without design-system ownership.
5. Exposure is emitted only after the variant is actually rendered in a valid context. Failed, hidden and inaccessible variants do not count as exposure.
6. Event names, property types and required context are versioned. Free-form search, transcript and personal content stay out of unrestricted analytics.
7. Flag fetch failure has a deterministic safe default. Flags cached from another account are not applied to the current account unless explicitly safe.
8. Kill switches disable the new behavior and restore the last proven state without clearing user data or interrupting valid playback.
9. A rollout has internal, staging, beta, small-percentage and broad-release stages with measured crash, ANR, startup, jank, playback failure, accessibility and conversion guardrails.
10. Rollback ownership and maximum decision time are named before exposure starts.
11. Experiment-driven layout changes still pass skeleton, 200% font, RTL, reduced-motion, visual-regression and predictive-Back checks.
12. An experiment that changes recommendation ordering must preserve stable committed visible content and must not mutate shelves in the background.

### Gate 16: Design-system adoption

A design system is complete only when production surfaces use it under governance. Token files and a component gallery alone are not adoption.

Required rules:

1. Every primary surface uses stable shared scaffold, typography, artwork, action, feedback and modal components or a documented component variant.
2. No migrated surface owns a local font-size, spacing, color, radius or duration scale.
3. Card, media row, collection header, mini player, full-player shell, action menu, button, chip, segment, sheet and feedback components expose explicit normal, pressed, focused, selected, loading, empty, error, disabled and unavailable states where relevant.
4. Trailing-action and primary-action geometry is stable when labels, images, counts or player state change.
5. Component tests include real long titles, 200% font, RTL, reduced motion, TalkBack semantics and representative missing artwork.
6. Deprecated aliases have a replacement, migration list, owner and removal date. Two permanent component systems are release-blocked.
7. Raw token values in production UI fail lint after the agreed migration window.
8. A new one-off variant requires a documented user problem, design and accessibility review, and a lifecycle state of Candidate or Experimental.
9. Design-system adoption is measured by surface coverage, raw-token exceptions, deprecated component usage and visual-regression stability.
10. Component changes ship with an adoption note, migration impact and screenshot or interaction evidence.
11. Shared components do not own route data, network state or business logic. They render typed models and expose scoped callbacks.
12. A surface is not considered migrated if its loading, failure, large-text or modal behavior still comes from an unmanaged local implementation.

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
- In-app, notification, lock-screen or widget media state disagreeing about identity or transport.
- Unexpected speaker playback after a headset or Bluetooth disconnect.
- Destructive state restored or committed without current visible user intent.
- Background recommendations replacing or reordering the currently visible Home snapshot.
- Prior-account personalization, notifications or recommendation reasons remaining after account switch.
- Search queries, transcript content or other personal text entering unrestricted analytics.
- Unsupported Cast, automotive, audio or platform controls shown as dead controls.
- Localized or 200% text overlapping, clipping or displacing primary actions.
- Experiments bypassing accessibility, account safety, state restoration or media-focus rules.
- A design-system claim while primary surfaces still use competing local component systems.

### Industry-ready completion statement

The app is complete when every row in the module matrix meets Gates 1-16, every skeleton matches its loaded geometry, every surface has one motion owner, every primary flow meets its latency budget, and warm-cache use is visibly faster and calmer than the current experience.

The same completion claim requires lifecycle restoration with current intent, one correct media session across app and system surfaces, safe audio-focus and output-route behavior, truthful recommendation and sponsor disclosure, privacy-bounded telemetry, localized and large-text-safe content, guarded experiments and demonstrated design-system adoption. Passing screenshots without that evidence is not completion.

The intended result is not a busier premium interface. It is a quiet, fast, predictable listening app where every control, cover, transition, recommendation and platform handoff has a clear reason to exist.

