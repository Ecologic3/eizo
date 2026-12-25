package app.eizo.tv.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eizo.tv.R
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.ui.theme.EizoColors
import coil.compose.AsyncImage
import java.util.Locale

@Composable
fun VideoCard(
    item: VideoItem,
    progressPercent: Int = item.percentWatched,
    subtitleOverride: String? = null,
    width: Dp = 272.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.055f else 1f,
        animationSpec = tween(durationMillis = 130),
        label = "cardScale",
    )

    Column(
        modifier = modifier
            .width(width)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
    ) {
        val thumbShape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(thumbShape)
                .background(EizoColors.BgSurface)
                .then(
                    if (isFocused) {
                        Modifier.border(
                            BorderStroke(2.5.dp, EizoColors.FocusRing),
                            thumbShape,
                        )
                    } else {
                        Modifier
                    }
                ),
        ) {
            AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )

            // Duration or Live badge
            val liveLabel = stringResource(R.string.badge_live)
            val badge = when {
                item.isLive -> liveLabel
                !item.badgeText.isNullOrBlank() -> item.badgeText
                item.durationMs > 0L -> formatDuration(item.durationMs)
                else -> null
            }
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = if (progressPercent > 0) 9.dp else 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (item.isLive) EizoColors.AccentRed else Color(0xCC0B0C10))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badge,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            // Red watched progress bar along bottom edge
            val pct = progressPercent.coerceIn(0, 100)
            if (pct > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .background(Color(0x66FFFFFF)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(pct / 100f)
                            .height(3.5.dp)
                            .background(EizoColors.AccentRed),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = item.title,
            color = if (isFocused) Color.White else EizoColors.TextPrimary,
            fontSize = 14.5.sp,
            lineHeight = 19.sp,
            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(3.dp))

        val subText = subtitleOverride ?: buildSubtitleLine(item)
        if (subText.isNotBlank()) {
            Text(
                text = subText,
                color = if (isFocused) EizoColors.TextPrimary.copy(alpha = 0.85f) else EizoColors.TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SkeletonVideoRow(modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(vertical = 8.dp)) {
        Box(
            modifier = Modifier
                .width(160.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(EizoColors.BgSurface),
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(4) {
                Column(modifier = Modifier.width(272.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(EizoColors.BgSurface),
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(EizoColors.BgSurface),
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(EizoColors.BgSurface),
                    )
                }
            }
        }
    }
}

@Composable
fun TvPillButton(
    label: String,
    selected: Boolean = false,
    accent: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(999.dp)

    val bg = when {
        accent && isFocused -> Color.White
        accent -> EizoColors.AccentRed
        selected && isFocused -> Color.White
        selected -> EizoColors.ChipSelectedBg
        isFocused -> EizoColors.BgSurfaceHigh
        else -> EizoColors.BgSurface
    }
    val fg = when {
        accent && isFocused -> EizoColors.BgRoot
        accent -> Color.White
        selected -> EizoColors.ChipSelectedFg
        isFocused -> Color.White
        else -> EizoColors.TextPrimary
    }

    Box(
        contentAlignment = Alignment.Center,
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
            .padding(horizontal = 18.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

private fun buildSubtitleLine(item: VideoItem): String {
    val meta = item.metadataLine.trim()
    val channel = item.channelName.substringBefore(" • @").trim()
    return when {
        meta.isNotBlank() -> meta
        else -> channel
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
