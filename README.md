# Eizo

Ad-free, open-source YouTube client for Android TV, Google TV, and Fire TV. Works out of the box with zero Google account required (persistent anonymous recommendations plus local Watch History and Subscriptions), or with optional Google TV device-code sign-in.

## Features

- **Zero-account & optional Google TV sign-in**: Uses a persistent anonymous `visitorData` identity and watch-time pings so YouTube recommendations adapt without logging in, or pair a Google account using TV device-code OAuth when you want cloud sync.
- **Subscriptions (local & signed-in)**: Follow channels locally without an account or browse your signed-in subscriptions feed.
- **Watch History & Continue Watching**: Local Room database with watched-progress bars on cards, resume positions, and a Continue Watching shelf on Home.
- **SponsorBlock**: Auto-skip across 8 configurable categories (`sponsor`, `selfpromo`, `interaction`, `intro`, `outro`, `preview`, `music_offtopic`, `filler`), colored timeline markers, and an on-screen Undo toast.
- **Return YouTube Dislike**: Displays dislike counts alongside likes in the player info view.
- **Video Chapters & Info panel**: Browse chapters and video metadata directly inside the player.
- **Stats for Nerds**: Real-time codec, resolution, bitrate, dropped frames, and buffer telemetry overlay.
- **Hide Shorts**: Optional toggle to filter Shorts out of feeds and search results.
- **Playback controls**: Quality, video codec / HDR preference, playback speed, captions, and audio track selectors built for D-pad navigation.
- **Overscan safe margin**: Adjustable screen padding for older TVs that crop display edges.
- **In-app GitHub Releases updater**: Check for and install newer Eizo releases directly from Settings.
- **Multi-language UI & YouTube region selector**: Switch app UI language and YouTube content country/language independently.

## Supported Devices

- **Supported**: Any Android TV, Google TV, Amazon Fire TV, Nvidia Shield, or Android TV box running **Android 6.0+ (API 23+)** on **`arm64-v8a`** or **`armeabi-v7a`**.
- **Not supported**: Samsung **Tizen** and LG **webOS** TVs are not supported, because Eizo is a native Android application.

### Why GitHub Releases (not Google Play)?

Third-party YouTube clients that provide ad-free playback and integrated SponsorBlock skipping are not permitted under Google Play Developer Program Policies. Official Eizo APKs are published exclusively on **GitHub Releases**.

## Installation

Download the latest APK from [GitHub Releases](../../releases/latest):

- **`eizo-<version>-arm64-v8a.apk`** - Recommended for modern 64-bit devices (Nvidia Shield TV Pro, Chromecast with Google TV 4K, newer Fire TV / Android TV boxes).
- **`eizo-<version>-armeabi-v7a.apk`** - Recommended for 32-bit Android TVs and sticks.
- **`eizo-<version>-universal.apk`** - Works on either architecture if you are unsure.

Sideload options at a glance (full step-by-step instructions in [docs/INSTALL_TV.md](docs/INSTALL_TV.md)):

1. **Downloader app** (Android TV / Google TV / Fire TV): Install *Downloader by AFTVnews* and open the release APK URL directly on the TV.
2. **USB drive**: Copy the APK to a USB drive and install it using a file manager on the TV.
3. **ADB over network**:
   ```bash
   adb connect <TV_IP>:5555
   adb install -r eizo-<version>-arm64-v8a.apk
   ```

## Building from Source

### Requirements

- **JDK 17**
- **Android SDK 36** (`compileSdk = 36`, `buildToolsVersion = "36.0.0"`, `minSdk = 23`, `targetSdk = 35`)

### Commands

Run unit tests and build a debug APK:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Build release APKs with per-ABI splits (`arm64-v8a`, `armeabi-v7a`, `universal`):

```bash
./gradlew :app:assembleRelease -PenableAbiSplits=true
```

### Release Signing Environment Variables

To sign release builds, export the following environment variables before invoking Gradle:

```bash
export EIZO_KEYSTORE_PATH=/path/to/release.keystore
export EIZO_KEYSTORE_PASSWORD=your-keystore-password
export EIZO_KEY_ALIAS=your-key-alias
export EIZO_KEY_PASSWORD=your-key-password
```

## Disclaimer

Eizo is an independent open-source project and is not affiliated with, endorsed by, or connected to Google LLC or YouTube.

## License

Eizo is licensed under the **GNU General Public License v3.0** ([LICENSE](LICENSE)).
See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for third-party licenses and attributions.
