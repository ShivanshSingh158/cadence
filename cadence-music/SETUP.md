# Cadence Music — Developer Setup

For the full overview, privacy policy, and credits, see the repository root [README.md](../README.md) and [CONTRIBUTING.md](../CONTRIBUTING.md).

## Prerequisites

- **JDK 21**
- **Android SDK** (`compileSdk 37`, `targetSdk 36`, `minSdk 26`)
- **Android Studio** (optional, recommended)

## 1. Clone & Configure `local.properties`

```bash
git clone https://github.com/ShivanshSingh158/cadence.git
cd cadence/cadence-music
cp local.properties.template local.properties
```

Set your Android SDK path in `local.properties`:

```properties
sdk.dir=/path/to/your/android/sdk
```

Optional API keys (all default to blank so key-free builds work out of the box):

```properties
LASTFM_API_KEY=
LASTFM_SECRET=
DISCORD_APPLICATION_ID=
FLOW_NEURO_API_KEY=
GH_CLIENT_ID=
GH_CLIENT_SECRET=
```

## 2. Build & Test (No Private Keys Required)

The default flavor is **`foss`** (no Firebase, no Google Play Services, no `google-services.json`, and opt-in crash reporting OFF by default).

```bash
# Unit tests
./gradlew :app:testArm64FossDebugUnitTest

# Debug APK
./gradlew :app:assembleArm64FossDebug
```

*(On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.)*

## 3. Signed Release Builds (Maintainers Only)

Never commit keystores or passwords. Supply via environment variables:

```bash
export STORE_PASSWORD=...
export KEY_ALIAS=...
export KEY_PASSWORD=...
./gradlew :app:assembleArm64FossRelease :app:assembleUniversalFossRelease
```

## Confidential Files (Never Commit)

- `local.properties`
- `app/google-services.json` (unused in `foss` builds)
- `*.jks`, `*.keystore`, `*.p12`, `*.pfx`
- `.env` / `.env.*`
- `*.apk`, `*.aab`, `*.cadpat`, `release-patches/`

## License

Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) and [../CREDITS.md](../CREDITS.md).
