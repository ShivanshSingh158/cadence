"""Main entrypoint for the 2-hour GitHub Actions discovery sync job."""

import os
from pathlib import Path

from .compute_embeddings import compute_multilingual_embeddings, compute_role_locked_similarities
from .fetch_uulf import collect_all_candidates
from .publish_bundle import (
    build_home_bundle,
    upsert_supabase_catalog,
    validate_bundle_sanity,
    write_vercel_bundle,
)


def main() -> None:
    repo_root = Path(__file__).resolve().parents[2]
    yt_key = os.getenv("YOUTUBE_API_KEY", "").strip()
    sb_url = os.getenv("SUPABASE_URL", "").strip()
    sb_key = os.getenv("SUPABASE_SERVICE_ROLE_KEY", "").strip()
    skip_embeddings = os.getenv("SKIP_EMBEDDINGS", "0") == "1"

    collected = collect_all_candidates(youtube_api_key=yt_key)
    catalog_items = collected["channels"] + collected["audiobooks"]

    embeddings = {} if skip_embeddings else compute_multilingual_embeddings(catalog_items)
    similar_map = compute_role_locked_similarities(catalog_items, embeddings, top_k=10)

    bundle = build_home_bundle(collected, similar_map)
    if os.getenv("ALLOW_PARTIAL_BUNDLE", "0") != "1":
        validate_bundle_sanity(bundle)
    bundle_path = repo_root / "web-share" / "discovery" / "latest_v2.json"
    write_vercel_bundle(bundle, bundle_path)

    if sb_url and sb_key:
        upsert_supabase_catalog(sb_url, sb_key, collected, embeddings, similar_map)
    print(
        f"Published {bundle_path} with "
        f"{len(bundle['podcasts_fresh'])} fresh podcasts, "
        f"{len(bundle['trending_podcasts'])} trending podcasts, "
        f"{len(bundle['youtube_discourses'])} discourses, "
        f"{len(bundle['audiobooks'])} audiobooks."
    )


if __name__ == "__main__":
    main()
