# Cadence Music — Workspace Agent Rules

## Mandatory APK Release Workflow (v1.4.29+)

Whenever you build, assemble, or publish a **new Cadence Music APK** (even if the user forgets to mention `arm64`, delta patches, the website, or `latest.json`), you **MUST** complete every step below automatically before finishing:

> **Tip for config-only tweaks** (banners, feature toggles, lyrics provider order, timeouts, links): **no APK build is needed** — edit `web-share/config/remote_v1.json` and push to `main` (instant ~1 KB OTA update).

### 1. Bump the app version
In `cadence-music/app/build.gradle.kts` (if not already bumped for this release):
- Increment `versionCode` by at least `+1` (e.g. `190` → `191`).
- Update `versionName` (e.g. `"1.4.29"` → `"1.4.30"`).
- **Keep** `applicationId = "com.oshostream.music"` so existing phones update in-place with zero data loss.

### 2. Build the signed release APK(s)
- **Universal APK** (required fallback, ~40 MB): `cadence-music-v<versionName>-universal.apk` (or existing naming convention).
- **arm64-v8a APK** (recommended, ~20 MB — modern phones auto-pick this smaller download!).

### 3. Generate the tiny delta patch + update `web-share/updates/latest.json` in one command
Run **`scripts/prepare_release.py`** (automatically computes exact `sizeMb`, lowercase `sha256`, builds the `CADPAT01` `.cadpat` delta patch against the previous release APK, and updates `web-share/updates/latest.json` safely while preserving `title`/`message`/`changelog`):

```powershell
python scripts/prepare_release.py `
  --version-name 1.4.30 `
  --version-code 191 `
  --universal path\to\cadence-music-v1.4.30-universal.apk `
  --arm64 path\to\cadence-music-v1.4.30-arm64.apk `
  --prev-code 190 `
  --prev-arm64 path\to\cadence-music-v1.4.29-arm64.apk `
  --prev-universal path\to\cadence-music-v1.4.29-universal.apk
```
*(Add `--dry-run` to preview without writing `latest.json`.)*

*(Even if a previous APK is unavailable and no `.cadpat` patch is generated, phones automatically fall back to downloading the `arm64-v8a` or `universal` APK — nothing breaks.)*

### 4. Upload ALL release assets to GitHub Releases & verify URLs
Under `ShivanshSingh158/cadence`, tag **`v<versionName>`**:
- Upload the **universal APK**
- Upload the **arm64-v8a APK** (if built)
- Upload the **`.cadpat` delta patch(es)** (if generated)
- **Never** reuse an old/previous APK URL.
- **Always** verify every `https://` direct `.apk` and `.cadpat` URL in `latest.json` returns HTTP 200/302 **before** pushing `latest.json` or raising `minSupportedVersionCode`.
- If you cannot upload automatically (e.g. `gh` CLI is missing or unauthenticated), print the exact list of files to upload from `scripts/prepare_release.py`, ask the user for confirmation that they are uploaded, **and stop before raising `minSupportedVersionCode` or setting `forceUpdate: true`**.

### 5. `web-share/updates/latest.json` fields
- `latestVersionName`: exact new `versionName` string.
- `latestVersionCode`: exact new `versionCode` integer.
- `minSupportedVersionCode`: keep at the minimum supported build (currently `186` = `v1.4.25`) unless the user explicitly asks to force-block older builds.
- `forceUpdate`: default `false` so `v1.4.29+` phones download silently in the background without interrupting playback (set `true` only when explicitly requested for a critical build).
- `releaseDate`: `YYYY-MM-DD`.
- `sizeMb`, `apkUrl`, `sha256`: universal APK details (exact 1-decimal MB, verified HTTPS URL, lowercase hex SHA-256).
- `variants`: optional map (e.g. `"arm64-v8a": { "apkUrl", "sizeMb", "sha256" }`).
- `patches`: optional array of `{ "baseVersionCode", "baseSha256", "abi", "patchUrl", "sizeMb", "sha256" }`.
- `title`, `message`, `changelog`: concise user-friendly release summary (the app displays the first 3 items inline under `"What's new"` and in the post-update floating toast sheet).

### 6. Validate and push ONLY `web-share/updates/latest.json` to `main`
- Validate JSON syntax: `Get-Content web-share/updates/latest.json -Raw | ConvertFrom-Json | Out-Null`.
- Commit **only** `web-share/updates/latest.json` and push to `main` on `https://github.com/ShivanshSingh158/cadence.git` (Vercel auto-deploys `cadence-share.vercel.app` & `cadenceplay.vercel.app` from `main` with Root Directory `web-share`).
- Verify `https://cadence-share.vercel.app/api/version` returns HTTP 200 with the new `latestVersionCode` and `apkUrl`.

## Safety Rules
- **NEVER** set `minSupportedVersionCode` higher than an already-uploaded, verified APK's `versionCode`.
- **NEVER** leave `apkUrl` empty when `forceUpdate` is `true` or `minSupportedVersionCode` is raised.
- **NEVER** point `latest.json` to an old APK that is already installed on the user's phone.
- **NEVER** force an immediate hard block on normal updates for `v1.4.29+` builds — let the silent-until-ready updater download in the background while songs keep playing.
