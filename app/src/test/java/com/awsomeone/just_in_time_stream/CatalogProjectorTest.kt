package com.awsomeone.just_in_time_stream

import com.awsomeone.just_in_time_stream.core.network.api.CatalogProjector
import com.awsomeone.just_in_time_stream.core.network.api.HomeShelfRow
import com.awsomeone.just_in_time_stream.core.network.api.SearchSortOption
import com.awsomeone.just_in_time_stream.core.network.api.StardustyCuratedCatalog
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogProjectorTest {

    @Test
    fun buildHomeHero_strictlyFiltersHollywoodEnglishAndCapsAtFive() {
        val hollywood = (1..8).map { idx ->
            MediaItem(
                id = idx.toLong(),
                tmdbId = idx,
                title = "Hollywood $idx",
                type = MediaType.MOVIE,
                rating = "8.5",
                backgroundImageUrl = "https://image.tmdb.org/t/p/w780/bg$idx.jpg",
                originalLanguage = "en",
                originCountries = listOf("US"),
                matchScore = 97,
                popularity = 100.0 + idx
            )
        }
        val bollywood = MediaItem(
            id = 50L,
            tmdbId = 50,
            title = "Bollywood Hit",
            category = "bollywood",
            originalLanguage = "hi",
            originCountries = listOf("IN"),
            backgroundImageUrl = "https://image.tmdb.org/t/p/w780/in.jpg",
            matchScore = 99,
            popularity = 999.0
        )
        val comingSoon = MediaItem(
            id = 51L,
            tmdbId = 51,
            title = "Future Movie",
            catalogStatus = "coming-soon",
            originalLanguage = "en",
            originCountries = listOf("US"),
            backgroundImageUrl = "https://image.tmdb.org/t/p/w780/future.jpg",
            matchScore = 99
        )

        val hero = CatalogProjector.buildHomeHero(hollywood + bollywood + comingSoon, refreshSeed = 42L)
        assertEquals(5, hero.size)
        assertTrue(hero.none { it.id == 50L || it.id == 51L })
    }

    @Test
    fun regionalTop10_prioritizesMarketAndExcludesPakistaniOutsidePk() {
        val inItem = MediaItem(
            id = 1L,
            title = "India Hit",
            rating = "8.2",
            popularity = 50.0,
            recommendationMarkets = listOf("IN")
        )
        val pkItem = MediaItem(
            id = 2L,
            title = "Pakistani Drama",
            category = "pakistani",
            rating = "9.0",
            popularity = 500.0
        )
        val globalItem = MediaItem(
            id = 3L,
            title = "Global Hit",
            rating = "8.0",
            popularity = 300.0
        )

        val shelvesIn = CatalogProjector.buildHomeShelves(
            allItems = listOf(inItem, pkItem, globalItem),
            continueWatching = emptyList(),
            downloadedMedia = emptyList(),
            watchHistory = emptyList(),
            marketCode = "IN",
            refreshSeed = 7L
        )
        val top10In = shelvesIn.filterIsInstance<HomeShelfRow.MediaRow>().first { it.id == "top_10" }
        assertEquals("Top 10 in India today", top10In.title)
        assertEquals(listOf(1L, 3L), top10In.items.map { it.id })
        assertFalse(top10In.items.any { it.id == 2L })
    }

    @Test
    fun newIn4kAndNewReleases_pinUpdatesAndFilterRatings() {
        val comingSoon = MediaItem(
            id = 1L,
            title = "Upcoming",
            catalogStatus = "coming-soon",
            catalogStatusDate = "2026-12-20",
            releaseDate = "2026-12-20",
            rating = "7.0"
        )
        val newEp = MediaItem(
            id = 2L,
            title = "Fresh Ep",
            type = MediaType.SERIES,
            catalogStatus = "new-episode",
            catalogStatusDate = "2026-12-10",
            releaseDate = "2026-12-01",
            rating = "8.4"
        )
        val high4k = MediaItem(
            id = 3L,
            title = "4K Masterpiece",
            releaseDate = "2026-11-15",
            rating = "8.1"
        )

        val shelves = CatalogProjector.buildHomeShelves(
            allItems = listOf(high4k, newEp, comingSoon),
            continueWatching = emptyList(),
            downloadedMedia = emptyList(),
            watchHistory = emptyList(),
            marketCode = "GLOBAL",
            refreshSeed = 99L,
            today = "2026-12-10"
        ).filterIsInstance<HomeShelfRow.MediaRow>()

        val row4k = shelves.first { it.id == "new_in_4k" }
        assertTrue(row4k.show4KBadges)
        assertEquals(listOf(2L, 3L).toSet(), row4k.items.map { it.id }.toSet())

        val newRel = shelves.first { it.id == "new_releases" }
        assertEquals(1L, newRel.items[0].id) // coming-soon pinned first
        assertEquals(2L, newRel.items[1].id) // new-episode pinned second
    }

    @Test
    fun studioThumbnails_assignsUniqueUrlsWithoutDuplicates() {
        val items = listOf(
            MediaItem(id = 1L, title = "Avengers: Endgame", genres = listOf("Action", "Sci-Fi"), cardImageUrl = "https://img/avengers.jpg", popularity = 500.0),
            MediaItem(id = 2L, title = "Spider-Man: No Way Home", genres = listOf("Action"), cardImageUrl = "https://img/spiderman.jpg", popularity = 400.0),
            MediaItem(id = 3L, title = "Breaking Bad", genres = listOf("Crime", "Drama"), cardImageUrl = "https://img/bb.jpg", popularity = 600.0),
            MediaItem(id = 4L, title = "Spirited Away", category = "anime", genres = listOf("Anime", "Fantasy"), cardImageUrl = "https://img/spirited.jpg", popularity = 450.0)
        )
        val thumbs = CatalogProjector.computeStudioThumbnails(items)
        val values = thumbs.values.toList()
        assertEquals(values.size, values.distinct().size)
    }

    @Test
    fun ottHeuristics_andFuzzyRomanNumeralSearchWorkAccurately() {
        val anime = MediaItem(id = 1L, title = "Demon Slayer", category = "anime", genres = listOf("Anime"))
        val dune2 = MediaItem(id = 2L, title = "Dune: Part II", matchScore = 97, popularity = 500.0)
        val bolly = MediaItem(id = 3L, title = "Pathaan", category = "bollywood", genres = listOf("Bollywood"))

        assertEquals(listOf(1L), CatalogProjector.filterByOttService("crunchyroll", listOf(anime, dune2, bolly)).map { it.id })
        assertEquals(listOf(3L), CatalogProjector.filterByOttService("zee5", listOf(anime, dune2, bolly)).map { it.id })
        assertEquals(listOf(2L), CatalogProjector.filterByOttService("netflix", listOf(anime, dune2, bolly)).map { it.id })

        val ranked = CatalogProjector.rankSearchResults(
            query = "dune part 2",
            remoteItems = emptyList(),
            localCatalog = listOf(anime, dune2, bolly),
            sort = SearchSortOption.RELEVANCE
        )
        assertEquals(2L, ranked.first().id)
        assertTrue(StardustyCuratedCatalog.ottPlatforms.size >= 45)
    }
}
