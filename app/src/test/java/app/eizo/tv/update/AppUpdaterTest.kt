package app.eizo.tv.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun isNewerVersionDetectsMinorPatchAndMajorUpdates() {
        assertTrue(AppUpdater.isNewerVersion("v1.1.0", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("1.0.1", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("v2.0.0", "1.9.9"))
    }

    @Test
    fun isNewerVersionReturnsFalseForEqualOrOlderVersions() {
        assertFalse(AppUpdater.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0", "1.0.1"))
        assertFalse(AppUpdater.isNewerVersion("v0.9.9", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.9.9", "2.0.0"))
    }

    @Test
    fun isNewerVersionHandlesPreReleaseSuffixes() {
        assertTrue(AppUpdater.isNewerVersion("1.0.0", "1.0.0-beta.1"))
        assertTrue(AppUpdater.isNewerVersion("1.0.0-beta.2", "1.0.0-beta.1"))
        assertTrue(AppUpdater.isNewerVersion("1.0.0-beta.10", "1.0.0-beta.2"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0-beta.1", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0-beta.1", "1.0.0-beta.2"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0-beta.1", "1.0.0-beta.1"))
    }

    @Test
    fun selectBestApkAssetChoosesArm64On64BitTv() {
        val assets = listOf(
            "SHA256SUMS.txt" to "https://example.com/SHA256SUMS.txt",
            "eizo-1.1.0-armeabi-v7a.apk" to "https://example.com/eizo-1.1.0-armeabi-v7a.apk",
            "eizo-1.1.0-arm64-v8a.apk" to "https://example.com/eizo-1.1.0-arm64-v8a.apk",
            "eizo-1.1.0-universal.apk" to "https://example.com/eizo-1.1.0-universal.apk",
        )

        val selected = AppUpdater.selectBestApkAsset(
            assets = assets,
            supportedAbis = listOf("arm64-v8a", "armeabi-v7a", "armeabi"),
        )

        assertEquals("eizo-1.1.0-arm64-v8a.apk", selected?.first)
    }

    @Test
    fun selectBestApkAssetChoosesArmeabiV7aOn32BitTv() {
        val assets = listOf(
            "SHA256SUMS.txt" to "https://example.com/SHA256SUMS.txt",
            "eizo-1.1.0-arm64-v8a.apk" to "https://example.com/eizo-1.1.0-arm64-v8a.apk",
            "eizo-1.1.0-armeabi-v7a.apk" to "https://example.com/eizo-1.1.0-armeabi-v7a.apk",
            "eizo-1.1.0-universal.apk" to "https://example.com/eizo-1.1.0-universal.apk",
        )

        val selected = AppUpdater.selectBestApkAsset(
            assets = assets,
            supportedAbis = listOf("armeabi-v7a", "armeabi"),
        )

        assertEquals("eizo-1.1.0-armeabi-v7a.apk", selected?.first)
    }

    @Test
    fun selectBestApkAssetFallsBackToUniversalWhenAbiDoesNotMatch() {
        val assets = listOf(
            "SHA256SUMS.txt" to "https://example.com/SHA256SUMS.txt",
            "eizo-1.1.0-arm64-v8a.apk" to "https://example.com/eizo-1.1.0-arm64-v8a.apk",
            "eizo-1.1.0-universal.apk" to "https://example.com/eizo-1.1.0-universal.apk",
        )

        val selected = AppUpdater.selectBestApkAsset(
            assets = assets,
            supportedAbis = listOf("x86_64", "x86"),
        )

        assertEquals("eizo-1.1.0-universal.apk", selected?.first)
    }

    @Test
    fun selectBestApkAssetIgnoresNonApkFiles() {
        val assets = listOf(
            "SHA256SUMS.txt" to "https://example.com/SHA256SUMS.txt",
            "release-notes.md" to "https://example.com/release-notes.md",
            "eizo-1.1.0-arm64-v8a.apk.sha256" to "https://example.com/eizo-1.1.0-arm64-v8a.apk.sha256",
        )

        val selected = AppUpdater.selectBestApkAsset(
            assets = assets,
            supportedAbis = listOf("arm64-v8a"),
        )

        assertNull(selected)
    }
}
