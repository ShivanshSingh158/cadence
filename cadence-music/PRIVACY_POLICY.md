# Privacy Policy

See [../PRIVACY_POLICY.md](../PRIVACY_POLICY.md) for the current Cadence Music privacy policy (opt-in diagnostics only, OFF by default).

## YouTube Video Hub (Optional OAuth Sign-In)

- When you opt in to **YouTube Video Hub**, Cadence performs YouTube's device-code OAuth flow (`youtube.com/activate`) and stores your access/refresh tokens **exclusively on-device encrypted with Android Keystore AES-256-GCM** (`cadence_video_hub_auth_secure`, excluded from backups).
- This session is completely separate from YouTube Music cookie login. You can disconnect it anytime from **Settings → Content & privacy → YouTube Video Hub** or from the Podcasts tab.
- While signed in, playback progress pings are sent directly to YouTube (`/api/stats/playback` and `/api/stats/watchtime?final=1`) so your YouTube History and resume bars stay updated. Disable anytime via **Settings → Content & privacy → Sync watch history to YouTube** (also auto-paused by **Pause listening history**). Local episode resume timestamps remain on-device only.
