# Changelog

All notable releases of Cadence Music are published at [github.com/ShivanshSingh158/cadence/releases](https://github.com/ShivanshSingh158/cadence/releases).

## Unreleased / v1.4.44 (Open-Source Readiness Release)
- **GPLv3 & Compliance:** Published clean corresponding Android source (`cadence-music/`), root GNU GPLv3 `LICENSE`, `CREDITS.md`, `PRIVACY_POLICY.md`, `SECURITY.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, and in-app **Settings → About → Open source licenses**.
- **Privacy:** Switched crash/error reporting to **strictly opt-in (OFF by default, crash-only — no daily background ping heartbeat)** with an equal-weight first-run consent dialog and single canonical toggle in **Settings → Content & privacy**. Redacted non-YouTube `lastProbeHost` values.
- **Trademarks & Zero-Breakage Migration:** Removed Spotify launcher icon/name options and Echo's inherited celebrity/IP novelty icons. Existing users upgrading from a removed alias are safely migrated back to the primary Cadence icon automatically.
- **FOSS Purity:** Removed dead `play-services-cronet` dependency from the `foss` flavor (`useCronet` was hardcoded `false`).
- **Security Hardening:** Moved Last.fm, Flow Neuroengine, and Discord OAuth credentials to `local.properties` / CI Secrets; deleted unused upstream `google-services.json` and static Apple Music JWT fallback; hardened cipher/SABR WebViews (`allowFileAccessFromFileURLs = false` + virtual HTTPS interception + `JSONObject.quote`); pinned official GitHub Release hosts in `UpdateDownloadWorker`; fixed `web-share` CSP inline copy script, distributed rate limiter for non-JWT Supabase keys, and server-derived shortener codes.

## v1.4.43 (2026-12-28)
- Picked For You Home carousel with persistent picks store and automatic Canvas & lead-track resolution on reconnect.
- Upgraded Music Flow seeding, repository, and screen transitions.
- Direct-YouTube Podcasts & InnerTube refinements.
