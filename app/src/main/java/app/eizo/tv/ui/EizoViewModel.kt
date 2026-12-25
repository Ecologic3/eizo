package app.eizo.tv.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.eizo.tv.BuildConfig
import app.eizo.tv.EizoApp
import app.eizo.tv.R
import app.eizo.tv.data.db.FollowedChannelEntity
import app.eizo.tv.data.db.WatchHistoryEntity
import app.eizo.tv.data.model.AccountInfo
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.data.model.VideoShelf
import app.eizo.tv.data.prefs.EizoSettings
import app.eizo.tv.data.prefs.VideoCodecPreference
import app.eizo.tv.player.EizoPlayerController
import app.eizo.tv.player.PlayerUiState
import app.eizo.tv.update.ReleaseUpdate
import app.eizo.tv.update.UpdateCheckResult
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import io.reactivex.disposables.Disposable
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class NavTab(@param:StringRes val labelRes: Int) {
    SEARCH(R.string.nav_search),
    HOME(R.string.nav_home),
    SUBSCRIPTIONS(R.string.nav_subscriptions),
    HISTORY(R.string.nav_history),
    SETTINGS(R.string.nav_settings),
}

sealed interface OverlayRoute {
    data object None : OverlayRoute
    data object Player : OverlayRoute
    data class Channel(val channelId: String, val channelName: String) : OverlayRoute
}

data class HomeUiState(
    val shelves: List<VideoShelf> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

data class SubscriptionsUiState(
    val shelves: List<VideoShelf> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class SearchUiState(
    val query: String = "",
    val suggestions: List<String> = emptyList(),
    val results: List<VideoItem> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null,
)

data class ChannelUiState(
    val channelId: String = "",
    val channelName: String = "",
    val isFollowing: Boolean = false,
    val shelves: List<VideoShelf> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class AccountUiState(
    val isSignedIn: Boolean = false,
    val selectedAccount: AccountInfo? = null,
    val accounts: List<AccountInfo> = emptyList(),
    val signInCode: String? = null,
    val isSigningIn: Boolean = false,
    val signInError: String? = null,
)

data class UpdateUiState(
    val isChecking: Boolean = false,
    val availableUpdate: ReleaseUpdate? = null,
    val isUpToDate: Boolean = false,
    val downloadProgress: Int? = null,
    val errorMessage: String? = null,
)

class EizoViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as EizoApp
    val repository = app.repository
    val settingsStore = app.settingsStore
    val playerController = EizoPlayerController(application, repository, settingsStore)

    val settings: StateFlow<EizoSettings> = settingsStore.settings
    val playerState: StateFlow<PlayerUiState> = playerController.state

    val historyItems: StateFlow<List<WatchHistoryEntity>> = repository.observeHistory(120)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val continueWatching: StateFlow<List<WatchHistoryEntity>> = repository.observeContinueWatching(16)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val progressMap: StateFlow<Map<String, Int>> = repository.observeProgressMap()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val searchHistory: StateFlow<List<String>> = repository.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val followedChannels: StateFlow<List<FollowedChannelEntity>> = repository.observeFollowedChannels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedTab = MutableStateFlow(NavTab.HOME)
    val selectedTab: StateFlow<NavTab> = _selectedTab.asStateFlow()

    private val _overlayRoute = MutableStateFlow<OverlayRoute>(OverlayRoute.None)
    val overlayRoute: StateFlow<OverlayRoute> = _overlayRoute.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _subsState = MutableStateFlow(SubscriptionsUiState())
    val subsState: StateFlow<SubscriptionsUiState> = _subsState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _channelState = MutableStateFlow(ChannelUiState())
    val channelState: StateFlow<ChannelUiState> = _channelState.asStateFlow()

    private val _accountState = MutableStateFlow(AccountUiState())
    val accountState: StateFlow<AccountUiState> = _accountState.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val loadingShelfIds = HashSet<String>()
    private var homeLoadJob: Job? = null
    private var subsLoadJob: Job? = null
    private var suggestJob: Job? = null
    private var searchJob: Job? = null
    private var channelJob: Job? = null
    private var signInDisposable: Disposable? = null

    init {
        refreshAccountState()
        loadHome()
        if (settingsStore.settings.value.autoCheckUpdates) {
            checkForUpdates(silent = true)
        }
    }

    private fun str(@StringRes resId: Int, vararg args: Any): String =
        if (args.isEmpty()) app.getString(resId) else app.getString(resId, *args)

    fun selectTab(tab: NavTab) {
        _selectedTab.value = tab
        if (_overlayRoute.value != OverlayRoute.None) {
            if (_overlayRoute.value is OverlayRoute.Player) {
                playerController.stopAndReset()
            }
            _overlayRoute.value = OverlayRoute.None
        }
        if (tab == NavTab.SUBSCRIPTIONS && _subsState.value.shelves.isEmpty()) {
            loadSubscriptions()
        }
    }

    fun loadHome() {
        homeLoadJob?.cancel()
        _homeState.update { it.copy(isLoading = true, errorMessage = null) }
        homeLoadJob = viewModelScope.launch {
            runCatching { repository.loadHomeFeed() }
                .onSuccess { shelves ->
                    _homeState.update {
                        it.copy(
                            shelves = shelves,
                            isLoading = false,
                            errorMessage = if (shelves.isEmpty()) str(R.string.home_empty) else null,
                        )
                    }
                }
                .onFailure { err ->
                    _homeState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: str(R.string.home_load_error),
                        )
                    }
                }
        }
    }

    fun loadSubscriptions() {
        subsLoadJob?.cancel()
        _subsState.update { it.copy(isLoading = true, errorMessage = null) }
        subsLoadJob = viewModelScope.launch {
            runCatching { repository.loadSubscriptionsFeed() }
                .onSuccess { shelves ->
                    _subsState.update {
                        it.copy(
                            shelves = shelves,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
                .onFailure { err ->
                    _subsState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: str(R.string.subs_load_error),
                        )
                    }
                }
        }
    }

    fun loadMoreForShelf(shelfId: String) {
        val currentShelf = _homeState.value.shelves.firstOrNull { it.id == shelfId } ?: return
        if (currentShelf.nextPageKey.isNullOrBlank() || !loadingShelfIds.add(shelfId)) return

        viewModelScope.launch {
            try {
                val updated = repository.loadMoreShelf(currentShelf) ?: return@launch
                _homeState.update { st ->
                    st.copy(shelves = st.shelves.map { if (it.id == shelfId) updated else it })
                }
            } finally {
                loadingShelfIds.remove(shelfId)
            }
        }
    }

    fun loadMoreForSubsShelf(shelfId: String) {
        val currentShelf = _subsState.value.shelves.firstOrNull { it.id == shelfId } ?: return
        if (currentShelf.nextPageKey.isNullOrBlank() || !loadingShelfIds.add("subs_$shelfId")) return

        viewModelScope.launch {
            try {
                val updated = repository.loadMoreShelf(currentShelf) ?: return@launch
                _subsState.update { st ->
                    st.copy(shelves = st.shelves.map { if (it.id == shelfId) updated else it })
                }
            } finally {
                loadingShelfIds.remove("subs_$shelfId")
            }
        }
    }

    fun openVideo(item: VideoItem, resumeFromMs: Long? = null) {
        _overlayRoute.value = OverlayRoute.Player
        playerController.playVideo(
            videoId = item.videoId,
            previewTitle = item.title,
            previewChannel = item.channelName,
            previewThumb = item.thumbnailUrl,
            clickTrackingParams = item.clickTrackingParams,
            resumeFromMs = resumeFromMs,
        )
    }

    fun openHistoryEntry(entry: WatchHistoryEntity) {
        val resumeMs = if (entry.completed) 0L else entry.positionMs
        openVideo(
            item = VideoItem(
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
            ),
            resumeFromMs = resumeMs,
        )
    }

    fun closePlayer() {
        playerController.stopAndReset()
        _overlayRoute.value = OverlayRoute.None
        viewModelScope.launch {
            runCatching { repository.loadHomeFeed() }
                .onSuccess { shelves ->
                    if (shelves.isNotEmpty()) {
                        _homeState.update { it.copy(shelves = shelves, errorMessage = null) }
                    }
                }
        }
    }

    fun openChannel(channelId: String, channelName: String) {
        if (_overlayRoute.value is OverlayRoute.Player) {
            playerController.stopAndReset()
        }
        _overlayRoute.value = OverlayRoute.Channel(channelId, channelName)
        channelJob?.cancel()
        _channelState.value = ChannelUiState(
            channelId = channelId,
            channelName = channelName,
            isLoading = true,
        )
        channelJob = viewModelScope.launch {
            val followed = repository.isChannelFollowedLocally(channelId)
            _channelState.update { it.copy(isFollowing = followed) }
            runCatching { repository.loadChannel(channelId) }
                .onSuccess { shelves ->
                    _channelState.update {
                        it.copy(
                            shelves = shelves,
                            isLoading = false,
                            errorMessage = if (shelves.isEmpty()) str(R.string.channel_empty) else null,
                        )
                    }
                }
                .onFailure { err ->
                    _channelState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: str(R.string.channel_load_error),
                        )
                    }
                }
        }
    }

    fun closeChannel() {
        _overlayRoute.value = OverlayRoute.None
    }

    fun toggleFollowChannel(channelId: String, channelName: String, avatarUrl: String? = null, currentState: Boolean? = null) {
        viewModelScope.launch {
            val nowFollowing = repository.toggleFollowChannel(channelId, channelName, avatarUrl, currentState)
            if (_channelState.value.channelId == channelId) {
                _channelState.update { it.copy(isFollowing = nowFollowing) }
            }
            if (playerState.value.channelId == channelId) {
                playerController.updateSubscriptionState(nowFollowing)
            }
            showStatus(
                if (nowFollowing) str(R.string.status_channel_followed)
                else str(R.string.status_channel_unfollowed)
            )
            if (_selectedTab.value == NavTab.SUBSCRIPTIONS || _subsState.value.shelves.isNotEmpty()) {
                loadSubscriptions()
            }
        }
    }

    fun toggleVideoLike(wantLike: Boolean) {
        val st = playerState.value
        if (st.videoId.isBlank()) return
        if (!repository.isSignedIn()) {
            showStatus(str(R.string.status_sign_in_required))
            return
        }
        val target = when {
            wantLike && st.likeStatus == MediaItemMetadata.LIKE_STATUS_LIKE -> MediaItemMetadata.LIKE_STATUS_INDIFFERENT
            !wantLike && st.likeStatus == MediaItemMetadata.LIKE_STATUS_DISLIKE -> MediaItemMetadata.LIKE_STATUS_INDIFFERENT
            wantLike -> MediaItemMetadata.LIKE_STATUS_LIKE
            else -> MediaItemMetadata.LIKE_STATUS_DISLIKE
        }
        playerController.updateLikeStatus(target)
        viewModelScope.launch {
            val ok = repository.setVideoLikeStatus(st.videoId, target)
            if (ok) {
                when (target) {
                    MediaItemMetadata.LIKE_STATUS_LIKE -> showStatus(str(R.string.status_liked))
                    MediaItemMetadata.LIKE_STATUS_DISLIKE -> showStatus(str(R.string.status_disliked))
                }
            }
        }
    }

    // region Search

    fun updateSearchQuery(newQuery: String) {
        _searchState.update { it.copy(query = newQuery) }
        suggestJob?.cancel()
        if (newQuery.isBlank()) {
            _searchState.update { it.copy(suggestions = emptyList()) }
            return
        }
        suggestJob = viewModelScope.launch {
            delay(220L)
            val tags = repository.searchSuggestions(newQuery)
            _searchState.update { it.copy(suggestions = tags) }
        }
    }

    fun clearSearchInput() {
        updateSearchQuery("")
        _searchState.update { it.copy(results = emptyList(), hasSearched = false, errorMessage = null) }
    }

    fun submitSearch(queryOverride: String? = null) {
        val q = (queryOverride ?: _searchState.value.query).trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        _searchState.update {
            it.copy(
                query = q,
                isSearching = true,
                hasSearched = true,
                errorMessage = null,
            )
        }
        searchJob = viewModelScope.launch {
            runCatching { repository.search(q) }
                .onSuccess { shelves ->
                    val flat = shelves.flatMap { it.items }.distinctBy { it.videoId }
                    _searchState.update {
                        it.copy(
                            results = flat,
                            isSearching = false,
                            errorMessage = if (flat.isEmpty()) str(R.string.search_no_results, q) else null,
                        )
                    }
                }
                .onFailure { err ->
                    _searchState.update {
                        it.copy(
                            isSearching = false,
                            errorMessage = err.message ?: str(R.string.search_failed),
                        )
                    }
                }
        }
    }

    // endregion

    // region Account Sign-In

    fun refreshAccountState() {
        _accountState.update {
            it.copy(
                isSignedIn = repository.isSignedIn(),
                selectedAccount = repository.getSelectedAccount(),
                accounts = repository.getAccounts(),
            )
        }
    }

    fun startSignIn() {
        signInDisposable?.dispose()
        _accountState.update {
            it.copy(isSigningIn = true, signInCode = null, signInError = null)
        }
        signInDisposable = repository.startDeviceSignIn(
            onUserCode = { code ->
                _accountState.update { it.copy(signInCode = code, isSigningIn = true) }
            },
            onComplete = { account ->
                viewModelScope.launch {
                    _accountState.update {
                        it.copy(
                            isSigningIn = false,
                            signInCode = null,
                            signInError = null,
                        )
                    }
                    refreshAccountState()
                    val name = account?.name ?: "Google"
                    showStatus(str(R.string.status_signed_in, name))
                    loadHome()
                    loadSubscriptions()
                }
            },
            onError = { err ->
                viewModelScope.launch {
                    _accountState.update {
                        it.copy(
                            isSigningIn = false,
                            signInCode = null,
                            signInError = err,
                        )
                    }
                    showStatus(str(R.string.status_sign_in_failed))
                }
            },
        )
    }

    fun cancelSignIn() {
        signInDisposable?.dispose()
        signInDisposable = null
        _accountState.update { it.copy(isSigningIn = false, signInCode = null, signInError = null) }
    }

    fun selectAccount(accountId: Int) {
        viewModelScope.launch {
            repository.selectAccount(accountId)
            refreshAccountState()
            _accountState.value.selectedAccount?.let {
                showStatus(str(R.string.status_signed_in, it.name))
            }
            loadHome()
            loadSubscriptions()
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOutToGuest()
            refreshAccountState()
            showStatus(str(R.string.status_signed_out))
            loadHome()
            loadSubscriptions()
        }
    }

    // endregion

    // region Settings & Updates

    fun setUiLanguage(langCode: String, onRecreateActivity: () -> Unit) {
        settingsStore.setUiLanguage(langCode)
        onRecreateActivity()
    }

    fun setContentLanguage(langCode: String) {
        settingsStore.setContentLanguage(langCode)
        app.applyContentLocale()
        repository.invalidateCaches()
        loadHome()
    }

    fun setContentCountry(countryCode: String) {
        settingsStore.setContentCountry(countryCode)
        app.applyContentLocale()
        repository.invalidateCaches()
        loadHome()
    }

    fun setHideShorts(hide: Boolean) {
        settingsStore.setHideShorts(hide)
        repository.syncHideShortsSetting(hide)
        loadHome()
    }

    fun setVideoCodecPreference(pref: VideoCodecPreference) {
        settingsStore.setVideoCodecPreference(pref)
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            repository.clearLocalHistory()
            showStatus(str(R.string.status_watch_history_cleared))
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            showStatus(str(R.string.status_search_history_cleared))
        }
    }

    fun resetAlgorithm() {
        viewModelScope.launch {
            repository.resetAnonymousAlgorithm()
            showStatus(str(R.string.status_recommendations_reset))
            loadHome()
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_updateState.value.isChecking) return
        _updateState.update {
            it.copy(isChecking = true, errorMessage = null, isUpToDate = false)
        }
        viewModelScope.launch {
            when (val res = app.appUpdater.checkForUpdate(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = res.update,
                            isUpToDate = false,
                            errorMessage = null,
                        )
                    }
                    if (!silent) {
                        showStatus(str(R.string.update_available, res.update.versionName))
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = null,
                            isUpToDate = true,
                            errorMessage = null,
                        )
                    }
                    if (!silent) {
                        showStatus(str(R.string.update_up_to_date))
                    }
                }
                is UpdateCheckResult.Error -> {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            errorMessage = if (silent) null else res.message,
                        )
                    }
                    if (!silent) {
                        showStatus(str(R.string.update_failed))
                    }
                }
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val update = _updateState.value.availableUpdate ?: return
        if (_updateState.value.downloadProgress != null) return
        _updateState.update { it.copy(downloadProgress = 0, errorMessage = null) }

        viewModelScope.launch {
            runCatching {
                val apkFile = app.appUpdater.downloadApk(context, update) { pct ->
                    _updateState.update { it.copy(downloadProgress = pct) }
                }
                val intent: Intent = app.appUpdater.createInstallIntent(context, apkFile)
                context.startActivity(intent)
            }.onSuccess {
                _updateState.update { it.copy(downloadProgress = null) }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        downloadProgress = null,
                        errorMessage = err.message ?: str(R.string.update_failed),
                    )
                }
                showStatus(str(R.string.update_failed))
            }
        }
    }

    // endregion

    private fun showStatus(msg: String) {
        viewModelScope.launch {
            _statusBanner.value = msg
            delay(3_000L)
            if (_statusBanner.value == msg) _statusBanner.value = null
        }
    }

    override fun onCleared() {
        signInDisposable?.dispose()
        playerController.release()
        super.onCleared()
    }
}
