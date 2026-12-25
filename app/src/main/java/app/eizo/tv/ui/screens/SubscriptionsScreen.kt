package app.eizo.tv.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eizo.tv.R
import app.eizo.tv.data.db.FollowedChannelEntity
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.ui.SubscriptionsUiState
import app.eizo.tv.ui.components.SkeletonVideoRow
import app.eizo.tv.ui.components.TvPillButton
import app.eizo.tv.ui.components.VideoCard
import app.eizo.tv.ui.theme.EizoColors

@Composable
fun SubscriptionsScreen(
    state: SubscriptionsUiState,
    followedChannels: List<FollowedChannelEntity>,
    progressMap: Map<String, Int>,
    onRetry: () -> Unit,
    onOpenChannel: (String, String) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onLoadMoreShelf: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = 22.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
        ) {
            Text(
                text = stringResource(R.string.subs_title),
                color = EizoColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            TvPillButton(
                label = stringResource(R.string.action_refresh),
                onClick = onRetry,
            )
        }

        if (followedChannels.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.subs_followed_channels),
                color = EizoColors.TextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(followedChannels, key = { it.channelId }) { ch ->
                    TvPillButton(
                        label = ch.channelName,
                        onClick = { onOpenChannel(ch.channelId, ch.channelName) },
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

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
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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

            state.shelves.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.subs_empty),
                        color = EizoColors.TextMuted,
                        fontSize = 18.sp,
                    )
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 44.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.shelves, key = { it.id }) { shelf ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = shelf.title,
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
                                itemsIndexed(
                                    shelf.items,
                                    key = { idx, v -> "${shelf.id}_${v.videoId}_$idx" },
                                ) { index, item ->
                                    if (index >= shelf.items.size - 3 && !shelf.nextPageKey.isNullOrBlank()) {
                                        LaunchedEffect(shelf.id, shelf.items.size) {
                                            onLoadMoreShelf(shelf.id)
                                        }
                                    }
                                    val pct = maxOf(item.percentWatched, progressMap[item.videoId] ?: 0)
                                    VideoCard(
                                        item = item,
                                        progressPercent = pct,
                                        onClick = { onVideoClick(item) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
