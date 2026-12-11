package com.awsomeone.just_in_time_stream.core.network.api

import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import java.util.Locale
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sqrt

data class NormalizationOptions(
    val forcedMediaType: MediaType? = null,
    val category: String = "",
    val extraGenres: List<String> = emptyList(),
    val badge: String? = null,
    val recommendationMarket: String? = null,
    val catalogStatusOverride: String? = null,
    val allowUnrated: Boolean = false
)

internal object CatalogNormalization {

    private val VALID_IMDB_REGEX = Regex("^tt\\d{6,10}$")
    private val RELEASE_CUTOFF = "2025-04-01"
    val DEFAULT_FAVORITE_GENRES = listOf("Action", "Sci-Fi", "Drama")

    fun isValidImdbId(imdbId: String?): Boolean =
        !imdbId.isNullOrBlank() && VALID_IMDB_REGEX.matches(imdbId.trim())

    fun normalizeTitleKey(title: String): String =
        title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")

    fun dedupTitleKey(type: MediaType, title: String): String =
        "${type.name.lowercase(Locale.US)}|${normalizeTitleKey(title)}"

    /**
     * Deterministic FNV-1a synthetic TMDB ID >= 90,000,000 for Cinemeta/Kitsu items without a real TMDB ID.
     */
    fun syntheticTmdbId(rawKey: String): Long {
        var hash = 0x811c9dc5L
        for (ch in rawKey) {
            hash = hash xor ch.code.toLong()
            hash = (hash * 0x01000193L) and 0xFFFFFFFFL
        }
        return 90_000_000L + (hash % 800_000_000L)
    }

    /**
     * Bayesian weighted rating (ue):
     * round_1( (v / (v + 500)) * r + (500 / (v + 500)) * 7.2 )
     */
    fun bayesianRating(voteAverage: Double, voteCount: Int): Double {
        if (voteAverage <= 0.0) return 0.0
        val v = voteCount.coerceAtLeast(0).toDouble()
        val weighted = (v / (v + 500.0)) * voteAverage + (500.0 / (v + 500.0)) * 7.2
        return round(weighted * 10.0) / 10.0
    }

    /**
     * Match Score (fe, clamped 85..99):
     * clamp(round(70 + 20 * cosine(userFavoriteGenres, itemGenres) + 0.9 * vote_average), 85, 99)
     */
    fun computeMatchScore(
        userFavoriteGenres: List<String>,
        itemGenres: List<String>,
        voteAverage: Double
    ): Int {
        val fav = userFavoriteGenres.ifEmpty { DEFAULT_FAVORITE_GENRES }
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotEmpty() }
            .toSet()
        val itemSet = itemGenres
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotEmpty() }
            .toSet()
        val cosine = if (fav.isEmpty() || itemSet.isEmpty()) {
            0.0
        } else {
            val intersection = fav.intersect(itemSet).size.toDouble()
            intersection / sqrt((fav.size * itemSet.size).toDouble())
        }
        val raw = round(70.0 + 20.0 * cosine + 0.9 * voteAverage).toInt()
        return raw.coerceIn(85, 99)
    }

    /**
     * TMDB Normalizer (Fe). Returns null if dropped by unreleased/low-vote rule.
     */
    fun normalizeTmdbItem(
        dto: TmdbItemDto,
        options: NormalizationOptions = NormalizationOptions(),
        userFavoriteGenres: List<String> = DEFAULT_FAVORITE_GENRES,
        imageProxy: (String) -> String
    ): MediaItem? {
        if (dto.id <= 0L) return null
        val resolvedType = options.forcedMediaType ?: when {
            dto.mediaType.equals("tv", ignoreCase = true) -> MediaType.SERIES
            dto.mediaType.equals("movie", ignoreCase = true) -> MediaType.MOVIE
            !dto.name.isNullOrBlank() && dto.title.isNullOrBlank() -> MediaType.SERIES
            else -> MediaType.MOVIE
        }

        val releaseDate = (dto.releaseDate?.takeIf { it.isNotBlank() } ?: dto.firstAirDate).orEmpty()
        val catalogStatus = options.catalogStatusOverride ?: dto.catalogStatus?.takeIf { it.isNotBlank() }

        // Drop unreleased/low-vote future items unless tagged with catalog_status or allowUnrated (search)
        if (!options.allowUnrated &&
            catalogStatus == null &&
            releaseDate.isNotBlank() &&
            releaseDate >= RELEASE_CUTOFF &&
            dto.voteCount < 50
        ) {
            return null
        }

        val displayTitle = (dto.title ?: dto.name ?: dto.originalTitle ?: dto.originalName)?.trim()
            ?.takeIf { it.isNotBlank() } ?: return null

        val rawLang = dto.originalLanguage?.trim()?.lowercase(Locale.US).orEmpty()
        val baseGenres = CatalogTaxonomy.tmdbGenres(dto.genreIds, resolvedType)

        var resolvedCategory = options.category
        val derivedGenres = mutableListOf<String>()

        if (rawLang in CatalogTaxonomy.indianLanguages) {
            if (resolvedCategory.isBlank()) resolvedCategory = "bollywood"
            derivedGenres += "Bollywood"
            if (rawLang in CatalogTaxonomy.southIndianLanguages) derivedGenres += "South Indian"
            if (rawLang == "pa") derivedGenres += "Punjabi"
        } else if (rawLang == "ur") {
            if (resolvedCategory.isBlank()) resolvedCategory = "pakistani"
            derivedGenres += "Pakistani Drama"
        } else if (rawLang == "ko") {
            if (resolvedCategory.isBlank() && resolvedType == MediaType.SERIES) resolvedCategory = "kdrama"
            if (resolvedCategory == "kdrama" || resolvedType == MediaType.SERIES) derivedGenres += "K-Drama"
        } else if (rawLang == "ja" && baseGenres.any { it.equals("Animation", true) || it.equals("Anime", true) }) {
            if (resolvedCategory.isBlank()) resolvedCategory = "anime"
            derivedGenres += "Anime"
        }

        val mergedGenres = (options.extraGenres + derivedGenres + baseGenres)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.US) }

        val weightedRating = bayesianRating(dto.voteAverage, dto.voteCount)
        val matchScore = computeMatchScore(userFavoriteGenres, mergedGenres, weightedRating)

        val backdrop = dto.backdropPath?.takeIf { it.isNotBlank() }
            ?.let { imageProxy("https://image.tmdb.org/t/p/w780$it") }.orEmpty()
        val poster = dto.posterPath?.takeIf { it.isNotBlank() }
            ?.let { imageProxy("https://image.tmdb.org/t/p/w500$it") }.orEmpty()

        val statusDate = dto.catalogDate?.takeIf { it.isNotBlank() }
            ?: dto.lastAirDate?.takeIf { it.isNotBlank() }
            ?: releaseDate

        val markets = listOfNotNull(options.recommendationMarket?.takeIf { it.isNotBlank() && it != "GLOBAL" })
        val originCountries = dto.originCountry.map { it.uppercase(Locale.US) }.distinct()

        return MediaItem(
            id = dto.id,
            tmdbId = dto.id.toInt(),
            imdbId = "",
            title = displayTitle,
            type = resolvedType,
            rating = weightedRating.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
            year = releaseDate.take(4),
            duration = if (resolvedType == MediaType.SERIES) "Series" else "",
            ageRating = "",
            genres = mergedGenres,
            synopsis = dto.overview.orEmpty().trim(),
            cardImageUrl = backdrop.ifBlank { poster },
            posterImageUrl = poster.ifBlank { backdrop },
            backgroundImageUrl = backdrop.ifBlank { poster },
            has4K = false,
            hasHindiDub = false,
            isNewEpisode = catalogStatus == "new-episode",
            isComingSoon = catalogStatus == "coming-soon",
            popularity = dto.popularity,
            releaseDate = releaseDate,
            voteCount = dto.voteCount,
            matchScore = matchScore,
            category = resolvedCategory,
            originalLanguage = rawLang,
            originCountries = originCountries,
            recommendationMarkets = markets,
            catalogStatus = catalogStatus,
            catalogStatusDate = statusDate.takeIf { it.isNotBlank() },
            badge = options.badge
        )
    }

    /**
     * Cinemeta & Kitsu Normalizer (Ie).
     * Filters unrated items unless imdbRating >= 4, description.length > 20, or allowUnrated = true.
     */
    fun normalizeCinemetaOrKitsuItem(
        dto: CinemetaMetaDto,
        fallbackType: MediaType,
        options: NormalizationOptions = NormalizationOptions(),
        userFavoriteGenres: List<String> = DEFAULT_FAVORITE_GENRES
    ): MediaItem? {
        val displayTitle = dto.name.trim().takeIf { it.isNotBlank() } ?: return null
        val numericImdbRating = dto.imdbRating?.trim()?.toDoubleOrNull() ?: 0.0
        val desc = dto.description.orEmpty().trim()
        if (!options.allowUnrated && numericImdbRating < 4.0 && desc.length <= 20) {
            return null
        }

        val resolvedType = options.forcedMediaType ?: when (dto.type.lowercase(Locale.US)) {
            "series", "tv" -> MediaType.SERIES
            "movie" -> MediaType.MOVIE
            else -> fallbackType
        }

        val resolvedImdb = listOfNotNull(dto.imdbId, dto.id)
            .firstOrNull { isValidImdbId(it) }
            .orEmpty()
        val syntheticId = syntheticTmdbId("${resolvedType.name}|${resolvedImdb.ifBlank { dto.id.ifBlank { displayTitle } }}")

        val baseGenres = dto.resolvedGenres
        val countries = CatalogTaxonomy.normalizeCountryCodes(dto.country)
        var resolvedCategory = options.category
        val derivedGenres = mutableListOf<String>()

        if (resolvedCategory.isBlank()) {
            when {
                countries.contains("KR") && resolvedType == MediaType.SERIES &&
                    baseGenres.any { it.equals("Drama", true) } -> {
                    resolvedCategory = "kdrama"
                    derivedGenres += "K-Drama"
                }
                countries.contains("PK") -> {
                    resolvedCategory = "pakistani"
                    derivedGenres += "Pakistani Drama"
                }
                countries.contains("JP") && baseGenres.any { it.equals("Animation", true) || it.equals("Anime", true) } -> {
                    resolvedCategory = "anime"
                    derivedGenres += "Anime"
                }
                baseGenres.any { it.equals("Sport", true) || it.equals("Sports", true) } -> {
                    resolvedCategory = "sports"
                    derivedGenres += "Sports"
                }
            }
        }

        val mergedGenres = (options.extraGenres + derivedGenres + baseGenres)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.US) }

        val yearStr = dto.year?.toString()?.trim('"')?.take(4)?.filter(Char::isDigit).orEmpty()
            .ifBlank { dto.releaseInfo?.take(4)?.filter(Char::isDigit).orEmpty() }
        val releaseDate = dto.released?.take(10)?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
            ?: dto.releaseInfo?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
            ?: yearStr.takeIf { it.length == 4 }?.let { "$it-01-01" }.orEmpty()

        val matchScore = computeMatchScore(userFavoriteGenres, mergedGenres, numericImdbRating)
        val backdrop = dto.background?.takeIf { it.isNotBlank() }.orEmpty()
        val poster = dto.poster?.takeIf { it.isNotBlank() }.orEmpty()

        return MediaItem(
            id = syntheticId,
            tmdbId = syntheticId.toInt(),
            imdbId = resolvedImdb,
            title = displayTitle,
            type = resolvedType,
            rating = numericImdbRating.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
            year = yearStr,
            duration = dto.runtime?.takeIf { it.isNotBlank() } ?: if (resolvedType == MediaType.SERIES) "Series" else "",
            ageRating = "",
            genres = mergedGenres,
            synopsis = desc,
            cardImageUrl = backdrop.ifBlank { poster },
            posterImageUrl = poster.ifBlank { backdrop },
            backgroundImageUrl = backdrop.ifBlank { poster },
            logoUrl = dto.logo.orEmpty(),
            popularity = if (numericImdbRating > 0.0) numericImdbRating * 10.0 else 0.0,
            releaseDate = releaseDate,
            voteCount = if (numericImdbRating > 0.0) 120 else 0,
            matchScore = matchScore,
            category = resolvedCategory,
            originCountries = countries,
            badge = options.badge,
            cast = dto.cast,
            director = dto.director.firstOrNull().orEmpty()
        )
    }

    fun isPreferredBackdrop(url: String): Boolean {
        if (url.isBlank()) return false
        val low = url.lowercase(Locale.US)
        return !low.contains("metahub.space") && !low.contains("unsplash.com")
    }
}

/**
 * In-memory CatalogStore (Pe / Ne) implementing 3-tier deduplication and metadata merging.
 * Strips Live TV items globally and stores zero static/disk catalog items.
 */
class CatalogStore {
    private val items = LinkedHashMap<String, MediaItem>()
    private val tmdbIndex = HashMap<Int, String>()
    private val imdbIndex = HashMap<String, String>()
    private val titleIndex = HashMap<String, String>()

    @Synchronized
    fun clear() {
        items.clear()
        tmdbIndex.clear()
        imdbIndex.clear()
        titleIndex.clear()
    }

    @Synchronized
    fun ingest(incoming: List<MediaItem>) {
        for (raw in incoming) {
            if (raw.isLive) continue
            val realTmdbKey = raw.tmdbId.takeIf { it in 1 until 90_000_000 }?.let { tmdbIndex[it] }
            val imdbKey = raw.imdbId.takeIf { CatalogNormalization.isValidImdbId(it) }?.let { imdbIndex[it] }
            val titleKeyStr = CatalogNormalization.dedupTitleKey(raw.type, raw.title)
            val normTitleKey = titleIndex[titleKeyStr]

            val existingKey = realTmdbKey ?: imdbKey ?: normTitleKey ?: titleKeyStr
            val existing = items[existingKey]
            val merged = if (existing == null) raw else merge(existing, raw)

            items[existingKey] = merged
            if (merged.tmdbId in 1 until 90_000_000) {
                tmdbIndex[merged.tmdbId] = existingKey
            }
            if (CatalogNormalization.isValidImdbId(merged.imdbId)) {
                imdbIndex[merged.imdbId] = existingKey
            }
            titleIndex[titleKeyStr] = existingKey
        }
    }

    @Synchronized
    fun snapshot(): List<MediaItem> = items.values.toList()

    @Synchronized
    fun size(): Int = items.size

    private fun merge(a: MediaItem, b: MediaItem): MediaItem {
        val preferBTmdb = !a.isRealTmdb && b.isRealTmdb
        val winnerId = if (preferBTmdb) b.id else a.id
        val winnerTmdb = if (preferBTmdb) b.tmdbId else a.tmdbId
        val winnerImdb = when {
            CatalogNormalization.isValidImdbId(a.imdbId) -> a.imdbId
            CatalogNormalization.isValidImdbId(b.imdbId) -> b.imdbId
            else -> a.imdbId.ifBlank { b.imdbId }
        }
        val winnerBackdrop = when {
            CatalogNormalization.isPreferredBackdrop(a.backgroundImageUrl) -> a.backgroundImageUrl
            CatalogNormalization.isPreferredBackdrop(b.backgroundImageUrl) -> b.backgroundImageUrl
            else -> a.backgroundImageUrl.ifBlank { b.backgroundImageUrl }
        }
        val winnerCard = when {
            CatalogNormalization.isPreferredBackdrop(a.cardImageUrl) -> a.cardImageUrl
            CatalogNormalization.isPreferredBackdrop(b.cardImageUrl) -> b.cardImageUrl
            else -> a.cardImageUrl.ifBlank { b.cardImageUrl }
        }
        val winnerPoster = a.posterImageUrl.ifBlank { b.posterImageUrl }
        val winnerSynopsis = if (b.synopsis.length > a.synopsis.length) b.synopsis else a.synopsis
        val winnerRating = when {
            preferBTmdb && b.rating.isNotBlank() -> b.rating
            a.rating.isNotBlank() -> a.rating
            else -> b.rating
        }
        val mergedMarkets = (a.recommendationMarkets + b.recommendationMarkets).distinct()
        val mergedCountries = (a.originCountries + b.originCountries).distinct()
        val mergedGenres = (a.genres + b.genres).distinctBy { it.lowercase(Locale.US) }

        return a.copy(
            id = winnerId,
            tmdbId = winnerTmdb,
            imdbId = winnerImdb,
            rating = winnerRating,
            year = a.year.ifBlank { b.year },
            releaseDate = a.releaseDate.ifBlank { b.releaseDate },
            duration = if (a.duration.isNotBlank() && a.duration != "Series") a.duration else b.duration.ifBlank { a.duration },
            synopsis = winnerSynopsis,
            cardImageUrl = winnerCard,
            posterImageUrl = winnerPoster,
            backgroundImageUrl = winnerBackdrop,
            logoUrl = a.logoUrl.ifBlank { b.logoUrl },
            popularity = max(a.popularity, b.popularity),
            voteCount = max(a.voteCount, b.voteCount),
            matchScore = max(a.matchScore, b.matchScore),
            category = a.category.ifBlank { b.category },
            originalLanguage = a.originalLanguage.ifBlank { b.originalLanguage },
            originCountries = mergedCountries,
            recommendationMarkets = mergedMarkets,
            genres = mergedGenres,
            isNewEpisode = a.isNewEpisode || b.isNewEpisode,
            isComingSoon = a.isComingSoon || b.isComingSoon,
            catalogStatus = a.catalogStatus ?: b.catalogStatus,
            catalogStatusDate = a.catalogStatusDate ?: b.catalogStatusDate,
            badge = a.badge ?: b.badge,
            ottPlatform = a.ottPlatform ?: b.ottPlatform,
            cast = a.cast.ifEmpty { b.cast },
            director = a.director.ifBlank { b.director }
        )
    }
}
