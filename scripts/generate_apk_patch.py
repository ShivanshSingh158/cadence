#!/usr/bin/env python3
"""
Generate a zero-dependency CADPAT01 binary delta patch between two Cadence Music APKs.

Uses only Python standard library modules (`gzip`, `hashlib`, `json`, `struct`, `zipfile`).
Identifies identical raw blocks in the old APK (via a fixed 4 KB block index) so unchanged
ZIP entries, native libs, and resources are copied byte-for-byte directly from the installed APK.

Usage:
  python scripts/generate_apk_patch.py old.apk new.apk out.patch \
    --base-code 189 --target-code 190 --abi arm64-v8a \
    --patch-url https://github.com/ShivanshSingh158/cadence/releases/download/v1.4.29/patch-189-to-190-arm64.cadpat
"""

from __future__ import annotations

import argparse
import gzip
import hashlib
import io
import json
import os
import struct
from typing import Dict, List, Tuple

MAGIC = b"CADPAT01"
OP_COPY = 0x00
OP_INSERT = 0x01
OP_EOF = 0xFF
BLOCK_SIZE = 4096


def sha256_bytes(data: bytes) -> bytes:
    return hashlib.sha256(data).digest()


def build_patch_bytes(
    old_data: bytes,
    new_data: bytes,
    base_code: int,
    target_code: int,
    block_size: int = BLOCK_SIZE,
) -> bytes:
    # Build a block lookup table keyed by SHA-1 digest of each aligned block in old_data
    index: Dict[bytes, int] = {}
    old_len = len(old_data)
    for off in range(0, old_len - block_size + 1, block_size):
        h = hashlib.sha1(old_data[off : off + block_size]).digest()
        if h not in index:
            index[h] = off

    ops: List[Tuple[str, int, int]] = []  # ("copy", offset, length) or ("insert", start, length)
    new_len = len(new_data)
    pos = 0
    insert_start = None

    while pos < new_len:
        matched_off = None
        if pos + block_size <= new_len:
            h = hashlib.sha1(new_data[pos : pos + block_size]).digest()
            cand = index.get(h)
            if cand is not None and old_data[cand : cand + block_size] == new_data[pos : pos + block_size]:
                matched_off = cand

        if matched_off is not None:
            if insert_start is not None:
                ops.append(("insert", insert_start, pos - insert_start))
                insert_start = None

            # Extend match forward as far as bytes remain identical
            copy_len = block_size
            while (
                matched_off + copy_len < old_len
                and pos + copy_len < new_len
                and old_data[matched_off + copy_len] == new_data[pos + copy_len]
            ):
                copy_len += 1

            ops.append(("copy", matched_off, copy_len))
            pos += copy_len
        else:
            if insert_start is None:
                insert_start = pos
            # Advance to next byte so shifted regions re-sync cleanly
            pos += 1

    if insert_start is not None:
        ops.append(("insert", insert_start, new_len - insert_start))

    compressed_buf = io.BytesIO()
    with gzip.GzipFile(fileobj=compressed_buf, mode="wb", compresslevel=9) as gz:
        for kind, start, length in ops:
            if kind == "copy":
                gz.write(struct.pack(">BQI", OP_COPY, start, length))
            else:
                gz.write(struct.pack(">BI", OP_INSERT, length))
                gz.write(new_data[start : start + length])
        gz.write(struct.pack(">B", OP_EOF))

    header = struct.pack(
        ">8sIIQ32s32s",
        MAGIC,
        base_code,
        target_code,
        new_len,
        sha256_bytes(old_data),
        sha256_bytes(new_data),
    )
    return header + compressed_buf.getvalue()


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate a CADPAT01 binary delta APK patch.")
    parser.add_argument("old_apk", help="Path to previous release APK")
    parser.add_argument("new_apk", help="Path to new release APK")
    parser.add_argument("out_patch", help="Output .cadpat file path")
    parser.add_argument("--base-code", type=int, required=True, help="versionCode of old_apk")
    parser.add_argument("--target-code", type=int, required=True, help="versionCode of new_apk")
    parser.add_argument("--abi", default="arm64-v8a", help="ABI label (e.g. arm64-v8a or universal)")
    parser.add_argument("--patch-url", default="", help="HTTPS URL where the patch will be hosted")
    args = parser.parse_args()

    with open(args.old_apk, "rb") as f:
        old_data = f.read()
    with open(args.new_apk, "rb") as f:
        new_data = f.read()

    patch_bytes = build_patch_bytes(old_data, new_data, args.base_code, args.target_code)
    out_abs = os.path.abspath(args.out_patch)
    os.makedirs(os.path.dirname(out_abs), exist_ok=True)
    tmp_path = out_abs + ".tmp"
    with open(tmp_path, "wb") as f:
        f.write(patch_bytes)
        f.flush()
        os.fsync(f.fileno())
    os.replace(tmp_path, out_abs)

    patch_sha = hashlib.sha256(patch_bytes).hexdigest()
    base_sha = hashlib.sha256(old_data).hexdigest()
    target_sha = hashlib.sha256(new_data).hexdigest()
    size_mb = f"{len(patch_bytes) / (1024 * 1024):.1f}"

    snippet = {
        "baseVersionCode": args.base_code,
        "baseSha256": base_sha,
        "abi": args.abi,
        "patchUrl": args.patch_url,
        "sizeMb": size_mb,
        "sha256": patch_sha,
    }
    print(f"Created patch: {args.out_patch} ({len(patch_bytes)} bytes, {size_mb} MB)")
    print(f"Target APK SHA-256: {target_sha}")
    print("Paste into web-share/updates/latest.json -> patches[]:")
    print(json.dumps(snippet, indent=2))


if __name__ == "__main__":
    main()
