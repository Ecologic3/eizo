package app.eizo.tv.data.prefs

import android.content.Context
import androidx.annotation.StringRes
import app.eizo.tv.R
import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VideoCodecPreference(val prefValue: String) {
    AUTO("auto"),
    PREFER_H264("h264"),
    PREFER_VP9("vp9"),
    DISABLE_AV1("no_av1");

    @StringRes
    fun labelRes(): Int = when (this) {
        AUTO -> R.string.settings_codec_auto
        PREFER_H264 -> R.string.settings_codec_h264
        PREFER_VP9 -> R.string.settings_codec_vp9
        DISABLE_AV1 -> R.string.settings_codec_no_av1
    }

    companion object {
        fun fromPref(value: String?): VideoCodecPreference =
            entries.firstOrNull { it.prefValue == value } ?: AUTO
    }
}

data class EizoSettings(
    val uiLanguage: String = "", // "" = system default
    val contentLanguage: String = "", // "" = system default
    val contentCountry: String = "", // "" = system default
    val hideShorts: Boolean = true,
    val sponsorBlockEnabled: Boolean = true,
    val sponsorCategories: Set<String> = DEFAULT_SPONSOR_CATEGORIES,
    val autoplayNext: Boolean = true,
    val preferredMaxHeight: Int = 0, // 0 = Auto (best supported)
    val defaultPlaybackSpeed: Float = 1.0f,
    val captionsPreferred: Boolean = false,
    val videoCodecPreference: VideoCodecPreference = VideoCodecPreference.AUTO,
    val hdrEnabled: Boolean = true,
    val returnDislikeEnabled: Boolean = true,
    val overscanPaddingDp: Int = 0,
    val autoCheckUpdates: Boolean = true,
) {
    companion object {
        val ALL_SPONSOR_CATEGORIES = listOf(
            SponsorSegment.CATEGORY_SPONSOR,
            SponsorSegment.CATEGORY_SELF_PROMO,
            SponsorSegment.CATEGORY_INTERACTION,
            SponsorSegment.CATEGORY_INTRO,
            SponsorSegment.CATEGORY_OUTRO,
            SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC,
            SponsorSegment.CATEGORY_PREVIEW_RECAP,
            SponsorSegment.CATEGORY_FILLER,
        )

        val DEFAULT_SPONSOR_CATEGORIES = setOf(
            SponsorSegment.CATEGORY_SPONSOR,
            SponsorSegment.CATEGORY_SELF_PROMO,
            SponsorSegment.CATEGORY_INTERACTION,
            SponsorSegment.CATEGORY_INTRO,
            SponsorSegment.CATEGORY_OUTRO,
            SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC,
        )

        @StringRes
        fun categoryLabelRes(category: String): Int = when (category) {
            SponsorSegment.CATEGORY_SPONSOR -> R.string.sponsor_cat_sponsor
            SponsorSegment.CATEGORY_SELF_PROMO -> R.string.sponsor_cat_selfpromo
            SponsorSegment.CATEGORY_INTERACTION -> R.string.sponsor_cat_interaction
            SponsorSegment.CATEGORY_INTRO -> R.string.sponsor_cat_intro
            SponsorSegment.CATEGORY_OUTRO -> R.string.sponsor_cat_outro
            SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC -> R.string.sponsor_cat_music_offtopic
            SponsorSegment.CATEGORY_PREVIEW_RECAP -> R.string.sponsor_cat_preview
            SponsorSegment.CATEGORY_FILLER -> R.string.sponsor_cat_filler
            else -> R.string.sponsor_cat_sponsor
        }
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<EizoSettings> = _settings.asStateFlow()

    private fun load(): EizoSettings {
        val cats = prefs.getStringSet(KEY_SPONSOR_CATEGORIES, null)
            ?: EizoSettings.DEFAULT_SPONSOR_CATEGORIES
        return EizoSettings(
            uiLanguage = prefs.getString(KEY_UI_LANGUAGE, "").orEmpty(),
            contentLanguage = prefs.getString(KEY_CONTENT_LANGUAGE, "").orEmpty(),
            contentCountry = prefs.getString(KEY_CONTENT_COUNTRY, "").orEmpty(),
            hideShorts = prefs.getBoolean(KEY_HIDE_SHORTS, true),
            sponsorBlockEnabled = prefs.getBoolean(KEY_SPONSOR_ENABLED, true),
            sponsorCategories = cats.toSet(),
            autoplayNext = prefs.getBoolean(KEY_AUTOPLAY_NEXT, true),
            preferredMaxHeight = prefs.getInt(KEY_MAX_HEIGHT, 0),
            defaultPlaybackSpeed = prefs.getFloat(KEY_DEFAULT_SPEED, 1.0f),
            captionsPreferred = prefs.getBoolean(KEY_CAPTIONS_PREFERRED, false),
            videoCodecPreference = VideoCodecPreference.fromPref(prefs.getString(KEY_CODEC_PREF, null)),
            hdrEnabled = prefs.getBoolean(KEY_HDR_ENABLED, true),
            returnDislikeEnabled = prefs.getBoolean(KEY_RYD_ENABLED, true),
            overscanPaddingDp = prefs.getInt(KEY_OVERSCAN_DP, 0),
            autoCheckUpdates = prefs.getBoolean(KEY_AUTO_UPDATES, true),
        )
    }

    fun setUiLanguage(lang: String) = update {
        prefs.edit().putString(KEY_UI_LANGUAGE, lang).apply()
        it.copy(uiLanguage = lang)
    }

    fun setContentLanguage(lang: String) = update {
        prefs.edit().putString(KEY_CONTENT_LANGUAGE, lang).apply()
        it.copy(contentLanguage = lang)
    }

    fun setContentCountry(country: String) = update {
        prefs.edit().putString(KEY_CONTENT_COUNTRY, country).apply()
        it.copy(contentCountry = country)
    }

    fun setHideShorts(value: Boolean) = update {
        prefs.edit().putBoolean(KEY_HIDE_SHORTS, value).apply()
        it.copy(hideShorts = value)
    }

    fun setSponsorBlockEnabled(value: Boolean) = update {
        prefs.edit().putBoolean(KEY_SPONSOR_ENABLED, value).apply()
        it.copy(sponsorBlockEnabled = value)
    }

    fun toggleSponsorCategory(category: String) = update { current ->
        val next = current.sponsorCategories.toMutableSet()
        if (!next.add(category)) next.remove(category)
        prefs.edit().putStringSet(KEY_SPONSOR_CATEGORIES, next).apply()
        current.copy(sponsorCategories = next)
    }

    fun setAutoplayNext(value: Boolean) = update {
        prefs.edit().putBoolean(KEY_AUTOPLAY_NEXT, value).apply()
        it.copy(autoplayNext = value)
    }

    fun setPreferredMaxHeight(height: Int) = update {
        prefs.edit().putInt(KEY_MAX_HEIGHT, height).apply()
        it.copy(preferredMaxHeight = height)
    }

    fun setDefaultPlaybackSpeed(speed: Float) = update {
        prefs.edit().putFloat(KEY_DEFAULT_SPEED, speed).apply()
        it.copy(defaultPlaybackSpeed = speed)
    }

    fun setCaptionsPreferred(value: Boolean) = update {
        prefs.edit().putBoolean(KEY_CAPTIONS_PREFERRED, value).apply()
        it.copy(captionsPreferred = value)
    }

    fun setVideoCodecPreference(pref: VideoCodecPreference) = update {
        prefs.edit().putString(KEY_CODEC_PREF, pref.prefValue).apply()
        it.copy(videoCodecPreference = pref)
    }

    fun setHdrEnabled(value: Boolean) = update {
        prefs.edit().putBoolean(KEY_HDR_ENABLED, value).apply()
        it.copy(hdrEnabled = value)
    }

    fun setReturnDislikeEnabled(value: Boolean) = update {
        prefs.edit().putBoolean(KEY_RYD_ENABLED, value).apply()
        it.copy(returnDislikeEnabled = value)
    }

    fun setOverscanPaddingDp(dp: Int) = update {
        prefs.edit().putInt(KEY_OVERSCAN_DP, dp).apply()
        it.copy(overscanPaddingDp = dp)
    }

    fun setAutoCheckUpdates(value: Boolean) = update {
        prefs.edit().putBoolean(KEY_AUTO_UPDATES, value).apply()
        it.copy(autoCheckUpdates = value)
    }

    private inline fun update(block: (EizoSettings) -> EizoSettings) {
        _settings.value = block(_settings.value)
    }

    companion object {
        const val PREFS_NAME = "eizo_settings"
        const val KEY_UI_LANGUAGE = "ui_language"
        private const val KEY_CONTENT_LANGUAGE = "content_language"
        private const val KEY_CONTENT_COUNTRY = "content_country"
        private const val KEY_HIDE_SHORTS = "hide_shorts"
        private const val KEY_SPONSOR_ENABLED = "sponsor_enabled"
        private const val KEY_SPONSOR_CATEGORIES = "sponsor_categories"
        private const val KEY_AUTOPLAY_NEXT = "autoplay_next"
        private const val KEY_MAX_HEIGHT = "max_height"
        private const val KEY_DEFAULT_SPEED = "default_speed"
        private const val KEY_CAPTIONS_PREFERRED = "captions_preferred"
        private const val KEY_CODEC_PREF = "codec_pref"
        private const val KEY_HDR_ENABLED = "hdr_enabled"
        private const val KEY_RYD_ENABLED = "ryd_enabled"
        private const val KEY_OVERSCAN_DP = "overscan_dp"
        private const val KEY_AUTO_UPDATES = "auto_updates"
    }
}
