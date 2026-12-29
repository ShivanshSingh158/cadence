# Privacy Policy — Cadence Music

*Last updated: 2026-12-29*

Cadence Music is an open-source music and podcast client built to respect your privacy. You can inspect every line of code referenced below in this repository.

## Summary

- **No account required.** Core playback, local media, podcasts, and synced lyrics work without sending personal data to Cadence servers.
- **No ad SDKs or third-party analytics SDKs** in the default `foss` build (Firebase Analytics/Crashlytics and `play-services-cronet` are excluded from `foss`).
- **Optional crash/error reporting is OFF by default (strictly opt-in).** Nothing is uploaded automatically unless you explicitly tap **Enable** in the first-run prompt or turn it on in **Settings → Content & privacy**.

## 1. Local Data (Stored Only on Your Device)

Your library, playlists, listening/search history, settings, cached artwork/media, and optional account cookies (YouTube, Spotify, Last.fm, Navidrome, Jellyfin) are stored **exclusively on your device** and excluded from Android cloud backup (`data_extraction_rules.xml` & `backup_rules.xml`).

## 2. Optional Crash & Diagnostic Reporting (Opt-In Only, Crash-Only)

If you explicitly opt in (or manually tap **Send diagnostic report** / **Send to developer** after a crash), Cadence sends a redacted JSON payload (`<= 20 KB`) to `https://cadenceplay.vercel.app/api/report` containing:

- App version, versionCode, ABI, flavor, buildType, package name
- Device manufacturer, model, Android release, SDK level, RAM/heap/free disk MB
- Network transport type (`WIFI`/`CELLULAR`/`VPN`), validated flag, IP version, data-saver/offline flags, last HTTP status, and YouTube host category (non-YouTube hostnames are redacted to `[EXTERNAL_HOST]`)
- YouTube sign-in boolean & tier label (`PREMIUM`/`FREE`/`UNKNOWN`), playback engine name, cooldowns, stream trace metrics, stack trace, and up to 50 redacted breadcrumbs
- A persistent random UUID `installId` (stored locally in `cadence_diagnostics.xml`, sent in the report payload and hashed server-side with `DIAG_INSTALL_SALT` before storage; never persisted raw)
- **No daily background health ping heartbeat is sent.**

**Never collected or uploaded:** cookies (`SAPISID`, `sp_dc`), auth tokens, API keys, passwords, emails, account names, local file paths, private LAN IPs, signed `googlevideo.com` URLs, or song titles/listening history.

### Audit the Exact Code
- Default flag & toggle: [`DiagnosticsKeys.kt`](cadence-music/app/src/main/kotlin/com/music/echo/constants/DiagnosticsKeys.kt), [`ContentAndPrivacySettings.kt`](cadence-music/app/src/main/kotlin/com/music/echo/ui/screens/settings/ContentAndPrivacySettings.kt)
- Payload builder & client: [`DebugReportBuilder.kt`](cadence-music/app/src/main/kotlin/com/music/echo/utils/DebugReportBuilder.kt), [`DiagnosticReportClient.kt`](cadence-music/app/src/main/kotlin/com/music/echo/utils/DiagnosticReportClient.kt)
- Secret redactor: [`SecretRedactor.kt`](cadence-music/core/src/main/kotlin/echo/music/iad1tya/utils/SecretRedactor.kt)
- Server endpoint & retention (30 days for reports): [`web-share/api/report.js`](web-share/api/report.js), [`web-share/api/_diagnostics_common.js`](web-share/api/_diagnostics_common.js)

## 3. Third-Party Services You Choose to Use

When you stream media, fetch lyrics/artwork, or connect optional accounts, your device communicates directly with those services under their own privacy policies:

- YouTube / YouTube Music (`policies.google.com/privacy`)
- Optional integrations you enable (Spotify, Last.fm, ListenBrainz, Discord, LRCLIB, KuGou, SimpMusic, Navidrome, Jellyfin, GitHub Releases for update checks)

## 4. Data Retention & Deletion

- Diagnostic reports expire automatically (30 days).
- Turning off **Share anonymous crash reports** stops all future uploads immediately.
- Optional **YouTube Video Hub** OAuth tokens are stored encrypted exclusively on-device (Android Keystore AES-256-GCM, excluded from backups) and removed immediately when you sign out; YouTube watch-history sync can be disabled anytime via **Sync watch history to YouTube** or **Pause listening history**.
- Clearing app storage or uninstalling removes all local data and regenerates/erases your local `installId`.

## 5. Contact

Questions or privacy requests? Open an issue at [github.com/ShivanshSingh158/cadence/issues](https://github.com/ShivanshSingh158/cadence/issues).
