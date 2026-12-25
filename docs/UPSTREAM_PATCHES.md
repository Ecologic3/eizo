# Upstream Patches (`third_party/`)

Eizo vendors two upstream repositories from `yuliskov` under `third_party/` so InnerTube API handling, signature/n-sig deciphering, and PO-token generation build as local Gradle modules without external AAR snapshots:

- `third_party/MediaServiceCore` (MIT)
  - `:mediaserviceinterfaces` -> `third_party/MediaServiceCore/mediaserviceinterfaces`
  - `:youtubeapi` -> `third_party/MediaServiceCore/youtubeapi`
- `third_party/SharedModules` (MIT)
  - `:sharedutils` -> `third_party/SharedModules/sharedutils`
  - `:commons-io-2.8.0` -> `third_party/SharedModules/commons-io-2.8.0`
  - `:j2v8` -> `third_party/SharedModules/j2v8`

Mappings are configured in [settings.gradle.kts](../settings.gradle.kts).

---

## 1. AGP 8.13.2, SDK 36, and Java 17 Build Patches

Upstream `MediaServiceCore` and `SharedModules` originally targeted legacy AGP (`3.x`/`4.x`) and Java 8. The following patches were applied across the five vendored module `build.gradle` files and `third_party/SharedModules/constants.gradle`:

- **AGP 8+ namespaces**: Added explicit `android { namespace ... }` to each library `build.gradle`:
  - `com.liskovsoft.mediaserviceinterfaces`
  - `com.liskovsoft.youtubeapi`
  - `com.liskovsoft.sharedutils`
  - `org.apache.commons.commonsio`
  - `com.eclipsesource.v8`
- **SDK and build-tools alignment** (`third_party/SharedModules/constants.gradle`):
  - `minSdkVersion = 23`
  - `targetSdkVersion = 35`
  - `compileSdkVersion = 36`
  - `buildToolsVersion = '36.0.0'`
- **Java 17 & Kotlin JVM target 17**:
  - Set `compileOptions` (`sourceCompatibility` / `targetCompatibility`) to `JavaVersion.VERSION_17` across all five vendored modules.
  - Set `kotlinOptions { jvmTarget = '17' }` in `:youtubeapi` and `:sharedutils`.
- **BuildConfig generation**:
  - Enabled `buildFeatures { buildConfig = true }` in `third_party/SharedModules/sharedutils/build.gradle` (required by AGP 8+ for `com.liskovsoft.sharedutils.BuildConfig` referenced in `OkHttpCommons.java`).
- **Updated transitive library versions** inside module `build.gradle` files:
  - `androidx.core:core-ktx:1.18.0`, `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2`, `androidx.annotation:annotation:1.9.1`, `androidx.appcompat:appcompat:1.7.0`, `androidx.preference:preference:1.2.1`, `androidx.webkit:webkit:1.12.1`, `com.google.code.gson:gson:2.10.1`.
  - Added `lint { abortOnError false }` on each vendored library module.

---

## 2. OkHttp 4.12.0 Compatibility Patches

Media3's `media3-datasource-okhttp` and modern Compose/networking tooling require OkHttp 4.x, whereas upstream `SharedModules` defaulted to OkHttp 3.12.x (`constants.gradle`).

- **Forced resolution in root `build.gradle.kts`**:
  - Forces `com.squareup.okhttp3:okhttp:4.12.0`, `okhttp-dnsoverhttps:4.12.0`, `logging-interceptor:4.12.0`, and `okhttp-brotli:4.12.0` across all subprojects (alongside Kotlin `2.3.21`, Coroutines `1.10.2`, and `androidx.core:core(-ktx):1.18.0`).
- **Pinned OkHttp 4.12.0 in `:sharedutils/build.gradle`**:
  - Explicitly declares `4.12.0` for `okhttp`, `okhttp-dnsoverhttps`, `logging-interceptor`, and `okhttp-brotli`, and excludes `com.squareup.okhttp3:okhttp` from `com.localebro:okhttpprofiler`.
- **Kotlin OkHttp 4 API updates in vendored sources**:
  - `third_party/MediaServiceCore/youtubeapi/src/main/java/com/liskovsoft/googlecommon/common/helpers/RetrofitOkHttpHelper.kt` - Uses OkHttp 4 property access (`request.headers`, `request.url`).
  - `third_party/MediaServiceCore/youtubeapi/src/main/java/com/liskovsoft/googleapi/drive3/DriveServiceInt.kt` - Imports `okhttp3.MediaType.Companion.toMediaTypeOrNull`.
  - `third_party/MediaServiceCore/youtubeapi/src/main/java/com/liskovsoft/youtubeapi/app/potokennp2/misc/JavaScriptUtil.kt` - Uses `.body?.string()`.
  - `third_party/SharedModules/sharedutils/src/main/java/com/liskovsoft/sharedutils/okhttp/DohProviders.kt` - Uses `okhttp3.HttpUrl.Companion.run { s.toHttpUrlOrNull() }`.

---

## 3. Runtime & Logging Patches

- **Disabled verbose OkHttp body logging** (`third_party/SharedModules/sharedutils/src/main/java/com/liskovsoft/sharedutils/okhttp/OkHttpCommons.java`):
  - `debugSetup(OkHttpClient.Builder)` no longer attaches `HttpLoggingInterceptor.Level.BODY` or `OkHttpProfilerInterceptor`, avoiding multi-megabyte logcat stalls during TV playback.

---

## 4. Rebasing Upstream Updates

When updating `third_party/MediaServiceCore` or `third_party/SharedModules` from upstream:

1. Preserve the five vendored `build.gradle` files (`namespace`, `JavaVersion.VERSION_17`, `jvmTarget = '17'`, `buildConfig = true` in `:sharedutils`) and `constants.gradle` SDK versions.
2. Check any newly added or modified Kotlin files under `youtubeapi` or `sharedutils` for OkHttp 3 method calls (`.url()`, `.headers()`, `.body()`, `HttpUrl.parse(...)`, `MediaType.parse(...)`) and migrate them to OkHttp 4 equivalents.
3. Re-verify `OkHttpCommons.debugSetup(...)` does not re-enable `Level.BODY` logging.
4. Run the full verification command:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain
   ```
