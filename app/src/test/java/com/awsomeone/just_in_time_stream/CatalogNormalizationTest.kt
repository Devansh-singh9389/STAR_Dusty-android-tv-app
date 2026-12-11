package com.awsomeone.just_in_time_stream

import com.awsomeone.just_in_time_stream.core.network.api.CatalogNormalization
import com.awsomeone.just_in_time_stream.core.network.api.CatalogStore
import com.awsomeone.just_in_time_stream.core.network.api.CinemetaMetaDto
import com.awsomeone.just_in_time_stream.core.network.api.NormalizationOptions
import com.awsomeone.just_in_time_stream.core.network.api.TmdbItemDto
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogNormalizationTest {

    @Test
    fun bayesianRating_appliesWeightedFormula() {
        // v = 500, r = 9.2 -> (0.5 * 9.2) + (0.5 * 7.2) = 8.2
        assertEquals(8.2, CatalogNormalization.bayesianRating(9.2, 500), 0.01)
        assertEquals(0.0, CatalogNormalization.bayesianRating(0.0, 100), 0.01)
    }

    @Test
    fun matchScore_clampsBetween85And99() {
        val high = CatalogNormalization.computeMatchScore(
            userFavoriteGenres = listOf("Action", "Sci-Fi", "Drama"),
            itemGenres = listOf("Action", "Sci-Fi", "Drama"),
            voteAverage = 9.5
        )
        val low = CatalogNormalization.computeMatchScore(
            userFavoriteGenres = listOf("Action"),
            itemGenres = listOf("Documentary"),
            voteAverage = 3.0
        )
        assertEquals(99, high)
        assertEquals(85, low)
    }

    @Test
    fun tmdbNormalizer_dropsUnreleasedLowVoteUnlessCatalogStatusOrSearch() {
        val dto = TmdbItemDto(
            id = 555L,
            mediaType = "movie",
            title = "Future Low Vote",
            releaseDate = "2026-06-01",
            voteAverage = 8.0,
            voteCount = 12
        )
        assertNull(CatalogNormalization.normalizeTmdbItem(dto, imageProxy = { it }))

        val comingSoon = dto.copy(catalogStatus = "coming-soon")
        assertNotNull(CatalogNormalization.normalizeTmdbItem(comingSoon, imageProxy = { it }))

        val searchAllowed = CatalogNormalization.normalizeTmdbItem(
            dto,
            options = NormalizationOptions(allowUnrated = true),
            imageProxy = { it }
        )
        assertNotNull(searchAllowed)
    }

    @Test
    fun tmdbNormalizer_autoCategorizesByOriginalLanguage() {
        val tamil = CatalogNormalization.normalizeTmdbItem(
            TmdbItemDto(id = 10L, mediaType = "movie", title = "Leo", originalLanguage = "ta", voteCount = 200, voteAverage = 7.5),
            imageProxy = { it }
        )!!
        assertEquals("bollywood", tamil.category)
        assertTrue("Bollywood" in tamil.genres && "South Indian" in tamil.genres)

        val punjabi = CatalogNormalization.normalizeTmdbItem(
            TmdbItemDto(id = 11L, mediaType = "movie", title = "Jatt", originalLanguage = "pa", voteCount = 200, voteAverage = 7.5),
            imageProxy = { it }
        )!!
        assertEquals("bollywood", punjabi.category)
        assertTrue("Punjabi" in punjabi.genres)

        val urdu = CatalogNormalization.normalizeTmdbItem(
            TmdbItemDto(id = 12L, mediaType = "tv", name = "Humsafar", originalLanguage = "ur", voteCount = 200, voteAverage = 8.4),
            imageProxy = { it }
        )!!
        assertEquals("pakistani", urdu.category)

        val kdrama = CatalogNormalization.normalizeTmdbItem(
            TmdbItemDto(id = 13L, mediaType = "tv", name = "Goblin", originalLanguage = "ko", genreIds = listOf(18), voteCount = 200, voteAverage = 8.7),
            imageProxy = { it }
        )!!
        assertEquals("kdrama", kdrama.category)

        val anime = CatalogNormalization.normalizeTmdbItem(
            TmdbItemDto(id = 14L, mediaType = "tv", name = "Frieren", originalLanguage = "ja", genreIds = listOf(16), voteCount = 200, voteAverage = 9.0),
            imageProxy = { it }
        )!!
        assertEquals("anime", anime.category)
    }

    @Test
    fun cinemetaNormalizer_filtersUnratedUnlessSearchOrLongDescription() {
        val unrated = CinemetaMetaDto(id = "tt1234567", type = "movie", name = "Obscure", imdbRating = "", description = "Short")
        assertNull(CatalogNormalization.normalizeCinemetaOrKitsuItem(unrated, MediaType.MOVIE))

        val searchAllowed = CatalogNormalization.normalizeCinemetaOrKitsuItem(
            unrated,
            MediaType.MOVIE,
            NormalizationOptions(allowUnrated = true)
        )
        assertNotNull(searchAllowed)
        assertTrue(searchAllowed!!.tmdbId >= 90_000_000)
    }

    @Test
    fun catalogStore_deduplicatesAndMergesPreferringRealTmdbAndStrippingLiveTv() {
        val store = CatalogStore()
        val cinemeta = MediaItem(
            id = 95_000_123L,
            tmdbId = 95_000_123,
            imdbId = "tt15239678",
            title = "Dune: Part Two",
            type = MediaType.MOVIE,
            synopsis = "Short",
            backgroundImageUrl = "https://images.metahub.space/bg.jpg",
            popularity = 50.0,
            matchScore = 90,
            genres = listOf("Sci-Fi")
        )
        val tmdb = MediaItem(
            id = 693134L,
            tmdbId = 693134,
            imdbId = "",
            title = "Dune: Part Two",
            type = MediaType.MOVIE,
            synopsis = "Paul Atreides unites with Chani and the Fremen while seeking revenge.",
            backgroundImageUrl = "https://stardusty.net/api/img?url=backdrop",
            popularity = 320.0,
            matchScore = 97,
            genres = listOf("Adventure"),
            recommendationMarkets = listOf("US")
        )
        val liveTv = MediaItem(id = 9999L, title = "Live News Channel", isLive = true)

        store.ingest(listOf(cinemeta, tmdb, liveTv))
        val snap = store.snapshot()
        assertEquals(1, snap.size)
        val merged = snap.first()
        assertEquals(693134L, merged.id)
        assertEquals("tt15239678", merged.imdbId)
        assertTrue(merged.backgroundImageUrl.contains("stardusty.net"))
        assertEquals(listOf("Sci-Fi", "Adventure"), merged.genres)
        assertEquals(listOf("US"), merged.recommendationMarkets)
    }
}
