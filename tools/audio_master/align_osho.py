"""
OshoStream Word-by-Word Forced Alignment Pipeline (RTX 4050 GPU)
----------------------------------------------------------------
Aligns Osho World's exact verbatim Devanagari/English transcript against
the MP3 audio using stable-ts (Whisper forced alignment), producing compact
<episode_slug>.sync.json files for word-by-word karaoke sync in OshoStream.

Usage examples:
  1) Align a single episode:
     python align_osho.py --episode ashtavakra-maha-geeta-01

  2) Align Maha Geeta talks 1-10:
     python align_osho.py --series maha-geeta-by-osho-01-91 --episodes 1-10

  3) Align ALL 309 series (resumable; skips already-aligned talks):
     python align_osho.py --all
"""

import argparse
import html
import json
import re
import shutil
import tempfile
import urllib.request
from pathlib import Path

BASE_URL = "https://oshoworld.com"
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"


def fetch_text(url: str) -> str:
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=30) as resp:
        return resp.read().decode("utf-8", "ignore")


def get_build_id() -> str:
    page = fetch_text(BASE_URL)
    m = re.search(r'"buildId":"([^"]+)"', page)
    if not m:
        raise RuntimeError("Could not extract Osho World buildId")
    return m.group(1)


def clean_html_text(raw: str) -> str:
    txt = re.sub(r"<br\s*/?>", "\n", raw, flags=re.IGNORECASE)
    txt = re.sub(r"<[^>]+>", "", txt)
    txt = html.unescape(txt)
    txt = re.sub(r"\n{3,}", "\n\n", txt)
    return txt.strip()


def parse_episode_range(spec: str) -> list[int]:
    nums: set[int] = set()
    for part in spec.split(","):
        part = part.strip()
        if "-" in part:
            a, b = part.split("-", 1)
            nums.update(range(int(a), int(b) + 1))
        elif part:
            nums.add(int(part))
    return sorted(nums)


def align_episode(model, build_id: str, ep_slug: str, out_dir: Path, raw_dir: Path) -> None:
    out_file = out_dir / f"{ep_slug}.sync.json"
    if out_file.exists():
        print(f"[skip] Already aligned: {out_file.name}")
        return

    ep_json = json.loads(fetch_text(f"{BASE_URL}/_next/data/{build_id}/{ep_slug}.json"))
    ad = ep_json.get("pageProps", {}).get("data", {}).get("pageData", {}).get("audioData")
    if not ad:
        print(f"[warn] Missing audioData for {ep_slug}")
        return

    text = clean_html_text(ad.get("description", ""))
    audio_file = ad.get("audioFile") or ""
    if not text or not audio_file:
        print(f"[warn] Missing transcript or audio for {ep_slug}")
        return

    lang = "hi" if (ad.get("language", "").lower() == "hindi") else "en"
    audio_url = audio_file if audio_file.startswith("http") else f"{BASE_URL}/{audio_file.lstrip('/')}"

    raw_dir.mkdir(parents=True, exist_ok=True)
    mp3_path = raw_dir / f"{ep_slug}.mp3"
    if not mp3_path.exists() or mp3_path.stat().st_size < 100_000:
        print(f"[download] {ep_slug} -> {audio_url}")
        req = urllib.request.Request(audio_url, headers={"User-Agent": UA})
        with urllib.request.urlopen(req, timeout=120) as resp, open(mp3_path, "wb") as f:
            shutil.copyfileobj(resp, f)

    print(f"[align] {ep_slug} (lang={lang})...")
    result = model.align(str(mp3_path), text, language=lang)

    lines = []
    for seg in result.segments:
        words = []
        for w in getattr(seg, "words", []) or []:
            word_txt = (w.word or "").strip()
            if not word_txt:
                continue
            words.append({
                "text": word_txt,
                "startMs": int(round(w.start * 1000)),
                "endMs": int(round(w.end * 1000)),
            })
        seg_text = (seg.text or "").strip()
        if not seg_text:
            continue
        lines.append({
            "text": seg_text,
            "startMs": int(round(seg.start * 1000)),
            "endMs": int(round(seg.end * 1000)),
            "words": words,
        })

    out_dir.mkdir(parents=True, exist_ok=True)
    payload = {
        "episodeSlug": ep_slug,
        "isWordAligned": True,
        "lines": lines,
    }
    out_file.write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
    print(f"[done] Wrote {out_file.name} ({len(lines)} synced lines)")


def collect_series_slugs(build_id: str, series_slug: str, ep_nums: list[int] | None) -> list[str]:
    series_json = json.loads(fetch_text(f"{BASE_URL}/_next/data/{build_id}/{series_slug}.json"))
    pd = series_json["pageProps"]["data"]["pageData"]
    list_data = pd.get("listData") or []
    total = pd.get("total") or len(list_data)
    if not list_data:
        return []
    first_slug = list_data[0]["slug"]
    base_prefix = re.sub(r"-\d+$", "", first_slug)
    pad_m = re.search(r"-(\d+)$", first_slug)
    pad_w = len(pad_m.group(1)) if pad_m else 2
    nums = ep_nums if ep_nums is not None else list(range(1, total + 1))
    return [f"{base_prefix}-{str(n).zfill(pad_w)}" for n in nums]


def main() -> None:
    parser = argparse.ArgumentParser(description="Word-by-word align Osho discourses using RTX GPU")
    parser.add_argument("--episode", type=str, help="Single episode slug (e.g. ashtavakra-maha-geeta-01)")
    parser.add_argument("--series", type=str, help="Series slug (e.g. maha-geeta-by-osho-01-91)")
    parser.add_argument("--episodes", type=str, help="Range like 1-10 (defaults to full series)")
    parser.add_argument("--all", action="store_true", help="Align all series in osho_catalog.json")
    parser.add_argument("--model", type=str, default="small", help="Whisper model size: base, small, medium")
    parser.add_argument("--output-dir", type=Path, default=Path("./transcripts"), help="Output .sync.json folder")
    parser.add_argument("--raw-dir", type=Path, default=Path("./raw_downloads"), help="MP3 cache folder")
    args = parser.parse_args()

    try:
        import stable_whisper
        import torch
    except ImportError:
        raise SystemExit("Install dependencies first: pip install stable-ts torch")

    device = "cuda" if torch.cuda.is_available() else "cpu"
    print(f"Loading Whisper '{args.model}' on {device}...")
    model = stable_whisper.load_model(args.model, device=device)
    build_id = get_build_id()

    targets: list[str] = []
    if args.episode:
        targets.append(args.episode)
    elif args.series:
        ep_nums = parse_episode_range(args.episodes) if args.episodes else None
        targets.extend(collect_series_slugs(build_id, args.series, ep_nums))
    elif args.all:
        cat_path = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "osho_catalog.json"
        catalog = json.loads(cat_path.read_text(encoding="utf-8"))["series"]
        for s in catalog:
            targets.extend(collect_series_slugs(build_id, s["slug"], None))
    else:
        parser.error("Provide --episode, --series, or --all")

    for slug in targets:
        try:
            align_episode(model, build_id, slug, args.output_dir, args.raw_dir)
        except Exception as exc:
            print(f"[error] {slug}: {exc}")

    print(f"\nCopy '{args.output_dir}/*.sync.json' to your phone at Android/data/com.oshostream.app/files/transcripts/")


if __name__ == "__main__":
    main()
