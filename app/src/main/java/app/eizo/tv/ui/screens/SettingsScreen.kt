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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.eizo.tv.BuildConfig
import app.eizo.tv.R
import app.eizo.tv.data.prefs.EizoSettings
import app.eizo.tv.data.prefs.VideoCodecPreference
import app.eizo.tv.ui.AccountUiState
import app.eizo.tv.ui.UpdateUiState
import app.eizo.tv.ui.components.TvPillButton
import app.eizo.tv.ui.theme.EizoColors
import app.eizo.tv.util.LocaleHelper

private val QUALITY_STEPS = listOf(0, 2160, 1440, 1080, 720, 480)
private val SPEED_STEPS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
private val OVERSCAN_STEPS = listOf(0, 16, 24, 32)

@Composable
fun SettingsScreen(
    settings: EizoSettings,
    accountState: AccountUiState,
    updateState: UpdateUiState,
    onStartSignIn: () -> Unit,
    onCancelSignIn: () -> Unit,
    onSelectAccount: (Int) -> Unit,
    onSignOut: () -> Unit,
    onSetUiLanguage: (String) -> Unit,
    onSetContentLanguage: (String) -> Unit,
    onSetContentCountry: (String) -> Unit,
    onToggleHideShorts: (Boolean) -> Unit,
    onToggleSponsorBlock: (Boolean) -> Unit,
    onToggleSponsorCategory: (String) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onSetMaxHeight: (Int) -> Unit,
    onSetDefaultSpeed: (Float) -> Unit,
    onToggleCaptions: (Boolean) -> Unit,
    onSetVideoCodec: (VideoCodecPreference) -> Unit,
    onToggleHdr: (Boolean) -> Unit,
    onToggleReturnDislike: (Boolean) -> Unit,
    onSetOverscanPadding: (Int) -> Unit,
    onClearHistory: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onResetAlgorithm: () -> Unit,
    onToggleAutoUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val systemDefaultLabel = stringResource(R.string.system_default)

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 36.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                color = EizoColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))
        }

        // Account
        item { SectionHeading(stringResource(R.string.settings_section_account)) }

        if (accountState.isSigningIn) {
            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(EizoColors.BgSurfaceHigh)
                        .border(1.dp, EizoColors.Divider, RoundedCornerShape(14.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_account_code_title),
                        color = EizoColors.TextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = accountState.signInCode ?: "...",
                        color = Color.White,
                        fontSize = 34.sp,
                        letterSpacing = 4.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_account_waiting),
                            color = EizoColors.TextMuted,
                            fontSize = 14.sp,
                        )
                        TvPillButton(
                            label = stringResource(R.string.action_cancel),
                            onClick = onCancelSignIn,
                        )
                    }
                }
            }
        } else {
            item {
                val activeLabel = accountState.selectedAccount?.let { acc ->
                    if (!acc.email.isNullOrBlank()) "${acc.name} (${acc.email})" else acc.name
                } ?: stringResource(R.string.settings_account_signed_out)

                SettingValueRow(
                    label = activeLabel,
                    value = stringResource(R.string.settings_account_sign_in),
                    onClick = onStartSignIn,
                )
            }
            if (accountState.accounts.size > 1) {
                items(accountState.accounts, key = { "acc_${it.id}" }) { acc ->
                    SettingValueRow(
                        label = acc.name,
                        value = if (acc.isSelected) stringResource(R.string.state_on)
                        else stringResource(R.string.settings_account_switch),
                        onClick = { onSelectAccount(acc.id) },
                    )
                }
            }
            if (accountState.isSignedIn) {
                item {
                    SettingValueRow(
                        label = stringResource(R.string.settings_account_sign_out),
                        value = stringResource(R.string.settings_account_signed_out),
                        onClick = onSignOut,
                    )
                }
            }
        }

        // Language & Region
        item {
            Spacer(Modifier.height(12.dp))
            SectionHeading(stringResource(R.string.settings_section_language))
        }

        item {
            val currentLabel = LocaleHelper.UI_LANGUAGES
                .firstOrNull { it.code == settings.uiLanguage }
                ?.label?.ifBlank { systemDefaultLabel } ?: systemDefaultLabel
            SettingValueRow(
                label = stringResource(R.string.settings_ui_language),
                value = currentLabel,
                onClick = {
                    val idx = LocaleHelper.UI_LANGUAGES.indexOfFirst { it.code == settings.uiLanguage }
                    val next = LocaleHelper.UI_LANGUAGES[(idx + 1) % LocaleHelper.UI_LANGUAGES.size]
                    onSetUiLanguage(next.code)
                },
            )
        }
        item {
            val currentLabel = LocaleHelper.CONTENT_LANGUAGES
                .firstOrNull { it.code == settings.contentLanguage }
                ?.label?.ifBlank { systemDefaultLabel } ?: systemDefaultLabel
            SettingValueRow(
                label = stringResource(R.string.settings_content_language),
                value = currentLabel,
                onClick = {
                    val idx = LocaleHelper.CONTENT_LANGUAGES.indexOfFirst { it.code == settings.contentLanguage }
                    val next = LocaleHelper.CONTENT_LANGUAGES[(idx + 1) % LocaleHelper.CONTENT_LANGUAGES.size]
                    onSetContentLanguage(next.code)
                },
            )
        }
        item {
            val currentLabel = LocaleHelper.CONTENT_COUNTRIES
                .firstOrNull { it.code == settings.contentCountry }
                ?.label?.ifBlank { systemDefaultLabel } ?: systemDefaultLabel
            SettingValueRow(
                label = stringResource(R.string.settings_content_country),
                value = currentLabel,
                onClick = {
                    val idx = LocaleHelper.CONTENT_COUNTRIES.indexOfFirst { it.code == settings.contentCountry }
                    val next = LocaleHelper.CONTENT_COUNTRIES[(idx + 1) % LocaleHelper.CONTENT_COUNTRIES.size]
                    onSetContentCountry(next.code)
                },
            )
        }

        // Playback & Display
        item {
            Spacer(Modifier.height(12.dp))
            SectionHeading(stringResource(R.string.settings_section_playback))
        }

        item {
            SettingToggleRow(
                label = stringResource(R.string.settings_hide_shorts),
                checked = settings.hideShorts,
                onClick = { onToggleHideShorts(!settings.hideShorts) },
            )
        }
        item {
            SettingToggleRow(
                label = stringResource(R.string.settings_autoplay),
                checked = settings.autoplayNext,
                onClick = { onToggleAutoplay(!settings.autoplayNext) },
            )
        }
        item {
            val qualityText = when (settings.preferredMaxHeight) {
                0 -> stringResource(R.string.quality_auto)
                2160 -> "2160p 4K"
                else -> "${settings.preferredMaxHeight}p"
            }
            SettingValueRow(
                label = stringResource(R.string.settings_default_quality),
                value = qualityText,
                onClick = {
                    val idx = QUALITY_STEPS.indexOf(settings.preferredMaxHeight)
                    val next = QUALITY_STEPS[(idx + 1) % QUALITY_STEPS.size]
                    onSetMaxHeight(next)
                },
            )
        }
        item {
            val speedText = if (settings.defaultPlaybackSpeed == 1.0f) "1×" else "${settings.defaultPlaybackSpeed}×"
            SettingValueRow(
                label = stringResource(R.string.settings_default_speed),
                value = speedText,
                onClick = {
                    val idx = SPEED_STEPS.indexOfFirst { kotlin.math.abs(it - settings.defaultPlaybackSpeed) < 0.01f }
                    val next = SPEED_STEPS[(idx + 1) % SPEED_STEPS.size]
                    onSetDefaultSpeed(next)
                },
            )
        }
        item {
            SettingToggleRow(
                label = stringResource(R.string.settings_captions),
                checked = settings.captionsPreferred,
                onClick = { onToggleCaptions(!settings.captionsPreferred) },
            )
        }
        item {
            SettingValueRow(
                label = stringResource(R.string.settings_codec),
                value = stringResource(settings.videoCodecPreference.labelRes()),
                onClick = {
                    val entries = VideoCodecPreference.entries
                    val idx = entries.indexOf(settings.videoCodecPreference)
                    onSetVideoCodec(entries[(idx + 1) % entries.size])
                },
            )
        }
        item {
            SettingToggleRow(
                label = stringResource(R.string.settings_hdr),
                checked = settings.hdrEnabled,
                onClick = { onToggleHdr(!settings.hdrEnabled) },
            )
        }
        item {
            SettingToggleRow(
                label = stringResource(R.string.settings_ryd),
                checked = settings.returnDislikeEnabled,
                onClick = { onToggleReturnDislike(!settings.returnDislikeEnabled) },
            )
        }
        item {
            val marginLabel = if (settings.overscanPaddingDp <= 0) {
                stringResource(R.string.settings_overscan_none)
            } else {
                stringResource(R.string.settings_overscan_dp, settings.overscanPaddingDp)
            }
            SettingValueRow(
                label = stringResource(R.string.settings_overscan),
                value = marginLabel,
                onClick = {
                    val idx = OVERSCAN_STEPS.indexOf(settings.overscanPaddingDp)
                    val next = OVERSCAN_STEPS[(idx + 1) % OVERSCAN_STEPS.size]
                    onSetOverscanPadding(next)
                },
            )
        }

        // SponsorBlock
        item {
            Spacer(Modifier.height(12.dp))
            SectionHeading(stringResource(R.string.settings_section_sponsorblock))
        }

        item {
            SettingToggleRow(
                label = stringResource(R.string.settings_sponsor_enable),
                checked = settings.sponsorBlockEnabled,
                onClick = { onToggleSponsorBlock(!settings.sponsorBlockEnabled) },
            )
        }

        if (settings.sponsorBlockEnabled) {
            items(EizoSettings.ALL_SPONSOR_CATEGORIES) { category ->
                SettingToggleRow(
                    label = stringResource(EizoSettings.categoryLabelRes(category)),
                    checked = category in settings.sponsorCategories,
                    dotColor = EizoColors.sponsorCategoryColor(category),
                    onClick = { onToggleSponsorCategory(category) },
                )
            }
        }

        // History & Privacy
        item {
            Spacer(Modifier.height(12.dp))
            SectionHeading(stringResource(R.string.settings_section_history))
        }

        item {
            SettingValueRow(
                label = stringResource(R.string.settings_clear_watch_history),
                value = stringResource(R.string.action_clear),
                onClick = onClearHistory,
            )
        }
        item {
            SettingValueRow(
                label = stringResource(R.string.settings_clear_search_history),
                value = stringResource(R.string.action_clear),
                onClick = onClearSearchHistory,
            )
        }
        item {
            SettingValueRow(
                label = stringResource(R.string.settings_reset_recommendations),
                value = stringResource(R.string.action_reset),
                onClick = onResetAlgorithm,
            )
        }

        // Updates
        item {
            Spacer(Modifier.height(12.dp))
            SectionHeading(stringResource(R.string.settings_section_updates))
        }

        item {
            SettingToggleRow(
                label = stringResource(R.string.settings_auto_check_updates),
                checked = settings.autoCheckUpdates,
                onClick = { onToggleAutoUpdates(!settings.autoCheckUpdates) },
            )
        }
        item {
            val update = updateState.availableUpdate
            val progress = updateState.downloadProgress
            when {
                progress != null -> {
                    SettingValueRow(
                        label = stringResource(R.string.update_available, update?.versionName.orEmpty()),
                        value = stringResource(R.string.update_downloading, progress),
                        onClick = {},
                    )
                }
                update != null -> {
                    SettingValueRow(
                        label = stringResource(R.string.update_available, update.versionName),
                        value = stringResource(R.string.update_install),
                        onClick = onDownloadUpdate,
                    )
                }
                else -> {
                    val statusValue = when {
                        updateState.isChecking -> stringResource(R.string.update_checking)
                        updateState.errorMessage != null -> stringResource(R.string.update_failed)
                        updateState.isUpToDate -> stringResource(R.string.update_up_to_date)
                        else -> "v${BuildConfig.VERSION_NAME}"
                    }
                    SettingValueRow(
                        label = stringResource(R.string.settings_check_updates),
                        value = statusValue,
                        onClick = onCheckForUpdates,
                    )
                }
            }
        }
        item {
            SettingValueRow(
                label = stringResource(R.string.settings_version),
                value = "v${BuildConfig.VERSION_NAME}",
                onClick = {},
            )
        }

        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        color = EizoColors.TextSecondary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    dotColor: Color? = null,
    onClick: () -> Unit,
) {
    SettingRowShell(onClick = onClick) { isFocused ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Text(
                text = label,
                color = if (isFocused) Color.White else EizoColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (checked) EizoColors.AccentRed else EizoColors.BgSurfaceHigh)
                .padding(horizontal = 14.dp, vertical = 5.dp),
        ) {
            Text(
                text = if (checked) stringResource(R.string.state_on) else stringResource(R.string.state_off),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SettingValueRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    SettingRowShell(onClick = onClick) { isFocused ->
        Text(
            text = label,
            color = if (isFocused) Color.White else EizoColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = value,
            color = if (isFocused) Color.White else EizoColors.TextSecondary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SettingRowShell(
    onClick: () -> Unit,
    content: @Composable (Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(if (isFocused) EizoColors.BgSurfaceHigh else EizoColors.BgSurface)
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
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        content(isFocused)
    }
}
