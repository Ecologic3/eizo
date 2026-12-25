package app.eizo.tv.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eizo.tv.R
import app.eizo.tv.data.db.WatchHistoryEntity
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.data.model.VideoShelf
import app.eizo.tv.ui.HomeUiState
import app.eizo.tv.ui.components.SkeletonVideoRow
import app.eizo.tv.ui.components.TvPillButton
import app.eizo.tv.ui.components.VideoCard
import app.eizo.tv.ui.components.formatDuration
import app.eizo.tv.ui.theme.EizoColors

@Composable
fun HomeScreen(
    state: HomeUiState,
    continueWatching: List<WatchHistoryEntity>,
    progressMap: Map<String, Int>,
    onOpenSearch: () -> Unit,
    onRetry: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onContinueClick: (WatchHistoryEntity) -> Unit,
    onLoadMoreShelf: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 32.dp, end = 32.dp, top = 18.dp, bottom = 14.dp),
        ) {
            TopSearchBar(onClick = onOpenSearch)
        }

        when {
            state.isLoading && state.shelves.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    SkeletonVideoRow()
                    SkeletonVideoRow()
                }
            }

            state.errorMessage != null && state.shelves.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.errorMessage,
                            color = EizoColors.TextSecondary,
                            fontSize = 18.sp,
                        )
                        Spacer(Modifier.height(16.dp))
                        TvPillButton(
                            label = stringResource(R.string.action_retry),
                            accent = true,
                            onClick = onRetry,
                        )
                    }
                }
            }

            else -> {
                val listState = rememberLazyListState()
                LaunchedEffect(continueWatching.isNotEmpty()) {
                    if (continueWatching.isNotEmpty() && listState.firstVisibleItemIndex <= 1) {
                        listState.scrollToItem(0)
                    }
                }
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(26.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (continueWatching.isNotEmpty()) {
                        item(key = "continue_watching") {
                            ContinueWatchingShelf(
                                entries = continueWatching,
                                onEntryClick = onContinueClick,
                            )
                        }
                    }

                    items(state.shelves, key = { it.id }) { shelf ->
                        VideoShelfRow(
                            shelf = shelf,
                            progressMap = progressMap,
                            onVideoClick = onVideoClick,
                            onNearEnd = { onLoadMoreShelf(shelf.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingShelf(
    entries: List<WatchHistoryEntity>,
    onEntryClick: (WatchHistoryEntity) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.home_continue_watching),
            color = EizoColors.TextPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(entries, key = { "cw_${it.videoId}" }) { entry ->
                val item = VideoItem(
                    videoId = entry.videoId,
                    title = entry.title,
                    channelName = entry.channelName,
                    channelId = entry.channelId,
                    thumbnailUrl = entry.thumbnailUrl,
                    durationMs = entry.durationMs,
                    badgeText = null,
                    metadataLine = entry.channelName,
                    isLive = false,
                    isShorts = false,
                    percentWatched = (entry.progressFraction * 100f).toInt(),
                )
                val remaining = (entry.durationMs - entry.positionMs).coerceAtLeast(0L)
                val sub = if (remaining > 0L) {
                    val remText = stringResource(R.string.home_remaining_format, formatDuration(remaining))
                    "${entry.channelName} · $remText"
                } else {
                    entry.channelName
                }
                VideoCard(
                    item = item,
                    progressPercent = (entry.progressFraction * 100f).toInt(),
                    subtitleOverride = sub,
                    onClick = { onEntryClick(entry) },
                )
            }
        }
    }
}

@Composable
private fun VideoShelfRow(
    shelf: VideoShelf,
    progressMap: Map<String, Int>,
    onVideoClick: (VideoItem) -> Unit,
    onNearEnd: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Text(
                text = shelf.title,
                color = EizoColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            itemsIndexed(shelf.items, key = { idx, v -> "${shelf.id}_${v.videoId}_$idx" }) { index, item ->
                if (index >= shelf.items.size - 3 && !shelf.nextPageKey.isNullOrBlank()) {
                    LaunchedEffect(shelf.id, shelf.items.size) {
                        onNearEnd()
                    }
                }
                val mergedProgress = maxOf(item.percentWatched, progressMap[item.videoId] ?: 0)
                VideoCard(
                    item = item,
                    progressPercent = mergedProgress,
                    onClick = { onVideoClick(item) },
                )
            }
        }
    }
}

@Composable
private fun TopSearchBar(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(999.dp)
    val hint = stringResource(R.string.home_search_hint)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .width(420.dp)
            .height(42.dp)
            .clip(shape)
            .background(if (isFocused) Color.White else EizoColors.BgSurface)
            .then(
                if (isFocused) Modifier.border(2.dp, EizoColors.FocusRing, shape)
                else Modifier.border(1.dp, EizoColors.Divider, shape)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 18.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = hint,
            tint = if (isFocused) EizoColors.BgRoot else EizoColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = hint,
            color = if (isFocused) EizoColors.BgRoot else EizoColors.TextSecondary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
