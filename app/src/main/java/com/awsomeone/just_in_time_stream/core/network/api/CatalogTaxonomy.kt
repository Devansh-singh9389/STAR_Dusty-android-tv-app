package com.awsomeone.just_in_time_stream.core.network.api

import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType

internal object CatalogTaxonomy {
    private val movieGenres = mapOf(
        12 to "Adventure",
        14 to "Fantasy",
        16 to "Animation",
        18 to "Drama",
        27 to "Horror",
        28 to "Action",
        35 to "Comedy",
        36 to "History",
        37 to "Western",
        53 to "Thriller",
        80 to "Crime",
        99 to "Documentary",
        878 to "Sci-Fi",
        9648 to "Mystery",
        10402 to "Music",
        10749 to "Romance",
        10751 to "Family",
        10752 to "War"
    )

    private val tvGenres = mapOf(
        16 to "Animation",
        18 to "Drama",
        35 to "Comedy",
        37 to "Western",
        80 to "Crime",
        99 to "Documentary",
        9648 to "Mystery",
        10751 to "Family",
        10759 to "Action & Adventure",
        10762 to "Kids",
        10763 to "News",
        10764 to "Reality",
        10765 to "Sci-Fi & Fantasy",
        10766 to "Soap",
        10767 to "Talk",
        10768 to "War & Politics",
        10770 to "TV Movie"
    )

    val indianLanguages = setOf("hi", "ta", "te", "pa", "ml", "kn", "mr", "bn")
    val southIndianLanguages = setOf("ta", "te", "ml", "kn")
    val punjabiRegionalLanguages = setOf("pa", "bn", "mr", "kn")
    val hollywoodCountries = setOf("US", "GB", "UK", "CA", "AU", "NZ", "IE")
    val heroExcludedCategories = setOf(
        "bollywood", "pakistani", "anime", "kdrama", "indian_serial", "sports", "livetv"
    )

    val movieGenreFilterPills = listOf(
        "All", "Action", "Adventure", "Animation", "Comedy", "Crime",
        "Documentary", "Drama", "Fantasy", "Horror", "Mystery",
        "Romance", "Sci-Fi", "Thriller", "Family"
    )

    val sportsKeywords = setOf("Sports", "Sport", "Cricket", "Kabaddi", "Football", "Hockey", "MMA")

    fun tmdbGenres(genreIds: List<Int>, type: MediaType): List<String> {
        val genreMap = if (type == MediaType.SERIES) tvGenres else movieGenres
        return genreIds.mapNotNull(genreMap::get).distinct()
    }

    fun isKoreanDrama(type: MediaType, originalLanguage: String?, genres: List<String>): Boolean =
        type == MediaType.SERIES &&
            originalLanguage.equals("ko", ignoreCase = true) &&
            genres.any { it.equals("Drama", ignoreCase = true) }

    fun isAnime(originalLanguage: String?, genres: List<String>): Boolean =
        originalLanguage.equals("ja", ignoreCase = true) &&
            genres.any { it.equals("Animation", ignoreCase = true) || it.equals("Anime", ignoreCase = true) }

    fun isAnimeItem(item: MediaItem): Boolean =
        item.category.equals("anime", ignoreCase = true) ||
            item.genres.any { it.equals("Anime", ignoreCase = true) || it.equals("Animation", ignoreCase = true) }

    fun isBollywoodItem(item: MediaItem): Boolean =
        item.category.equals("bollywood", ignoreCase = true) ||
            item.genres.any {
                it.equals("Bollywood", ignoreCase = true) ||
                    it.equals("Indian Drama", ignoreCase = true) ||
                    it.equals("South Indian", ignoreCase = true) ||
                    it.equals("Punjabi", ignoreCase = true)
            }

    fun isKdramaItem(item: MediaItem): Boolean =
        item.category.equals("kdrama", ignoreCase = true) ||
            item.genres.any { it.equals("K-Drama", ignoreCase = true) }

    fun isPakistaniItem(item: MediaItem): Boolean =
        item.category.equals("pakistani", ignoreCase = true) ||
            item.genres.any { it.contains("pakistani", ignoreCase = true) } ||
            item.originCountries.any { it.equals("PK", ignoreCase = true) }

    fun isSportsItem(item: MediaItem): Boolean =
        item.category.equals("sports", ignoreCase = true) ||
            item.genres.any { g -> sportsKeywords.any { k -> g.equals(k, ignoreCase = true) } }

    fun normalizeCountryCodes(rawCountry: String?): List<String> {
        if (rawCountry.isNullOrBlank()) return emptyList()
        return rawCountry.split(",", "/", "|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { token ->
                when (token.uppercase()) {
                    "US", "USA", "UNITED STATES", "UNITED STATES OF AMERICA" -> "US"
                    "UK", "GB", "UNITED KINGDOM", "GREAT BRITAIN" -> "GB"
                    "CA", "CANADA" -> "CA"
                    "AU", "AUSTRALIA" -> "AU"
                    "NZ", "NEW ZEALAND" -> "NZ"
                    "IE", "IRELAND" -> "IE"
                    "IN", "INDIA" -> "IN"
                    "PK", "PAKISTAN" -> "PK"
                    "KR", "SOUTH KOREA", "KOREA" -> "KR"
                    "JP", "JAPAN" -> "JP"
                    else -> token.takeIf { it.length == 2 }?.uppercase()
                }
            }
            .distinct()
    }
}
