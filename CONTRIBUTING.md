# Contributing to Eizo

Contributions, bug reports, and translations are welcome.

## Development Setup

- **JDK**: 17
- **Android SDK**: `compileSdk = 36`, `buildToolsVersion = "36.0.0"`, `minSdk = 23`, `targetSdk = 35`

Before opening a pull request, run unit tests and verify a debug build:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain
```

## Coding Style

- **Kotlin + Jetpack Compose for TV**: Use `androidx.tv:tv-material` components and verify D-pad focus movement (`Up`/`Down`/`Left`/`Right`/`OK`/`Back`) across every new control.
- **Keep UI copy minimal**: Use concise labels, counts, and real error messages. Avoid explanatory paragraphs, tutorial popups, or filler text in the TV UI.
- **Match existing patterns**: Reuse existing repository, database, and player state flows instead of introducing parallel abstractions.
- **Vendored dependencies**: Avoid editing `third_party/` unless fixing an upstream compatibility or playback bug. Document any upstream patch in [docs/UPSTREAM_PATCHES.md](docs/UPSTREAM_PATCHES.md).

## Adding Translations

Eizo uses standard Android string resources under `app/src/main/res/`:

1. Copy `app/src/main/res/values/strings.xml` to `app/src/main/res/values-<lang>/strings.xml` (for example, `values-de`, `values-fr`, `values-cs`, `values-pl`).
2. Translate the string values while keeping formatting placeholders (`%s`, `%d`, `%1$s`) intact.
3. Keep TV labels short so buttons, chips, and rail items do not wrap or truncate at `1920x1080` TV scaling.
4. Register the new language option in the settings language list if applicable, and verify the build passes `./gradlew :app:assembleDebug`.

## Pull Requests

1. Keep changes focused on a single fix or feature.
2. Confirm `./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain` passes locally.
3. Include screenshots or reproduction steps on a TV or Android TV emulator for UI or focus changes.
