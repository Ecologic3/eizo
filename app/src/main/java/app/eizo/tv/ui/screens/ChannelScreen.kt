package app.eizo.tv.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eizo.tv.R
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.ui.ChannelUiState
import app.eizo.tv.ui.components.SkeletonVideoRow
import app.eizo.tv.ui.components.TvPillButton
import app.eizo.tv.ui.components.VideoCard
import app.eizo.tv.ui.theme.EizoColors

@Composable
fun ChannelScreen(
    state: ChannelUiState,
    isSignedIn: Boolean,
    progressMap: Map<String, Int>,
    onToggleFollow: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown &&
                    (ev.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_BACK ||
                        ev.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_ESCAPE)
                ) {
                    onBack()
                    true
                } else {
                    false
                }
            }
            .padding(vertical = 22.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TvPillButton(label = "← ${stringResource(R.string.action_back)}", onClick = onBack)
                Text(
                    text = state.channelName.ifBlank { stringResource(R.string.channel_default_title) },
                    color = EizoColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (state.channelId.isNotBlank()) {
                val followLabel = when {
                    isSignedIn && state.isFollowing -> stringResource(R.string.action_subscribed)
                    isSignedIn -> stringResource(R.string.action_subscribe)
                    state.isFollowing -> stringResource(R.string.action_following)
                    else -> stringResource(R.string.action_follow)
                }
                TvPillButton(
                    label = followLabel,
                    accent = !state.isFollowing,
                    selected = state.isFollowing,
                    onClick = onToggleFollow,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        when {
            state.isLoading -> {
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
                    Text(
                        text = state.errorMessage,
                        color = EizoColors.TextSecondary,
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
                                items(shelf.items, key = { "${shelf.id}_${it.videoId}" }) { item ->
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
                }
            }
        }
    }
}
