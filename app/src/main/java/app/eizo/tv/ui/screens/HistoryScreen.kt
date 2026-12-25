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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eizo.tv.R
import app.eizo.tv.data.db.WatchHistoryEntity
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.ui.components.TvPillButton
import app.eizo.tv.ui.components.VideoCard
import app.eizo.tv.ui.components.formatDuration
import app.eizo.tv.ui.theme.EizoColors

@Composable
fun HistoryScreen(
    entries: List<WatchHistoryEntity>,
    onEntryClick: (WatchHistoryEntity) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 22.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    color = EizoColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (entries.isNotEmpty()) {
                    Text(
                        text = "${entries.size}",
                        color = EizoColors.TextMuted,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            if (entries.isNotEmpty()) {
                if (confirmClear) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvPillButton(
                            label = stringResource(R.string.action_cancel),
                            onClick = { confirmClear = false },
                        )
                        TvPillButton(
                            label = stringResource(R.string.action_confirm_clear),
                            accent = true,
                            onClick = {
                                confirmClear = false
                                onClearAll()
                            },
                        )
                    }
                } else {
                    TvPillButton(
                        label = stringResource(R.string.history_clear),
                        onClick = { confirmClear = true },
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.history_empty),
                    color = EizoColors.TextMuted,
                    fontSize = 18.sp,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 260.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(entries, key = { it.videoId }) { entry ->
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
                    val status = when {
                        entry.completed -> stringResource(R.string.history_watched)
                        entry.positionMs > 5_000L -> stringResource(
                            R.string.history_resume_from,
                            formatDuration(entry.positionMs),
                        )
                        else -> ""
                    }
                    val sub = if (status.isNotEmpty() && entry.channelName.isNotBlank()) {
                        "${entry.channelName} · $status"
                    } else {
                        entry.channelName.ifBlank { status }
                    }
                    VideoCard(
                        item = item,
                        progressPercent = (entry.progressFraction * 100f).toInt(),
                        subtitleOverride = sub,
                        width = 272.dp,
                        onClick = { onEntryClick(entry) },
                    )
                }
            }
        }
    }
}
