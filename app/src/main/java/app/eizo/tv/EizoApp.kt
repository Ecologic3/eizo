package app.eizo.tv

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.util.Log
import app.eizo.tv.data.db.EizoDatabase
import app.eizo.tv.data.prefs.SettingsStore
import app.eizo.tv.data.youtube.YouTubeRepository
import app.eizo.tv.update.AppUpdater
import app.eizo.tv.util.LocaleHelper
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.liskovsoft.sharedutils.okhttp.OkHttpManager
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import com.liskovsoft.youtubeapi.service.internal.MediaServiceData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EizoApp : Application(), ImageLoaderFactory {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var database: EizoDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var repository: YouTubeRepository
        private set
    lateinit var appUpdater: AppUpdater
        private set

    val isLowRamDevice: Boolean by lazy {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.isLowRamDevice == true
    }

    override fun onCreate() {
        super.onCreate()

        settingsStore = SettingsStore(this)
        applyContentLocale()

        database = EizoDatabase.build(this)
        repository = YouTubeRepository(
            appContext = this,
            historyDao = database.historyDao(),
            searchHistoryDao = database.searchHistoryDao(),
            followedChannelDao = database.followedChannelDao(),
            settingsStore = settingsStore,
        )
        appUpdater = AppUpdater(client = OkHttpManager.instance().client)

        appScope.launch(Dispatchers.IO) {
            runCatching {
                val data = MediaServiceData.instance()
                data.setFormatEnabled(MediaServiceData.FORMATS_ALL, true)
                data.setContentHidden(
                    MediaServiceData.CONTENT_SHORTS_ALL,
                    settingsStore.settings.value.hideShorts,
                )
                YouTubeServiceManager.instance().warmUpCacheIfNeeded()
            }.onFailure {
                Log.w("EizoApp", "Warmup warning: ${it.message}")
            }
        }
    }

    fun applyContentLocale() {
        val settings = settingsStore.settings.value
        val globalPrefs = GlobalPreferences.instance(this)
        globalPrefs.preferredLanguage = LocaleHelper.resolveLanguageCode(settings.contentLanguage)
        globalPrefs.preferredCountry = LocaleHelper.resolveCountryCode(settings.contentCountry)
    }

    override fun newImageLoader(): ImageLoader {
        val memoryPercent = if (isLowRamDevice) 0.12 else 0.22
        val diskBytes = if (isLowRamDevice) 16L * 1024L * 1024L else 40L * 1024L * 1024L
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(memoryPercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_images"))
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .crossfade(false)
            .build()
    }
}
