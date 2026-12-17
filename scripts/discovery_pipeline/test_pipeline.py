import tempfile
import unittest
from pathlib import Path

from .channels_registry import CURATED_CHANNELS, ChannelSeed
from .compute_embeddings import compute_role_locked_similarities
from .dynamic_sources import compute_composite_retention_score, count_description_chapters
from .fetch_uulf import parse_atom_entries, uulf_playlist_id
from .publish_bundle import build_home_bundle, write_vercel_bundle
from .purity_gate import (
    compute_velocity_score,
    is_clean_item,
    is_clean_show_playlist,
    parse_iso8601_duration_ms,
    sanitize_title,
    score_show_quality,
)


class DiscoveryPipelineTests(unittest.TestCase):
    def test_uulf_swap_and_atom_parse(self):
        self.assertEqual("UULFXl4i9dYBrFOabk0xGmbkRA", uulf_playlist_id("UCXl4i9dYBrFOabk0xGmbkRA"))
        seed = ChannelSeed("@DwarkeshPatel", "UCXl4i9dYBrFOabk0xGmbkRA", "Dwarkesh Podcast", "AI", "english", "PODCASTER")
        xml = """<?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns="http://www.w3.org/2005/Atom" xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/">
          <entry>
            <yt:videoId>abc123def45</yt:videoId>
            <link rel="alternate" href="https://www.youtube.com/watch?v=abc123def45"/>
            <title>François Chollet on ARC-AGI [Full Podcast] | Dwarkesh #ai</title>
            <published>2026-12-12T10:00:00+00:00</published>
            <media:group>
              <media:description>Deep technical dialogue.</media:description>
              <media:community><media:statistics views="142500"/></media:community>
            </media:group>
          </entry>
          <entry>
            <yt:videoId>short999999</yt:videoId>
            <link rel="alternate" href="https://www.youtube.com/shorts/short999999"/>
            <title>Is AI Good For Luxury Brands?</title>
            <published>2026-12-13T10:00:00+00:00</published>
          </entry>
        </feed>"""
        parsed = parse_atom_entries(xml, seed)
        self.assertEqual(1, len(parsed))
        self.assertEqual("François Chollet on ARC-AGI", parsed[0]["title"])
        self.assertEqual(142500, parsed[0]["view_count"])

    def test_purity_duration_velocity_and_sanitize(self):
        self.assertEqual(5040000, parse_iso8601_duration_ms("PT1H24M"))
        self.assertEqual("Man's Search for Meaning", sanitize_title("Man's Search for Meaning (Hindi Audiobook) | Viktor #books"))
        self.assertFalse(is_clean_item("Crime and Punishment Book Explained in 10 Minutes", "PODCASTER", 600_000))
        self.assertFalse(is_clean_item("Osho Zen Discourse", "PODCASTER", 3_600_000))
        self.assertTrue(compute_velocity_score(120_000, 12) > compute_velocity_score(500_000, 720))

    def test_role_locked_cosine_similarity_keeps_domains_separate(self):
        items = [
            {"slug": "ytch:@DwarkeshPatel", "role": "PODCASTER"},
            {"slug": "ytch:@lexfridman", "role": "PODCASTER"},
            {"slug": "ytch:@OSHOInternational", "role": "DISCOURSE"},
        ]
        vecs = {
            "ytch:@DwarkeshPatel": [0.9, 0.4, 0.1],
            "ytch:@lexfridman": [0.85, 0.5, 0.1],
            # Intentionally close raw vector to test hard role isolation
            "ytch:@OSHOInternational": [0.91, 0.41, 0.09],
        }
        sim = compute_role_locked_similarities(items, vecs, top_k=5)
        self.assertEqual(["ytch:@lexfridman"], sim["ytch:@DwarkeshPatel"])
        self.assertNotIn("ytch:@OSHOInternational", sim["ytch:@DwarkeshPatel"])

    def test_bundle_builder_and_write(self):
        collected = {
            "generated_at": "2026-12-13T10:00:00+00:00",
            "channels": [
                {"slug": "ytch:@DwarkeshPatel", "role": "PODCASTER", "title": "Dwarkesh Podcast", "author_or_host": "Dwarkesh Patel", "language": "english", "channel_uc_id": "UCXl4i9dYBrFOabk0xGmbkRA", "subtitle": "AI & Science"},
            ],
            "audiobooks": [
                {"slug": "yts:english:meditations_en", "role": "AUDIOBOOK", "title": "Meditations", "author_or_host": "Marcus Aurelius", "language": "english", "artwork_url": ""},
            ],
            "episodes": [
                {"slug": "ytv:ep1", "series_slug": "ytch:@DwarkeshPatel", "series_title": "Dwarkesh Podcast", "role": "PODCASTER", "language": "english", "title": "Ep 1", "age_hours": 10.0, "duration_ms": 5_000_000, "velocity_score": 0.45, "view_count": 90000, "published_at": "2026-12-12T10:00:00+00:00", "thumbnail_url": "", "creator_handle": "@DwarkeshPatel"},
            ],
        }
        bundle = build_home_bundle(collected, {"ytch:@DwarkeshPatel": ["ytch:@lexfridman"]})
        self.assertEqual(2, bundle["schema_version"])
        self.assertIn("paraphrase-multilingual-MiniLM-L12-v2", bundle["embedding_model"])
        self.assertEqual(1, len(bundle["trending_podcasts"]))
        self.assertIn("shows", bundle)
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "latest_v2.json"
            write_vercel_bundle(bundle, out)
            self.assertTrue(out.exists())
            self.assertTrue(out.with_suffix(".json.gz").exists())

    def test_show_curation_filters_noise_and_scores_long_form_shows(self):
        self.assertFalse(is_clean_show_playlist("Khabargaon Interesting News", "Sajid Choudhary", 117))
        self.assertTrue(is_clean_show_playlist("Alif Laila", "Khabargaon", 42, median_duration_ms=1_500_000))
        high = score_show_quality("Alif Laila", "Khabargaon", 42, median_duration_ms=1_800_000, avg_view_count=250_000)
        low = score_show_quality("Short News Clips", "Random", 30, median_duration_ms=180_000, avg_view_count=250_000)
        self.assertGreater(high, 0.70)
        self.assertEqual(0.0, low)

    def test_surge_boosts_breakout_episode_in_trending(self):
        collected = {
            "generated_at": "2026-12-14T10:00:00+00:00",
            "channels": [],
            "audiobooks": [],
            "episodes": [
                {"slug": "ytv:steady", "series_slug": "ytch:@A", "series_title": "A", "role": "PODCASTER", "language": "english", "title": "Steady", "age_hours": 12.0, "duration_ms": 3_000_000, "velocity_score": 0.50, "surge_ratio": 0.8, "view_count": 50000, "published_at": "2026-12-13T20:00:00+00:00", "thumbnail_url": "x", "creator_handle": "@A"},
                {"slug": "ytv:breakout", "series_slug": "ytch:@B", "series_title": "B", "role": "PODCASTER", "language": "english", "title": "Breakout", "age_hours": 12.0, "duration_ms": 3_000_000, "velocity_score": 0.48, "surge_ratio": 2.9, "view_count": 48000, "published_at": "2026-12-13T20:00:00+00:00", "thumbnail_url": "y", "creator_handle": "@B"},
            ],
        }
        bundle = build_home_bundle(collected, {})
        self.assertEqual("ytv:breakout", bundle["trending_podcasts"][0]["slug"])

    def test_chapter_count_and_composite_retention_scoring(self):
        desc = "00:00 Intro\n12:30 Roman Collapse\n28:45 Trade Routes\n45:10 Conclusion"
        self.assertEqual(4, count_description_chapters(desc))
        high = compute_composite_retention_score(
            velocity=0.85, surge_ratio=2.4, views=200_000, likes=8_000, comments=650,
            most_replayed_peak=0.82, chapter_count=6, duration_ms=3_600_000,
        )
        low = compute_composite_retention_score(
            velocity=0.20, surge_ratio=0.7, views=200_000, likes=400, comments=10,
            most_replayed_peak=0.20, chapter_count=0, duration_ms=600_000,
        )
        self.assertGreater(high, 0.70)
        self.assertLess(low, 0.35)


if __name__ == "__main__":
    unittest.main()
