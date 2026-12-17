# Part 1 Audit Report: UI Cohesion, Design Tokens, Card System & Formatting

This report inventories every verified visual, token, layout, formatting, and dead-code defect across the Android UI layer (`ui/design/`, `HomeScreen.kt`, `HomeListeningJournal.kt`, `HomeModeCards.kt`, `CadenceShelfCard.kt`, `CadenceArtwork.kt`, `OshoDesignKit.kt`, `LibraryScreen.kt`, `SeriesDetailScreen.kt`, `SearchScreen.kt`, `MiniPlayerAndSheet.kt`, and `VideoPlayerSurface.kt`) and defines the exact Part 1 unification fixes.

---

## Executive Diagnosis: Why the App Feels Fragmented
1. **Ten competing card styles across 13+ sections on Home** (`HomeScreen.kt:1905-2599`): Bordered cards (`HomePodcastDropCard`, `HomeDiscourseTalkCard`, `HomeJournalPathCard`), borderless cards (`CadenceShelfCard`, `HomeBookCoverCard`, `HomeJournalVideoCard`), transparent rows, and `surface1` rows stack back-to-back with 4 aspect ratios (`1:1`, `16:9`, `2:3`, circles).
2. **Design token drift across screens** (`ui/design/`): Hardcoded corner radii (`4/6/7/9/10/14/16/20.dp`), 8 border widths (`0.5..1.5.dp`), fractional font sizes (`8.5..16.5.sp`), squircle vs pill CTAs, and `MaterialTheme` static color/typography lookup in `CadenceTheme.kt`.
3. **Inconsistent text, duration & metadata grammar**: Half the Home/Sheet/Series/Queue rows show `"16:42"` (`durationText`) while others show `"1h 12m"` (`formatMediaDuration`), many skip `DisplayMetaFormatter.sanitizeTitle()`, and raw emojis (`⏱`, `→`, `›`, `↑`, `↓`, `▶▶`) appear inside labels.
4. **Bookshelf framing bug**: `HomeBookCoverCard` + `CadenceMediaAspectFrame` treats OpenLibrary portrait `2:3` book covers under `yts:` as `16:9` (`isLandscapeVideoMedia` returns `true` for `YOUTUBE_VIDEO`), cropping portrait covers horizontally inside a `2:3` box—while shrinking `16:9` YouTube thumbnails into tiny inner boxes with thick vertical matte bars.
5. **Stacked double hairlines**: `HomePodcastDropCard` and `HomeDiscourseTalkCard` draw both an outer card border and an inner `CadenceMediaAspectFrame(showHairline = true)` border, creating double lines on 3 sides and an inner horizontal seam.
6. **Dead code & lost Home picks**: `HomeScreen.kt` still keeps `home_listening_journal_enabled` + a ~1,150-line unreachable legacy `else` branch (`2646-3798`), plus `quickJumpItems` whose `dedupeSeriesSlugs` / `dedupeEpisodeSlugs` exclude up to 8 top items from `Featured today` even though `QuickJumpTile` never renders! `LibraryScreen.kt` keeps dead `savedSubFilter` state (`314, 406-416`) and mixes 3 incompatible row types inside `Shows & Books`.

---

## Verified Defect Inventory

### A. Design Token Layer (`ui/design/`)
* **`CadenceColors.kt`**: `Neutral400` (`:16`) and `Neutral200` (`:17`) share `0xFF8E8E9A` (collapsing `textSecondary` vs `textMuted`); `Neutral50`/`Neutral100` (`:18-19`) duplicate `0xFFF5F5F7`; `scrim` (`:54`) hardcodes `Color(0xCC0B0B0D)` instead of `Neutral950.copy(alpha = 0.80f)`.
* **`CadenceTypography.kt`**: `microLabel` (`:86`) bakes `color = CadencePalette.BlueAccent`; `chipLabel` (`:113`) uses fractional `12.5.sp`.
* **`CadenceShape.kt`**: Missing canonical hairline (`0.75.dp`) and active-border (`1.25.dp`) stroke tokens.
* **`CadenceTheme.kt`**: `CadenceMaterialDarkColors` (`:42-58`) and `CadenceMaterialTypography` (`:60-72`) ignore the runtime `colors`/`typography` parameters passed to `CadenceThemeProvider` (`:76-77`).

### B. Dead Legacy Home UI & DesignKit Bloat
* `HomeScreen.kt:1468-1470`: `home_listening_journal_enabled` is never written to `false` anywhere in app code, preferences, or tests; `:2646-3798` is unreachable.
* Unused / legacy-only Home symbols & `OshoDesignKit.kt` widgets (`0` callers outside dead branch): `QuickJumpTile` (`4929-5012`), `SpotlightSplitCard` (`5015-5127`), `HeaderSquircleButton` (`4901-4925`), `HomeLoadingSkeleton` (`5130-5132`), `formatLanguageLabel` (`5205-5217`), `SeriesCatalogRow` (`5244-5263`), `CadenceNewReleaseSpotlightCard`, `ObsidianMixCoverTile`, `CadenceTintedHighlightCard`, `CadenceEpisodeSpotlightCard`, `CadenceUniformMediaCard`, `CadenceExpandDiscoveryCard`, `OshoSpotlightHeroCard`, `OshoTrendingEpisodeCard`, `OshoSquirclePlayButton`, `OshoSmartGridCard`. *(Note: `OshoListBMixedRow` is still used by `MixDetailScreen.kt`, `PlaylistDetailScreen.kt`, `OshoShareSheet.kt` and stays intact while fixing its `8.dp` squircle play button & `44.dp` icon touch target.)*
* `HomeScreen.kt:649-913`: `quickJumpItems`, `mixedGridItems`, `spotlightItems`, and `dedupeSeriesSlugs`/`dedupeEpisodeSlugs`/`dedupeTitleKeys` actively hide top episodes/series from Listening Journal Hero & shelves.

### C. Formatting, Labels & Bookshelf Frame Defects
* **Raw `durationText` instead of `formatMediaDuration` (`1h 12m`)**: `HomeScreen.kt:2127, 3843, 3867`, `SeriesDetailScreen.kt:1294, 1544`, `SearchScreen.kt:2690`, `MiniPlayerAndSheet.kt:3651, 3696, 3846, 4130, 4418-4424`.
* **Missing `DisplayMetaFormatter.sanitizeTitle()`**: `OshoUnifiedMediaRow` (`OshoDesignKit.kt:1245`), `CadenceShelfCard` (`CadenceShelfCard.kt:56, 153`), `HomeJournalPathCard` (`HomeListeningJournal.kt:211`), `HomeJournalVideoCard` (`269`), `HomeJournalBridgeRow` (`341`), `HomeScreen.kt:1922, 2126, 2185, 2236, 2466, 3842, 3866, 3889, 3963`, `LibraryScreen.kt` collection/download/moment rows, `SeriesDetailScreen.kt` top bar/modals, `SearchScreen.kt` preview/top/channel titles, `MiniPlayerAndSheet.kt` & `VideoPlayerSurface.kt`.
* **Raw emojis & glyphs**: `MiniPlayerAndSheet.kt:676-678` (`⏱`), `VideoPlayerSurface.kt:354` (`▶▶`), `LibraryScreen.kt:637, 1273, 2787, 3389` (`↑`/`↓`/`→`), `SeriesDetailScreen.kt:670, 2351, 2645` (`›`/`→`).
* **Conflicting `"Save"` vs `"Follow"`**: `HomeScreen.kt` (`2029, 2083, 3885-3922`) and `LibraryScreen.kt:1186, 2038` label `saved_series` `"Save"`, whereas `SeriesDetailScreen.kt:828-832` and `MiniPlayerAndSheet.kt:4346` label it `"Follow"` / `"Following"`.
* **`Bookshelf` & card borders**: `CadenceArtwork.kt:152-217` (`CadenceMediaAspectFrame`) misclassifies `covers.openlibrary.org` covers as `16:9` landscape under `yts:` slugs; `HomeDiscourseTalkCard` & `HomePodcastDropCard` stack double hairlines.

### D. Cross-Screen Radii, Borders, Touch Targets & Library Dead State
* **Off-scale CTA button**: `OshoPrimaryButton` (`OshoDesignKit.kt:2490`) uses `RoundedCornerShape(14.dp)` instead of `CadenceTheme.shapes.pill`.
* **`LibraryScreen.kt`**: dead `savedSubFilter` (`314, 406-416`), 3 incompatible row layouts inside `Shows & Books`, missing `"Followed Shows"` chip, and `20-36.dp` (`< 48.dp`) touch targets (`623-683, 959-966, 1003, 1335, 1443, 1518, 1630-1650, 1799-1957, 2269, 2475, 2928, 3395`).
* **`SeriesDetailScreen.kt`**, **`SearchScreen.kt`**, **`MiniPlayerAndSheet.kt`**, **`VideoPlayerSurface.kt`**: `< 48.dp` touch targets on action icon buttons/chips, off-scale `6.dp`/`9.dp`/`10.dp`/`14.dp`/`20.dp` radii and fractional font sizes.

---

## Part 1 Execution Plan
1. Fix design tokens (`CadenceColors`, `CadenceTypography`, `CadenceShape`, `CadenceTheme`) so semantic surfaces, muted text, hairline borders, and Material 3 theme overrides work cleanly.
2. Delete dead legacy Home branch & unused composables (`HomeScreen.kt`, `OshoDesignKit.kt`), reclaim `dedupe*` items, fix double card borders (`HomeModeCards.kt`), fix Bookshelf `OpenLibrary` portrait classification (`CadenceArtwork.kt`), and trim `For you` Home clutter into a clear 6–7 section cadence.
3. Enforce `formatMediaDuration` + `DisplayMetaFormatter.sanitizeTitle()` + canonical delimiters (`  ·  `) across all active rows/sheets/queues/headers, replace raw `⏱`/`→`/`›`/`↑↓` glyphs with icons, and standardize `"Follow"` for channels/shows/series vs `"Listen Later"` for episodes.
4. Remove dead `savedSubFilter` in `LibraryScreen.kt`, add **`Followed Shows`** filtering, unify card/button shapes (`OshoPrimaryButton` -> pill, `OshoListBMixedRow` -> circular play + `48.dp` target), and bring interactive controls across `LibraryScreen`, `SeriesDetailScreen`, `SearchScreen`, `MiniPlayerAndSheet`, and `VideoPlayerSurface` to `>= 48.dp` minimum touch targets using `CadenceTheme` tokens.
