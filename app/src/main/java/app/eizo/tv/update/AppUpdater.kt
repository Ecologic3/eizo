package app.eizo.tv.update

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

data class ReleaseUpdate(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val assetName: String,
    val htmlUrl: String,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val update: ReleaseUpdate) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

class AppUpdater(
    private val client: OkHttpClient,
    private val repoOwner: String = "Ecologic3",
    private val repoName: String = "eizo",
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun checkForUpdate(
        currentVersion: String,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Eizo-TV/$currentVersion")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext UpdateCheckResult.UpToDate
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error(
                        "Server returned HTTP ${response.code}"
                    )
                }

                val bodyString = response.body?.string().orEmpty()
                if (bodyString.isBlank()) {
                    return@withContext UpdateCheckResult.Error("Empty server response")
                }

                val release = json.decodeFromString<GitHubReleaseDto>(bodyString)
                val tagName = release.tagName.trim()
                if (tagName.isBlank()) {
                    return@withContext UpdateCheckResult.Error("Missing release version")
                }

                if (!isNewerVersion(tagName, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate
                }

                val assetPairs = release.assets.map { it.name to it.browserDownloadUrl }
                val selectedAsset = selectBestApkAsset(assetPairs, supportedAbis)
                    ?: return@withContext UpdateCheckResult.Error(
                        "Release $tagName does not contain an APK asset"
                    )

                val cleanVersion = tagName.removePrefix("v").removePrefix("V")
                UpdateCheckResult.UpdateAvailable(
                    ReleaseUpdate(
                        versionName = cleanVersion,
                        tagName = tagName,
                        releaseNotes = release.body.orEmpty().trim(),
                        downloadUrl = selectedAsset.second,
                        assetName = selectedAsset.first,
                        htmlUrl = release.htmlUrl,
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                e.message ?: "Failed to check for updates"
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        update: ReleaseUpdate,
        onProgress: (Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }

        val safeAssetName = update.assetName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .ifBlank { "eizo-update.apk" }
        val targetFile = File(updatesDir, safeAssetName)
        val partFile = File(updatesDir, "$safeAssetName.part")

        val request = Request.Builder()
            .url(update.downloadUrl)
            .header("User-Agent", "Eizo-TV")
            .get()
            .build()

        onProgress(0)
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Download failed (HTTP ${response.code})")
                }
                val body = response.body ?: throw IOException("Empty download response")
                val totalBytes = body.contentLength()

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastPercent = 0

                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            if (totalBytes > 0L) {
                                val percent = ((downloaded * 100L) / totalBytes)
                                    .toInt()
                                    .coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent)
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!partFile.renameTo(targetFile)) {
                throw IOException("Failed to save downloaded update")
            }

            onProgress(100)
            targetFile
        } catch (t: Throwable) {
            partFile.delete()
            throw t
        }
    }

    fun createInstallIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name") val tagName: String = "",
        val body: String? = null,
        @SerialName("html_url") val htmlUrl: String = "",
        val assets: List<GitHubAssetDto> = emptyList(),
    )

    @Serializable
    private data class GitHubAssetDto(
        val name: String = "",
        @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    )

    companion object {
        private data class ParsedVersion(
            val core: List<Int>,
            val preRelease: List<String>?,
        )

        fun isNewerVersion(candidateTag: String, currentVersion: String): Boolean {
            val candidate = parseVersion(candidateTag) ?: return false
            val current = parseVersion(currentVersion) ?: return true

            val maxLen = maxOf(candidate.core.size, current.core.size)
            for (i in 0 until maxLen) {
                val cPart = candidate.core.getOrElse(i) { 0 }
                val curPart = current.core.getOrElse(i) { 0 }
                if (cPart != curPart) {
                    return cPart > curPart
                }
            }

            val candPre = candidate.preRelease
            val curPre = current.preRelease
            return when {
                candPre == null && curPre == null -> false
                candPre == null -> true
                curPre == null -> false
                else -> comparePreRelease(candPre, curPre) > 0
            }
        }

        fun selectBestApkAsset(
            assets: List<Pair<String, String>>,
            supportedAbis: List<String>,
        ): Pair<String, String>? {
            val apkAssets = assets.filter { (name, url) ->
                name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()
            }
            if (apkAssets.isEmpty()) return null

            for (abi in supportedAbis) {
                val normalizedAbi = abi.trim().lowercase()
                if (normalizedAbi.isEmpty()) continue
                val abiRegex = Regex(
                    "(^|[^a-z0-9])${Regex.escape(normalizedAbi)}(?!_64)($|[^a-z0-9])"
                )
                val match = apkAssets.firstOrNull { (name, _) ->
                    abiRegex.containsMatchIn(name.lowercase())
                }
                if (match != null) return match
            }

            val universal = apkAssets.firstOrNull { (name, _) ->
                name.contains("universal", ignoreCase = true)
            }
            if (universal != null) return universal

            return apkAssets.first()
        }

        private fun parseVersion(raw: String): ParsedVersion? {
            val trimmed = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('+')
                .trim()
            if (trimmed.isEmpty()) return null

            val dashIndex = trimmed.indexOf('-')
            val coreStr = if (dashIndex >= 0) trimmed.substring(0, dashIndex) else trimmed
            val preStr = if (dashIndex >= 0) trimmed.substring(dashIndex + 1).trim() else null

            val coreParts = coreStr.split('.').map { part ->
                part.trim().toIntOrNull() ?: return null
            }
            if (coreParts.isEmpty()) return null

            val preParts = preStr
                ?.takeIf { it.isNotEmpty() }
                ?.split('.')
                ?.filter { it.isNotEmpty() }

            return ParsedVersion(core = coreParts, preRelease = preParts)
        }

        private fun comparePreRelease(a: List<String>, b: List<String>): Int {
            val minLen = minOf(a.size, b.size)
            for (i in 0 until minLen) {
                val aId = a[i]
                val bId = b[i]
                if (aId == bId) continue

                val aNum = aId.toIntOrNull()
                val bNum = bId.toIntOrNull()
                val cmp = when {
                    aNum != null && bNum != null -> aNum.compareTo(bNum)
                    aNum != null -> -1
                    bNum != null -> 1
                    else -> aId.compareTo(bId)
                }
                if (cmp != 0) return cmp
            }
            return a.size.compareTo(b.size)
        }
    }
}
