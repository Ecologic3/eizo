package app.eizo.tv.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eizo.tv.R
import app.eizo.tv.ui.screens.ChannelScreen
import app.eizo.tv.ui.screens.HistoryScreen
import app.eizo.tv.ui.screens.HomeScreen
import app.eizo.tv.ui.screens.PlayerScreen
import app.eizo.tv.ui.screens.SearchScreen
import app.eizo.tv.ui.screens.SettingsScreen
import app.eizo.tv.ui.screens.SubscriptionsScreen
import app.eizo.tv.ui.theme.EizoColors

@Composable
fun EizoRoot(
    viewModel: EizoViewModel,
    onRecreateActivity: () -> Unit,
) {
    val context = LocalContext.current
    val selectedTab by viewModel.selectedTab.collectAsState()
    val overlayRoute by viewModel.overlayRoute.collectAsState()
    val homeState by viewModel.homeState.collectAsState()
    val subsState by viewModel.subsState.collectAsState()
    val searchState by viewModel.searchState.collectAsState()
    val channelState by viewModel.channelState.collectAsState()
    val accountState by viewModel.accountState.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val historyItems by viewModel.historyItems.collectAsState()
    val continueWatching by viewModel.continueWatching.collectAsState()
    val progressMap by viewModel.progressMap.collectAsState()
    val searchHistory by viewModel.searchHistory.collectAsState()
    val followedChannels by viewModel.followedChannels.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    var railExpanded by remember { mutableStateOf(false) }
    val railWidth by animateDpAsState(
        targetValue = if (railExpanded) 224.dp else 76.dp,
        animationSpec = tween(durationMillis = 160),
        label = "railWidth",
    )

    val safePad = settings.overscanPaddingDp.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EizoColors.BgRoot),
    ) {
        when (overlayRoute) {
            OverlayRoute.Player -> {
                PlayerScreen(
                    controller = viewModel.playerController,
                    state = playerState,
                    isSignedIn = accountState.isSignedIn,
                    progressMap = progressMap,
                    overscanPadding = safePad,
                    onSelectVideo = { viewModel.openVideo(it) },
                    onOpenChannel = { id, name -> viewModel.openChannel(id, name) },
                    onToggleFollow = { id, name, avatar, subscribed ->
                        viewModel.toggleFollowChannel(id, name, avatar, subscribed)
                    },
                    onToggleLike = { wantLike -> viewModel.toggleVideoLike(wantLike) },
                    onExit = { viewModel.closePlayer() },
                )
            }

            is OverlayRoute.Channel -> {
                ChannelScreen(
                    state = channelState,
                    isSignedIn = accountState.isSignedIn,
                    progressMap = progressMap,
                    onToggleFollow = {
                        viewModel.toggleFollowChannel(
                            channelId = channelState.channelId,
                            channelName = channelState.channelName,
                            currentState = channelState.isFollowing,
                        )
                    },
                    onVideoClick = { viewModel.openVideo(it) },
                    onBack = { viewModel.closeChannel() },
                    modifier = Modifier.padding(safePad),
                )
            }

            OverlayRoute.None -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(safePad),
                ) {
                    Column(
                        horizontalAlignment = if (railExpanded) Alignment.Start else Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(railWidth)
                            .fillMaxHeight()
                            .background(EizoColors.BgRail)
                            .onFocusChanged { focusState ->
                                railExpanded = focusState.hasFocus
                            }
                            .padding(vertical = 22.dp, horizontal = 12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(EizoColors.AccentRed),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.app_name),
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            if (railExpanded) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }

                        Spacer(Modifier.height(28.dp))

                        NavTab.entries.forEach { tab ->
                            RailNavItem(
                                icon = tab.icon(),
                                label = stringResource(tab.labelRes),
                                selected = tab == selectedTab,
                                expanded = railExpanded,
                                showBadgeDot = tab == NavTab.SETTINGS && updateState.availableUpdate != null,
                                onClick = { viewModel.selectTab(tab) },
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        when (selectedTab) {
                            NavTab.HOME -> HomeScreen(
                                state = homeState,
                                continueWatching = continueWatching,
                                progressMap = progressMap,
                                onOpenSearch = { viewModel.selectTab(NavTab.SEARCH) },
                                onRetry = { viewModel.loadHome() },
                                onVideoClick = { viewModel.openVideo(it) },
                                onContinueClick = { viewModel.openHistoryEntry(it) },
                                onLoadMoreShelf = { viewModel.loadMoreForShelf(it) },
                            )

                            NavTab.SUBSCRIPTIONS -> SubscriptionsScreen(
                                state = subsState,
                                followedChannels = followedChannels,
                                progressMap = progressMap,
                                onRetry = { viewModel.loadSubscriptions() },
                                onOpenChannel = { id, name -> viewModel.openChannel(id, name) },
                                onVideoClick = { viewModel.openVideo(it) },
                                onLoadMoreShelf = { viewModel.loadMoreForSubsShelf(it) },
                            )

                            NavTab.SEARCH -> SearchScreen(
                                state = searchState,
                                searchHistory = searchHistory,
                                progressMap = progressMap,
                                onQueryChange = { viewModel.updateSearchQuery(it) },
                                onClearInput = { viewModel.clearSearchInput() },
                                onSubmit = { viewModel.submitSearch(it) },
                                onVideoClick = { viewModel.openVideo(it) },
                                onClearSearchHistory = { viewModel.clearSearchHistory() },
                            )

                            NavTab.HISTORY -> HistoryScreen(
                                entries = historyItems,
                                onEntryClick = { viewModel.openHistoryEntry(it) },
                                onClearAll = { viewModel.clearWatchHistory() },
                            )

                            NavTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                accountState = accountState,
                                updateState = updateState,
                                onStartSignIn = { viewModel.startSignIn() },
                                onCancelSignIn = { viewModel.cancelSignIn() },
                                onSelectAccount = { viewModel.selectAccount(it) },
                                onSignOut = { viewModel.signOut() },
                                onSetUiLanguage = { viewModel.setUiLanguage(it, onRecreateActivity) },
                                onSetContentLanguage = { viewModel.setContentLanguage(it) },
                                onSetContentCountry = { viewModel.setContentCountry(it) },
                                onToggleHideShorts = { viewModel.setHideShorts(it) },
                                onToggleSponsorBlock = { viewModel.settingsStore.setSponsorBlockEnabled(it) },
                                onToggleSponsorCategory = { viewModel.settingsStore.toggleSponsorCategory(it) },
                                onToggleAutoplay = { viewModel.settingsStore.setAutoplayNext(it) },
                                onSetMaxHeight = { viewModel.settingsStore.setPreferredMaxHeight(it) },
                                onSetDefaultSpeed = { viewModel.settingsStore.setDefaultPlaybackSpeed(it) },
                                onToggleCaptions = { viewModel.settingsStore.setCaptionsPreferred(it) },
                                onSetVideoCodec = { viewModel.setVideoCodecPreference(it) },
                                onToggleHdr = { viewModel.settingsStore.setHdrEnabled(it) },
                                onToggleReturnDislike = { viewModel.settingsStore.setReturnDislikeEnabled(it) },
                                onSetOverscanPadding = { viewModel.settingsStore.setOverscanPaddingDp(it) },
                                onClearHistory = { viewModel.clearWatchHistory() },
                                onClearSearchHistory = { viewModel.clearSearchHistory() },
                                onResetAlgorithm = { viewModel.resetAlgorithm() },
                                onToggleAutoUpdates = { viewModel.settingsStore.setAutoCheckUpdates(it) },
                                onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                                onDownloadUpdate = { viewModel.downloadAndInstallUpdate(context) },
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = statusBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp + safePad),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xEE1A1E2A))
                    .border(1.dp, EizoColors.Divider, RoundedCornerShape(999.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text = statusBanner.orEmpty(),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun RailNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    expanded: Boolean,
    showBadgeDot: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    val bg = when {
        isFocused -> Color.White
        selected -> EizoColors.BgSurfaceHigh
        else -> Color.Transparent
    }
    val fg = when {
        isFocused -> EizoColors.BgRoot
        selected -> Color.White
        else -> EizoColors.TextSecondary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = if (expanded) 14.dp else 0.dp),
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(23.dp),
            )
            if (showBadgeDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(EizoColors.AccentRed),
                )
            }
        }
        if (expanded) {
            Spacer(Modifier.width(14.dp))
            Text(
                text = label,
                color = fg,
                fontSize = 15.sp,
                fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

private fun NavTab.icon(): ImageVector = when (this) {
    NavTab.SEARCH -> Icons.Rounded.Search
    NavTab.HOME -> Icons.Rounded.Home
    NavTab.SUBSCRIPTIONS -> Icons.Rounded.Subscriptions
    NavTab.HISTORY -> Icons.Rounded.History
    NavTab.SETTINGS -> Icons.Rounded.Settings
}
