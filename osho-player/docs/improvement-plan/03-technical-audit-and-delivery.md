# Part 3: Technical audit and delivery

**Document:** 3 of 3

**Status:** Source-verified technical audit and implementation record (updated after Part 1, Part 2, and Part 3 delivery passes).

**Purpose:** Preserve the finding ledger and define the data, player, architecture, performance, implementation and release contracts required to deliver the product plan.

**Primary readers:** Tech lead, data and player engineers, QA, release owner and anyone validating source evidence or priority.

**Canonical ownership:** This part owns finding severity and evidence, feature-specific technical behavior, architecture, performance budgets, implementation order, test evidence and rollout. Part 1 owns visual anatomy. Part 2 owns surface loading, motion, controls and UI gates.

**Companion documents:** [Programme index](00-index.md), [Part 1: Product and UI system](01-product-and-ui-system.md), [Part 2: Surface implementation](02-surface-implementation.md).

**Evidence snapshot:** Source line references belong to the audited code snapshot and must be rechecked after the first structural patch.

## How to use this part

1. Read the evidence scope and root causes before treating any UI symptom as an isolated defect.
2. Use the legacy and additional findings as the audited issue ledger.
3. Read the feature-specific specification for the area being implemented.
4. Follow the delivery plan and file map rather than inventing a new sequence.
5. Close work using the test matrix, metrics, definition of done and release evidence.

## Finding ledger summary

| Priority | Count |
| --- | ---: |
| P0 | 5 |
| P1 | 130 |
| P2 | 161 |
| P3 | 8 |
| **Total** | **304** |

The detailed totals, legacy disposition and additional findings later in this part remain the authoritative record.

## Evidence scope and confidence

| Confidence | Evidence type | Treatment |
| --- | --- | --- |
| High | Direct source control flow, persisted schema, static dimensions and explicit state transitions. | Finding can be implemented from the recorded evidence and linked specifications. |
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
| Home publication | `RecommendationEngine` no longer publishes 9 intermediate partial updates and `loadHome` no longer rotates cached shelves every 2 minutes; `refreshHome` no longer penalizes visible items or wipes the disk cache prematurely. | Part 2/3 snapshots and atomic cache writes stabilize the feed. |
| Player startup | Optimistic selection, 250 ms delayed buffering (`scheduleDelayedBuffering`), and post-play enrichment/persistence implemented in `PlayerController`. | Buffering flicker on cached/fast starts and pre-play blocking removed. |
| Transcript truth | `TranscriptProvenance`, `TranscriptCacheFts`, bounded LRU cache, and removal of VAD/description fabrication keep synthetic content out of verified transcripts and quote search. | Verified captions, ASR, and unavailable states are clearly separated. |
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
| A01 | P0 | Retire | Fixed in `AuthScreens.kt`: `MergeLocalDataSheet` dismiss paths cancel without committing data and show merge progress while pending. |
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

Share links and Open Graph previews are implemented in `web-share/` (`api/share.js`, `vercel.json`, `.well-known/assetlinks.json`) within this repository; canonical `/c/`, `/t/`, `/p/`, `/q/` migration remains staged alongside legacy `/s/`, `/e/`, `/p/`, `/m/` compatibility.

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

### Continuity and platform

- One canonical playback and queue identity feeds mini player, full player, notification, lock screen, widget and external media controls.
- Rotation, backgrounding, process death, account switch, deep link and app update follow the documented restoration matrix.
- Destructive work is never committed solely by process restoration or sheet dismissal.
- Audio focus, calls, headset disconnect, Bluetooth loss, Assistant, Cast, PiP and hardware media controls follow the platform policy.
- A headset disconnect cannot produce unexpected speaker playback.
- Unsupported platform or device controls are not advertised.

### Trust, privacy and personalization

- Recommendation reasons map to real signals and can be controlled.
- Sponsored content and transcript provenance are disclosed where interpretation depends on them.
- Search, transcript and listening data have an explicit analytics and retention classification.
- Account switch removes prior-account personalization and notification state before the new account acts.
- Clear history, reset recommendations, personalization preference and delete operations report durable completion.
- Experiment exposure and recommendation ranking cannot bypass privacy, safety or entitlement rules.

### Accessibility, localization and experiments

- Gates 6 and 14 pass at compact and regular widths.
- TalkBack, keyboard, switch or hardware input and reduced motion preserve the complete task.
- Long German-style strings, short East Asian labels, plurals, RTL and mixed-direction names are tested with real resources.
- Experiments have stable assignment, eligibility, exposure, guardrails, owner, expiry and a tested kill switch.
- An experiment cannot bypass accessibility, current-intent restoration, media focus or account safety.

### Design-system adoption

- Primary surfaces use the stable shared scaffold, typography, artwork, action, feedback, modal and player contracts.
- Raw production color, font, spacing, radius and duration values fail lint after the migration window.
- Deprecated component aliases have a replacement, owner and removal condition.
- Component fixtures cover real content, missing artwork, 200% font, RTL, reduced motion and error states.
- Two competing permanent component systems are not present.

### Release

- Unit, instrumentation, screenshot, accessibility, localization, lifecycle, platform, experiment and macrobenchmark gates pass.
- No P0 or P1 finding remains unreleased without a written exception.
- Rollback path is tested for each feature flag and migration.
- Device limitations and measured results are recorded against Part 2 Gates 1-16 and the metrics in this part.
- Every release-blocking anti-pattern in Part 2 has been checked against the release candidate and is absent or has an explicit approved exception.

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
11. Prove Gates 1-16, including lifecycle, platform media, privacy, localization, experiments and design-system adoption.

The largest quality gain is not a new visual theme. It is removing uncertainty: one player state, one navigation stack, one committed Home snapshot, one transcript truth and one interaction system. Once those are in place, polish becomes predictable and the app feels fast because it stops doing unrelated work before the user's next intent.

## Verification limitation

The source audit behind this programme is based on source inspection only. No Android emulator, physical device or backend deployment was available. Therefore:

- No cold-start, first-audio, frame-rate or memory number is claimed as current.
- No touch target or overlap is claimed as a rendered measurement, only as a source-derived risk.
- No account operation, cloud merge, share resolution or audio output path was executed.
- `web-share/` provides share Open Graph and `assetlinks.json` backend logic, though live remote staging/production deployment verification remains outside local JVM unit runs.

The next engineering action should be the Phase 0 fixture and benchmark harness, followed by the account-safety fix. The UI redesign should not start until those safety and measurement foundations are in place.

