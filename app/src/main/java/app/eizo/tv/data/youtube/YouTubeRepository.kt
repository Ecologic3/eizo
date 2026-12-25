package app.eizo.tv.data.youtube

import android.content.Context
import android.util.Log
import app.eizo.tv.R
import app.eizo.tv.data.db.FollowedChannelDao
import app.eizo.tv.data.db.FollowedChannelEntity
import app.eizo.tv.data.db.HistoryDao
import app.eizo.tv.data.db.SearchHistoryDao
import app.eizo.tv.data.db.SearchHistoryEntity
import app.eizo.tv.data.db.WatchHistoryEntity
import app.eizo.tv.data.model.AccountInfo
import app.eizo.tv.data.model.ChapterMark
import app.eizo.tv.data.model.DislikeStats
import app.eizo.tv.data.model.SponsorSegmentUi
import app.eizo.tv.data.model.VideoItem
import app.eizo.tv.data.model.VideoPlaybackBundle
import app.eizo.tv.data.model.VideoShelf
import app.eizo.tv.data.prefs.SettingsStore
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.mediaserviceinterfaces.oauth.Account
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.youtubeapi.actions.ActionsServiceWrapper
import com.liskovsoft.youtubeapi.app.AppService
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import com.liskovsoft.youtubeapi.service.internal.MediaServiceData
import com.liskovsoft.youtubeapi.track.TrackingService
import io.reactivex.disposables.Disposable
import io.reactivex.schedulers.Schedulers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class YouTubeRepository(
    private val appContext: Context,
    private val historyDao: HistoryDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val followedChannelDao: FollowedChannelDao,
    private val settingsStore: SettingsStore,
) {
    private val serviceManager get() = YouTubeServiceManager.instance()
    private val contentService get() = serviceManager.contentService
    private val mediaItemService get() = serviceManager.mediaItemService
    private val signInService get() = serviceManager.signInService

    // region Local History & Followed Channels

    fun observeHistory(limit: Int = 100): Flow<List<WatchHistoryEntity>> =
        historyDao.observeRecent(limit)

    fun observeContinueWatching(limit: Int = 20): Flow<List<WatchHistoryEntity>> =
        historyDao.observeContinueWatching(limit)

    fun observeProgressMap(): Flow<Map<String, Int>> =
        historyDao.observeAllForProgress().map { list ->
            list.associate { it.videoId to (it.progressFraction * 100f).toInt().coerceIn(0, 100) }
        }

    fun observeSearchHistory(): Flow<List<String>> =
        searchHistoryDao.observeRecent(16).map { list -> list.map { it.query } }

    fun observeFollowedChannels(): Flow<List<FollowedChannelEntity>> =
        followedChannelDao.observeAll()

    fun observeIsChannelFollowed(channelId: String): Flow<Boolean> =
        followedChannelDao.observeIsFollowed(channelId)

    suspend fun getSavedPositionMs(videoId: String): Long = withContext(Dispatchers.IO) {
        val entry = historyDao.getByVideoId(videoId) ?: return@withContext 0L
        if (entry.completed) 0L else entry.positionMs
    }

    suspend fun saveLocalHistory(
        videoId: String,
        title: String,
        channelName: String,
        channelId: String?,
        thumbnailUrl: String,
        durationMs: Long,
        positionMs: Long,
    ) = withContext(Dispatchers.IO) {
        val safeDuration = durationMs.coerceAtLeast(0L)
        val safePos = positionMs.coerceAtLeast(0L)
        val completed = safeDuration > 30_000L &&
            (safePos >= safeDuration * 0.92f || (safeDuration - safePos) <= 20_000L)
        historyDao.upsert(
            WatchHistoryEntity(
                videoId = videoId,
                title = title,
                channelName = channelName,
                channelId = channelId,
                thumbnailUrl = thumbnailUrl,
                durationMs = safeDuration,
                positionMs = if (completed) safeDuration else safePos,
                watchedAtMs = System.currentTimeMillis(),
                completed = completed,
            )
        )
    }

    suspend fun deleteHistoryItem(videoId: String) = withContext(Dispatchers.IO) {
        historyDao.deleteById(videoId)
    }

    suspend fun clearLocalHistory() = withContext(Dispatchers.IO) {
        historyDao.clearAll()
    }

    suspend fun recordSearchQuery(query: String) = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            searchHistoryDao.upsert(SearchHistoryEntity(clean, System.currentTimeMillis()))
        }
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        searchHistoryDao.clearAll()
    }

    suspend fun isChannelFollowedLocally(channelId: String): Boolean = withContext(Dispatchers.IO) {
        followedChannelDao.isFollowed(channelId)
    }

    suspend fun toggleFollowChannel(
        channelId: String,
        channelName: String,
        avatarUrl: String? = null,
        currentlyFollowing: Boolean? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        val wasFollowing = currentlyFollowing ?: followedChannelDao.isFollowed(channelId)
        val nextFollowing = !wasFollowing
        if (nextFollowing) {
            followedChannelDao.upsert(
                FollowedChannelEntity(
                    channelId = channelId,
                    channelName = channelName.ifBlank { appContext.getString(R.string.channel_default_title) },
                    avatarUrl = avatarUrl,
                    followedAtMs = System.currentTimeMillis(),
                )
            )
            if (isSignedIn()) {
                runCatching { mediaItemService.subscribe(channelId) }
                    .onFailure { Log.w(TAG, "YouTube subscribe warning: ${it.message}") }
            }
        } else {
            followedChannelDao.deleteById(channelId)
            if (isSignedIn()) {
                runCatching { mediaItemService.unsubscribe(channelId) }
                    .onFailure { Log.w(TAG, "YouTube unsubscribe warning: ${it.message}") }
            }
        }
        nextFollowing
    }

    // endregion

    // region Optional Google TV Account Sign-In

    fun isSignedIn(): Boolean = runCatching { signInService.isSigned }.getOrDefault(false)

    fun getAccounts(): List<AccountInfo> = runCatching {
        signInService.accounts.orEmpty()
            .filter { !it.isEmpty }
            .map { it.toAccountInfo() }
    }.getOrDefault(emptyList())

    fun getSelectedAccount(): AccountInfo? = runCatching {
        signInService.selectedAccount?.takeIf { !it.isEmpty }?.toAccountInfo()
    }.getOrNull()

    suspend fun selectAccount(accountId: Int) = withContext(Dispatchers.IO) {
        runCatching {
            val match = signInService.accounts.orEmpty().firstOrNull { it.id == accountId }
            signInService.selectAccount(match)
            serviceManager.invalidateCache()
        }
    }

    suspend fun signOutToGuest() = withContext(Dispatchers.IO) {
        runCatching {
            signInService.selectAccount(null)
            serviceManager.invalidateCache()
        }
    }

    suspend fun removeAccount(accountId: Int) = withContext(Dispatchers.IO) {
        runCatching {
            val match = signInService.accounts.orEmpty().firstOrNull { it.id == accountId } ?: return@runCatching
            signInService.removeAccount(match)
            serviceManager.invalidateCache()
        }
    }

    fun startDeviceSignIn(
        onUserCode: (String) -> Unit,
        onComplete: (AccountInfo?) -> Unit,
        onError: (String) -> Unit,
    ): Disposable {
        return signInService.signInObserve()
            .subscribeOn(Schedulers.io())
            .subscribe(
                { code ->
                    if (!code.isNullOrBlank()) {
                        onUserCode(code)
                    }
                },
                { err ->
                    Log.w(TAG, "Device sign-in error", err)
                    onError(err.message ?: appContext.getString(R.string.status_sign_in_failed))
                },
                {
                    runCatching { serviceManager.invalidateCache() }
                    onComplete(getSelectedAccount())
                },
            )
    }

    private fun Account.toAccountInfo(): AccountInfo = AccountInfo(
        id = id,
        name = name?.takeIf { it.isNotBlank() } ?: email.orEmpty().ifBlank { "Google Account" },
        email = email?.takeIf { it.isNotBlank() },
        avatarUrl = avatarImageUrl?.takeIf { it.isNotBlank() },
        isSelected = isSelected,
    )

    // endregion

    // region Feeds, Subscriptions, Search & Channels

    fun syncHideShortsSetting(hideShorts: Boolean) {
        try {
            MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_SHORTS_ALL, hideShorts)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to update MediaServiceData hideShorts", t)
        }
    }

    fun invalidateCaches() {
        runCatching { serviceManager.invalidateCache() }
    }

    /**
     * Loads Home recommendations. When signed in, returns the user's YouTube Home feed.
     * When logged out, uses persistent X-Goog-Visitor-Id blended with watchNext shelves from
     * local watch history and a region-appropriate fallback only on completely fresh installs.
     */
    suspend fun loadHomeFeed(): List<VideoShelf> = withContext(Dispatchers.IO) {
        val hideShorts = settingsStore.settings.value.hideShorts
        syncHideShortsSetting(hideShorts)
        ensureVisitorInitialized()

        val recommendedFallback = appContext.getString(R.string.shelf_recommended)

        // 1. YouTube Home feed (signed-in or anonymous X-Goog-Visitor-Id)
        val serverHome = runCatching { contentService.home.orEmpty() }
            .getOrDefault(emptyList())
            .mapIndexedNotNull { idx, group ->
                group.toVideoShelf(index = idx, hideShorts = hideShorts, fallbackTitle = recommendedFallback)
            }

        val combined = mutableListOf<VideoShelf>()
        combined.addAll(serverHome)

        // 2. When logged out (or if EU DSA returns empty nudge on Home), blend watchNext recommendations
        if (!isSignedIn() || serverHome.isEmpty()) {
            val recentHistory = historyDao.getRecentOnce(6)
            if (recentHistory.isNotEmpty()) {
                val watchedIds = recentHistory.mapTo(HashSet()) { it.videoId }
                val personalizedMix = mutableListOf<VideoItem>()
                val becauseShelves = mutableListOf<VideoShelf>()

                coroutineScope {
                    val metaJobs = recentHistory.take(4).map { entry ->
                        async(Dispatchers.IO) {
                            entry to runCatching { mediaItemService.getMetadata(entry.videoId) }.getOrNull()
                        }
                    }
                    metaJobs.forEachIndexed { idx, deferred ->
                        val (entry, meta) = deferred.await()
                        val related = meta?.suggestions.orEmpty()
                            .flatMap { it.mediaItems.orEmpty() }
                            .mapNotNull { it.toVideoItem(hideShorts) }
                            .filter { it.videoId !in watchedIds }
                            .distinctBy { it.videoId }
                        if (related.isNotEmpty()) {
                            personalizedMix.addAll(related.take(6))
                            if (idx < 3) {
                                becauseShelves.add(
                                    VideoShelf(
                                        id = "because_${entry.videoId}",
                                        title = appContext.getString(
                                            R.string.shelf_because_watched,
                                            entry.title.take(42),
                                        ),
                                        items = related.take(14),
                                    )
                                )
                            }
                        }
                    }
                }

                if (personalizedMix.isNotEmpty() && serverHome.isEmpty()) {
                    combined.add(
                        VideoShelf(
                            id = "eizo_recommended_mix",
                            title = appContext.getString(R.string.shelf_recommended_for_you),
                            items = personalizedMix.distinctBy { it.videoId },
                        )
                    )
                }
                combined.addAll(becauseShelves)
            }
        }

        // 3. Ensure fresh zero-history installs still get rich locale-matched shelves
        if (combined.size < 3) {
            coroutineScope {
                val newsDeferred = async(Dispatchers.IO) {
                    runCatching { contentService.newsObserve.blockingFirst(emptyList()) }.getOrDefault(emptyList())
                }
                val musicDeferred = async(Dispatchers.IO) {
                    runCatching { contentService.musicObserve.blockingFirst(emptyList()) }.getOrDefault(emptyList())
                }
                val liveDeferred = async(Dispatchers.IO) {
                    runCatching { contentService.liveObserve.blockingFirst(emptyList()) }.getOrDefault(emptyList())
                }

                val fallbackGroups = listOf(
                    appContext.getString(R.string.shelf_news) to newsDeferred.await().take(2),
                    appContext.getString(R.string.shelf_music) to musicDeferred.await().take(2),
                    appContext.getString(R.string.shelf_live) to liveDeferred.await().take(1),
                )
                var offset = 100
                fallbackGroups.forEach { (fallbackTitle, groups) ->
                    groups.forEach { g ->
                        g.toVideoShelf(index = offset++, hideShorts = hideShorts, fallbackTitle = fallbackTitle)
                            ?.let { combined.add(it) }
                    }
                }
            }
        }

        combined.distinctBy { it.title }
    }

    /**
     * Loads Subscriptions for either signed-in Google accounts (native YouTube Subscriptions feed)
     * or logged-out users (RSS feed + channel fallback for locally followed channels in Room).
     */
    suspend fun loadSubscriptionsFeed(): List<VideoShelf> = withContext(Dispatchers.IO) {
        val hideShorts = settingsStore.settings.value.hideShorts
        syncHideShortsSetting(hideShorts)
        val latestTitle = appContext.getString(R.string.subs_latest_uploads)

        if (isSignedIn()) {
            val group = runCatching { contentService.subscriptions }.getOrNull()
            val shelf = group?.toVideoShelf(index = 0, hideShorts = hideShorts, fallbackTitle = latestTitle)
            return@withContext listOfNotNull(shelf)
        }

        val followed = followedChannelDao.getAllOnce()
        if (followed.isEmpty()) return@withContext emptyList()

        val rssItems = mutableListOf<VideoItem>()
        followed.map { it.channelId }.chunked(18).forEach { chunk ->
            val group = runCatching { contentService.getRssFeed(*chunk.toTypedArray()) }.getOrNull()
            val mapped = group?.mediaItems.orEmpty().mapNotNull { it.toVideoItem(hideShorts) }
            rssItems.addAll(mapped)
        }

        val deduped = rssItems.distinctBy { it.videoId }
        if (deduped.isNotEmpty()) {
            return@withContext listOf(
                VideoShelf(
                    id = "local_subs_rss",
                    title = latestTitle,
                    items = deduped,
                )
            )
        }

        // Fallback if YouTube RSS is rate-limited: pull top uploads from each followed channel
        coroutineScope {
            followed.take(8).mapIndexed { idx, ch ->
                async(Dispatchers.IO) {
                    val groups = runCatching {
                        contentService.getChannelObserve(ch.channelId).blockingFirst(emptyList())
                    }.getOrDefault(emptyList())
                    groups.firstOrNull()?.toVideoShelf(
                        index = idx,
                        hideShorts = hideShorts,
                        fallbackTitle = ch.channelName,
                    )?.copy(title = ch.channelName)
                }
            }.mapNotNull { it.await() }
        }
    }

    suspend fun loadMoreShelf(shelf: VideoShelf): VideoShelf? = withContext(Dispatchers.IO) {
        val group = shelf.rawGroup ?: return@withContext null
        if (group.nextPageKey.isNullOrBlank()) return@withContext null
        val hideShorts = settingsStore.settings.value.hideShorts

        val nextGroup = runCatching { contentService.continueGroup(group) }.getOrNull()
            ?: return@withContext null
        val moreItems = nextGroup.mediaItems.orEmpty()
            .mapNotNull { it.toVideoItem(hideShorts) }
        if (moreItems.isEmpty()) return@withContext null

        val seen = shelf.items.mapTo(HashSet()) { it.videoId }
        val uniqueNew = moreItems.filter { seen.add(it.videoId) }
        shelf.copy(
            items = shelf.items + uniqueNew,
            nextPageKey = nextGroup.nextPageKey,
            rawGroup = nextGroup,
        )
    }

    suspend fun search(query: String): List<VideoShelf> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val hideShorts = settingsStore.settings.value.hideShorts
        recordSearchQuery(clean)

        val fallback = appContext.getString(R.string.shelf_results)
        val rawGroups = contentService.getSearch(clean).orEmpty()
        rawGroups.mapIndexedNotNull { idx, group ->
            group.toVideoShelf(index = idx, hideShorts = hideShorts, fallbackTitle = fallback)
        }
    }

    suspend fun searchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        runCatching { contentService.getSearchTags(clean).orEmpty().take(10) }
            .getOrDefault(emptyList())
    }

    suspend fun loadChannel(channelId: String): List<VideoShelf> = withContext(Dispatchers.IO) {
        val hideShorts = settingsStore.settings.value.hideShorts
        val fallback = appContext.getString(R.string.shelf_videos)
        val rawGroups = contentService.getChannelObserve(channelId).blockingFirst(emptyList())
        rawGroups.mapIndexedNotNull { idx, group ->
            group.toVideoShelf(index = idx, hideShorts = hideShorts, fallbackTitle = fallback)
        }
    }

    // endregion

    // region Playback, SponsorBlock, RYD & Actions

    suspend fun loadPlayback(
        videoId: String,
        clickTrackingParams: String? = null,
    ): VideoPlaybackBundle = coroutineScope {
        val hideShorts = settingsStore.settings.value.hideShorts

        val formatDeferred = async(Dispatchers.IO) {
            fetchPlayableFormatInfo(videoId, clickTrackingParams)
        }
        val metadataDeferred = async(Dispatchers.IO) {
            runCatching { mediaItemService.getMetadata(videoId) }.getOrNull()
        }

        val formatInfo = formatDeferred.await()
            ?: throw IllegalStateException(appContext.getString(R.string.player_error_stream))
        val metadata = metadataDeferred.await()

        val upNextItems = metadata?.suggestions.orEmpty()
            .flatMap { it.mediaItems.orEmpty() }
            .mapNotNull { it.toVideoItem(hideShorts) }
            .filter { it.videoId != videoId }
            .distinctBy { it.videoId }
            .take(24)

        val nextVideo = metadata?.nextVideo?.toVideoItem(hideShorts)
            ?: upNextItems.firstOrNull()

        val chapters = metadata?.chapters.orEmpty()
            .mapNotNull { ch ->
                val title = ch.title?.trim().orEmpty()
                if (title.isEmpty()) null else ChapterMark(title, ch.startTimeMs)
            }

        val durationMs = formatInfo.mediaDurationMs.takeIf { it > 0L }
            ?: metadata?.durationMs?.takeIf { it > 0L }
            ?: (Helpers.parseFloat(formatInfo.lengthSeconds) * 1000f).toLong().coerceAtLeast(0L)

        val channelId = metadata?.channelId?.takeIf { it.isNotBlank() } ?: formatInfo.channelId
        val localFollowed = channelId?.let { followedChannelDao.isFollowed(it) } ?: false

        VideoPlaybackBundle(
            videoId = videoId,
            title = metadata?.title?.takeIf { it.isNotBlank() } ?: formatInfo.title.orEmpty(),
            channelName = metadata?.author?.takeIf { it.isNotBlank() } ?: formatInfo.author.orEmpty(),
            channelId = channelId,
            channelAvatarUrl = metadata?.authorImageUrl,
            viewCount = metadata?.viewCount ?: formatInfo.viewCount,
            likeCount = metadata?.likeCount,
            dislikeCount = metadata?.dislikeCount,
            likeStatus = metadata?.likeStatus ?: MediaItemMetadata.LIKE_STATUS_INDIFFERENT,
            isSubscribed = (metadata?.isSubscribed == true) || localFollowed,
            publishedDate = metadata?.publishedDate,
            description = metadata?.description ?: formatInfo.description,
            durationMs = durationMs,
            isLive = formatInfo.isLive || (metadata?.isLive == true),
            formatInfo = formatInfo,
            upNext = upNextItems,
            nextVideo = nextVideo,
            chapters = chapters,
        )
    }

    suspend fun fetchDislikeStats(videoId: String): DislikeStats? = withContext(Dispatchers.IO) {
        if (!settingsStore.settings.value.returnDislikeEnabled) return@withContext null
        withTimeoutOrNull(3_500L) {
            runCatching {
                val data = mediaItemService.getDislikeDataObserve(videoId).blockingFirst()
                DislikeStats(
                    likeCount = data.likeCount?.takeIf { it.isNotBlank() },
                    dislikeCount = data.dislikeCount?.takeIf { it.isNotBlank() },
                )
            }.getOrNull()
        }
    }

    suspend fun setVideoLikeStatus(videoId: String, targetStatus: Int): Boolean = withContext(Dispatchers.IO) {
        if (!isSignedIn()) return@withContext false
        runCatching {
            val actions = ActionsServiceWrapper.instance()
            when (targetStatus) {
                MediaItemMetadata.LIKE_STATUS_LIKE -> actions.setLike(videoId)
                MediaItemMetadata.LIKE_STATUS_DISLIKE -> actions.setDislike(videoId)
                else -> {
                    actions.removeLike(videoId)
                    actions.removeDislike(videoId)
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun fetchPlayableFormatInfo(
        videoId: String,
        clickTrackingParams: String?,
    ): MediaItemFormatInfo? {
        repeat(4) { attempt ->
            val info = runCatching {
                mediaItemService.getFormatInfo(videoId, clickTrackingParams)
            }.getOrNull()

            if (info != null && isFormatPlayable(info)) {
                return info
            }
            Log.w(TAG, "Attempt $attempt unplayable for $videoId (reason=${info?.playabilityReason}), switching InnerTube client")
            runCatching { serviceManager.switchNextClientNow() }
        }
        return runCatching { mediaItemService.getFormatInfo(videoId, clickTrackingParams) }.getOrNull()
    }

    private fun isFormatPlayable(info: MediaItemFormatInfo): Boolean {
        if (info.isUnplayable) return false
        return info.containsDashFormats() ||
            info.containsHlsUrl() ||
            info.containsDashUrl() ||
            info.containsUrlFormats()
    }

    suspend fun fetchSponsorSegments(videoId: String): List<SponsorSegmentUi> = withContext(Dispatchers.IO) {
        val current = settingsStore.settings.value
        if (!current.sponsorBlockEnabled || current.sponsorCategories.isEmpty()) {
            return@withContext emptyList()
        }
        withTimeoutOrNull(4_500L) {
            runCatching {
                mediaItemService.getSponsorSegments(videoId, current.sponsorCategories)
                    .orEmpty()
                    .filter { it.endMs > it.startMs }
                    .sortedBy { it.startMs }
                    .map { seg ->
                        SponsorSegmentUi(
                            startMs = seg.startMs,
                            endMs = seg.endMs,
                            category = seg.category.orEmpty(),
                            action = seg.action ?: "skip",
                        )
                    }
            }.getOrDefault(emptyList())
        }.orEmpty()
    }

    /**
     * Reports watch progress to YouTube: uses account history when signed in, or pings
     * /api/stats/watchtime directly with persistent X-Goog-Visitor-Id when signed out so
     * YouTube's anonymous recommendation engine learns from playback.
     */
    suspend fun reportWatchProgress(
        formatInfo: MediaItemFormatInfo,
        positionMs: Long,
        durationMs: Long,
    ) = withContext(Dispatchers.IO) {
        val posSec = (positionMs / 1000f).coerceAtLeast(0f)
        if (isSignedIn()) {
            runCatching {
                mediaItemService.updateHistoryPosition(formatInfo.videoId, posSec)
            }.onFailure {
                Log.d(TAG, "Signed-in history ping skipped: ${it.message}")
            }
            return@withContext
        }

        val eventId = formatInfo.eventId
        val vm = formatInfo.visitorMonitoringData
        val ofParam = formatInfo.ofParam
        if (eventId.isNullOrBlank() || vm.isNullOrBlank() || ofParam.isNullOrBlank()) {
            return@withContext
        }
        val lenSec = if (durationMs > 0L) durationMs / 1000f else Helpers.parseFloat(formatInfo.lengthSeconds)
        if (lenSec <= 0f) return@withContext

        runCatching {
            TrackingService.instance().updateWatchTime(
                formatInfo.videoId,
                posSec,
                lenSec,
                eventId,
                vm,
                ofParam,
            )
        }.onFailure {
            Log.d(TAG, "Anonymous watchtime ping skipped: ${it.message}")
        }
    }

    suspend fun resetAnonymousAlgorithm() = withContext(Dispatchers.IO) {
        runCatching {
            AppService.instance().invalidateVisitorData()
            TrackingService.instance().clearCache()
            serviceManager.invalidateCache()
            ensureVisitorInitialized()
        }
    }

    private fun ensureVisitorInitialized() {
        runCatching {
            val visitor = AppService.instance().visitorData
            if (!visitor.isNullOrBlank()) {
                Log.d(TAG, "Persistent visitorData active (${visitor.take(12)}...)")
            }
        }
    }

    // endregion

    private fun MediaGroup.toVideoShelf(
        index: Int,
        hideShorts: Boolean,
        fallbackTitle: String,
    ): VideoShelf? {
        if (hideShorts && type == MediaGroup.TYPE_SHORTS) return null
        val mapped = mediaItems.orEmpty()
            .mapNotNull { it.toVideoItem(hideShorts) }
            .distinctBy { it.videoId }
        if (mapped.isEmpty()) return null
        val shelfTitle = title?.takeIf { it.isNotBlank() } ?: fallbackTitle
        return VideoShelf(
            id = "${type}_${index}_${shelfTitle.hashCode()}",
            title = shelfTitle,
            items = mapped,
            nextPageKey = nextPageKey,
            reloadPageKey = reloadPageKey,
            rawGroup = this,
        )
    }

    private fun MediaItem.toVideoItem(hideShorts: Boolean): VideoItem? {
        val vid = videoId?.takeIf { it.isNotBlank() } ?: return null
        val shorts = isShorts || (durationMs in 1L..61_000L && badgeText?.contains("SHORTS", ignoreCase = true) == true)
        if (hideShorts && shorts) return null

        val imageUrl = cardImageUrl?.takeIf { it.isNotBlank() }
            ?: backgroundImageUrl?.takeIf { it.isNotBlank() }
            ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg"

        val secondary = secondTitle?.toString()?.trim().orEmpty()
        val channel = author?.takeIf { it.isNotBlank() }
            ?: secondary.substringBefore(" • ").substringBefore(" · ").trim()

        return VideoItem(
            videoId = vid,
            title = title?.trim().orEmpty().ifBlank { appContext.getString(R.string.untitled_video) },
            channelName = channel,
            channelId = channelId?.takeIf { it.isNotBlank() },
            thumbnailUrl = imageUrl,
            durationMs = durationMs.coerceAtLeast(0L),
            badgeText = badgeText?.takeIf { it.isNotBlank() },
            metadataLine = secondary,
            isLive = isLive,
            isShorts = shorts,
            percentWatched = percentWatched.coerceIn(0, 100),
            clickTrackingParams = clickTrackingParams,
        )
    }

    companion object {
        private const val TAG = "EizoYouTubeRepo"
    }
}
