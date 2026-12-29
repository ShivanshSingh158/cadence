# Security Policy

Security matters deeply for Cadence Music — especially for users who choose to connect optional accounts or self-hosted servers. If you find a vulnerability, thank you for disclosing it responsibly.

## Supported Versions

Security fixes are released for the latest `1.4.x` builds published on [GitHub Releases](https://github.com/ShivanshSingh158/cadence/releases). Older versions are not backported.

| Version | Supported |
| :--- | :--- |
| `1.4.x` (latest) | Yes |
| `< 1.4.x` | No — please update to the latest release |

## Reporting a Vulnerability

Please report security vulnerabilities **privately** — **do NOT** open a public GitHub issue, pull request, or discussion with exploit details.

1. Open the [**Security** tab of `ShivanshSingh158/cadence`](https://github.com/ShivanshSingh158/cadence/security).
2. Click **Report a vulnerability** (GitHub Private Vulnerability Reporting).
3. Include as much of the following as you can:
   - Affected component (`cadence-music/` Android app, `web-share/` API/web app, or release pipeline)
   - Affected version / versionCode (e.g. `1.4.43 (204)`)
   - Clear reproduction steps or a minimal proof of concept
   - Expected impact and any suggested fix

### What to Expect
- **Acknowledgement:** Within **72 hours** where possible.
- **Triage & fix:** Confirmed vulnerabilities are patched on a private branch/advisory and shipped in the next `1.4.x` release.
- **Credit:** Let us know if you would like credit in the advisory and release notes (or prefer to stay anonymous).

## Scope

**In scope:**
- Authentication/cookie/token leaks or unintended cloud backup exposure (`data_extraction_rules.xml`, `backup_rules.xml`)
- Crash-report redaction bypasses in `SecretRedactor.kt` or `web-share/api/_diagnostics_common.js`
- WebView sandbox/JS-bridge injection issues (`CipherWebView`, `EjsNTransformSolver`, `PoTokenWebView`)
- Updater tampering, host-allowlist bypasses, or delta-patch (`CADPAT01`) verification bugs
- XSS, CSRF, rate-limit bypass, or auth flaws in `web-share/api/*`

**Out of scope:**
- Vulnerabilities inside third-party services (YouTube, Spotify, Last.fm, Discord, LRCLIB, GitHub, Vercel, Supabase) — please report those to the respective vendor.
- Issues that require a rooted device with physical attacker control over app storage.
- Missing optional keys (`LASTFM_*`, `DISCORD_APPLICATION_ID`, `FLOW_NEURO_API_KEY`) in self-built forks.

## Security Practices for Users

- **Download only from official sources:** [GitHub Releases](https://github.com/ShivanshSingh158/cadence/releases) or [cadenceplay.vercel.app/download](https://cadenceplay.vercel.app/download).
- **Verify SHA-256 checksums** against `SHA256SUMS.txt` on every release page before installing.
- **Keep updates enabled:** In-app updates require HTTPS, restrict downloads to official GitHub Release hosts, verify SHA-256 checksums, and verify the APK signing certificate matches the installed app before prompting to install.
- **Check logs before sharing:** When filing public bug reports, double-check logs for cookies, tokens, emails, or private self-hosted URLs.

## Security Practices for Contributors

- **Never commit secrets:** Do not commit `*.jks`, `*.keystore`, `*.p12`, `*.pfx`, `google-services.json`, `local.properties`, `.env*`, API keys, OAuth secrets, webhooks, or real user cookies.
- **Keep telemetry opt-in & redacted:** Never flip `SHARE_ANONYMOUS_REPORTS_DEFAULT` back to `true`, and ensure any new log/diagnostic fields pass through `SecretRedactor`.
- **Use strict WebView defaults:** Keep `allowFileAccess = false`, `allowFileAccessFromFileURLs = false`, and `JSONObject.quote(...)` for any JS evaluation input.
- **Keep backups safe:** Any new preference file holding credentials or tokens must be excluded in both `backup_rules.xml` and `data_extraction_rules.xml`.

Thank you for helping keep Cadence Music and its users safe.
