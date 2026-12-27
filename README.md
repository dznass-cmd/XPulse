# XPulse — X/Twitter Feed Reader for Samsung Galaxy Watch 7

Standalone **Wear OS** app built with **Kotlin** and **Jetpack Compose for Wear OS**, designed for the circular AMOLED display and touch bezel of the **Samsung Galaxy Watch 7**.

Read X/Twitter posts via configurable **RSS / Atom / JSON** feeds (e.g., RSSHub, Nitter, RSS.app, or your own backend/proxy) with **built-in demo mode** and **periodic background notifications**.

> Português (Brasil): [README.pt-BR.md](README.pt-BR.md)

## Features

- **Standalone Wear OS app** (no companion phone app required).
- **Circular AMOLED UI**: pure black (`#000000`) theme, high-contrast cards, curved `TimeText`, `PositionIndicator`, and `Vignette`.
- **Rotary / touch bezel scrolling**: smooth `ScalingLazyColumn` navigation on Galaxy Watch 7.
- **Full post reader** with author avatar, `@handle`, RT / Reply / Media indicators, timestamp, source label, and read/unread toggle.
- **Multi-format feed parser**:
  - RSS 2.0 (Nitter, RSS.app, RSSHub RSS, standard feeds)
  - Atom XML
  - JSON Feed 1.1 (`items`)
  - Simple JSON arrays or `{ "tweets": [...] }` / `{ "data": [...] }`
- **Demo Mode included**: launch and explore realistic sample posts immediately before configuring live URLs.
- **HTTP conditional caching (`ETag` / `Last-Modified`)**: `304 Not Modified` responses skip payload download, XML/JSON parsing, and flash writes.
- **Battery-aware background sync (`WorkManager`)**: configurable interval (`15 min`, `30 min`, `1 h`, `3 h`, or `Off`) with flex batching window, network & battery-not-low constraints, and exponential backoff.
- **Grouped notifications**: prevents notification floods (skips notifying on the initial live sync and caps individual alerts per batch).
- **English & Brazilian Portuguese** localization (`values/` and `values-pt-rBR/`).

## Build from source

Requirements: JDK 17+, Android SDK (`platforms/android-36`, `build-tools/35.0.0`).

```bash
./gradlew testDebugUnitTest assembleRelease
```

The optimized R8-shrunk APK (~2.9 MB, signed with `signing.properties` if present or debug key fallback for local sideloading) is generated at:

```text
app/build/outputs/apk/release/app-release.apk
```

For Play Store distribution, create a `signing.properties` file at the project root with your own keystore (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).

## Install on Samsung Galaxy Watch 7 (via `adb`)

1. On the watch: **Settings → About watch → Software information → tap "Software version" 7 times** to enable Developer Options.
2. Go to **Settings → Developer options**:
   - Turn on **ADB debugging**.
   - Open **Wireless debugging** (make sure the watch is on the same Wi-Fi network as your computer).
3. Pair and connect from your computer:
   ```bash
   adb pair <WATCH_IP>:<PAIR_PORT> <PAIRING_CODE>
   adb connect <WATCH_IP>:<CONNECT_PORT>
   ```
4. Install the optimized APK:
   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```
5. Open **XPulse** from the watch app drawer.

## Adding live X/Twitter RSS or JSON feeds

### Option A — Directly on the watch
Open **Settings (gear icon) → Add feed**, then type, paste (from your phone keyboard), or dictate the URL.

### Option B — Push a feed URL via `adb` (fastest)
```bash
adb shell am start -a android.intent.action.VIEW -d "xpulse://add-feed?url=https://YOUR_FEED_URL"
```

### Supported feed examples
- **RSSHub**: `https://<your-rsshub>/twitter/user/<handle>` or append `?format=json`
- **Nitter RSS**: `https://<nitter-instance>/<handle>/rss`
- **RSS.app**: generated X/Twitter RSS or JSON feed URL
- **Custom JSON endpoint**:
  ```json
  [
    {
      "id": "12345",
      "author": "Display Name",
      "handle": "username",
      "text": "Tweet body here",
      "url": "https://x.com/username/status/12345",
      "created_at": "2026-12-27T18:00:00Z",
      "is_retweet": false
    }
  ]
  ```

> **Note:** Self-hosted HTTP feeds on your local LAN (e.g. `http://192.168.1.10:1200/...`) are allowed by `network_security_config.xml`. Use `https://` for public internet feeds whenever possible.
