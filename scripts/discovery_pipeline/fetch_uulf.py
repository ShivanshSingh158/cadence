"""Fetches UULF feeds, batches YouTube Data API v3 durations, and enriches Open Library covers."""

import datetime as dt
import xml.etree.ElementTree as ET
from typing import Dict, List, Optional
from urllib.parse import quote_plus
import requests

from .channels_registry import (
    CURATED_CHANNELS,
    DYNAMIC_DISCOVERY_SEEDS,
    ChannelSeed,
)
from .dynamic_sources import (
    compute_composite_retention_score,
    count_description_chapters,
    extract_youtube_retention_signals,
    fetch_archive_spoken_books,
    fetch_itunes_podcast_discovery,
    fetch_librivox_books,
    fetch_open_library_cover,
    fetch_ytm_podcasts_hub,
)
from .purity_gate import (
    MIN_TRENDING_PODCAST_SEC,
    compute_velocity_score,
    is_clean_item,
    is_clean_show_playlist,
    parse_iso8601_duration_ms,
    sanitize_title,
    score_show_quality,
)

USER_AGENT = "CadenceAudioApp/1.0 (https://github.com/ShivanshSingh158/cadence)"
NS = {
    "atom": "http://www.w3.org/2005/Atom",
    "yt": "http://www.youtube.com/xml/schemas/2015",
    "media": "http://search.yahoo.com/mrss/",
}


def uulf_playlist_id(uc_id: str) -> Optional[str]:
    if uc_id.startswith("UC") and len(uc_id) == 24:
        return "UULF" + uc_id[2:]
    return None


def parse_atom_entries(xml_text: str, seed: ChannelSeed) -> List[Dict]:
    if not xml_text or not xml_text.strip():
        return []
    try:
        root = ET.fromstring(xml_text)
    except ET.ParseError:
        return []
    out: List[Dict] = []
    entries = root.findall("atom:entry", NS) or root.findall("entry")
    for entry in entries[:15]:
        links = [lnk.attrib.get("href", "") for lnk in entry.findall("atom:link", NS) + entry.findall("link")]
        if any("/shorts/" in href.lower() for href in links):
            continue
        vid_el = entry.find("yt:videoId", NS)
        title_el = entry.find("atom:title", NS)
        if title_el is None:
            title_el = entry.find("title")
        pub_el = entry.find("atom:published", NS)
        if pub_el is None:
            pub_el = entry.find("published")
        desc_el = entry.find("media:group/media:description", NS)
        stats_el = entry.find("media:group/media:community/media:statistics", NS)
        vid = (vid_el.text or "").strip() if vid_el is not None else ""
        raw_title = (title_el.text or "").strip() if title_el is not None else ""
        desc_preview = (desc_el.text or "").strip() if desc_el is not None else ""
        if not vid or not raw_title or "#short" in raw_title.lower() or "#shorts" in desc_preview.lower():
            continue
        views = int(stats_el.attrib.get("views", "0")) if stats_el is not None else 0
        published = (pub_el.text or "").strip() if pub_el is not None else ""
        desc = (desc_el.text or "").strip() if desc_el is not None else ""
        out.append({
            "slug": f"ytv:{vid}",
            "video_id": vid,
            "series_slug": f"ytch:{seed.handle}",
            "series_title": seed.title,
            "role": seed.role,
            "language": seed.language,
            "title": sanitize_title(raw_title),
            "published_at": published,
            "description": desc[:400],
            "view_count": views,
            "duration_ms": 0,
            "thumbnail_url": f"https://i.ytimg.com/vi/{vid}/mqdefault.jpg",
            "creator_handle": seed.handle,
        })
    return out


def fetch_channel_rss_entries(session: requests.Session, seed: ChannelSeed) -> List[Dict]:
    urls: List[str] = []
    if seed.role == "PODCASTER":
        uulf = uulf_playlist_id(seed.channel_id)
        if uulf:
            urls.append(f"https://www.youtube.com/feeds/videos.xml?playlist_id={uulf}")
    urls.append(f"https://www.youtube.com/feeds/videos.xml?channel_id={seed.channel_id}")

    for url in urls:
        try:
            resp = session.get(url, timeout=12)
            if resp.status_code == 200 and "<entry>" in resp.text:
                entries = parse_atom_entries(resp.text, seed)
                if entries:
                    return entries
        except requests.RequestException:
            continue
    return []


def batch_enrich_youtube_api_durations(
    session: requests.Session,
    episodes: List[Dict],
    api_key: str,
) -> None:
    if not api_key or not episodes:
        return
    need_ids = [ep["video_id"] for ep in episodes if ep.get("duration_ms", 0) <= 0]
    by_vid: Dict[str, List[Dict]] = {}
    for ep in episodes:
        by_vid.setdefault(ep["video_id"], []).append(ep)

    for idx in range(0, len(need_ids), 50):
        chunk = need_ids[idx:idx + 50]
        url = (
            "https://www.googleapis.com/youtube/v3/videos"
            f"?part=snippet,contentDetails,statistics&id={','.join(chunk)}&key={api_key}"
        )
        try:
            resp = session.get(url, timeout=15)
            if resp.status_code != 200:
                continue
            for item in resp.json().get("items", []):
                vid = item.get("id", "")
                iso_dur = item.get("contentDetails", {}).get("duration", "")
                dur_ms = parse_iso8601_duration_ms(iso_dur)
                stats = item.get("statistics", {})
                views = int(stats.get("viewCount", 0) or 0)
                likes = int(stats.get("likeCount", 0) or 0)
                comments = int(stats.get("commentCount", 0) or 0)
                desc = item.get("snippet", {}).get("description", "") or ""
                chapters = count_description_chapters(desc)
                for target in by_vid.get(vid, []):
                    if dur_ms > 0:
                        target["duration_ms"] = dur_ms
                    if views > target.get("view_count", 0):
                        target["view_count"] = views
                    target["like_count"] = max(likes, int(target.get("like_count", 0)))
                    target["comment_count"] = max(comments, int(target.get("comment_count", 0)))
                    target["chapter_count"] = max(chapters, int(target.get("chapter_count", 0)))
        except requests.RequestException:
            continue


def compute_age_hours(published_iso: str, now_utc: Optional[dt.datetime] = None) -> float:
    if not published_iso:
        return 360.0
    now = now_utc or dt.datetime.now(dt.timezone.utc)
    try:
        parsed = dt.datetime.fromisoformat(published_iso.replace("Z", "+00:00"))
        if parsed.tzinfo is None:
            parsed = parsed.replace(tzinfo=dt.timezone.utc)
        delta_hours = (now - parsed).total_seconds() / 3600.0
        return max(0.0, delta_hours)
    except ValueError:
        return 360.0


def fetch_open_library_cover(session: requests.Session, title: str, author: str) -> str:
    clean_t = sanitize_title(title).split("—")[0].strip()
    if not clean_t:
        return ""
    url = f"https://openlibrary.org/search.json?title={quote_plus(clean_t)}&limit=3"
    if author:
        url += f"&author={quote_plus(author)}"
    try:
        resp = session.get(url, headers={"User-Agent": USER_AGENT}, timeout=10)
        if resp.status_code != 200:
            return ""
        docs = resp.json().get("docs", [])
        for doc in docs:
            cover_id = doc.get("cover_i")
            if cover_id:
                return f"https://covers.openlibrary.org/b/id/{cover_id}-M.jpg?default=false"
    except requests.RequestException:
        pass
    return ""


def fetch_curated_channel_shows(
    session: requests.Session,
    seeds: List[ChannelSeed],
    api_key: str,
) -> List[Dict]:
    if not api_key:
        return []
    shows: List[Dict] = []
    for seed in seeds:
        if seed.role != "PODCASTER" or not seed.channel_id:
            continue
        pl_url = (
            "https://www.googleapis.com/youtube/v3/playlists"
            f"?part=snippet,contentDetails&channelId={seed.channel_id}&maxResults=12&key={api_key}"
        )
        try:
            resp = session.get(pl_url, timeout=12)
            if resp.status_code != 200:
                continue
            items = resp.json().get("items", [])
        except requests.RequestException:
            continue

        for pl in items:
            pl_id = pl.get("id", "").strip()
            snippet = pl.get("snippet", {})
            ep_count = int(pl.get("contentDetails", {}).get("itemCount", 0) or 0)
            title = sanitize_title(snippet.get("title", ""))
            if not pl_id or not is_clean_show_playlist(title, seed.title, ep_count):
                continue
            thumbs = snippet.get("thumbnails", {})
            thumb = (
                thumbs.get("high", {}).get("url")
                or thumbs.get("medium", {}).get("url")
                or thumbs.get("default", {}).get("url")
                or ""
            )
            # Sample first 6 videos in playlist for duration depth & viewership retention check
            sample_vids: List[str] = []
            try:
                pi_resp = session.get(
                    "https://www.googleapis.com/youtube/v3/playlistItems"
                    f"?part=contentDetails&playlistId={pl_id}&maxResults=6&key={api_key}",
                    timeout=10,
                )
                if pi_resp.status_code == 200:
                    sample_vids = [
                        it.get("contentDetails", {}).get("videoId", "")
                        for it in pi_resp.json().get("items", [])
                        if it.get("contentDetails", {}).get("videoId")
                    ]
            except requests.RequestException:
                pass

            durs: List[int] = []
            views_list: List[int] = []
            if sample_vids:
                try:
                    v_resp = session.get(
                        "https://www.googleapis.com/youtube/v3/videos"
                        f"?part=contentDetails,statistics&id={','.join(sample_vids)}&key={api_key}",
                        timeout=10,
                    )
                    if v_resp.status_code == 200:
                        for v in v_resp.json().get("items", []):
                            dm = parse_iso8601_duration_ms(v.get("contentDetails", {}).get("duration", ""))
                            if dm > 0:
                                durs.append(dm)
                            vc = int(v.get("statistics", {}).get("viewCount", 0) or 0)
                            if vc > 0:
                                views_list.append(vc)
                except requests.RequestException:
                    pass

            median_dur = sorted(durs)[len(durs) // 2] if durs else 0
            avg_views = int(sum(views_list) / len(views_list)) if views_list else 0
            q_score = score_show_quality(
                title=title,
                channel_name=seed.title,
                episode_count=ep_count,
                median_duration_ms=median_dur,
                avg_view_count=avg_views,
                is_official_channel=True,
            )
            if q_score <= 0.0:
                continue
            shows.append({
                "slug": f"ytp:{pl_id}",
                "parent_channel_slug": f"ytch:{seed.handle}",
                "parent_channel_name": seed.title,
                "title": title,
                "language": seed.language,
                "episode_count": ep_count,
                "artwork_url": thumb,
                "topic_tags": seed.subtitle,
                "quality_score": q_score,
            })

    shows.sort(key=lambda s: s.get("quality_score", 0.0), reverse=True)
    # Cap 2 shows per channel so diverse creators surface cleanly
    diversified: List[Dict] = []
    counts: Dict[str, int] = {}
    for s in shows:
        key = s["parent_channel_slug"].lower()
        if counts.get(key, 0) >= 2:
            continue
        counts[key] = counts.get(key, 0) + 1
        diversified.append(s)
    return diversified[:32]


def discover_dynamic_topic_candidates(
    session: requests.Session,
    api_key: str,
    existing_channel_ids: set,
) -> tuple[List[ChannelSeed], List[Dict]]:
    """Discovers non-hardcoded long-form spoken channels and episodes via YouTube Data API topic search."""
    if not api_key:
        return [], []
    discovered_seeds: List[ChannelSeed] = []
    discovered_episodes: List[Dict] = []
    seen_ch = set(existing_channel_ids)
    for lang, query in DYNAMIC_DISCOVERY_SEEDS:
        url = (
            "https://www.googleapis.com/youtube/v3/search"
            f"?part=snippet&type=video&videoDuration=long&maxResults=10&q={quote_plus(query)}&key={api_key}"
        )
        try:
            resp = session.get(url, timeout=12)
            if resp.status_code != 200:
                continue
            for item in resp.json().get("items", []):
                sn = item.get("snippet", {})
                vid = item.get("id", {}).get("videoId", "").strip()
                ch_id = sn.get("channelId", "").strip()
                ch_title = sanitize_title(sn.get("channelTitle", ""))
                raw_title = sn.get("title", "").strip()
                clean_title = sanitize_title(raw_title)
                if not vid or not ch_id or not clean_title or not ch_title:
                    continue
                if not is_clean_item(clean_title, "PODCASTER", 0, creator=ch_title):
                    continue
                handle = ch_id
                if ch_id not in seen_ch and len(discovered_seeds) < 16:
                    seen_ch.add(ch_id)
                    discovered_seeds.append(
                        ChannelSeed(
                            handle=handle,
                            channel_id=ch_id,
                            title=ch_title,
                            subtitle=query,
                            language=lang,
                            role="PODCASTER",
                        )
                    )
                thumbs = sn.get("thumbnails", {})
                thumb = (
                    thumbs.get("high", {}).get("url")
                    or thumbs.get("medium", {}).get("url")
                    or f"https://i.ytimg.com/vi/{vid}/mqdefault.jpg"
                )
                discovered_episodes.append({
                    "slug": f"ytv:{vid}",
                    "video_id": vid,
                    "series_slug": f"ytch:{handle}",
                    "series_title": ch_title,
                    "role": "PODCASTER",
                    "language": lang,
                    "title": clean_title,
                    "published_at": sn.get("publishedAt", ""),
                    "description": (sn.get("description", "") or "")[:400],
                    "view_count": 0,
                    "duration_ms": 0,
                    "thumbnail_url": thumb,
                    "creator_handle": handle,
                })
        except requests.RequestException:
            continue
    return discovered_seeds, discovered_episodes


def collect_all_candidates(
    youtube_api_key: str = "",
    existing_covers: Optional[Dict[str, str]] = None,
    existing_durations: Optional[Dict[str, int]] = None,
) -> Dict:
    session = requests.Session()
    session.headers.update({"User-Agent": USER_AGENT})
    known_covers = existing_covers or {}
    known_durations = existing_durations or {}
    now_utc = dt.datetime.now(dt.timezone.utc)

    raw_episodes: List[Dict] = []
    bootstrap_ids = {s.channel_id for s in CURATED_CHANNELS if s.channel_id}
    dynamic_seeds, dynamic_eps = discover_dynamic_topic_candidates(session, youtube_api_key, bootstrap_ids)
    all_channel_seeds = CURATED_CHANNELS + dynamic_seeds
    for seed in all_channel_seeds:
        if seed.role == "AUDIOBOOK":
            continue
        raw_episodes.extend(fetch_channel_rss_entries(session, seed))
    raw_episodes.extend(dynamic_eps)

    for ep in raw_episodes:
        if ep["slug"] in known_durations and known_durations[ep["slug"]] > 0:
            ep["duration_ms"] = known_durations[ep["slug"]]

    batch_enrich_youtube_api_durations(session, raw_episodes, youtube_api_key)

    clean_episodes: List[Dict] = []
    by_channel_velocities: Dict[str, List[float]] = {}
    for ep in raw_episodes:
        if not is_clean_item(ep["title"], ep["role"], ep["duration_ms"], creator=ep.get("series_title", "")):
            continue
        age_h = compute_age_hours(ep["published_at"], now_utc)
        vel = round(compute_velocity_score(ep["view_count"], age_h), 6)
        ep["age_hours"] = round(age_h, 2)
        ep["velocity_score"] = vel
        by_channel_velocities.setdefault(ep["series_slug"], []).append(vel)
        clean_episodes.append(ep)

    baseline_by_channel: Dict[str, float] = {}
    for s_slug, vels in by_channel_velocities.items():
        positive = sorted(v for v in vels if v > 0.0)
        baseline_by_channel[s_slug] = positive[len(positive) // 2] if positive else 0.35

    for ep in clean_episodes:
        baseline = max(0.08, baseline_by_channel.get(ep["series_slug"], 0.35))
        vel = float(ep.get("velocity_score", 0.0))
        surge = round(min(6.0, max(0.2, vel / baseline)), 3) if vel > 0.0 else 1.0
        ep["surge_ratio"] = surge

    top_heatmap_ids = [
        e["video_id"]
        for e in sorted(clean_episodes, key=lambda x: x.get("velocity_score", 0.0) * x.get("surge_ratio", 1.0), reverse=True)
        if e.get("role") == "PODCASTER"
    ][:20]
    heatmap_peaks = extract_youtube_retention_signals(session, top_heatmap_ids, max_inspect=20)

    for ep in clean_episodes:
        low_title = ep.get("title", "").lower()
        is_audio_only_title = "audio only" in low_title or "jukebox" in low_title
        chap_count = int(ep.get("chapter_count") or count_description_chapters(ep.get("description", "")))
        peak = float(heatmap_peaks.get(ep["video_id"], 0.50))
        likes = int(ep.get("like_count", 0))
        comments = int(ep.get("comment_count", 0))
        ep["chapter_count"] = chap_count
        ep["most_replayed_peak"] = peak
        ep["like_count"] = likes
        ep["comment_count"] = comments
        ep["retention_score"] = compute_composite_retention_score(
            velocity=float(ep.get("velocity_score", 0.0)),
            surge_ratio=float(ep.get("surge_ratio", 1.0)),
            views=int(ep.get("view_count", 0)),
            likes=likes,
            comments=comments,
            most_replayed_peak=peak,
            chapter_count=chap_count,
            duration_ms=int(ep.get("duration_ms", 0)),
        )
        ep["is_visual_podcast"] = ep["role"] == "PODCASTER" and not is_audio_only_title
        ep["is_hero_eligible"] = (
            ep.get("age_hours", 999.0) <= 336.0
            and (ep["duration_ms"] >= MIN_TRENDING_PODCAST_SEC * 1000 or ep["duration_ms"] == 0)
            and bool(ep.get("thumbnail_url"))
        )

    # Dynamically discover classic English/Hindi books via LibriVox + Archive.org (zero hardcoded list)
    audiobooks: List[Dict] = (
        fetch_librivox_books(session, existing_covers=known_covers, limit=36)
        + fetch_archive_spoken_books(session, existing_covers=known_covers, limit=24)
    )

    channels: List[Dict] = [
        {
            "slug": f"ytch:{c.handle}",
            "channel_uc_id": c.channel_id,
            "role": c.role,
            "title": c.title,
            "author_or_host": c.title,
            "language": c.language,
            "subtitle": c.subtitle,
            "artwork_url": "",
        }
        for c in all_channel_seeds
    ]
    itunes_podcasts = fetch_itunes_podcast_discovery(
        session,
        [q for _, q in DYNAMIC_DISCOVERY_SEEDS],
        limit_per_term=4,
    )
    seen_ch_slugs = {c["slug"] for c in channels}
    for pod in itunes_podcasts:
        if pod["slug"] not in seen_ch_slugs:
            channels.append(pod)
            seen_ch_slugs.add(pod["slug"])

    curated_shows = fetch_curated_channel_shows(session, all_channel_seeds, youtube_api_key)
    ytm_hub = fetch_ytm_podcasts_hub(session)
    seen_show_slugs = {s["slug"] for s in curated_shows}
    for s in ytm_hub.get("shows", []):
        if s["slug"] not in seen_show_slugs:
            curated_shows.append(s)
            seen_show_slugs.add(s["slug"])
    seen_ep_slugs = {e["slug"] for e in clean_episodes}
    for ep in ytm_hub.get("episodes", []):
        if ep["slug"] not in seen_ep_slugs:
            ep["velocity_score"] = 0.45
            ep["surge_ratio"] = 1.0
            ep["retention_score"] = 0.55
            ep["most_replayed_peak"] = 0.50
            ep["is_visual_podcast"] = True
            ep["is_hero_eligible"] = False
            clean_episodes.append(ep)
            seen_ep_slugs.add(ep["slug"])

    return {
        "generated_at": now_utc.isoformat(),
        "channels": channels,
        "audiobooks": audiobooks,
        "episodes": clean_episodes,
        "shows": curated_shows,
    }
