#!/usr/bin/env python3
"""
One-command release helper for Cadence Music (v1.4.29+).

Computes exact sizes + SHA-256 checksums, optionally generates CADPAT01 delta patch(es)
against the previous release APK(s), updates web-share/updates/latest.json directly
(preserving existing title/message/changelog unless overridden), and prints the exact
GitHub Releases upload checklist.

Zero external pip dependencies (Python 3 stdlib only).

Example:
  python scripts/prepare_release.py \
    --version-name 1.4.30 \
    --version-code 191 \
    --universal dist/cadence-music-v1.4.30-universal.apk \
    --arm64 dist/cadence-music-v1.4.30-arm64.apk \
    --prev-code 190 \
    --prev-arm64 dist/cadence-music-v1.4.29-arm64.apk \
    --prev-universal dist/cadence-music-v1.4.29-universal.apk
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import sys
from pathlib import Path
from typing import Dict, List, Optional

SCRIPT_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parent
DEFAULT_MANIFEST = REPO_ROOT / "web-share" / "updates" / "latest.json"
DEFAULT_OUT_DIR = REPO_ROOT / "cadence-music" / "release-patches"
REPO_SLUG = "ShivanshSingh158/cadence"

sys.path.insert(0, str(SCRIPT_DIR))
import generate_apk_patch  # noqa: E402


def file_sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def file_size_mb(path: Path) -> str:
    return f"{path.stat().st_size / (1024 * 1024):.1f}"


def release_url(tag: str, filename: str) -> str:
    return f"https://github.com/{REPO_SLUG}/releases/download/{tag}/{filename}"


def make_patch(
    old_apk: Path,
    new_apk: Path,
    base_code: int,
    target_code: int,
    abi: str,
    tag: str,
    out_dir: Path,
    dry_run: bool,
) -> Dict[str, object]:
    old_bytes = old_apk.read_bytes()
    new_bytes = new_apk.read_bytes()
    patch_bytes = generate_apk_patch.build_patch_bytes(old_bytes, new_bytes, base_code, target_code)

    abi_slug = abi.replace("-v8a", "").replace("-v7a", "")
    patch_name = f"patch-{base_code}-to-{target_code}-{abi_slug}.cadpat"
    patch_path = out_dir / patch_name

    if not dry_run:
        out_dir.mkdir(parents=True, exist_ok=True)
        patch_path.write_bytes(patch_bytes)

    entry = {
        "baseVersionCode": base_code,
        "baseSha256": hashlib.sha256(old_bytes).hexdigest(),
        "abi": abi,
        "patchUrl": release_url(tag, patch_name),
        "sizeMb": f"{len(patch_bytes) / (1024 * 1024):.1f}",
        "sha256": hashlib.sha256(patch_bytes).hexdigest(),
    }
    return {"path": patch_path, "bytes": len(patch_bytes), "entry": entry}


def main() -> None:
    parser = argparse.ArgumentParser(description="Prepare a Cadence Music release manifest and delta patches.")
    parser.add_argument("--version-name", required=True, help="New versionName (e.g. 1.4.30)")
    parser.add_argument("--version-code", type=int, required=True, help="New versionCode (e.g. 191)")
    parser.add_argument("--universal", default="", help="Optional path to new universal release APK (defaults to arm64-only if omitted)")
    parser.add_argument("--arm64", default="", help="Path to new arm64-v8a release APK")
    parser.add_argument("--prev-code", type=int, default=0, help="Previous release versionCode for delta patches")
    parser.add_argument("--prev-arm64", default="", help="Optional path to previous arm64-v8a APK")
    parser.add_argument("--prev-universal", default="", help="Optional path to previous universal APK")
    parser.add_argument("--min-supported", type=int, default=None, help="Override minSupportedVersionCode")
    parser.add_argument("--force-update", action="store_true", help="Set forceUpdate=true (default: keep false)")
    parser.add_argument("--title", default="", help="Optional override for manifest title")
    parser.add_argument("--message", default="", help="Optional override for manifest message")
    parser.add_argument("--release-date", default="", help="Override YYYY-MM-DD (default: today UTC)")
    parser.add_argument("--manifest", default=str(DEFAULT_MANIFEST), help="Path to latest.json")
    parser.add_argument("--out-dir", default=str(DEFAULT_OUT_DIR), help="Directory for generated .cadpat files")
    parser.add_argument("--dry-run", action="store_true", help="Preview without writing files or latest.json")
    args = parser.parse_args()

    universal_path: Optional[Path] = Path(args.universal).resolve() if args.universal else None
    if universal_path and not universal_path.is_file():
        sys.exit(f"ERROR: universal APK not found: {universal_path}")

    arm64_path: Optional[Path] = Path(args.arm64).resolve() if args.arm64 else None
    if arm64_path and not arm64_path.is_file():
        sys.exit(f"ERROR: arm64 APK not found: {arm64_path}")

    if not universal_path and not arm64_path:
        sys.exit("ERROR: provide at least --arm64 (arm64-only release) or --universal.")

    primary_path: Path = universal_path if universal_path is not None else arm64_path  # type: ignore[assignment]

    manifest_path = Path(args.manifest).resolve()
    existing = json.loads(manifest_path.read_text(encoding="utf-8")) if manifest_path.is_file() else {}

    tag = f"v{args.version_name}"
    release_date = args.release_date or dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%d")

    upload_files: List[Path] = []
    if universal_path:
        upload_files.append(universal_path)
    variants: Dict[str, Dict[str, str]] = {}

    if arm64_path:
        upload_files.append(arm64_path)
        variants["arm64-v8a"] = {
            "apkUrl": release_url(tag, arm64_path.name),
            "sizeMb": file_size_mb(arm64_path),
            "sha256": file_sha256(arm64_path),
        }

    patches: List[Dict[str, object]] = []
    out_dir = Path(args.out_dir).resolve()

    if args.prev_code > 0:
        if args.prev_arm64 and arm64_path:
            prev_arm64 = Path(args.prev_arm64).resolve()
            if not prev_arm64.is_file():
                sys.exit(f"ERROR: previous arm64 APK not found: {prev_arm64}")
            res = make_patch(prev_arm64, arm64_path, args.prev_code, args.version_code, "arm64-v8a", tag, out_dir, args.dry_run)
            patches.append(res["entry"])
            upload_files.append(res["path"])
        if args.prev_universal and universal_path:
            prev_univ = Path(args.prev_universal).resolve()
            if not prev_univ.is_file():
                sys.exit(f"ERROR: previous universal APK not found: {prev_univ}")
            res = make_patch(prev_univ, universal_path, args.prev_code, args.version_code, "universal", tag, out_dir, args.dry_run)
            patches.append(res["entry"])
            upload_files.append(res["path"])

    min_supported = (
        args.min_supported
        if args.min_supported is not None
        else int(existing.get("minSupportedVersionCode", 186))
    )
    if min_supported > args.version_code:
        sys.exit(f"ERROR: minSupportedVersionCode ({min_supported}) cannot exceed versionCode ({args.version_code})")

    if universal_path is not None:
        universal_name_lower = universal_path.name.lower()
        if "arm64" in universal_name_lower or "armeabi" in universal_name_lower:
            sys.exit(
                f"ERROR: --universal APK must be a multi-ABI universal APK, not '{universal_path.name}' "
                "(pass it via --arm64 for arm64-only releases)."
            )

    primary_sha = file_sha256(primary_path)
    if len(primary_sha) != 64:
        sys.exit(f"ERROR: invalid SHA-256 computed for APK: {primary_sha}")

    updated: Dict[str, object] = {
        "latestVersionName": args.version_name,
        "latestVersionCode": args.version_code,
        "minSupportedVersionCode": min_supported,
        "forceUpdate": bool(args.force_update),
        "releaseDate": release_date,
        "sizeMb": file_size_mb(primary_path),
        "apkUrl": release_url(tag, primary_path.name),
        "sha256": primary_sha,
        "title": args.title or existing.get("title", "New update available"),
        "message": args.message or existing.get("message", f"Update to Cadence Music v{args.version_name}."),
        "changelog": existing.get("changelog", [{"title": "What's new", "items": []}]),
    }
    if variants:
        updated["variants"] = variants
    if patches:
        updated["patches"] = patches

    rendered = json.dumps(updated, indent=2, ensure_ascii=False) + "\n"
    if args.dry_run:
        print("=== DRY RUN (no files written) ===")
        print(rendered)
    else:
        tmp_path = manifest_path.with_suffix(".json.tmp")
        tmp_path.write_text(rendered, encoding="utf-8")
        os.replace(tmp_path, manifest_path)
        print(f"Updated manifest atomically: {manifest_path}")

    print("\n=== RELEASE CHECKLIST ===")
    print(f"1. Create GitHub Release tag '{tag}' on https://github.com/{REPO_SLUG}/releases/new")
    print("2. Upload these exact files:")
    for f in upload_files:
        status = "exists" if f.is_file() else ("would generate" if args.dry_run else "generated")
        print(f"   - {f} ({status})")
    if not arm64_path:
        print("   (Note: no --arm64 provided; phones will download the universal APK)")
    if not patches:
        print("   (Note: no delta patch generated; phones will cleanly fall back to full APK)")
    print("3. Confirm every download URL returns HTTP 200/302 BEFORE pushing latest.json.")
    print("4. Update 'changelog' items in web-share/updates/latest.json (first 3 show in compact What's new).")
    print("5. Validate & push ONLY web-share/updates/latest.json to main:")
    print("   Get-Content web-share/updates/latest.json -Raw | ConvertFrom-Json | Out-Null")
    print(f"   git add web-share/updates/latest.json && git commit -m \"chore(updates): release {tag} ({args.version_code})\" && git push origin main")
    print("6. Verify live API:")
    print("   https://cadence-share.vercel.app/api/version")


if __name__ == "__main__":
    main()
