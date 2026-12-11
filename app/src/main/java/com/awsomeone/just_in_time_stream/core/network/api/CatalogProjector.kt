package com.awsomeone.just_in_time_stream.core.network.api

import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import java.time.LocalDate
import java.util.Locale
import kotlin.math.log10
import kotlin.math.min

enum class CatalogSortOption(val label: String) {
    POPULAR("Popular"),
    NEWEST("Newest"),
    RECENTLY_ADDED("Recently Added")
}

enum class SearchSortOption(val label: String) {
    RELEVANCE("Relevance"),
    POPULAR("Popular"),
    TOP_RATED("Top Rated"),
    NEWEST("Newest")
}

sealed class HomeShelfRow(val id: String, val title: String) {
    class MediaRow(
        id: String,
        title: String,
        val items: List<MediaItem>,
        val isTopTen: Boolean = false,
        val isContinueWatching: Boolean = false,
        val show4KBadges: Boolean = false,
        val showMarketSelectorAfter: Boolean = false
    ) : HomeShelfRow(id, title)

    class ServiceRow(
        id: String = "browse_service",
        title: String = "Browse by Service",
        val services: List<OttPlatformItem> = StardustyCuratedCatalog.ottPlatforms.take(10)
    ) : HomeShelfRow(id, title)

    class StudioRow(
        id: String = "browse_studio",
        title: String = "Browse by Studio",
        val studios: List<StudioItem> = StardustyCuratedCatalog.studios,
        val thumbnails: Map<String, String> = emptyMap()
    ) : HomeShelfRow(id, title)
}

/**
 * Pure deterministic projection layer matching Stardusty's catalog MDs (01, 02, 03).
 */
object CatalogProjector {

    /**
     * Deterministic session-seeded Fisher-Yates shuffle (D(items, refreshSeed, salt)).
     */
    fun <T> seededShuffle(items: List<T>, refreshSeed: Long, salt: String): List<T> {
        if (items.size <= 1) return items
        val list = items.toMutableList()
        var seed = refreshSeed xor salt.fold(0x9E3779B97F4A7C15UL.toLong()) { acc, c ->
            (acc * 31L) xor c.code.toLong()
        }
        fun nextDouble(): Double {
            seed += 0x6D2B79F5L
            var t = seed
            t = (t xor (t ushr 15)) * (t or 1L)
            t = t xor (t + (t xor (t ushr 7)) * (t or 61L))
            val unsigned = (t xor (t ushr 14)) and 0xFFFFFFFFL
            return unsigned.toDouble() / 4294967296.0
        }
        for (i in list.lastIndex downTo 1) {
            val j = (nextDouble() * (i + 1)).toInt().coerceIn(0, i)
            val tmp = list[i]
            list[i] = list[j]
            list[j] = tmp
        }
        return list
    }

    private fun uvScore(item: MediaItem): Double =
        if (item.popularity > 0.0) item.popularity
        else item.numericRating * log10((item.voteCount + 10).toDouble())

    private fun popularityScore(item: MediaItem): Double =
        item.numericRating * log10((item.voteCount + 10).toDouble())

    /**
     * Strict Hollywood/English Hero Carousel eligibility M(e) -> Tr (01.md §1).
     */
    fun buildHomeHero(allItems: List<MediaItem>, refreshSeed: Long): List<MediaItem> {
        val baseEligible = allItems
            .asSequence()
            .filter { item ->
                !item.isLive &&
                    item.catalogStatus != "coming-soon" &&
                    item.backgroundImageUrl.isNotBlank() &&
                    !item.backgroundImageUrl.contains("unsplash.com", ignoreCase = true) &&
                    item.category.lowercase(Locale.US) !in CatalogTaxonomy.heroExcludedCategories &&
                    !CatalogTaxonomy.isBollywoodItem(item) &&
                    !CatalogTaxonomy.isAnimeItem(item) &&
                    !CatalogTaxonomy.isKdramaItem(item) &&
                    !CatalogTaxonomy.isPakistaniItem(item) &&
                    !CatalogTaxonomy.isSportsItem(item)
            }
            .distinctBy { "${it.type.name}:${it.id}" }
            .sortedWith(
                compareByDescending<MediaItem> { uvScore(it) }
                    .thenByDescending { it.matchScore }
            )
            .toList()

        val strictHollywood = baseEligible.filter { item ->
            item.originalLanguage.equals("en", ignoreCase = true) &&
                item.originCountries.any { it.uppercase(Locale.US) in CatalogTaxonomy.hollywoodCountries }
        }
        val cinemetaHollywoodFallback = if (strictHollywood.size >= 5) {
            strictHollywood
        } else {
            val countryOnly = baseEligible.filter { item ->
                item.originCountries.any { it.uppercase(Locale.US) in CatalogTaxonomy.hollywoodCountries }
            }
            (strictHollywood + countryOnly).distinctBy { it.id }.ifEmpty { baseEligible }
        }

        val highMatch = cinemetaHollywoodFallback.filter { it.matchScore >= 95 }.take(25)
        val pool = if (highMatch.size >= 5) highMatch else cinemetaHollywoodFallback.take(25)
        return seededShuffle(pool, refreshSeed, "featured-hollywood").take(5)
    }

    /**
     * Per-Tab Hero Banner (dt in 02.md).
     */
    fun buildTabHero(tabId: String, allItems: List<MediaItem>): MediaItem? {
        val tabItems = projectTabItems(
            tabId = tabId,
            allItems = allItems,
            watchlistIds = emptySet()
        )
        return tabItems.firstOrNull {
            !it.isLive &&
                it.catalogStatus != "coming-soon" &&
                it.backgroundImageUrl.isNotBlank()
        }
    }

    /**
     * Exact 10 Home Shelves (01.md §2) + conditional Offline Ready row.
     */
    fun buildHomeShelves(
        allItems: List<MediaItem>,
        continueWatching: List<MediaItem>,
        downloadedMedia: List<MediaItem>,
        watchHistory: List<MediaItem>,
        marketCode: String,
        refreshSeed: Long,
        today: String = LocalDate.now().toString()
    ): List<HomeShelfRow> {
        val market = StardustyCuratedCatalog.findMarket(marketCode)
        val rows = mutableListOf<HomeShelfRow>()

        // Row 1: Continue Watching (conditional, max 20)
        if (continueWatching.isNotEmpty()) {
            rows += HomeShelfRow.MediaRow(
                id = "continue_watching",
                title = "Continue Watching",
                items = continueWatching.take(20),
                isContinueWatching = true
            )
        }

        // Conditional Offline Vault Ready row
        if (downloadedMedia.isNotEmpty()) {
            rows += HomeShelfRow.MediaRow(
                id = "downloaded_ready",
                title = "Downloaded & Ready Offline",
                items = downloadedMedia
            )
        }

        // Row 2: Top 10 today / Top 10 in {Country} today
        val eligibleTop10 = allItems.filter { !it.isLive && it.catalogStatus != "coming-soon" }
        val top10Items = if (market.code == "GLOBAL") {
            val top60 = eligibleTop10
                .sortedByDescending { it.numericRating * it.matchScore }
                .take(60)
            seededShuffle(top60, refreshSeed, "top-10")
                .take(10)
                .sortedByDescending { it.numericRating * it.matchScore }
        } else {
            val regional = eligibleTop10
                .filter { market.code in it.recommendationMarkets }
                .sortedByDescending { uvScore(it) }
            val globalFill = eligibleTop10
                .filter {
                    market.code !in it.recommendationMarkets &&
                        (market.code == "PK" || !CatalogTaxonomy.isPakistaniItem(it))
                }
                .sortedByDescending { uvScore(it) }
            (regional + globalFill).distinctBy { it.id }.take(10)
        }
        if (top10Items.isNotEmpty()) {
            val topTitle = if (market.code == "GLOBAL") {
                "Top 10 today"
            } else {
                "Top 10 in ${market.name} today"
            }
            rows += HomeShelfRow.MediaRow(
                id = "top_10",
                title = topTitle,
                items = top10Items,
                isTopTen = true,
                showMarketSelectorAfter = true
            )
        }

        // Row 3: Because you watched {Title} / Recommended for you (Gr)
        val recSeed = watchHistory.firstOrNull() ?: run {
            val top30 = allItems
                .filter { !it.isLive && it.catalogStatus != "coming-soon" }
                .sortedWith(
                    compareByDescending<MediaItem> { it.matchScore }
                        .thenByDescending { it.numericRating }
                )
                .take(30)
            seededShuffle(top30, refreshSeed, "recommendation-seed").firstOrNull()
        }
        if (recSeed != null) {
            val seedGenres = recSeed.genres.map { it.lowercase(Locale.US) }.toSet()
            val candidates = allItems
                .filter { !it.isLive && it.catalogStatus != "coming-soon" && it.id != recSeed.id }
                .sortedWith(
                    compareByDescending<MediaItem> { item ->
                        item.genres.count { it.lowercase(Locale.US) in seedGenres }
                    }
                        .thenByDescending { it.matchScore }
                        .thenByDescending { it.numericRating }
                )
                .take(30)
            val recItems = seededShuffle(candidates, refreshSeed, "personalized").take(12)
            if (recItems.isNotEmpty()) {
                val recTitle = if (watchHistory.isNotEmpty()) {
                    "Because you watched ${recSeed.title}"
                } else {
                    "Recommended for you"
                }
                rows += HomeShelfRow.MediaRow(
                    id = "recommended",
                    title = recTitle,
                    items = recItems
                )
            }
        }

        // Row 4: Popular in {Country} (only when market != GLOBAL, max 60)
        if (market.code != "GLOBAL") {
            val regionalPop = allItems
                .filter { !it.isLive && it.catalogStatus != "coming-soon" && market.code in it.recommendationMarkets }
                .sortedByDescending { popularityScore(it) }
                .take(60)
            if (regionalPop.isNotEmpty()) {
                rows += HomeShelfRow.MediaRow(
                    id = "popular_in_market",
                    title = "Popular in ${market.name}",
                    items = regionalPop
                )
            }
        }

        // Row 5: Popular movies
        val popMoviesPool = allItems
            .filter { it.type == MediaType.MOVIE && !it.isLive && it.catalogStatus != "coming-soon" }
            .sortedByDescending { popularityScore(it) }
            .take(60)
        val popMovies = seededShuffle(popMoviesPool, refreshSeed, "popular-movies")
        if (popMovies.isNotEmpty()) {
            rows += HomeShelfRow.MediaRow(
                id = "popular_movies",
                title = "Popular movies",
                items = popMovies
            )
        }

        // Row 6: Browse by service (45+ OTT, first 10 in row + full modal)
        rows += HomeShelfRow.ServiceRow()

        // Row 7: Top rated series (excludes anime)
        val topSeriesPool = allItems
            .filter {
                it.type == MediaType.SERIES &&
                    !CatalogTaxonomy.isAnimeItem(it) &&
                    !it.isLive &&
                    it.catalogStatus != "coming-soon"
            }
            .sortedByDescending { popularityScore(it) }
            .take(60)
        val topSeries = seededShuffle(topSeriesPool, refreshSeed, "top-rated-series")
        if (topSeries.isNotEmpty()) {
            rows += HomeShelfRow.MediaRow(
                id = "top_rated_series",
                title = "Top rated series",
                items = topSeries
            )
        }

        // Row 8: New in 4K (vote_average >= 7.7, max 24, pure UI showcase badge)
        val newIn4k = allItems
            .filter { !it.isLive && it.catalogStatus != "coming-soon" && it.numericRating >= 7.7 }
            .take(24)
        if (newIn4k.isNotEmpty()) {
            rows += HomeShelfRow.MediaRow(
                id = "new_in_4k",
                title = "New in 4K",
                items = newIn4k,
                show4KBadges = true
            )
        }

        // Row 9: Browse by studio (10 studios with ni(R) unique showcase thumbnails)
        rows += HomeShelfRow.StudioRow(
            thumbnails = computeStudioThumbnails(allItems)
        )

        // Row 10: New releases (pinned /api/catalog/updates coming-soon then new-episode, followed by recent shuffled)
        val recentPool = allItems
            .filter {
                !it.isLive && (it.catalogStatus == "coming-soon" || (it.releaseDate.isNotBlank() && it.releaseDate <= today))
            }
            .sortedByDescending { it.releaseDate }
            .take(60)
        val pinnedComingSoon = allItems
            .filter { it.catalogStatus == "coming-soon" }
            .sortedByDescending { it.catalogStatusDate ?: it.releaseDate }
        val pinnedNewEp = allItems
            .filter { it.catalogStatus == "new-episode" }
            .sortedByDescending { it.catalogStatusDate ?: it.releaseDate }
        val pinnedIds = (pinnedComingSoon + pinnedNewEp).map { it.id }.toSet()
        val unpinnedRecent = seededShuffle(
            recentPool.filter { it.id !in pinnedIds },
            refreshSeed,
            "new-releases"
        )
        val newReleases = (pinnedComingSoon + pinnedNewEp + unpinnedRecent).distinctBy { it.id }
        if (newReleases.isNotEmpty()) {
            rows += HomeShelfRow.MediaRow(
                id = "new_releases",
                title = "New releases",
                items = newReleases
            )
        }

        return rows
    }

    /**
     * Client-side OTT filtering heuristics (03.md §2).
     */
    fun filterByOttService(serviceId: String, allItems: List<MediaItem>): List<MediaItem> {
        val id = serviceId.lowercase(Locale.US)
        val explicit = allItems.filter { it.ottPlatform.equals(id, ignoreCase = true) }
        val heuristic = when (id) {
            "crunchyroll", "hidive", "funimation" ->
                allItems.filter { CatalogTaxonomy.isAnimeItem(it) }
            "zee5", "sony_liv", "jio_hotstar", "goldmines_play", "shemaroome",
            "mx_player", "altbalaji", "voot", "ullu", "eros_now", "hungama",
            "sun_nxt", "aha", "hoichoi" ->
                allItems.filter { CatalogTaxonomy.isBollywoodItem(it) || CatalogTaxonomy.isPakistaniItem(it) }
            "curiosity_stream", "discovery_plus", "guidedoc", "docsville", "magellan_tv" ->
                allItems.filter {
                    CatalogTaxonomy.isSportsItem(it) ||
                        it.genres.any { g -> g.equals("Documentary", ignoreCase = true) }
                }
            "fancode", "dazn", "espn_plus" ->
                allItems.filter { CatalogTaxonomy.isSportsItem(it) }
            "netflix", "prime_video", "apple_tv", "hulu", "max", "disney_plus", "paramount_plus", "peacock" ->
                allItems.filter { it.ottPlatform.equals(id, ignoreCase = true) || it.matchScore >= 94 }
            else ->
                allItems.filter { it.ottPlatform.isNullOrBlank() || it.ottPlatform.equals(id, ignoreCase = true) }
        }
        return (explicit + heuristic).distinctBy { it.id }
    }

    /**
     * Studio scoring (03.md §3):
     * 4 (keyword + preferred genre) -> 3 (keyword) -> 2 (category) -> 1 (genre), tie-broken by popularity.
     */
    fun filterByStudio(studio: StudioItem, allItems: List<MediaItem>): List<MediaItem> {
        val scored = allItems.mapNotNull { item ->
            val titleLower = item.title.lowercase(Locale.US)
            val hasKeyword = studio.matchKeywords.any { kw -> titleLower.contains(kw) }
            val hasPreferredGenre = item.genres.any { g -> studio.preferredGenres.any { pg -> g.equals(pg, ignoreCase = true) } }
            val hasCategory = studio.matchCategories.any { c -> item.category.equals(c, ignoreCase = true) }
            val hasGenre = item.genres.any { g -> studio.matchGenres.any { mg -> g.equals(mg, ignoreCase = true) } }

            val score = when {
                hasKeyword && hasPreferredGenre -> 4
                hasKeyword -> 3
                hasCategory -> 2
                hasGenre -> 1
                else -> 0
            }
            if (score > 0) item to score else null
        }
        return scored
            .sortedWith(
                compareByDescending<Pair<MediaItem, Int>> { it.second }
                    .thenByDescending { it.first.popularity }
            )
            .map { it.first }
    }

    /**
     * ni(R): picks unique non-duplicate showcase thumbnails across the 10 studios,
     * processing smallest studio pools first.
     */
    fun computeStudioThumbnails(allItems: List<MediaItem>): Map<String, String> {
        val pools = StardustyCuratedCatalog.studios.map { studio ->
            studio.id to filterByStudio(studio, allItems)
        }.sortedBy { it.second.size }

        val usedUrls = HashSet<String>()
        val result = HashMap<String, String>()
        for ((studioId, pool) in pools) {
            val chosen = pool.firstOrNull { item ->
                val url = item.cardImageUrl.ifBlank { item.backgroundImageUrl }
                url.isNotBlank() && url !in usedUrls
            }

            val url = chosen?.let { it.cardImageUrl.ifBlank { it.backgroundImageUrl } }.orEmpty()
            if (url.isNotBlank()) {
                usedUrls += url
                result[studioId] = url
            }
        }
        return result
    }

    /**
     * Primary, Regional, Specialty & Personal Tab projection (lt pipeline in 02.md).
     */
    fun projectTabItems(
        tabId: String,
        allItems: List<MediaItem>,
        watchlistIds: Set<Long>,
        subTab: String = "All",
        sort: CatalogSortOption = CatalogSortOption.POPULAR,
        typeFilter: String = "All", // All, Movies, Series
        genreFilter: String = "All",
        yearFilter: String = "All",
        azLetter: String = "ALL"
    ): List<MediaItem> {
        val base = when (tabId.lowercase(Locale.US)) {
            "movies" -> allItems.filter {
                it.type == MediaType.MOVIE &&
                    !CatalogTaxonomy.isAnimeItem(it) &&
                    !it.isLive &&
                    it.catalogStatus != "coming-soon"
            }
            "tv", "series" -> allItems.filter {
                it.type == MediaType.SERIES &&
                    !CatalogTaxonomy.isAnimeItem(it) &&
                    !it.isLive &&
                    it.catalogStatus != "coming-soon"
            }
            "discover", "nextpage" -> allItems.filter {
                !it.isLive && it.catalogStatus != "coming-soon"
            }
            "bollywood" -> {
                val bollyPool = allItems.filter { CatalogTaxonomy.isBollywoodItem(it) }
                when (subTab) {
                    "Indian Dramas & Serials" -> bollyPool.filter { it.type == MediaType.SERIES }
                    "Hindi Movies" -> bollyPool.filter { item ->
                        item.type == MediaType.MOVIE &&
                            item.genres.none { g -> g.equals("South Indian", true) || g.equals("Punjabi", true) }
                    }
                    "South Indian" -> bollyPool.filter { item ->
                        item.genres.any { g -> g.equals("South Indian", true) } ||
                            item.originalLanguage in CatalogTaxonomy.southIndianLanguages
                    }
                    "Punjabi & Regional" -> bollyPool.filter { item ->
                        item.genres.any { g -> g.equals("Punjabi", true) } ||
                            item.originalLanguage in CatalogTaxonomy.punjabiRegionalLanguages
                    }
                    else -> bollyPool
                }
            }
            "anime" -> allItems.filter { CatalogTaxonomy.isAnimeItem(it) }
            "kdrama" -> allItems.filter { CatalogTaxonomy.isKdramaItem(it) }
            "pakistani" -> {
                val pakPool = allItems.filter { CatalogTaxonomy.isPakistaniItem(it) }
                when (subTab) {
                    "Dramas & Serials" -> pakPool.filter { it.type == MediaType.SERIES }
                    "Lollywood Movies" -> pakPool.filter { it.type == MediaType.MOVIE }
                    else -> pakPool
                }
            }
            "sports" -> {
                val sportsPool = allItems.filter { CatalogTaxonomy.isSportsItem(it) }
                when (subTab) {
                    "Cricket Movies & Series" -> sportsPool.filter {
                        it.title.contains("cricket", true) ||
                            it.synopsis.contains("cricket", true) ||
                            it.genres.any { g -> g.equals("Cricket", true) }
                    }
                    "Kabaddi & Football" -> sportsPool.filter {
                        it.title.contains("kabaddi", true) ||
                            it.title.contains("football", true) ||
                            it.title.contains("soccer", true) ||
                            it.genres.any { g -> g.equals("Kabaddi", true) || g.equals("Football", true) }
                    }
                    "Docs & Biopics" -> sportsPool.filter {
                        it.genres.any { g -> g.equals("Documentary", true) || g.equals("Biography", true) }
                    }
                    else -> sportsPool
                }
            }
            "popular" -> allItems.filter { !it.isLive && it.matchScore >= 96 }
            "atoz" -> {
                val nonLive = allItems.filter { !it.isLive }
                val sorted = nonLive.sortedWith { a, b -> a.title.compareTo(b.title, ignoreCase = true) }
                when (azLetter.uppercase(Locale.US)) {
                    "ALL" -> sorted
                    "#" -> sorted.filter { it.title.firstOrNull()?.isLetter() != true }
                    else -> {
                        val ch = azLetter.firstOrNull()
                        if (ch != null) sorted.filter { it.title.firstOrNull()?.uppercaseChar() == ch }
                        else sorted
                    }
                }
            }
            "mylist" -> allItems.filter { it.id in watchlistIds }
            else -> allItems
        }

        val filtered = base.filter { item ->
            val matchesType = when (typeFilter) {
                "Movies" -> item.type == MediaType.MOVIE
                "Series" -> item.type == MediaType.SERIES
                else -> true
            }
            val matchesGenre = genreFilter == "All" ||
                item.genres.any { it.equals(genreFilter, ignoreCase = true) }
            val matchesYear = yearFilter == "All" || item.year == yearFilter
            matchesType && matchesGenre && matchesYear
        }

        if (tabId.equals("atoz", ignoreCase = true)) {
            return filtered
        }

        return when (sort) {
            CatalogSortOption.POPULAR -> filtered
            CatalogSortOption.NEWEST -> filtered.sortedByDescending { it.releaseDate.ifBlank { it.year } }
            CatalogSortOption.RECENTLY_ADDED -> filtered.sortedWith(
                compareByDescending<MediaItem> { !it.catalogStatus.isNullOrBlank() }
                    .thenByDescending { it.catalogStatusDate ?: it.releaseDate }
            )
        }
    }

    /**
     * Client Search Merge & Fuzzy Ranking (ce + si in 03.md §1).
     */
    fun rankSearchResults(
        query: String,
        remoteItems: List<MediaItem>,
        localCatalog: List<MediaItem>,
        typeFilter: String = "all",
        genreFilter: String = "All",
        sort: SearchSortOption = SearchSortOption.RELEVANCE,
        downloadedIds: Set<Long> = emptySet()
    ): List<MediaItem> {
        val store = CatalogStore()
        store.ingest(remoteItems)
        if (query.trim().length >= 2) {
            store.ingest(localCatalog.filter { computeFuzzyRelevance(query, it) > 0 })
        } else if (query.isBlank()) {
            store.ingest(localCatalog)
        }

        val filtered = store.snapshot().filter { item ->
            val matchesType = when (typeFilter.lowercase(Locale.US)) {
                "all" -> true
                "movie", "movies" -> item.type == MediaType.MOVIE
                "tv", "series" -> item.type == MediaType.SERIES
                "sports" -> CatalogTaxonomy.isSportsItem(item)
                "anime" -> CatalogTaxonomy.isAnimeItem(item)
                "kdrama" -> CatalogTaxonomy.isKdramaItem(item)
                "bollywood" -> CatalogTaxonomy.isBollywoodItem(item)
                "pakistani" -> CatalogTaxonomy.isPakistaniItem(item)
                "downloaded only", "downloaded" -> item.id in downloadedIds
                else -> true
            }
            val matchesGenre = genreFilter == "All" ||
                item.genres.any { it.equals(genreFilter, ignoreCase = true) }
            matchesType && matchesGenre
        }

        return when (sort) {
            SearchSortOption.RELEVANCE -> {
                if (query.isBlank()) filtered
                else filtered.sortedWith(
                    compareByDescending<MediaItem> { computeFuzzyRelevance(query, it) }
                        .thenByDescending { it.popularity }
                )
            }
            SearchSortOption.POPULAR -> filtered.sortedByDescending { it.popularity }
            SearchSortOption.TOP_RATED -> filtered.sortedByDescending { it.numericRating }
            SearchSortOption.NEWEST -> filtered.sortedByDescending { it.releaseDate.ifBlank { it.year } }
        }
    }

    fun normalizeNumerals(input: String): String {
        var s = input.lowercase(Locale.US).trim()
        val replacements = listOf(
            Regex("\\bviii\\b") to "8",
            Regex("\\bvii\\b") to "7",
            Regex("\\bvi\\b") to "6",
            Regex("\\biv\\b") to "4",
            Regex("\\biii\\b") to "3",
            Regex("\\bii\\b") to "2",
            Regex("\\bv\\b") to "5"
        )
        for ((pattern, digit) in replacements) {
            s = s.replace(pattern, digit)
        }
        return s.replace(Regex("[^a-z0-9\\s]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    fun computeFuzzyRelevance(rawQuery: String, item: MediaItem): Int {
        val q = normalizeNumerals(rawQuery)
        if (q.isBlank()) return 1
        val titleNorm = normalizeNumerals(item.title)
        if (titleNorm == q) return 100
        if (titleNorm.startsWith(q)) return 85
        if (titleNorm.contains(q)) return 70

        val tokens = q.split(" ").filter { it.length >= 2 }
        if (tokens.isNotEmpty() && tokens.all { t -> titleNorm.contains(t) }) return 55

        // Levenshtein fuzzy tolerance on title or words
        if (q.length >= 4) {
            val maxDist = if (q.length <= 6) 1 else 2
            if (levenshtein(q, titleNorm.take(q.length + 2)) <= maxDist) return 45
            val titleWords = titleNorm.split(" ")
            if (tokens.isNotEmpty() && tokens.all { qt ->
                    titleWords.any { tw -> levenshtein(qt, tw) <= 1 }
                }
            ) {
                return 40
            }
        }

        if (item.cast.any { normalizeNumerals(it).contains(q) }) return 32
        if (normalizeNumerals(item.director).contains(q)) return 30
        if (item.genres.any { normalizeNumerals(it).contains(q) }) return 24
        if (item.originCountries.any { it.equals(q, ignoreCase = true) }) return 20
        if (normalizeNumerals(item.synopsis).contains(q)) return 14
        return 0
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = min(min(curr[j] + 1, prev[j + 1] + 1), prev[j] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
