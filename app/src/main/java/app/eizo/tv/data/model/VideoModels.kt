package app.eizo.tv.data.model

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo

data class VideoItem(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String?,
    val thumbnailUrl: String,
    val durationMs: Long,
    val badgeText: String?,
    val metadataLine: String,
    val isLive: Boolean,
    val isShorts: Boolean,
    val percentWatched: Int = 0,
    val clickTrackingParams: String? = null,
)

data class VideoShelf(
    val id: String,
    val title: String,
    val items: List<VideoItem>,
    val nextPageKey: String? = null,
    val reloadPageKey: String? = null,
    val rawGroup: MediaGroup? = null,
)

data class ChapterMark(
    val title: String,
    val startMs: Long,
)

data class SponsorSegmentUi(
    val startMs: Long,
    val endMs: Long,
    val category: String,
    val action: String,
) {
    val isSkipAction: Boolean
        get() = action.equals("skip", ignoreCase = true) || action.isBlank()
}

data class DislikeStats(
    val likeCount: String?,
    val dislikeCount: String?,
)

data class AccountInfo(
    val id: Int,
    val name: String,
    val email: String?,
    val avatarUrl: String?,
    val isSelected: Boolean,
)

data class PlayerStats(
    val videoId: String = "",
    val resolution: String = "",
    val frameRate: String = "",
    val videoCodec: String = "",
    val audioCodec: String = "",
    val videoBitrateKbps: Int = 0,
    val audioBitrateKbps: Int = 0,
    val isHdr: Boolean = false,
)

data class VideoPlaybackBundle(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String?,
    val channelAvatarUrl: String?,
    val viewCount: String?,
    val likeCount: String?,
    val dislikeCount: String?,
    val likeStatus: Int,
    val isSubscribed: Boolean,
    val publishedDate: String?,
    val description: String?,
    val durationMs: Long,
    val isLive: Boolean,
    val formatInfo: MediaItemFormatInfo,
    val upNext: List<VideoItem>,
    val nextVideo: VideoItem?,
    val chapters: List<ChapterMark>,
)

data class QualityOption(
    val height: Int, // 0 = Auto
    val label: String,
)

data class AudioTrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean,
)

data class CaptionTrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int, // -1 = Off
    val trackIndex: Int,
    val selected: Boolean,
)
