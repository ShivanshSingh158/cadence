---
description: Automatically update web-share/updates/latest.json and deploy to main whenever a new Cadence Music APK is built.
---

# Auto-Release Rule for Cadence Music APKs

Whenever the user asks to build, assemble, or release a **new Cadence Music APK** (even if they forget to mention `latest.json` or Vercel):

1. Check `cadence-music/app/build.gradle.kts` and ensure `versionCode` is incremented and `versionName` is updated.
2. After building the `.apk`, compute:
   - `sizeMb`: file size in MB rounded to 1 decimal place (PowerShell: `[math]::Round((Get-Item $apk).Length / 1MB, 1)`).
   - `sha256`: lowercase SHA-256 hash (PowerShell: `(Get-FileHash $apk -Algorithm SHA256).Hash.ToLower()`).
3. Ensure the new `.apk` is uploaded to GitHub Releases on `ShivanshSingh158/cadence` (tag `v<versionName>`) and obtain the direct `https://` download URL.
   - If you do not have access to upload the APK, **do not** set `forceUpdate: true` yet — ask the user to upload the APK and paste the link, then finish step 4–5 immediately.
4. Update `web-share/updates/latest.json`:
   - `latestVersionName`, `latestVersionCode`, `minSupportedVersionCode` (= `latestVersionCode`), `forceUpdate: true`, `releaseDate` (`YYYY-MM-DD`), `sizeMb`, `apkUrl`, `sha256`, `title`, `message`, `changelog`.
5. Validate JSON, commit **only** `web-share/updates/latest.json`, push to `main` (which triggers Vercel auto-deploy on `cadence-share.vercel.app`), and verify `https://cadence-share.vercel.app/api/version` returns HTTP 200 with the updated values.

Never force an update (`forceUpdate: true` or raised `minSupportedVersionCode`) until the new `apkUrl` is verified live.
