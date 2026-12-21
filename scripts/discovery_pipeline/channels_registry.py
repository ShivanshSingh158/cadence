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


# Zero hardcoded channel seeds; discovery populates dynamically via topic seeds, UULF, iTunes, LibriVox & Archive.
CURATED_CHANNELS: List[ChannelSeed] = []

# Base topic seeds supplemented dynamically by user interests & trending queries.
DYNAMIC_DISCOVERY_SEEDS: List[Tuple[str, str]] = [
    ("english", "philosophy consciousness history podcast"),
    ("english", "science technology deep interview podcast"),
    ("hindi", "hindi literature philosophy history podcast"),
    ("hindi", "vedanta meditation awareness hindi discourse"),
]
