# Credits & Open-Source Attribution

Cadence Music is released under the **GNU General Public License v3.0 (GPLv3)** — see [LICENSE](LICENSE).

It builds directly on the work of the upstream projects and open-source contributors below.

## Upstream Projects

- **[Echo Music](https://github.com/EchoMusicApp/Echo-Music)** (GPLv3) — Direct upstream foundation, core app architecture, modules, and audio/UI infrastructure.
- **Metrolist** (GPLv3) — Original InnerTube/Compose Android music client lineage from which Echo Music descends.
- **[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor)** / **[BravePipe](https://github.com/bravepipeproject/BravePipe)** — YouTube extraction concepts and tooling.
- **[MediaServiceCore & SharedModules](https://github.com/yuliskov/MediaServiceCore)** (MIT, © 2020-present yuliskov) — Unofficial YouTube Video & Podcast Hub API (OAuth device code, Home/Subscriptions/Watch Later feeds, format extraction, and playback tracking). Patched by Cadence to replace EPL-1.0 `j2v8` with MIT `quickjs-kt` (Rhino fallback) and exclude `cronet-embedded`.
- **[NewTube](https://github.com/aleixrodriala/newtube)** (MIT) — Reference architecture for structural Shorts detection (protobuf tab-param scanner), HTTP/2 API pool keep-alive, and startup bandwidth meter policy.

## Core Libraries & Modules

- **Media3 / ExoPlayer**, **AndroidX Compose**, **Room**, **Hilt**, **WorkManager**, **DataStore**, **Palette** — Android Jetpack / Google (Apache-2.0)
- **OkHttp**, **Retrofit**, **Ktor**, **Kotlinx Serialization & Coroutines** — Square / JetBrains (Apache-2.0)
- **Coil 3** — Image loading (Apache-2.0)
- **FFmpeg-Kit** (`com.arthenica:ffmpeg-kit-audio`) — Audio processing (LGPL/GPL depending on build flags)
- **FFTW 3.3.10** (`app/src/main/cpp/vibrafp/third_party/fftw-3.3.10.tar.gz`) — Spectral analysis (GPLv2+)
- **Mozilla Rhino** & **QuickJS-KT** — JavaScript evaluation
- **UCrop** (`com.github.yalantis:ucrop`) — Artwork cropping (Apache-2.0)
- **Lottie Compose** — Vector animation playback (Apache-2.0)
- **MaterialKolor** — Dynamic Material 3 palette generation (MIT)
- **Konfetti Compose** — Celebration effects (ISC)
- **ZXing** — QR code support (Apache-2.0)
- **Timber** — Logging (Apache-2.0)

## Lyrics, Canvas & Recognition Modules

- `:lyrics`, `:kugou`, `:lrclib`, `:betterlyrics`, `:simpmusic`, `:youlyplus`, `:paxsenixlyrics`, `:unison`
- `:canvas`, `:applecanvas`, `:echomusiccanvas`, `:artistvideo`
- `:shazamkit` (incorporating concepts from [MusicRecognizer](https://github.com/aleksey-saenko/MusicRecognizer))

## Upstream Notices

All original copyright notices and GPLv3 headers present in inherited source files remain intact in accordance with GPLv3 Sections 4, 5, and 6. If you believe an attribution is missing or inaccurate, please open an issue at https://github.com/ShivanshSingh158/cadence/issues.
