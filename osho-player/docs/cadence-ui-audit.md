# Cadence UI and interaction audit

**11 December 2026 · Android app · Home, Search and Library**

A listener should be able to recognize a talk, a collection and a creator on any tab, predict what tapping each one will do, and find their place again after opening the player. Cadence already has reusable artwork, row, sheet, typography and color components. The biggest gains come from correcting actions that produce unexpected results, then applying those components consistently.

**84 findings** · 1 P0 · 25 P1 · 54 P2 · 4 P3. The findings are grouped by the screen or shared component where a change would do the most good.

**Start with** the account merge decision, filtered playlist playback and reordering, incoming shared playlists, the detail navigation stack, the missing transcript entry, and player controls that contradict the listener’s settings. The card redesign can then use the same interaction rules everywhere.

[Coverage](#coverage) · [Across the app](#across-the-app) · [Home](#home) · [Search](#search) · [Library](#library) · [Detail screens](#detail-screens) · [Player and video](#player-and-video) · [Account and sharing](#account-and-sharing) · [Component specifications](#component-specifications) · [Delivery and verification](#delivery-and-verification)

## Coverage

I treated the three modules as the three destinations in Cadence’s tab bar. I traced their Compose screens, the routes they open, shared controls and the relevant playback, search, storage and account callbacks. Source citations point to the audited snapshot. Measurements below are source values in Android dp or sp. Colors are evaluated against the declared solid backgrounds. A device screenshot or accessibility inspection is still needed for actual rendering, target bounds and gesture performance. The automatic approval service returned 503 before the local emulator check could run. No device sessions, account operations or listening tests were performed.

| Area | Paths included |
| --- | --- |
| Home | Pinned filters, greeting, profile and sync, What’s New, quick jumps, recommendations, routines, books, channels, topic bridges, previews, archive, customization, language, preferences, pull-to-refresh, loading and offline. |
| Search | Browse, focused recents, text and voice, pasted links, suggestions, pinned/history actions, category atlas, filters and sort, channels, books, talks, discourse series, quotes, preview, save/follow, playback, empty and error paths. |
| Library | All, Playlists, Shows & Books, Downloads, Moments, History, smart folders, search, sort, list/grid, pinned items, follow/save, groups of downloads, notes, taste and storage insights, RSS/OPML, backup and restore, Settings and personalization. |
| Detail screens | Series, channel and book variants, about/related, chapter or episode list, search, sort, jump, multi-select, progress, bookmarks, offline batches, series playback rules, personal playlist editing/reorder and track picker, generated mixes and shared playlists. |
| Playback | Mini player, expanded audio and video, focus, seek and waveform, chapters, queue and history, recommendations, A–B loop, speed, sleep, bookmarks, outputs, clarity, EQ, audio tracks, captions, fullscreen and picture-in-picture. Transcript reader reviewed separately for reachability. |
| Adjacent journeys | Welcome, sign-in, sign-up, reset, guest, cloud setup and merge, profile switching, onboarding, link/quote sharing, shortcut, widget and Quick Settings entry points. External Android, account, media-provider and casting interfaces require device verification. |

**Priority.** P0 is a risk to the listener’s data or consent. P1 means a wrong result, unreachable feature, or substantial access barrier. P2 means recurring friction or a misleading state. P3 covers visual refinement and maintenance. Each finding describes the current behavior and the proposed change. The component sizes later in the report are design targets.

**Measured baseline.** Across the activity, eight screen files and six component files, a literal scan found 165 single-value numeric rounded-shape declarations, 476 direct numeric font-size assignments spanning 29 sizes from 8.5 to 32 sp, and 93 eight-digit color literals representing 53 distinct values. These counts include helper definitions and previews and exclude token references, expressions and many multi-corner shapes. They measure how widely styling decisions are distributed. The findings below trace active call sites wherever reachability matters.

### How the same object changes today

| Object | Home | Search | Library or player | Proposed rule |
| --- | --- | --- | --- | --- |
| Talk | Quick Jump has 7 dp corners. A catalog row has a 34 dp rounded-square play action. | A rich result has save, overflow and a round play control. The preview story is 152 × 204 dp. | Playlist rows offer overflow. The expanded player uses a 62 dp circular play button. | Match by context. Use one episode row, one clearly marked preview card, and a circular play control in compact and large sizes. [Home 3560] [Design kit 2569] [Search 1126] [Search 2641] [Playlist 632] [Player UI 2761] |
| Collection or cover | Shelf art uses 10 dp corners. Several editorial cards use 14 dp. | A top result uses the 18 dp card token. Category tiles use 14 dp. | Collection grids use 18 dp outer corners and a 16 dp inner image clip. | Give the outer surface and inner artwork separate named roles. Use the same clip for artwork, border and overlay. [Design kit 3014] [Design kit 3176] [Search 1855] [Search 1540] [Library 2991] [Library 3021] |
| Selection | Topics uses turquoise. Other active Home pills use a pale fill. | Active filters use a dark fill and light border. | Library’s selected chip has a dark fill. Selected settings choices use a white capsule. | Distinguish filters, single-choice segments and switches. Keep each family’s selected treatment identical across screens. [Home 1265] [Home 1288] [Search 2301] [Design kit 662] [Design kit 2762] |
| Listening place | A resume tile can resume an episode or toggle it. | The preview card body starts the full talk, while its small button plays a clip. | Mini player tap expands. A bookmark with a note currently uses the position at Save. | Give Preview, Play, Resume and Bookmark explicit meanings. Capture the item and timestamp at the initiating tap. [Home 1428] [Search 1128] [Search 1216] [Player UI 539] [Playback 3109] |

## Across the app

**G01 · P1 · Opening a series from a playlist can leave the playlist covering it.** The track menu sets the series destination while leaving the playlist open. The root draws the full-screen playlist after the series. Back gives the series priority even though the playlist is drawn on top. Use one ordered detail stack. Opening a track’s series should put it above the playlist, and one Back should restore the playlist, filter and scroll position. [Playlist 994] [App 600] [App 670] [App 692] [App 484]

**G02 · P2 · Detail pages lose their parent tab.** The bar receives selected tab −1 whenever any detail is open. Its three items use ordinary clickable columns without a selected tab role. Keep the originating tab highlighted, give each destination one named, selected accessibility node, and preserve the existing useful reselect actions for scrolling or focusing Search. Verify Library → Playlist → Series through both the system Back gesture and the visible back button. [App 753] [App 1879] [App 1926]

**G03 · P2 · Content and messages guess the bottom bar height.** Home, all Search modes, Library, Playlist and Mix each reserve 148 dp plus the navigation inset with or without a current episode. Series gets 72 or 134 dp and then adds another 48 dp. A snackbar has yet another offset. Measure the visible tab bar and mini player together, publish that content inset once, and use a single additional gap. Check the last item with no playback, audio, larger mini video and the keyboard open. [Home 1358] [Search 1741] [Library 711] [Playlist 202] [Mix 144] [App 1392] [Series 572] [App 707]

**G04 · P1 · Important small text has inadequate contrast.** The tertiary color #63636D yields 3.31∶1 on the canvas and 2.79∶1 on the elevated search field. The unfocused search prompt uses it at 14 sp. Inactive tab text at 62% of the secondary color is about 2.97∶1 over the opaque canvas. Separately, Material primary and onPrimary are both white, a 1∶1 default pair. Several custom buttons override the pair correctly. Assign dark ink to white fills and a verified secondary color to readable text. Aim for at least 4.5∶1 for normal text and 3∶1 for essential non-text indicators. Recheck artwork overlays on real images. [Theme 47] [Theme 103] [Theme 246] [Search 451] [App 1908] [Design kit 1466]

**G05 · P2 · The type hierarchy changes between destinations.** The shared page title is 24 sp, Home overrides it to 21, and Library section actions and player metadata often choose their own sizes and weights. Exceptionally small labels end up carrying actual information. Use one page-title, section, item, body, metadata and timestamp style. Grow title rows for long text. Keep numerals tabular where the value changes during playback. [Theme 149] [Home 1382] [Search 381] [Library 550] [Design kit 1384] [Search 1174]

**G06 · P2 · Similar cards receive unrelated shapes and artwork treatments.** The same user journey passes through a 7 dp quick tile, 10 dp media cover, 14 dp spotlight and 18 dp collection card. A creator can be circular while its row or overlay applies a different clip. Adopt the card families below and give clip, border, touch feedback and artwork overlay the same shape for each layer. Preserve the distinction between a person, a book cover and a video frame. [Home 3560] [Design kit 3005] [Design kit 3176] [Design kit 777] [Library 2896] [Library 2991]

**G07 · P1 · Small adjoining actions are hard to target and identify.** Examples include a 28 dp audition control, 32 dp result actions, 34 dp row transport, 36 dp Home avatar and 38 dp header buttons. The shared row play icon announces the title alone. Allocate a 48 × 48 dp focusable hit area per action, separate neighboring hit areas, and announce “Play [title]”, “Pause [title]” or “More options for [title]”. Compose can expand some touch areas automatically. Inspect the actual bounds where controls sit side by side. [Search 1214] [Search 2641] [Design kit 2572] [Design kit 2580] [Home 3508] [Design kit 603]

**G08 · P2 · Filters and tabs lack a consistent selected state.** A filled Home capsule, a 32 dp rounded-rectangle Library chip, a bordered Search pill and a player underline all indicate choices. Several draw selection without exposing it to assistive technology. Use one filter-chip component for independently active filters, one single-choice segment for mutually exclusive modes, and one tab bar for destinations. Expose checked or selected state through the corresponding Compose semantics. [Home 1264] [Search 581] [Design kit 662] [Design kit 677] [Design kit 2369] [Player UI 1277]

**G09 · P2 · The reusable action pill cannot express disabled or busy behavior.** Callers lower its opacity or return early, leaving an apparently available action to accessibility services. The primary button already accepts an enabled state. Give both components the same enabled, disabled and working contract, prevent repeat submissions, and expose the current state beside the action that initiated it. [Design kit 1448] [Design kit 2711] [Playlist 318] [Mix 242] [Sharing 267] [Sharing 289]

**G10 · P1 · Long sheet contents can run past the reachable area.** The common sheet places content in a plain column. The playlist chooser renders all playlists with a loop, series bookmarks render all notes the same way, and the timer stacks presets, custom input and toggles. Profile adds its own scrolling. Provide a sheet with a fixed header, one bounded scrolling body, safe keyboard and navigation insets, and a reachable footer. Use a lazy list for unbounded collections. Check with 50 playlists, large text and landscape. [Design kit 1645] [Design kit 1669] [Design kit 2188] [Series 2413] [Player UI 3485] [Home 2806]

**G11 · P1 · Feedback can disappear behind the active surface.** The global feedback banner is drawn below the full player and outside modal sheets. It expires after a fixed 3.6 seconds, including messages with Undo. Present feedback in the frontmost active surface, use Android’s recommended accessibility timeout, and announce important changes. Verify that an Undo from an open sheet can be seen, focused and activated. [App 391] [App 410] [App 700] [App 774] [Design kit 1917]

**G12 · P2 · Narrow and wide layouts use different adaptation rules.** Home changes its gutter at 600 dp, while Search category cards and onboarding topics stay paired. Several action bars assume their buttons all fit in one row. Use available width and font scale to choose one or more columns. Wrap actions or move secondary ones into More. A long Hindi title and 200% text should preserve the main action and the title’s meaning. [Home 505] [Search 1527] [Onboarding 96] [Onboarding 264] [Library 1285] [Playlist 305]

**G13 · P2 · Swipe-to-queue and Play next use different wording for the same outcome.** The revealed action says “Add to Queue” and the completion message repeats that wording, although the handler inserts the episode next. Use “Play next” for insertion after the current episode, reserve “Add to queue” for appending, and expose the same operation in each episode’s menu. Verify queue order from Home, Series, Mix and Playlist. [Design kit 1833] [Design kit 1893] [Home 2362] [Series 1279] [Mix 322] [Playlist 628] [View model 2844]

**G14 · P2 · Selection, pressing and navigation all compete for attention.** Tapping a tab combines a haptic, pressed scale, selected scale and a separate pop. Transport buttons rotate and Focus adds a repeating halo. Keep one gentle press response, persist selection independently, and provide static alternatives for decorative motion. Test system animations disabled and use TalkBack during transitions to verify focus stays with the current screen. [App 1897] [App 1926] [Player UI 2422] [Player UI 2774] [Player UI 5402] [Account 738]

**G15 · P2 · Offline mode has different visibility and wording.** Home explains cached and downloaded talks. Library says only downloads. Both banners say “Reconnect”, which turns off the app’s offline preference. Search also applies that preference but its screen has no matching banner. Share the reason and the action across destinations. Use “Go online” for the preference, “Retry” for a failed request, and tell listeners what they can still play. [Home 1194] [Library 575] [Design kit 2102] [View model 1658] [Search 335]

**G16 · P2 · Copy and accessibility labels can diverge across the app.** The UI is written largely with inline English strings, including result-count plurals, “Selected”, “Clear” and playback actions. Search copy and Library copy use different names for the same content. Put shared labels and plurals in Android resources and separate the content-language filter from the interface language. Check long English and Devanagari titles, right-to-left navigation arrows and locale-formatted times. [Search 2026] [Library 728] [Design kit 1764] [Home 3040] [Player UI 2433]

## Home

**H01 · P2 · Quick Jump tiles look alike but do four different things.** The same tile can open a mix, open a series, start an episode or resume progress. Every tile installs a long-press handler, but only a series opens the options menu there. Use artwork and a short secondary label to show the object type. Use a play/resume glyph for episodes, a detail affordance for collections, and offer More only when actions exist. [Home 1426] [Home 1437] [Home 3554]

**H02 · P1 · The time and progress filters promise results the rules do not establish.** “<25m” admits a series with up to 15 episodes regardless of duration. “Deep” admits series based on episode count. “New” includes every series and episodes that have been started but are unfinished. Use known runtime for minute filters and a separate episode-count filter for collections. Define Unplayed from listening history, keep In progress distinct, and show unknown durations explicitly. [Home 1059] [Home 2284]

**H03 · P2 · The Topics button can conceal an active filter.** When both genre and language are selected, the button shows the genre only. Its color changes, but the listener cannot tell that a language is also narrowing the feed. Filters also mix format, genre and language in one strip. Give Topics a count or a short “Hindi · Philosophy” summary and offer individually removable selections in the sheet. Keep the existing All reset. [Home 1209] [Home 1263] [Home 1286] [Home 3249]

**H04 · P2 · A selected topic can silently broaden.** The books shelf filters to the chosen genre and falls back to the unfiltered pool when nothing matches. The “See all” action in that shelf changes the format of the entire Home feed. Respect explicit filters and show a clearly labeled discovery fallback, or offer “Browse all books”. Make “See all” open the named collection and return to the same Home position. [Home 1870] [Home 1874] [Home 1894] [Home 1900]

**H05 · P2 · Personalizing Home is attached to one item’s menu.** “Customize Home Sections” opens from a series action sheet. The “Today’s Spotlight” preference controls the fresh pick, mixes and a highlight, while two separate episode spotlights are gated differently. Put “Customize Home” in the profile or page header. Map every setting to the shelf name shown on Home, and test turning each setting off and on independently. [Home 2586] [Home 2737] [Home 1449] [Home 1510] [Home 1544] [Home 1707] [Home 2214]

**H06 · P2 · Hiding recommendations follows different paths.** A series opens “Hide Recommendation?” with an additional confirmation. An episode’s “Not Interested” immediately changes the feed. Both menus use destructive styling for preference feedback. Use one reversible “Hide from Home” action with immediate feedback and Undo for either type. Keep “Show me less like this” separate because it changes future recommendations. [Home 2578] [Home 2594] [Home 2702] [Home 2714]

**H07 · P2 · The profile avatar loses its name, and the listening split can misstate the data.** The avatar receives “Account, Sync & Profile” but renders only a clickable initial. The profile also clamps video share to 5–95%, so an audio-only listener can be shown as listening to 5% video. Expose “Open profile, [name]” on the clickable parent. Display real percentages and a clear first-use state when there is no listening history. [Home 1226] [Home 3494] [Home 3513] [Home 2782] [Home 2961]

**H08 · P3 · Discovery shelves use several visual priorities and internal terms.** A fresh pick, a tinted highlight, two episode spotlights and other shelves can appear in the same feed. Item explanations include “Tier 0”, “Audited Discovery” and a purity score. Give one item per viewport editorial emphasis, use ordinary shelves for related choices, and explain the recommendation in listener terms such as “Because you follow this channel”. Keep the ability to tune recommendations. [Home 1450] [Home 1545] [Home 1709] [Home 2216] [Home 2618]

**H09 · P2 · What’s New can look like followed-channel activity when it is discovery.** If the followed feed is empty the same sheet falls back to recommended episodes. Keep the useful fallback, identify it as “Suggested talks”, and distinguish “No new releases from channels you follow” from loading or a failed sync. Give the person a clear choice to refresh or explore channels. [Home 2440] [Home 2446] [Home 2458] [Home 2479] [Home 2503]

## Search

**S01 · P1 · “Shortest” and “Longest” sort by episode count.** A ten-hour single recording can rank ahead of a short two-part book. Channels and quotes do not participate in this ordering. Use “Fewest episodes” and “Most episodes” for count, or implement runtime sorting with unknown duration last. Replace the tap-to-cycle Sort chip with a menu that shows the current choice and only the options supported by the result type. [Search 613] [Search 629] [Search 1689] [Search 1694] [Search 1704]

**S02 · P1 · The series-length filter disagrees at the boundary and across providers.** “11–35” and “35+” both include 35 in their wording. The local rule for Long starts at 36. Remote results subsequently merge into the local pool without a final pass through that filter. Label the ranges accurately, apply the same predicate after merging, and decide how to represent unknown counts. Check 10, 11, 35 and 36 episodes and a remote item outside the selected range. [Search 2328] [View model 1881] [View model 1989] [View model 2042]

**S03 · P1 · A preview card starts the full episode when its body is tapped.** The section and badge both advertise a preview. The body starts full playback and only a separate 28 dp control plays the 30-second clip. Make the card and preview control start or stop the clip and offer a separate “Play full talk” action. Confirm preview, full playback, and the previous listening session are distinguishable. [Search 1108] [Search 1128] [Search 1174] [Search 1214] [View model 1746]

**S04 · P1 · Quote search sends the listener to a missing destination.** The empty state tells people to open a talk’s Transcript. The player requests transcript data and uses it for video captions, but its stage only offers Audio and Video. The dedicated reader has no production screen call. Connect an explicit “Transcript” action to the reader, including loading, unavailable and retry states. From a quote, enter the right talk at the right time and let Back restore the results. [Search 2214] [Player UI 990] [Player UI 1266] [Player UI 1432] [Transcript 73]

**S05 · P2 · A search failure can look like a genuine zero-result search.** Several providers turn exceptions into empty lists. The UI then displays “No Matches Found”. Keep local hits during a partial failure, name the source or online scope that could not refresh, and provide Retry without clearing the query, filters or results. Keep a separate true-empty state. [View model 1989] [View model 2006] [View model 2017] [View model 2041] [Search 2194]

**S06 · P2 · Back, Clear and reset have overlapping meanings.** The screen’s Back handler can clear a nonempty query, and the visible back arrow also resets category and scroll position. “Reset All Filters” clears some inputs and uses destructive red, while the empty-state “Clear Filters” also clears the result scope. Give the field a distinct Clear action. Back leaves editing or the current drill-down one level at a time. Define a single reset operation and use neutral styling for it. [Search 272] [Search 398] [Search 2219] [Search 2354]

**S07 · P2 · Search can overstate what is downloaded or where an item came from.** One downloaded episode adds the whole series slug to the offline badge set. A generic RSS item reaching the rich result row is labeled “LIBRIVOX • RSS”. In offline local matches, most non-YouTube-channel slugs are categorized as discourse series. Carry source identity and downloaded episode counts into the result. Say “1 episode downloaded”, “Downloaded” or the actual feed name as appropriate. [App 1088] [Search 2041] [Search 2633] [View model 1818]

**S08 · P2 · Too many controls compete with the result title.** A rich row can present Save, More and Play together. A top channel result can have Follow, More and Play. The Save button still announces “Save” in the saved state. Keep a prominent Play for playable content and Follow for a creator. Put less frequent actions in More, allow two useful title lines and give state-dependent controls an accurate name. [Search 1936] [Search 1954] [Search 2626] [Search 2641] [Search 2657]

**S09 · P2 · The category path can be mistaken for a typed search.** “Full Audiobooks” and “Verified Podcasts” open a search with seeded text, “Spoken Quotes” seeds “meditation”, and genre tiles use a separate atlas sheet. Distinguish Browse by category from Search for a term, show the active category while browsing, and preserve the atlas choice on return. A listener choosing Spoken Quotes should understand why meditation is shown. [Search 1436] [Search 1451] [Search 1504] [Search 1513] [Search 1794] [Search 2470]

**S10 · P2 · Recently searched and pinned searches have ambiguous clearing behavior.** Idle and focused states use different headings for search history and both offer “Clear all”. Clearing drops recent entities, clears the text history, then re-inserts pinned terms. Label the action “Clear recent searches” and keep pins visibly separate. Include a small Undo or confirmation, and use the same wording in both states. [Search 728] [Search 978] [View model 2097]

**S11 · P1 · “Explore All … Series & Channels” has no matching destination.** The Search button switches to Home and sets the language key to “browse”. Home handles Hindi, English, books, channels and all, while its archive stays limited to six rows by default. Route to a real catalog view or explicitly enter and scroll to the expanded archive. Back should return to the Search browse position. [Search 1626] [Search 1646] [App 587] [Home 433] [Home 2257] [Home 2399]

## Library

**L01 · P2 · Grid and sort stay visible where they do little or nothing.** The global view switch animates every Library section, but only All and Shows & Books render grid branches. “Remaining / Size” means time remaining, file size or episode count depending on the collection. Playlists fall back to recency for several choices and some other branches ignore reverse order. Show view switching only where both layouts exist. Define and persist valid sort choices per section, using labels such as “Most time left” or “Largest file”. [Library 168] [Library 375] [Library 394] [Library 420] [Library 488] [Library 637] [Library 879] [Library 1068]

**L02 · P2 · Search can show an empty list or imply the library has been erased.** Playlists tests the unfiltered collection before rendering filtered rows, so an unsuccessful filter can leave no message. Downloads and Moments can say there are no saved items when just the filter is empty. All can still show smart folders based on unfiltered bookmarks or downloads. Distinguish first use, no matches and active downloads. Offer “Clear search” and keep counts scoped to the current view. [Library 741] [Library 752] [Library 778] [Library 915] [Library 1057] [Library 1382] [Library 1539]

**L03 · P1 · Downloads with the same series title are combined.** Download grouping, expansion and bulk actions use the display title. Two different feeds with the same name can share one header and deletion scope. Group by stable series identity, retain provider and creator metadata for display, and list the count and size before bulk removal. Verify using two feeds titled “Meditation”. [Library 496] [Library 541] [Library 1392] [Library 2135]

**L04 · P1 · Removing offline data or deleting a playlist has different safeguards by entry.** Library confirms deleting a download group, Insights immediately clears a group, Series immediately removes its batch, and a single downloaded file has an immediate trash action. A playlist has a confirmation in its detail screen and a direct delete in the Library menu. Route each operation through one shared policy. Confirm permanent bulk file removal with the exact count. Give reversible library edits the same visible Undo everywhere. [Library 1510] [Library 1943] [Library 2135] [Library 2324] [Series 2488] [Playlist 1033] [View model 3263]

**L05 · P2 · Library vocabulary blurs Save, Pin, Follow and Bookmark.** “Shows & Books” contains “Books & Series”. The labels “Moments”, “Saved Moments”, “wisdom bookmarks” and “Wisdom Note” describe a timestamped bookmark. Empty-state copy even describes Save as pinning. Use “Saved” for the collection, “Follow” for future channel releases, “Pin to top” for ordering, and one product term for a timestamped bookmark. Apply it to navigation, buttons, confirmations and empty states. [Library 284] [Library 818] [Library 1055] [Library 1188] [Library 1543] [Library 2040] [Library 2308]

**L06 · P2 · Create and edit forms look like search.** Playlist name and description use the shared search field, which always draws a magnifier, is single-line and sets the keyboard action to Search. The same pattern appears in the playlist editor. Add a labeled name field with Next/Done and a separate optional multiline description. Share the validation and save state between Create, Rename and Edit. [Library 2187] [Library 2251] [Playlist 840] [Design kit 1504] [Design kit 1527] [Design kit 1554]

**L07 · P2 · RSS import dismisses the form before validation finishes.** Any nonblank entry enables Subscribe. Tapping closes the sheet, then the asynchronous result may report an invalid feed or no feeds in the OPML. Keep the draft visible through validation, show progress, identify malformed input inline, and close on success. For OPML show the number of feeds imported and any that need another attempt. [Library 2337] [Library 2364] [View model 2644] [View model 2657] [View model 2699]

**L08 · P2 · The Library toolbar crowds out the content it controls.** Three header actions, optional search and offline banner, six category chips, then a sort/view/stats row all precede the list. “Taste & Stats” opens a sheet that mixes listening analytics, storage deletion and settings. Keep Add and Search immediately accessible. Put view/sort beside the active collection heading, place listening insights under the profile or a named Library entry, and group file management in Storage. [Library 550] [Library 575] [Library 596] [Library 604] [Library 669] [Library 1693] [Library 1950]

**L09 · P2 · Some rows expose the same switch twice.** A Settings row handles its own click and gives the Switch a second independent click handler. The same pattern appears in sharing and video settings. Make the row the single toggleable control, give it a switch role and checked state, and render its switch as the visual indicator. With TalkBack, each setting should be one focus stop with a meaningful name and state. [Library 3409] [Library 3421] [Sharing 185] [Sharing 206] [Video 1500] [Video 1526]

**L10 · P2 · Download bulk actions ignore the visible search scope.** “Play Offline” and Shuffle call the full offline collection even when the list is narrowed. “Clean” counts completed downloads across the collection. Clearly label library-wide actions or pass the filtered episode IDs and display their count. Keep destructive scope explicit when search or sort is active. [Library 495] [Library 1284] [Library 1293] [Library 1305] [App 1302]

**L11 · P2 · “Earlier” history can contain an item started today.** The app moves anything outside its resume rules into Earlier. Those rules also exclude plays under 15 seconds and items with 45 seconds or less remaining, regardless of age. Make the time grouping chronological, or label it “Other unfinished talks” and explain the resume threshold separately. Verify with a fresh 10-second play and an almost-finished episode. [Library 366] [Library 372] [Library 992] [Library 1040]

## Detail screens

**D01 · P1 · Filtering a playlist can play the wrong track.** The tapped index belongs to the filtered list. Playback applies that index to the full sorted playlist. For A, B, C filtered down to C, tapping C can play A. Pass the selected track ID or episode slug to playback and resolve its position in the intended queue. Verify the row, screen reader action and any future trailing Play button with a filter active. [Playlist 166] [Playlist 501] [Playlist 640] [App 1563] [View model 3389]

**D02 · P1 · Reorder can move a different track from the one dragged.** Dragging passes displayed indices to a database list in stored order, then switches the playlist to Custom. Filtering or A–Z ordering can make those indices refer to different items. Reorder in an explicit custom-order view using stable source and destination track IDs. Offer Move up/down as in Queue, and base the drag threshold on measured row height. [Playlist 403] [Playlist 564] [Playlist 578] [App 1568] [View model 3363] [Player UI 4753]

**D03 · P1 · Playlist and mix transport can identify the wrong collection as playing.** Playlist compares its ID with the current episode’s *series* ID, while playback stores the actual playlist ID in the queue source. Mix assumes it owns playback if the current track belongs to that mix. The hero can consequently offer Play for the active playlist, or Pause for a different queue. Use queue-source identity for collection controls and episode identity for row highlighting. Check two mixes with a shared episode. [Playlist 150] [Library 757] [App 1239] [App 1484] [View model 3404] [Playback 1572] [Mix 106] [App 1594]

**D04 · P2 · Empty playback controls are inconsistent.** On an empty playlist, the dim Play button opens Add Tracks while dim Shuffle does nothing. An empty mix leaves equivalent controls clickable and tells the listener to refresh Home, while Series has a local Retry. Give empty playlists one primary “Add talks” action. Disable inactive transport semantically. Give the mix its own Retry with its title and context intact. [Playlist 310] [Playlist 327] [Mix 234] [Mix 250] [Mix 274] [Series 459]

**D05 · P2 · Episode and chapter rows expose very different action densities.** A channel-style episode row can show add, download, play next, more and play. A chapter can use a number, status, download and more. Keep the useful distinction between a numbered chapter and an illustrated episode. Give both the same title, status, primary tap and More menu. Bring at most one frequent secondary action onto the row when there is room. [Series 1270] [Series 1445] [Series 1518] [Series 1543] [Series 1560] [Series 1687] [Series 1745]

**D06 · P2 · Horizontal gestures compete inside Series.** The list watches horizontal drags to change tabs, and episode rows also accept a start-to-end swipe to queue. Their thresholds differ. Let the tabs handle explicit selection and give the row gesture one owner. Test both directions and Back from the screen edge on a device. Keep “Play next” and the section tabs operable without swiping. [Series 578] [Series 591] [Series 1279] [Design kit 1833] [Series 3015]

**D07 · P1 · A saved bookmark can close the sheet without playing anything.** A series bookmark looks up the episode only in the currently loaded page. The row dismisses the sheet even if the lookup fails. Resolve the bookmarked episode by ID from storage or load its page, and seek to the saved timestamp. If the item is unavailable, keep the bookmark visible with a reason and Retry. [Series 2401] [Series 2413] [Series 2419] [View model 2762]

**D08 · P2 · “Mark all above” includes the selected item and depends on the current filter and sort.** It marks a slice of the displayed list, which can differ from the original chapter sequence. Use “Mark these N displayed episodes as played” or offer a dedicated “Mark through chapter N” in natural order. Show the range and provide Undo for the batch. [Series 2290] [Series 2294] [Series 2297]

**D09 · P2 · The track picker merges errors and zero results.** It starts searching at two characters and converts a failed lookup to an empty result. A single character can still show a suggestion bucket or a “No talks found” message. Show a short minimum-length hint, keep suggestions labeled, and distinguish loading, failure with Retry and true no matches. Preserve checkmarks for existing members and announce successful adds or removals. [Track picker 71] [Track picker 80] [Track picker 93] [Track picker 137] [Track picker 167] [Track picker 205]

**D10 · P2 · Playlist and queue edits have different recovery and accessibility paths.** Queue has explicit move buttons. Playlist edit mode relies on a long-press drag handle, and its one-tap Remove deletes the item without an Undo in that callback. Add “Move earlier”, “Move later” and “Remove [track]” actions on the focused track. Show Undo after removal and restore the original position. [Playlist 557] [Playlist 616] [Playlist 1020] [View model 3352] [Player UI 4753]

**D11 · P3 · Related collections do not share a coherent header.** Series has variant-specific art and an action strip. Playlist and Mix provide similar centered heroes but use 154 and 148 dp artwork and different Play wording. Implement a collection header with slots for identity art, type, title, creator, count/runtime and primary action. Vary only the appropriate secondary action such as Follow, Save or Edit. Preserve channel avatars and playlist collages. [Series 616] [Series 623] [Series 793] [Playlist 236] [Playlist 310] [Mix 176] [Mix 234]

## Player and video

**P01 · P1 · Seek labels disagree with both the setting and the actual jump.** Skip distance is configurable. The audio player, Focus, widget and picture-in-picture display fixed 10/30-second labels. Portrait video’s forward double-tap displays +10s, and fullscreen uses a Forward 10 icon, even though both invoke the configured forward action. Use one model for the current backward/forward values, the icon, screen-reader name, gesture overlay and system action title. Test nondefault values and several consecutive double taps. [Library 2490] [Playback 2227] [Player UI 2488] [Video 237] [Video 625] [Video 1080] [Widget 161] [App 216]

**P02 · P1 · The primary play button can have no spoken name.** Mini, expanded and Focus players draw Play/Pause using a Canvas inside a clickable box. The canvas draws the symbol but supplies no text description, and the affected buttons do not name the action. Put the name, button role and buffering state on the clickable parent. Keep it one focus stop as the icon changes between Play, Pause and Loading. [Design kit 423] [Design kit 434] [Player UI 753] [Player UI 2441] [Player UI 2760] [Player UI 5769]

**P03 · P1 · A bookmark with a note drifts while the listener types.** The sheet title follows live playback and the controller samples position when Save is tapped. Opening at 12:10 and writing for 20 seconds can save 12:30. Capture episode ID and position on the initiating tap and keep them through editing, cancellation and track changes. Use the same captured moment for note text, playback and sharing. [Player UI 4312] [Player UI 4343] [App 1767] [Playback 3109]

**P04 · P1 · Bookmark deletion has different recovery in Library and Now Playing.** Library uses a delete-with-Undo path. The player calls the controller’s direct delete. Send both through the same operation and surface the recovery action inside the active screen. Show the episode and timestamp so the user knows which bookmark was removed. [App 1308] [App 1768] [Player UI 3430] [View model 2826]

**P05 · P1 · Captions can reappear after switching to fullscreen.** Portrait checks the saved captions preference and matches the transcript to the episode. Fullscreen receives the raw transcript, computes an active line and displays it without that preference. Its size and backdrop are local values reinitialized on entry. Pass the same episode-matched caption state and preferences through both renderers. Verify Off → rotate → On → rotate back, and repeat across track changes. [Player UI 999] [Player UI 1078] [Player UI 1432] [Video 385] [Video 525] [Video 583] [Video 726] [App 1729]

**P06 · P2 · Picture-in-picture can look available when it cannot start.** The landscape button always calls Enter PiP. The activity permits the operation only when eligible. Eligibility includes the PiP preference, an expanded player, video mode and playing state. Expose the effective availability to both video layouts. Hide an unsupported action or give a precise reason when it is unavailable. Test paused playback and PiP disabled in Settings. [Video 1009] [App 225] [App 361] [App 367]

**P07 · P2 · Playback speed and sleep are presented differently depending on entry.** The quick speed strip offers 0.8×, while More offers 0.75× and cannot show a selected 0.8× row. The timer appears as “End Ch”, “End Ep”, “End”, “Timer” and “Sleep” across player, queue and Focus. Use one supported-speed list, a compact subset drawn from it, and a single timer formatter. Show the active value, for example “Sleep · End of chapter”, with the full wording available to TalkBack. [Player UI 1661] [Player UI 3448] [Player UI 2241] [Player UI 3493] [Player UI 4381] [Player UI 5599]

**P08 · P2 · Queue history’s Clear only hides items until the sheet reopens.** It updates a local set remembered inside the open dialog. Reopening reconstructs the list from the unchanged played history. Decide the scope and name it. For “Clear queue history”, update the actual history model and provide Undo. If the action only hides a session view, label it accordingly and preserve that scope. [Player UI 4355] [Player UI 4394] [Player UI 4499] [Player UI 4513]

**P09 · P2 · The A–B loop can claim it is hidden while controls stay visible.** The menu toggles a local visibility flag, but the controls also stay visible whenever A is set. Give loop activation and control visibility independent states. Offer “Edit loop”, “Hide controls” and “Clear loop” only when they lead to distinct outcomes. Test A-only and A+B states. [Player UI 2068] [Player UI 2106] [Player UI 3706]

**P10 · P2 · Too many player gestures have hidden or competing meanings.** The mini player uses tap/up to expand, horizontal paging for tracks, down for pause and long-press on Rewind to bookmark. Portrait video adds long-press for speed, double-tap seek, pinch, brightness and volume drags within a vertically scrolling player. Keep gestures as shortcuts and give essential commands visible or accessible equivalents. Prioritize vertical scrolling outside the video stage and verify brightness, volume, seek and dismiss separately on a device. [Player UI 539] [Player UI 567] [Player UI 592] [Player UI 727] [Player UI 1034] [Video 231] [Video 262] [Video 273]

**P11 · P2 · Audio settings expose engineering language before listening choices.** The route is labeled “Clarity”, “Voice Clarity & Equalizer”, “Audio quality & EQ” and “Clarity & DSP”. It leads with pipeline telemetry and can also change the audio language. Use “Audio settings” as the destination, with clear groups for voice, equalizer/headphones and language. Put sample rate and pipeline details under Advanced. Show the selected preset and output route in plain language. [Player UI 2502] [Player UI 3658] [Player UI 3716] [Player UI 3725] [Player UI 3803] [Player UI 3830] [Player UI 3986]

**P12 · P2 · The dedicated transcript reader needs a filtered-position fix before release.** Its auto-scroll and “Resume Auto-Scroll” use the index in the original transcript even when Find shows a subset. A filtered list also has no explicit no-match branch. When connecting the reader, map the active source line to its visible index, suspend following during search and selection, and show “No matching lines” with Clear. Keep seek, quote selection and timing calibration available from a line menu. This finding concerns the currently unwired reader. [Transcript 137] [Transcript 302] [Transcript 316] [Transcript 345] [Transcript 421] [Search 2214]

**P13 · P2 · Offline video is wired up but the listener cannot choose it in the player.** The player receives a dedicated save-video callback, but its options menu only exposes the generic offline download action. Make the available download type explicit, with file size, progress, cancel and completed states. Offer “Download video” only when supported for that item. Verify the downloaded content plays in its advertised mode without a connection. [App 1727] [Player UI 897] [Player UI 3636] [App 1780] [View model 4215]

**P14 · P2 · The seek bar looks consistent but its interactive area varies by mode.** The expanded player provides a useful accessible range and set-progress action, yet the scrubber container is only 22 dp in video and 30 dp in audio. Keep a slim 3–6 dp visual track inside a taller interactive region. Show elapsed time and duration consistently, announce the reached time, and disable seeking when the duration is unknown. Preserve the existing accessibility range in the video and waveform versions. [Player UI 1620] [Player UI 1785] [Player UI 1803] [Video 1098]

**P15 · P3 · Focus has a second timer-like feature with different persistence.** The interval chime is local to the Focus screen and restarts its delay when playback state changes. Sleep has separate end-of-track/chapter, shake and chime settings. Give the recurring bell a distinct “Interval chime” label and show its current period. State whether it runs only while Focus is open, and expose a labeled exit and bookmark alongside the simplified transport. [Player UI 5414] [Player UI 5599] [Player UI 5635] [Player UI 5812] [Player UI 5832] [Player UI 5847]

**P16 · P1 · Playback errors lose their local Retry.** The activity immediately moves a player error into a timed global message and clears the controller error. The player’s inline Retry depends on that same error and calls the ordinary toggle. Give the failing episode a persistent error state and an explicit retry command that reloads the intended media. Keep the message and action available until recovery, dismissal or a track change. [App 399] [App 410] [Player UI 2661] [Player UI 2685] [Playback 2097]

## Account and sharing

**A01 · P0 · Dismissing a data-choice sheet starts a cloud merge.** The sheet’s dismiss callback is wired to “Keep Phone + Cloud Together”. The handler queues a full local snapshot. The other button wipes local account data before the cloud pull has succeeded. A swipe or system Back should defer the choice. Require a deliberate button press for either action, confirm replacement, verify the cloud copy before replacing local data, and offer recoverable failure. Test cancellation and a failed pull with a disposable account. [Account 1028] [Account 1040] [Account 1052] [App 870] [View model 596]

**A02 · P2 · Sign-in errors, configuration and button wording make recovery harder.** Validation messages appear together below the form. Password visibility always announces “Toggle password”. An unconfigured service routes an ordinary signup/sign-in attempt into a form asking for a Supabase project URL and key. Show errors beside the affected field and focus the first invalid field. Use “Show password” or “Hide password”. Give a listener-facing cloud-unavailable state with guest access, and put developer setup in its own advanced destination. [Account 157] [Account 193] [Account 497] [Account 517] [Account 631] [Account 682] [Account 957]

**A03 · P2 · Onboarding gives contradictory instructions and compresses longer text.** It asks for “3+” topics, enables Continue after one, and also offers Skip. Two fixed 64 dp tiles per row give the title and description one line each. Say “Choose at least one topic” and make the recommendation for three secondary. Keep the button “Continue” with a separate selection count. Let cards wrap or switch to one column at larger text sizes and preserve selections on recreation. [Onboarding 89] [Onboarding 127] [Onboarding 210] [Onboarding 264] [Onboarding 281] [Onboarding 391]

**A04 · P2 · Welcome moves while the person is reading.** The story changes every 3.4 seconds and runs in a full-height column with the sign-in and guest choices. Provide manual paging or a static first-time message. Keep all entry actions reachable on a short screen and suspend automatic changes when screen reading or reduced motion is active. [Account 250] [Account 259] [Account 354] [Account 398]

**A05 · P2 · Sharing offers actions that can do nothing while the link is prepared.** Share is explicitly disabled, whereas Copy Link remains pressable and silently checks readiness inside the callback. The sheet dismisses after invoking the Android chooser. Give both actions the same readiness state, announce progress, and enable copy of the valid fallback if that is the selected sharing policy. Show the outcome in the current surface. [Sharing 215] [Sharing 264] [Sharing 285] [View model 2999]

**A06 · P1 · A fallback playlist link can carry fewer tracks than its preview promises.** The outgoing preview shows the playlist’s full track count. The portable fallback stores the first 20 tracks. If cloud preparation fails, sharing can use that fallback. For a 25-track playlist, disclose “Portable link includes 20 of 25 tracks” or provide a complete alternate export. Verify both sender and recipient see the same count, and show whether Save imported a full or partial playlist. [Sharing 86] [View model 2999] [View model 3006] [Share link 216] [Sharing 342]

**A07 · P2 · A quote card can silently truncate a quotation or use the episode title as the quote.** Export limits the quote to 280 characters and the metadata to 54. Share substitutes the title when there is no snippet. Preview the actual text and attribution before export, let the user select a shorter passage, and offer a “Share episode” card when no quotation is available. Check Hindi line breaks, long author names and an excerpt longer than the limit. [Sharing 299] [Sharing 304] [Quote image 62] [Quote image 81] [Quote image 91]

**A08 · P2 · File restore, podcast import and readable export have overlapping names.** Settings offers “Restore / OPML”, Library offers an RSS/OPML form, and Insights calls a Markdown export a backup. The restore handler branches on file content and can write library progress and bookmarks. Give them separate verbs and destinations, for example “Restore Cadence backup”, “Import podcast subscriptions” and “Export notes to read”. Preview the file type and import scope before applying it, and show item counts afterward. [Library 1950] [Library 2340] [Library 2428] [Library 2646] [View model 4553]

**A09 · P3 · External entry points should use the same state names as the player.** The widget shows hardcoded skip labels. Quick Settings displays “Playing” when tapping it would pause. Launcher shortcuts open Search, Downloads and Resume through separate routes. Derive labels from playback state, distinguish the current state from the available action, and verify cold start, no history and active playback across all three entry points. Keep Android’s native widget, shortcut, media and PiP conventions. [Widget 161] [Widget 169] [Widget 202] [Quick Settings 27] [Quick Settings 65] [App 419] [App 216]

**A10 · P1 · An incoming shared playlist can lose its preview immediately.** The deep-link handler sets the fetched preview and emits “open shared playlist”. The activity handles that event by closing the local playlist detail. That method also clears the new preview. Separate closing a local detail from dismissing an incoming preview, or make this one navigation transition. Verify cold and warm launches followed by Play, Save and Back. [View model 3724] [App 463] [View model 2933] [App 876]

## Component specifications

For an iOS-inspired Cadence, use a clear page title, grouped content with inset separators, a stable bottom bar, restrained transitions and one prominent action per surface. Keep the dark palette, existing typefaces, Android Back behavior, system share chooser and accessible Android touch targets. The measurements below are proposed for Cadence.

![Proposed episode rows, cover, avatar, featured video and transport touch area](cadence-card-reference.png)

### Foundation

| Role | Proposed specification |
| --- | --- |
| Color | Keep canvas #0B0B0D, group #16161A, raised surface #1E1E24 and modal surface #232329. Primary text #FFFFFF, secondary #A5A5B0 and dark ink #0B0B0D on a white action. Reserve coral for destructive actions and errors. Define one success and one warning role, each with an icon or label. Sample text against its actual background. |
| Spacing | Use 4, 8, 12, 16, 20, 24 and 32 dp. Start with 16 dp phone gutters, 24 dp on expanded layouts, 12–16 dp inside groups, 8 dp between related controls and 24 dp between sections. Grow side margins on wide screens and bound the reading column. Feed the measured bottom inset to every list. |
| Shape | Thumbnail 10 dp, input/control 12 dp, standalone card/group 18 dp, editorial hero 20 dp, sheet top 24 dp. Reserve circles for people and transport, capsules for compact filters and status. A group owns its outside corners and children share its clip. Use an inset divider between rows. |
| Type | Start with page 28/34 sp, section 20/26, hero 22/28, row 16/22, body 15/22, metadata 13/18 and tab label 12/16. The second number is line height. Use Plus Jakarta Sans for headings and Inter for controls/body. Keep existing tabular numerals for times. Normal text can wrap and component heights can grow. |
| Icons and touch | Use one outline family for common navigation and utility actions, filled marks for selected states. Most glyphs 20–24 dp. Keep an independently focusable 48 × 48 dp minimum target, including icon-only buttons, without letting adjacent targets overlap. Use an explicit action label for each. |
| Motion | Use the existing motion definitions as the starting point. A short press response or crossfade is enough for routine state changes. Reserve a larger transition for expanding the player or pushing a detail page. Provide static variants for shimmer, repeating decoration, artwork bounce and rotating transport icons. |

Keep the existing theme and design kit as the implementation entry points. Extend them with role-based shapes, content colors and states. Migrate reachable usages first. Helpers such as OshoSmartGridCard, OshoListAChapterRow and OshoSquirclePlayButton have definitions but no active screen caller in this snapshot. Editing those alone would leave the installed UI looking the same. [Theme 81] [Theme 113] [Theme 133] [Theme 149] [Design kit 2311] [Design kit 2421] [Design kit 2608]

### Cards, artwork and rows

| Component | Anatomy and behavior |
| --- | --- |
| Episode row | Use a 48–54 dp thumbnail with 10 dp corners, two title lines if needed, one metadata line and an optional progress indicator. Target 64–76 dp minimum row height and allow growth. Tap to play or resume the exact episode, make the current action clear, and expose More. Use one row in Home, Search, downloads, playlists, mixes and shared previews. Start from the shared mixed and unified rows. [Design kit 1341] [Design kit 2502] |
| Numbered chapter | Replace the thumbnail slot with an index, check or playing indicator. Preserve the text column, action alignment and touch bounds from the episode row. Distinguish unplayed, playing, paused, completed, downloaded and selected. Multi-select changes the row’s principal action to selection and exposes the count. [Series 1301] [Series 1560] |
| Grouped list card | One 18 dp mask and one background. Apply corners to the first and last visible rows only. Inset the separator to the text start so it never runs through artwork. Use for chapter lists, library folders, downloads and settings. On filtering or reorder, recompute which rows are first and last. [Home 2301] [Series 1270] [Playlist 523] |
| Series, book or playlist shelf tile | Square 1:1 cover with 10 dp corners, title below and one secondary line for creator or count. Use a 144–160 dp baseline shelf width and adapt the grid to available width. The tile opens the collection. A separate Play button starts its queue. Give a playlist collage the same outside mask. [Design kit 754] [Design kit 2987] [Library 2970] [Playlist 248] |
| Creator/channel tile | Circular avatar for a person or channel identity, name below or beside it, and a separate Follow/Following action. Tapping the avatar opens the creator. Keep a stable row width when the label changes. Use initials or a consistent silhouette when art is missing. [Library 2895] [Search 1936] [Design kit 1081] |
| Featured video and editorial card | Preserve 16:9 for video. Use a 20 dp outside radius for the feature and a consistent text scrim over busy imagery. One title, creator and primary action. For a preview card, label duration and visibly separate “Play full talk”. Use a matte around mismatched art without cropping embedded cover text. [Design kit 2851] [Design kit 3157] [Design kit 3510] [Search 1117] |
| Quick Jump and smart folder | Use a compact horizontal tile with a consistent thumbnail, two-line title and state cue such as Resume, Open mix or Downloads. Allow one column at large font sizes. Any contextual actions must also be accessible through More or an accessibility action. [Home 3554] [Library 2774] |
| Progress, badges and artwork fallback | Keep progress aligned to the text column. Indicate playing with a glyph and state, completed with a check, and downloaded with a distinct offline mark. Display an actual download percentage while working. Use “N downloaded” for partial series. Apply every overlay after the same artwork clip. Missing-image, loading and unavailable states keep their layout. [Design kit 1314] [Design kit 2232] [Library 1382] [Series 1456] |

### Navigation, selection and actions

| Component | Anatomy and behavior |
| --- | --- |
| Screen shell and tab bar | One system inset owner, title region, scroll body and measured dock. Keep Home, Search and Library selected through their detail stacks. Pair each tab’s icon, label and selection into one accessible element. Restore the prior tab’s scroll, query and nested route. [App 297] [App 551] [App 753] [App 1873] |
| Page and collection headers | Share a clear large-title and compact-title pattern, back action, optional subtitle and up to two visible utilities. Use the greeting as Home’s page title or secondary text. A collection header adds its cover, title, creator, available count/runtime and primary Play or Resume. Match what the collapsed header says with the expanded version. [Design kit 532] [Home 1373] [Search 372] [Library 550] [Series 603] [Playlist 208] [Mix 150] |
| Section header | Leading heading with an optional trailing action such as See all. Give the action its own full target and the name “See all [section]”. The destination must show the named collection and preserve return position. [Design kit 707] [Home 1875] |
| Filter chips and segmented controls | Filters in a row can scroll or wrap. Give selected filters a reliable fill/check and a clear way to remove them. A segmented control has one selected option, one container and a common height. Use for Audio/Video and mutually exclusive modes such as All/Unplayed/Downloaded. Sort opens a list with the current value checked. [Design kit 649] [Design kit 2369] [Series 2856] [Player UI 1267] |
| Primary, secondary, destructive and icon buttons | Primary action typically 48–50 dp high, 12 dp radius, white fill and dark text. Secondary uses a quiet tonal fill. Danger uses a specific verb and consequence. Support enabled, pressed, focused, disabled and working states. Keep label and touch bounds stable while loading. [Design kit 1448] [Design kit 2711] [Account 806] |
| Switch and choice row | Label, optional explanatory line and trailing state. The entire row is one switch or radio target. A disclosure row that opens another screen gets a chevron. A destructive action uses a verb. Keep these three behaviors visually distinguishable. [Library 3403] [Design kit 1711] [Video 1379] |
| Search field and text inputs | Global search can add voice, suggestions and pasted-link handling. A local filter gets Clear. Both share a 48 dp minimum field and 12 dp radius. Forms get persistent field labels, appropriate keyboard types, clear error text and Next/Done. A note supports multiple lines. Preserve input on validation failure. [Search 421] [Design kit 1504] [Library 2055] [Account 446] |
| Bottom sheet and confirmation | A 24 dp top radius, a visible handle where draggable, a named header, one scrollable body and a clear primary action. A long chooser may use a full-height sheet. Keep critical actions above the keyboard. Back, scrim tap or drag dismisses safely. A confirm action describes the affected object and count. [Design kit 1645] [Design kit 1776] [Account 1028] |
| Toast, banner and Undo | Use an inline error for a failing field or media item, a persistent banner for offline state, and one accessible snackbar for a successful reversible action. Anchor it to the visible surface. Respect extended reading time and announce the result without stealing focus. [App 382] [App 410] [Design kit 1917] [Design kit 2067] |

### Playback and supporting features

| Component | Anatomy and behavior |
| --- | --- |
| Mini player | Artwork, episode/title, compact progress and one named Play/Pause target. Tapping the main area opens the full player. Keep Rewind and bookmark reachable without learning a long press. Allocate dock space from its measured height, including the optional larger video. [Player UI 379] [Player UI 525] [Player UI 614] [Player UI 719] |
| Expanded player and seek | Artwork/video, title and creator, seek/time, then transport in stable positions. Use a 60–64 dp main Play/Pause button. Read skip values from settings. Put secondary tools in a labeled row or More. The scrubber exposes range, adjustable value and time. Match states in mini, expanded, Focus and Android system controls. [Player UI 1615] [Player UI 1785] [Player UI 2441] [Player UI 2703] |
| Queue, history and reorder | Separate Now playing, Up next and Recommendations. Expose queue position, source and manual additions. Offer the same move and remove actions via a handle, buttons or accessibility actions. After editing, restore focus to the moved item and persist the intended queue or history change. [Player UI 4355] [Player UI 4644] [Player UI 4753] [Player UI 4857] |
| Sleep, speed, loop and chapters | A single labeled value opens each setting. Speed has one set of values and custom state if supported. Sleep distinguishes countdown, chapter end and talk end. Loop exposes A, B and Clear. For chapters, show current chapter, its start and selected state, and seek by its ID/time. [Player UI 1628] [Player UI 2068] [Player UI 3447] [Player UI 3484] [Player UI 5170] |
| Audio quality and output | Group output device, spoken-audio enhancements, headphone profile, EQ and language. Indicate automatic, custom and unavailable states. Use the same preset names and slider values in the player and Settings and show which settings apply to this series or device. [Player UI 3658] [Player UI 3795] [Player UI 4104] [Player UI 4235] [Series 2605] |
| Video, fullscreen and PiP | Share caption and seek state, show only applicable quality/output options, and preserve the chosen fit and caption preferences between orientations. Accessible visible controls cover play, seek, quality, captions, fullscreen and exit. Keep Android’s native PiP actions in sync. Test control timeout with TalkBack. [Video 161] [Video 496] [Video 1005] [Video 1248] [Video 1345] |
| Transcript, bookmark and quote | A Transcript destination with loading, available, unavailable and retry states. The active line follows playback, switching to manual scrolling or Find pauses following, and Return to current line resumes. Capture bookmark time once. A quote shows exact text, attribution and timestamp before sharing. [Transcript 73] [Transcript 137] [Transcript 302] [Player UI 4312] [Sharing 299] |
| Download and storage row | Model available, queued, downloading with progress, canceling, saved, failed/retry and removing. Show source and size where known. A tap on Downloaded should disclose options or clearly say Remove. For batches, show count and scope. Keep audio and video files distinct. [Series 1456] [Series 2440] [Library 1317] [Library 1392] [Player UI 3636] |
| Account, onboarding and import | Fields keep their labels and drafts. Topic cards can grow. Primary actions have one verb and an explicit result. Decisions about sync, replace, restore, sharing or import show account, data scope and recovery before committing. Keep guest and offline paths usable. [Account 413] [Account 1024] [Onboarding 249] [Library 2337] [Sharing 331] |
| Loading, empty, offline and failure | A skeleton should reflect the destination layout. For first use show what can be added. For no matches offer Clear filters. For offline explain what is available. For a failed load retain existing content and add Retry in context. For unavailable media preserve the saved item and explain why Play is unavailable. [Design kit 334] [Design kit 1582] [Home 2417] [Search 2194] [Library 1382] [Mix 270] |

Implementation references · [Apple layout guidance](https://developer.apple.com/design/human-interface-guidelines/layout), [Apple tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars), [Android accessibility in Compose](https://developer.android.com/develop/ui/compose/accessibility/api-defaults), [WCAG text contrast](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html).

## Delivery and verification

### Recommended order

1. **Correct the outcomes users would notice even with perfect visuals.** Start with the cloud merge and replace choice (A01), the shared-playlist link (A10), playlist identity and index handling (D01–D03), the detail stack (G01), caption and seek settings (P01, P05), bookmarks (P03) and transcript access (S04). These have precise before/after checks below.
2. **Make a small, reusable foundation.** Fix text and action contrast, accessible naming, touch bounds, spacing, shapes and safe insets. Build the episode row, collection tile, choice control, field, sheet and feedback presenter using the existing theme and design kit. Use one playable episode and one collection in each tab as the first comparison.
3. **Migrate by listening journey.** Start on Home, find the same item in Search, save it to Library, open its detail, play it, bookmark it and share it. The same object should retain its identity, progress, download state and action names all the way through. Then migrate remaining editorial shelves, settings and first-run views.
4. **Verify the device-dependent details.** Check touch and screen-reader behavior, Android Back, scroll and keyboard, rotation, system media controls, network failure and real catalog artwork. Finish motion and visual polish after these checks pass.

### Acceptance checks on a device

These walkthroughs have not been executed. Use a disposable account and test data for merge, restore and removal cases.

| Journey | Pass condition |
| --- | --- |
| First run and account | Guest can start listening. Invalid email/password focuses the affected field. Rotating during onboarding preserves choices. Dismissing merge leaves both data sets alone. A failed cloud pull preserves the phone copy. |
| Home discovery | Set a language plus a topic and see both selections. Hide and restore one shelf. A 50-minute episode is excluded by a 25-minute filter. A recommended talk, series and mix each announce their actual tap action. |
| Search and filters | Type, use voice or paste a link. Preview plays a clip and Play full talk starts the episode. Counts, filtering and sort match known durations or episode counts across local and remote hits. Simulated service failure offers Retry. Clear and Back have distinct results. |
| Saved library | Save, follow, pin and bookmark the same material. Each appears in the intended collection. Test empty, populated and filtered-to-zero in all six sections. Grid and sort controls appear only where supported. |
| Download and storage | Download, cancel, retry and remove one item, then a group. Two same-named series remain separate. Test partial downloads, airplane mode and a filtered Downloads list. Storage reports the same scope and sizes as the removal confirmation. |
| Playlist creation and edits | Create, rename, add, toggle membership, duplicate and delete. With tracks A/B/C, filter to C and play it. Reorder with a filter or sort active. Playback and order follow the selected IDs. Undo removal restores the correct item and place. |
| Detail and navigation | Open a series from Playlist, then a related series and a creator. Back restores each previous destination and list position. Tap Explore All from Search and reach the advertised catalog. Android predictive Back previews the visible destination. |
| Listening and queue | Start a playlist and open an overlapping mix. Only the active queue’s hero says Pause. Insert Play next, reorder without drag, remove, clear queue history and reopen. Check with a single-item queue and an empty recommendation feed. |
| Bookmark and transcript | Start playback, open Bookmark at 12:10, type for 20 seconds and save. It returns to 12:10. Find a rare late transcript line, clear Find and resume following. Delete a bookmark from Library and from the player and verify the same Undo. |
| Advanced playback | Select each offered speed through both menus. Set and clear A–B repeat. Test sleep presets, custom minutes, end of chapter, end of talk and Focus chime. Change route, language, clarity and a headphone EQ preset. The current value should be visible in every entry point. |
| Video, captions and Android surfaces | Configure nondefault skip intervals. Compare audio, portrait video, fullscreen, Focus, widget and PiP announcements and actual jumps. Toggle captions, change size, rotate, switch talks and test PiP enabled, disabled and paused. |
| Share and import | Open a shared playlist with the app closed and with a playlist already open. Test a 25-track share with and without cloud, save from its preview, open a timestamp link and share a long Hindi quote. Verify the exact count, time and text. |
| Responsive layout and accessibility | Check a compact phone around 360 dp, a larger phone, landscape and a tablet or foldable at 600 dp or wider. Try normal and 200% text, TalkBack, switch/keyboard navigation, reduced motion, gesture and three-button navigation. Inspect real hit bounds, contrast over artwork, focus order and the last action above the dock and keyboard. |
| System entry and interruptions | Open Resume, Search and Downloads from launcher shortcuts. Test notification and widget with no history, paused and playing. Interrupt playback, disconnect audio, return from the system chooser and check that focus and playback context recover. |

The first redesign milestone is a vertical slice through **Home → Search → Library → Now Playing**. Use the same item in all four views and compare its artwork mask, title, play action, saved/download status, bookmark time and Back behavior. This gives the team one repeatable check before it rolls the changes out to every shelf and screen.

[Home 3560]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:3560>
[Design kit 2569]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2569>
[Search 1126]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1126>
[Search 2641]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2641>
[Playlist 632]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:632>
[Player UI 2761]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2761>
[Design kit 3014]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:3014>
[Design kit 3176]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:3176>
[Search 1855]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1855>
[Search 1540]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1540>
[Library 2991]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2991>
[Library 3021]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:3021>
[Home 1265]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1265>
[Home 1288]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1288>
[Search 2301]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2301>
[Design kit 662]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:662>
[Design kit 2762]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2762>
[Home 1428]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1428>
[Search 1128]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1128>
[Search 1216]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1216>
[Player UI 539]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:539>
[Playback 3109]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/player/PlayerController.kt:3109>
[Playlist 994]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:994>
[App 600]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:600>
[App 670]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:670>
[App 692]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:692>
[App 484]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:484>
[App 753]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:753>
[App 1879]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1879>
[App 1926]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1926>
[Home 1358]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1358>
[Search 1741]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1741>
[Library 711]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:711>
[Playlist 202]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:202>
[Mix 144]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:144>
[App 1392]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1392>
[Series 572]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:572>
[App 707]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:707>
[Theme 47]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/theme/Theme.kt:47>
[Theme 103]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/theme/Theme.kt:103>
[Theme 246]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/theme/Theme.kt:246>
[Search 451]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:451>
[App 1908]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1908>
[Design kit 1466]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1466>
[Theme 149]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/theme/Theme.kt:149>
[Home 1382]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1382>
[Search 381]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:381>
[Library 550]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:550>
[Design kit 1384]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1384>
[Search 1174]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1174>
[Design kit 3005]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:3005>
[Design kit 777]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:777>
[Library 2896]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2896>
[Search 1214]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1214>
[Design kit 2572]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2572>
[Design kit 2580]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2580>
[Home 3508]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:3508>
[Design kit 603]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:603>
[Home 1264]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1264>
[Search 581]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:581>
[Design kit 677]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:677>
[Design kit 2369]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2369>
[Player UI 1277]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1277>
[Design kit 1448]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1448>
[Design kit 2711]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2711>
[Playlist 318]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:318>
[Mix 242]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:242>
[Sharing 267]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:267>
[Sharing 289]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:289>
[Design kit 1645]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1645>
[Design kit 1669]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1669>
[Design kit 2188]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2188>
[Series 2413]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2413>
[Player UI 3485]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3485>
[Home 2806]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2806>
[App 391]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:391>
[App 410]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:410>
[App 700]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:700>
[App 774]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:774>
[Design kit 1917]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1917>
[Home 505]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:505>
[Search 1527]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1527>
[Onboarding 96]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/OnboardingScreen.kt:96>
[Onboarding 264]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/OnboardingScreen.kt:264>
[Library 1285]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1285>
[Playlist 305]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:305>
[Design kit 1833]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1833>
[Design kit 1893]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1893>
[Home 2362]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2362>
[Series 1279]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1279>
[Mix 322]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:322>
[Playlist 628]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:628>
[View model 2844]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2844>
[App 1897]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1897>
[Player UI 2422]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2422>
[Player UI 2774]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2774>
[Player UI 5402]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:5402>
[Account 738]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:738>
[Home 1194]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1194>
[Library 575]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:575>
[Design kit 2102]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2102>
[View model 1658]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:1658>
[Search 335]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:335>
[Search 2026]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2026>
[Library 728]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:728>
[Design kit 1764]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1764>
[Home 3040]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:3040>
[Player UI 2433]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2433>
[Home 1426]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1426>
[Home 1437]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1437>
[Home 3554]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:3554>
[Home 1059]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1059>
[Home 2284]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2284>
[Home 1209]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1209>
[Home 1263]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1263>
[Home 1286]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1286>
[Home 3249]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:3249>
[Home 1870]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1870>
[Home 1874]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1874>
[Home 1894]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1894>
[Home 1900]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1900>
[Home 2586]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2586>
[Home 2737]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2737>
[Home 1449]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1449>
[Home 1510]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1510>
[Home 1544]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1544>
[Home 1707]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1707>
[Home 2214]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2214>
[Home 2578]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2578>
[Home 2594]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2594>
[Home 2702]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2702>
[Home 2714]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2714>
[Home 1226]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1226>
[Home 3494]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:3494>
[Home 3513]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:3513>
[Home 2782]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2782>
[Home 2961]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2961>
[Home 1450]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1450>
[Home 1545]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1545>
[Home 1709]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1709>
[Home 2216]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2216>
[Home 2618]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2618>
[Home 2440]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2440>
[Home 2446]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2446>
[Home 2458]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2458>
[Home 2479]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2479>
[Home 2503]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2503>
[Search 613]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:613>
[Search 629]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:629>
[Search 1689]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1689>
[Search 1694]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1694>
[Search 1704]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1704>
[Search 2328]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2328>
[View model 1881]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:1881>
[View model 1989]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:1989>
[View model 2042]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2042>
[Search 1108]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1108>
[View model 1746]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:1746>
[Search 2214]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2214>
[Player UI 990]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:990>
[Player UI 1266]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1266>
[Player UI 1432]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1432>
[Transcript 73]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/SyncedTranscriptView.kt:73>
[View model 2006]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2006>
[View model 2017]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2017>
[View model 2041]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2041>
[Search 2194]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2194>
[Search 272]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:272>
[Search 398]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:398>
[Search 2219]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2219>
[Search 2354]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2354>
[App 1088]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1088>
[Search 2041]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2041>
[Search 2633]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2633>
[View model 1818]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:1818>
[Search 1936]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1936>
[Search 1954]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1954>
[Search 2626]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2626>
[Search 2657]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2657>
[Search 1436]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1436>
[Search 1451]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1451>
[Search 1504]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1504>
[Search 1513]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1513>
[Search 1794]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1794>
[Search 2470]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:2470>
[Search 728]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:728>
[Search 978]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:978>
[View model 2097]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2097>
[Search 1626]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1626>
[Search 1646]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1646>
[App 587]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:587>
[Home 433]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:433>
[Home 2257]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2257>
[Home 2399]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2399>
[Library 168]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:168>
[Library 375]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:375>
[Library 394]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:394>
[Library 420]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:420>
[Library 488]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:488>
[Library 637]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:637>
[Library 879]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:879>
[Library 1068]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1068>
[Library 741]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:741>
[Library 752]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:752>
[Library 778]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:778>
[Library 915]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:915>
[Library 1057]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1057>
[Library 1382]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1382>
[Library 1539]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1539>
[Library 496]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:496>
[Library 541]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:541>
[Library 1392]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1392>
[Library 2135]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2135>
[Library 1510]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1510>
[Library 1943]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1943>
[Library 2324]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2324>
[Series 2488]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2488>
[Playlist 1033]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:1033>
[View model 3263]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:3263>
[Library 284]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:284>
[Library 818]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:818>
[Library 1055]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1055>
[Library 1188]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1188>
[Library 1543]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1543>
[Library 2040]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2040>
[Library 2308]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2308>
[Library 2187]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2187>
[Library 2251]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2251>
[Playlist 840]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:840>
[Design kit 1504]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1504>
[Design kit 1527]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1527>
[Design kit 1554]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1554>
[Library 2337]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2337>
[Library 2364]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2364>
[View model 2644]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2644>
[View model 2657]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2657>
[View model 2699]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2699>
[Library 596]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:596>
[Library 604]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:604>
[Library 669]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:669>
[Library 1693]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1693>
[Library 1950]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1950>
[Library 3409]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:3409>
[Library 3421]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:3421>
[Sharing 185]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:185>
[Sharing 206]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:206>
[Video 1500]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:1500>
[Video 1526]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:1526>
[Library 495]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:495>
[Library 1284]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1284>
[Library 1293]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1293>
[Library 1305]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1305>
[App 1302]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1302>
[Library 366]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:366>
[Library 372]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:372>
[Library 992]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:992>
[Library 1040]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1040>
[Playlist 166]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:166>
[Playlist 501]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:501>
[Playlist 640]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:640>
[App 1563]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1563>
[View model 3389]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:3389>
[Playlist 403]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:403>
[Playlist 564]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:564>
[Playlist 578]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:578>
[App 1568]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1568>
[View model 3363]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:3363>
[Player UI 4753]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4753>
[Playlist 150]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:150>
[Library 757]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:757>
[App 1239]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1239>
[App 1484]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1484>
[View model 3404]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:3404>
[Playback 1572]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/player/PlayerController.kt:1572>
[Mix 106]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:106>
[App 1594]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1594>
[Playlist 310]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:310>
[Playlist 327]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:327>
[Mix 234]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:234>
[Mix 250]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:250>
[Mix 274]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:274>
[Series 459]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:459>
[Series 1270]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1270>
[Series 1445]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1445>
[Series 1518]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1518>
[Series 1543]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1543>
[Series 1560]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1560>
[Series 1687]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1687>
[Series 1745]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1745>
[Series 578]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:578>
[Series 591]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:591>
[Series 3015]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:3015>
[Series 2401]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2401>
[Series 2419]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2419>
[View model 2762]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2762>
[Series 2290]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2290>
[Series 2294]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2294>
[Series 2297]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2297>
[Track picker 71]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/PlaylistAddTracksSheet.kt:71>
[Track picker 80]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/PlaylistAddTracksSheet.kt:80>
[Track picker 93]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/PlaylistAddTracksSheet.kt:93>
[Track picker 137]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/PlaylistAddTracksSheet.kt:137>
[Track picker 167]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/PlaylistAddTracksSheet.kt:167>
[Track picker 205]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/PlaylistAddTracksSheet.kt:205>
[Playlist 557]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:557>
[Playlist 616]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:616>
[Playlist 1020]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:1020>
[View model 3352]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:3352>
[Series 616]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:616>
[Series 623]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:623>
[Series 793]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:793>
[Playlist 236]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:236>
[Mix 176]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:176>
[Library 2490]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2490>
[Playback 2227]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/player/PlayerController.kt:2227>
[Player UI 2488]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2488>
[Video 237]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:237>
[Video 625]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:625>
[Video 1080]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:1080>
[Widget 161]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/widget/OshoWidgetProvider.kt:161>
[App 216]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:216>
[Design kit 423]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:423>
[Design kit 434]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:434>
[Player UI 753]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:753>
[Player UI 2441]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2441>
[Player UI 2760]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2760>
[Player UI 5769]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:5769>
[Player UI 4312]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4312>
[Player UI 4343]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4343>
[App 1767]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1767>
[App 1308]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1308>
[App 1768]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1768>
[Player UI 3430]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3430>
[View model 2826]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2826>
[Player UI 999]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:999>
[Player UI 1078]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1078>
[Video 385]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:385>
[Video 525]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:525>
[Video 583]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:583>
[Video 726]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:726>
[App 1729]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1729>
[Video 1009]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:1009>
[App 225]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:225>
[App 361]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:361>
[App 367]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:367>
[Player UI 1661]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1661>
[Player UI 3448]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3448>
[Player UI 2241]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2241>
[Player UI 3493]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3493>
[Player UI 4381]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4381>
[Player UI 5599]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:5599>
[Player UI 4355]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4355>
[Player UI 4394]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4394>
[Player UI 4499]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4499>
[Player UI 4513]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4513>
[Player UI 2068]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2068>
[Player UI 2106]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2106>
[Player UI 3706]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3706>
[Player UI 567]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:567>
[Player UI 592]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:592>
[Player UI 727]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:727>
[Player UI 1034]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1034>
[Video 231]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:231>
[Video 262]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:262>
[Video 273]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:273>
[Player UI 2502]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2502>
[Player UI 3658]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3658>
[Player UI 3716]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3716>
[Player UI 3725]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3725>
[Player UI 3803]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3803>
[Player UI 3830]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3830>
[Player UI 3986]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3986>
[Transcript 137]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/SyncedTranscriptView.kt:137>
[Transcript 302]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/SyncedTranscriptView.kt:302>
[Transcript 316]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/SyncedTranscriptView.kt:316>
[Transcript 345]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/SyncedTranscriptView.kt:345>
[Transcript 421]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/SyncedTranscriptView.kt:421>
[App 1727]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1727>
[Player UI 897]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:897>
[Player UI 3636]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3636>
[App 1780]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1780>
[View model 4215]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:4215>
[Player UI 1620]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1620>
[Player UI 1785]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1785>
[Player UI 1803]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1803>
[Video 1098]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:1098>
[Player UI 5414]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:5414>
[Player UI 5635]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:5635>
[Player UI 5812]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:5812>
[Player UI 5832]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:5832>
[Player UI 5847]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:5847>
[App 399]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:399>
[Player UI 2661]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2661>
[Player UI 2685]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2685>
[Playback 2097]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/player/PlayerController.kt:2097>
[Account 1028]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:1028>
[Account 1040]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:1040>
[Account 1052]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:1052>
[App 870]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:870>
[View model 596]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:596>
[Account 157]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:157>
[Account 193]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:193>
[Account 497]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:497>
[Account 517]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:517>
[Account 631]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:631>
[Account 682]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:682>
[Account 957]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:957>
[Onboarding 89]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/OnboardingScreen.kt:89>
[Onboarding 127]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/OnboardingScreen.kt:127>
[Onboarding 210]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/OnboardingScreen.kt:210>
[Onboarding 281]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/OnboardingScreen.kt:281>
[Onboarding 391]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/OnboardingScreen.kt:391>
[Account 250]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:250>
[Account 259]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:259>
[Account 354]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:354>
[Account 398]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:398>
[Sharing 215]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:215>
[Sharing 264]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:264>
[Sharing 285]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:285>
[View model 2999]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2999>
[Sharing 86]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:86>
[View model 3006]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:3006>
[Share link 216]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/util/ShareLinkBuilder.kt:216>
[Sharing 342]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:342>
[Sharing 299]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:299>
[Sharing 304]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:304>
[Quote image 62]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/util/QuoteCardSharer.kt:62>
[Quote image 81]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/util/QuoteCardSharer.kt:81>
[Quote image 91]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/util/QuoteCardSharer.kt:91>
[Library 2340]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2340>
[Library 2428]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2428>
[Library 2646]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2646>
[View model 4553]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:4553>
[Widget 169]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/widget/OshoWidgetProvider.kt:169>
[Widget 202]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/widget/OshoWidgetProvider.kt:202>
[Quick Settings 27]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/player/ResumeTileService.kt:27>
[Quick Settings 65]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/player/ResumeTileService.kt:65>
[App 419]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:419>
[View model 3724]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:3724>
[App 463]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:463>
[View model 2933]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/viewmodel/MainViewModel.kt:2933>
[App 876]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:876>
[Theme 81]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/theme/Theme.kt:81>
[Theme 113]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/theme/Theme.kt:113>
[Theme 133]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/theme/Theme.kt:133>
[Design kit 2311]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2311>
[Design kit 2421]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2421>
[Design kit 2608]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2608>
[Design kit 1341]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1341>
[Design kit 2502]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2502>
[Series 1301]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1301>
[Home 2301]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2301>
[Playlist 523]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:523>
[Design kit 754]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:754>
[Design kit 2987]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2987>
[Library 2970]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2970>
[Playlist 248]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:248>
[Library 2895]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2895>
[Design kit 1081]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1081>
[Design kit 2851]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2851>
[Design kit 3157]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:3157>
[Design kit 3510]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:3510>
[Search 1117]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:1117>
[Library 2774]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2774>
[Design kit 1314]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1314>
[Design kit 2232]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2232>
[Series 1456]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:1456>
[App 297]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:297>
[App 551]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:551>
[App 1873]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:1873>
[Design kit 532]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:532>
[Home 1373]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1373>
[Search 372]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:372>
[Series 603]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:603>
[Playlist 208]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/PlaylistDetailScreen.kt:208>
[Mix 150]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:150>
[Design kit 707]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:707>
[Home 1875]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:1875>
[Design kit 649]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:649>
[Series 2856]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2856>
[Player UI 1267]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1267>
[Account 806]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:806>
[Library 3403]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:3403>
[Design kit 1711]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1711>
[Video 1379]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:1379>
[Search 421]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SearchScreen.kt:421>
[Library 2055]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:2055>
[Account 446]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:446>
[Design kit 1776]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1776>
[App 382]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/MainActivity.kt:382>
[Design kit 2067]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:2067>
[Player UI 379]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:379>
[Player UI 525]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:525>
[Player UI 614]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:614>
[Player UI 719]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:719>
[Player UI 1615]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1615>
[Player UI 2703]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:2703>
[Player UI 4644]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4644>
[Player UI 4857]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4857>
[Player UI 1628]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:1628>
[Player UI 3447]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3447>
[Player UI 3484]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3484>
[Player UI 5170]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:5170>
[Player UI 3795]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:3795>
[Player UI 4104]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4104>
[Player UI 4235]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/MiniPlayerAndSheet.kt:4235>
[Series 2605]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2605>
[Video 161]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:161>
[Video 496]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:496>
[Video 1005]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:1005>
[Video 1248]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:1248>
[Video 1345]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/VideoPlayerSurface.kt:1345>
[Series 2440]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/SeriesDetailScreen.kt:2440>
[Library 1317]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/LibraryScreen.kt:1317>
[Account 413]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:413>
[Account 1024]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/AuthScreens.kt:1024>
[Onboarding 249]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/OnboardingScreen.kt:249>
[Sharing 331]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoShareSheet.kt:331>
[Design kit 334]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:334>
[Design kit 1582]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/components/OshoDesignKit.kt:1582>
[Home 2417]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/HomeScreen.kt:2417>
[Mix 270]: <C:/Users/perso/Downloads/self/osho-player/app/src/main/java/com/oshostream/app/ui/screens/MixDetailScreen.kt:270>
