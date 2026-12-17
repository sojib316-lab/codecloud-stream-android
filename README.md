# CodeCloud.BD Stream — Android App

**Live TV / streaming platform — most reliable TV portal.**
Premium navy/gold Android app for a self-hosted CodeCloud.BD Stream
backend. Anyone can use it with their own server: set your server
address in the app's Settings after installing.

Made With Love By: **Sojib Khan** · CodeCloud.BD · SINCE 2012

- Package: `bd.codecloud.stream` · minSdk 26 (Android 8.0+) · debug-signed
- Kotlin + Jetpack Compose + Media3 ExoPlayer

## Features

- Animated premium splash (gold-ring medallion, spring-in, pulsing glow,
  slim gold loading bar, ~2.5s) — data loads in parallel, splash never
  blocks on the network
- Channel grid with categories, live search, ★ favorites and a Recent
  row on Home (recently watched, persisted in DataStore)
- Player screen: channel info with ⏮ ⏭ previous/next channel buttons
  (same-category order, wraps around) and an "আরো চ্যানেল" (more
  channels) grid below — tapping switches channel in place
- Watch screen: player fixed at the top and footer fixed at the
  bottom — only the middle channel list scrolls; server selector with
  **automatic failover** to the next server on playback error
- Fullscreen landscape player with gestures: left side = brightness,
  right side = volume, horizontal = seek; tap toggles controls
- Picture-in-Picture support
- English / বাংলা toggle (persisted)
- Offline: last fetched channels are cached; if the server is unreachable
  the app shows cached channels with a clear retry banner — never a blank
  screen
- Configurable server address in Settings (placeholder
  `https://your-server.example/stream` — replace with your own server)
- Gentle fade + subtle scale screen transitions only (no slide animations)
- Bengali exit confirmation on root Back; inner screens go back;
  player Back exits fullscreen first

## Stream formats

| Format | Engine |
|---|---|
| HLS / M3U8 | ExoPlayer HLS |
| DASH / MPD | ExoPlayer DASH |
| MPEG-TS | ExoPlayer progressive |
| MP4 / WebM / MOV / MKV | ExoPlayer progressive |
| MP3 / AAC / OGG / WAV radio | ExoPlayer audio + radio UI |
| RTSP | ExoPlayer RTSP extension |
| RTMP / RTMPS | ExoPlayer RTMP extension |
| YouTube / Vimeo | WebView embed |
| FLV / SRT / UDP / AVI / WebRTC / M3U playlist | Clear message + Copy URL / Open externally (play in VLC) |

## Backend API

Uses the PHP backend's REST API in the rewrite-free form
(`api.php?path=channels`, `api.php?path=categories`) so it works on shared
hosting even when pretty-URL rewrite is unavailable. Channel objects carry
per-server `format` hints used to pick the player engine.

## Build

GitHub Actions (recommended, same pattern as Service Vault):
push this project to a repo with `build-apk.yml` copied to
`.github/workflows/build-apk.yml` (already included), or run the
workflow manually. It builds a debug APK and publishes a GitHub Release
`v1.0-build.<run_number>` with `CodeCloudBDStream.apk`.

Local build (Android SDK 36 + JDK 17):

```bash
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Project layout

```
app/src/main/java/bd/codecloud/stream/
  MainActivity.kt   splash, home grid, watch, settings, navigation
  Player.kt         ExoPlayer/WebView/unsupported players, gestures, PiP
  Data.kt           API client, models, DataStore persistence + cache
build-apk.yml       GitHub Actions APK builder (copy in .github/workflows/)
```

## Notes

- Debug-signed for personal use; generate a release keystore before
  Play Store distribution and keep it safe (losing it breaks updates).
- Stream URLs are public by design (same as the web portal).
- M3U file import is intentionally not in the app — channels are managed
  centrally in the web admin panel (M3U import lives there), so the app
  always shows the same catalogue.
