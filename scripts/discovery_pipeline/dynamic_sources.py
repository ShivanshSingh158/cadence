"""Dynamic multi-source spoken catalog (LibriVox, Internet Archive, iTunes, YouTube heatmaps)."""

import json
import math
import re
from typing import Dict, List, Optional
from urllib.parse import quote_plus
import requests

from .purity_gate import is_clean_item, sanitize_title

_CHAPTER_LINE = re.compile(r"(?:^|\n)\s*[\[\(]?\d{1,2}:\d{2}(?::\d{2})?[\]\)]?\s*[-–:|]?\s*\S")
_HEAT_MARKERS = re.compile(r'"heatMarkerRenderer"\s*:\s*\{[^}]*?"intensityScoreNormalized"\s*:\s*([0-9.]+)')


def count_description_chapters(description: str) -> int:
    if not description:
        return 0
    return min(40, len(_CHAPTER_LINE.findall(description)))


def compute_engagement_wilson(views: int, likes: int, comments: int) -> float:
    safe_views = max(views, 500)
    weighted = max(0, likes) + (4 * max(0, comments))
    ratio = weighted / float(safe_views)
    # Typical strong podcast video hits 2%-6% weighted engagement ratio
    return min(1.0, max(0.0, ratio / 0.05))


def compute_composite_retention_score(
    velocity: float,
    surge_ratio: float,
    views: int,
    likes: int,
    comments: int,
    most_replayed_peak: float,
    chapter_count: int,
    duration_ms: int,
) -> float:
    surge_norm = min(1.0, max(0.0, (surge_ratio - 0.5) / 2.5))
    eng_score = compute_engagement_wilson(views, likes, comments) if (likes > 0 or comments > 0) else 0.42
    vel_norm = min(1.0, max(0.0, velocity / 1.15))
    heatmap_norm = min(1.0, max(0.0, most_replayed_peak))
    dur_sweet = 1.0 if duration_ms >= 1_200_000 else (0.65 if duration_ms >= 480_000 else 0.45)
    chap_bonus = min(1.0, chapter_count / 6.0)
    structure_score = (0.55 * dur_sweet) + (0.45 * chap_bonus)
    return round(
        (0.32 * surge_norm)
        + (0.25 * eng_score)
        + (0.20 * heatmap_norm)
        + (0.13 * vel_norm)
        + (0.10 * structure_score),
        4,
    )


def extract_youtube_retention_signals(
    session: requests.Session,
    video_ids: List[str],
    max_inspect: int = 24,
) -> Dict[str, float]:
    """Extracts public Most-Replayed heatmap peak intensity from watch HTML for top candidates."""
    peaks: Dict[str, float] = {}
    for vid in video_ids[:max_inspect]:
        if not vid:
            continue
        try:
            resp = session.get(
                f"https://www.youtube.com/watch?v={vid}&hl=en",
                headers={"Accept-Language": "en-US,en;q=0.9"},
                timeout=8,
            )
            if resp.status_code != 200 or not resp.text:
                continue
            raw_scores = [float(x) for x in _HEAT_MARKERS.findall(resp.text)]
            if len(raw_scores) >= 6:
                # Ignore first 8% intro replay bump; take 90th-percentile peak from core talk
                tail = raw_scores[max(1, len(raw_scores) // 12):]
                tail_sorted = sorted(tail)
                p90 = tail_sorted[int(len(tail_sorted) * 0.90)]
                peaks[vid] = round(min(1.0, max(0.0, p90)), 3)
        except (requests.RequestException, ValueError):
            continue
    return peaks


def fetch_open_library_cover(session: requests.Session, title: str, author: str = "") -> str:
    clean_t = sanitize_title(title).split("—")[0].strip()
    if not clean_t:
        return ""
    url = f"https://openlibrary.org/search.json?title={quote_plus(clean_t)}&limit=3"
    if author:
        url += f"&author={quote_plus(author)}"
    try:
        resp = session.get(url, timeout=8)
        if resp.status_code != 200:
            return ""
        for doc in resp.json().get("docs", []):
            cover_id = doc.get("cover_i")
            if cover_id:
                return f"https://covers.openlibrary.org/b/id/{cover_id}-M.jpg?default=false"
    except requests.RequestException:
        pass
    return ""


def fetch_librivox_books(
    session: requests.Session,
    existing_covers: Optional[Dict[str, str]] = None,
    limit: int = 36,
) -> List[Dict]:
    """Fetches public-domain unabridged audiobooks dynamically from LibriVox API."""
    known = existing_covers or {}
    books: List[Dict] = []
    genres = ("Philosophy", "Literature", "Fiction", "History", "Poetry", "Science", "Religion")
    for genre in genres:
        if len(books) >= limit:
            break
        url = f"https://librivox.org/api/feed/audiobooks/?format=json&extended=1&genre={quote_plus(genre)}&limit=15"
        try:
            resp = session.get(url, timeout=10)
            if resp.status_code != 200:
                continue
            raw_list = resp.json().get("books", [])
        except (requests.RequestException, ValueError):
            continue

        for item in raw_list:
            bid = str(item.get("id", "")).strip()
            title = sanitize_title(item.get("title", ""))
            total_sec = int(item.get("totaltimesecs") or 0)
            lang = (item.get("language") or "English").strip().lower()
            if not bid or not title or total_sec < 1800 or lang not in ("english", "hindi"):
                continue
            authors = item.get("authors") or []
            author_name = ""
            if authors and isinstance(authors, list):
                first = authors[0]
                author_name = f"{first.get('first_name', '')} {first.get('last_name', '')}".strip()
            slug = f"yts:{lang}:lv_{bid}:{title} {author_name} full audiobook {lang}".strip()
            cover = known.get(slug) or fetch_open_library_cover(session, title, author_name)
            hours = max(1, round(total_sec / 3600.0))
            if any(b["slug"] == slug for b in books):
                continue
            books.append({
                "slug": slug,
                "role": "AUDIOBOOK",
                "title": title,
                "author_or_host": author_name or "LibriVox Classic",
                "language": lang,
                "subtitle": f"{hours}h unabridged",
                "artwork_url": cover,
                "query": f"{title} {author_name} full audiobook {lang}".strip(),
                "rss_url": item.get("url_rss", ""),
            })
            if len(books) >= limit:
                break
    return books


def fetch_archive_spoken_books(
    session: requests.Session,
    existing_covers: Optional[Dict[str, str]] = None,
    limit: int = 24,
) -> List[Dict]:
    """Discovers public-domain Hindi Sahitya & classic philosophy audiobooks on Internet Archive."""
    known = existing_covers or {}
    books: List[Dict] = []
    queries = (
        ("hindi", '((language:(Hindi OR hindi) OR title:(Premchand OR Godaan OR Gaban OR Nirmala OR Rashmirathi OR Madhushala OR Gita OR Vivekananda OR Chanakya OR Tagore)) AND mediatype:audio AND NOT title:(Episode OR Podcast))'),
        ("english", '(subject:(philosophy OR meditation OR classics OR literature OR history) AND collection:librivoxaudio AND mediatype:audio AND NOT title:(Episode OR Podcast))'),
    )
    for lang, q in queries:
        url = (
            "https://archive.org/advancedsearch.php"
            f"?q={quote_plus(q)}&fl[]=identifier,title,creator,downloads&sort[]=downloads+desc&rows=18&page=1&output=json"
        )
        try:
            resp = session.get(url, timeout=10)
            if resp.status_code != 200:
                continue
            docs = resp.json().get("response", {}).get("docs", [])
        except (requests.RequestException, ValueError):
            continue

        for doc in docs:
            ident = (doc.get("identifier") or "").strip()
            raw_title = doc.get("title")
            if isinstance(raw_title, list):
                raw_title = raw_title[0] if raw_title else ""
            title = sanitize_title(str(raw_title or ""))
            creator = doc.get("creator")
            if isinstance(creator, list):
                creator = creator[0] if creator else ""
            author = str(creator or "").strip()
            if not ident or not title or not is_clean_item(title, "AUDIOBOOK", 3_600_000):
                continue
            slug = f"yts:{lang}:arch_{ident}:{title} {author} audiobook".strip()
            if any(b["slug"] == slug for b in books):
                continue
            cover = known.get(slug) or fetch_open_library_cover(session, title, author)
            books.append({
                "slug": slug,
                "role": "AUDIOBOOK",
                "title": title,
                "author_or_host": author or "Public Archive",
                "language": lang,
                "subtitle": "Unabridged recording",
                "artwork_url": cover,
                "query": f"{title} {author} audiobook".strip(),
            })
            if len(books) >= limit:
                return books
    return books


def fetch_itunes_podcast_discovery(
    session: requests.Session,
    topic_terms: List[str],
    limit_per_term: int = 4,
) -> List[Dict]:
    """Discovers non-hardcoded spoken podcasts dynamically via iTunes Search API."""
    discovered: List[Dict] = []
    seen_feeds = set()
    for term in topic_terms[:6]:
        try:
            resp = session.get(
                f"https://itunes.apple.com/search?media=podcast&entity=podcast&term={quote_plus(term)}&limit={limit_per_term}",
                timeout=8,
            )
            if resp.status_code != 200:
                continue
            results = resp.json().get("results", [])
        except (requests.RequestException, ValueError):
            continue

        for item in results:
            feed_url = (item.get("feedUrl") or "").strip()
            name = sanitize_title(item.get("collectionName") or item.get("trackName") or "")
            artist = (item.get("artistName") or name).strip()
            art = (item.get("artworkUrl600") or item.get("artworkUrl100") or "").strip()
            if not feed_url or not name or feed_url in seen_feeds:
                continue
            if not is_clean_item(name, "PODCASTER", 1_800_000):
                continue
            seen_feeds.add(feed_url)
            track_count = int(item.get("trackCount") or 0)
            lang = "hindi" if any("\u0900" <= c <= "\u097F" for c in name) or "hindi" in term.lower() else "english"
            discovered.append({
                "slug": f"rss:{feed_url}",
                "channel_uc_id": "",
                "role": "PODCASTER",
                "title": name,
                "author_or_host": artist,
                "language": lang,
                "subtitle": f"{item.get('primaryGenreName', 'Podcast')} • {track_count} eps" if track_count > 0 else "Spoken Podcast",
                "artwork_url": art,
            })
    return discovered


def _extract_ytm_runs_text(obj: Optional[Dict]) -> str:
    if not isinstance(obj, dict):
        return ""
    if obj.get("simpleText"):
        return str(obj["simpleText"]).strip()
    runs = obj.get("runs") or []
    return "".join(str(r.get("text", "")) for r in runs if isinstance(r, dict)).strip()


def fetch_ytm_podcasts_hub(
    session: requests.Session,
    max_shows: int = 24,
    max_episodes: int = 30,
) -> Dict[str, List[Dict]]:
    """
    Scrapes YouTube Music's anonymous `FEmusic_podcasts` hub (`WEB_REMIX`) to pull structured
    spoken podcast shows and episodes for the CDN discovery bundle without needing an API key.
    """
    shows: List[Dict] = []
    episodes: List[Dict] = []
    seen_show_slugs = set()
    seen_ep_vids = set()

    payload = {
        "context": {
            "client": {
                "clientName": "WEB_REMIX",
                "clientVersion": "1.20250219.01.00",
                "hl": "en",
                "gl": "US",
            }
        },
        "browseId": "FEmusic_podcasts",
    }
    headers = {
        "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36",
        "Origin": "https://music.youtube.com",
        "Referer": "https://music.youtube.com/",
        "X-YouTube-Client-Name": "67",
        "X-YouTube-Client-Version": "1.20250219.01.00",
    }
    try:
        resp = session.post(
            "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false",
            json=payload,
            headers=headers,
            timeout=10,
        )
        if resp.status_code != 200:
            return {"shows": [], "episodes": []}
        root = resp.json()
    except (requests.RequestException, ValueError):
        return {"shows": [], "episodes": []}

    def walk(node):
        if isinstance(node, list):
            for x in node:
                walk(x)
            return
        if not isinstance(node, dict):
            return

        two_row = node.get("musicTwoRowItemRenderer")
        if isinstance(two_row, dict):
            title = sanitize_title(_extract_ytm_runs_text(two_row.get("title")))
            subtitle = _extract_ytm_runs_text(two_row.get("subtitle"))
            nav = two_row.get("navigationEndpoint") or {}
            browse_id = ((nav.get("browseEndpoint") or {}).get("browseId") or "").strip()
            watch_vid = ((nav.get("watchEndpoint") or {}).get("videoId") or "").strip()
            thumbs = (((two_row.get("thumbnailRenderer") or {}).get("musicThumbnailRenderer") or {}).get("thumbnail") or {}).get("thumbnails") or []
            art = thumbs[-1].get("url", "") if thumbs else ""
            if art.startswith("//"):
                art = "https:" + art

            if title and browse_id and len(shows) < max_shows:
                clean_id = browse_id[2:] if browse_id.startswith("VL") else browse_id
                slug = f"ytch:{clean_id}" if clean_id.startswith("UC") else f"ytp:{clean_id}"
                if slug not in seen_show_slugs and is_clean_item(title, "PODCASTER", 1_800_000):
                    seen_show_slugs.add(slug)
                    lang = "hindi" if any("\u0900" <= c <= "\u097F" for c in title) else "english"
                    shows.append({
                        "slug": slug,
                        "parent_channel_slug": slug if clean_id.startswith("UC") else "ytch:FEmusic_podcasts",
                        "parent_channel_name": subtitle or "YouTube Podcasts",
                        "title": title,
                        "language": lang,
                        "episode_count": 0,
                        "artwork_url": art,
                        "topic_tags": "podcast,ytm",
                        "quality_score": 0.78,
                    })
            elif title and watch_vid and len(episodes) < max_episodes:
                if watch_vid not in seen_ep_vids and is_clean_item(title, "PODCASTER", 1_200_000):
                    seen_ep_vids.add(watch_vid)
                    lang = "hindi" if any("\u0900" <= c <= "\u097F" for c in title) else "english"
                    episodes.append({
                        "slug": f"ytv:{watch_vid}",
                        "video_id": watch_vid,
                        "series_slug": "ytp:FEmusic_podcasts",
                        "series_title": subtitle or "YouTube Podcasts",
                        "role": "PODCASTER",
                        "language": lang,
                        "title": title,
                        "published_at": "",
                        "description": "",
                        "view_count": 0,
                        "duration_ms": 1_800_000,
                        "thumbnail_url": art or f"https://i.ytimg.com/vi/{watch_vid}/mqdefault.jpg",
                        "creator_handle": "",
                    })

        for v in node.values():
            walk(v)

    walk(root)
    return {"shows": shows, "episodes": episodes}
