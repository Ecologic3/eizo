# Eizo Developer Reference

Project: **Eizo** (`app.eizo.tv`) - Ad-free, open-source Android TV / Google TV / Fire TV YouTube client.

## Architecture Overview

- **UI & Platform**: Native Kotlin + Jetpack Compose for TV (`androidx.tv:tv-material:1.0.1`) + Media3 ExoPlayer (`1.11.2`).
- **YouTube Backend**: Vendored `yuliskov/MediaServiceCore` (`:mediaserviceinterfaces`, `:youtubeapi`) + `yuliskov/SharedModules` (`:sharedutils`, `:commons-io-2.8.0`, `:j2v8`) under `third_party/`. See [UPSTREAM_PATCHES.md](UPSTREAM_PATCHES.md) for AGP 8.13.2 and OkHttp 4.12.0 compatibility notes.
- **Anonymous & Signed-In Modes**:
  - Persistent `visitorData` + `visitorCookie` stored in `MediaServiceData` and attached as `X-Goog-Visitor-Id` by `RetrofitOkHttpHelper` on `/browse`, `/search`, `/player`, `/next`, and `/api/stats/`.
  - Calls `TrackingService.instance().updateWatchTime(...)` directly during playback in `YouTubeRepository.reportAnonymousWatchProgress(...)` so YouTube's server-side anonymous recommendations adapt even without a Google account.
  - Local Room SQLite database (`EizoDatabase` / `eizo.db`) stores Watch History (`WatchHistoryEntity`), Continue Watching progress bars, and Search History (`SearchHistoryEntity`).
- **Player & Integrations**:
  - `EizoPlayerController`: DASH MPD, remote DASH, HLS, and progressive stream fallback; quality/codec/HDR, speed, captions, and audio track selection; periodic local + server watch-time persistence; autoplay countdown.
  - `SponsorBlockEngine`: Auto-skip across 8 configurable categories, colored seekbar segments, and an Undo toast (unit-tested in `SponsorBlockEngineTest.kt`).

## Module Layout (`app/src/main/java/app/eizo/tv/`)

- `EizoApp.kt`, `MainActivity.kt` - Application initialization (`GlobalPreferences`, MediaServiceCore, Room, repository) and Leanback launcher activity.
- `data/db/` - `EizoDatabase.kt`, `HistoryDao.kt`, `WatchHistoryEntity.kt`, `SearchHistoryEntity.kt`.
- `data/model/VideoModels.kt` - Domain models for feeds, videos, shelves, and playback streams.
- `data/prefs/SettingsStore.kt` - Persistent user settings (playback, SponsorBlock categories, UI/content preferences).
- `data/youtube/YouTubeRepository.kt` - Browse/topic feeds, shelf pagination, search + suggestions, channel browsing, anonymous watch-time reporting, and InnerTube client fallback.
- `player/` - `EizoPlayerController.kt`, `SponsorBlockEngine.kt`.
- `ui/` - `EizoRoot.kt`, `EizoViewModel.kt`, `theme/Theme.kt`, `components/VideoCard.kt`, and `screens/` (`HomeScreen.kt`, `SearchScreen.kt`, `HistoryScreen.kt`, `ChannelScreen.kt`, `PlayerScreen.kt`, `SettingsScreen.kt`).

## Build & Test Commands

Requires **JDK 17** and **Android SDK 36** (`compileSdk = 36`, `buildToolsVersion = "36.0.0"`, `minSdk = 23`, `targetSdk = 35`):

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Build outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (`armeabi-v7a` + `arm64-v8a`, compressed jniLibs)
- Release APKs with ABI splits:
  ```bash
  ./gradlew :app:assembleRelease -PenableAbiSplits=true --console=plain
  ```

Sideloading and ADB instructions: [INSTALL_TV.md](INSTALL_TV.md).
