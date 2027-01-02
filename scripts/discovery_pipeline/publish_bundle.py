"""Publishes Supabase catalog/vectors and builds Vercel CDN static latest_v2.json bundle."""

from datetime import datetime, timezone
import gzip
import json
import os
from pathlib import Path
from typing import Dict, List
import requests

from .purity_gate import MIN_TRENDING_PODCAST_SEC


def build_home_bundle(
    collected: Dict,
    similar_map: Dict[str, List[str]],
    embedding_model: str = "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2",
) -> Dict:
    episodes = collected.get("episodes", [])
    channels = collected.get("channels", [])
    audiobooks = collected.get("audiobooks", [])
    shows = collected.get("shows", [])

    pod_eps = [e for e in episodes if e.get("role") == "PODCASTER"]
    disc_eps = [e for e in episodes if e.get("role") == "DISCOURSE"]

    podcasts_fresh = sorted(pod_eps, key=lambda e: e.get("age_hours", 999.0))[:32]
    trending_podcasts = sorted(
        [
            e for e in pod_eps
            if e.get("age_hours", 999.0) <= 336.0
            and (e.get("duration_ms", 0) == 0 or e.get("duration_ms", 0) >= MIN_TRENDING_PODCAST_SEC * 1000)
        ],
        key=lambda e: (e.get("retention_score", 0.45) * 0.55)
        + (e.get("velocity_score", 0.0) * 0.30)
        + (min(3.0, e.get("surge_ratio", 1.0)) * 0.15),
        reverse=True,
    )[:24]
    youtube_discourses = sorted(disc_eps, key=lambda e: e.get("age_hours", 999.0))[:20]

    for item in channels + audiobooks:
        item["similar_slugs"] = similar_map.get(item["slug"], [])

    return {
        "schema_version": 2,
        "generated_at": collected.get("generated_at", ""),
        "embedding_model": embedding_model,
        "podcasts_fresh": podcasts_fresh,
        "trending_podcasts": trending_podcasts,
        "youtube_discourses": youtube_discourses,
        "audiobooks": audiobooks,
        "channels": [c for c in channels if c.get("role") == "PODCASTER"],
        "discourse_channels": [c for c in channels if c.get("role") == "DISCOURSE"],
        "shows": shows,
        "similar_by_slug": similar_map,
    }


def validate_bundle_sanity(bundle: Dict, min_fresh: int = 5, min_channels: int = 1) -> None:
    if bundle.get("schema_version") != 2:
        raise ValueError(f"Unexpected discovery schema_version: {bundle.get('schema_version')}")
    fresh_count = len(bundle.get("podcasts_fresh") or [])
    channel_count = len(bundle.get("channels") or []) + len(bundle.get("discourse_channels") or [])
    if fresh_count < min_fresh or channel_count < min_channels:
        raise ValueError(
            f"Discovery bundle failed sanity gate (podcasts_fresh={fresh_count} < {min_fresh}, "
            f"channels={channel_count} < {min_channels}); refusing to overwrite live CDN bundle."
        )


def write_vercel_bundle(bundle: Dict, output_path: Path) -> None:
    output_path.parent.mkdir(parents=True, exist_ok=True)
    serialized = json.dumps(bundle, ensure_ascii=False, separators=(",", ":"))
    tmp_json = output_path.with_suffix(".json.tmp")
    tmp_json.write_text(serialized, encoding="utf-8")
    os.replace(tmp_json, output_path)
    # Also emit .json.gz atomically alongside for R2/CDN inspection when needed
    gz_path = output_path.with_suffix(".json.gz")
    tmp_gz = output_path.with_suffix(".json.gz.tmp")
    with gzip.open(tmp_gz, "wb") as f:
        f.write(serialized.encode("utf-8"))
    os.replace(tmp_gz, gz_path)


def upsert_supabase_catalog(
    supabase_url: str,
    service_role_key: str,
    collected: Dict,
    embeddings: Dict[str, List[float]],
    similar_map: Dict[str, List[str]],
) -> None:
    if not supabase_url or not service_role_key:
        return
    base = supabase_url.rstrip("/")
    if base.endswith("/rest/v1"):
        base = base[: -len("/rest/v1")]
    headers = {
        "apikey": service_role_key,
        "Content-Type": "application/json",
        "Prefer": "resolution=merge-duplicates",
    }
    # Modern `sb_secret_...` keys are non-JWT opaque keys rejected if passed as Bearer; legacy JWTs need Bearer.
    if not service_role_key.startswith("sb_secret_"):
        headers["Authorization"] = f"Bearer {service_role_key}"
    catalog_rows = []
    for item in collected.get("channels", []) + collected.get("audiobooks", []):
        slug = item["slug"]
        vec = embeddings.get(slug)
        catalog_rows.append({
            "slug": slug,
            "channel_uc_id": item.get("channel_uc_id", ""),
            "role": item["role"],
            "title": item["title"],
            "author_or_host": item.get("author_or_host", ""),
            "language": item.get("language", "english"),
            "artwork_url": item.get("artwork_url", ""),
            "metadata_json": {"subtitle": item.get("subtitle", "")},
            **({"embedding": vec} if vec else {}),
            "similar_slugs": similar_map.get(slug, []),
        })
    catalog_slugs = {row["slug"] for row in catalog_rows}
    if catalog_rows:
        resp = requests.post(
            f"{base}/rest/v1/discovery_catalog",
            headers=headers,
            json=catalog_rows,
            timeout=25,
        )
        resp.raise_for_status()

    fallback_published = collected.get("generated_at") or datetime.now(timezone.utc).isoformat()
    ep_rows = []
    for ep in collected.get("episodes", [])[:150]:
        series_slug = ep.get("series_slug", "")
        if not series_slug or series_slug not in catalog_slugs:
            continue
        published_at = ep.get("published_at") or fallback_published
        ep_rows.append({
            "slug": ep["slug"],
            "series_slug": series_slug,
            "role": ep["role"],
            "language": ep["language"],
            "title": ep["title"],
            "creator_name": ep.get("series_title") or "",
            "duration_ms": int(ep.get("duration_ms", 0) or 0),
            "view_count": int(ep.get("view_count", 0) or 0),
            "published_at": published_at,
            "velocity_score": float(ep.get("velocity_score", 0.0) or 0.0),
            "thumbnail_url": ep.get("thumbnail_url", "") or "",
            "is_hero_eligible": bool(ep.get("is_hero_eligible", False)),
        })
    if ep_rows:
        resp = requests.post(
            f"{base}/rest/v1/discovery_episodes",
            headers=headers,
            json=ep_rows,
            timeout=25,
        )
        resp.raise_for_status()
