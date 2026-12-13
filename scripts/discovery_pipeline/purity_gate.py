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
    "ranveer allahbadia", "beerbiceps", "raj shamani"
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


def is_clean_item(title: str, role: str, duration_ms: int = 0) -> bool:
    low = (title or "").lower()
    if any(b in low for b in _BLOCK_TERMS):
        return False
    if duration_ms > 0 and duration_ms < MIN_SPOKEN_SEC * 1000:
        return False
    if role == "PODCASTER":
        if is_osho_mentioned(low) or "full audiobook" in low or "unabridged" in low:
            return False
    return True
