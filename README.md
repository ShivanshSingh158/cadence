<div align="center">
  <img src="web-share/icon.svg" alt="Cadence Music Logo" width="96" height="96" />

  <h1>Cadence Music</h1>

  <p><b>Open-source Android music and video podcast client with synced lyrics, MusicFlow discovery, offline playback, and compact delta updates.</b></p>

  <p>
    <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/License-GPLv3-1ed760?style=flat-square" /></a>
    <a href="https://github.com/ShivanshSingh158/cadence/releases/latest"><img alt="Latest Release" src="https://img.shields.io/github/v/release/ShivanshSingh158/cadence?style=flat-square&color=a855f7" /></a>
    <a href="https://github.com/ShivanshSingh158/cadence/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/ShivanshSingh158/cadence/total?style=flat-square&color=1ed760" /></a>
    <a href="https://github.com/ShivanshSingh158/cadence/actions/workflows/android-ci.yml"><img alt="Android CI" src="https://img.shields.io/github/actions/workflow/status/ShivanshSingh158/cadence/android-ci.yml?style=flat-square&label=build" /></a>
    <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" />
    <img alt="Telemetry: Opt-in Only" src="https://img.shields.io/badge/crash%20reports-opt--in%20only-1ed760?style=flat-square" />
  </p>

  <p>
    <a href="https://cadenceplay.vercel.app/download"><b>Download</b></a> ·
    <a href="https://github.com/ShivanshSingh158/cadence/releases">Releases</a> ·
    <a href="#features">Features</a> ·
    <a href="#installation">Install &amp; Verify</a> ·
    <a href="#build-from-source">Build</a> ·
    <a href="PRIVACY_POLICY.md">Privacy</a> ·
    <a href="SECURITY.md">Security</a> ·
    <a href="CREDITS.md">Credits</a>
  </p>
</div>

---

> [!NOTE]
> **Independent FOSS project:** Cadence Music is licensed under the [GNU GPLv3](LICENSE). It is **not affiliated with, endorsed by, or sponsored by** Google, YouTube, Spotify, or Apple. All product names and trademarks belong to their respective owners.

> [!IMPORTANT]
> **Upstream credit:** Cadence Music is a modified fork of **[Echo Music](https://github.com/EchoMusicApp/Echo-Music)** (by `iad1tya` and contributors), which builds upon **[Metrolist](https://github.com/mostafaalagamy/Metrolist)** (by `mostafaalagamy` and `MetrolistGroup`). See [CREDITS.md](CREDITS.md) for full attribution and modification notes.

---

## Table of Contents

- [Overview](#overview)
- [Screenshots](#screenshots)
- [Features](#features)
- [Installation](#installation)
- [Updates & Delta Patches](#updates--delta-patches)
- [Privacy & Telemetry](#privacy--telemetry)
- [Build from Source](#build-from-source)
- [Repository Layout](#repository-layout)
- [FAQ](#faq)
- [Contributing](#contributing)
- [Credits & License](#credits--license)

---

## Overview

Cadence Music brings music streaming, **audio and video podcasts**, synced lyrics, local files, and self-hosted libraries into one calm Android app built with Kotlin, Jetpack Compose, and Media3.

It requires **no account to get started**, ships **no ads or tracking SDKs** in the default `foss` build, and keeps optional crash reporting **strictly off by default**.

---

## Screenshots

*Clean, sanitized screenshots from the latest public release are being added here (no personal accounts, cookies, emails, or third-party trademarks).*

<div align="center">
  <table>
    <tr>
      <td align="center" width="33%"><b>Home &amp; Picked For You</b><br /><sub>Coming with next release</sub></td>
      <td align="center" width="33%"><b>MusicFlow Explorer</b><br /><sub>Coming with next release</sub></td>
      <td align="center" width="33%"><b>Video &amp; Audio Podcasts</b><br /><sub>Coming with next release</sub></td>
    </tr>
    <tr>
      <td align="center" width="33%"><b>Synced Lyrics</b><br /><sub>Coming with next release</sub></td>
      <td align="center" width="33%"><b>Tablet Dual-Pane</b><br /><sub>Coming with next release</sub></td>
      <td align="center" width="33%"><b>Content &amp; Privacy</b><br /><sub>Coming with next release</sub></td>
    </tr>
  </table>
</div>

---

## Features

<details open>
<summary><b>Music, Podcasts &amp; Playback</b></summary>
<br />

- **Audio &amp; video podcasts** — Dedicated podcast hub with single-audio focus lock, direct YouTube channel feeds, Watch Later sync, and seamless audio/video switching.
- **Background &amp; Picture-in-Picture playback** — Keep listening with the screen off or watch video podcasts in a floating PiP window.
- **Smart stream recovery** — Shared Media3 + OkHttp playback pipeline with automatic fallback, retry handling, skip silence, and audio normalization.
- **Crossfade &amp; gapless playback** — Smooth transitions between tracks or true gapless albums.
- **Sleep timer &amp; queue control** — Pause automatically after a timer or end of track, reorder queues, and adjust playback speed.
- **Android Auto &amp; widgets** — Browse and play from your car display (with signed local artwork serving) plus resizable home-screen widgets.
- **Local media** — Play audio files stored on your device alongside your online library.

</details>

<details>
<summary><b>Discovery &amp; MusicFlow</b></summary>
<br />

- **MusicFlow ("Best-Part" Explorer)** — Discover tracks through smart seeding, swipeable previews, and quick jumps straight into playback.
- **Picked For You** — Persistent Home recommendation row that automatically refreshes artwork and lead tracks on reconnect.
- **Smart Shuffle &amp; recommendations** — Adaptive mix weighting with optional ListenBrainz/Last.fm taste signals.
- **Direct YouTube integration** — Open `youtube.com`, `youtu.be`, `music.youtube.com`, and `cadenceplay.vercel.app` share links straight inside Cadence.

</details>

<details>
<summary><b>Synced Lyrics &amp; Visuals</b></summary>
<br />

- **Multi-provider synced lyrics** — Supports YouLyPlus, Paxsenix, Unison, BetterLyrics, SimpMusic, LRCLIB, KuGou, and YouTube subtitles/captions.
- **Lyrics translation &amp; customization** — Optional translation support, romanization options, word/line highlighting, and shareable lyric cards.
- **Canvas &amp; artist visuals** — Dynamic artwork backgrounds and canvas animations where available.
- **Adaptive design** — Material You dynamic theming, dark/AMOLED pure-black mode, and dedicated tablet dual-pane / floating dock layouts.

</details>

<details>
<summary><b>Library, Sync &amp; Self-Hosted Servers</b></summary>
<br />

- **Local-first Room database** — Playlists, likes, history, and stats stay on your device.
- **Optional account connections** — Connect YouTube Music, YouTube Video Hub (encrypted on-device with Android Keystore AES-256-GCM), Spotify playlist import/sync, Last.fm, ListenBrainz, and Discord Rich Presence (optional key).
- **Self-hosted libraries** — Connect your own **Navidrome** or **Jellyfin** server.
- **Offline downloads &amp; backup** — Download tracks, albums, playlists, and podcast episodes for offline listening, with local backup and restore.
- **Rich share links** — Share songs, playlists, albums, artists, and podcast episodes (including timestamps) via [cadenceplay.vercel.app](https://cadenceplay.vercel.app).

</details>

<details>
<summary><b>Privacy, Security &amp; Updates</b></summary>
<br />

- **Zero ads &amp; zero tracking SDKs in `foss`** — Firebase Analytics/Crashlytics and `play-services-cronet` are excluded from the default `foss` flavor.
- **Strictly opt-in crash reports** — Off by default, crash-only (no daily background ping heartbeat), redacted locally before leaving your device.
- **Backup-excluded secrets** — Auth cookies, tokens, and server prefs are excluded from Android cloud backup and device-to-device transfer (`data_extraction_rules.xml` &amp; `backup_rules.xml`).
- **Verified delta updates** — In-app updates check HTTPS, official GitHub Release host allowlists, SHA-256 checksums, and matching APK signing certificates before prompting to install.
- **Hardened WebView solvers** — Local cipher/SABR WebViews disable `file://` access and serve only sandboxed cached scripts over virtual HTTPS origins.

</details>

---

## Installation

### Requirements
- **Android 8.0 (API 26)** or newer (`targetSdk 36`).
- Recommended ABI: **`arm64-v8a`** (most modern Android phones).

### Download Options

1. **GitHub Releases (recommended):** Grab the latest APK from [Releases](https://github.com/ShivanshSingh158/cadence/releases/latest) or [cadenceplay.vercel.app/download](https://cadenceplay.vercel.app/download).
   - `cadence-music-v<version>-arm64.apk` — smaller build for modern 64-bit ARM phones.
   - `cadence-music-v<version>-universal.apk` — fallback build for 32-bit ARM / x86 / emulators.
2. **Obtainium:** Add this repository URL in Obtainium to track and update releases directly from GitHub:
   ```text
   https://github.com/ShivanshSingh158/cadence
   ```

### Verify Your Download (SHA-256)

Every release ships a `SHA256SUMS.txt` file. You can verify the downloaded APK before installing:

```bash
# macOS / Linux
sha256sum cadence-music-v*-arm64.apk
```

```powershell
# Windows PowerShell
Get-FileHash .\cadence-music-v*-arm64.apk -Algorithm SHA256
```

Compare the output hash against `SHA256SUMS.txt` on the matching GitHub Release page (or at [cadenceplay.vercel.app/verify](https://cadenceplay.vercel.app/verify)).

---

## Updates & Delta Patches

Instead of re-downloading the full APK for every small release, Cadence supports compact **`CADPAT01` binary delta patches** (`.cadpat`, typically ~2–10 MB):

- Downloads quietly in the background without interrupting playback (non-forced updates).
- Verifies base APK version, SHA-256 hash, target SHA-256 hash, and Android signing certificate before install.
- Automatically falls back to the full `arm64-v8a` or `universal` APK if anything does not match.
- You can always update manually via GitHub Releases or Obtainium.

---

## Privacy & Telemetry

- **No account required** for core listening, local files, podcasts, or synced lyrics.
- **Opt-in crash reporting only (`default = false`)** — nothing is sent automatically unless you tap **Enable** in the one-time prompt or toggle it in **Settings → Content & privacy**.
- **No daily background ping heartbeat** is transmitted.
- **Full auditability:** Read [PRIVACY_POLICY.md](PRIVACY_POLICY.md) — it links directly to `DiagnosticsKeys.kt`, `ContentAndPrivacySettings.kt`, `DebugReportBuilder.kt`, `DiagnosticReportClient.kt`, `SecretRedactor.kt`, and `web-share/api/report.js`.

---

## Build from Source

No private keys, keystores, or Firebase configs are required to build the default **`foss`** debug APK.

### Prerequisites
- **JDK 21**
- **Android SDK** (`compileSdk 37`, `targetSdk 36`, `minSdk 26`, `ndkVersion 27.1.12297006`)

### Build the Android App

```bash
git clone https://github.com/ShivanshSingh158/cadence.git
cd cadence/cadence-music

# Optional: copy template and set your Android SDK path
cp local.properties.template local.properties

# Run unit tests
./gradlew :app:testArm64FossDebugUnitTest

# Build key-free FOSS debug APK
./gradlew :app:assembleArm64FossDebug
```

*(On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.)*

Optional API keys (`LASTFM_API_KEY`, `LASTFM_SECRET`, `DISCORD_APPLICATION_ID`, `FLOW_NEURO_API_KEY`, `GH_CLIENT_ID`, `GH_CLIENT_SECRET`) default to blank values and can be added to your gitignored `cadence-music/local.properties`. See [cadence-music/SETUP.md](cadence-music/SETUP.md) for details.

### Build the Companion Web App (`web-share/`)

```bash
cd web-share
npm ci
npm run build
node scripts/smoke.mjs
```

---

## Repository Layout

| Path | Description |
| :--- | :--- |
| [`cadence-music/`](cadence-music/) | Active Android app (Kotlin, Jetpack Compose, Media3, Room, Rust DSP & multi-module lyrics/canvas stack) |
| [`web-share/`](web-share/) | Companion web app, share links, `/api/version`, `/api/config`, and opt-in crash report API (Vercel root directory) |
| [`scripts/`](scripts/) | Release packaging and `CADPAT01` delta-patch tooling (`prepare_release.py`) |
| [`tools/`](tools/) | Utility scripts |
| `osho-player/` | **Deprecated legacy project** kept temporarily for archive reference — active development is exclusively in `cadence-music/` |

---

## FAQ

<details>
<summary><b>Is Cadence Music free and ad-free?</b></summary>
<br />
Yes. Cadence Music is free, open source under GPLv3, and contains no ads or tracking SDKs in the <code>foss</code> build.
</details>

<details>
<summary><b>Do I need to sign in to YouTube or Spotify?</b></summary>
<br />
No. You can stream, listen to podcasts, use synced lyrics, and play local audio without connecting any account. Signing in is optional and only unlocks your own library, subscriptions, playlists, and Watch Later sync.
</details>

<details>
<summary><b>Is it safe to sign in with my account?</b></summary>
<br />
All session cookies and OAuth tokens are stored exclusively on your device, excluded from Android cloud backups, and never included in crash reports. Because the entire source code is public, you can verify this yourself in <code>SecretRedactor.kt</code> and <code>data_extraction_rules.xml</code>.
</details>

<details>
<summary><b>Why is Cadence not on the Google Play Store?</b></summary>
<br />
Open-source third-party YouTube Music clients are distributed directly via GitHub Releases (and Obtainium) rather than Google Play.
</details>

<details>
<summary><b>I previously selected an alternate app icon/name — will updating break my shortcut?</b></summary>
<br />
No. Starting with <code>v1.4.44</code>, third-party trademark/novelty icons were removed and existing users are migrated back to the primary Cadence Music launcher alias safely on first start so no launcher icon disappears.
</details>

<details>
<summary><b>Where should I report bugs or request features?</b></summary>
<br />
Use <a href="https://github.com/ShivanshSingh158/cadence/issues">GitHub Issues</a> (please remove cookies, tokens, emails, and private server URLs before posting logs). For security vulnerabilities, please follow <a href="SECURITY.md">SECURITY.md</a> and report privately.
</details>

---

## Contributing

Contributions, bug reports, translations, and documentation fixes are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) and our [Code of Conduct](CODE_OF_CONDUCT.md) before opening a pull request.

- **Bug reports & feature ideas:** [GitHub Issues](https://github.com/ShivanshSingh158/cadence/issues)
- **Security issues:** [Private Vulnerability Reporting](SECURITY.md)

---

## Credits & License

Cadence Music is built on the shoulders of great open-source projects, especially **[Echo Music](https://github.com/EchoMusicApp/Echo-Music)**, **[Metrolist](https://github.com/mostafaalagamy/Metrolist)**, **[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor)**, **[MediaServiceCore](https://github.com/yuliskov/MediaServiceCore)**, **FFmpeg**, and **FFTW 3.3.10**. Full attributions live in [CREDITS.md](CREDITS.md) and in-app under **Settings → About → Open source licenses**.

```text
Copyright (C) 2026 Shivansh Singh and Cadence Music contributors.
Upstream copyright notices from Echo Music, Metrolist, and third-party libraries are preserved.
```

Licensed under the **GNU General Public License v3.0 (GPLv3)** — see [LICENSE](LICENSE) for full terms.
