"""Purity rules, SEO title sanitization, ISO-8601 duration parsing, and View Velocity scoring."""

import math
import re
from typing import Optional

MIN_SPOKEN_SEC = 360
MIN_TRENDING_PODCAST_SEC = 1200

_SEO_BRACKETS = re.compile(
    r"\s*[\[\(]\s*(?:full\s+(?:podcast|audiobook|episode|video|lecture|talk|discourse)|unabridged|hindi\s+audiobook|english\s+audiobook|official\s+(?:video|audio)|hd|4k|audio\s+only)[^\]\)]*[\]\)]",
    re.IGNORECASE,
)
_PIPE_TAIL = re.compile(r"\s*\|\|?.*$")
_HASH_TAIL = re.compile(r"(?:\s+#[^\s#]+)+$")
_INTERNAL_JARGON = re.compile(
    r"\b(?:real\s+book|tier\s*0|audited\s+podcast|new\s+match|spoken\s+channel)\b",
    re.IGNORECASE,
)
_MULTI_WS = re.compile(r"\s{2,}")
_ISO_DUR = re.compile(r"^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$")

_BLOCK_TERMS = (
    "official music video", "lyrical video", "full song", "lofi", "remix", "#shorts",
    "how to study", "failure to topper", "failure -> topper", "book summary",
    "audiobook summary", "book explained", "novel explained", "chapters explained",
    "in 10 minutes", "in 15 minutes", "in 5 minutes", "aaj ka rashifal", "horoscope",
    "kundli", "vastu", "bageshwar dham", "aniruddhacharya", "premanand ji",
    "gameplay", "valorant", "bgmi", "prank", "roast", "sigma male", "alpha male",
    "ranveer allahbadia", "beerbiceps", "raj shamani",
    "shocking crime", "crime cases", "dna, fingerprints", "ऐसी चोरी",
    "movie review", "movie vs real", "honest review", "trailer breakdown",
    "bitcoin crash", "crypto crash", "stock market crash",
    "sansad tv", "upsc", "ias ips", "ias | ips", "ifos",
)

_OSHO_TERMS = ("osho", "ओशो", "rajneesh", "रजनीश", "sambhog se samadhi")


def sanitize_title(raw: str) -> str:
    text = (raw or "").strip()
    if not text:
        return ""
    text = _SEO_BRACKETS.sub("", text)
    text = _PIPE_TAIL.sub("", text)
    text = _HASH_TAIL.sub("", text)
    text = _INTERNAL_JARGON.sub("", text)
    text = _MULTI_WS.sub(" ", text).strip().strip("-|•:").strip()
    return text or raw.strip()


def parse_iso8601_duration_ms(iso_duration: str) -> int:
    m = _ISO_DUR.match((iso_duration or "").strip().upper())
    if not m:
        return 0
    hours = int(m.group(1) or 0)
    mins = int(m.group(2) or 0)
    secs = int(m.group(3) or 0)
    return (hours * 3600 + mins * 60 + secs) * 1000


def compute_velocity_score(views: int, age_hours: float) -> float:
    safe_views = max(0, int(views))
    safe_hours = max(0.0, float(age_hours))
    return math.log10(safe_views + 1.0) / math.pow(safe_hours + 6.0, 0.85)


def is_osho_mentioned(text: str) -> bool:
    low = (text or "").lower()
    return any(t in low for t in _OSHO_TERMS)


_NEWS_NOISE_TERMS = (
    "breaking news", "live news", "interesting news", "daily news", "hindi news",
    "latest news", "news updates", "news clips", "viral video", "best clips",
    "parliament bulletin", "lok sabha live", "rajya sabha", "newsroom",
)

_SHOW_STRUCTURE_TERMS = (
    "episode", "part", "season", "chapter", "alif laila", "mimansa", "laal batti",
    "kitabwala", "baithak", "duniyadari", "history", "civilization", "revolution",
    "documentary", "storytelling", "dastangoi", "mahabharat", "ramayan",
    "philosophy", "mindscape", "podcast", "lecture", "series",
)


def is_clean_show_playlist(
    title: str,
    channel_name: str,
    episode_count: int,
    median_duration_ms: int = 0,
) -> bool:
    if episode_count < 4:
        return False
    low = (title or "").strip().lower()
    ch_low = (channel_name or "").strip().lower()
    if not low:
        return False
    if any(b in low for b in _BLOCK_TERMS) or any(n in low for n in _NEWS_NOISE_TERMS):
        return False
    if is_osho_mentioned(low) and "book" not in low:
        return False
    if ch_low and low.replace(" ", "") == ch_low.replace(" ", ""):
        return False
    has_struct = any(s in low for s in _SHOW_STRUCTURE_TERMS)
    if episode_count > 260 and not has_struct:
        return False
    if median_duration_ms > 0 and median_duration_ms < 480_000:
        return False
    return True


def score_show_quality(
    title: str,
    channel_name: str,
    episode_count: int,
    median_duration_ms: int,
    avg_view_count: int,
    is_official_channel: bool = True,
) -> float:
    if not is_clean_show_playlist(title, channel_name, episode_count, median_duration_ms):
        return 0.0
    if median_duration_ms >= 2_100_000:
        dur_score = 0.32
    elif median_duration_ms >= 1_200_000:
        dur_score = 0.26
    elif median_duration_ms >= 720_000:
        dur_score = 0.18
    elif median_duration_ms >= 480_000:
        dur_score = 0.10
    else:
        dur_score = 0.12

    if avg_view_count > 0:
        log_v = math.log10(float(avg_view_count) + 1.0)
        view_score = max(0.0, min(1.0, (log_v - 3.0) / 3.2)) * 0.28
    else:
        view_score = 0.08

    if 6 <= episode_count <= 80:
        binge_score = 0.18
    elif 4 <= episode_count <= 150:
        binge_score = 0.14
    elif episode_count <= 260:
        binge_score = 0.08
    else:
        binge_score = 0.04

    own_score = 0.20 if is_official_channel else 0.08
    struct_bonus = 0.08 if any(s in (title or "").lower() for s in _SHOW_STRUCTURE_TERMS) else 0.0
    return round(min(0.99, max(0.10, dur_score + view_score + binge_score + own_score + struct_bonus)), 3)


def is_clean_item(title: str, role: str, duration_ms: int = 0, creator: str = "") -> bool:
    low = f"{title or ''} {creator or ''}".lower()
    if any(b in low for b in _BLOCK_TERMS) or any(n in low for n in _NEWS_NOISE_TERMS):
        return False
    if duration_ms > 0 and duration_ms < MIN_SPOKEN_SEC * 1000:
        return False
    if role == "PODCASTER":
        if is_osho_mentioned(low) or "full audiobook" in low or "unabridged" in low:
            return False
    return True
