package app.eizo.tv.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import app.eizo.tv.R
import app.eizo.tv.data.model.ChapterMark
import app.eizo.tv.data.model.SponsorSegmentUi
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.data.prefs.EizoSettings
import app.eizo.tv.player.EizoPlayerController
import app.eizo.tv.player.PlayerUiState
import app.eizo.tv.ui.components.TvPillButton
import app.eizo.tv.ui.components.VideoCard
import app.eizo.tv.ui.components.formatDuration
import app.eizo.tv.ui.theme.EizoColors
import coil.compose.AsyncImage
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import kotlinx.coroutines.delay

private enum class PlayerModal {
    NONE,
    QUALITY,
    SPEED,
    CAPTIONS,
    AUDIO,
    CHAPTERS,
    INFO,
}

private val PLAYER_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

private fun seekDeltaForRepeat(repeatCount: Int): Long = when {
    repeatCount >= 12 -> 60_000L
    repeatCount >= 6 -> 30_000L
    repeatCount >= 3 -> 20_000L
    else -> 10_000L
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    controller: EizoPlayerController,
    state: PlayerUiState,
    isSignedIn: Boolean,
    progressMap: Map<String, Int>,
    overscanPadding: Dp = 0.dp,
    onSelectVideo: (VideoItem) -> Unit,
    onOpenChannel: (String, String) -> Unit,
    onToggleFollow: (String, String, String?, Boolean) -> Unit,
    onToggleLike: (Boolean) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var hudVisible by remember { mutableStateOf(true) }
    var upNextExpanded by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf(PlayerModal.NONE) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val upNextFocusRequester = remember { FocusRequester() }
    val modalFocusRequester = remember { FocusRequester() }
    val undoFocusRequester = remember { FocusRequester() }

    fun touchHud(show: Boolean = true) {
        if (show) hudVisible = true
        lastInteractionMs = System.currentTimeMillis()
    }

    LaunchedEffect(hudVisible, state.isPlaying, activeModal, upNextExpanded, lastInteractionMs) {
        if (hudVisible && state.isPlaying && activeModal == PlayerModal.NONE && !upNextExpanded) {
            delay(5_500L)
            if (System.currentTimeMillis() - lastInteractionMs >= 5_400L) {
                hudVisible = false
            }
        }
    }

    LaunchedEffect(hudVisible, activeModal) {
        if (activeModal == PlayerModal.NONE) {
            if (!hudVisible) upNextExpanded = false
            runCatching {
                if (hudVisible) playPauseFocusRequester.requestFocus()
                else rootFocusRequester.requestFocus()
            }
        }
    }

    LaunchedEffect(upNextExpanded) {
        if (upNextExpanded && hudVisible && activeModal == PlayerModal.NONE) {
            delay(60L)
            runCatching { upNextFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(activeModal) {
        if (activeModal != PlayerModal.NONE) {
            delay(60L)
            runCatching { modalFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(state.sponsorSkipNotice?.createdAtMs, activeModal, hudVisible) {
        if (state.sponsorSkipNotice != null && activeModal == PlayerModal.NONE && !hudVisible) {
            delay(60L)
            runCatching { undoFocusRequester.requestFocus() }
        } else if (state.sponsorSkipNotice == null && activeModal == PlayerModal.NONE && !hudVisible) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    fun handleBackAction() {
        when {
            activeModal != PlayerModal.NONE -> {
                activeModal = PlayerModal.NONE
                touchHud(true)
            }
            state.autoplayCountdownSec != null -> {
                controller.cancelAutoplayCountdown()
            }
            upNextExpanded -> {
                upNextExpanded = false
                touchHud(true)
                runCatching { playPauseFocusRequester.requestFocus() }
            }
            hudVisible -> {
                hudVisible = false
            }
            else -> onExit()
        }
    }

    BackHandler { handleBackAction() }

    val currentChapter = remember(state.chapters, state.positionMs) {
        state.chapters.lastOrNull { it.startMs <= state.positionMs }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val native = keyEvent.nativeKeyEvent
                val code = native.keyCode
                val repeat = native.repeatCount

                if (code == AndroidKeyEvent.KEYCODE_BACK || code == AndroidKeyEvent.KEYCODE_ESCAPE) {
                    handleBackAction()
                    return@onPreviewKeyEvent true
                }

                if (activeModal != PlayerModal.NONE) {
                    touchHud(true)
                    return@onPreviewKeyEvent false
                }

                when (code) {
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        controller.togglePlayPause()
                        touchHud(true)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                        if (!state.isPlaying) controller.togglePlayPause()
                        touchHud(true)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        if (state.isPlaying) controller.togglePlayPause()
                        touchHud(true)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_STOP -> {
                        onExit()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_NEXT,
                    AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                        controller.playNextNow()
                        touchHud(true)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                        controller.seekBy(-seekDeltaForRepeat(repeat))
                        touchHud(true)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        controller.seekBy(seekDeltaForRepeat(repeat))
                        touchHud(true)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!hudVisible) {
                            controller.seekBy(-seekDeltaForRepeat(repeat))
                            touchHud(true)
                            true
                        } else {
                            touchHud(true)
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!hudVisible) {
                            controller.seekBy(seekDeltaForRepeat(repeat))
                            touchHud(true)
                            true
                        } else {
                            touchHud(true)
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER -> {
                        if (!hudVisible && state.sponsorSkipNotice != null) {
                            controller.undoLastSponsorSkip()
                            true
                        } else if (!hudVisible) {
                            controller.togglePlayPause()
                            touchHud(true)
                            true
                        } else {
                            touchHud(true)
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        if (!hudVisible) {
                            touchHud(true)
                            true
                        } else if (upNextExpanded) {
                            upNextExpanded = false
                            touchHud(true)
                            runCatching { playPauseFocusRequester.requestFocus() }
                            true
                        } else {
                            touchHud(true)
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!hudVisible) {
                            touchHud(true)
                            true
                        } else if (!upNextExpanded && state.upNext.isNotEmpty()) {
                            upNextExpanded = true
                            touchHud(true)
                            true
                        } else {
                            touchHud(true)
                            false
                        }
                    }
                    else -> false
                }
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = controller.exoPlayer
                    useController = false
                    keepScreenOn = true
                }
            },
            update = { view ->
                if (view.player !== controller.exoPlayer) {
                    view.player = controller.exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (state.isLoading || state.isBuffering) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = EizoColors.AccentRed,
                    strokeWidth = 4.dp,
                    modifier = Modifier.size(52.dp),
                )
            }
        }

        if (state.errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xDD0B0C10)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.errorMessage,
                        color = EizoColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvPillButton(
                            label = stringResource(R.string.action_retry),
                            accent = true,
                            onClick = {
                                controller.playVideo(
                                    videoId = state.videoId,
                                    previewTitle = state.title,
                                    previewChannel = state.channelName,
                                    previewThumb = state.thumbnailUrl,
                                )
                            },
                        )
                        TvPillButton(label = stringResource(R.string.action_back), onClick = onExit)
                    }
                }
            }
        }

        // Translucent HUD
        AnimatedVisibility(
            visible = hudVisible && state.errorMessage == null && activeModal == PlayerModal.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xBF07080C),
                            0.24f to Color.Transparent,
                            (if (upNextExpanded) 0.42f else 0.72f) to Color.Transparent,
                            1.0f to Color(if (upNextExpanded) 0xF007080C else 0xDC07080C),
                        )
                    )
                    .padding(overscanPadding),
            ) {
                // Top metadata bar
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(horizontal = 36.dp, vertical = 26.dp),
                ) {
                    Text(
                        text = state.title,
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.channelName.isNotBlank()) {
                            Text(
                                text = state.channelName,
                                color = EizoColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        val meta = buildList {
                            state.viewCount?.takeIf { it.isNotBlank() }?.let { add(it) }
                            state.publishedDate?.takeIf { it.isNotBlank() }?.let { add(it) }
                            state.likeCount?.takeIf { it.isNotBlank() }?.let { add("👍 $it") }
                            state.dislikeCount?.takeIf { it.isNotBlank() }?.let { add("👎 $it") }
                        }.joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                color = EizoColors.TextSecondary,
                                fontSize = 14.sp,
                            )
                        }
                        val liveBadge = stringResource(R.string.badge_live)
                        val badge = when {
                            state.isLive -> liveBadge
                            state.activeVideoHeight >= 2160 -> "4K"
                            state.activeVideoHeight > 0 -> "${state.activeVideoHeight}p"
                            else -> null
                        }
                        if (badge != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (state.isLive) EizoColors.AccentRed else Color(0x44FFFFFF))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = badge,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (state.stats.isHdr) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x44FFFFFF))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "HDR",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // Bottom seekbar + controls + Up Next shelf
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(bottom = 22.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 36.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (state.isLive) stringResource(R.string.badge_live) else formatDuration(state.positionMs),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (currentChapter != null) {
                                    Text(
                                        text = "· ${currentChapter.title}",
                                        color = EizoColors.TextSecondary,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (!state.isLive && state.durationMs > 0L) {
                                Text(
                                    text = formatDuration(state.durationMs),
                                    color = EizoColors.TextSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        SponsorTimelineBar(
                            positionMs = state.positionMs,
                            bufferedMs = state.bufferedPositionMs,
                            durationMs = state.durationMs,
                            segments = state.sponsorSegments,
                            chapters = state.chapters,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp),
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        item {
                            PlayerControlPill(
                                icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                label = stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play),
                                accent = true,
                                onClick = {
                                    controller.togglePlayPause()
                                    touchHud(true)
                                },
                                modifier = Modifier.focusRequester(playPauseFocusRequester),
                            )
                        }
                        if (!state.isLive) {
                            item {
                                PlayerControlPill(
                                    icon = Icons.Rounded.FastRewind,
                                    label = "-10s",
                                    onClick = {
                                        controller.seekBy(-10_000L)
                                        touchHud(true)
                                    },
                                )
                            }
                            item {
                                PlayerControlPill(
                                    icon = Icons.Rounded.FastForward,
                                    label = "+10s",
                                    onClick = {
                                        controller.seekBy(10_000L)
                                        touchHud(true)
                                    },
                                )
                            }
                        }
                        if (state.nextVideo != null || state.upNext.isNotEmpty()) {
                            item {
                                PlayerControlPill(
                                    icon = Icons.Rounded.SkipNext,
                                    label = stringResource(R.string.player_next),
                                    onClick = { controller.playNextNow() },
                                )
                            }
                        }
                        if (isSignedIn) {
                            item {
                                val liked = state.likeStatus == MediaItemMetadata.LIKE_STATUS_LIKE
                                PlayerControlPill(
                                    icon = Icons.Rounded.ThumbUp,
                                    label = state.likeCount ?: stringResource(R.string.player_like),
                                    selected = liked,
                                    onClick = {
                                        onToggleLike(true)
                                        touchHud(true)
                                    },
                                )
                            }
                            item {
                                val disliked = state.likeStatus == MediaItemMetadata.LIKE_STATUS_DISLIKE
                                PlayerControlPill(
                                    icon = Icons.Rounded.ThumbDown,
                                    label = state.dislikeCount ?: stringResource(R.string.player_dislike),
                                    selected = disliked,
                                    onClick = {
                                        onToggleLike(false)
                                        touchHud(true)
                                    },
                                )
                            }
                        }
                        if (!state.channelId.isNullOrBlank()) {
                            item {
                                val followLabel = when {
                                    isSignedIn && state.isSubscribed -> stringResource(R.string.action_subscribed)
                                    isSignedIn -> stringResource(R.string.action_subscribe)
                                    state.isSubscribed -> stringResource(R.string.action_following)
                                    else -> stringResource(R.string.action_follow)
                                }
                                PlayerControlPill(
                                    icon = if (state.isSubscribed) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                    label = followLabel,
                                    selected = state.isSubscribed,
                                    onClick = {
                                        onToggleFollow(
                                            state.channelId,
                                            state.channelName,
                                            state.channelAvatarUrl,
                                            state.isSubscribed,
                                        )
                                        touchHud(true)
                                    },
                                )
                            }
                        }
                        item {
                            val qLabel = when {
                                state.selectedMaxHeight > 0 -> "${state.selectedMaxHeight}p"
                                state.activeVideoHeight > 0 -> stringResource(
                                    R.string.quality_auto_active,
                                    state.activeVideoHeight,
                                )
                                else -> stringResource(R.string.player_quality)
                            }
                            PlayerControlPill(
                                icon = Icons.Rounded.HighQuality,
                                label = qLabel,
                                onClick = { activeModal = PlayerModal.QUALITY },
                            )
                        }
                        if (!state.isLive) {
                            item {
                                val sLabel = if (state.playbackSpeed == 1.0f) "1×" else "${state.playbackSpeed}×"
                                PlayerControlPill(
                                    icon = Icons.Rounded.Speed,
                                    label = sLabel,
                                    onClick = { activeModal = PlayerModal.SPEED },
                                )
                            }
                        }
                        if (state.captionTracks.size > 1) {
                            item {
                                val activeCap = state.captionTracks.firstOrNull { it.selected && it.groupIndex >= 0 }
                                PlayerControlPill(
                                    icon = Icons.Rounded.ClosedCaption,
                                    label = activeCap?.label ?: stringResource(R.string.player_captions),
                                    onClick = { activeModal = PlayerModal.CAPTIONS },
                                )
                            }
                        }
                        if (state.audioTracks.size > 1) {
                            item {
                                PlayerControlPill(
                                    icon = Icons.Rounded.GraphicEq,
                                    label = stringResource(R.string.player_audio),
                                    onClick = { activeModal = PlayerModal.AUDIO },
                                )
                            }
                        }
                        if (state.chapters.isNotEmpty()) {
                            item {
                                PlayerControlPill(
                                    icon = Icons.AutoMirrored.Rounded.List,
                                    label = stringResource(R.string.player_chapters),
                                    onClick = { activeModal = PlayerModal.CHAPTERS },
                                )
                            }
                        }
                        item {
                            PlayerControlPill(
                                icon = Icons.Rounded.Info,
                                label = stringResource(R.string.player_info),
                                onClick = { activeModal = PlayerModal.INFO },
                            )
                        }
                        item {
                            PlayerControlPill(
                                icon = Icons.Rounded.MonitorHeart,
                                label = stringResource(R.string.player_stats),
                                selected = state.showStatsOverlay,
                                onClick = {
                                    controller.toggleStatsOverlay()
                                    touchHud(true)
                                },
                            )
                        }
                        if (!state.channelId.isNullOrBlank()) {
                            item {
                                PlayerControlPill(
                                    icon = Icons.Rounded.Tv,
                                    label = stringResource(R.string.player_channel),
                                    onClick = { onOpenChannel(state.channelId, state.channelName) },
                                )
                            }
                        }
                        if (state.upNext.isNotEmpty()) {
                            item {
                                PlayerControlPill(
                                    icon = if (upNextExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    label = stringResource(R.string.player_up_next),
                                    selected = upNextExpanded,
                                    onClick = {
                                        upNextExpanded = !upNextExpanded
                                        touchHud(true)
                                    },
                                )
                            }
                        }
                    }

                    // Collapsible Up Next shelf (hidden by default so the video stays unobstructed;
                    // press D-pad Down or the Up Next pill to expand)
                    AnimatedVisibility(visible = upNextExpanded && state.upNext.isNotEmpty()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.player_up_next),
                                color = EizoColors.TextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 36.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 36.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(state.upNext.indices.toList(), key = { idx -> state.upNext[idx].videoId }) { idx ->
                                    val upItem = state.upNext[idx]
                                    val pct = maxOf(upItem.percentWatched, progressMap[upItem.videoId] ?: 0)
                                    VideoCard(
                                        item = upItem,
                                        progressPercent = pct,
                                        width = 196.dp,
                                        onClick = {
                                            upNextExpanded = false
                                            touchHud(true)
                                            onSelectVideo(upItem)
                                        },
                                        modifier = if (idx == 0) Modifier.focusRequester(upNextFocusRequester) else Modifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stats for Nerds compact overlay (top-right, zero overlap with title or timeline)
        if (state.showStatsOverlay) {
            val st = state.stats
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 104.dp + overscanPadding, end = 36.dp + overscanPadding)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCC0A0D14))
                    .border(1.dp, EizoColors.Divider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val resLine = listOfNotNull(
                    st.resolution.takeIf { it.isNotBlank() },
                    st.frameRate.takeIf { it.isNotBlank() },
                    if (st.isHdr) "HDR" else null,
                ).joinToString(" · ")
                Text(
                    text = "ID: ${st.videoId}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                )
                if (resLine.isNotBlank()) {
                    val vDetails = buildList {
                        if (st.videoCodec.isNotBlank()) add(st.videoCodec)
                        if (st.videoBitrateKbps > 0) add("${st.videoBitrateKbps} kbps")
                    }.joinToString(", ")
                    val vText = if (vDetails.isNotBlank()) "$resLine ($vDetails)" else resLine
                    Text(
                        text = "Video: $vText",
                        color = EizoColors.TextPrimary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                if (st.audioCodec.isNotBlank()) {
                    val aText = if (st.audioBitrateKbps > 0) {
                        "${st.audioCodec} (${st.audioBitrateKbps} kbps)"
                    } else {
                        st.audioCodec
                    }
                    Text(
                        text = "Audio: $aText",
                        color = EizoColors.TextPrimary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                val bufSec = ((state.bufferedPositionMs - state.positionMs).coerceAtLeast(0L)) / 1000L
                Text(
                    text = "Buffer: ${bufSec}s · Speed: ${state.playbackSpeed}×",
                    color = EizoColors.TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        // SponsorBlock skip toast with Undo
        val notice = state.sponsorSkipNotice
        if (notice != null) {
            val catName = stringResource(EizoSettings.categoryLabelRes(notice.segment.category))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 24.dp + overscanPadding, end = 32.dp + overscanPadding)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE6141720))
                    .border(1.dp, EizoColors.sponsorCategoryColor(notice.segment.category), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(EizoColors.sponsorCategoryColor(notice.segment.category)),
                )
                Text(
                    text = stringResource(R.string.sponsor_skipped, catName),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                TvPillButton(
                    label = stringResource(R.string.action_undo),
                    onClick = { controller.undoLastSponsorSkip() },
                    modifier = Modifier.focusRequester(undoFocusRequester),
                )
            }
        }

        // Autoplay Next countdown card
        val countdown = state.autoplayCountdownSec
        val nextUp = state.nextVideo ?: state.upNext.firstOrNull()
        if (countdown != null && nextUp != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(32.dp + overscanPadding)
                    .width(340.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xEE141720))
                    .border(1.5.dp, EizoColors.Divider, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.player_next_in, countdown),
                    color = EizoColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = nextUp.thumbnailUrl,
                        contentDescription = nextUp.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(116.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nextUp.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (nextUp.channelName.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = nextUp.channelName,
                                color = EizoColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvPillButton(
                        label = stringResource(R.string.player_play_now),
                        accent = true,
                        onClick = { controller.playNextNow() },
                    )
                    TvPillButton(
                        label = stringResource(R.string.action_cancel),
                        onClick = { controller.cancelAutoplayCountdown() },
                    )
                }
            }
        }

        // Right-side modal drawer
        if (activeModal != PlayerModal.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000)),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(if (activeModal == PlayerModal.INFO) 440.dp else 360.dp)
                        .background(EizoColors.BgRail)
                        .padding(horizontal = 24.dp, vertical = 28.dp + overscanPadding),
                ) {
                    val modalTitle = when (activeModal) {
                        PlayerModal.QUALITY -> stringResource(R.string.player_modal_quality)
                        PlayerModal.SPEED -> stringResource(R.string.player_modal_speed)
                        PlayerModal.CAPTIONS -> stringResource(R.string.player_modal_captions)
                        PlayerModal.AUDIO -> stringResource(R.string.player_modal_audio)
                        PlayerModal.CHAPTERS -> stringResource(R.string.player_modal_chapters)
                        PlayerModal.INFO -> stringResource(R.string.player_modal_info)
                        PlayerModal.NONE -> ""
                    }
                    Text(
                        text = modalTitle,
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(16.dp))

                    if (activeModal == PlayerModal.INFO) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = state.title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            val metaLine = buildList {
                                if (state.channelName.isNotBlank()) add(state.channelName)
                                state.viewCount?.takeIf { it.isNotBlank() }?.let { add(it) }
                                state.publishedDate?.takeIf { it.isNotBlank() }?.let { add(it) }
                            }.joinToString(" · ")
                            if (metaLine.isNotBlank()) {
                                Text(
                                    text = metaLine,
                                    color = EizoColors.TextSecondary,
                                    fontSize = 13.5.sp,
                                )
                            }
                            Text(
                                text = state.description?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.player_no_description),
                                color = EizoColors.TextPrimary,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            when (activeModal) {
                                PlayerModal.QUALITY -> {
                                    val focusIdx = state.qualityOptions
                                        .indexOfFirst { it.height == state.selectedMaxHeight }
                                        .coerceAtLeast(0)
                                    items(state.qualityOptions.indices.toList()) { idx ->
                                        val opt = state.qualityOptions[idx]
                                        ModalChoiceRow(
                                            label = opt.label,
                                            selected = opt.height == state.selectedMaxHeight,
                                            onClick = {
                                                controller.selectQuality(opt.height)
                                                activeModal = PlayerModal.NONE
                                                touchHud(true)
                                            },
                                            modifier = if (idx == focusIdx) Modifier.focusRequester(modalFocusRequester) else Modifier,
                                        )
                                    }
                                }
                                PlayerModal.SPEED -> {
                                    val focusIdx = PLAYER_SPEEDS
                                        .indexOfFirst { kotlin.math.abs(it - state.playbackSpeed) < 0.01f }
                                        .coerceAtLeast(0)
                                    items(PLAYER_SPEEDS.indices.toList()) { idx ->
                                        val spd = PLAYER_SPEEDS[idx]
                                        val label = if (spd == 1.0f) {
                                            stringResource(R.string.speed_normal)
                                        } else {
                                            "${spd}×"
                                        }
                                        ModalChoiceRow(
                                            label = label,
                                            selected = kotlin.math.abs(spd - state.playbackSpeed) < 0.01f,
                                            onClick = {
                                                controller.setPlaybackSpeed(spd)
                                                activeModal = PlayerModal.NONE
                                                touchHud(true)
                                            },
                                            modifier = if (idx == focusIdx) Modifier.focusRequester(modalFocusRequester) else Modifier,
                                        )
                                    }
                                }
                                PlayerModal.CAPTIONS -> {
                                    val focusIdx = state.captionTracks
                                        .indexOfFirst { it.selected }
                                        .coerceAtLeast(0)
                                    items(state.captionTracks.indices.toList(), key = { state.captionTracks[it].id }) { idx ->
                                        val cap = state.captionTracks[idx]
                                        ModalChoiceRow(
                                            label = cap.label,
                                            selected = cap.selected,
                                            onClick = {
                                                controller.selectCaptionTrack(cap)
                                                activeModal = PlayerModal.NONE
                                                touchHud(true)
                                            },
                                            modifier = if (idx == focusIdx) Modifier.focusRequester(modalFocusRequester) else Modifier,
                                        )
                                    }
                                }
                                PlayerModal.AUDIO -> {
                                    val focusIdx = state.audioTracks
                                        .indexOfFirst { it.selected }
                                        .coerceAtLeast(0)
                                    items(state.audioTracks.indices.toList(), key = { state.audioTracks[it].id }) { idx ->
                                        val aud = state.audioTracks[idx]
                                        ModalChoiceRow(
                                            label = aud.label,
                                            selected = aud.selected,
                                            onClick = {
                                                controller.selectAudioTrack(aud)
                                                activeModal = PlayerModal.NONE
                                                touchHud(true)
                                            },
                                            modifier = if (idx == focusIdx) Modifier.focusRequester(modalFocusRequester) else Modifier,
                                        )
                                    }
                                }
                                PlayerModal.CHAPTERS -> {
                                    val focusIdx = state.chapters
                                        .indexOfFirst { it == currentChapter }
                                        .coerceAtLeast(0)
                                    items(state.chapters.indices.toList()) { idx ->
                                        val chapter = state.chapters[idx]
                                        ModalChoiceRow(
                                            label = "${formatDuration(chapter.startMs)}  ${chapter.title}",
                                            selected = chapter == currentChapter,
                                            onClick = {
                                                controller.seekTo(chapter.startMs)
                                                activeModal = PlayerModal.NONE
                                                touchHud(true)
                                            },
                                            modifier = if (idx == focusIdx) Modifier.focusRequester(modalFocusRequester) else Modifier,
                                        )
                                    }
                                }
                                PlayerModal.INFO, PlayerModal.NONE -> Unit
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    TvPillButton(
                        label = stringResource(R.string.action_close),
                        onClick = {
                            activeModal = PlayerModal.NONE
                            touchHud(true)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (activeModal == PlayerModal.INFO) Modifier.focusRequester(modalFocusRequester)
                                else Modifier
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SponsorTimelineBar(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    segments: List<SponsorSegmentUi>,
    chapters: List<ChapterMark>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val trackHeight = 6.dp.toPx()
        val cy = size.height / 2f
        val top = cy - trackHeight / 2f
        val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)

        drawRoundRect(
            color = Color(0x4DFFFFFF),
            topLeft = Offset(0f, top),
            size = Size(size.width, trackHeight),
            cornerRadius = radius,
        )

        if (durationMs > 0L) {
            val bufFrac = (bufferedMs.toFloat() / durationMs).coerceIn(0f, 1f)
            if (bufFrac > 0f) {
                drawRoundRect(
                    color = Color(0x77FFFFFF),
                    topLeft = Offset(0f, top),
                    size = Size(size.width * bufFrac, trackHeight),
                    cornerRadius = radius,
                )
            }

            val posFrac = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
            if (posFrac > 0f) {
                drawRoundRect(
                    color = EizoColors.AccentRed,
                    topLeft = Offset(0f, top),
                    size = Size(size.width * posFrac, trackHeight),
                    cornerRadius = radius,
                )
            }

            segments.forEach { seg ->
                val startFrac = (seg.startMs.toFloat() / durationMs).coerceIn(0f, 1f)
                val endFrac = (seg.endMs.toFloat() / durationMs).coerceIn(startFrac, 1f)
                val segWidth = ((endFrac - startFrac) * size.width).coerceAtLeast(4.dp.toPx())
                drawRect(
                    color = EizoColors.sponsorCategoryColor(seg.category),
                    topLeft = Offset(startFrac * size.width, top),
                    size = Size(segWidth, trackHeight),
                )
            }

            // Chapter boundary ticks
            chapters.forEach { ch ->
                if (ch.startMs > 0L && ch.startMs < durationMs) {
                    val x = (ch.startMs.toFloat() / durationMs).coerceIn(0f, 1f) * size.width
                    drawRect(
                        color = Color(0xEE0B0C10),
                        topLeft = Offset(x - 1.dp.toPx(), top - 1.dp.toPx()),
                        size = Size(2.dp.toPx(), trackHeight + 2.dp.toPx()),
                    )
                }
            }

            drawCircle(
                color = Color.White,
                radius = 7.dp.toPx(),
                center = Offset(size.width * posFrac, cy),
            )
        }
    }
}

@Composable
private fun PlayerControlPill(
    icon: ImageVector,
    label: String,
    accent: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(999.dp)

    val bg = when {
        isFocused -> Color.White
        accent -> EizoColors.AccentRed
        selected -> EizoColors.ChipSelectedBg
        else -> Color(0xAA1C202D)
    }
    val fg = when {
        isFocused -> EizoColors.BgRoot
        selected -> EizoColors.ChipSelectedFg
        else -> Color.White
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(
                if (isFocused) Modifier.border(2.dp, EizoColors.FocusRing, shape)
                else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(19.dp),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModalChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)

    val bg = when {
        isFocused -> Color.White
        selected -> EizoColors.BgSurfaceHigh
        else -> EizoColors.BgSurface
    }
    val fg = when {
        isFocused -> EizoColors.BgRoot
        selected -> Color.White
        else -> EizoColors.TextPrimary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 15.sp,
            fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Text(
                text = "✓",
                color = if (isFocused) EizoColors.BgRoot else EizoColors.AccentRed,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}
