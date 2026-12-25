package app.eizo.tv.player

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.DefaultDashChunkSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import app.eizo.tv.R
import app.eizo.tv.data.model.AudioTrackOption
import app.eizo.tv.data.model.CaptionTrackOption
import app.eizo.tv.data.model.ChapterMark
import app.eizo.tv.data.model.PlayerStats
import app.eizo.tv.data.model.QualityOption
import app.eizo.tv.data.model.SponsorSegmentUi
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.data.model.VideoPlaybackBundle
import app.eizo.tv.data.prefs.SettingsStore
import app.eizo.tv.data.prefs.VideoCodecPreference
import app.eizo.tv.data.youtube.YouTubeRepository
import app.eizo.tv.util.LocaleHelper
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.sharedutils.okhttp.OkHttpManager
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class PlayerUiState(
    val videoId: String = "",
    val title: String = "",
    val channelName: String = "",
    val channelId: String? = null,
    val channelAvatarUrl: String? = null,
    val thumbnailUrl: String = "",
    val viewCount: String? = null,
    val likeCount: String? = null,
    val dislikeCount: String? = null,
    val likeStatus: Int = MediaItemMetadata.LIKE_STATUS_INDIFFERENT,
    val isSubscribed: Boolean = false,
    val publishedDate: String? = null,
    val description: String? = null,
    val isLive: Boolean = false,
    val isLoading: Boolean = true,
    val isBuffering: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val selectedMaxHeight: Int = 0, // 0 = Auto
    val activeVideoHeight: Int = 0,
    val qualityOptions: List<QualityOption> = emptyList(),
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val captionTracks: List<CaptionTrackOption> = emptyList(),
    val chapters: List<ChapterMark> = emptyList(),
    val sponsorSegments: List<SponsorSegmentUi> = emptyList(),
    val sponsorSkipNotice: SponsorSkipNotice? = null,
    val stats: PlayerStats = PlayerStats(),
    val showStatsOverlay: Boolean = false,
    val upNext: List<VideoItem> = emptyList(),
    val nextVideo: VideoItem? = null,
    val autoplayCountdownSec: Int? = null,
    val errorMessage: String? = null,
)

@OptIn(UnstableApi::class)
class EizoPlayerController(
    context: Context,
    private val repository: YouTubeRepository,
    private val settingsStore: SettingsStore,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sponsorEngine = SponsorBlockEngine()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var currentBundle: VideoPlaybackBundle? = null
    private var loadJob: Job? = null
    private var tickerJob: Job? = null
    private var autoplayJob: Job? = null
    private var noticeDismissJob: Job? = null
    private var retriedClientSwitch = false
    private var retriedCodecFallback = false
    private var lastLocalSaveAtMs = 0L
    private var lastServerPingAtMs = 0L

    private val isLowRamTv: Boolean =
        (appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true

    private val trackSelector = DefaultTrackSelector(appContext)

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext)
        .setRenderersFactory(
            object : DefaultRenderersFactory(appContext) {
                override fun buildTextRenderers(
                    context: Context,
                    output: TextOutput,
                    outputLooper: android.os.Looper,
                    extensionRendererMode: Int,
                    out: ArrayList<androidx.media3.exoplayer.Renderer>,
                ) {
                    val textRenderer = TextRenderer(output, outputLooper)
                    @Suppress("DEPRECATION")
                    textRenderer.experimentalSetLegacyDecodingEnabled(true)
                    out.add(textRenderer)
                }
            }.setEnableDecoderFallback(true)
        )
        .setTrackSelector(trackSelector)
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    if (isLowRamTv) 10_000 else 15_000,
                    if (isLowRamTv) 30_000 else 60_000,
                    1_500,
                    3_000,
                )
                .build()
        )
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                persistProgressNow(pingServer = false)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isLoading = playbackState == Player.STATE_BUFFERING && it.positionMs == 0L,
                )
            }
            if (playbackState == Player.STATE_READY) {
                val dur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET }
                _state.update {
                    it.copy(
                        durationMs = dur ?: it.durationMs,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
                refreshPlayerStats()
            } else if (playbackState == Player.STATE_ENDED) {
                persistProgressNow(pingServer = true, forceCompleted = true)
                startAutoplayCountdownIfEnabled()
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            refreshTrackOptions(tracks)
            refreshPlayerStats()
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "ExoPlayer error: ${error.errorCodeName}", error)
            val bundle = currentBundle

            // Automatic H.264 / SDR fallback when a TV hardware decoder chokes on AV1/VP9/HDR
            val isDecoderError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
            if (isDecoderError && !retriedCodecFallback && bundle != null) {
                retriedCodecFallback = true
                Log.w(TAG, "Decoder error on TV hardware, falling back to H.264 SDR track")
                val fallbackParams = trackSelector.buildUponParameters()
                    .setPreferredVideoMimeTypes(MimeTypes.VIDEO_H264)
                    .setMaxVideoSize(1920, 1080)
                    .build()
                trackSelector.parameters = fallbackParams
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
                return
            }

            if (!retriedClientSwitch && bundle != null) {
                retriedClientSwitch = true
                scope.launch {
                    withContext(Dispatchers.IO) {
                        runCatching { YouTubeServiceManager.instance().switchNextClientNow() }
                    }
                    playVideo(
                        videoId = bundle.videoId,
                        previewTitle = bundle.title,
                        previewChannel = bundle.channelName,
                        previewThumb = _state.value.thumbnailUrl,
                        resumeFromMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    )
                }
                return
            }
            _state.update {
                it.copy(
                    isLoading = false,
                    isBuffering = false,
                    errorMessage = appContext.getString(R.string.player_error_playback, error.errorCodeName),
                )
            }
        }
    }

    init {
        exoPlayer.addListener(playerListener)
        startTicker()
    }

    fun playVideo(
        videoId: String,
        previewTitle: String = "",
        previewChannel: String = "",
        previewThumb: String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
        clickTrackingParams: String? = null,
        resumeFromMs: Long? = null,
    ) {
        persistProgressNow(pingServer = true)
        autoplayJob?.cancel()
        loadJob?.cancel()
        sponsorEngine.clear()
        retriedClientSwitch = false
        retriedCodecFallback = false
        currentBundle = null

        val settings = settingsStore.settings.value
        val showStats = _state.value.showStatsOverlay
        _state.value = PlayerUiState(
            videoId = videoId,
            title = previewTitle,
            channelName = previewChannel,
            thumbnailUrl = previewThumb,
            isLoading = true,
            playbackSpeed = settings.defaultPlaybackSpeed,
            selectedMaxHeight = settings.preferredMaxHeight,
            qualityOptions = listOf(QualityOption(0, appContext.getString(R.string.quality_auto))),
            showStatsOverlay = showStats,
        )

        exoPlayer.stop()
        exoPlayer.clearMediaItems()

        loadJob = scope.launch {
            try {
                // Fetch SponsorBlock and Return YouTube Dislike in parallel so playback never waits
                launch {
                    val segments = repository.fetchSponsorSegments(videoId)
                    if (_state.value.videoId == videoId) {
                        sponsorEngine.setSegments(segments)
                        _state.update { it.copy(sponsorSegments = segments) }
                    }
                }
                launch {
                    val dislikes = repository.fetchDislikeStats(videoId)
                    if (dislikes != null && _state.value.videoId == videoId) {
                        _state.update {
                            it.copy(
                                likeCount = dislikes.likeCount ?: it.likeCount,
                                dislikeCount = dislikes.dislikeCount ?: it.dislikeCount,
                            )
                        }
                    }
                }

                val savedPos = resumeFromMs ?: repository.getSavedPositionMs(videoId)
                val bundle = repository.loadPlayback(videoId, clickTrackingParams)
                currentBundle = bundle

                val mediaSource = withContext(Dispatchers.IO) {
                    buildMediaSource(bundle.formatInfo)
                } ?: throw IllegalStateException(appContext.getString(R.string.player_error_unsupported))

                _state.update {
                    it.copy(
                        videoId = bundle.videoId,
                        title = bundle.title.ifBlank { previewTitle },
                        channelName = bundle.channelName.ifBlank { previewChannel },
                        channelId = bundle.channelId,
                        channelAvatarUrl = bundle.channelAvatarUrl,
                        thumbnailUrl = previewThumb.ifBlank { "https://i.ytimg.com/vi/${bundle.videoId}/hqdefault.jpg" },
                        viewCount = bundle.viewCount,
                        likeCount = it.likeCount ?: bundle.likeCount,
                        dislikeCount = it.dislikeCount ?: bundle.dislikeCount,
                        likeStatus = bundle.likeStatus,
                        isSubscribed = bundle.isSubscribed,
                        publishedDate = bundle.publishedDate,
                        description = bundle.description,
                        durationMs = bundle.durationMs,
                        isLive = bundle.isLive,
                        chapters = bundle.chapters,
                        upNext = bundle.upNext,
                        nextVideo = bundle.nextVideo,
                        errorMessage = null,
                    )
                }

                applyInitialTrackPreferences()
                exoPlayer.setPlaybackSpeed(settings.defaultPlaybackSpeed)
                exoPlayer.setMediaSource(mediaSource)
                exoPlayer.prepare()
                if (!bundle.isLive && savedPos > 5_000L && (bundle.durationMs <= 0L || savedPos < bundle.durationMs - 15_000L)) {
                    exoPlayer.seekTo(savedPos)
                }
                exoPlayer.playWhenReady = true

                // Initial watch record so recommendations/history register playback right away
                lastLocalSaveAtMs = System.currentTimeMillis()
                lastServerPingAtMs = System.currentTimeMillis()
                launch {
                    repository.saveLocalHistory(
                        videoId = bundle.videoId,
                        title = bundle.title.ifBlank { previewTitle },
                        channelName = bundle.channelName.ifBlank { previewChannel },
                        channelId = bundle.channelId,
                        thumbnailUrl = _state.value.thumbnailUrl,
                        durationMs = bundle.durationMs,
                        positionMs = savedPos,
                    )
                    repository.reportWatchProgress(bundle.formatInfo, savedPos, bundle.durationMs)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to load video $videoId", t)
                _state.update {
                    it.copy(
                        isLoading = false,
                        isBuffering = false,
                        errorMessage = t.message ?: appContext.getString(R.string.player_error_load),
                    )
                }
            }
        }
    }

    private fun buildMediaSource(formatInfo: MediaItemFormatInfo): MediaSource? {
        val userAgent = formatInfo.clientInfo?.userAgent?.takeIf { it.isNotBlank() }
            ?: "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

        val dataSourceFactory = OkHttpDataSource.Factory(OkHttpManager.instance().client)
            .setUserAgent(userAgent)

        @Suppress("DEPRECATION")
        val defaultMediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
            .experimentalParseSubtitlesDuringExtraction(true)
        val subtitleConfigs = buildSubtitleConfigurations(formatInfo)

        // 1. Live HLS streams
        if (formatInfo.isLive && formatInfo.containsHlsUrl()) {
            val hlsUrl = formatInfo.hlsManifestUrl
            if (!hlsUrl.isNullOrBlank()) {
                return defaultMediaSourceFactory.createMediaSource(
                    MediaItem.Builder()
                        .setUri(hlsUrl)
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .setSubtitleConfigurations(subtitleConfigs)
                        .build()
                )
            }
        }

        // 2. Adaptive DASH via MediaServiceCore's generated MPD (supports both VOD and dynamic LIVE streams)
        if (formatInfo.containsDashFormats()) {
            val mpdBytes = runCatching {
                formatInfo.createMpdStream()?.use { it.readBytes() }
            }.getOrNull()
            if (mpdBytes != null && mpdBytes.isNotEmpty()) {
                val manifestFactory = DataSource.Factory { ByteArrayDataSource(mpdBytes) }
                val chunkFactory = DefaultDashChunkSource.Factory(dataSourceFactory)
                    .experimentalParseSubtitlesDuringExtraction(true)
                @Suppress("DEPRECATION")
                val dashFactory = DashMediaSource.Factory(chunkFactory, manifestFactory)
                    .experimentalParseSubtitlesDuringExtraction(true)
                return dashFactory.createMediaSource(
                        MediaItem.fromUri(Uri.parse("https://www.youtube.com/api/dash/${formatInfo.videoId}.mpd"))
                    )
            }
        }

        // 3. Remote DASH manifest URL
        if (formatInfo.containsDashUrl()) {
            val dashUrl = formatInfo.dashManifestUrl
            if (!dashUrl.isNullOrBlank()) {
                return defaultMediaSourceFactory.createMediaSource(
                    MediaItem.Builder()
                        .setUri(dashUrl)
                        .setMimeType(MimeTypes.APPLICATION_MPD)
                        .setSubtitleConfigurations(subtitleConfigs)
                        .build()
                )
            }
        }

        // 4. HLS fallback
        if (formatInfo.containsHlsUrl()) {
            val hlsUrl = formatInfo.hlsManifestUrl
            if (!hlsUrl.isNullOrBlank()) {
                return defaultMediaSourceFactory.createMediaSource(
                    MediaItem.Builder()
                        .setUri(hlsUrl)
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .setSubtitleConfigurations(subtitleConfigs)
                        .build()
                )
            }
        }

        // 5. Progressive URL fallback
        if (formatInfo.containsUrlFormats()) {
            val url = formatInfo.urlFormats?.firstOrNull { !it.url.isNullOrBlank() }?.url
                ?: formatInfo.createUrlList()?.firstOrNull { !it.isNullOrBlank() }
            if (!url.isNullOrBlank()) {
                return defaultMediaSourceFactory.createMediaSource(
                    MediaItem.Builder()
                        .setUri(url)
                        .setSubtitleConfigurations(subtitleConfigs)
                        .build()
                )
            }
        }

        return null
    }

    private fun buildSubtitleConfigurations(
        formatInfo: MediaItemFormatInfo,
    ): List<MediaItem.SubtitleConfiguration> =
        formatInfo.subtitles.orEmpty()
            .filter { !it.baseUrl.isNullOrBlank() }
            .distinctBy { "${it.languageCode}_${it.name}" }
            .take(12)
            .map { sub ->
                val mime = when {
                    sub.mimeType?.contains("vtt", ignoreCase = true) == true -> MimeTypes.TEXT_VTT
                    sub.mimeType?.contains("ttml", ignoreCase = true) == true -> MimeTypes.APPLICATION_TTML
                    else -> MimeTypes.APPLICATION_TTML
                }
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.baseUrl))
                    .setMimeType(mime)
                    .setLanguage(sub.languageCode)
                    .setLabel(sub.name)
                    .build()
            }

    private fun applyInitialTrackPreferences() {
        val settings = settingsStore.settings.value
        val builder = trackSelector.buildUponParameters()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)

        if (settings.preferredMaxHeight > 0) {
            builder.setMaxVideoSize(Int.MAX_VALUE, settings.preferredMaxHeight)
        } else {
            builder.clearVideoSizeConstraints()
        }

        when (settings.videoCodecPreference) {
            VideoCodecPreference.AUTO -> builder.setPreferredVideoMimeTypes()
            VideoCodecPreference.PREFER_H264 -> builder.setPreferredVideoMimeTypes(
                MimeTypes.VIDEO_H264,
                MimeTypes.VIDEO_VP9,
            )
            VideoCodecPreference.PREFER_VP9 -> builder.setPreferredVideoMimeTypes(
                MimeTypes.VIDEO_VP9,
                MimeTypes.VIDEO_H264,
            )
            VideoCodecPreference.DISABLE_AV1 -> builder.setPreferredVideoMimeTypes(
                MimeTypes.VIDEO_VP9,
                MimeTypes.VIDEO_H264,
            )
        }

        val preferredLang = LocaleHelper.resolveLanguageCode(settings.contentLanguage)
        val systemLang = Locale.getDefault().language.ifBlank { "en" }
        val textLangs = listOf(preferredLang, systemLang, "en").distinct()

        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !settings.captionsPreferred)
        if (settings.captionsPreferred) {
            builder.setPreferredTextLanguages(*textLangs.toTypedArray())
        }
        trackSelector.parameters = builder.build()
    }

    private fun enforceCodecAndHdrFiltersIfNeeded(tracks: Tracks) {
        val settings = settingsStore.settings.value
        val disableAv1 = settings.videoCodecPreference == VideoCodecPreference.DISABLE_AV1
        val disableHdr = !settings.hdrEnabled
        if (!disableAv1 && !disableHdr) return

        // Check if current selection violates AV1 or HDR disable preference
        var violates = false
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_VIDEO) continue
            for (i in 0 until group.length) {
                if (!group.isTrackSelected(i)) continue
                val fmt = group.getTrackFormat(i)
                if ((disableAv1 && isAv1Format(fmt)) || (disableHdr && isHdrFormat(fmt))) {
                    violates = true
                }
            }
        }
        if (!violates) return

        // Find the best compliant video track group & indices
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_VIDEO) continue
            val allowedIndices = (0 until group.length).filter { i ->
                if (!group.isTrackSupported(i)) return@filter false
                val fmt = group.getTrackFormat(i)
                val okCodec = !disableAv1 || !isAv1Format(fmt)
                val okHdr = !disableHdr || !isHdrFormat(fmt)
                val okHeight = settings.preferredMaxHeight <= 0 || fmt.height <= settings.preferredMaxHeight
                okCodec && okHdr && okHeight
            }
            if (allowedIndices.isNotEmpty()) {
                val updated = trackSelector.buildUponParameters()
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, allowedIndices))
                    .build()
                trackSelector.parameters = updated
                return
            }
        }
    }

    private fun isAv1Format(format: Format): Boolean {
        val mime = format.sampleMimeType.orEmpty()
        val codecs = format.codecs.orEmpty()
        return mime.equals(MimeTypes.VIDEO_AV1, ignoreCase = true) ||
            codecs.startsWith("av01", ignoreCase = true)
    }

    private fun isHdrFormat(format: Format): Boolean {
        val color = format.colorInfo
        if (color != null && ColorInfo.isTransferHdr(color)) return true
        val codecs = format.codecs.orEmpty().lowercase(Locale.ROOT)
        return codecs.contains("vp09.02") || codecs.contains("av01.0.08m.10") || codecs.contains("av01.0.09m.10")
    }

    private fun refreshTrackOptions(tracks: Tracks) {
        enforceCodecAndHdrFiltersIfNeeded(tracks)

        val settings = settingsStore.settings.value
        val preferredLang = LocaleHelper.resolveLanguageCode(settings.contentLanguage).lowercase(Locale.ROOT)
        val displayLocale = Locale.getDefault()

        val heights = LinkedHashSet<Int>()
        var activeHeight = 0
        val audioList = mutableListOf<AudioTrackOption>()
        val captionList = mutableListOf<CaptionTrackOption>()
        var anyCaptionSelected = false

        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        if (fmt.height > 0 && group.isTrackSupported(i)) {
                            heights.add(fmt.height)
                            if (group.isTrackSelected(i)) {
                                activeHeight = fmt.height
                            }
                        }
                    }
                }
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val fmt = group.getTrackFormat(i)
                        val langName = formatLanguageLabel(fmt.language, fmt.label, displayLocale)
                        val bitrateKbps = if (fmt.bitrate > 0) " (${fmt.bitrate / 1000} kbps)" else ""
                        val label = "$langName$bitrateKbps".trim()
                        val selected = group.isTrackSelected(i)
                        audioList.add(
                            AudioTrackOption(
                                id = "${groupIdx}_$i",
                                label = label.ifBlank {
                                    appContext.getString(R.string.track_audio_fallback, audioList.size + 1)
                                },
                                groupIndex = groupIdx,
                                trackIndex = i,
                                selected = selected,
                            )
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val fmt = group.getTrackFormat(i)
                        val label = formatLanguageLabel(fmt.language, fmt.label, displayLocale)
                        val selected = group.isTrackSelected(i)
                        if (selected) anyCaptionSelected = true
                        captionList.add(
                            CaptionTrackOption(
                                id = "${groupIdx}_$i",
                                label = label.ifBlank {
                                    appContext.getString(R.string.track_captions_fallback, captionList.size + 1)
                                },
                                groupIndex = groupIdx,
                                trackIndex = i,
                                selected = selected,
                            )
                        )
                    }
                }
            }
        }

        val sortedQualities = buildList {
            add(QualityOption(0, appContext.getString(R.string.quality_auto)))
            heights.sortedDescending().forEach { h ->
                val tag = when {
                    h >= 2160 -> "2160p 4K"
                    h >= 1440 -> "1440p"
                    else -> "${h}p"
                }
                add(QualityOption(h, tag))
            }
        }

        // Prioritize the active content/UI language first, then English
        val preferredDisplayName = Locale.forLanguageTag(preferredLang)
            .getDisplayLanguage(displayLocale)
            .lowercase(Locale.ROOT)
        val sortedCaptions = buildList {
            add(CaptionTrackOption("off", appContext.getString(R.string.state_off), -1, -1, !anyCaptionSelected))
            addAll(
                captionList
                    .distinctBy { it.label }
                    .sortedBy { opt ->
                        val lower = opt.label.lowercase(Locale.ROOT)
                        when {
                            preferredDisplayName.isNotBlank() && lower.contains(preferredDisplayName) -> 0
                            lower.startsWith(preferredLang) -> 0
                            lower.contains("english") || lower.startsWith("en") -> 1
                            else -> 2
                        }
                    }
            )
        }

        val distinctAudio = audioList.distinctBy { it.label }

        _state.update {
            it.copy(
                activeVideoHeight = activeHeight,
                qualityOptions = sortedQualities,
                audioTracks = distinctAudio,
                captionTracks = sortedCaptions,
            )
        }
    }

    private fun refreshPlayerStats() {
        val vFmt = exoPlayer.videoFormat
        val aFmt = exoPlayer.audioFormat
        val res = if (vFmt != null && vFmt.width > 0 && vFmt.height > 0) {
            "${vFmt.width}×${vFmt.height}"
        } else {
            ""
        }
        val fps = if (vFmt != null && vFmt.frameRate > 0f) {
            String.format(Locale.US, "%.0f fps", vFmt.frameRate)
        } else {
            ""
        }
        val vCodec = vFmt?.codecs?.takeIf { it.isNotBlank() }
            ?: vFmt?.sampleMimeType?.substringAfter('/').orEmpty()
        val aCodec = aFmt?.codecs?.takeIf { it.isNotBlank() }
            ?: aFmt?.sampleMimeType?.substringAfter('/').orEmpty()

        _state.update {
            it.copy(
                stats = PlayerStats(
                    videoId = it.videoId,
                    resolution = res,
                    frameRate = fps,
                    videoCodec = vCodec,
                    audioCodec = aCodec,
                    videoBitrateKbps = (vFmt?.bitrate ?: 0).coerceAtLeast(0) / 1000,
                    audioBitrateKbps = (aFmt?.bitrate ?: 0).coerceAtLeast(0) / 1000,
                    isHdr = vFmt != null && isHdrFormat(vFmt),
                )
            )
        }
    }

    private fun formatLanguageLabel(langCode: String?, rawLabel: String?, displayLocale: Locale): String {
        val formatted = LocaleHelper.displayLanguageName(langCode, rawLabel, displayLocale)
        return formatted.ifBlank { appContext.getString(R.string.track_default) }
    }

    fun toggleStatsOverlay() {
        refreshPlayerStats()
        _state.update { it.copy(showStatsOverlay = !it.showStatsOverlay) }
    }

    fun updateSubscriptionState(subscribed: Boolean) {
        _state.update { it.copy(isSubscribed = subscribed) }
    }

    fun updateLikeStatus(status: Int) {
        _state.update { it.copy(likeStatus = status) }
    }

    fun togglePlayPause() {
        cancelAutoplayCountdown()
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        cancelAutoplayCountdown()
        val duration = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _state.value.durationMs
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, duration.coerceAtLeast(0L))
        exoPlayer.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun seekTo(positionMs: Long) {
        cancelAutoplayCountdown()
        val duration = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _state.value.durationMs
        val target = positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
        exoPlayer.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun setPlaybackSpeed(speed: Float) {
        exoPlayer.setPlaybackSpeed(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun selectQuality(maxHeight: Int) {
        val builder = trackSelector.buildUponParameters()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (maxHeight <= 0) {
            builder.clearVideoSizeConstraints()
        } else {
            builder.setMaxVideoSize(Int.MAX_VALUE, maxHeight)
        }
        trackSelector.parameters = builder.build()
        _state.update { it.copy(selectedMaxHeight = maxHeight) }
    }

    fun selectAudioTrack(option: AudioTrackOption) {
        val groups = exoPlayer.currentTracks.groups
        val group = groups.getOrNull(option.groupIndex) ?: return
        val params = trackSelector.buildUponParameters()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        trackSelector.parameters = params
    }

    fun selectCaptionTrack(option: CaptionTrackOption) {
        val builder = trackSelector.buildUponParameters()
        if (option.groupIndex < 0) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        } else {
            val group = exoPlayer.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        trackSelector.parameters = builder.build()
    }

    fun undoLastSponsorSkip() {
        val targetMs = sponsorEngine.consumeUndoPositionMs() ?: return
        noticeDismissJob?.cancel()
        Log.d(TAG, "Undo sponsor skip -> ${targetMs}ms")
        _state.update { it.copy(sponsorSkipNotice = null, positionMs = targetMs) }
        exoPlayer.seekTo(targetMs)
    }

    fun dismissSponsorNotice() {
        noticeDismissJob?.cancel()
        _state.update { it.copy(sponsorSkipNotice = null) }
    }

    fun playNextNow() {
        cancelAutoplayCountdown()
        val next = _state.value.nextVideo ?: _state.value.upNext.firstOrNull() ?: return
        playVideo(
            videoId = next.videoId,
            previewTitle = next.title,
            previewChannel = next.channelName,
            previewThumb = next.thumbnailUrl,
            clickTrackingParams = next.clickTrackingParams,
        )
    }

    fun cancelAutoplayCountdown() {
        autoplayJob?.cancel()
        autoplayJob = null
        _state.update { it.copy(autoplayCountdownSec = null) }
    }

    private fun startAutoplayCountdownIfEnabled() {
        val next = _state.value.nextVideo ?: _state.value.upNext.firstOrNull() ?: return
        if (!settingsStore.settings.value.autoplayNext) return
        autoplayJob?.cancel()
        autoplayJob = scope.launch {
            for (sec in 5 downTo 1) {
                _state.update { it.copy(autoplayCountdownSec = sec) }
                delay(1_000L)
            }
            _state.update { it.copy(autoplayCountdownSec = null) }
            playVideo(
                videoId = next.videoId,
                previewTitle = next.title,
                previewChannel = next.channelName,
                previewThumb = next.thumbnailUrl,
                clickTrackingParams = next.clickTrackingParams,
            )
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val buffered = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET }
                    ?: _state.value.durationMs

                if (_state.value.videoId.isNotEmpty()) {
                    _state.update {
                        it.copy(
                            positionMs = pos,
                            bufferedPositionMs = buffered,
                            durationMs = dur,
                        )
                    }

                    // SponsorBlock auto-skip check
                    if (exoPlayer.isPlaying && settingsStore.settings.value.sponsorBlockEnabled) {
                        val notice = sponsorEngine.checkSkip(pos)
                        if (notice != null) {
                            val targetMs = if (dur > 0L) notice.segment.endMs.coerceAtMost(dur) else notice.segment.endMs
                            exoPlayer.seekTo(targetMs)
                            showSponsorNotice(notice)
                        }
                    }

                    // Periodic local save & YouTube watchtime heartbeat
                    val now = System.currentTimeMillis()
                    if (exoPlayer.isPlaying && now - lastLocalSaveAtMs >= 10_000L) {
                        lastLocalSaveAtMs = now
                        persistProgressNow(pingServer = (now - lastServerPingAtMs >= 25_000L))
                    }
                }
                delay(250L)
            }
        }
    }

    private fun showSponsorNotice(notice: SponsorSkipNotice) {
        noticeDismissJob?.cancel()
        _state.update { it.copy(sponsorSkipNotice = notice) }
        noticeDismissJob = scope.launch {
            delay(5_000L)
            _state.update { it.copy(sponsorSkipNotice = null) }
        }
    }

    fun persistProgressNow(pingServer: Boolean, forceCompleted: Boolean = false) {
        val bundle = currentBundle ?: return
        val st = _state.value
        if (st.videoId.isBlank() || st.isLive) return
        val dur = st.durationMs.coerceAtLeast(bundle.durationMs)
        val pos = if (forceCompleted && dur > 0L) dur else exoPlayer.currentPosition.coerceAtLeast(0L)
        if (pos < 2_000L && !forceCompleted) return

        lastLocalSaveAtMs = System.currentTimeMillis()
        scope.launch {
            repository.saveLocalHistory(
                videoId = bundle.videoId,
                title = st.title.ifBlank { bundle.title },
                channelName = st.channelName.ifBlank { bundle.channelName },
                channelId = bundle.channelId,
                thumbnailUrl = st.thumbnailUrl,
                durationMs = dur,
                positionMs = pos,
            )
            if (pingServer) {
                lastServerPingAtMs = System.currentTimeMillis()
                repository.reportWatchProgress(bundle.formatInfo, pos, dur)
            }
        }
    }

    fun stopAndReset() {
        persistProgressNow(pingServer = true)
        autoplayJob?.cancel()
        loadJob?.cancel()
        noticeDismissJob?.cancel()
        sponsorEngine.clear()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        currentBundle = null
    }

    fun release() {
        persistProgressNow(pingServer = true)
        exoPlayer.removeListener(playerListener)
        exoPlayer.release()
        scope.cancel()
    }

    companion object {
        private const val TAG = "EizoPlayer"
    }
}
