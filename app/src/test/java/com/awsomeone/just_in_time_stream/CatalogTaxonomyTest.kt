package com.awsomeone.just_in_time_stream

import com.awsomeone.just_in_time_stream.core.network.api.CatalogProjector
import com.awsomeone.just_in_time_stream.core.network.api.CatalogTaxonomy
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTaxonomyTest {

    @Test
    fun tmdbGenres_areMappedByMediaType() {
        assertEquals(
            listOf("Drama", "Sci-Fi", "Romance"),
            CatalogTaxonomy.tmdbGenres(listOf(18, 878, 10749), MediaType.MOVIE)
        )
        assertEquals(
            listOf("Drama", "Action & Adventure", "Sci-Fi & Fantasy"),
            CatalogTaxonomy.tmdbGenres(listOf(18, 10759, 10765), MediaType.SERIES)
        )
    }

    @Test
    fun koreanDrama_requiresKoreanSeriesAndDramaGenre() {
        assertTrue(CatalogTaxonomy.isKoreanDrama(MediaType.SERIES, "ko", listOf("Drama", "Romance")))
        assertFalse(CatalogTaxonomy.isKoreanDrama(MediaType.SERIES, "ko", listOf("Reality", "Talk")))
        assertFalse(CatalogTaxonomy.isKoreanDrama(MediaType.MOVIE, "ko", listOf("Drama")))
        assertFalse(CatalogTaxonomy.isKoreanDrama(MediaType.SERIES, "en", listOf("Drama")))
    }

    @Test
    fun anime_requiresJapaneseAnimation() {
        assertTrue(CatalogTaxonomy.isAnime("ja", listOf("Animation")))
        assertFalse(CatalogTaxonomy.isAnime("ja", listOf("Drama")))
        assertFalse(CatalogTaxonomy.isAnime("ko", listOf("Animation")))
    }

    @Test
    fun displayMetadata_omitsUnknownValuesWithoutBlankSeparators() {
        val item = MediaItem(
            id = 1L,
            title = "Unknown Metadata",
            rating = "",
            year = "",
            duration = "",
            ageRating = ""
        )

        assertEquals("", item.displayMetadata)
    }

    @Test
    fun seriesTab_excludesAnimeAndKeepsKDrama() {
        val kDrama = MediaItem(
            id = 1L,
            title = "Korean Drama",
            type = MediaType.SERIES,
            category = "kdrama",
            rating = "8.0",
            genres = listOf("K-Drama", "Drama")
        )
        val animeSeries = MediaItem(
            id = 2L,
            title = "Anime Series",
            type = MediaType.SERIES,
            category = "anime",
            rating = "8.5",
            genres = listOf("Anime", "Animation")
        )
        val items = listOf(kDrama, animeSeries)

        val projected = CatalogProjector.projectTabItems(
            tabId = "tv",
            allItems = items,
            watchlistIds = emptySet()
        )

        assertEquals(listOf(kDrama.id), projected.map { it.id })
    }

    @Test
    fun animeTab_containsOnlyAnimeItems() {
        val anime = MediaItem(
            id = 10L,
            title = "Anime",
            type = MediaType.SERIES,
            category = "anime",
            genres = listOf("Anime", "Animation")
        )
        val nonAnime = MediaItem(
            id = 11L,
            title = "K-Drama",
            type = MediaType.SERIES,
            category = "kdrama",
            genres = listOf("K-Drama", "Drama")
        )

        val projected = CatalogProjector.projectTabItems(
            tabId = "anime",
            allItems = listOf(anime, nonAnime),
            watchlistIds = emptySet()
        )

        assertEquals(listOf(anime.id), projected.map { it.id })
    }
}
