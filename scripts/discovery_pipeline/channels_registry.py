"""Minimal 6-anchor emergency bootstrap seeds & dynamic seed topic descriptors (zero hardcoded books)."""

from dataclasses import dataclass
from typing import List, Tuple


@dataclass(frozen=True)
class ChannelSeed:
    handle: str
    channel_id: str
    title: str
    subtitle: str
    language: str
    role: str  # "PODCASTER" | "DISCOURSE" | "AUDIOBOOK"


# Emergency 6-anchor bootstrap only; channels, shows & books scale dynamically via UULF, iTunes, LibriVox & Archive.
CURATED_CHANNELS: List[ChannelSeed] = [
    ChannelSeed("@DwarkeshPatel", "UCXl4i9dYBrFOabk0xGmbkRA", "Dwarkesh Podcast", "History, science & deep long-form interviews", "english", "PODCASTER"),
    ChannelSeed("@restishistorypod", "UCUYK0BJZF3yNb2fw1EdAXUQ", "The Rest Is History", "Narrative history, civilizations & ideas", "english", "PODCASTER"),
    ChannelSeed("@SyllabuswithRohit", "UCNZnK6NfDQ9VM5prellZhPw", "Syllabus with Rohit", "Philosophy, classic books & deep thinking", "hindi", "PODCASTER"),
    ChannelSeed("@Dostcast", "UCpeRzRS1b1NvY4og1huE7jw", "Dostcast", "Candid Hindi podcasts on culture & science", "hindi", "PODCASTER"),
    ChannelSeed("@OSHOInternational", "UCS0s6BFzIcvC2gTH52_vBEA", "OSHO International", "Original English talks on meditation & Zen", "english", "DISCOURSE"),
    ChannelSeed("@OSHOHindi", "UC6Qv9cHXwzTTAczQud_6WzA", "OSHO Hindi", "Original Hindi discourses on Dhyan & Gita", "hindi", "DISCOURSE"),
]

# Base topic seeds supplemented dynamically by user interests & trending queries.
DYNAMIC_DISCOVERY_SEEDS: List[Tuple[str, str]] = [
    ("english", "philosophy consciousness history podcast"),
    ("english", "science technology deep interview podcast"),
    ("hindi", "hindi literature philosophy history podcast"),
    ("hindi", "vedanta meditation awareness hindi discourse"),
]
