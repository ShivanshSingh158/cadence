# Credits, Upstream Attribution & Third-Party Licenses

In accordance with **GNU General Public License v3.0 (Sections 4, 5, and 6)**, this document credits the open-source projects Cadence Music builds upon and summarizes modifications made to them.

## Upstream Lineage

**Cadence Music** (`com.oshostream.music`, maintained by Shivansh Singh, 2026) is a modified derivative of:

- **[Echo Music](https://github.com/EchoMusicApp/Echo-Music)** — GNU GPLv3 (`iad1tya` and contributors)
- **[Metrolist](https://github.com/mostafaalagamy/Metrolist)** — GNU GPLv3 (`mostafaalagamy` and `MetrolistGroup`)

We are genuinely grateful to the maintainers, contributors, and translators of both projects.

## Summary of Cadence Music Modifications (2026)

- Rebranded application ID (`com.oshostream.music`), launcher icons, web companion (`web-share/`), and user-facing documentation while preserving upstream copyright headers and internal package compatibility (`echo.music.iad1tya`).
- Added Audio + Video Podcasts with single-audio focus lock, direct YouTube channel feeds, Watch Later sync, and Picture-in-Picture support.
- Added MusicFlow ("Best-Part" explorer) and persistent Picked For You Home recommendations with reconnect artwork/metadata refresh.
- Added `CADPAT01` binary delta OTA updater (`ApkDeltaPatcher` + `UpdateDownloadWorker`) with release-host allowlisting, SHA-256 verification, and Android signing-certificate matching.
- Switched crash/error reporting to **strictly opt-in (default OFF)** with an equal-weight first-run consent dialog, single canonical toggle in **Settings → Content & privacy**, non-YouTube `lastProbeHost` redaction, and **no daily background health ping heartbeat**.
- Removed inherited third-party trademark and celebrity/IP novelty launcher icon aliases (with safe PackageManager migration for existing users) and removed dead `play-services-cronet` from the `foss` flavor.
- Hardened cipher/SABR WebViews (`allowFileAccess = false`, `allowFileAccessFromFileURLs = false`, virtual HTTPS asset interception, `JSONObject.quote` escaping) and hardened `web-share/` (external CSP-safe copy script, non-JWT Supabase key support in distributed rate limiter, server-derived short codes).
- Moved optional third-party API credentials (`LASTFM_API_KEY`, `LASTFM_SECRET`, `DISCORD_APPLICATION_ID`, `FLOW_NEURO_API_KEY`) to `local.properties` / environment variables; removed upstream `google-services.json` and static Apple Music JWT fallback.
- Added in-app **Settings → About → Open source licenses** screen.

## Third-Party Libraries & Source Offers

| Component | License | Source / Notes |
| :--- | :--- | :--- |
| [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (`v0.27.1`) | GNU GPLv3 | Stream & metadata extraction |
| `innertubex-android` (`v0.7.0`) | GNU GPLv3 | `MetrolistGroup/innertubex` |
| [FFTW 3.3.10](https://www.fftw.org/) | GNU GPLv2+ | Full source archive included at `cadence-music/app/src/main/cpp/vibrafp/third_party/fftw-3.3.10.tar.gz` |
| [FFmpeg / ffmpeg-kit-audio](https://ffmpeg.org/) (`6.0-2`) | LGPLv3 / GPLv3 | Audio processing & DSP support |
| `cadence-music/rust/` (`echo_dsp`, `echo_metadata`, `echo_usbaudio`) | GPLv3 (project) | Full Rust crate source included |
| [HydeYYHH/MediaServiceCore](https://github.com/HydeYYHH/MediaServiceCore) (`befee24`, `:msc-common`) | GNU GPLv3 | Standalone pure-JVM YouTube & Music core (derived from `yuliskov/MediaServiceCore` MIT); vendored under `cadence-music/third_party/MediaServiceCoreCommon/` (legacy MIT/RxJava3 modules removed) |
| [HydeYYHH/Litube](https://github.com/HydeYYHH/Litube) (`v4.0.0`, `786a63a`) | GNU GPLv3 | Adopted core playback/transport/cache-key/client-order/DASH/recovery/audio-track/provisional/search-merge plus `AnonymousHomeIdentity`, `HomeDiscovery`, `SharedSubscriptionsBrowse`, `ContentSnapshots`, and `RecommendationMenuEndpoint` modules under `echo.music.iad1tya.podcast.engine` with preserved headers |
| [AndroidX](https://developer.android.com/jetpack) (`Compose`, `Media3`, `Room`, `Hilt`, `WorkManager`) | Apache-2.0 | Core Android UI, playback, DB, DI & background work |
| [Ktor](https://ktor.io/), OkHttp, Retrofit, Coil, Kotlinx | Apache-2.0 | Networking, serialization & image loading |
| [Mozilla Rhino](https://github.com/mozilla/rhino) (`1.7.15`) | MPL-2.0 | JavaScript runtime support |
| [quickjs-kt-android](https://github.com/dokar3/quickjs-kt) (`1.0.14`) | MIT | Sandboxed QuickJS runtime |
| [uCrop](https://github.com/Yalantis/uCrop), Lottie, Konfetti, MaterialKolor, SmoothCorner | Apache-2.0 / MIT / ISC | Image cropping, animations & dynamic color |
| Google Play Services (`Cast`, `Location`, `Firebase`) | Proprietary | **Excluded from default `foss` flavor** (optional `gms` flavor only) |

## Trademarks & Non-Affiliation

Cadence Music is an independent open-source project and is **not affiliated with, endorsed by, or sponsored by** Google, YouTube, Spotify, Apple, Last.fm, ListenBrainz, or Discord. All trademarks, logos, and brand names are the property of their respective owners.
