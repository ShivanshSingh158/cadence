# Cadence Home Modes & Personalization Plan

## 1. Objective & Domain Walls

Cadence Home has five top-level discovery controls: **For you (`all`)**, **Discourses (`osho`)**, **Podcasts (`channels`)**, **Books (`books`)**, and **Topics + Language (`selectedHomeGenre`, `langFilter`)**.

Previously, these tabs filtered mostly by URL/source prefix (`OSHO_WORLD` vs `YOUTUBE_*`), which caused three systematic failures:
1. **Discourses** dropped valid YouTube Osho/spiritual discourse recommendations while allowing non-discourse podcasts into shared spotlight/episode slots.
2. **Podcasts** mixed audiobook channels, monologue/lecture channels, and old audiobook search queries (e.g. classic Hindi novel audiobooks) into trending podcasts, while treating a 2-year-old video with a date string identically to today's upload.
3. **Books** re-sorted curated and discovered books purely by `imageUrl.isNotBlank()`, overriding user-preference ranking and showing mixed shelves without dedicated preference/language organization.

To eliminate cross-contamination and YouTube clickbait/jargon, Cadence enforces **three strict domain walls**:

| Mode | Content Allowed | Strictly Excluded | Primary Signals |
|---|---|---|---|
| **Discourses (`osho`)** | Complete Osho discourse archive (`OSHO_WORLD`) + verified YouTube Osho & contemplative spiritual/philosophical discourses (e.g. Osho Hindi/English talks, Advaita/Zen/Upanishad/Krishnamurti discourses) | Generic entertainment/tech/news podcasts, audiobooks, shorts (<6m), reaction/hype/clickbait, horoscopes/astrology/soap-opera clips | User philosophy genre affinity (`meditation_zen`, `advaita_vedanta`, `buddha_dharma`, `love_relationships`, `psychology_mind`), Hindi/English ratio, series continuity |
| **Podcasts (`channels`)** | Dedicated **podcaster channels** (`ChannelRole.PODCASTER`) and newly uploaded long-form episodes/conversations in **Hindi & English** + followed RSS/YouTube podcasts | Audiobooks, audiobook channels, Osho discourses/monologues, study-hack shorts, clickbait hype, music, gaming/vlogs | **Upload recency** (fresh video decay <= 48h / <= 7d / <= 30d), followed hosts, Hindi/English podcast taste (`hindiRatio`), genre weight & topic affinity |
| **Books (`books`)** | Full-length unabridged audiobooks, classic Hindi & English literature readings, philosophy books, multi-chapter book playlists (`ytp:` / LibriVox RSS / `yts:`) | Podcasts, interview shows, standalone talks, clickbait "10-min book summary" videos, motivational hustle clips | Book authenticity score (`>= 0.60`), author/work/theme affinity from `UnifiedInterestProfile`, Hindi/English preference |
| **All (`all`) + Topics** | Balanced mix pulling each slot exclusively from the validated pool for its category, filtered jointly by active Topic & Language without breaking mode separation | Unaudited clutter, internal pipeline labels ("Tier 0", "Audited Podcast", "Real Book"), near-duplicate cards | Sticky impression lifecycle, creator/genre MMR diversity, attention duration fit |

---

## 2. Classification, Channel Roles & Purity Rules (`SpokenContentPurityGate`)

### 2.1 Explicit `ChannelRole` Tagging (`YouTubeSpokenClient.CuratedSpokenChannel`)
Every curated YouTube channel carries an explicit role:
- `ChannelRole.PODCASTER`: Conversation, interview, science, history, philosophy, or geopolitics podcast hosts (English & Hindi: e.g. Dwarkesh Patel, Lex Fridman, Huberman Lab, Nikhil Kamath, Raj Shamani, Dostcast, Think School, Syllabus with Rohit, Philosophize This!, The Rest Is History, Fall of Civilizations, Sean Carroll, Sahitya Tak).
- `ChannelRole.DISCOURSE`: Osho & contemplative/philosophical discourse channels (e.g. OSHO International, OSHO Hindi, Swami Sarvapriyananda / Vedanta NY, Prof. Michael Sugrue).
- `ChannelRole.AUDIOBOOK`: Unabridged audiobook channels (e.g. Greatest AudioBooks, LibriVox Audiobooks).

### 2.2 Dedicated Domain Predicates (`SpokenContentPurityGate`)
1. `isCleanYouTubeDiscourse(title, uploader, description, tags, youtubeCategory, durationMs, channelRole)`:
   - Rejects music, shorts (`< 6m`), gaming/vlogs, hustle/study hacks, fake summaries, horoscope/rashifal/mantra-spam, emoji-heavy clickbait.
   - Accepts if `channelRole == DISCOURSE`, or title/uploader/tags clearly indicate **Osho** (`osho`, `rajneesh`, `osho international`, `osho hindi`, `osho pravachan`, `osho meditation`, `zen`, `tao`, `ashtavakra`, `dhammapada`) or verified contemplative/philosophical discourse (`upanishad`, `vedanta`, `sarvapriyananda`, `krishnamurti`, `alan watts`, `advaita`).
2. `isStrictPodcastChannel(title, description, channelRole)` & `isStrictPodcastEpisode(ep, isKnownAudiobookChannel, isKnownDiscourseChannel)`:
   - Rejects `ContentSource.OSHO_WORLD`, `channelRole == AUDIOBOOK` or `DISCOURSE`, `CLEAN_BOOK` / `"full audiobook"` / `"unabridged"` episodes, and Osho/pravachan clutter.
   - Requires `evaluateEpisode(...).verdict == PurityVerdict.CLEAN_PODCAST` (or clean followed channel drop).
3. `isStrictAudiobookSeries(series)` & `isStrictAudiobookEpisode(ep)`:
   - Rejects `OSHO_WORLD`, `PODCASTER`/`DISCOURSE` channel shows without book authenticity, and podcast interviews.
   - Accepts `rss:` LibriVox classics, `yts:` curated books, verified `ytp:` audiobook chapter playlists, and tracks meeting `PurityVerdict.CLEAN_BOOK`.

### 2.3 Real Upload-Age Parsing for Recency
`SpokenContentPurityGate.parseAgeDays(publishedDate: String, now: LocalDate)` parses both ISO (`yyyy-MM-dd`), display (`dd MMM yyyy`, `MMM d, yyyy`), and relative strings (`2 hours ago`, `3 days ago`, `1 week ago`, `2 months ago`).
- Freshness curve (`computeRecencyScore(ageDays)`):
  - `0..1 days` -> `1.00f` (label: `"Today"` / `"Yesterday"` / `"New"`)
  - `2..3 days` -> `0.95f`
  - `4..7 days` -> `0.88f`
  - `8..14 days` -> `0.78f`
  - `15..30 days` -> `0.66f`
  - `31..90 days` -> `0.48f`
  - `> 90 days` or unknown -> `0.28f`

---

## 3. Sourcing, Language & Preference Ranking (`YouTubeSpokenClient` + `RecommendationEngine`)

### 3.1 Discourses Mode (`"osho"`)
- **Osho Archive:** `rankOshoCatalog(...)` sorts the Osho collection using `UnifiedInterestProfile` theme weights, series length fit, Hindi/English balance (`hindiRatio`), and user `UserGenreWeightEntity` (BOOST / MUTE).
- **YouTube Discourses (`fetchYouTubeDiscourses`):** Runs parallel queries tailored to `languageFilter` (`"osho hindi discourse"`, `"osho meditation english"`, `"osho zen discourse"`, plus top user philosophy theme + `"osho discourse"`), plus RSS/recent uploads from `ChannelRole.DISCOURSE` handles. Everything passes `isCleanYouTubeDiscourse(...)` and is ranked by user affinity + recency via `RecommendationScoringBrain.rankWithStickyAndMmr`.
- Exposed cleanly in `HomeRecommendations.youtubeDiscourses` and `HomeRecommendations.discourseChannels`.

### 3.2 Podcasts Mode (`"channels"`)
- **Zero Book Bleed in Trending Podcasts:** Remove audiobook queries (`"premchand godaan audiobook"`, etc.) from `fetchTrendingPodcasts`. Seed strictly with active Hindi & English podcasters (`raj shamani figuring out podcast`, `dostcast podcast hindi`, `nikhil kamath wtf podcast`, `dwarkesh patel podcast`, `lex fridman podcast`, `huberman lab podcast`, `philosophize this`, `fall of civilizations`, `syllabus with rohit`).
- **Fresh Video Priority:** Score both `fetchTrendingPodcasts` (using steep age decay `(ageDays + 1.5).pow(1.05)` + RSS `0..14d` boost) and `RecommendationEngine` (`freshness` using `computeRecencyScore`) so newly uploaded podcaster episodes float straight to the top of **New Videos & Fresh Drops**.
- **Correct Hindi & English Channel Balance:** `CURATED_CHANNELS` with `ChannelRole.PODCASTER` + `discoverSpokenChannels` are filtered/prioritized cleanly by `langFilter` (`All`, `Hindi`, `English`) and weighted by `profile.hindiRatio` when `All` is active. No `"New Match"` or `"Audited Podcast"` jargon strings in card subtitles.

### 3.3 Books Mode (`"books"` / `"audiobooks"`)
- **Pure Audiobook Pool:** Merge LibriVox classics + YouTube curated & searched books (`fetchRecommendedAudiobooks`) + book playlists (`fetchAudiobookPlaylists`), strictly gated by `isStrictAudiobookSeries`.
- **User Preference Ordering:** Preserve `rankWithStickyAndMmr` ordering (theme affinity, Hindi/English ratio, `UserGenreWeightEntity`, completion signals) instead of re-sorting the whole list by thumbnail presence alone (thumbnail-present items lead ties only).
- **Dual Language Shelves:** Always provide clean preference-ordered **Recommended Books**, **Hindi Audiobooks**, **English Audiobooks**, and **Complete Book Series**.

### 3.4 Topics + Language Interaction
- Selecting **Hindi** or **English** inside **Topics & Language** preserves the active tab (`Discourses`, `Podcasts`, `Books`, or `For you`) rather than resetting back to `"For you"`, so users can filter *Hindi Podcasts*, *English Podcasts*, *Hindi Discourses*, or *Hindi Books* cleanly in one tap.

---

## 4. Dedicated Home UI & Card Design (`HomeScreen.kt` + `HomeListeningJournal.kt`)

### 4.1 Zero Jargon Cards
- Replace internal strings (`"Real Book"`, `"Tier 0"`, `"Audited Podcast"`, `"New Match"`) with concise reader-friendly metadata: Creator/Author name, duration, clean relative freshness (`Today`, `3d ago`), or episode count.

### 4.2 Mode-Specific Listening Journal Layouts
1. **Discourses (`formatFilter == "osho"`)**:
   - *Continue listening* (discourses only)
   - *Today's inquiry* (Osho discourse editorial spotlight)
   - *Osho discourse series* (1:1 meditative square cards)
   - *YouTube discourses for you* (dedicated 16:9 / clean talk cards strictly filtered to Osho & verified contemplative discourses)
   - *Discourse listening paths* (themed Osho & discourse mixes)
2. **Podcasts (`formatFilter == "channels"`)**:
   - *Continue listening* (podcasts only)
   - *New drops & recent videos* (hero/rail/rows of newest Hindi & English podcaster videos with channel avatar, publish date, duration)
   - *Podcasters for you* (circular-avatar channel cards for Hindi & English podcasters only, with Follow toggle & language/topic subtitle)
   - *Conversations by your pace* (strictly podcaster episodes, sorted by freshness + user taste)
3. **Books (`formatFilter == "books"`)**:
   - *Continue listening* (books only)
   - *Featured audiobook* (editorial spotlight for top preference-matched book)
   - *Recommended books for you* (2:3 portrait cover cards ranked by user profile)
   - *Hindi audiobooks* (pure Hindi books rail)
   - *English audiobooks* (pure English books rail)
   - *Complete book series* (multi-part chaptered book playlists)
4. **For you (`formatFilter == "all"`)**:
   - Keeps the full multi-pillar Listening Journal layout with each zone backed strictly by its purified, preference-ranked pool.
