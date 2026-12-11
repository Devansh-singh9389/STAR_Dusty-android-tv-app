package com.awsomeone.just_in_time_stream.core.network.api

import android.util.Log
import com.awsomeone.just_in_time_stream.BuildConfig
import com.awsomeone.just_in_time_stream.core.network.await
import com.awsomeone.just_in_time_stream.model.Episode
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.dnsoverhttps.DnsOverHttps
import java.io.IOException
import java.io.InterruptedIOException
import java.net.InetAddress
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Live multi-provider Catalog Engine matching Stardusty's Obsidian spec:
 * 1) Stardusty Backend (/api/catalog/updates, 6.5s timeout, 1 retry)
 * 2) TMDB API v3 (4-key mirror rotation, 4.5s timeout; 4.0s for TV/images)
 * 3) Stremio Cinemeta (6.5s catalog, 4.5s search/meta, 1 retry)
 * 4) Kitsu Anime (6.5s, 1 retry)
 *
 * Strictly zero static seed or persistent disk catalog cache.
 * Uses in-memory session Task Cache (20-min TTL) + in-flight deduplication.
 */
class CatalogMetadataClient(
    private val http: OkHttpClient,
    private val stardustyApi: StardustyApiService,
    private val json: Json,
    private val tmdbBaseUrl: String = "https://api.themoviedb.org/3",
    private val cinemetaBaseUrl: String = "https://v3-cinemeta.strem.io",
    private val kitsuBaseUrl: String = "https://anime-kitsu.strem.fun",
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val todayProvider: () -> String = { LocalDate.now().toString() }
) {
    private data class CachedTask(
        val items: List<MediaItem>,
        val timestampMs: Long
    )

    private data class FetchTask(
        val id: String,
        val tier: Int,
        val block: suspend (List<String>) -> List<MediaItem>
    )

    private val tmdbFallbackKeys = listOfNotNull(
        BuildConfig.TMDB_API_KEY.takeIf { it.isNotBlank() },
        "e9e9d8da18ae29fc430845952232787c",
        "4113f36a348e6522c4293fe52a222896",
        "8265bd1679663a7ea12ac168da84d2e8"
    ).distinct()

    private val tmdbDohClient: OkHttpClient by lazy {
        http.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .callTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    private val cloudflareDoh: DnsOverHttps by lazy {
        DnsOverHttps.Builder()
            .client(tmdbDohClient)
            .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1")
            )
            .includeIPv6(false)
            .build()
    }

    private val googleDoh: DnsOverHttps by lazy {
        DnsOverHttps.Builder()
            .client(tmdbDohClient)
            .url("https://dns.google/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("8.8.8.8"),
                InetAddress.getByName("8.8.4.4")
            )
            .includeIPv6(false)
            .build()
    }

    /**
     * Bypasses ISP DNS poisoning (e.g. sinkholed TMDB IPs) via Cloudflare/Google DoH
     * while leaving localhost/test hosts on [Dns.SYSTEM].
     */
    private val tmdbDns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (!hostname.equals("api.themoviedb.org", ignoreCase = true)) {
                return Dns.SYSTEM.lookup(hostname)
            }
            return runCatching { cloudflareDoh.lookup(hostname) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: runCatching { googleDoh.lookup(hostname) }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                ?: Dns.SYSTEM.lookup(hostname)
        }
    }

    private val tmdbCatalogHttp: OkHttpClient by lazy {
        http.newBuilder()
            .dns(tmdbDns)
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private val tmdbDetailHttp: OkHttpClient by lazy {
        http.newBuilder()
            .dns(tmdbDns)
            .connectTimeout(3500, TimeUnit.MILLISECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(7, TimeUnit.SECONDS)
            .build()
    }

    private val feedCatalogHttp: OkHttpClient by lazy {
        http.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(6_500, TimeUnit.MILLISECONDS)
            .callTimeout(7_000, TimeUnit.MILLISECONDS)
            .build()
    }

    private val feedSearchMetaHttp: OkHttpClient by lazy {
        http.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4_500, TimeUnit.MILLISECONDS)
            .callTimeout(5_000, TimeUnit.MILLISECONDS)
            .build()
    }

    @Volatile
    private var tmdbBlockedUntilMs: Long = 0L

    private val consecutiveTmdbTimeouts = java.util.concurrent.atomic.AtomicInteger(0)

    // Session caches (Ve, Re, Tn, En)
    private val taskCache = ConcurrentHashMap<String, CachedTask>()
    private val inFlightTasks = ConcurrentHashMap<String, CompletableDeferred<List<MediaItem>>>()
    private val detailCache = ConcurrentHashMap<Long, MediaItem>()
    private val seasonCache = ConcurrentHashMap<String, List<Episode>>()
    private val cinemetaVideosCache = ConcurrentHashMap<String, List<Episode>>()

    fun clearSessionCache() {
        taskCache.clear()
        inFlightTasks.clear()
        detailCache.clear()
        seasonCache.clear()
        cinemetaVideosCache.clear()
        tmdbBlockedUntilMs = 0L
        consecutiveTmdbTimeouts.set(0)
    }

    /**
     * Streams progressive snapshots for a catalog page (1..250) into [store].
     * Phase 0 (tier == 0, concurrency 4) executes immediately.
     * Phase 1 (tier > 0, concurrency 3) executes 900 ms after Phase 0 completes.
     */
    fun streamCatalogPage(
        page: Int,
        marketCode: String = "GLOBAL",
        favoriteGenres: List<String> = CatalogNormalization.DEFAULT_FAVORITE_GENRES,
        store: CatalogStore = CatalogStore()
    ): Flow<List<MediaItem>> = channelFlow {
        val safePage = page.coerceIn(1, 250)
        val tasks = buildTasksForPage(safePage, marketCode.uppercase(Locale.US))
        val emitMutex = Mutex()

        suspend fun runTaskAndIngest(task: FetchTask) {
            val items = executeWithCacheAndDedup(task.id) { task.block(favoriteGenres) }
            if (items.isEmpty()) return
            emitMutex.lock()
            try {
                store.ingest(items)
            } finally {
                emitMutex.unlock()
            }
        }

        val phase0Tasks = tasks.filter { it.tier == 0 }
            .sortedBy { if (it.id.startsWith("tmdb:")) 1 else 0 }
        val phase1Tasks = tasks.filter { it.tier > 0 }
            .sortedBy { if (it.id.startsWith("tmdb:")) 1 else 0 }

        if (phase0Tasks.isNotEmpty()) {
            val sem0 = Semaphore(4)
            coroutineScope {
                phase0Tasks.map { task ->
                    launch {
                        sem0.withPermit { runTaskAndIngest(task) }
                    }
                }.forEach { it.join() }
            }
            send(store.snapshot())
        }

        if (phase1Tasks.isNotEmpty()) {
            if (phase0Tasks.isNotEmpty()) {
                delay(PHASE_1_DELAY_MS)
            }
            val sem1 = Semaphore(3)
            coroutineScope {
                phase1Tasks.map { task ->
                    launch {
                        sem1.withPermit { runTaskAndIngest(task) }
                    }
                }.forEach { it.join() }
            }
            send(store.snapshot())
        }
    }

    private fun buildTasksForPage(page: Int, marketCode: String): List<FetchTask> {
        val tasks = mutableListOf<FetchTask>()
        val today = todayProvider()
        val p1 = (page - 1) * 2 + 1
        val p2 = p1 + 1
        val skip = (page - 1) * 100
        val baseTier = if (page == 1) 0 else 1

        // 1. Stardusty Backend Updates (page 1 only, tier 0)
        if (page == 1) {
            tasks += FetchTask("catalog:release-updates", tier = 0) { fav ->
                runCatching { stardustyApi.getCatalogUpdates() }
                    .onFailure { reportProviderFailure("Stardusty updates", it) }
                    .getOrNull()?.let { upd ->
                        val coming = upd.comingSoon.mapNotNull { dto ->
                            CatalogNormalization.normalizeTmdbItem(
                                dto = dto,
                                options = NormalizationOptions(
                                    badge = "Coming Soon",
                                    catalogStatusOverride = "coming-soon"
                                ),
                                userFavoriteGenres = fav,
                                imageProxy = stardustyApi::buildImageProxyUrl
                            )
                        }
                        val newEps = upd.newEpisodes.mapNotNull { dto ->
                            CatalogNormalization.normalizeTmdbItem(
                                dto = dto,
                                options = NormalizationOptions(
                                    forcedMediaType = MediaType.SERIES,
                                    badge = "New Episode",
                                    catalogStatusOverride = "new-episode"
                                ),
                                userFavoriteGenres = fav,
                                imageProxy = stardustyApi::buildImageProxyUrl
                            )
                        }
                        coming + newEps
                    }.orEmpty()
            }
        }

        // 2. Regional Market Tasks (when market != GLOBAL)
        if (marketCode != "GLOBAL") {
            tasks += FetchTask("tmdb:market:$marketCode:movie:$page", tier = baseTier) { fav ->
                fetchTmdbList(
                    "/discover/movie?with_origin_country=$marketCode&primary_release_date.lte=$today&vote_count.gte=5&sort_by=popularity.desc&page=$page",
                    NormalizationOptions(forcedMediaType = MediaType.MOVIE, recommendationMarket = marketCode),
                    fav
                )
            }
            tasks += FetchTask("tmdb:market:$marketCode:tv:$page", tier = baseTier) { fav ->
                fetchTmdbList(
                    "/discover/tv?with_origin_country=$marketCode&first_air_date.lte=$today&vote_count.gte=1&sort_by=popularity.desc&page=$page",
                    NormalizationOptions(forcedMediaType = MediaType.SERIES, recommendationMarket = marketCode),
                    fav
                )
            }
            tasks += FetchTask("tmdb:market:$marketCode:regional-releases:$page", tier = baseTier) { fav ->
                fetchTmdbList(
                    "/discover/movie?region=$marketCode&primary_release_date.lte=$today&vote_count.gte=5&sort_by=popularity.desc&page=$page",
                    NormalizationOptions(forcedMediaType = MediaType.MOVIE, recommendationMarket = marketCode),
                    fav
                )
            }
        }

        // 3. Trending & Global Discover
        tasks += FetchTask("tmdb:trending:all:$p1", tier = baseTier) { fav ->
            fetchTmdbList(
                "/trending/all/week?page=$p1",
                NormalizationOptions(badge = if (p1 == 1) "Trending Stardusty" else null),
                fav
            )
        }
        tasks += FetchTask("tmdb:trending:all:$p2", tier = 1) { fav ->
            fetchTmdbList("/trending/all/week?page=$p2", NormalizationOptions(), fav)
        }
        tasks += FetchTask("tmdb:discover:movie:$page", tier = baseTier) { fav ->
            fetchTmdbList(
                "/discover/movie?sort_by=popularity.desc&primary_release_date.lte=$today&vote_count.gte=50&page=$page",
                NormalizationOptions(forcedMediaType = MediaType.MOVIE),
                fav
            )
        }
        tasks += FetchTask("tmdb:discover:tv:$page", tier = baseTier) { fav ->
            fetchTmdbList(
                "/discover/tv?sort_by=popularity.desc&first_air_date.lte=$today&vote_count.gte=50&page=$page",
                NormalizationOptions(forcedMediaType = MediaType.SERIES),
                fav
            )
        }

        // 4. Bollywood & Indian Regional
        val bollyMovieOpts = NormalizationOptions(
            forcedMediaType = MediaType.MOVIE,
            category = "bollywood",
            extraGenres = listOf("Bollywood"),
            badge = "Bollywood Hit"
        )
        tasks += FetchTask("tmdb:bollywood:movies:$p1", tier = baseTier) { fav ->
            fetchTmdbList(
                "/discover/movie?with_original_language=hi&primary_release_date.lte=$today&vote_count.gte=15&sort_by=popularity.desc&page=$p1",
                bollyMovieOpts,
                fav
            )
        }
        tasks += FetchTask("tmdb:bollywood:movies:$p2", tier = 1) { fav ->
            fetchTmdbList(
                "/discover/movie?with_original_language=hi&primary_release_date.lte=$today&vote_count.gte=15&sort_by=popularity.desc&page=$p2",
                bollyMovieOpts,
                fav
            )
        }
        tasks += FetchTask("tmdb:bollywood:tv:$page", tier = 1) { fav ->
            fetchTmdbList(
                "/discover/tv?with_original_language=hi&first_air_date.lte=$today&vote_count.gte=5&sort_by=popularity.desc&page=$page",
                NormalizationOptions(
                    forcedMediaType = MediaType.SERIES,
                    category = "bollywood",
                    extraGenres = listOf("Bollywood"),
                    badge = "Hindi Series"
                ),
                fav
            )
        }
        val (regLang, regLabel) = INDIAN_REGIONAL_LANGS[(page - 1) % INDIAN_REGIONAL_LANGS.size]
        val regPage = (page + 3) / 4
        tasks += FetchTask("tmdb:indian:regional:$regLang:$page", tier = 1) { fav ->
            fetchTmdbList(
                "/discover/movie?with_original_language=$regLang&primary_release_date.lte=$today&vote_count.gte=15&sort_by=popularity.desc&page=$regPage",
                NormalizationOptions(
                    forcedMediaType = MediaType.MOVIE,
                    category = "bollywood",
                    extraGenres = listOf("Bollywood", regLabel),
                    badge = "$regLabel Hit"
                ),
                fav
            )
        }

        // 5. K-Drama
        val kdramaTvOpts = NormalizationOptions(
            forcedMediaType = MediaType.SERIES,
            category = "kdrama",
            extraGenres = listOf("K-Drama"),
            badge = "K-Drama Hit"
        )
        tasks += FetchTask("tmdb:kdrama:tv:$p1", tier = baseTier) { fav ->
            fetchTmdbList(
                "/discover/tv?with_original_language=ko&first_air_date.lte=$today&vote_count.gte=10&sort_by=popularity.desc&page=$p1",
                kdramaTvOpts,
                fav
            )
        }
        tasks += FetchTask("tmdb:kdrama:tv:$p2", tier = 1) { fav ->
            fetchTmdbList(
                "/discover/tv?with_original_language=ko&first_air_date.lte=$today&vote_count.gte=10&sort_by=popularity.desc&page=$p2",
                kdramaTvOpts,
                fav
            )
        }
        tasks += FetchTask("tmdb:kdrama:movie:$page", tier = 1) { fav ->
            fetchTmdbList(
                "/discover/movie?with_original_language=ko&primary_release_date.lte=$today&vote_count.gte=15&sort_by=popularity.desc&page=$page",
                NormalizationOptions(
                    forcedMediaType = MediaType.MOVIE,
                    category = "kdrama",
                    extraGenres = listOf("K-Drama"),
                    badge = "Korean Cinema"
                ),
                fav
            )
        }

        // 6. Anime (TMDB + Kitsu)
        val animeTvOpts = NormalizationOptions(
            forcedMediaType = MediaType.SERIES,
            category = "anime",
            extraGenres = listOf("Anime", "Animation"),
            badge = "Anime Series"
        )
        tasks += FetchTask("tmdb:anime:tv:$p1", tier = baseTier) { fav ->
            fetchTmdbList(
                "/discover/tv?with_genres=16&with_original_language=ja&first_air_date.lte=$today&vote_count.gte=10&sort_by=popularity.desc&page=$p1",
                animeTvOpts,
                fav
            )
        }
        tasks += FetchTask("tmdb:anime:tv:$p2", tier = 1) { fav ->
            fetchTmdbList(
                "/discover/tv?with_genres=16&with_original_language=ja&first_air_date.lte=$today&vote_count.gte=10&sort_by=popularity.desc&page=$p2",
                animeTvOpts,
                fav
            )
        }
        tasks += FetchTask("tmdb:anime:movie:$page", tier = 1) { fav ->
            fetchTmdbList(
                "/discover/movie?with_genres=16&with_original_language=ja&primary_release_date.lte=$today&vote_count.gte=15&sort_by=popularity.desc&page=$page",
                NormalizationOptions(
                    forcedMediaType = MediaType.MOVIE,
                    category = "anime",
                    extraGenres = listOf("Anime", "Animation"),
                    badge = "Anime Film"
                ),
                fav
            )
        }
        if (page == 1) {
            KITSU_FEEDS.forEach { feedId ->
                tasks += FetchTask("kitsu:$feedId", tier = 1) { fav ->
                    fetchCinemetaOrKitsuCatalog(
                        url = "$kitsuBaseUrl/catalog/anime/$feedId.json",
                        fallbackType = MediaType.SERIES,
                        options = NormalizationOptions(
                            category = "anime",
                            extraGenres = listOf("Anime", "Animation")
                        ),
                        favoriteGenres = fav,
                        useCatalogClient = true
                    )
                }
            }
        }

        // 7. Pakistani & Sports
        tasks += FetchTask("tmdb:pakistani:tv:$page", tier = baseTier) { fav ->
            fetchTmdbList(
                "/discover/tv?with_origin_country=PK&first_air_date.lte=$today&sort_by=popularity.desc&page=$page",
                NormalizationOptions(
                    forcedMediaType = MediaType.SERIES,
                    category = "pakistani",
                    extraGenres = listOf("Pakistani Drama", "Drama"),
                    badge = "Pakistani Serial"
                ),
                fav
            )
        }
        tasks += FetchTask("tmdb:pakistani:urdu-movie:$page", tier = 1) { fav ->
            fetchTmdbList(
                "/discover/movie?with_original_language=ur&primary_release_date.lte=$today&sort_by=popularity.desc&page=$page",
                NormalizationOptions(
                    forcedMediaType = MediaType.MOVIE,
                    category = "pakistani",
                    extraGenres = listOf("Pakistani Cinema", "Pakistani Drama"),
                    badge = "Lollywood Cinema"
                ),
                fav
            )
        }
        tasks += FetchTask("tmdb:sports:doc:$page", tier = baseTier) { fav ->
            fetchTmdbList(
                "/discover/movie?with_genres=99&primary_release_date.lte=$today&vote_count.gte=15&sort_by=popularity.desc&page=$page",
                NormalizationOptions(
                    forcedMediaType = MediaType.MOVIE,
                    category = "sports",
                    extraGenres = listOf("Sports", "Documentary"),
                    badge = "Sports Documentary"
                ),
                fav
            )
        }

        // 8. Cinemeta Top & Genre Catalogs
        val skipSuffix = if (skip > 0) "/skip=$skip" else ""
        val cinemetaTopTier = if (page == 1) 0 else 2
        tasks += FetchTask("cinemeta:movie:top:$page", tier = cinemetaTopTier) { fav ->
            fetchCinemetaOrKitsuCatalog(
                url = "$cinemetaBaseUrl/catalog/movie/top$skipSuffix.json",
                fallbackType = MediaType.MOVIE,
                options = NormalizationOptions(forcedMediaType = MediaType.MOVIE),
                favoriteGenres = fav,
                useCatalogClient = true
            )
        }
        tasks += FetchTask("cinemeta:series:top:$page", tier = cinemetaTopTier) { fav ->
            fetchCinemetaOrKitsuCatalog(
                url = "$cinemetaBaseUrl/catalog/series/top$skipSuffix.json",
                fallbackType = MediaType.SERIES,
                options = NormalizationOptions(forcedMediaType = MediaType.SERIES),
                favoriteGenres = fav,
                useCatalogClient = true
            )
        }

        val genreOffset = ((page - 1) * 4) % CINEMETA_GENRES.size
        val pageGenres = (0 until 4).map { idx -> CINEMETA_GENRES[(genreOffset + idx) % CINEMETA_GENRES.size] }
        pageGenres.forEach { genre ->
            val enc = encode(genre)
            val isSport = genre.equals("Sport", ignoreCase = true)
            tasks += FetchTask("cinemeta:movie:genre:$genre:$page", tier = 2) { fav ->
                fetchCinemetaOrKitsuCatalog(
                    url = "$cinemetaBaseUrl/catalog/movie/top/genre=$enc.json",
                    fallbackType = MediaType.MOVIE,
                    options = NormalizationOptions(
                        forcedMediaType = MediaType.MOVIE,
                        category = if (isSport) "sports" else "",
                        extraGenres = listOf(if (isSport) "Sports" else genre)
                    ),
                    favoriteGenres = fav,
                    useCatalogClient = true
                )
            }
            tasks += FetchTask("cinemeta:series:genre:$genre:$page", tier = 2) { fav ->
                fetchCinemetaOrKitsuCatalog(
                    url = "$cinemetaBaseUrl/catalog/series/top/genre=$enc.json",
                    fallbackType = MediaType.SERIES,
                    options = NormalizationOptions(
                        forcedMediaType = MediaType.SERIES,
                        category = if (isSport) "sports" else "",
                        extraGenres = listOf(if (isSport) "Sports" else genre)
                    ),
                    favoriteGenres = fav,
                    useCatalogClient = true
                )
            }
        }

        return tasks
    }

    private suspend fun executeWithCacheAndDedup(
        taskId: String,
        fetcher: suspend () -> List<MediaItem>
    ): List<MediaItem> {
        val now = clock()
        taskCache[taskId]?.let { cached ->
            if (now - cached.timestampMs < TASK_CACHE_TTL_MS) {
                return cached.items
            }
        }

        val createdDeferred = CompletableDeferred<List<MediaItem>>()
        val existing = inFlightTasks.putIfAbsent(taskId, createdDeferred)
        if (existing != null) {
            return runCatching { existing.await() }.getOrDefault(emptyList())
        }

        return try {
            val result = fetcher()
            if (result.isNotEmpty()) {
                taskCache[taskId] = CachedTask(result, clock())
            }
            createdDeferred.complete(result)
            result
        } catch (t: Throwable) {
            createdDeferred.complete(emptyList())
            emptyList()
        } finally {
            inFlightTasks.remove(taskId, createdDeferred)
        }
    }

    /**
     * Live Search (03 - Search): 3 parallel requests (TMDB Multi, Cinemeta Movie, Cinemeta Series)
     * with allowUnrated = true, 4,500 ms timeout, and source badges.
     */
    suspend fun search(
        query: String,
        favoriteGenres: List<String> = CatalogNormalization.DEFAULT_FAVORITE_GENRES
    ): List<MediaItem> = coroutineScope {
        val q = query.trim()
        if (q.length < 2) return@coroutineScope emptyList()
        val encoded = encode(q)

        val tmdbDeferred = async {
            fetchTmdbList(
                path = "/search/multi?query=$encoded&include_adult=false&page=1",
                options = NormalizationOptions(badge = "Verified Stream", allowUnrated = true),
                favoriteGenres = favoriteGenres,
                filterValidMediaType = true
            )
        }
        val movieDeferred = async {
            fetchCinemetaOrKitsuCatalog(
                url = "$cinemetaBaseUrl/catalog/movie/top/search=$encoded.json",
                fallbackType = MediaType.MOVIE,
                options = NormalizationOptions(
                    forcedMediaType = MediaType.MOVIE,
                    badge = "Global Index",
                    allowUnrated = true
                ),
                favoriteGenres = favoriteGenres,
                useCatalogClient = false
            )
        }
        val seriesDeferred = async {
            fetchCinemetaOrKitsuCatalog(
                url = "$cinemetaBaseUrl/catalog/series/top/search=$encoded.json",
                fallbackType = MediaType.SERIES,
                options = NormalizationOptions(
                    forcedMediaType = MediaType.SERIES,
                    badge = "Global Index",
                    allowUnrated = true
                ),
                favoriteGenres = favoriteGenres,
                useCatalogClient = false
            )
        }

        val store = CatalogStore()
        store.ingest(tmdbDeferred.await() + movieDeferred.await() + seriesDeferred.await())
        store.snapshot()
    }

    /**
     * Full Title Detail & Episode Waterfall (Ov + Nn):
     * Step A & B (Concurrent): Cinemeta metadata & TMDB ID resolution run in parallel.
     * Step C: TMDB /tv/{tmdbId} or /movie/{tmdbId} + first 6 seasons in parallel, merged with Cinemeta.
     */
    suspend fun fetchFullDetail(item: MediaItem): MediaItem = withContext(Dispatchers.IO) {
        detailCache[item.id]?.let { return@withContext it }

        var working = item
        val initialTmdbId = working.tmdbId.takeIf { it in 1 until 90_000_000 } ?: 0

        coroutineScope {
            // Step A (Async): Fetch Cinemeta metadata & episodes
            val cinemetaDeferred = async {
                if (CatalogNormalization.isValidImdbId(working.imdbId)) {
                    val cinemetaType = if (working.type == MediaType.SERIES) "series" else "movie"
                    runCatching {
                        getJsonWithRetry<CinemetaMetaResponse>(
                            feedSearchMetaHttp,
                            "$cinemetaBaseUrl/meta/$cinemetaType/${working.imdbId}.json",
                            retries = 1
                        ).meta
                    }.getOrNull()
                } else {
                    null
                }
            }

            // Step B (Async): Resolve TMDB ID concurrently if missing
            val tmdbIdDeferred = async {
                if (initialTmdbId > 0) initialTmdbId else resolveTmdbId(working)
            }

            // Await Cinemeta result and ingest
            val meta = cinemetaDeferred.await()
            var cinemetaEpisodes = emptyList<Episode>()
            if (meta != null) {
                cinemetaEpisodes = meta.videos
                    .filter { it.season > 0 }
                    .sortedWith(compareBy({ it.season }, { it.episode }))
                    .mapIndexed { idx, v ->
                        Episode(
                            id = abs("${working.id}_cm_${v.season}_${v.episode}".hashCode().toLong()) + idx + 1L,
                            seasonNumber = v.season,
                            episodeNumber = v.episode,
                            title = v.title ?: v.name ?: "Episode ${v.episode}",
                            duration = "45m",
                            synopsis = v.overview.orEmpty(),
                            thumbnailUrl = v.thumbnail?.takeIf { it.isNotBlank() } ?: working.cardImageUrl,
                            airDate = v.released?.take(10).orEmpty()
                        )
                    }
                if (cinemetaEpisodes.isNotEmpty()) {
                    cinemetaVideosCache[working.imdbId] = cinemetaEpisodes
                }
                working = working.copy(
                    synopsis = if (meta.description.orEmpty().length > working.synopsis.length) meta.description.orEmpty() else working.synopsis,
                    backgroundImageUrl = working.backgroundImageUrl.ifBlank { meta.background.orEmpty() },
                    logoUrl = working.logoUrl.ifBlank { meta.logo.orEmpty() },
                    genres = meta.resolvedGenres.ifEmpty { working.genres },
                    cast = meta.cast.ifEmpty { working.cast },
                    director = meta.director.firstOrNull().orEmpty().ifBlank { working.director },
                    seasonCount = maxOf(working.seasonCount, cinemetaEpisodes.maxOfOrNull { it.seasonNumber } ?: 1)
                )
            }

            // Await TMDB ID and fetch Step C TMDB details & seasons
            val resolvedTmdbId = tmdbIdDeferred.await()
            if (resolvedTmdbId > 0) {
                working = working.copy(tmdbId = resolvedTmdbId)
                if (working.type == MediaType.SERIES) {
                    val tvDetails = fetchTmdbTvDetails(resolvedTmdbId)
                    if (tvDetails != null) {
                        val runtime = tvDetails.episodeRunTime.firstOrNull()?.let { "${it}m" } ?: "Series"
                        val seasonNumbers = tvDetails.seasons
                            .map { it.seasonNumber }
                            .filter { it > 0 }
                            .distinct()
                            .sorted()
                            .ifEmpty { (1..tvDetails.numberOfSeasons.coerceAtLeast(1)).toList() }

                        val initialSeasons = seasonNumbers.take(6)
                        val tmdbEpisodes = initialSeasons.map { seasonNum ->
                            async { fetchAndCacheTmdbSeason(resolvedTmdbId, seasonNum, runtime, working.cardImageUrl) }
                        }.awaitAll().flatten()

                        val mergedEpisodes = mergeEpisodes(tmdbEpisodes, cinemetaEpisodes, working.cardImageUrl)
                        val backdrop = tvDetails.backdropPath?.let { stardustyApi.buildImageProxyUrl("https://image.tmdb.org/t/p/w780$it") }.orEmpty()
                        val poster = tvDetails.posterPath?.let { stardustyApi.buildImageProxyUrl("https://image.tmdb.org/t/p/w500$it") }.orEmpty()
                        working = working.copy(
                            synopsis = if (tvDetails.overview.orEmpty().length > working.synopsis.length) tvDetails.overview.orEmpty() else working.synopsis,
                            backgroundImageUrl = if (CatalogNormalization.isPreferredBackdrop(working.backgroundImageUrl)) working.backgroundImageUrl else backdrop.ifBlank { working.backgroundImageUrl },
                            cardImageUrl = if (CatalogNormalization.isPreferredBackdrop(working.cardImageUrl)) working.cardImageUrl else backdrop.ifBlank { poster }.ifBlank { working.cardImageUrl },
                            posterImageUrl = poster.ifBlank { working.posterImageUrl },
                            genres = tvDetails.genres.map { it.name }.ifEmpty { working.genres },
                            originCountries = tvDetails.originCountry.ifEmpty { working.originCountries },
                            originalLanguage = tvDetails.originalLanguage ?: working.originalLanguage,
                            seasonCount = maxOf(tvDetails.numberOfSeasons, seasonNumbers.maxOrNull() ?: 1),
                            episodes = mergedEpisodes.ifEmpty { working.episodes }
                        )
                    } else if (cinemetaEpisodes.isNotEmpty()) {
                        working = working.copy(episodes = cinemetaEpisodes)
                    }
                } else {
                    val movieDetails = fetchTmdbMovieDetails(resolvedTmdbId)
                    if (movieDetails != null) {
                        val backdrop = movieDetails.backdropPath?.let { stardustyApi.buildImageProxyUrl("https://image.tmdb.org/t/p/w780$it") }.orEmpty()
                        val poster = movieDetails.posterPath?.let { stardustyApi.buildImageProxyUrl("https://image.tmdb.org/t/p/w500$it") }.orEmpty()
                        val dur = movieDetails.runtime?.takeIf { it > 0 }?.let { mins ->
                            val h = mins / 60
                            val m = mins % 60
                            if (h > 0) "${h}h ${m}m" else "${m}m"
                        } ?: working.duration
                        working = working.copy(
                            imdbId = movieDetails.imdbId?.takeIf { CatalogNormalization.isValidImdbId(it) } ?: working.imdbId,
                            duration = dur,
                            synopsis = if (movieDetails.overview.orEmpty().length > working.synopsis.length) movieDetails.overview.orEmpty() else working.synopsis,
                            backgroundImageUrl = if (CatalogNormalization.isPreferredBackdrop(working.backgroundImageUrl)) working.backgroundImageUrl else backdrop.ifBlank { working.backgroundImageUrl },
                            cardImageUrl = if (CatalogNormalization.isPreferredBackdrop(working.cardImageUrl)) working.cardImageUrl else backdrop.ifBlank { poster }.ifBlank { working.cardImageUrl },
                            posterImageUrl = poster.ifBlank { working.posterImageUrl },
                            genres = movieDetails.genres.map { it.name }.ifEmpty { working.genres },
                            originCountries = movieDetails.productionCountries.map { it.iso }.ifEmpty { working.originCountries },
                            originalLanguage = movieDetails.originalLanguage ?: working.originalLanguage
                        )
                    }
                }
            } else if (cinemetaEpisodes.isNotEmpty()) {
                working = working.copy(episodes = cinemetaEpisodes)
            }
        }

        detailCache[item.id] = working
        working
    }

    /**
     * On-demand season loader (Pn) for seasons > 6 when the user switches the Season pill.
     */
    suspend fun fetchSeasonEpisodes(item: MediaItem, seasonNumber: Int): List<Episode> = withContext(Dispatchers.IO) {
        val tmdbId = item.tmdbId.takeIf { it in 1 until 90_000_000 } ?: resolveTmdbId(item)
        val cmEps = cinemetaVideosCache[item.imdbId].orEmpty().filter { it.seasonNumber == seasonNumber }
        if (tmdbId <= 0) {
            return@withContext cmEps.ifEmpty { placeholderEpisodes(item, seasonNumber) }
        }
        val tmdbEps = fetchAndCacheTmdbSeason(tmdbId, seasonNumber, "45m", item.cardImageUrl)
        val merged = mergeEpisodes(tmdbEps, cmEps, item.cardImageUrl)
        if (merged.isNotEmpty()) merged else placeholderEpisodes(item, seasonNumber)
    }

    /**
     * Broken Image Self-Healing (In): queries TMDB details -> /images (or /search/{type}) for fresh artwork.
     */
    suspend fun healBrokenImage(item: MediaItem): MediaItem = withContext(Dispatchers.IO) {
        val tmdbId = item.tmdbId.takeIf { it in 1 until 90_000_000 } ?: resolveTmdbId(item)
        if (tmdbId <= 0) return@withContext item
        val typeStr = if (item.type == MediaType.SERIES) "tv" else "movie"

        val images = fetchTmdbWithKeyRotation<TmdbImagesResponse>("/$typeStr/$tmdbId/images", tmdbDetailHttp)
        val freshBackdropPath = images?.backdrops?.firstOrNull()?.filePath
        val freshPosterPath = images?.posters?.firstOrNull()?.filePath

        if (freshBackdropPath != null || freshPosterPath != null) {
            val backdrop = freshBackdropPath?.let { stardustyApi.buildImageProxyUrl("https://image.tmdb.org/t/p/w780$it") }.orEmpty()
            val poster = freshPosterPath?.let { stardustyApi.buildImageProxyUrl("https://image.tmdb.org/t/p/w500$it") }.orEmpty()
            return@withContext item.copy(
                tmdbId = tmdbId,
                backgroundImageUrl = backdrop.ifBlank { poster }.ifBlank { item.backgroundImageUrl },
                cardImageUrl = backdrop.ifBlank { poster }.ifBlank { item.cardImageUrl },
                posterImageUrl = poster.ifBlank { backdrop }.ifBlank { item.posterImageUrl }
            )
        }
        item
    }

    private suspend fun resolveTmdbId(item: MediaItem): Int {
        if (CatalogNormalization.isValidImdbId(item.imdbId)) {
            val find = fetchTmdbWithKeyRotation<TmdbFindResponse>("/find/${item.imdbId}?external_source=imdb_id", tmdbDetailHttp)
            val matched = if (item.type == MediaType.SERIES) {
                find?.tvResults?.firstOrNull() ?: find?.movieResults?.firstOrNull()
            } else {
                find?.movieResults?.firstOrNull() ?: find?.tvResults?.firstOrNull()
            }
            if (matched != null && matched.id in 1 until 90_000_000) return matched.id.toInt()
        }

        val typeStr = if (item.type == MediaType.SERIES) "tv" else "movie"
        val first = fetchTmdbWithKeyRotation<TmdbListResponse>("/search/$typeStr?query=${encode(item.title)}&page=1", tmdbDetailHttp)
            ?.results?.firstOrNull()
        return first?.id?.takeIf { it in 1 until 90_000_000 }?.toInt() ?: 0
    }

    private suspend fun fetchTmdbTvDetails(tmdbId: Int): TmdbTvDetailsResponse? {
        return fetchTmdbWithKeyRotation<TmdbTvDetailsResponse>("/tv/$tmdbId", tmdbDetailHttp)
    }

    private suspend fun fetchTmdbMovieDetails(tmdbId: Int): TmdbMovieDetailsResponse? {
        return fetchTmdbWithKeyRotation<TmdbMovieDetailsResponse>("/movie/$tmdbId", tmdbDetailHttp)
    }

    private suspend fun fetchAndCacheTmdbSeason(
        tmdbId: Int,
        seasonNumber: Int,
        defaultDuration: String,
        fallbackThumb: String
    ): List<Episode> {
        val key = "$tmdbId:$seasonNumber"
        seasonCache[key]?.let { return it }
        val parsed = fetchTmdbWithKeyRotation<TmdbSeasonDetailResponse>("/tv/$tmdbId/season/$seasonNumber", tmdbDetailHttp) ?: return emptyList()
        val eps = parsed.episodes.map { ep ->
            val still = ep.stillPath?.takeIf { it.isNotBlank() }
                ?.let { stardustyApi.buildImageProxyUrl("https://image.tmdb.org/t/p/w500$it") }
                ?: fallbackThumb
            Episode(
                id = ep.id.takeIf { it > 0 } ?: abs("${tmdbId}_${seasonNumber}_${ep.episodeNumber}".hashCode().toLong()),
                seasonNumber = ep.seasonNumber.takeIf { it > 0 } ?: seasonNumber,
                episodeNumber = ep.episodeNumber,
                title = ep.name?.takeIf { it.isNotBlank() } ?: "Episode ${ep.episodeNumber}",
                duration = ep.runtime?.takeIf { it > 0 }?.let { "${it}m" } ?: defaultDuration,
                synopsis = ep.overview.orEmpty(),
                thumbnailUrl = still,
                airDate = ep.airDate.orEmpty()
            )
        }
        if (eps.isNotEmpty()) seasonCache[key] = eps
        return eps
    }

    private fun mergeEpisodes(
        tmdbEpisodes: List<Episode>,
        cinemetaEpisodes: List<Episode>,
        fallbackThumb: String
    ): List<Episode> {
        if (tmdbEpisodes.isEmpty()) return cinemetaEpisodes
        if (cinemetaEpisodes.isEmpty()) return tmdbEpisodes

        val byKey = LinkedHashMap<Pair<Int, Int>, Episode>()
        cinemetaEpisodes.forEach { byKey[it.seasonNumber to it.episodeNumber] = it }
        tmdbEpisodes.forEach { tEp ->
            val k = tEp.seasonNumber to tEp.episodeNumber
            val cEp = byKey[k]
            byKey[k] = if (cEp == null) {
                tEp
            } else {
                tEp.copy(
                    title = tEp.title.ifBlank { cEp.title },
                    synopsis = if (tEp.synopsis.length >= cEp.synopsis.length) tEp.synopsis else cEp.synopsis,
                    thumbnailUrl = tEp.thumbnailUrl.ifBlank { cEp.thumbnailUrl }.ifBlank { fallbackThumb },
                    airDate = tEp.airDate.ifBlank { cEp.airDate },
                    duration = tEp.duration.ifBlank { cEp.duration }
                )
            }
        }
        return byKey.values.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
    }

    private fun placeholderEpisodes(item: MediaItem, seasonNumber: Int): List<Episode> =
        (1..8).map { epNum ->
            Episode(
                id = abs("${item.id}_${seasonNumber}_$epNum".hashCode().toLong()),
                seasonNumber = seasonNumber,
                episodeNumber = epNum,
                title = "Episode $epNum",
                duration = "45m",
                synopsis = item.synopsis,
                thumbnailUrl = item.cardImageUrl
            )
        }

    private suspend fun fetchTmdbList(
        path: String,
        options: NormalizationOptions,
        favoriteGenres: List<String>,
        filterValidMediaType: Boolean = false
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val listResponse = fetchTmdbWithKeyRotation<TmdbListResponse>(path, tmdbCatalogHttp) ?: return@withContext emptyList()
        runCatching {
            listResponse.results
                .filter { dto ->
                    !filterValidMediaType || dto.mediaType == "movie" || dto.mediaType == "tv"
                }
                .mapNotNull { dto ->
                    CatalogNormalization.normalizeTmdbItem(
                        dto = dto,
                        options = options,
                        userFavoriteGenres = favoriteGenres,
                        imageProxy = stardustyApi::buildImageProxyUrl
                    )
                }
        }.onFailure { reportProviderFailure("TMDB parse ($path)", it) }.getOrDefault(emptyList())
    }

    private suspend fun fetchCinemetaOrKitsuCatalog(
        url: String,
        fallbackType: MediaType,
        options: NormalizationOptions,
        favoriteGenres: List<String>,
        useCatalogClient: Boolean
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val client = if (useCatalogClient) feedCatalogHttp else feedSearchMetaHttp
        runCatching {
            val parsed = getJsonWithRetry<CinemetaCatalogResponse>(client, url, retries = 1)
            parsed.metas.mapNotNull { dto ->
                CatalogNormalization.normalizeCinemetaOrKitsuItem(
                    dto = dto,
                    fallbackType = fallbackType,
                    options = options,
                    userFavoriteGenres = favoriteGenres
                )
            }
        }.onFailure { reportProviderFailure("Feed ($url)", it) }.getOrDefault(emptyList())
    }

    private class HttpStatusException(val code: Int) : IOException("HTTP $code")

    @OptIn(ExperimentalSerializationApi::class)
    private suspend inline fun <reified T> fetchTmdbWithKeyRotation(path: String, client: OkHttpClient): T? {
        val now = clock()
        if (tmdbBaseUrl.contains("api.themoviedb.org") && now < tmdbBlockedUntilMs) {
            return null
        }
        for (key in tmdbFallbackKeys) {
            val sep = if ('?' in path) "&" else "?"
            val url = "$tmdbBaseUrl$path${sep}api_key=$key"
            try {
                val result = getJson<T>(client, url)
                consecutiveTmdbTimeouts.set(0)
                return result
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpStatusException) {
                // Only rotate keys on auth/rate-limit errors (401/403/429)
                if (e.code !in setOf(401, 403, 429)) {
                    logW("CatalogMetadataClient", "TMDB HTTP ${e.code} for $path")
                    return null
                }
            } catch (e: java.net.UnknownHostException) {
                if (tmdbBaseUrl.contains("api.themoviedb.org")) {
                    tmdbBlockedUntilMs = clock() + TMDB_NETWORK_COOLDOWN_MS
                }
                logW("CatalogMetadataClient", "TMDB DNS blocked for $path")
                return null
            } catch (e: java.net.ConnectException) {
                if (tmdbBaseUrl.contains("api.themoviedb.org")) {
                    tmdbBlockedUntilMs = clock() + TMDB_NETWORK_COOLDOWN_MS
                }
                logW("CatalogMetadataClient", "TMDB connect refused for $path")
                return null
            } catch (e: IOException) {
                if (e.message?.contains("cancel", ignoreCase = true) == true) {
                    logW("CatalogMetadataClient", "TMDB request cancelled for $path")
                    return null
                }
                // Genuine Timeout / Network Failure: trip circuit breaker only after 4 consecutive failures
                if (tmdbBaseUrl.contains("api.themoviedb.org") && consecutiveTmdbTimeouts.incrementAndGet() >= 4) {
                    tmdbBlockedUntilMs = clock() + TMDB_NETWORK_COOLDOWN_MS
                }
                logW("CatalogMetadataClient", "TMDB unreachable (${e.javaClass.simpleName}) for $path")
                return null
            } catch (e: Exception) {
                logW("CatalogMetadataClient", "TMDB parse error (${e.javaClass.simpleName}) for $path")
                return null
            }
        }
        logW("CatalogMetadataClient", "TMDB request failed after key rotation: $path")
        return null
    }

    private suspend inline fun <reified T> getJsonWithRetry(client: OkHttpClient, url: String, retries: Int): T {
        var lastError: Throwable? = null
        repeat(retries + 1) {
            try {
                return getJson<T>(client, url)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IOException("Failed to fetch $url")
    }

    @OptIn(ExperimentalSerializationApi::class)
    private suspend inline fun <reified T> getJson(client: OkHttpClient, url: String): T {
        val req = Request.Builder().url(url).header("Accept", "application/json").build()
        return client.newCall(req).await().use { resp ->
            if (!resp.isSuccessful) throw HttpStatusException(resp.code)
            val body = resp.body ?: throw IOException("Empty response")
            body.byteStream().use { stream ->
                json.decodeFromStream<T>(stream)
            }
        }
    }

    private fun reportProviderFailure(provider: String, error: Throwable) {
        logW("CatalogMetadataClient", "$provider failed (${error.javaClass.simpleName})")
    }

    private fun logW(tag: String, msg: String) {
        runCatching { Log.w(tag, msg) }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    companion object {
        const val TASK_CACHE_TTL_MS = 1_200_000L // 20 minutes
        const val PHASE_1_DELAY_MS = 900L
        const val TMDB_NETWORK_COOLDOWN_MS = 30_000L

        private val INDIAN_REGIONAL_LANGS = listOf(
            "ta" to "Tamil",
            "te" to "Telugu",
            "pa" to "Punjabi",
            "ml" to "Malayalam"
        )

        private val KITSU_FEEDS = listOf(
            "kitsu-anime-trending",
            "kitsu-anime-popular",
            "kitsu-anime-airing",
            "kitsu-anime-rating"
        )

        private val CINEMETA_GENRES = listOf(
            "Action", "Adventure", "Animation", "Comedy", "Crime",
            "Documentary", "Drama", "Fantasy", "Horror", "Mystery",
            "Romance", "Sci-Fi", "Thriller", "Family", "Sport"
        )
    }
}
