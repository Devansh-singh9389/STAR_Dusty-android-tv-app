package com.awsomeone.just_in_time_stream.repository

import android.annotation.SuppressLint
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadService
import com.awsomeone.just_in_time_stream.StardustyTvApp
import com.awsomeone.just_in_time_stream.core.database.DownloadJobEntity
import com.awsomeone.just_in_time_stream.core.database.RecentSearchEntity
import com.awsomeone.just_in_time_stream.core.database.TrailerHistoryEntity
import com.awsomeone.just_in_time_stream.core.database.WatchHistoryEntity
import com.awsomeone.just_in_time_stream.core.database.WatchProgressEntity
import com.awsomeone.just_in_time_stream.core.database.WatchlistEntity
import com.awsomeone.just_in_time_stream.core.media.download.StardustyDownloadRuntime
import com.awsomeone.just_in_time_stream.core.media.download.StardustyDownloadService
import com.awsomeone.just_in_time_stream.core.media.download.StorageDiscovery
import com.awsomeone.just_in_time_stream.core.model.DeviceTier
import com.awsomeone.just_in_time_stream.core.model.PerformanceOverride
import com.awsomeone.just_in_time_stream.core.network.api.CatalogNormalization
import com.awsomeone.just_in_time_stream.core.network.api.CatalogProjector
import com.awsomeone.just_in_time_stream.core.network.api.CatalogStore
import com.awsomeone.just_in_time_stream.core.network.api.DubTrackDto
import com.awsomeone.just_in_time_stream.core.network.api.HomeShelfRow
import com.awsomeone.just_in_time_stream.core.network.api.MarketRegion
import com.awsomeone.just_in_time_stream.core.network.api.OttPlatformItem
import com.awsomeone.just_in_time_stream.core.network.api.ResolveStreamResponse
import com.awsomeone.just_in_time_stream.core.network.api.SearchSortOption
import com.awsomeone.just_in_time_stream.core.network.api.StardustyCuratedCatalog
import com.awsomeone.just_in_time_stream.core.network.api.StudioItem
import com.awsomeone.just_in_time_stream.core.network.api.SubtitleDto
import com.awsomeone.just_in_time_stream.model.AutoDeletePolicy
import com.awsomeone.just_in_time_stream.model.DownloadItem
import com.awsomeone.just_in_time_stream.model.DownloadStatus
import com.awsomeone.just_in_time_stream.model.DubTrack
import com.awsomeone.just_in_time_stream.model.Episode
import com.awsomeone.just_in_time_stream.model.HANode
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import com.awsomeone.just_in_time_stream.model.NetworkRule
import com.awsomeone.just_in_time_stream.model.StorageTarget
import com.awsomeone.just_in_time_stream.model.StreamSource
import com.awsomeone.just_in_time_stream.model.SubtitleTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

data class ResolvedPlaybackBundle(
    val isOffline: Boolean,
    val offlineJobId: String? = null,
    val primaryStreamUrl: String = "",
    val fallbackStreamUrls: List<String> = emptyList(),
    val activeServer: String = "vidqueen_auto",
    val dubTracks: List<DubTrackDto> = emptyList(),
    val subtitles: List<SubtitleDto> = emptyList(),
    val localSubtitlePaths: Map<String, String> = emptyMap(),
    val resumePositionMs: Long = 0L,
    val unavailableReason: String? = null
)

@SuppressLint("StaticFieldLeak")
object StardustyRepository {

    private var appRef: StardustyTvApp? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mediaIndex = ConcurrentHashMap<Long, MediaItem>()
    private val catalogStore = CatalogStore()

    @Volatile
    private var refreshSeed: Long = Random.nextLong()

    @Volatile
    private var lastLoadMoreMs: Long = 0L

    private var catalogStreamJob: Job? = null
    private var loadMoreJob: Job? = null

    val serversList = listOf(
        StreamSource("vidqueen_auto", "VidQueen Auto (Fastest)", "1080p HLS", 38, isAuto = true),
        StreamSource("vidgold", "VidGold High Speed", "4K HDR", 45),
        StreamSource("vidmario", "VidMario Backup", "1080p MP4", 62),
        StreamSource("vidbolt", "VidBolt Multi-Lang", "1080p HLS", 50),
        StreamSource("vidrift", "VidRift Multi-Lang", "1080p HLS", 55),
        StreamSource("vidhindi", "VidHindi Dedicated Audio", "1080p HLS", 40)
    )

    val dubTracks = listOf(
        DubTrack("en", "English (Original)", "Embedded HLS Audio", isEmbeddedHls = true),
        DubTrack("hi", "Hindi (हिन्दी)", "VidRock (Vega/Cyra)"),
        DubTrack("ta", "Tamil (தமிழ்)", "VidRock (Solara/Aeris)"),
        DubTrack("es", "Spanish (Español)", "Vega Multi-Audio"),
        DubTrack("ja", "Japanese (日本語)", "Cyra Audio Engine")
    )

    val subtitleTracks = listOf(
        SubtitleTrack("off", "Off"),
        SubtitleTrack("en", "English (CC)", isDefault = true),
        SubtitleTrack("hi", "Hindi (हिन्दी)"),
        SubtitleTrack("es", "Spanish (Español)")
    )

    // --- Live In-Memory Catalog StateFlows (Zero Static Seed / Zero Disk Catalog Cache) ---
    private val _catalogItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val catalogItems: StateFlow<List<MediaItem>> = _catalogItems.asStateFlow()

    private val _homeHeroItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val homeHeroItems: StateFlow<List<MediaItem>> = _homeHeroItems.asStateFlow()

    private val _homeShelves = MutableStateFlow<List<HomeShelfRow>>(emptyList())
    val homeShelves: StateFlow<List<HomeShelfRow>> = _homeShelves.asStateFlow()

    private val _selectedMarket = MutableStateFlow(StardustyCuratedCatalog.markets.first())
    val selectedMarket: StateFlow<MarketRegion> = _selectedMarket.asStateFlow()

    private val _isHomeLoading = MutableStateFlow(true)
    val isHomeLoading: StateFlow<Boolean> = _isHomeLoading.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _currentPage = MutableStateFlow(1)
    val currentPage: StateFlow<Int> = _currentPage.asStateFlow()

    // --- User Activity StateFlows ---
    private val _continueWatching = MutableStateFlow<List<MediaItem>>(emptyList())
    val continueWatching: StateFlow<List<MediaItem>> = _continueWatching.asStateFlow()

    private val _myListIds = MutableStateFlow<Set<Long>>(emptySet())
    val myListIds: StateFlow<Set<Long>> = _myListIds.asStateFlow()

    private val _myListItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val myListItems: StateFlow<List<MediaItem>> = _myListItems.asStateFlow()

    private val _watchHistory = MutableStateFlow<List<MediaItem>>(emptyList())
    val watchHistory: StateFlow<List<MediaItem>> = _watchHistory.asStateFlow()

    private val _trailerHistory = MutableStateFlow<List<MediaItem>>(emptyList())
    val trailerHistory: StateFlow<List<MediaItem>> = _trailerHistory.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _storageTargets = MutableStateFlow(
        listOf(StorageTarget("internal", "Internal Storage", isUsb = false, freeGb = 8.0, totalGb = 16.0))
    )
    val storageTargets: StateFlow<List<StorageTarget>> = _storageTargets.asStateFlow()

    private val _selectedStorageId = MutableStateFlow("internal")
    val selectedStorageId: StateFlow<String> = _selectedStorageId.asStateFlow()

    private val _downloadQueue = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloadQueue: StateFlow<List<DownloadItem>> = _downloadQueue.asStateFlow()

    private val _haNodes = MutableStateFlow(
        listOf(HANode("node-alpha", "Checking...", 0, "https://stardusty.net", isPrimary = true))
    )
    val haNodes: StateFlow<List<HANode>> = _haNodes.asStateFlow()

    private val _smartNextEpisode = MutableStateFlow(true)
    val smartNextEpisode: StateFlow<Boolean> = _smartNextEpisode.asStateFlow()

    private val _autoDeletePolicy = MutableStateFlow(AutoDeletePolicy.AFTER_24H)
    val autoDeletePolicy: StateFlow<AutoDeletePolicy> = _autoDeletePolicy.asStateFlow()

    private val _networkRule = MutableStateFlow(NetworkRule.WIFI_AND_ETHERNET)
    val networkRule: StateFlow<NetworkRule> = _networkRule.asStateFlow()

    private val _performanceOverride = MutableStateFlow(PerformanceOverride.AUTO)
    val performanceOverride: StateFlow<PerformanceOverride> = _performanceOverride.asStateFlow()

    private val _preferredServerId = MutableStateFlow("vidqueen_auto")
    val preferredServerId: StateFlow<String> = _preferredServerId.asStateFlow()

    fun initialize(app: StardustyTvApp) {
        appRef = app
        refreshStorageTargets()

        scope.launch {
            app.haNodeManager.haNodes.collectLatest { _haNodes.value = it }
        }

        var initialMarketLoaded = false
        scope.launch {
            app.preferencesStore.preferences.collectLatest { prefs ->
                _preferredServerId.value = prefs.preferredServerId
                _selectedStorageId.value = prefs.selectedStorageId
                _smartNextEpisode.value = prefs.smartNextEpisode
                _autoDeletePolicy.value = prefs.autoDeletePolicy
                _networkRule.value = prefs.networkRule
                _performanceOverride.value = prefs.performanceOverride
                val market = StardustyCuratedCatalog.findMarket(prefs.selectedMarketCode)
                val marketChanged = market.code != _selectedMarket.value.code
                _selectedMarket.value = market
                if (!initialMarketLoaded || marketChanged) {
                    initialMarketLoaded = true
                    refreshHomeCatalogs(forceClearCache = false)
                }
            }
        }

        scope.launch {
            app.database.watchlistDao().observeItems().collectLatest { rows ->
                _myListIds.value = rows.map { it.mediaId }.toSet()
                _myListItems.value = rows.map { row ->
                    val live = findFromStoreOrIndex(row.mediaId)
                    live ?: MediaItem(
                        id = row.mediaId,
                        imdbId = row.imdbId,
                        title = row.title,
                        type = if (row.mediaType == "SERIES") MediaType.SERIES else MediaType.MOVIE,
                        cardImageUrl = row.cardUrl,
                        posterImageUrl = row.cardUrl,
                        backgroundImageUrl = row.cardUrl
                    )
                }
            }
        }

        scope.launch {
            app.database.watchProgressDao().observeContinueWatching().collectLatest { rows ->
                _continueWatching.value = rows.map { row ->
                    val existing = findFromStoreOrIndex(row.mediaId)
                    (existing ?: MediaItem(
                        id = row.mediaId,
                        imdbId = row.imdbId,
                        title = row.title,
                        type = if (row.mediaType == "SERIES") MediaType.SERIES else MediaType.MOVIE,
                        cardImageUrl = row.cardUrl,
                        posterImageUrl = row.posterUrl,
                        backgroundImageUrl = row.cardUrl
                    )).copy(watchProgressPercent = row.progressPercent).also {
                        mediaIndex[it.id] = it
                    }
                }
                reprojectHome()
            }
        }

        scope.launch {
            app.database.watchHistoryDao().observeWatchHistory().collectLatest { rows ->
                _watchHistory.value = rows.map { row ->
                    val existing = findFromStoreOrIndex(row.mediaId)
                    existing ?: MediaItem(
                        id = row.mediaId,
                        tmdbId = row.tmdbId,
                        imdbId = row.imdbId,
                        title = row.title,
                        type = if (row.mediaType == "SERIES") MediaType.SERIES else MediaType.MOVIE,
                        rating = row.rating,
                        year = row.year,
                        genres = row.genresCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                        cardImageUrl = row.cardUrl,
                        posterImageUrl = row.posterUrl,
                        backgroundImageUrl = row.cardUrl
                    )
                }
                reprojectHome()
            }
        }

        scope.launch {
            app.database.trailerHistoryDao().observeTrailerHistory().collectLatest { rows ->
                _trailerHistory.value = rows.map { row ->
                    val existing = findFromStoreOrIndex(row.mediaId)
                    existing ?: MediaItem(
                        id = row.mediaId,
                        tmdbId = row.tmdbId,
                        imdbId = row.imdbId,
                        title = row.title,
                        type = if (row.mediaType == "SERIES") MediaType.SERIES else MediaType.MOVIE,
                        rating = row.rating,
                        year = row.year,
                        cardImageUrl = row.cardUrl,
                        posterImageUrl = row.posterUrl,
                        backgroundImageUrl = row.cardUrl
                    )
                }
            }
        }

        scope.launch {
            app.database.recentSearchDao().observeRecentSearches().collectLatest {
                _recentSearches.value = it
            }
        }

        scope.launch {
            app.database.downloadDao().observeAllJobs().collectLatest { jobs ->
                _downloadQueue.value = jobs.map { it.toDomain() }
                reprojectHome()
            }
        }
    }

    fun refreshStorageTargets() {
        val app = appRef ?: return
        _storageTargets.value = StorageDiscovery.discoverStorageRoots(app).map { it.first }
    }

    private fun computeUserFavoriteGenres(): List<String> {
        val genres = (_myListItems.value + _watchHistory.value)
            .flatMap { it.genres }
            .distinctBy { it.lowercase() }
        return genres.ifEmpty { CatalogNormalization.DEFAULT_FAVORITE_GENRES }
    }

    fun refreshHomeCatalogs(forceClearCache: Boolean = true) {
        val app = appRef ?: return
        catalogStreamJob?.cancel()
        loadMoreJob?.cancel()
        refreshSeed = Random.nextLong()
        _currentPage.value = 1
        _isLoadingMore.value = false
        if (forceClearCache) {
            app.catalogClient.clearSessionCache()
        }
        catalogStore.clear()
        _catalogItems.value = emptyList()
        _homeHeroItems.value = emptyList()
        _homeShelves.value = emptyList()

        catalogStreamJob = scope.launch {
            _isHomeLoading.value = true
            runCatching {
                app.catalogClient.streamCatalogPage(
                    page = 1,
                    marketCode = _selectedMarket.value.code,
                    favoriteGenres = computeUserFavoriteGenres(),
                    store = catalogStore
                ).collectLatest { snapshot ->
                    applyCatalogSnapshot(snapshot)
                }
            }
            _isHomeLoading.value = false
            // Auto-retry once if cold start produced 0 items (e.g. network just came up)
            if (_catalogItems.value.isEmpty()) {
                kotlinx.coroutines.delay(2_000L)
                if (_catalogItems.value.isEmpty()) {
                    _isHomeLoading.value = true
                    runCatching {
                        app.catalogClient.streamCatalogPage(
                            page = 1,
                            marketCode = _selectedMarket.value.code,
                            favoriteGenres = computeUserFavoriteGenres(),
                            store = catalogStore
                        ).collectLatest { snapshot ->
                            applyCatalogSnapshot(snapshot)
                        }
                    }
                    _isHomeLoading.value = false
                }
            }
        }
    }

    fun loadMoreCatalog() {
        val app = appRef ?: return
        val now = System.currentTimeMillis()
        if (_isLoadingMore.value || _isHomeLoading.value) return
        if (now - lastLoadMoreMs < 900L) return
        val nextPage = _currentPage.value + 1
        if (nextPage > 250) return

        lastLoadMoreMs = now
        _isLoadingMore.value = true
        loadMoreJob = scope.launch {
            runCatching {
                app.catalogClient.streamCatalogPage(
                    page = nextPage,
                    marketCode = _selectedMarket.value.code,
                    favoriteGenres = computeUserFavoriteGenres(),
                    store = catalogStore
                ).collectLatest { snapshot ->
                    applyCatalogSnapshot(snapshot)
                }
                _currentPage.value = nextPage
            }
            _isLoadingMore.value = false
        }
    }

    fun selectMarketRegion(codeOrName: String) {
        val market = StardustyCuratedCatalog.findMarket(codeOrName)
        if (market.code == _selectedMarket.value.code) return
        _selectedMarket.value = market
        scope.launch { appRef?.preferencesStore?.setSelectedMarketCode(market.code) }
        refreshHomeCatalogs(forceClearCache = false)
    }

    private fun applyCatalogSnapshot(snapshot: List<MediaItem>) {
        snapshot.forEach { mediaIndex[it.id] = it }
        _catalogItems.value = snapshot
        reprojectHome(snapshot)
    }

    private fun reprojectHome(snapshot: List<MediaItem> = _catalogItems.value) {
        val downloadedMedia = _downloadQueue.value
            .filter { it.status == DownloadStatus.READY }
            .map { it.mediaId }
            .distinct()
            .map { findMediaById(it).copy(isDownloaded = true) }

        val seed = refreshSeed
        _homeHeroItems.value = CatalogProjector.buildHomeHero(snapshot, seed)
        _homeShelves.value = CatalogProjector.buildHomeShelves(
            allItems = snapshot,
            continueWatching = _continueWatching.value,
            downloadedMedia = downloadedMedia,
            watchHistory = _watchHistory.value,
            marketCode = _selectedMarket.value.code,
            refreshSeed = seed
        )
    }

    fun filterByService(service: OttPlatformItem): List<MediaItem> =
        CatalogProjector.filterByOttService(service.id, _catalogItems.value)

    fun filterByStudio(studio: StudioItem): List<MediaItem> =
        CatalogProjector.filterByStudio(studio, _catalogItems.value)

    suspend fun searchCatalog(
        query: String,
        typeFilter: String = "all",
        genreFilter: String = "All",
        sort: SearchSortOption = SearchSortOption.RELEVANCE
    ): List<MediaItem> {
        val app = appRef
        val remote = if (query.trim().length >= 2 && app != null) {
            val res = app.catalogClient.search(query, computeUserFavoriteGenres())
            if (res.isNotEmpty()) {
                catalogStore.ingest(res)
                applyCatalogSnapshot(catalogStore.snapshot())
            }
            res
        } else {
            emptyList()
        }

        val readyDownloadedIds = _downloadQueue.value
            .filter { it.status == DownloadStatus.READY }
            .map { it.mediaId }
            .toSet()

        return CatalogProjector.rankSearchResults(
            query = query,
            remoteItems = remote,
            localCatalog = _catalogItems.value,
            typeFilter = typeFilter,
            genreFilter = genreFilter,
            sort = sort,
            downloadedIds = readyDownloadedIds
        ).also { list ->
            list.forEach { mediaIndex[it.id] = it }
        }
    }

    fun recordRecentSearch(query: String) {
        val app = appRef ?: return
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        scope.launch { app.database.recentSearchDao().record(trimmed) }
    }

    fun clearRecentSearches() {
        val app = appRef ?: return
        scope.launch { app.database.recentSearchDao().clear() }
    }

    suspend fun loadTitleLogo(item: MediaItem): String? {
        if (!item.isRealTmdb) return item.logoUrl.takeIf { it.isNotBlank() }
        if (item.logoUrl.isNotBlank()) return item.logoUrl
        val app = appRef ?: return null
        val typeStr = if (item.type == MediaType.SERIES) "tv" else "movie"
        val logo = runCatching { app.stardustyApi.getTitleLogo(typeStr, item.tmdbId) }.getOrNull()
        if (!logo.isNullOrBlank()) {
            val updated = item.copy(logoUrl = logo)
            mediaIndex[updated.id] = updated
        }
        return logo
    }

    suspend fun loadFullDetail(mediaId: Long): MediaItem {
        val current = findMediaById(mediaId)
        val app = appRef ?: return current
        val enriched = app.catalogClient.fetchFullDetail(current)
        val logoUrl = if (enriched.isRealTmdb && enriched.logoUrl.isBlank()) {
            val typeStr = if (enriched.type == MediaType.SERIES) "tv" else "movie"
            runCatching { app.stardustyApi.getTitleLogo(typeStr, enriched.tmdbId) }.getOrNull().orEmpty()
        } else {
            enriched.logoUrl
        }
        val finalItem = enriched.copy(logoUrl = logoUrl)
        mediaIndex[finalItem.id] = finalItem

        scope.launch {
            app.stardustyApi.prewarmStream(
                type = if (finalItem.type == MediaType.SERIES) "tv" else "movie",
                imdbId = finalItem.imdbId,
                tmdbId = finalItem.tmdbId,
                season = 1,
                episode = 1,
                title = finalItem.title,
                server = _preferredServerId.value
            )
        }
        return finalItem
    }

    suspend fun loadSeasonEpisodes(item: MediaItem, seasonNumber: Int): MediaItem {
        val app = appRef ?: return item
        val fetched = app.catalogClient.fetchSeasonEpisodes(item, seasonNumber)
        if (fetched.isEmpty()) return item
        val merged = (item.episodes.filter { it.seasonNumber != seasonNumber } + fetched)
            .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
        val updated = item.copy(episodes = merged)
        mediaIndex[updated.id] = updated
        return updated
    }

    suspend fun resolveTrailerKey(item: MediaItem): String? {
        val app = appRef ?: return null
        val typeStr = if (item.type == MediaType.SERIES) "tv" else "movie"
        val key = app.stardustyApi.getTrailerKey(typeStr, item.tmdbId, item.title)
        if (!key.isNullOrBlank()) {
            scope.launch {
                app.database.trailerHistoryDao().upsert(
                    TrailerHistoryEntity(
                        mediaId = item.id,
                        title = item.title,
                        imdbId = item.imdbId,
                        tmdbId = item.tmdbId,
                        mediaType = item.type.name,
                        posterUrl = item.posterImageUrl,
                        cardUrl = item.cardImageUrl,
                        rating = item.rating,
                        year = item.year,
                        youtubeKey = key,
                        watchedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        return key
    }

    suspend fun healBrokenImage(item: MediaItem): MediaItem {
        val app = appRef ?: return item
        val healed = app.catalogClient.healBrokenImage(item)
        if (healed != item) {
            mediaIndex[healed.id] = healed
            catalogStore.ingest(listOf(healed))
            applyCatalogSnapshot(catalogStore.snapshot())
        }
        return healed
    }

    fun prewarmFocusedItem(item: MediaItem) {
        val app = appRef ?: return
        scope.launch {
            app.stardustyApi.prewarmStream(
                type = if (item.type == MediaType.SERIES) "tv" else "movie",
                imdbId = item.imdbId,
                tmdbId = item.tmdbId,
                season = 1,
                episode = 1,
                title = item.title,
                server = _preferredServerId.value
            )
        }
    }

    suspend fun resolvePlaybackBundle(
        item: MediaItem,
        season: Int = 1,
        episode: Int = 1,
        serverId: String = _preferredServerId.value
    ): ResolvedPlaybackBundle {
        val app = appRef ?: return ResolvedPlaybackBundle(
            isOffline = false,
            unavailableReason = "App not initialized"
        )
        val dao = app.database
        val progress = dao.watchProgressDao().getProgress(item.id)
        val resumeMs = if (progress != null && progress.seasonNumber == season && progress.episodeNumber == episode) {
            progress.positionMs
        } else 0L

        val completed = dao.downloadDao().getCompletedJob(item.id, season, episode)
        if (completed != null) {
            val localSubs = dao.downloadDao().getSubtitlesForJob(completed.jobId)
                .associate { it.label to it.localVttPath }
            return ResolvedPlaybackBundle(
                isOffline = true,
                offlineJobId = completed.jobId,
                primaryStreamUrl = app.stardustyApi.resolveMediaUrl(completed.sourceUrl),
                activeServer = completed.serverId,
                localSubtitlePaths = localSubs,
                resumePositionMs = resumeMs
            )
        }

        val typeStr = if (item.type == MediaType.SERIES) "tv" else "movie"
        return coroutineScope {
            val streamDeferred = async {
                runCatching {
                    app.stardustyApi.resolveStream(
                        type = typeStr,
                        imdbId = item.imdbId,
                        tmdbId = item.tmdbId,
                        season = season,
                        episode = episode,
                        title = item.title,
                        category = item.category,
                        server = serverId
                    )
                }.getOrNull()
            }
            val subsDeferred = async {
                runCatching {
                    app.stardustyApi.getSubtitles(typeStr, item.imdbId, item.tmdbId, season, episode)
                }.getOrNull()
            }

            val streamResp = streamDeferred.await()
            if (streamResp == null) {
                return@coroutineScope ResolvedPlaybackBundle(
                    isOffline = false,
                    unavailableReason = "Unable to reach Stardusty streaming node. Check connection or switch server."
                )
            }
            if (!streamResp.unavailableReason.isNullOrBlank()) {
                return@coroutineScope ResolvedPlaybackBundle(
                    isOffline = false,
                    unavailableReason = streamResp.unavailableReason
                )
            }

            val allProxied = streamResp.proxiedStreams.map { app.stardustyApi.resolveMediaUrl(it) }
            val primary = allProxied.firstOrNull().orEmpty()
            if (primary.isBlank()) {
                return@coroutineScope ResolvedPlaybackBundle(
                    isOffline = false,
                    unavailableReason = "No playable streams returned by ${streamResp.activeServer}."
                )
            }

            val dubResp = runCatching {
                app.stardustyApi.getDubLanguages(
                    type = typeStr,
                    imdbId = item.imdbId,
                    tmdbId = item.tmdbId,
                    season = season,
                    episode = episode,
                    title = item.title,
                    existingStreams = streamResp.streams
                )
            }.getOrNull()

            val mergedDubs = (streamResp.dubTracks + (dubResp?.dubTracks ?: emptyList()))
                .distinctBy { "${it.lang}:${it.provider}" }
            val mergedSubs = (streamResp.subtitles + (subsDeferred.await()?.subtitles ?: emptyList()))
                .distinctBy { it.url }

            ResolvedPlaybackBundle(
                isOffline = false,
                primaryStreamUrl = primary,
                fallbackStreamUrls = allProxied.drop(1),
                activeServer = streamResp.activeServer,
                dubTracks = mergedDubs,
                subtitles = mergedSubs,
                resumePositionMs = resumeMs
            )
        }
    }

    suspend fun resolveDubStreamUrl(
        item: MediaItem,
        season: Int,
        episode: Int,
        langCode: String
    ): String? {
        val app = appRef ?: return null
        val typeStr = if (item.type == MediaType.SERIES) "tv" else "movie"
        val resp = runCatching {
            app.stardustyApi.resolveDub(
                type = typeStr,
                imdbId = item.imdbId,
                tmdbId = item.tmdbId,
                season = season,
                episode = episode,
                title = item.title,
                lang = langCode
            )
        }.getOrNull() ?: return null
        val first = resp.proxiedStreams.firstOrNull() ?: resp.dubTracks.firstOrNull()?.streamUrl ?: return null
        return app.stardustyApi.resolveMediaUrl(first)
    }

    fun saveWatchProgress(
        item: MediaItem,
        season: Int,
        episode: Int,
        positionMs: Long,
        durationMs: Long
    ) {
        val app = appRef ?: return
        if (durationMs <= 0L) return
        val pct = ((positionMs * 100L) / durationMs).toInt().coerceIn(0, 100)
        scope.launch {
            app.database.watchProgressDao().upsert(
                WatchProgressEntity(
                    mediaId = item.id,
                    title = item.title,
                    imdbId = item.imdbId,
                    mediaType = item.type.name,
                    posterUrl = item.posterImageUrl,
                    cardUrl = item.cardImageUrl,
                    seasonNumber = season,
                    episodeNumber = episode,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    progressPercent = pct,
                    updatedAt = System.currentTimeMillis()
                )
            )
            app.database.watchHistoryDao().upsert(
                WatchHistoryEntity(
                    mediaId = item.id,
                    title = item.title,
                    imdbId = item.imdbId,
                    tmdbId = item.tmdbId,
                    mediaType = item.type.name,
                    posterUrl = item.posterImageUrl,
                    cardUrl = item.cardImageUrl,
                    rating = item.rating,
                    year = item.year,
                    genresCsv = item.genres.joinToString(","),
                    watchedAt = System.currentTimeMillis()
                )
            )
            if (_smartNextEpisode.value && pct >= 70 && item.type == MediaType.SERIES) {
                val nextEp = item.episodes.firstOrNull {
                    it.seasonNumber == season && it.episodeNumber == episode + 1
                }
                if (nextEp != null) {
                    val already = app.database.downloadDao().getCompletedJob(item.id, season, nextEp.episodeNumber)
                    val jobId = "dl_${item.id}_s${season}_e${nextEp.episodeNumber}"
                    if (already == null && app.database.downloadDao().getJob(jobId) == null) {
                        enqueueEpisodesDownload(
                            item = item,
                            episodes = listOf(nextEp),
                            qualityHeight = 1080,
                            qualityLabel = "1080p Full HD",
                            audioLang = "en",
                            audioLabel = "Original",
                            selectedSubLangs = setOf("en"),
                            serverId = _preferredServerId.value,
                            storageId = _selectedStorageId.value,
                            autoDownloaded = true
                        )
                    }
                }
            }
        }
    }

    fun enqueueEpisodesDownload(
        item: MediaItem,
        episodes: List<Episode>?,
        qualityHeight: Int,
        qualityLabel: String,
        audioLang: String,
        audioLabel: String,
        selectedSubLangs: Set<String>,
        serverId: String,
        storageId: String,
        autoDownloaded: Boolean = false
    ) {
        val app = appRef ?: return
        val storage = _storageTargets.value.firstOrNull { it.id == storageId }
            ?: _storageTargets.value.first()
        scope.launch {
            val targets = episodes?.takeIf { it.isNotEmpty() } ?: listOf(
                Episode(0, 1, 1, "Full Movie", item.duration, thumbnailUrl = item.cardImageUrl)
            )
            val typeStr = if (item.type == MediaType.SERIES) "tv" else "movie"

            targets.forEach { ep ->
                val resolved = runCatching {
                    app.stardustyApi.resolveStream(
                        type = typeStr,
                        imdbId = item.imdbId,
                        tmdbId = item.tmdbId,
                        season = ep.seasonNumber,
                        episode = ep.episodeNumber,
                        title = item.title,
                        category = item.category,
                        server = serverId
                    )
                }.getOrNull()

                val chosenUrl = when (qualityHeight) {
                    2160 -> resolved?.qualitySources?.q2160
                    1080 -> resolved?.qualitySources?.q1080
                    720 -> resolved?.qualitySources?.q720
                    480 -> resolved?.qualitySources?.q480
                    else -> null
                } ?: resolved?.proxiedStreams?.firstOrNull().orEmpty()

                val jobId = "dl_${item.id}_s${ep.seasonNumber}_e${ep.episodeNumber}"
                val titleDisplay = if (item.type == MediaType.SERIES) {
                    "${item.title} · S${ep.seasonNumber}:E${ep.episodeNumber}"
                } else {
                    item.title
                }
                val job = DownloadJobEntity(
                    jobId = jobId,
                    mediaId = item.id,
                    mediaType = item.type.name,
                    imdbId = item.imdbId,
                    tmdbId = item.tmdbId,
                    title = titleDisplay,
                    subtitle = ep.title,
                    season = ep.seasonNumber,
                    episode = ep.episodeNumber,
                    thumbnailUrl = ep.thumbnailUrl.ifBlank { item.cardImageUrl },
                    serverId = serverId,
                    qualityHeight = qualityHeight,
                    qualityLabel = qualityLabel,
                    audioLang = audioLang,
                    audioLabel = audioLabel,
                    subtitlesSummary = selectedSubLangs.joinToString(", ").ifBlank { "None" },
                    sourceUrl = chosenUrl,
                    storageRootId = storage.id,
                    storageLabel = storage.label,
                    status = if (chosenUrl.isBlank()) "FAILED" else "DOWNLOADING",
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    downloadSpeed = if (chosenUrl.isBlank()) "No Stream" else "Queued",
                    priorityOrder = 0,
                    autoDownloaded = autoDownloaded,
                    watchedCompletedAt = null,
                    createdAt = System.currentTimeMillis()
                )
                val subsToSave = resolved?.subtitles
                    ?.filter { it.lang.lowercase() in selectedSubLangs.map { s -> s.lowercase() } }
                    ?.map { Triple(it.lang, it.label, it.url) }
                    .orEmpty()

                StardustyDownloadRuntime.enqueueJob(app, job, subsToSave)
            }
        }
    }

    suspend fun fetchDownloadOptionsForMedia(
        item: MediaItem,
        season: Int = 1,
        episode: Int = 1
    ): Pair<List<DubTrack>, List<SubtitleTrack>> {
        val bundle = resolvePlaybackBundle(item, season, episode, preferredServerId.value)
        val liveDubs = bundle.dubTracks.map { dto ->
            DubTrack(
                langCode = dto.lang.ifBlank { "en" },
                langName = dto.languageName.ifBlank { dto.label.ifBlank { dto.lang.uppercase() } },
                providerName = dto.sourceType,
                isEmbeddedHls = dto.sourceType.contains("hls", ignoreCase = true)
            )
        }.distinctBy { it.langCode }
        val finalDubs = if (liveDubs.isNotEmpty()) {
            liveDubs
        } else {
            listOf(DubTrack("default", "Original Audio (Default)", "Embedded HLS", isEmbeddedHls = true))
        }
        val liveSubs = bundle.subtitles
            .filter { it.lang.isNotBlank() }
            .distinctBy { it.lang.lowercase() }
            .map { dto ->
                SubtitleTrack(
                    langCode = dto.lang,
                    langName = dto.label.ifBlank { dto.lang.uppercase() }
                )
            }
        return finalDubs to liveSubs
    }

    private fun findFromStoreOrIndex(id: Long): MediaItem? =
        mediaIndex[id] ?: _catalogItems.value.firstOrNull { it.id == id }

    fun findMediaById(id: Long): MediaItem =
        findFromStoreOrIndex(id)
            ?: MediaItem(
                id = id,
                title = "Loading...",
                type = MediaType.MOVIE,
                rating = "-",
                year = "",
                duration = "",
                ageRating = "",
                genres = emptyList(),
                synopsis = "",
                cardImageUrl = "",
                posterImageUrl = "",
                backgroundImageUrl = ""
            )

    fun registerMediaItems(items: List<MediaItem>) {
        items.forEach { mediaIndex[it.id] = it }
    }

    fun toggleMyList(mediaId: Long) {
        val app = appRef ?: return
        val item = findMediaById(mediaId)
        scope.launch {
            val dao = app.database.watchlistDao()
            if (dao.isSaved(mediaId)) {
                dao.delete(mediaId)
            } else {
                dao.insert(
                    WatchlistEntity(
                        mediaId = item.id,
                        title = item.title,
                        imdbId = item.imdbId,
                        mediaType = item.type.name,
                        cardUrl = item.cardImageUrl,
                        addedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun setPreferredServer(serverId: String) {
        scope.launch { appRef?.preferencesStore?.setPreferredServer(serverId) }
    }

    @OptIn(UnstableApi::class)
    fun togglePauseItem(jobId: String) {
        val app = appRef ?: return
        scope.launch {
            val job = app.database.downloadDao().getJob(jobId) ?: return@launch
            val pause = job.status == "DOWNLOADING"
            DownloadService.sendSetStopReason(
                app,
                StardustyDownloadService::class.java,
                jobId,
                if (pause) 1 else 0,
                false
            )
            app.database.downloadDao().updateProgress(
                jobId = jobId,
                status = if (pause) "PAUSED" else "DOWNLOADING",
                progress = job.progressPercent,
                downloaded = job.downloadedBytes,
                total = job.totalBytes,
                speed = if (pause) "Paused" else "Resuming"
            )
        }
    }

    fun moveToTop(jobId: String) {
        val app = appRef ?: return
        scope.launch {
            app.database.downloadDao().updatePriority(jobId, (System.currentTimeMillis() / 1000L).toInt())
        }
    }

    @OptIn(UnstableApi::class)
    fun cancelOrDeleteDownload(jobId: String) {
        val app = appRef ?: return
        scope.launch {
            DownloadService.sendRemoveDownload(app, StardustyDownloadService::class.java, jobId, false)
            app.database.downloadDao().deleteJob(jobId)
        }
    }

    @OptIn(UnstableApi::class)
    fun togglePauseAll() {
        val app = appRef ?: return
        val anyDownloading = _downloadQueue.value.any { it.status == DownloadStatus.DOWNLOADING }
        if (anyDownloading) {
            DownloadService.sendPauseDownloads(app, StardustyDownloadService::class.java, false)
        } else {
            DownloadService.sendResumeDownloads(app, StardustyDownloadService::class.java, false)
        }
    }

    fun cleanWatchedDownloads() {
        val app = appRef ?: return
        scope.launch { app.database.downloadDao().deleteWatched() }
    }

    fun ejectUsbStorage() {
        _storageTargets.update { list ->
            list.map { if (it.isUsb) it.copy(isMounted = false) else it }
        }
        if (_selectedStorageId.value.startsWith("usb")) {
            scope.launch { appRef?.preferencesStore?.setSelectedStorage("internal") }
        }
    }

    fun testHANodesHealth() {
        val app = appRef ?: return
        scope.launch {
            app.haNodeManager.fetchRemoteConfigIfNeeded(force = true)
            app.haNodeManager.probeAllNodes()
        }
    }

    fun toggleSmartNextEpisode() {
        val next = !_smartNextEpisode.value
        scope.launch { appRef?.preferencesStore?.setSmartNextEpisode(next) }
    }

    fun cycleAutoDeletePolicy() {
        val values = AutoDeletePolicy.entries
        val next = values[(values.indexOf(_autoDeletePolicy.value) + 1) % values.size]
        scope.launch { appRef?.preferencesStore?.setAutoDeletePolicy(next) }
    }

    fun cycleNetworkRule() {
        val values = NetworkRule.entries
        val next = values[(values.indexOf(_networkRule.value) + 1) % values.size]
        scope.launch { appRef?.preferencesStore?.setNetworkRule(next) }
    }

    fun cycleDefaultStorage() {
        val mounted = _storageTargets.value.filter { it.isMounted }
        if (mounted.isEmpty()) return
        val idx = mounted.indexOfFirst { it.id == _selectedStorageId.value }
        val next = mounted[(idx + 1) % mounted.size]
        scope.launch { appRef?.preferencesStore?.setSelectedStorage(next.id) }
    }

    fun cyclePerformanceOverride() {
        val values = PerformanceOverride.entries
        val next = values[(values.indexOf(_performanceOverride.value) + 1) % values.size]
        scope.launch { appRef?.preferencesStore?.setPerformanceOverride(next) }
    }

    fun resolveEffectiveTier(detected: DeviceTier): DeviceTier = when (_performanceOverride.value) {
        PerformanceOverride.AUTO -> detected
        PerformanceOverride.FORCE_LOW_RAM -> DeviceTier.LOW_RAM
        PerformanceOverride.FORCE_HIGH_QUALITY -> DeviceTier.FLAGSHIP
    }

    private fun DownloadJobEntity.toDomain(): DownloadItem {
        val dlMb = downloadedBytes / (1024 * 1024)
        val totMb = totalBytes / (1024 * 1024)
        val sizeStr = if (totMb > 0) "$dlMb / $totMb MB" else if (dlMb > 0) "$dlMb MB" else qualityLabel
        return DownloadItem(
            id = jobId,
            mediaId = mediaId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            quality = qualityLabel,
            audioDub = audioLabel,
            subtitlesSummary = subtitlesSummary,
            storageTarget = storageLabel,
            progressPercent = progressPercent,
            sizeFormatted = sizeStr,
            downloadSpeed = downloadSpeed,
            status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.DOWNLOADING)
        )
    }
}
