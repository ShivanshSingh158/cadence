"""Fetches UULF feeds, batches YouTube Data API v3 durations, and enriches Open Library covers."""

import datetime as dt
import xml.etree.ElementTree as ET
from typing import Dict, List, Optional
from urllib.parse import quote_plus
import requests

from .channels_registry import CURATED_AUDIOBOOK_SEEDS, CURATED_CHANNELS, ChannelSeed
from .purity_gate import (
    MIN_TRENDING_PODCAST_SEC,
    compute_velocity_score,
    is_clean_item,
    parse_iso8601_duration_ms,
    sanitize_title,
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
        if not vid or not raw_title:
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
            f"?part=contentDetails,statistics&id={','.join(chunk)}&key={api_key}"
        )
        try:
            resp = session.get(url, timeout=15)
            if resp.status_code != 200:
                continue
            for item in resp.json().get("items", []):
                vid = item.get("id", "")
                iso_dur = item.get("contentDetails", {}).get("duration", "")
                dur_ms = parse_iso8601_duration_ms(iso_dur)
                views = int(item.get("statistics", {}).get("viewCount", 0) or 0)
                for target in by_vid.get(vid, []):
                    if dur_ms > 0:
                        target["duration_ms"] = dur_ms
                    if views > target.get("view_count", 0):
                        target["view_count"] = views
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
    for seed in CURATED_CHANNELS:
        if seed.role == "AUDIOBOOK":
            continue
        raw_episodes.extend(fetch_channel_rss_entries(session, seed))

    for ep in raw_episodes:
        if ep["slug"] in known_durations and known_durations[ep["slug"]] > 0:
            ep["duration_ms"] = known_durations[ep["slug"]]

    batch_enrich_youtube_api_durations(session, raw_episodes, youtube_api_key)

    clean_episodes: List[Dict] = []
    for ep in raw_episodes:
        if not is_clean_item(ep["title"], ep["role"], ep["duration_ms"]):
            continue
        age_h = compute_age_hours(ep["published_at"], now_utc)
        ep["age_hours"] = round(age_h, 2)
        ep["velocity_score"] = round(compute_velocity_score(ep["view_count"], age_h), 6)
        ep["is_hero_eligible"] = (
            ep["duration_ms"] == 0 or ep["duration_ms"] >= MIN_TRENDING_PODCAST_SEC * 1000
        )
        clean_episodes.append(ep)

    audiobooks: List[Dict] = []
    for book in CURATED_AUDIOBOOK_SEEDS:
        slug = book["slug"]
        cover_url = known_covers.get(slug, "")
        if not cover_url:
            cover_url = fetch_open_library_cover(session, book["title"], book["author"])
        audiobooks.append({
            "slug": slug,
            "role": "AUDIOBOOK",
            "title": sanitize_title(book["title"]),
            "author_or_host": book["author"],
            "language": book["language"],
            "artwork_url": cover_url,
            "query": book["query"],
        })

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
        for c in CURATED_CHANNELS
    ]

    return {
        "generated_at": now_utc.isoformat(),
        "channels": channels,
        "audiobooks": audiobooks,
        "episodes": clean_episodes,
    }
