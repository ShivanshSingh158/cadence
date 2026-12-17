-- OshoStream Free Supabase PostgreSQL Schema & Row-Level Security (RLS)
-- Paste & Run once in Supabase Dashboard -> SQL Editor.

-- 1. User Account & Multi-Profile Metadata
CREATE TABLE IF NOT EXISTS public.user_profiles (
    user_id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT NOT NULL DEFAULT '',
    display_name TEXT NOT NULL DEFAULT 'Personal',
    sub_profiles_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    updated_at BIGINT NOT NULL DEFAULT 0
);
ALTER TABLE public.user_profiles ENABLE ROW LEVEL SECURITY;
CREATE POLICY "user_profiles_owner" ON public.user_profiles
    USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- 2. Exact Playback Resume & Completion Progress
CREATE TABLE IF NOT EXISTS public.user_playback_progress (
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    episode_slug TEXT NOT NULL,
    payload JSONB NOT NULL,
    updated_at BIGINT NOT NULL,
    PRIMARY KEY (user_id, episode_slug)
);
CREATE INDEX IF NOT EXISTS idx_prog_updated ON public.user_playback_progress (user_id, updated_at);
ALTER TABLE public.user_playback_progress ENABLE ROW LEVEL SECURITY;
CREATE POLICY "user_playback_progress_owner" ON public.user_playback_progress
    USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- 3. Unified Library, Bookmarks, Channels, Pins, Genre Weights, Dislikes & Searches
--    item_type IN ('saved_series', 'followed_channel', 'bookmark', 'pin', 'series_prefs', 'disliked', 'genre_weight', 'search_history', 'download_meta')
CREATE TABLE IF NOT EXISTS public.user_library_items (
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    item_type TEXT NOT NULL,
    item_key TEXT NOT NULL,
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at BIGINT NOT NULL,
    PRIMARY KEY (user_id, item_type, item_key)
);
CREATE INDEX IF NOT EXISTS idx_lib_updated ON public.user_library_items (user_id, updated_at);
ALTER TABLE public.user_library_items ENABLE ROW LEVEL SECURITY;
CREATE POLICY "user_library_items_owner" ON public.user_library_items
    USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- 4. Custom Playlists & Ordered Tracks
CREATE TABLE IF NOT EXISTS public.user_playlists (
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    playlist_id TEXT NOT NULL,
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at BIGINT NOT NULL,
    PRIMARY KEY (user_id, playlist_id)
);
CREATE INDEX IF NOT EXISTS idx_pl_updated ON public.user_playlists (user_id, updated_at);
ALTER TABLE public.user_playlists ENABLE ROW LEVEL SECURITY;
CREATE POLICY "user_playlists_owner" ON public.user_playlists
    USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- 5. Listening Events (Routines, Streaks & Recommendation Taste Continuity)
CREATE TABLE IF NOT EXISTS public.user_listening_events (
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    event_uid TEXT NOT NULL,
    payload JSONB NOT NULL,
    recorded_at BIGINT NOT NULL,
    PRIMARY KEY (user_id, event_uid)
);
CREATE INDEX IF NOT EXISTS idx_evt_recorded ON public.user_listening_events (user_id, recorded_at);
ALTER TABLE public.user_listening_events ENABLE ROW LEVEL SECURITY;
CREATE POLICY "user_listening_events_owner" ON public.user_listening_events
    USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- 6. App Settings, EQ, Clarity, Onboarding, Active Queue & MiniPlayer Snapshot
CREATE TABLE IF NOT EXISTS public.user_sync_state (
    user_id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    settings_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    player_snapshot_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    last_device_name TEXT NOT NULL DEFAULT '',
    updated_at BIGINT NOT NULL DEFAULT 0
);
ALTER TABLE public.user_sync_state ENABLE ROW LEVEL SECURITY;
CREATE POLICY "user_sync_state_owner" ON public.user_sync_state
    USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- =========================================================================
-- 7. Discovery Catalog & Multilingual Vector Similarity (Pipeline + API)
-- =========================================================================
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS public.discovery_catalog (
    slug TEXT PRIMARY KEY,
    channel_uc_id TEXT NOT NULL DEFAULT '',
    role TEXT NOT NULL,                       -- 'PODCASTER' | 'DISCOURSE' | 'AUDIOBOOK'
    title TEXT NOT NULL,
    author_or_host TEXT NOT NULL DEFAULT '',
    language TEXT NOT NULL DEFAULT 'english',
    artwork_url TEXT NOT NULL DEFAULT '',
    metadata_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    embedding vector(384),                    -- paraphrase-multilingual-MiniLM-L12-v2 (Hindi + English)
    similar_slugs TEXT[] NOT NULL DEFAULT '{}',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.discovery_episodes (
    slug TEXT PRIMARY KEY,
    series_slug TEXT NOT NULL REFERENCES public.discovery_catalog(slug) ON DELETE CASCADE,
    role TEXT NOT NULL,                       -- 'PODCASTER' | 'DISCOURSE' | 'AUDIOBOOK'
    language TEXT NOT NULL,
    title TEXT NOT NULL,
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

ALTER TABLE public.discovery_catalog ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.discovery_episodes ENABLE ROW LEVEL SECURITY;
CREATE POLICY "public_read_catalog" ON public.discovery_catalog FOR SELECT USING (true);
CREATE POLICY "public_read_episodes" ON public.discovery_episodes FOR SELECT USING (true);
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT SELECT ON public.discovery_catalog, public.discovery_episodes TO anon, authenticated;

-- =========================================================================
-- 8. Public Share Short Links & Shared Playlists
-- =========================================================================
CREATE TABLE IF NOT EXISTS public.shared_playlists (
    share_code TEXT PRIMARY KEY,
    owner_user_id UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    source_playlist_id TEXT NOT NULL DEFAULT '',
    title TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    cover_url TEXT,
    creator_label TEXT NOT NULL DEFAULT 'Cadence Listener',
    tracks_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at BIGINT NOT NULL DEFAULT 0,
    updated_at BIGINT NOT NULL DEFAULT 0
);
ALTER TABLE public.shared_playlists ENABLE ROW LEVEL SECURITY;
CREATE POLICY "public_read_shared_playlists" ON public.shared_playlists FOR SELECT USING (true);
CREATE POLICY "auth_upsert_shared_playlists" ON public.shared_playlists
    FOR ALL TO authenticated USING (auth.uid() = owner_user_id) WITH CHECK (auth.uid() = owner_user_id);

CREATE TABLE IF NOT EXISTS public.share_links (
    short_code TEXT PRIMARY KEY,
    kind TEXT NOT NULL CHECK (kind IN ('e', 's', 'p', 'm')),
    target_slug TEXT NOT NULL,
    series_slug TEXT NOT NULL DEFAULT '',
    title TEXT NOT NULL DEFAULT '',
    creator TEXT NOT NULL DEFAULT '',
    image_url TEXT NOT NULL DEFAULT '',
    feed_url TEXT NOT NULL DEFAULT '',
    extra_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_share_links_target ON public.share_links (kind, target_slug);
ALTER TABLE public.share_links ENABLE ROW LEVEL SECURITY;
CREATE POLICY "public_read_share_links" ON public.share_links FOR SELECT USING (true);
CREATE POLICY "public_insert_share_links" ON public.share_links
    FOR INSERT TO anon, authenticated WITH CHECK (char_length(short_code) BETWEEN 6 AND 20 AND kind IN ('e', 's', 'p', 'm'));
GRANT SELECT ON public.shared_playlists, public.share_links TO anon, authenticated;
GRANT INSERT ON public.share_links TO anon, authenticated;
