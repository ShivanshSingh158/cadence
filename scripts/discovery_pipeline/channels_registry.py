"""Canonical curated channel and audiobook seeds matching Android YouTubeSpokenClient."""

from dataclasses import dataclass
from typing import List


@dataclass(frozen=True)
class ChannelSeed:
    handle: str
    channel_id: str
    title: str
    subtitle: str
    language: str
    role: str  # "PODCASTER" | "DISCOURSE" | "AUDIOBOOK"


CURATED_CHANNELS: List[ChannelSeed] = [
    # Podcasters (Hindi + English)
    ChannelSeed("@SyllabuswithRohit", "UCNZnK6NfDQ9VM5prellZhPw", "Syllabus with Rohit", "Philosophy, classic books, geopolitics & deep thinking", "hindi", "PODCASTER"),
    ChannelSeed("@TheLallantop", "UCx8Z14PpntdaxCt2hakbQLQ", "The Lallantop Baithak & Kitabwala", "Long-form Hindi conversations with authors, historians & thinkers", "hindi", "PODCASTER"),
    ChannelSeed("@Dostcast", "UCpeRzRS1b1NvY4og1huE7jw", "Dostcast", "Candid Hindi podcasts on culture, ideas, science & society", "hindi", "PODCASTER"),
    ChannelSeed("@nikhil.kamath", "UCnC8SAZzQiBGYVSKZ_S3y4Q", "WTF with Nikhil Kamath", "Long-form debates on tech, economics & society", "english", "PODCASTER"),
    ChannelSeed("@DwarkeshPatel", "UCXl4i9dYBrFOabk0xGmbkRA", "Dwarkesh Podcast", "History, science, AI & deep long-form interviews", "english", "PODCASTER"),
    ChannelSeed("@lexfridman", "UCSHZKyawb77ixDdsGog4iWA", "Lex Fridman Podcast", "Science, philosophy, history & consciousness talks", "english", "PODCASTER"),
    ChannelSeed("@hubermanlab", "UC2D2CMWXMOVWx7giW1n3LIg", "Huberman Lab", "Neuroscience, focus, sleep & cognition", "english", "PODCASTER"),
    ChannelSeed("@philosophizethispodcast", "UCjnpuIGovFFUBLG5BeHzTag", "Philosophize This!", "Deep accessible history of world philosophy & thinkers", "english", "PODCASTER"),
    ChannelSeed("@restishistorypod", "UCUYK0BJZF3yNb2fw1EdAXUQ", "The Rest Is History", "Masterful narrative history, civilizations & figures", "english", "PODCASTER"),
    ChannelSeed("@FallofCivilizations", "UCT6Y5JJPKe_JDMivpKgVXew", "Fall of Civilizations", "Long-form historical documentaries on ancient empires", "english", "PODCASTER"),
    ChannelSeed("@seancarroll", "UCRhV1rWIpm_pU19bBm_2RXw", "Sean Carroll's Mindscape", "Physics, consciousness, philosophy & complexity science", "english", "PODCASTER"),
    ChannelSeed("@ThinkSchool", "UCKZozRVHRYsYHGEyNKuhhdA", "Think School", "Indian history, geopolitics & structural case studies", "english", "PODCASTER"),
    ChannelSeed("@Vox", "UCLXo7UDZvByw2ixzpQCufnA", "Vox", "Deep-dive audio explainers & essays", "english", "PODCASTER"),
    ChannelSeed("@kurzgesagt", "UCsXVk37bltHxD1rDPwtNM8Q", "Kurzgesagt", "Philosophy, cosmos & big-picture science", "english", "PODCASTER"),
    ChannelSeed("@SansadTV", "UCISgnSNwqQ2i8lhCun3KtQg", "Sansad TV Documentaries", "Constitutional history, heritage & policy documentaries", "hindi", "PODCASTER"),
    ChannelSeed("@SahityaTak", "UC6c1617Hv9xPoV2XFiA7gGw", "Sahitya Tak", "Hindi literature, authors, poetry & classic book talks", "hindi", "PODCASTER"),
    # Osho & Contemplative Discourses
    ChannelSeed("@OSHOInternational", "UCS0s6BFzIcvC2gTH52_vBEA", "OSHO International", "Original English talks on meditation, awareness & Zen", "english", "DISCOURSE"),
    ChannelSeed("@OSHOHindi", "UC6Qv9cHXwzTTAczQud_6WzA", "OSHO Hindi", "Original Hindi discourses on Dhyan, Gita & Ashtavakra", "hindi", "DISCOURSE"),
    ChannelSeed("@VedantaNY", "UCZOKv_xnTzyLD9RJmbBUV9Q", "Vedanta Society of New York", "Swami Sarvapriyananda lectures on Advaita & Upanishads", "english", "DISCOURSE"),
    ChannelSeed("@dr.michaelsugrue", "UCFaYLR_1aryjfB7hLrKGRaQ", "Prof. Michael Sugrue", "University lectures on Plato, Marcus Aurelius & classics", "english", "DISCOURSE"),
    ChannelSeed("@academyofideas", "UCiRiQGCHGjDLT9FQXFW0I3A", "Academy of Ideas", "Carl Jung, Nietzsche, Dostoevsky & depth psychology essays", "english", "DISCOURSE"),
    # Audiobooks
    ChannelSeed("@GreatestAudioBooks", "UCf099SXtegD4kv9-M3GIgnw", "Greatest AudioBooks", "Unabridged classic literature & philosophy", "english", "AUDIOBOOK"),
    ChannelSeed("@LibriVoxAudiobooks", "UCsHiFXTYJrc6ZKK_HJMX6jA", "LibriVox Audiobooks", "Public-domain unabridged classic literature readings", "english", "AUDIOBOOK"),
]


CURATED_AUDIOBOOK_SEEDS = [
    {"slug": "yts:english:meditations_en", "title": "Meditations — Marcus Aurelius", "author": "Marcus Aurelius", "language": "english", "query": "meditations marcus aurelius full audiobook unabridged"},
    {"slug": "yts:english:crime_punishment_en", "title": "Crime and Punishment — Fyodor Dostoevsky", "author": "Fyodor Dostoevsky", "language": "english", "query": "crime and punishment dostoevsky full audiobook unabridged"},
    {"slug": "yts:english:siddhartha_en", "title": "Siddhartha — Hermann Hesse", "author": "Hermann Hesse", "language": "english", "query": "siddhartha hermann hesse full audiobook unabridged"},
    {"slug": "yts:english:mans_search_meaning_en", "title": "Man's Search for Meaning — Viktor Frankl", "author": "Viktor Frankl", "language": "english", "query": "man's search for meaning viktor frankl full audiobook"},
    {"slug": "yts:hindi:godaan_hi", "title": "Godaan — Munshi Premchand", "author": "Munshi Premchand", "language": "hindi", "query": "munshi premchand godaan full audiobook hindi"},
    {"slug": "yts:hindi:raja_yoga_hi", "title": "Raja Yoga & Karma Yoga — Swami Vivekananda", "author": "Swami Vivekananda", "language": "hindi", "query": "swami vivekananda karma yoga full audiobook hindi"},
    {"slug": "yts:hindi:rashmirathi_hi", "title": "Rashmirathi — Ramdhari Singh Dinkar", "author": "Ramdhari Singh Dinkar", "language": "hindi", "query": "ramdhari singh dinkar rashmirathi full audiobook hindi"},
    {"slug": "yts:hindi:gita_hi", "title": "Shrimad Bhagavad Gita (Complete Hindi)", "author": "Ved Vyasa", "language": "hindi", "query": "bhagavad gita complete unabridged audiobook hindi"},
    {"slug": "yts:english:orwell_1984_en", "title": "1984 — George Orwell", "author": "George Orwell", "language": "english", "query": "1984 george orwell full audiobook unabridged"},
    {"slug": "yts:english:art_of_war_en", "title": "The Art of War — Sun Tzu", "author": "Sun Tzu", "language": "english", "query": "the art of war sun tzu full audiobook unabridged"},
    {"slug": "yts:hindi:ashtavakra_hi", "title": "Ashtavakra Gita (Unabridged Hindi)", "author": "Ashtavakra", "language": "hindi", "query": "ashtavakra gita full audiobook hindi"},
    {"slug": "yts:english:gita_en", "title": "Bhagavad Gita (Unabridged English)", "author": "Ved Vyasa", "language": "english", "query": "bhagavad gita full audiobook english unabridged"},
]
