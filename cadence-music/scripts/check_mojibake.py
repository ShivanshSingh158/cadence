#!/usr/bin/env python3
"""Scan source & resource files for UTF-8/Windows-1252 mojibake or replacement chars."""
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
SKIP_DIRS = {".git", ".gradle", "build", ".idea", "node_modules", ".kotlin"}
EXTS = {".kt", ".java", ".xml", ".json", ".properties", ".gradle", ".kts"}
PATTERN = re.compile(
    r"(?:â[€‚ƒ„…†‡ˆ‰Š‹ŒŽ‘’“”•–—˜™š›œžŸ\u0080-\u00bf]|Ã[\u0080-\u00bf¡-¿]|Â[\u00a0-\u00bf ]|ðŸ|ï¸|ï¿½|\ufffd)"
)


def main() -> int:
    hits = []
    for dirpath, dirnames, filenames in os.walk(ROOT):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for fn in filenames:
            if os.path.splitext(fn)[1].lower() not in EXTS:
                continue
            fp = os.path.join(dirpath, fn)
            try:
                with open(fp, "r", encoding="utf-8", errors="ignore") as f:
                    for idx, line in enumerate(f, 1):
                        if PATTERN.search(line):
                            rel = os.path.relpath(fp, ROOT)
                            hits.append((rel, idx, line.rstrip()[:160]))
            except OSError:
                continue

    if hits:
        print(f"Found {len(hits)} potential mojibake line(s):")
        for rel, idx, txt in hits:
            print(f"  {rel}:{idx}: {txt}")
        return 1

    print("OK: 0 mojibake lines found.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
