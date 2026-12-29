#!/usr/bin/env python3
"""
Decode obfuscated Cadence Music release stack traces using locally archived R8 mapping.txt.gz.
Usage:
  python scripts/retrace_issue.py --version-code 195 --trace-file crash.txt
  python scripts/retrace_issue.py --version-code 195 --trace-text "c9.t.d:484\na0.y2.q:10"
"""
import argparse
import gzip
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ARCHIVE_DIR = ROOT / "releases" / "mappings"


def find_retrace() -> str | None:
    for name in ("retrace.bat", "retrace"):
        found = shutil.which(name)
        if found:
            return found
    sdk_root = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or str(
        Path.home() / "AppData" / "Local" / "Android" / "Sdk"
    )
    cmdline = Path(sdk_root) / "cmdline-tools"
    if cmdline.exists():
        for candidate in sorted(cmdline.rglob("retrace.bat"), reverse=True):
            return str(candidate)
    return None


def find_mapping(version_code: int, abi: str) -> Path | None:
    if not ARCHIVE_DIR.exists():
        return None
    matches = sorted(ARCHIVE_DIR.glob(f"mapping-*-code{version_code}-{abi}.txt.gz"))
    if matches:
        return matches[-1]
    any_matches = sorted(ARCHIVE_DIR.glob(f"mapping-*-code{version_code}-*.txt.gz"))
    return any_matches[-1] if any_matches else None


def main() -> int:
    parser = argparse.ArgumentParser(description="Retrace obfuscated Cadence stack frames")
    parser.add_argument("--version-code", type=int, required=True)
    parser.add_argument("--abi", default="arm64")
    parser.add_argument("--trace-file", default="")
    parser.add_argument("--trace-text", default="")
    args = parser.parse_args()

    retrace_bin = find_retrace()
    if not retrace_bin:
        print("ERROR: Android SDK retrace.bat not found in PATH or ANDROID_HOME.", file=sys.stderr)
        return 1

    mapping_gz = find_mapping(args.version_code, args.abi)
    if not mapping_gz:
        print(f"ERROR: No archived mapping found for versionCode={args.version_code} in {ARCHIVE_DIR}", file=sys.stderr)
        return 1

    if args.trace_file:
        trace_content = Path(args.trace_file).read_text(encoding="utf-8", errors="replace")
    elif args.trace_text:
        trace_content = args.trace_text.replace("\\n", "\n")
    else:
        trace_content = sys.stdin.read()

    if not trace_content.strip():
        print("ERROR: Empty stack trace input.", file=sys.stderr)
        return 1

    with tempfile.TemporaryDirectory(prefix="cadence_retrace_") as tmpdir:
        map_path = Path(tmpdir) / "mapping.txt"
        trace_path = Path(tmpdir) / "trace.txt"
        with gzip.open(mapping_gz, "rb") as fin, map_path.open("wb") as fout:
            shutil.copyfileobj(fin, fout)
        trace_path.write_text(trace_content, encoding="utf-8")

        res = subprocess.run([retrace_bin, str(map_path), str(trace_path)], text=True, capture_output=True)
        if res.stdout:
            print(res.stdout)
        if res.stderr:
            print(res.stderr, file=sys.stderr)
        return res.returncode


if __name__ == "__main__":
    raise SystemExit(main())
