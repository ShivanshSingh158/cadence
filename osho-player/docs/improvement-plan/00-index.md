# Cadence improvement programme

**Status:** Restructured source-verified plan. No application code is changed.

**Original audit date:** 12 December 2026

**Restructure date:** 13 December 2026

**Source snapshot:** [cadence-complete-app-improvement-plan-v1.md](../archive/cadence-complete-app-improvement-plan-v1.md)

**Verified scope:** 304 findings, including 84 legacy findings and 220 additional findings.

## Decision

The plan is now three documents instead of one 4,920-line file. The split separates product and visual direction, surface and platform behavior, and source evidence and delivery so each reader can work from a stable document without carrying every unrelated detail into review.

| Part | Document | Primary readers | Canonical responsibility |
| --- | --- | --- | --- |
| 1 | [Product and UI system](01-product-and-ui-system.md) | Product, design, Android UI platform | Mature product operating model, information architecture, trust language, theme, typography, components, cards, actions, modals, design-system governance and industry-level acceptance |
| 2 | [Surface implementation](02-surface-implementation.md) | Android feature engineers, media/platform engineers, privacy, accessibility and motion reviewers | State continuity, journeys, platform media behavior, offline and failure behavior, localization, personalization privacy, experiments, surface implementation and Gates 1-16 |
| 3 | [Technical audit and delivery](03-technical-audit-and-delivery.md) | Tech lead, data/player engineers, QA, release owner | Source findings, architecture, feature specifications, performance budgets, implementation sequence and release evidence |

The split is not a reduction in scope. Every useful section from the original report is retained. Front matter, cross-document navigation, mature product operating contracts, platform continuity, trust and privacy rules, design-system governance, ownership rules and the programme sequence below are new.

Parts 1 and 2 intentionally cover behavior that senior consumer audio products treat as part of the product, not as later engineering cleanup: navigation memory, action economy, lifecycle restoration, audio focus, output routing, truthful recommendations, privacy-safe telemetry, localization, experiment rollback, component ownership and release evidence. Part 3 supplies the source findings and implementation proof behind those contracts.

## Reading paths

Do not force every reader through all three documents in order.

| Reader or task | Recommended path |
| --- | --- |
| New product or design reviewer | Part 1 operating model and full visual system, then Part 2 journeys, transitions and Gates 1-16 |
| New Android engineer | This index, Part 3 root causes and delivery plan, Part 1 component contracts, Part 2 screen implementation |
| Product leadership or programme owner | Part 1 executive decision and industry-level acceptance, Part 2 operating journeys and Gates 1-16, Part 3 delivery sequence |
| Engineer implementing Home | Part 3 Home and recommendation specifications, Part 2 module and skeleton matrix, Part 1 card anatomy |
| Engineer implementing player | Part 3 fast-start and player specifications, Part 2 media-session, motion and control rules, Part 1 player visual anatomy |
| Engineer implementing Search | Part 3 search relevance and transcript specifications, Part 2 search skeleton and latency, Part 1 media-row anatomy |
| Engineer implementing Library or detail pages | Part 2 module matrix and skeleton matrix, Part 1 collection components, Part 3 delivery sequence |
| Media or platform integration reviewer | Part 2 app-wide continuity, media-session and platform integration, Part 3 player and architecture contracts |
| Trust, privacy or personalization reviewer | Part 1 content and personalization language, Part 2 trust/privacy and experiment gates, Part 3 recommendation and analytics evidence |
| Design-system reviewer | Part 1 token layers, component lifecycle, API rules and adoption acceptance, Part 2 Gate 16 and visual-regression rules |
| Accessibility or localization reviewer | Part 2 accessibility, localization and Gates 6 and 14, Part 1 large-text and alignment rules, Part 3 test matrix |
| Performance reviewer | Part 2 runtime, loading and latency rules, Part 3 budgets and observability, Part 1 performance-perception acceptance |
| QA or release owner | Part 2 Gates 1-16 and anti-patterns, Part 3 device matrix, delivery plan, definition of done and verification limitation |

## Single source of truth

To prevent the three documents from drifting into conflicting advice, use these ownership rules:

1. **Part 1 owns visual decisions.** If two documents describe the same component appearance, theme token or optical alignment, Part 1 is canonical unless a later section explicitly states otherwise.
2. **Part 2 owns screen behavior.** If two documents describe loading state, skeleton geometry, motion ownership, control visibility or surface-level latency, Part 2 is canonical.
3. **Part 3 owns evidence and engineering contracts.** If two documents describe finding severity, source evidence, data behavior, player fast-start, architecture, delivery order or release evidence, Part 3 is canonical.
4. **The report index owns programme structure.** Phase ownership, document update rules and cross-document navigation live here.
5. **The archived report remains evidence only.** Do not edit the archive. Add future changes to one of the three active parts and keep the finding register in Part 3 current.

Where the existing text says a section is canonical, that designation remains in force. The ownership rules above resolve cases that cross document boundaries.

## Finding ledger

The split preserves the original finding ledger:

| Priority | Legacy findings | Additional findings | Total |
| --- | ---: | ---: | ---: |
| P0 | 1 | 4 | 5 |
| P1 | 25 | 105 | 130 |
| P2 | 54 | 107 | 161 |
| P3 | 4 | 4 | 8 |
| **Total** | **84** | **220** | **304** |

Finding-specific evidence, dispositions and acceptance conditions remain in Part 3. Part 1 and Part 2 do not create new issue IDs merely because they describe a different implementation detail.

## Programme structure

The programme has one critical path and nine implementation workstreams. The order reduces rework: contracts and state ownership come before broad visual migration, and performance proof comes before release claims.

```text
0. Baseline and split verification
   |
1. Safety, data integrity and test harness
   |
2. Design tokens, state contracts and navigation ownership
   |
3. Shared components and route scaffold
   |
4. Home, Search and Library migration
   |
5. Series, Playlist, Mix and About migration
   |
6. Player, queue, transcript, video and audio modes
   |
7. Account, onboarding, sharing, settings and system entries
   |
8. Performance, accessibility and visual-regression hardening
   |
9. Release evidence and controlled rollout
```

No phase is complete because its code is merged. A phase closes only when its exit evidence is recorded and the next phase can consume stable contracts.

## Workstream plan

| Workstream | Objective | Primary documents | Required output | Exit gate | Depends on |
| --- | --- | --- | --- | --- | --- |
| 0. Baseline and split verification | Make the documents trustworthy and establish current behavior | This index, Part 3 evidence scope and verification limitation | Verified archive hash, finding ledger, links, source snapshot, known unmeasured risks and a Gate 1-16 evidence owner map | All three parts are ASCII, balanced, navigable and preserve 304 unique findings | None |
| 1. Safety, data integrity and test harness | Remove trust failures before visual migration | Part 3 root causes, findings and delivery plan | Account-merge safety, migration plan, unit/instrumentation/screenshot/Macrobenchmark scaffold | Destructive merge cannot commit by dismissal; baseline traces exist | Workstream 0 |
| 2. State, navigation and design contracts | Give every route one state and one presentation owner | Part 3 architecture and delivery; Part 1 information architecture and theme; Part 2 continuity and motion ownership | Typed route and overlay stack, immutable state models, lifecycle restoration matrix, semantic tokens, motion tokens and canonical media-session ownership | Back priority and media identity are deterministic; state has fresh, stale, partial, empty, offline and failure forms | Workstream 1 |
| 3. Shared UI foundation | Stop screen-specific patches from recreating the same defects | Part 1 component lifecycle, card contracts and industry acceptance; Part 2 skeleton, control, content-design and design-system gates | Scaffold, media row, collection header, artwork, action menu, buttons, sheet, feedback, localized strings and static skeleton primitives | Shared components enforce 48 dp targets, 200% font, RTL, two-line text, action slots, stable geometry and loading semantics | Workstream 2 |
| 4. Browsing surfaces | Make the most-used tabs fast, stable and cache-first | Part 2 module, skeleton and runtime sections; Part 3 Home, Search and recommendation specifications | Atomic Home snapshot, grouped Search, stable Library tabs, privacy-classified analytics and image priority pipeline | Warm cache shows no skeleton; Home does not reorder; Search cancels stale work; Library preserves context; personal text stays out of unrestricted analytics | Workstreams 1-3 |
| 5. Detail and collection surfaces | Make direct links, refresh and collection identity reliable | Part 1 collection and hero rules; Part 2 detail skeletons; Part 3 playlist, About and share specs | Series, Channel, Playlist, Mix and About migrations with cached identity and final-shape loading | Direct links, partial data, wrapped titles and route restoration pass | Workstreams 2-4 |
| 6. Player and media surfaces | Make audio immediate and remove competing controls | Part 1 player anatomy; Part 2 media-session, motion, runtime and control rules; Part 3 fast-start, sponsor, transcript, queue and audio specs | Mini player, full player, Focus, video, PiP, queue, transcript and utility sheets with one app/system media-session contract | First-audible path has no metadata dependency; audio focus and output routing are safe; player has one motion owner; one sheet is active at a time | Workstreams 2-3; audio-service baseline from 1 |
| 7. Account, onboarding, sharing and settings | Align all secondary and edge flows with the same trust and state system | Part 1 content and personalization language; Part 2 account, continuity, privacy and control sections; Part 3 share links and delivery | Auth, merge, onboarding, app settings, share sheet, shared preview, widget, consent, account scoping and external-entry migration | Signed-out, merge, privacy, account-switch, retry, large-text, direct-link and system-entry tests pass | Workstreams 2-3 |
| 8. Performance, accessibility, localization and visual hardening | Prove the app is smooth, reachable, translatable and geometrically stable | Part 2 Gates 1-16 and runtime; Part 3 budgets, metrics and test matrix | Baseline profiles, frame traces, P50/P95 records, screenshot pairs, TalkBack script, RTL and large-font reports, lifecycle and platform scripts | P0 open count is zero; primary-flow budgets and Gates 1-16 pass on the recorded device matrix | Workstreams 4-7 |
| 9. Release and rollout | Reduce release risk without freezing improvement work | Part 3 risks, rollback and definition of done; Part 2 Gates 1-16 and experiment safety | Release-candidate evidence pack, staged flags, kill switches, rollback ownership and post-release monitoring | All Gate 1-16 evidence is attached; any accepted miss has an owner, reason and expiry | Workstream 8 |

## Phase-level build sequence

### Phase A: Contracts and safety

**Included workstreams:** 0-2.

**Build order:**

1. Archive and verify the original report.
2. Fix the account-merge safety issue.
3. Add the device-test and benchmark foundation.
4. Define immutable screen state and typed route/overlay contracts.
5. Define semantic visual and motion tokens.
6. Define the one loading owner and one motion owner per surface.

**Do not start with:** a wholesale color or radius restyle. The state and navigation contracts will move under the visual layer.

### Phase B: Shared system and browsing

**Included workstreams:** 3-4.

**Build order:**

1. Scaffold, gutter, insets and mini-player reserve.
2. Shared media row, collection header, artwork and overflow menu.
3. Static skeleton primitives.
4. Atomic Home snapshot and committed slot rendering.
5. Local-first Search with grouped remote enrichment.
6. Library tab states, adaptive grids and stable image identity.

**Exit demonstration:** Home, Search and Library can be used from warm cache with no full-page loader, stale content survives refresh failure and no item slides independently during ordinary load.

### Phase C: Detail, player and secondary flows

**Included workstreams:** 5-7.

**Build order:**

1. Series, Channel, Playlist and Mix route identity.
2. Detail hero and row skeletons.
3. Player identity-first shell and fast first-audible path.
4. Mini-to-full player motion and transport simplification.
5. Queue, transcript, chapters and audio settings.
6. Video, PiP, Focus and player utility modes.
7. Account, onboarding, share and settings.

**Exit demonstration:** direct links restore correctly, first playback does not wait for secondary metadata, sheets keep fixed headers and footers and only one overlay owns Back.

### Phase D: Proof and release

**Included workstreams:** 8-9.

**Build order:**

1. Compose recomposition and image-request audit.
2. Macrobenchmark and baseline-profile verification.
3. Screenshot and large-font pairs for skeleton and loaded states.
4. TalkBack, reduced-motion and predictive-Back scripts.
5. Network-condition and process-death tests.
6. Release evidence review and staged rollout.

**Exit demonstration:** every primary flow has measured performance, accessibility and visual evidence, and every accepted limitation has a named owner and expiry.

## Surface ownership matrix

| Surface group | Design owner reference | Implementation reference | Evidence reference |
| --- | --- | --- | --- |
| App shell and navigation | Part 1 global layout and modal structure | Part 2 motion and module matrix | Part 3 presentation stack and architecture |
| Home | Part 1 cards and shelves | Part 2 skeleton and runtime | Part 3 atomic Home and recommendation policy |
| Search | Part 1 media row and result anatomy | Part 2 skeleton and runtime | Part 3 relevance and transcript search |
| Library | Part 1 collection and action rules | Part 2 module, skeleton and control rules | Part 3 delivery and test evidence |
| Series, Channel, Playlist and Mix | Part 1 detail and collection headers | Part 2 detail skeletons | Part 3 About, share and delivery evidence |
| Mini and full player | Part 1 player anatomy | Part 2 motion, runtime and controls | Part 3 fast-start, sponsor and queue specifications |
| Transcript and queue | Part 1 reading and action surfaces | Part 2 loading, motion and latency | Part 3 transcript and queue/audio specifications |
| Auth, onboarding and settings | Part 1 component states | Part 2 module and control cleanup | Part 3 delivery and release evidence |
| Widget, Resume tile and external links | Part 1 identity and fallback rules | Part 2 module matrix | Part 3 architecture and test matrix |

## Dependency rules

1. A surface cannot use a new skeleton until it has an explicit state model that distinguishes uncached, stale, partial, empty, offline and failure.
2. A surface cannot add motion until one owner is assigned for route, sheet, player and menu transitions.
3. A card cannot be restyled before the shared row, image identity and action-slot contracts are stable.
4. Player secondary metadata cannot stay on the first-audible critical path.
5. Home, Search and Library cannot publish broad partial snapshots after committed content is visible.
6. A screen cannot close a quality gate with a screenshot alone. It needs state fixtures and interaction semantics.
7. A performance optimization needs a trace or benchmark before and after. An anecdotal improvement is not a release claim.
8. A new finding is recorded in Part 3 first. Only then is the relevant design or implementation section updated.

## Standard module work package

Every module migration should produce the same review package. This keeps Home, Library, Playlist and player work comparable even though their implementation sizes differ.

| Package item | Required content | Primary source |
| --- | --- | --- |
| Scope | Route, screen, player mode or sheet being changed, plus the exact surfaces excluded | Part 2 module matrix |
| Findings | Finding IDs, priority and current evidence affected by the change | Part 3 finding register |
| State model | Uncached, fresh, stale, partial, empty, offline, permission, recoverable failure and terminal failure behavior | Part 2 state rules |
| Visual contract | Components, tokens, spacing, title lines and action slots used by the module | Part 1 |
| Loading contract | Skeleton geometry, delay, reveal, replacement and one loading owner | Part 2 skeleton system |
| Motion contract | Route, content, menu and sheet owner; entry and exit; reduced motion | Part 2 motion section |
| Data contract | Queries, cache order, network dependencies, cancellation and snapshot commit | Part 3 architecture and feature specification |
| Control contract | Primary action, secondary action, More placement and Advanced options | Part 1 action economy; Part 2 control budget |
| Performance proof | Before and after frame timing, latency and request-count evidence | Part 2 runtime; Part 3 measurement rules |
| Accessibility proof | Target bounds, labels, semantics, focus order and 200% font | Part 2 quality gates |
| Visual proof | Skeleton and loaded screenshot pair at compact and regular width | Part 2 skeleton fixtures; Part 3 test matrix |
| Closure | Acceptance result, remaining risk and follow-up finding IDs | Part 3 definition of done |

### Standard implementation sequence

Use this sequence for every module unless its technical specification explicitly requires a different dependency order:

1. Record the module scope and affected findings.
2. Define the immutable state model and route restoration requirements.
3. Decide which shared components and tokens the module will consume.
4. Build state fixtures for first load, stale content, partial data, empty, offline and failure.
5. Implement or migrate the static final layout with real cached identity first.
6. Add the delayed skeleton using the exact final artwork and text geometry.
7. Replace broad loading modes with region-level content commits.
8. Assign route, sheet, player, menu and list motion owners.
9. Remove duplicate, unsupported or competing controls.
10. Add stable item keys, image ownership and request cancellation.
11. Profile the cold, warm, slow-network and rapid-navigation paths.
12. Run screenshot, large-font, TalkBack, reduced-motion and predictive-Back checks.
13. Attach the evidence package and close or retain the affected findings.

### Change boundaries

Keep each change reviewable:

1. A foundation change owns tokens, navigation, state types or shared components. It should not contain a screen redesign.
2. A screen migration consumes foundation contracts. It should not recreate shared components locally.
3. A data change owns cache, query, ranking, commit or migration behavior. It should expose typed state instead of styling directly.
4. A player change owns playback orchestration or one player surface. Do not combine audio-processor work, queue redesign and route migration in one untestable patch.
5. A performance change starts from a trace and records the same trace after the change.
6. A cleanup change removes one class of duplicated control or token usage and updates dependent tests.
7. A finding is closed in the same change that includes its acceptance evidence, or remains open with an explicit residual risk.

## Parallelization rules

The programme can move faster without creating file conflicts if work is divided by stable boundaries.

| Work type | Safe to parallelize | Must serialize when |
| --- | --- | --- |
| Evidence and test fixtures | Yes, once the route and expected states are frozen | The same screen contract is still changing |
| Visual token definitions | Yes, across independent token groups | Semantic tokens or component APIs are being renamed |
| Component extraction | Partly, when components do not share files | The same design-kit or scaffold file is edited |
| Screen migrations | Yes, after shared contracts exist | Two migrations require conflicting component changes |
| Data and repository work | Yes, when route contracts are fixed | A cache or transaction format migration changes shared persistence |
| Player and non-player work | Yes, after player state boundaries are clear | Both changes edit service ownership or first-audible sequencing |
| Screenshot and accessibility suites | Yes, per surface | Fixture state definitions are still unsettled |
| Performance optimization | Yes, per isolated trace | The measurement contract or baseline build changes mid-run |

Recommended parallel lanes after Phase A:

1. **Browsing lane:** Home, Search and Library.
2. **Collection lane:** Series, Channel, Playlist, Mix and About.
3. **Playback lane:** player shell, queue, transcript, video and audio settings.
4. **Account and system lane:** auth, onboarding, share, settings, widget and external entries.
5. **Quality lane:** fixtures, screenshots, accessibility scripts and benchmark scenarios.

The quality lane can prepare evidence for all four product lanes. It cannot declare a gate passed against a fixture that no longer represents the current state model.

## Phase evidence pack

Each phase should leave one reviewable evidence set rather than scattered screenshots and terminal output.

| Evidence | Minimum content |
| --- | --- |
| Scope map | Screens, routes, components and findings delivered or deferred |
| State matrix | Fixtures and results for every required state |
| Visual review | Skeleton/loaded pairs, compact/regular width and 200% font |
| Interaction review | Primary, secondary, More, disabled, loading and error actions |
| Motion review | Owner, interrupted transitions and reduced-motion result |
| Continuity review | Configuration, background, process-death and current-intent results |
| Platform review | Media session, audio focus, output route, notification, lock screen, PiP and external-control script |
| Trust review | Recommendation reasons, sponsor disclosure, account scope, privacy controls and analytics classification |
| Localization review | Resource formatting, RTL, mixed direction, plural and 200% font screenshots |
| Experiment review | Assignment, exposure, guardrails, kill switch and rollback result |
| Design-system review | Stable component coverage, raw-token exceptions, deprecated usage and migration status |
| Performance review | P50/P95 or trace result before and after |
| Accessibility review | Compose semantics and manual TalkBack notes |
| Risk review | Open findings, accepted misses and rollback status |

The phase is ready for the next dependency only when the evidence covers the primary flow and no hidden state remains undocumented.

## Documentation maintenance

### Adding a finding

1. Search Part 3 for an existing finding covering the same behavior.
2. If it is new, assign a unique ID, priority, evidence, effect, solution and acceptance condition in Part 3.
3. Update the priority totals and verified count.
4. Update the relevant Part 1 or Part 2 specification only if the implementation contract changes.
5. Do not add the same issue to all three documents.

### Changing a visual rule

1. Update Part 1.
2. Check Part 2 for skeleton geometry, motion, controls or quality gates that depend on it.
3. Check Part 3 for screenshot fixtures, source evidence or delivery scope.

### Changing a behavior or loading rule

1. Update Part 2.
2. Update Part 3 if architecture, source finding or test evidence changes.
3. Update Part 1 only if component anatomy changes.

### Changing an engineering contract

1. Update Part 3.
2. Update Part 2 if the visible surface behavior changes.
3. Update Part 1 only if the visual contract changes.

### Retiring a finding

1. Keep the finding ID and add the closure evidence in Part 3.
2. Do not renumber other findings.
3. Update the priority totals or mark the finding as closed while preserving the audited history.
4. Remove obsolete implementation instructions from Part 1 and Part 2 only after the closure evidence is verified.

## Review checkpoints

Use these checkpoints before merging a large UI migration:

| Checkpoint | Required evidence |
| --- | --- |
| Scope review | Which module, route and findings are included |
| Contract review | Which state, route, component, motion and image owners change |
| Skeleton review | Skeleton and loaded screenshot pair with identical outer geometry |
| Continuity review | Lifecycle, account-switch, process-death and media-state agreement evidence |
| Platform review | Audio focus, headphones, Bluetooth, notification, lock screen, PiP and unsupported-control report |
| Trust review | Recommendation reason, sponsor, privacy, analytics and account-scoping review |
| Localization review | RTL, mixed-direction, plural and 200% font evidence at compact and regular widths |
| Performance review | Before and after frame, latency and request-count evidence |
| Accessibility review | Targets, labels, state semantics, focus order and 200% font |
| Experiment review | Assignment, exposure, guardrails, kill switch and rollback evidence |
| Design-system review | Component adoption, token exceptions and deprecated-path removal status |
| Release review | Gates 1-16 evidence attached, rollback considered and accepted gaps documented |

## Current next action

The first executable workstream is Phase A. Start with the account-merge safety fix and test harness in Part 3, then establish the typed state/navigation and design-token contracts before migrating any primary screen.

The restyle itself begins only after those contracts exist. That ordering is deliberate: it prevents Home, Search, Library, detail, player and sheets from each inventing another loading state, card rule or transition while the foundation is still moving.
