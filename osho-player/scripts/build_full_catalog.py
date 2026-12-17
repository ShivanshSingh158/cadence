#!/usr/bin/env python3
"""
Free static catalog builder for OshoStream.
Crawls OshoWorld sitemaps and Next.js __NEXT_DATA__ pages to generate:
  1. Compact app asset JSON (osho_catalog.json)
  2. Gzipped full CDN JSON index (osho_full_catalog.json.gz)
Zero backend cost: can be hosted directly via GitHub Raw / jsDelivr.
"""

import argparse
import gzip
import json
import os
import re
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
import xml.etree.ElementTree as ET
import requests
from bs4 import BeautifulSoup

BASE_URL = "https://oshoworld.com"
HEADERS = {"User-Agent": "OshoStreamCatalogBot/1.0 (+https://oshoworld.com)"}


def fetch_sitemap_slugs(session: requests.Session) -> list[str]:
    slugs: list[str] = []
    index_url = f"{BASE_URL}/sitemap.xml"
    resp = session.get(index_url, timeout=25)
    resp.raise_for_status()
    root = ET.fromstring(resp.text)
    ns = {"sm": "http://www.sitemaps.org/schemas/sitemap/0.9"}
    sub_urls = [el.text.strip() for el in root.findall(".//sm:loc", ns) if el.text]
    if not sub_urls:
        sub_urls = [index_url]

    for sm_url in sub_urls:
        if "category" not in sm_url and "audio" not in sm_url and len(sub_urls) > 1:
            continue
        r = session.get(sm_url, timeout=25)
        if not r.ok:
            continue
        sub_root = ET.fromstring(r.text)
        for loc in sub_root.findall(".//sm:loc", ns):
            if not loc.text:
                continue
            path = loc.text.strip().rstrip("/").split("/")[-1]
            if path and path not in slugs:
                slugs.append(path)
    return slugs


def parse_series_page(session: requests.Session, slug: str) -> dict | None:
    url = f"{BASE_URL}/{slug}/"
    try:
        r = session.get(url, timeout=25)
        if not r.ok:
            return None
        soup = BeautifulSoup(r.text, "html.parser")
        next_script = soup.find("script", id="__NEXT_DATA__")
        if not next_script or not next_script.string:
            return None
        data = json.loads(next_script.string)
        page_props = data.get("props", {}).get("pageProps", {})
        page_data = page_props.get("data", {}).get("pageData") or {}
        cat_data = (
            page_data.get("categoryData")
            or page_props.get("audioCatData")
            or page_props.get("seriesData")
            or {}
        )
        audios = (
            page_data.get("listData")
            or cat_data.get("audios")
            or cat_data.get("posts")
            or []
        )
        if not cat_data and not audios:
            return None

        title = cat_data.get("title") or cat_data.get("name") or slug.replace("-", " ").title()
        lang_raw = (cat_data.get("language") or "").lower()
        language = "english" if "eng" in lang_raw else "hindi"
        image_url = cat_data.get("image") or cat_data.get("thumbnail") or cat_data.get("imageFile")

        episodes = []
        seen_ep_slugs = set()
        for idx, ep in enumerate(audios, start=1):
            ep_slug = ep.get("slug") or f"{slug}-{idx:02d}"
            if ep_slug in seen_ep_slugs:
                ep_slug = f"{ep_slug}-{idx}"
            seen_ep_slugs.add(ep_slug)
            ep_img = ep.get("imageFile") or ep.get("image") or image_url
            if ep_img and not ep_img.startswith("http"):
                ep_img = f"{BASE_URL}/{ep_img.lstrip('/')}"
            raw_audio = ep.get("file") or ep.get("audio_file") or ep.get("mp3_url") or ""
            episodes.append({
                "slug": ep_slug,
                "title": ep.get("title") or ep_slug,
                "index": ep.get("audio_index") or idx,
                "durationText": ep.get("duration") or "",
                "audioUrl": raw_audio,
                "imageUrl": ep_img,
            })
            if not image_url and ep_img and "no_image" not in ep_img:
                image_url = ep_img

        return {
            "slug": slug,
            "title": title,
            "language": language,
            "episodeCount": len(episodes),
            "imageUrl": image_url,
            "firstEpisodeSlug": episodes[0]["slug"] if episodes else "",
            "episodes": episodes,
        }
    except Exception:
        return None


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", default="app/src/main/assets/osho_catalog.json")
    parser.add_argument("--gz", default="catalog/osho_full_catalog.json.gz")
    parser.add_argument("--workers", type=int, default=8)
    args = parser.parse_args()

    session = requests.Session()
    session.headers.update(HEADERS)

    print("Fetching sitemap slugs...")
    slugs = fetch_sitemap_slugs(session)
    print(f"Discovered {len(slugs)} candidate slugs.")

    series_items = []
    with ThreadPoolExecutor(max_workers=args.workers) as pool:
        futures = {pool.submit(parse_series_page, session, s): s for s in slugs}
        for i, fut in enumerate(as_completed(futures), start=1):
            res = fut.result()
            if res and res.get("episodeCount", 0) > 0:
                series_items.append(res)
            if i % 40 == 0:
                print(f"Processed {i}/{len(slugs)}...")

    series_items.sort(key=lambda x: x["title"].lower())
    payload = {"generatedAt": int(time.time()), "series": series_items}

    if args.out and series_items:
        os.makedirs(os.path.dirname(args.out), exist_ok=True)
        with open(args.out, "w", encoding="utf-8") as f:
            json.dump(payload, f, ensure_ascii=False, separators=(",", ":"))
        print(f"Wrote {len(series_items)} series to {args.out}")

    if args.gz and series_items:
        os.makedirs(os.path.dirname(args.gz), exist_ok=True)
        with gzip.open(args.gz, "wt", encoding="utf-8") as f:
            json.dump(payload, f, ensure_ascii=False, separators=(",", ":"))
        print(f"Wrote compressed index to {args.gz}")


if __name__ == "__main__":
    main()
