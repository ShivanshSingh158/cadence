"""
Builds a complete offline+live catalog index (app/src/main/assets/osho_catalog.json)
from Osho World's sitemap + audio-master + audio-series-home endpoints.
"""

import json
import re
import urllib.request
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

BASE_URL = "https://oshoworld.com"
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"


def fetch_text(url: str) -> str:
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=20) as r:
        return r.read().decode("utf-8", "ignore")


def get_build_id() -> str:
    html = fetch_text(BASE_URL)
    m = re.search(r'"buildId":"([^"]+)"', html)
    if not m:
        raise RuntimeError("buildId not found")
    return m.group(1)


def resolve_img(path: str | None) -> str | None:
    if not path or "no_image" in path:
        return None
    return path if path.startswith("http") else f"{BASE_URL}/{path.lstrip('/')}"


def resolve_audio(path: str | None) -> str:
    if not path:
        return ""
    return path if path.startswith("http") else f"{BASE_URL}/{path.lstrip('/')}"


def main() -> None:
    build_id = get_build_id()
    print("buildId:", build_id)

    xml = fetch_text(f"{BASE_URL}/sitemap.xml")
    all_locs = [m.strip("/") for m in re.findall(r"<loc>https://oshoworld\.com/+([^<]+)</loc>", xml)]
    all_locs_set = set(all_locs)

    master_slugs = [s for s in all_locs if s.startswith("audio-master-")]
    series_candidates = set()

    # 1. Candidates from sitemap pattern
    for s in all_locs:
        if s.startswith(("product/", "wp-content/", "audio-master-", "audio-topic-", "topic-audio-", "news-", "books-", "art-", "video-")):
            continue
        if re.search(r"-(?:19|20)\d{2}$", s):
            continue
        if "-by-osho" in s or re.search(r"-(?:0?1)-\d+$", s):
            series_candidates.add(s)

    # 2. Candidates from audio-series-home-hindi / english & all audio-master-*
    def fetch_json(slug: str):
        try:
            return json.loads(fetch_text(f"{BASE_URL}/_next/data/{build_id}/{slug}.json"))
        except Exception:
            return None

    home_and_masters = ["audio-series-home-hindi", "audio-series-home-english"] + master_slugs
    with ThreadPoolExecutor(max_workers=24) as pool:
        for res in pool.map(fetch_json, home_and_masters):
            if not res:
                continue
            pd = res.get("pageProps", {}).get("data", {}).get("pageData", {})
            for key in ("items", "listData"):
                for item in pd.get(key) or []:
                    if isinstance(item, dict) and item.get("slug"):
                        series_candidates.add(item["slug"])

    print(f"Total unique series candidates: {len(series_candidates)}")

    catalog = []
    def inspect_series(slug: str):
        d = fetch_json(slug)
        if not d:
            return None
        data = d.get("pageProps", {}).get("data", {})
        pt = data.get("pageType", {})
        if pt.get("api") != "audio/series":
            return None
        pd = data.get("pageData", {})
        cat = pd.get("categoryData") or {}
        list_data = pd.get("listData") or []
        total = pd.get("total") or len(list_data)
        if not list_data and total == 0:
            return None

        title = cat.get("title") or slug
        lang = (cat.get("language") or "hindi").lower()
        img = None
        episodes = []
        for idx_i, ep in enumerate(list_data):
            ep_img = resolve_img(ep.get("imageFile"))
            if not img and ep_img:
                img = ep_img
            episodes.append({
                "slug": ep.get("slug", ""),
                "title": ep.get("title", ""),
                "index": ep.get("audio_index") or (idx_i + 1),
                "durationText": ep.get("duration") or "",
                "audioUrl": resolve_audio(ep.get("file")),
                "imageUrl": ep_img,
            })

        first_ep_slug = episodes[0]["slug"] if episodes else ""
        return {
            "slug": slug,
            "title": title,
            "language": lang,
            "episodeCount": total,
            "imageUrl": img,
            "firstEpisodeSlug": first_ep_slug,
            "episodes": episodes,
        }

    with ThreadPoolExecutor(max_workers=28) as pool:
        futures = [pool.submit(inspect_series, s) for s in sorted(series_candidates)]
        for fut in as_completed(futures):
            item = fut.result()
            if item:
                catalog.append(item)

    # Sort nicely: Maha Geeta first, then alphabetical by title
    catalog.sort(key=lambda x: (0 if x["slug"] == "maha-geeta-by-osho-01-91" else 1, x["title"].lower()))

    hindi_count = sum(1 for x in catalog if x["language"] == "hindi")
    english_count = sum(1 for x in catalog if x["language"] == "english")
    other_count = len(catalog) - hindi_count - english_count
    print(f"Verified series: total={len(catalog)} (hindi={hindi_count}, english={english_count}, other={other_count})")

    out_path = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "osho_catalog.json"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps({"series": catalog}, ensure_ascii=False), encoding="utf-8")
    print(f"Wrote {out_path} ({out_path.stat().st_size / 1024:.1f} KB)")


if __name__ == "__main__":
    main()
