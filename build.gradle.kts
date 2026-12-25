plugins {
    id("com.android.application") version "8.13.2" apply false
    id("com.android.library") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.3.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.3.21" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
}

subprojects {
    configurations.configureEach {
        resolutionStrategy {
            force(
                "com.squareup.okhttp3:okhttp:4.12.0",
                "com.squareup.okhttp3:okhttp-dnsoverhttps:4.12.0",
                "com.squareup.okhttp3:logging-interceptor:4.12.0",
                "com.squareup.okhttp3:okhttp-brotli:4.12.0",
                "org.jetbrains.kotlin:kotlin-stdlib:2.3.21",
                "org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.3.21",
                "org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.3.21",
                "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2",
                "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2",
                "androidx.core:core-ktx:1.18.0",
                "androidx.core:core:1.18.0",
            )
        }
    }
}
