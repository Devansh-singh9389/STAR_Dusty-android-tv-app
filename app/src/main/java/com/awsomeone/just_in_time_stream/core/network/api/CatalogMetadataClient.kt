package com.awsomeone.just_in_time_stream.core.network.api

import com.awsomeone.just_in_time_stream.BuildConfig
import com.awsomeone.just_in_time_stream.model.Episode
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Progressive multi-provider metadata engine matching https://stardusty.net/:
 * 1) Instant curated showcase (0ms)
 * 2) Stardusty /api/catalog/updates (8s timeout)
 * 3) Cinemeta top + fast genre catalogs (movie & series)
 * 4) All 4 Kitsu anime feeds (trending, popular, airing, rating)
 * 5) Optional TMDB v3 feeds (4.5s fast-fail if ISP-blocked)
 */
class CatalogMetadataClient(
    private val http: OkHttpClient,
    private val stardustyApi: StardustyApiService,
    private val json: Json
) {
    private val tmdbFallbackKeys = listOfNotNull(
        BuildConfig.TMDB_API_KEY.takeIf { it.isNotBlank() },
        "e9e9d8da18ae29fc430845952232787c",
        "4113f36a348e6522c4293fe52a222896",
        "8265bd1679663a7ea12ac168da84d2e8"
    )

    private val fastTmdbHttp: OkHttpClient by lazy {
        http.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4500, TimeUnit.MILLISECONDS)
            .build()
    }

    fun streamHomeCatalogs(region: String = "Global"): Flow<HomeCatalogBundle> = channelFlow {
        val master = LinkedHashMap<String, MediaItem>()
        fun keyOf(item: MediaItem) = "${item.type.name}_${item.imdbId.ifBlank { item.title.lowercase() }}"

        fun ingest(items: List<MediaItem>) {
            items.forEach { item ->
                val k = keyOf(item)
                val existing = master[k]
                if (existing == null) {
                    master[k] = item
                } else {
                    master[k] = existing.copy(
                        isNewEpisode = existing.isNewEpisode || item.isNewEpisode,
                        isComingSoon = existing.isComingSoon || item.isComingSoon,
                        genres = (existing.genres + item.genres).distinct()
                    )
                }
            }
        }

        fun buildSnapshot(): HomeCatalogBundle {
            val all = master.values.toList()
            val movies = all.filter { it.type == MediaType.MOVIE }
            val series = all.filter { it.type == MediaType.SERIES }
            val bolly = all.filter {
                it.genres.any { g -> g.equals("Bollywood", true) || g.equals("Hindi Movies", true) || g.equals("Indian Dramas", true) || g.equals("South Indian", true) || g.equals("Punjabi", true) }
            }
            val pakistani = all.filter {
                it.genres.any { g -> g.contains("Pakistani", true) }
            }
            val kdrama = all.filter {
                it.genres.any { g -> g.equals("K-Drama", true) }
            }
            val anime = all.filter {
                it.genres.any { g -> g.equals("Anime", true) }
            }
            val newEps = all.filter { it.isNewEpisode }
            val coming = all.filter { it.isComingSoon }
            val in4K = all.filter { it.has4K }
            val actionSciFi = all.filter {
                it.genres.any { g -> g.equals("Action", true) || g.equals("Sci-Fi", true) || g.equals("Thriller", true) }
            }
            val sportsDocs = all.filter {
                it.genres.any { g -> g.equals("Sport", true) || g.equals("Sports", true) || g.equals("Documentary", true) }
            }

            return HomeCatalogBundle(
                heroItems = StardustyCuratedCatalog.heroItems,
                top10Today = (pakistani.take(2) + StardustyCuratedCatalog.kdramaAndGlobal4K.take(4) + movies.take(4)).distinctBy { it.id }.take(10),
                popularMovies = movies.take(20),
                topRatedSeries = series.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }.take(20),
                newIn4K = in4K.take(20),
                newReleases = (newEps + StardustyCuratedCatalog.bollywoodItems.take(4) + movies.take(6)).distinctBy { it.id }.take(20),
                bollywood = bolly.take(24),
                pakistani = pakistani.take(15),
                kdrama = kdrama.take(15),
                anime = anime.take(30),
                actionSciFi = actionSciFi.take(20),
                sportsDocs = sportsDocs.take(15),
                comingSoon = coming.take(15),
                allTitles = all
            )
        }

        // 1. Immediate 0-ms curated emission
        ingest(StardustyCuratedCatalog.allCurated)
        send(buildSnapshot())

        // 2. Concurrent progressive network ingestion
        coroutineScope {
            val jobs = listOf(
                launch {
                    runCatching { stardustyApi.getCatalogUpdates() }.getOrNull()?.let { upd ->
                        ingest(upd.newEpisodes.map { it.toMediaItem(isNewEp = true) })
                        ingest(upd.comingSoon.map { it.toMediaItem(isComing = true) })
                        send(buildSnapshot())
                    }
                },
                launch {
                    val m = fetchCinemetaCatalog("https://v3-cinemeta.strem.io/catalog/movie/top.json", MediaType.MOVIE)
                    if (m.isNotEmpty()) { ingest(m); send(buildSnapshot()) }
                },
                launch {
                    val movieGenres = listOf("Action", "Sci-Fi", "Drama", "Comedy", "Thriller", "Sport")
                    val fetched = movieGenres.map { g ->
                        async {
                            fetchCinemetaCatalog(
                                "https://v3-cinemeta.strem.io/catalog/movie/top/genre=${URLEncoder.encode(g, StandardCharsets.UTF_8.name())}.json",
                                MediaType.MOVIE,
                                extraGenre = if (g == "Sport") "Sports" else g
                            ).take(15)
                        }
                    }.awaitAll().flatten()
                    if (fetched.isNotEmpty()) { ingest(fetched); send(buildSnapshot()) }
                },
                launch {
                    val seriesGenres = listOf("Drama", "Crime", "Sci-Fi", "Comedy", "Thriller")
                    val fetched = seriesGenres.map { g ->
                        async {
                            fetchCinemetaCatalog(
                                "https://v3-cinemeta.strem.io/catalog/series/top/genre=${URLEncoder.encode(g, StandardCharsets.UTF_8.name())}.json",
                                MediaType.SERIES,
                                extraGenre = g
                            ).take(15)
                        }
                    }.awaitAll().flatten()
                    if (fetched.isNotEmpty()) { ingest(fetched); send(buildSnapshot()) }
                },
                launch {
                    val kitsuIds = listOf(
                        "kitsu-anime-trending",
                        "kitsu-anime-popular",
                        "kitsu-anime-airing",
                        "kitsu-anime-rating"
                    )
                    val fetched = kitsuIds.map { id ->
                        async { fetchKitsuCatalog("https://anime-kitsu.strem.fun/catalog/anime/$id.json").take(20) }
                    }.awaitAll().flatten()
                    if (fetched.isNotEmpty()) { ingest(fetched); send(buildSnapshot()) }
                },
                launch {
                    val tmdb = fetchTmdbDiscoveryFeeds(region)
                    if (tmdb.isNotEmpty()) { ingest(tmdb); send(buildSnapshot()) }
                },
                launch {
                    // Heavy monolithic series/top.json with 25s readTimeout
                    val s = fetchCinemetaCatalog("https://v3-cinemeta.strem.io/catalog/series/top.json", MediaType.SERIES)
                    if (s.isNotEmpty()) { ingest(s.take(40)); send(buildSnapshot()) }
                }
            )
            jobs.forEach { it.join() }
        }
    }

    suspend fun search(query: String): List<MediaItem> = coroutineScope {
        val q = query.trim()
        if (q.isBlank()) return@coroutineScope emptyList()
        val encoded = URLEncoder.encode(q, StandardCharsets.UTF_8.name())

        val localMatches = StardustyCuratedCatalog.allCurated.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.genres.any { g -> g.contains(q, ignoreCase = true) }
        }
        val moviesDeferred = async {
            fetchCinemetaCatalog("https://v3-cinemeta.strem.io/catalog/movie/top/search=$encoded.json", MediaType.MOVIE)
        }
        val seriesDeferred = async {
            fetchCinemetaCatalog("https://v3-cinemeta.strem.io/catalog/series/top/search=$encoded.json", MediaType.SERIES)
        }
        val animeDeferred = async {
            fetchKitsuCatalog("https://anime-kitsu.strem.fun/catalog/anime/kitsu-anime-list/search=$encoded.json")
        }
        val tmdbDeferred = async { fetchTmdbSearch(encoded) }

        val combined = localMatches + moviesDeferred.await() + seriesDeferred.await() + animeDeferred.await() + tmdbDeferred.await()
        combined.distinctBy { "${it.type}_${it.imdbId.ifBlank { it.title.lowercase() }}" }
    }

    suspend fun fetchFullDetail(item: MediaItem): MediaItem = withContext(Dispatchers.IO) {
        val imdb = item.imdbId
        if (imdb.startsWith("tt")) {
            val typeStr = if (item.type == MediaType.SERIES) "series" else "movie"
            val url = "https://v3-cinemeta.strem.io/meta/$typeStr/$imdb.json"
            val meta = runCatching {
                getString(http, url)?.let { json.decodeFromString<CinemetaMetaResponse>(it).meta }
            }.getOrNull()

            if (meta != null) {
                val mappedEpisodes = meta.videos
                    .filter { it.season > 0 }
                    .sortedWith(compareBy({ it.season }, { it.episode }))
                    .mapIndexed { idx, v ->
                        Episode(
                            id = abs(v.id.hashCode().toLong()) + idx,
                            seasonNumber = v.season,
                            episodeNumber = v.episode,
                            title = v.title ?: v.name ?: "Episode ${v.episode}",
                            duration = "45m",
                            synopsis = v.overview.orEmpty(),
                            thumbnailUrl = v.thumbnail ?: item.cardImageUrl
                        )
                    }
                val seasonCount = mappedEpisodes.maxOfOrNull { it.seasonNumber } ?: item.seasonCount
                return@withContext item.copy(
                    synopsis = meta.description?.ifBlank { item.synopsis } ?: item.synopsis,
                    backgroundImageUrl = meta.background ?: item.backgroundImageUrl,
                    logoUrl = meta.logo ?: item.logoUrl,
                    genres = meta.resolvedGenres.ifEmpty { item.genres },
                    seasonCount = seasonCount,
                    episodes = mappedEpisodes.ifEmpty { item.episodes }
                )
            }
        }
        item
    }

    private suspend fun fetchTmdbDiscoveryFeeds(region: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val paths = mutableListOf(
            "/trending/all/week?page=1" to null,
            "/discover/movie?with_original_language=hi&sort_by=popularity.desc&vote_count.gte=15&page=1" to "Bollywood",
            "/discover/tv?with_original_language=ko&sort_by=popularity.desc&vote_count.gte=10&page=1" to "K-Drama",
            "/discover/tv?with_genres=16&with_original_language=ja&sort_by=popularity.desc&vote_count.gte=10&page=1" to "Anime"
        )
        if (region.equals("Pakistan", true)) {
            paths += "/discover/tv?with_origin_country=PK&sort_by=popularity.desc&page=1" to "Pakistani"
        }

        val results = mutableListOf<MediaItem>()
        for ((path, extraGenre) in paths) {
            val raw = fetchTmdbWithKeyRotation(path) ?: break // fast-abort if TMDB is ISP-blocked
            runCatching {
                json.decodeFromString<TmdbListResponse>(raw).results.map {
                    val base = it.toMediaItem()
                    if (extraGenre != null && base.genres.none { g -> g.equals(extraGenre, true) }) {
                        base.copy(genres = listOf(extraGenre) + base.genres)
                    } else base
                }
            }.getOrNull()?.let { results += it }
        }
        results
    }

    private suspend fun fetchTmdbSearch(encodedQuery: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val raw = fetchTmdbWithKeyRotation("/search/multi?query=$encodedQuery&include_adult=false&page=1")
            ?: return@withContext emptyList()
        runCatching {
            json.decodeFromString<TmdbListResponse>(raw).results
                .filter { it.mediaType == "movie" || it.mediaType == "tv" }
                .map { it.toMediaItem() }
        }.getOrDefault(emptyList())
    }

    private fun fetchTmdbWithKeyRotation(path: String): String? {
        for (key in tmdbFallbackKeys) {
            val sep = if ('?' in path) "&" else "?"
            val url = "https://api.themoviedb.org/3$path${sep}api_key=$key"
            val body = runCatching { getString(fastTmdbHttp, url) }.getOrNull()
            if (body != null) return body
        }
        return null
    }

    private suspend fun fetchCinemetaCatalog(
        url: String,
        type: MediaType,
        extraGenre: String? = null
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getString(http, url) ?: return@runCatching emptyList()
            val parsed = json.decodeFromString<CinemetaCatalogResponse>(raw)
            parsed.metas.map { it.toMediaItem(type, extraGenre = extraGenre) }
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchKitsuCatalog(url: String): List<MediaItem> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getString(http, url) ?: return@runCatching emptyList()
            val parsed = json.decodeFromString<CinemetaCatalogResponse>(raw)
            parsed.metas.map { it.toMediaItem(MediaType.SERIES, extraGenre = "Anime") }
        }.getOrDefault(emptyList())
    }

    private fun getString(client: OkHttpClient, url: String): String? {
        val req = Request.Builder().url(url).header("Accept", "application/json").build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }

    private fun CinemetaMetaDto.toMediaItem(fallbackType: MediaType, extraGenre: String? = null): MediaItem {
        val resolvedImdb = (imdbId ?: id).takeIf { it.startsWith("tt") } ?: ""
        val numericId = 90_000_000L + abs((resolvedImdb.ifBlank { id }).hashCode().toLong() % 90_000_000L)
        val yearStr = year?.jsonPrimitive?.contentOrNull
            ?: releaseInfo?.take(4)
            ?: "2024"
        val resolvedType = if (type.equals("series", ignoreCase = true)) MediaType.SERIES else fallbackType
        val baseGenres = resolvedGenres
        val mergedGenres = buildList {
            if (extraGenre != null && baseGenres.none { it.equals(extraGenre, ignoreCase = true) }) {
                add(extraGenre)
            }
            addAll(baseGenres)
        }.ifEmpty { listOf("Drama") }

        return MediaItem(
            id = numericId,
            tmdbId = numericId.toInt(),
            imdbId = resolvedImdb,
            title = name,
            type = resolvedType,
            rating = imdbRating?.ifBlank { "8.0" } ?: "8.0",
            year = yearStr,
            duration = runtime?.ifBlank { if (resolvedType == MediaType.SERIES) "Series" else "2h 00m" }
                ?: if (resolvedType == MediaType.SERIES) "Series" else "2h 00m",
            ageRating = if (resolvedType == MediaType.SERIES) "TV-14" else "PG-13",
            genres = mergedGenres,
            synopsis = description.orEmpty(),
            cardImageUrl = background ?: poster.orEmpty(),
            posterImageUrl = poster.orEmpty(),
            backgroundImageUrl = background ?: poster.orEmpty(),
            logoUrl = logo.orEmpty(),
            has4K = true,
            hasHindiDub = true
        )
    }

    private fun TmdbItemDto.toMediaItem(isNewEp: Boolean = false, isComing: Boolean = false): MediaItem {
        val isTv = mediaType == "tv" || !name.isNullOrBlank()
        val displayTitle = title ?: name ?: "Untitled"
        val backdrop = backdropPath?.let { stardustyApi.buildImageProxyUrl("https://image.tmdb.org/t/p/w780$it") }.orEmpty()
        val poster = posterPath?.let { stardustyApi.buildImageProxyUrl("https://image.tmdb.org/t/p/w500$it") }.orEmpty()
        return MediaItem(
            id = id,
            tmdbId = id.toInt(),
            imdbId = "",
            title = displayTitle,
            type = if (isTv) MediaType.SERIES else MediaType.MOVIE,
            rating = if (voteAverage > 0.0) String.format("%.1f", voteAverage) else "8.0",
            year = (releaseDate ?: firstAirDate)?.take(4) ?: "2025",
            duration = if (isTv) "Series" else "2h 00m",
            ageRating = if (isTv) "TV-14" else "PG-13",
            genres = listOf(if (isTv) "Series" else "Movie"),
            synopsis = overview.orEmpty(),
            cardImageUrl = backdrop.ifBlank { poster },
            posterImageUrl = poster.ifBlank { backdrop },
            backgroundImageUrl = backdrop.ifBlank { poster },
            has4K = true,
            hasHindiDub = true,
            isNewEpisode = isNewEp,
            isComingSoon = isComing
        )
    }
}

data class HomeCatalogBundle(
    val heroItems: List<MediaItem> = emptyList(),
    val top10Today: List<MediaItem> = emptyList(),
    val popularMovies: List<MediaItem> = emptyList(),
    val topRatedSeries: List<MediaItem> = emptyList(),
    val newIn4K: List<MediaItem> = emptyList(),
    val newReleases: List<MediaItem> = emptyList(),
    val bollywood: List<MediaItem> = emptyList(),
    val pakistani: List<MediaItem> = emptyList(),
    val kdrama: List<MediaItem> = emptyList(),
    val anime: List<MediaItem> = emptyList(),
    val actionSciFi: List<MediaItem> = emptyList(),
    val sportsDocs: List<MediaItem> = emptyList(),
    val comingSoon: List<MediaItem> = emptyList(),
    val allTitles: List<MediaItem> = emptyList()
)
