package app.eizo.tv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment

object EizoColors {
    val BgRoot = Color(0xFF0B0C10)
    val BgRail = Color(0xFF101218)
    val BgSurface = Color(0xFF171A22)
    val BgSurfaceHigh = Color(0xFF222735)
    val AccentRed = Color(0xFFFF1F36)
    val AccentRedSoft = Color(0x33FF1F36)
    val FocusRing = Color(0xFFF5F7FB)
    val ChipSelectedBg = Color(0xFFF5F7FB)
    val ChipSelectedFg = Color(0xFF0B0C10)
    val TextPrimary = Color(0xFFF5F7FB)
    val TextSecondary = Color(0xFFA2AABB)
    val TextMuted = Color(0xFF6B7385)
    val Divider = Color(0xFF232836)
    val OverlayScrim = Color(0xCC07080C)

    fun sponsorCategoryColor(category: String): Color = when (category) {
        SponsorSegment.CATEGORY_SPONSOR -> Color(0xFF00D400)
        SponsorSegment.CATEGORY_SELF_PROMO -> Color(0xFFFACC15)
        SponsorSegment.CATEGORY_INTERACTION -> Color(0xFFD946EF)
        SponsorSegment.CATEGORY_INTRO -> Color(0xFF22D3EE)
        SponsorSegment.CATEGORY_OUTRO -> Color(0xFF3B82F6)
        SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC -> Color(0xFFFB923C)
        SponsorSegment.CATEGORY_PREVIEW_RECAP -> Color(0xFF0EA5E9)
        SponsorSegment.CATEGORY_FILLER -> Color(0xFFA855F7)
        else -> Color(0xFF00D400)
    }
}

private val EizoDarkScheme = darkColorScheme(
    primary = EizoColors.AccentRed,
    onPrimary = Color.White,
    secondary = EizoColors.FocusRing,
    onSecondary = EizoColors.BgRoot,
    background = EizoColors.BgRoot,
    onBackground = EizoColors.TextPrimary,
    surface = EizoColors.BgSurface,
    onSurface = EizoColors.TextPrimary,
    surfaceVariant = EizoColors.BgSurfaceHigh,
    onSurfaceVariant = EizoColors.TextSecondary,
    outline = EizoColors.Divider,
)

private val EizoTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        color = EizoColors.TextPrimary,
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        color = EizoColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        color = EizoColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        color = EizoColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
        color = EizoColors.TextSecondary,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = EizoColors.TextPrimary,
    ),
)

@Composable
fun EizoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EizoDarkScheme,
        typography = EizoTypography,
        content = content,
    )
}
