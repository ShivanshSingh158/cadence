"""
OshoStream Audio Mastering Pipeline (Natural Warmth)
--------------------------------------------------
Removes 1970s/80s tape hiss & room hum, preserves intro/outro music & natural warmth,
levels whispers vs. laughter, and masters to -16 LUFS for OshoStream Android.

Usage examples:
  1) Master local MP3s in a folder:
     python master_osho.py --input-dir ./raw_mp3s --output-dir ./mastered

  2) Download & master directly from Osho World (e.g. Maha Geeta episodes 1 to 5):
     python master_osho.py --series maha-geeta-by-osho-01-91 --episodes 1-5 --output-dir ./mastered
"""

import argparse
import json
import os
import re
import shutil
import subprocess
import tempfile
import urllib.request
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"
BASE_URL = "https://oshoworld.com"


def check_ffmpeg() -> str:
    ff = shutil.which("ffmpeg")
    if not ff:
        raise RuntimeError("ffmpeg not found in PATH. Install FFmpeg first.")
    return ff


def get_deepfilter_bin() -> str | None:
    local_exe = Path(__file__).resolve().parent / "deep-filter.exe"
    if local_exe.exists():
        return str(local_exe)
    return shutil.which("deepFilter") or shutil.which("deep-filter")


def has_deepfilter() -> bool:
    return get_deepfilter_bin() is not None


def fetch_text(url: str) -> str:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=20) as resp:
        return resp.read().decode("utf-8", "ignore")


def get_build_id() -> str:
    html = fetch_text(BASE_URL)
    m = re.search(r'"buildId":"([^"]+)"', html)
    if not m:
        raise RuntimeError("Could not extract Osho World Next.js buildId")
    return m.group(1)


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


def download_series_episodes(series_slug: str, episode_nums: list[int], raw_dir: Path) -> list[Path]:
    raw_dir.mkdir(parents=True, exist_ok=True)
    build_id = get_build_id()
    series_json = json.loads(fetch_text(f"{BASE_URL}/_next/data/{build_id}/{series_slug}.json"))
    list_data = series_json["pageProps"]["data"]["pageData"]["listData"]
    first_slug = list_data[0]["slug"]
    base_prefix = re.sub(r"-\d+$", "", first_slug)
    pad_match = re.search(r"-(\d+)$", first_slug)
    pad_width = len(pad_match.group(1)) if pad_match else 2

    downloaded: list[Path] = []
    for num in episode_nums:
        ep_slug = f"{base_prefix}-{str(num).zfill(pad_width)}"
        out_path = raw_dir / f"{ep_slug}.mp3"
        if out_path.exists() and out_path.stat().st_size > 100_000:
            print(f"[cache] {ep_slug}.mp3")
            downloaded.append(out_path)
            continue

        ep_json = json.loads(fetch_text(f"{BASE_URL}/_next/data/{build_id}/{ep_slug}.json"))
        audio_file = ep_json["pageProps"]["data"]["pageData"]["audioData"]["audioFile"]
        audio_url = audio_file if audio_file.startswith("http") else f"{BASE_URL}/{audio_file.lstrip('/')}"
        print(f"[download] {ep_slug} -> {audio_url}")
        req = urllib.request.Request(audio_url, headers={"User-Agent": USER_AGENT})
        with urllib.request.urlopen(req, timeout=60) as resp, open(out_path, "wb") as f:
            shutil.copyfileobj(resp, f)
        downloaded.append(out_path)
    return downloaded


def get_rnnoise_model() -> str | None:
    model_path = Path(__file__).resolve().parent / "sh.rnnn"
    return str(model_path) if model_path.exists() else None


def master_file(
    input_mp3: Path,
    output_mp3: Path,
    use_ai: bool,
    atten_lim_db: int = 12,
    engine: str = "rnnoise",
) -> None:
    ffmpeg = check_ffmpeg()
    output_mp3.parent.mkdir(parents=True, exist_ok=True)

    rnn_model = get_rnnoise_model()
    tmp_out = output_mp3.with_suffix(".tmp.mp3")
    if use_ai and engine == "rnnoise" and rnn_model:
        print(f"  [RNNoise + Master] {input_mp3.name} -> {output_mp3.name}")
        rnn_escaped = rnn_model.replace("\\", "/").replace(":", "\\:")
        af_chain = ",".join([
            "highpass=f=85",
            f"arnndn=m='{rnn_escaped}':mix=0.65",
            "lowshelf=f=220:g=1.5",
            "equalizer=f=3000:t=q:w=1.2:g=2.0",
            "highshelf=f=9000:g=-1.5",
            "acompressor=threshold=-20dB:ratio=2.5:attack=15:release=180",
            "loudnorm=I=-16:TP=-1.5:LRA=11",
        ])
        res = subprocess.run(
            [
                ffmpeg,
                "-y",
                "-i",
                str(input_mp3),
                "-map",
                "0:a",
                "-af",
                af_chain,
                "-c:a",
                "libmp3lame",
                "-b:a",
                "128k",
                str(tmp_out),
            ],
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )
        if res.returncode != 0:
            # Fallback using dynaudnorm + alimiter if single-pass loudnorm hits buffer limit on long files
            af_fallback = ",".join([
                "highpass=f=85",
                f"arnndn=m='{rnn_escaped}':mix=0.65",
                "lowshelf=f=220:g=1.5",
                "equalizer=f=3000:t=q:w=1.2:g=2.0",
                "highshelf=f=9000:g=-1.5",
                "dynaudnorm=f=200:g=15:p=0.9:m=6.0",
                "alimiter=limit=-1.5dB",
            ])
            subprocess.run(
                [
                    ffmpeg,
                    "-y",
                    "-i",
                    str(input_mp3),
                    "-map",
                    "0:a",
                    "-af",
                    af_fallback,
                    "-c:a",
                    "libmp3lame",
                    "-b:a",
                    "128k",
                    str(tmp_out),
                ],
                check=True,
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
            )
        if output_mp3.exists():
            output_mp3.unlink()
        tmp_out.rename(output_mp3)
        return

    with tempfile.TemporaryDirectory() as tmp:
        tmp_dir = Path(tmp)
        wav_48k = tmp_dir / "in_48k.wav"
        denoised_wav = tmp_dir / "denoised.wav"

        # 1. Decode to 48kHz mono WAV with headroom (-3dB + 85Hz highpass) to prevent clipping
        subprocess.run(
            [
                ffmpeg,
                "-y",
                "-i",
                str(input_mp3),
                "-af",
                "highpass=f=85,volume=-3dB",
                "-ar",
                "48000",
                "-ac",
                "1",
                str(wav_48k),
            ],
            check=True,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )

        source_for_eq = wav_48k
        df_bin = get_deepfilter_bin()
        if use_ai and df_bin:
            print(f"  [AI denoise] {input_mp3.name} -> DeepFilterNet (atten-lim {atten_lim_db} dB)...")
            df_out = tmp_dir / "df_out"
            df_out.mkdir(exist_ok=True)
            subprocess.run(
                [
                    df_bin,
                    str(wav_48k),
                    "--output-dir",
                    str(df_out),
                    "--atten-lim-db",
                    str(atten_lim_db),
                ],
                check=True,
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
            )
            candidates = list(df_out.glob("*.wav"))
            if candidates:
                source_for_eq = candidates[0]
        else:
            # Gentle FFmpeg FFT denoise fallback if DeepFilterNet isn't installed
            print("  [FFmpeg denoise] Gentle afftdn (-25 dB noise floor)...")
            subprocess.run(
                [
                    ffmpeg,
                    "-y",
                    "-i",
                    str(wav_48k),
                    "-af",
                    "afftdn=nf=-25:tn=1",
                    str(denoised_wav),
                ],
                check=True,
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
            )
            source_for_eq = denoised_wav

        # 2. Natural Warmth EQ + Compression + EBU R128 -16 LUFS Loudness Mastering
        af_chain = ",".join([
            "highpass=f=85",                                         # Remove hum/rumble
            "lowshelf=f=220:g=1.5",                                  # Warm voice body
            "equalizer=f=3000:t=q:w=1.2:g=2.0",                      # Gentle vocal clarity
            "highshelf=f=9000:g=-1.5",                               # Tame tape hiss/sibilance
            "acompressor=threshold=-20dB:ratio=2.5:attack=15:release=180",
            "loudnorm=I=-16:TP=-1.5:LRA=11",                         # Podcast/audiobook standard
        ])

        print(f"  [master] EQ + compression + -16 LUFS -> {output_mp3.name}")
        subprocess.run(
            [
                ffmpeg,
                "-y",
                "-i",
                str(source_for_eq),
                "-af",
                af_chain,
                "-c:a",
                "libmp3lame",
                "-b:a",
                "128k",
                str(output_mp3),
            ],
            check=True,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )


def main() -> None:
    parser = argparse.ArgumentParser(description="Master Osho World MP3s with Natural Warmth")
    parser.add_argument("--input-dir", type=Path, help="Folder of raw MP3 files")
    parser.add_argument("--series", type=str, help="Osho World series slug (e.g. maha-geeta-by-osho-01-91)")
    parser.add_argument("--episodes", type=str, default="1-5", help="Episode range, e.g. 1-10 or 1,3,5")
    parser.add_argument("--output-dir", type=Path, default=Path("./mastered"), help="Output folder")
    parser.add_argument("--no-ai", action="store_true", help="Skip neural denoise and use FFmpeg afftdn")
    parser.add_argument("--engine", choices=["rnnoise", "deepfilter"], default="rnnoise", help="AI denoiser engine (default: rnnoise)")
    parser.add_argument("--atten-lim-db", type=int, default=12, help="DeepFilterNet attenuation limit (lower = more natural)")
    parser.add_argument("--workers", type=int, default=4, help="Parallel workers")
    args = parser.parse_args()

    inputs: list[Path] = []
    if args.series:
        ep_nums = parse_episode_range(args.episodes)
        inputs.extend(download_series_episodes(args.series, ep_nums, Path("./raw_downloads")))
    if args.input_dir:
        inputs.extend(sorted(args.input_dir.glob("*.mp3")))

    if not inputs:
        parser.error("Provide --series or --input-dir with MP3 files.")

    use_ai = not args.no_ai

    pending = []
    for mp3 in inputs:
        out_mp3 = args.output_dir / mp3.name
        if out_mp3.exists():
            print(f"[skip] Already mastered: {out_mp3.name}")
        else:
            pending.append((mp3, out_mp3))

    if pending:
        with ThreadPoolExecutor(max_workers=max(1, args.workers)) as pool:
            futs = [
                pool.submit(master_file, mp3, out_mp3, use_ai, args.atten_lim_db, args.engine)
                for mp3, out_mp3 in pending
            ]
            for fut in as_completed(futs):
                fut.result()

    print(f"\nDone! Copy files from '{args.output_dir}' to your phone's Android/data/com.oshostream.app/files/mastered/ folder.")


if __name__ == "__main__":
    main()
