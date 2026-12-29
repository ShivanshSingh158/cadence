#!/usr/bin/env python3
"""
Archive R8 mapping.txt (gzip-compressed) locally per release versionCode/ABI
so obfuscated release stack traces can be decoded with scripts/retrace_issue.py.
Keeps 255 MB raw mapping files out of git and cloud storage.
"""
import argparse
import gzip
import hashlib
import os
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_ARCHIVE_DIR = ROOT / "releases" / "mappings"


def main() -> int:
    parser = argparse.ArgumentParser(description="Archive R8 mapping.txt gzipped locally")
    parser.add_argument("--version-name", required=True)
    parser.add_argument("--version-code", type=int, required=True)
    parser.add_argument("--abi", default="arm64")
    parser.add_argument(
        "--mapping",
        default=str(ROOT / "cadence-music" / "app" / "build" / "outputs" / "mapping" / "arm64FossRelease" / "mapping.txt"),
    )
    parser.add_argument("--out-dir", default=str(DEFAULT_ARCHIVE_DIR))
    args = parser.parse_args()

    src = Path(args.mapping)
    if not src.exists():
        print(f"ERROR: mapping.txt not found at {src}", file=sys.stderr)
        return 1

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    dst = out_dir / f"mapping-v{args.version_name}-code{args.version_code}-{args.abi}.txt.gz"
    tmp = dst.with_suffix(".gz.tmp")

    h = hashlib.sha256()
    raw_bytes = 0
    with src.open("rb") as fin, gzip.open(tmp, "wb", compresslevel=6) as fout:
        while True:
            chunk = fin.read(1024 * 1024)
            if not chunk:
                break
            raw_bytes += len(chunk)
            h.update(chunk)
            fout.write(chunk)

    tmp.replace(dst)
    gz_bytes = dst.stat().st_size
    print(f"ARCHIVED: {dst}")
    print(f"RAW_MB: {raw_bytes / (1024*1024):.1f}")
    print(f"GZ_MB:  {gz_bytes / (1024*1024):.1f}")
    print(f"SHA256: {h.hexdigest()}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
