package com.awsomeone.just_in_time_stream.repository

import android.annotation.SuppressLint
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadService
import com.awsomeone.just_in_time_stream.StardustyTvApp
import com.awsomeone.just_in_time_stream.core.database.DownloadJobEntity
import com.awsomeone.just_in_time_stream.core.database.WatchProgressEntity
import com.awsomeone.just_in_time_stream.core.database.WatchlistEntity
import com.awsomeone.just_in_time_stream.core.media.download.StardustyDownloadRuntime
import com.awsomeone.just_in_time_stream.core.media.download.StardustyDownloadService
import com.awsomeone.just_in_time_stream.core.media.download.StorageDiscovery
import com.awsomeone.just_in_time_stream.core.model.DeviceTier
import com.awsomeone.just_in_time_stream.core.model.PerformanceOverride
import com.awsomeone.just_in_time_stream.core.network.api.DubTrackDto
import com.awsomeone.just_in_time_stream.core.network.api.HomeCatalogBundle
import com.awsomeone.just_in_time_stream.core.network.api.OttPlatformItem
import com.awsomeone.just_in_time_stream.core.network.api.ResolveStreamResponse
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

    val dune = MediaItem(
        id = 693134,
        tmdbId = 693134,
        imdbId = "tt15239678",
        title = "Dune: Part Two",
        type = MediaType.MOVIE,
        rating = "8.6",
        year = "2024",
        duration = "2h 46m",
        ageRating = "PG-13",
        genres = listOf("Sci-Fi", "Adventure", "Drama"),
        synopsis = "Paul Atreides unites with Chani and the Fremen while on a warpath of revenge against the conspirators who destroyed his family.",
        cardImageUrl = "https://stardusty.net/api/img?url=https%3A%2F%2Fimage.tmdb.org%2Ft%2Fp%2Fw780%2FxOMo8BRK7PfcJv9JCnx7s5hj0PX.jpg",
        posterImageUrl = "https://stardusty.net/api/img?url=https%3A%2F%2Fimage.tmdb.org%2Ft%2Fp%2Fw500%2F1pdfLvkbY9ohJlCjQH2CZjjYVvJ.jpg",
        backgroundImageUrl = "https://stardusty.net/api/img?url=https%3A%2F%2Fimage.tmdb.org%2Ft%2Fp%2Fw1280%2FxOMo8BRK7PfcJv9JCnx7s5hj0PX.jpg",
        has4K = true,
        hasHindiDub = true
    )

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

    // --- Live StateFlows ---
    private val _homeCatalog = MutableStateFlow(
        HomeCatalogBundle(
            heroItems = StardustyCuratedCatalog.heroItems,
            top10Today = StardustyCuratedCatalog.allCurated.take(10),
            popularMovies = StardustyCuratedCatalog.allCurated.filter { it.type == MediaType.MOVIE },
            topRatedSeries = StardustyCuratedCatalog.allCurated.filter { it.type == MediaType.SERIES },
            newIn4K = StardustyCuratedCatalog.allCurated.filter { it.has4K },
            newReleases = StardustyCuratedCatalog.bollywoodItems.take(6),
            bollywood = StardustyCuratedCatalog.bollywoodItems,
            pakistani = StardustyCuratedCatalog.pakistaniItems,
            kdrama = StardustyCuratedCatalog.kdramaAndGlobal4K.filter { it.genres.contains("K-Drama") },
            allTitles = StardustyCuratedCatalog.allCurated
        )
    )
    val homeCatalog: StateFlow<HomeCatalogBundle> = _homeCatalog.asStateFlow()

    private val _selectedRegion = MutableStateFlow("Global")
    val selectedRegion: StateFlow<String> = _selectedRegion.asStateFlow()

    private var catalogStreamJob: kotlinx.coroutines.Job? = null

    private val _isHomeLoading = MutableStateFlow(true)
    val isHomeLoading: StateFlow<Boolean> = _isHomeLoading.asStateFlow()

    private val _continueWatching = MutableStateFlow<List<MediaItem>>(emptyList())
    val continueWatching: StateFlow<List<MediaItem>> = _continueWatching.asStateFlow()

    private val _myListIds = MutableStateFlow<Set<Long>>(emptySet())
    val myListIds: StateFlow<Set<Long>> = _myListIds.asStateFlow()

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
        mediaIndex[dune.id] = dune
        StardustyCuratedCatalog.allCurated.forEach { mediaIndex[it.id] = it }
        refreshStorageTargets()

        // Observe HA Nodes
        scope.launch {
            app.haNodeManager.haNodes.collectLatest { _haNodes.value = it }
        }

        // Observe DataStore Preferences
        scope.launch {
            app.preferencesStore.preferences.collectLatest { prefs ->
                _preferredServerId.value = prefs.preferredServerId
                _selectedStorageId.value = prefs.selectedStorageId
                _smartNextEpisode.value = prefs.smartNextEpisode
                _autoDeletePolicy.value = prefs.autoDeletePolicy
                _networkRule.value = prefs.networkRule
                _performanceOverride.value = prefs.performanceOverride
            }
        }

        // Observe Room Watchlist
        scope.launch {
            app.database.watchlistDao().observeIds().collectLatest { ids ->
                _myListIds.value = ids.toSet()
            }
        }

        // Observe Room Watch Progress (Continue Watching)
        scope.launch {
            app.database.watchProgressDao().observeContinueWatching().collectLatest { rows ->
                _continueWatching.value = rows.map { row ->
                    val existing = mediaIndex[row.mediaId]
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
            }
        }

        // Observe Room Download Jobs
        scope.launch {
            app.database.downloadDao().observeAllJobs().collectLatest { jobs ->
                _downloadQueue.value = jobs.map { it.toDomain() }
            }
        }

        // Fetch live catalogs on startup
        refreshHomeCatalogs()
    }

    fun refreshStorageTargets() {
        val app = appRef ?: return
        _storageTargets.value = StorageDiscovery.discoverStorageRoots(app).map { it.first }
    }

    fun refreshHomeCatalogs() {
        val app = appRef ?: return
        catalogStreamJob?.cancel()
        catalogStreamJob = scope.launch {
            _isHomeLoading.value = true
            runCatching {
                app.catalogClient.streamHomeCatalogs(_selectedRegion.value).collectLatest { bundle ->
                    bundle.allTitles.forEach { mediaIndex[it.id] = it }
                    _homeCatalog.value = bundle
                }
            }
            _isHomeLoading.value = false
        }
    }

    fun cycleRegion() {
        val regions = StardustyCuratedCatalog.regionOptions
        val next = regions[(regions.indexOf(_selectedRegion.value) + 1) % regions.size]
        _selectedRegion.value = next
        refreshHomeCatalogs()
    }

    fun filterByService(service: OttPlatformItem): List<MediaItem> {
        val all = _homeCatalog.value.allTitles
        val matched = all.filter { item ->
            service.matchKeywords.any { kw -> item.title.contains(kw, ignoreCase = true) } ||
                item.genres.any { g -> service.matchGenres.any { mg -> g.equals(mg, ignoreCase = true) } }
        }
        return matched.ifEmpty { all.take(12) }
    }

    fun filterByStudio(studio: StudioItem): List<MediaItem> {
        val all = _homeCatalog.value.allTitles
        val matched = all.filter { item ->
            studio.matchKeywords.any { kw -> item.title.contains(kw, ignoreCase = true) } ||
                item.genres.any { g -> studio.matchGenres.any { mg -> g.equals(mg, ignoreCase = true) } }
        }
        return matched.ifEmpty { all.take(12) }
    }

    suspend fun searchRemote(query: String, categoryFilter: String): List<MediaItem> {
        val app = appRef
        val base = if (query.isNotBlank() && app != null) {
            val remote = app.catalogClient.search(query)
            remote.forEach { mediaIndex[it.id] = it }
            remote
        } else {
            val b = _homeCatalog.value
            b.allTitles.ifEmpty {
                (b.popularMovies + b.topRatedSeries + b.anime + b.bollywood).distinctBy { it.id }
            }
        }

        return base.filter { item ->
            val matchesCategory = when (categoryFilter.uppercase()) {
                "ALL" -> true
                "MOVIES" -> item.type == MediaType.MOVIE
                "SERIES" -> item.type == MediaType.SERIES
                "BOLLYWOOD" -> item.genres.any { it.equals("Bollywood", ignoreCase = true) }
                "ANIME" -> item.genres.any { it.equals("Anime", ignoreCase = true) }
                "DOWNLOADED ONLY" -> _downloadQueue.value.any { it.mediaId == item.id && it.status == DownloadStatus.READY }
                else -> true
            }
            matchesCategory
        }
    }

    suspend fun loadFullDetail(mediaId: Long): MediaItem {
        val current = findMediaById(mediaId)
        val app = appRef ?: return current
        val enriched = app.catalogClient.fetchFullDetail(current)
        val logoUrl = if (enriched.tmdbId in 1 until 90_000_000 && enriched.logoUrl.isBlank()) {
            val typeStr = if (enriched.type == MediaType.SERIES) "tv" else "movie"
            runCatching { app.stardustyApi.getTitleLogo(typeStr, enriched.tmdbId) }.getOrNull().orEmpty()
        } else {
            enriched.logoUrl
        }
        val finalItem = enriched.copy(logoUrl = logoUrl)
        mediaIndex[finalItem.id] = finalItem

        // Background prewarm S1:E1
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

        // 1. Check Offline Vault first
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

        // 2. Resolve live streams + dubs + subtitles via Stardusty Express API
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
            // Smart Next-Episode Auto-Download at 70%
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

    fun findMediaById(id: Long): MediaItem = mediaIndex[id] ?: dune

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
