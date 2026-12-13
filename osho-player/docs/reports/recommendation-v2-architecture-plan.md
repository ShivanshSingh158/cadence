# Cadence Recommendation Engine v2 — Architecture & Migration Plan

**Authoritative Assessment:** Yes—we should execute a **hybrid architecture upgrade + targeted modularization**, done in **safe incremental phases** so zero existing offline/client-direct functionality breaks while cutting cold-start Home loads, fixing within-format `"More Like This"` semantic accuracy across both **Hindi** and **English**, and keeping `\$0/month` infrastructure cost using **Vercel CDN**, **Supabase (`pgvector`)**, and **GitHub Actions**.

---

## 1. Executive Decision: What to Keep vs. What to Upgrade

### Keep On-Device (Already Strong)
Your current client scoring engine in `RecommendationEngine.kt` (`RecommendationScoringBrain`) already implements strong behavioral personalization that should **stay on the phone** (fast, private, zero-latency reactive):
- **Completion & Abandonment Signals:** Genuine completions (`>= 85%` + non-scrubbed `+3.0f`), replay/rewinds (`+1.6f..+3.4f`), instant skips (`-2.5f` theme / `-3.0f` creator), early skips (`-1.4f` / `-1.5f`), and `14-day` creator cooldowns after `>= 2` early bounces (`< 120s`, `-0.85f`).
- **Impression Fatigue & Sticky Window:** Visits `1..4` hold with `+0.45f` sticky boost; **5 unclicked visits** trigger a **7-day `-0.95f` cooldown** (`COOLDOWN_MS`).
- **Session Attention Fit & Language Balance:** Per-bucket completion rates, median listening duration fit, `hindiRatio`, and `UserGenreWeightEntity` (`BOOST` / `MUTE`).
- **Offline / Fallback Client Path:** NewPipe stream extraction and Room cache (`HomeFeedCacheEntity`, `book_cover_overrides`, `channel_feed_items`) must stay functional offline or if remote snapshot fetches fail.

### Upgrade Now (High Impact, Minimal Cost)
1. **Candidate Pooling, `UULF` Polling & Velocity Offloaded to Scheduled Backend Job:** Stop running 16+ mobile `UULF` + channel searches from every user's phone on cold start. Run a **2-hour GitHub Actions cron** updating `discovery_catalog` & `discovery_episodes` in **Supabase**, and publishing a compressed static **`latest_v2.json`** bundle to **Vercel CDN** (`ETag` + `304 Not Modified`) so mobile Home loads in **1 single cached CDN fetch (`< 100 ms`)** with zero Supabase Postgres egress bloat.
2. **Pre-Computed Multilingual Embeddings (`paraphrase-multilingual-MiniLM-L12-v2`, `pgvector`) for `"More Like This"`:** Use the multilingual 384-d model instead of English-only `all-MiniLM-L6-v2` so Hindi (Devanagari & Hinglish—Osho discourses, Indian podcasts, Premchand books) and English map into one shared semantic vector space strictly partitioned by `ChannelRole` (`PODCASTER`, `DISCOURSE`, `AUDIOBOOK`).
3. **YouTube Data API v3 (`10,000 free units/day`) for Exact Durations & Views:** Eliminates the main weakness of YouTube Atom `UULF` XML (omitted `durationMs`) without triggering NewPipe mobile/IP scraping blocks. `1` `videos.list` unit batches `50` video IDs.
4. **Modularize the 4 Monoliths:** Split `RecommendationEngine.kt` (`~229 KB`), `YouTubeSpokenClient.kt` (`~256 KB`), `HomeScreen.kt` (`~294 KB`), and `MainViewModel.kt` (`~229 KB`) into small, testable, single-purpose Kotlin modules.

---

## 2. Target Hybrid Architecture

```
+-------------------------------------------------------------------------+
|               SCHEDULED BACKEND PIPELINE (Every 2 Hours)                |
|   GitHub Actions Cron (.github/workflows/discovery_sync.yml) — $0/mo    |
|                                                                         |
|  1. Poll UULF feeds (playlist_id=UULF...) for Podcasters + RSS + Osho   |
|  2. Batch YouTube Data API v3 (videos.list: duration, viewCount, lang)  |
|  3. Compute VelocityScore = log10(views+1) / (ageHours + 6)^0.85        |
|  4. Enrich Book 2:3 Covers once via Open Library Search API             |
|  5. Generate 384d Multilingual Vectors (paraphrase-multilingual-MiniLM-L12-v2)|
|  6. Upsert catalog/vectors -> Supabase; publish latest_v2.json -> Vercel|
+-----------------------------------+-------------------------------------+
                                    |
                          1 HTTPS CDN fetch + ETag (< 100ms, $0 Postgres egress)
                                    |
+-----------------------------------v-------------------------------------+
|                    ANDROID APP (Personalization Layer)                  |
|                                                                         |
|  DiscoveryCandidateRepository -> Room TTL Cache (2h Pod / 24h Book/Osho)|
|            | (if offline / unconfigured -> YouTubeSpokenClient fallback)|
|  InterestProfileBuilder + HomeScoringRanker (Completions, Skips,        |
|    AttentionFit, HindiRatio, Sticky 1..4, 7d Cooldown, MMR Diversity)   |
|            |                                                            |
|  HomeFeedAssembler -> Clean Domain Modes (Discourses | Podcasts | Books)|
|  Playback/Stream Resolution -> Always direct on-device (YouTube/Osho)   |
+-------------------------------------------------------------------------+
```

**Why GitHub Actions + Supabase + Existing Vercel (`web-share`)?**
- **Zero extra infra cost:** You already configure `SUPABASE_URL` / `SUPABASE_ANON_KEY` in `local.properties` and deploy `web-share` on Vercel.
- **No YouTube video-playback IP risk:** Audio/video playback extraction stays **100% on the user's phone** (`YouTubeStreamResolver.kt`). The backend only reads **public `UULF` Atom XML + official YouTube Data API v3 + Open Library**, which are server-safe and never trigger mobile bot walls.
- **Zero-downtime fallback:** Android ships the backend fetch behind a graceful fallback flag—if Supabase returns empty/error or device is offline, `DiscoveryCandidateRepository` seamlessly falls back to local `YouTubeSpokenClient` + Room cache.

---

## 3. Database & Schema Plan (Supabase Extensions)

Keep all existing user tables (`user_profiles`, `user_playback_progress`, `user_library_items`, `user_playlists`, `user_listening_events`, `user_sync_state`) untouched. Append public discovery tables + `pgvector`:

```sql
-- Enable vector similarity search inside Supabase
CREATE EXTENSION IF NOT EXISTS vector;

-- 1. Canonical Channels, Book Series & Discourse Collections
CREATE TABLE IF NOT EXISTS public.discovery_catalog (
    slug TEXT PRIMARY KEY,                    -- e.g. 'ytch:@DwarkeshPatel', 'yts:hindi:godaan_hi'
    channel_uc_id TEXT NOT NULL DEFAULT '',   -- Canonical 24-char 'UC...' ID
    role TEXT NOT NULL,                       -- 'PODCASTER' | 'DISCOURSE' | 'AUDIOBOOK'
    title TEXT NOT NULL,                      -- Pre-sanitized via title rules
    author_or_host TEXT NOT NULL DEFAULT '',
    language TEXT NOT NULL DEFAULT 'english', -- 'hindi' | 'english'
    artwork_url TEXT NOT NULL DEFAULT '',     -- Verified portrait cover for books / avatar for channels
    metadata_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    embedding vector(384),                    -- paraphrase-multilingual-MiniLM-L12-v2 vector (Hindi + English)
    similar_slugs TEXT[] NOT NULL DEFAULT '{}', -- Pre-computed top-10 same-role cosine neighbors
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Pre-Ranked Episode Drops & Trending Velocity Pool (<14d, >=20m)
CREATE TABLE IF NOT EXISTS public.discovery_episodes (
    slug TEXT PRIMARY KEY,                    -- e.g. 'ytv:abc12345678'
    series_slug TEXT NOT NULL REFERENCES public.discovery_catalog(slug) ON DELETE CASCADE,
    role TEXT NOT NULL,                       -- 'PODCASTER' | 'DISCOURSE' | 'AUDIOBOOK'
    language TEXT NOT NULL,
    title TEXT NOT NULL,                      -- Pre-sanitized title (no | #tags SEO junk)
    creator_name TEXT NOT NULL,
    duration_ms BIGINT NOT NULL,
    view_count BIGINT NOT NULL DEFAULT 0,
    published_at TIMESTAMPTZ NOT NULL,
    velocity_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    thumbnail_url TEXT NOT NULL DEFAULT '',
    avatar_url TEXT NOT NULL DEFAULT '',
    primary_genre_id TEXT NOT NULL DEFAULT '',
    embedding vector(384),
    is_hero_eligible BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_disc_ep_role_vel
    ON public.discovery_episodes (role, language, velocity_score DESC);
CREATE INDEX IF NOT EXISTS idx_disc_ep_published
    ON public.discovery_episodes (role, published_at DESC);

-- RLS + Explicit Free-Tier Data API Grants (Bundle itself is served statically from Vercel CDN)
ALTER TABLE public.discovery_catalog ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.discovery_episodes ENABLE ROW LEVEL SECURITY;
CREATE POLICY "public_read_catalog" ON public.discovery_catalog FOR SELECT USING (true);
CREATE POLICY "public_read_episodes" ON public.discovery_episodes FOR SELECT USING (true);
GRANT SELECT ON public.discovery_catalog, public.discovery_episodes TO anon, authenticated;
```

**Note on Egress Architecture:** Mobile clients do **not** download `latest_v2.json` from Supabase Postgres. Instead, `publish_bundle.py` pushes the static gzipped `web-share/discovery/latest_v2.json` bundle to **Vercel CDN** (`Cache-Control` + automatic `ETag` `304 Not Modified`), reserving Supabase's Free Tier strictly for pipeline vector indexing, auth, and cloud sync.

### How Semantic `"More Like This"` Works via `pgvector`
When computing `similar_slugs` inside the nightly embedding refresh:
```sql
SELECT b.slug
FROM public.discovery_catalog a
JOIN public.discovery_catalog b ON a.slug <> b.slug
WHERE a.slug = $1
  AND b.role = a.role              -- Hard wall: never mix PODCASTER with DISCOURSE or AUDIOBOOK
  AND b.embedding IS NOT NULL
ORDER BY a.embedding <=> b.embedding -- Cosine distance
LIMIT 10;
```
**Result:**
- Clicking **Dwarkesh Podcast** returns *Lex Fridman*, *Sean Carroll*, *80,000 Hours*, *Conversations with Tyler*—based on real thematic overlap, not broad regexes.
- Clicking **WTF with Nikhil Kamath** stays strictly within thoughtful long-form interview podcasts (zero Osho, zero audiobooks).
- Clicking **Osho Discourse** returns semantically closest Osho/Advaita/Zen series (e.g., *Vigyan Bhairav Tantra* ↔ *Ashtavakra Mahageeta*).

---

## 4. Kotlin Codebase Modularization Plan

Break the 4 giant client files cleanly without altering public screen contracts or Room entities:

| Current Monolith | Split Into Focused Modules | Responsibility |
|---|---|---|
| `RecommendationEngine.kt` (~229 KB) | `InterestProfileBuilder.kt` | Reads DAO events, progress, skips, bounces, bookmarks, follows -> `UnifiedInterestProfile` & `AttentionProfile` |
| | `HomeScoringRanker.kt` | Pure stateless `rankWithStickyAndMmr(...)`, 7-day cooldown, `computeVelocityScore`, creator/genre MMR diversity |
| | `DiscoveryCandidateRepository.kt` | Pulls Supabase `discovery_home_bundle` (`<150ms`), manages Room Stale-While-Revalidate TTLs (`2h`/`24h`), falls back to `YouTubeCatalogClient` |
| | `HomeFeedAssembler.kt` | Produces separated `HomeRecommendations` pools (`discourses`, `podcasts_fresh`, `books`, `for_you`), routine playlists, concept bridges |
| `YouTubeSpokenClient.kt` (~256 KB) | `YouTubeStreamResolver.kt` | Stream playback URL extraction, adaptive audio/video track selection, official VTT/TTML captions, chapters |
| | `YouTubeCatalogClient.kt` | `CURATED_CHANNELS` (`UC...` + `ChannelRole`), `UULF` Atom XML fallback, channel tabs, Open Library book cover lookups |
| `MainViewModel.kt` (~229 KB) | `HomeCoordinator.kt` / helper delegates | Isolate Home loading/genre explore logic from Player controls, Download, Sync, and Search handlers |

---

## 5. Phased Execution Roadmap

### Week 1 — Backend Collector & Embeddings Pipeline (Zero Android Risk)
1. Apply the Supabase SQL schema extension (`discovery_catalog`, `discovery_episodes`, `discovery_home_bundle` with `pgvector`).
2. Create a clean standalone script directory (`scripts/discovery_pipeline/`):
   - `fetch_uulf.py`: reads `PODCASTER` `UC...` IDs -> pulls `playlist_id=UULF...` XML (top 15 long-form uploads), extracts `<published>`, `<title>`, `<media:statistics>`, calls **YouTube Data API v3** `videos.list` (`part=contentDetails,statistics,snippet`) in batches of 50 to get exact `duration_ms`, runs purity checks (`>= 20m` for Trending, `< 6m` reject, title SEO sanitizer).
   - `enrich_covers.py`: resolves missing `2:3` book covers via Open Library once per book (`cover_i`).
   - `compute_embeddings.py`: computes `384-d` embeddings via `sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2` (maps Hindi Devanagari, Hinglish, and English into one shared vector space on CPU in GitHub Actions—zero LLM API cost!) and populates `similar_slugs` strictly per `role`.
   - `publish_bundle.py`: writes consolidated `latest_v2.json` bundle to `web-share/discovery/latest_v2.json` (served compressed with `ETag` from Vercel CDN; optional Cloudflare R2 upload supported too).
3. Add GitHub Actions workflow `.github/workflows/discovery_sync.yml` running `0 */2 * * *` (every 2 hours).

### Week 2 — Android Repository Integration (`DiscoveryCandidateRepository`)
1. Implement `DiscoveryCandidateRepository.kt` to fetch `${BuildConfig.SHARE_BASE_URL}/discovery/latest_v2.json` using `If-None-Match` (`ETag`) caching and Room persistence (`HomeFeedCacheEntity`, `2h`/`24h` TTLs).
2. **Automatic Fallback:** If offline, unconfigured, or CDN fetch fails, transparently falls back to existing local `YouTubeCatalogClient` (`YouTubeSpokenClient`) `UULF` + Search pipeline.
3. Update `MainViewModel.loadRelatedForSeries(...)` to prefer pre-computed multilingual `similar_slugs` first, with existing domain-locked word overlap as local fallback.
4. Keep `ChannelSyncWorker` for user-followed custom channels / RSS feeds so followed niche podcasts update independently even if not in the global bundle.

### Week 3 — On-Device Modularization (Keep Engine Lean & Testable)
1. Split `RecommendationEngine.kt` cleanly into `InterestProfileBuilder.kt`, `HomeScoringRanker.kt`, `DiscoveryCandidateRepository.kt`, and `HomeFeedAssembler.kt`, keeping all behavioral signals (completion, skips, bounce cooldowns, impression fatigue, MMR) crisp and unit-tested.
2. Extract `YouTubeStreamResolver.kt` from `YouTubeSpokenClient.kt` so playback stream selection stays separated from catalog/discovery scraping.

---

## 6. Cost, Risks & Verification

| Resource | Usage Estimate | Monthly Cost |
|---|---|---|
| GitHub Actions Cron (`every 2h`, ~90s/run) | ~540 min/mo (Free limit: 2,000 min/mo on private / Unlimited public) | **\$0** |
| YouTube Data API v3 | ~100–300 units/day (Free quota: 10,000 units/day) | **\$0** |
| Vercel CDN (`latest_v2.json`, gzipped + `ETag` `304`) | Free Hobby static bandwidth (`100 GB/mo`, zero origin hits on `304`) | **\$0** |
| Supabase Postgres + `pgvector` | ~5,000 rows (`< 30 MB` of 500 MB; pipeline/RPC only, no JSON bundle egress!) | **\$0** |
| `paraphrase-multilingual-MiniLM-L12-v2` Embeddings | Local CPU inference inside GitHub Actions (Hindi + English) | **\$0** |
| Open Library API | Cached forever after 1st lookup | **\$0** |

### Key Risks & Mitigations
- **YouTube Data API Quota or Key Rotation:** Pipeline gracefully skips duration enrichment for already-known video IDs in Supabase (`WHERE duration_ms = 0`) so repeat runs consume `< 10` quota units/run.
- **Cold Backend / Stale Snapshot:** Android client checks `generated_at` timestamp; if snapshot is older than `12h` or offline, falls back cleanly to local `YouTubeSpokenClient`.
- **Verification Gates per Phase:**
  - Backend script tests: schema validation, `role` isolation check on `similar_slugs`, zero `"Real Book"` / `"Tier 0"` strings, zero `< 6m` items in bundle.
  - Android unit tests (`.\gradlew.bat testDebugUnitTest --no-daemon`): fallback parity tests proving app works identically with or without remote bundle, strict mode wall tests (`Discourses` / `Podcasts` / `Books`), and full 117+ suite green check.
