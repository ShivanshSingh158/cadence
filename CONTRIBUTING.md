# Contributing to Cadence Music

Thank you for taking the time to contribute to Cadence Music — whether it is a bug report, translation, docs improvement, or code fix.

## Before You Start

- Cadence Music is licensed under the **GNU General Public License v3.0 (GPLv3)**. By submitting a pull request, you agree that your contribution will be licensed under GPLv3.
- **Preserve upstream copyright headers** (`iad1tya`, Echo Music, Metrolist, and third-party authors). Never strip existing license notices.
- Follow our [Code of Conduct](CODE_OF_CONDUCT.md).
- **Never commit secrets or binaries:** no `*.jks`, `*.keystore`, `google-services.json`, `local.properties`, `.env*`, API keys, real cookies, `*.apk`, `*.aab`, or `*.cadpat`.
- **Keep privacy & trademark rules intact:** do not add third-party trademarked launcher icons/names, ad/tracking SDKs in `foss`, or default-ON telemetry.

## Reporting Bugs & Requesting Features

- Search existing [Issues](https://github.com/ShivanshSingh158/cadence/issues) first to avoid duplicates.
- Use the **Bug report** or **Feature request** issue template.
- **Always redact** cookies, tokens, emails, and private Navidrome/Jellyfin server URLs before attaching logs.
- For **security vulnerabilities**, follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

## Local Development Setup

### Android App (`cadence-music/`)
**Prerequisites:** JDK 21, Android SDK (`compileSdk 37`, `targetSdk 36`, `minSdk 26`, `ndkVersion 27.1.12297006`).

```bash
git clone https://github.com/ShivanshSingh158/cadence.git
cd cadence/cadence-music

# Configure SDK path (gitignored)
cp local.properties.template local.properties

# Run unit tests
./gradlew :app:testArm64FossDebugUnitTest

# Build key-free FOSS debug APK
./gradlew :app:assembleArm64FossDebug
```

*(On Windows PowerShell, replace `./gradlew` with `.\gradlew.bat`. If you hit an `OutOfMemoryError` on a fresh full compile, pass `-Dorg.gradle.jvmargs="-Xmx6g -XX:MaxMetaspaceSize=1g -XX:+UseG1GC"`.)*

Optional API credentials (`LASTFM_API_KEY`, `LASTFM_SECRET`, `DISCORD_APPLICATION_ID`, `FLOW_NEURO_API_KEY`, `GH_CLIENT_ID`, `GH_CLIENT_SECRET`) can be placed in your gitignored `cadence-music/local.properties` — blank defaults compile cleanly.

### Companion Web App & API (`web-share/`)
**Prerequisites:** Node.js 20+.

```bash
cd web-share
npm ci
npm run build
node scripts/smoke.mjs
```

## Pull Request Workflow

1. Fork the repository and create a focused branch from `main` (e.g. `fix/podcast-resume` or `feat/lyrics-offset`).
2. Keep changes minimal and scoped — avoid unrelated reformatting or generated build outputs.
3. Run the relevant tests/build locally before opening a PR.
4. Fill out the PR template clearly, including screenshots/clips for UI changes (no personal accounts or emails visible).
5. Respond constructively during review — we appreciate patience!

## Coding & Architecture Notes

- Follow existing Kotlin / Jetpack Compose conventions and theme tokens (`CadenceTokens`) so Dark, Pure Black, and Light modes stay legible.
- Internal Kotlin namespace remains `echo.music.iad1tya` for Room/Hilt/ProGuard compatibility and easier upstream cherry-picks.
- Route any new diagnostic/log strings through `SecretRedactor`.
- Put any new credential-bearing preferences in `backup_rules.xml` and `data_extraction_rules.xml`.

## Pull Request Checklist

- [ ] Focused diff with zero unrelated formatting sweeps
- [ ] Unit tests & debug build pass (or `web-share` build + `smoke.mjs` pass)
- [ ] No secrets, keystores, `google-services.json`, `.env*`, local paths, or binary APKs/patches committed
- [ ] No third-party trademarked launcher icons/names introduced
- [ ] Crash reporting remains strictly opt-in (default OFF) and redacted via `SecretRedactor`
- [ ] Upstream GPLv3 copyright headers preserved
