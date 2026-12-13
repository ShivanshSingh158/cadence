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
