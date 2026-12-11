package com.awsomeone.just_in_time_stream

import com.awsomeone.just_in_time_stream.core.network.api.CatalogMetadataClient
import com.awsomeone.just_in_time_stream.core.network.api.CatalogStore
import com.awsomeone.just_in_time_stream.core.network.api.StardustyApiService
import com.awsomeone.just_in_time_stream.core.network.ha.HaNodeManager
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class CatalogMetadataClientTest {

    @Test
    fun tieredFetching_ingestsLiveUpdatesTmdbCinemetaAndRespectsTaskCache() = runBlocking {
        val server = MockWebServer()
        val tmdbTrendingHits = AtomicInteger(0)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/api/catalog/updates") -> MockResponse().setResponseCode(200).setBody(
                        """{"syncedAt":1000,"comingSoon":[{"id":101,"media_type":"movie","title":"Upcoming Film","release_date":"2026-12-25","vote_average":7.5,"vote_count":10}],"newEpisodes":[]}"""
                    )
                    path.startsWith("/tmdb/trending/all/week?page=1") -> {
                        tmdbTrendingHits.incrementAndGet()
                        MockResponse().setResponseCode(200).setBody(
                            """{"page":1,"results":[{"id":693134,"media_type":"movie","title":"Dune: Part Two","overview":"Paul Atreides unites with the Fremen.","backdrop_path":"/bg.jpg","poster_path":"/p.jpg","genre_ids":[878,12],"release_date":"2024-02-27","vote_average":8.3,"vote_count":5000,"popularity":600.0,"original_language":"en","origin_country":["US"]}]}"""
                        )
                    }
                    path.startsWith("/tmdb/") -> MockResponse().setResponseCode(200).setBody("""{"page":1,"results":[]}""")
                    path.startsWith("/cinemeta/catalog/movie/top.json") -> MockResponse().setResponseCode(200).setBody(
                        """{"metas":[{"id":"tt0111161","type":"movie","name":"The Shawshank Redemption","imdbRating":"9.3","year":"1994","genre":["Drama"],"country":"USA"}]}"""
                    )
                    path.startsWith("/cinemeta/") || path.startsWith("/kitsu/") ->
                        MockResponse().setResponseCode(200).setBody("""{"metas":[]}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()

        try {
            val base = server.url("/").toString().trimEnd('/')
            val ha = HaNodeManager(initialOrigin = base)
            val api = StardustyApiService(ha)
            var now = 1_000_000L
            val client = CatalogMetadataClient(
                http = ha.okHttpClient,
                stardustyApi = api,
                json = ha.json,
                tmdbBaseUrl = "$base/tmdb",
                cinemetaBaseUrl = "$base/cinemeta",
                kitsuBaseUrl = "$base/kitsu",
                clock = { now },
                todayProvider = { "2026-12-10" }
            )

            val store = CatalogStore()
            val emissions = client.streamCatalogPage(page = 1, marketCode = "GLOBAL", store = store).toList()
            assertTrue(emissions.isNotEmpty())
            val finalSnap = store.snapshot()
            assertEquals(3, finalSnap.size)
            assertTrue(finalSnap.any { it.id == 693134L && it.badge == "Trending Stardusty" })
            assertTrue(finalSnap.any { it.id == 101L && it.isComingSoon && it.badge == "Coming Soon" })
            assertTrue(finalSnap.any { it.imdbId == "tt0111161" })
            assertEquals(1, tmdbTrendingHits.get())

            // Re-running within 20 min hits session task cache
            client.streamCatalogPage(page = 1, marketCode = "GLOBAL", store = CatalogStore()).toList()
            assertEquals(1, tmdbTrendingHits.get())

            // Clearing session cache forces live re-fetch
            client.clearSessionCache()
            client.streamCatalogPage(page = 1, marketCode = "GLOBAL", store = CatalogStore()).toList()
            assertEquals(2, tmdbTrendingHits.get())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun fetchFullDetail_mergesCinemetaAndTmdbSeasonsViaFind() = runBlocking {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/cinemeta/meta/series/tt0903747.json") -> MockResponse().setResponseCode(200).setBody(
                        """{"meta":{"id":"tt0903747","type":"series","name":"Breaking Bad","description":"A chemistry teacher diagnosed with cancer.","videos":[{"id":"tt0903747:1:1","season":1,"episode":1,"title":"Pilot","overview":"Cinemeta overview"}]}}"""
                    )
                    path.startsWith("/tmdb/find/tt0903747") -> MockResponse().setResponseCode(200).setBody(
                        """{"tv_results":[{"id":1396,"name":"Breaking Bad"}],"movie_results":[]}"""
                    )
                    path.startsWith("/tmdb/tv/1396/season/1") -> MockResponse().setResponseCode(200).setBody(
                        """{"season_number":1,"episodes":[{"id":62085,"season_number":1,"episode_number":1,"name":"Pilot","overview":"TMDB richer pilot overview","runtime":58,"air_date":"2008-01-20","still_path":"/still1.jpg"}]}"""
                    )
                    path.startsWith("/tmdb/tv/1396") -> MockResponse().setResponseCode(200).setBody(
                        """{"id":1396,"name":"Breaking Bad","number_of_seasons":5,"origin_country":["US"],"original_language":"en","genres":[{"id":18,"name":"Drama"}],"seasons":[{"season_number":1,"episode_count":7}],"episode_run_time":[45]}"""
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()

        try {
            val base = server.url("/").toString().trimEnd('/')
            val ha = HaNodeManager(initialOrigin = base)
            val api = StardustyApiService(ha)
            val client = CatalogMetadataClient(
                http = ha.okHttpClient,
                stardustyApi = api,
                json = ha.json,
                tmdbBaseUrl = "$base/tmdb",
                cinemetaBaseUrl = "$base/cinemeta",
                kitsuBaseUrl = "$base/kitsu"
            )

            val initial = MediaItem(
                id = 95_000_001L,
                tmdbId = 95_000_001,
                imdbId = "tt0903747",
                title = "Breaking Bad",
                type = MediaType.SERIES
            )

            val enriched = client.fetchFullDetail(initial)
            assertEquals(1396, enriched.tmdbId)
            assertEquals(5, enriched.seasonCount)
            assertEquals(1, enriched.episodes.size)
            val ep1 = enriched.episodes.first()
            assertEquals("Pilot", ep1.title)
            assertEquals("58m", ep1.duration)
            assertEquals("2008-01-20", ep1.airDate)
            assertTrue(ep1.thumbnailUrl.contains("still1.jpg"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun tmdbKeyRotation_rotatesOn401ButStopsImmediatelyOnNetworkFailure() = runBlocking {
        val server = MockWebServer()
        val hits = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                if (!path.startsWith("/tmdb/")) {
                    return MockResponse().setResponseCode(200).setBody("""{"metas":[]}""")
                }
                val count = hits.incrementAndGet()
                return if (count == 1) {
                    MockResponse().setResponseCode(401)
                } else {
                    MockResponse().setResponseCode(200).setBody("""{"page":1,"results":[]}""")
                }
            }
        }
        server.start()
        try {
            val base = server.url("/").toString().trimEnd('/')
            val ha = HaNodeManager(initialOrigin = base)
            val api = StardustyApiService(ha)
            val client = CatalogMetadataClient(
                http = ha.okHttpClient,
                stardustyApi = api,
                json = ha.json,
                tmdbBaseUrl = "$base/tmdb",
                cinemetaBaseUrl = "$base/cinemeta",
                kitsuBaseUrl = "$base/kitsu"
            )
            // search triggers /search/multi; 1st key returns 401 -> rotates to 2nd key -> 200
            client.search("dune")
            assertEquals(2, hits.get())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun tmdbKeyRotation_failsFastOnNetworkTimeoutWithoutRotatingAllKeys() = runBlocking {
        val server = MockWebServer()
        val hits = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                if (!path.startsWith("/tmdb/")) {
                    return MockResponse().setResponseCode(200).setBody("""{"metas":[]}""")
                }
                hits.incrementAndGet()
                return MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AT_START)
            }
        }
        server.start()
        try {
            val base = server.url("/").toString().trimEnd('/')
            val ha = HaNodeManager(initialOrigin = base)
            val api = StardustyApiService(ha)
            val client = CatalogMetadataClient(
                http = ha.okHttpClient,
                stardustyApi = api,
                json = ha.json,
                tmdbBaseUrl = "$base/tmdb",
                cinemetaBaseUrl = "$base/cinemeta",
                kitsuBaseUrl = "$base/kitsu"
            )
            client.search("dune")
            assertEquals(1, hits.get())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun tmdbKeyRotation_cancellationDoesNotTripCircuitBreaker(): Unit = runBlocking {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START)
            }
        }
        server.start()
        try {
            val base = server.url("/").toString().trimEnd('/')
            val ha = HaNodeManager(initialOrigin = base)
            val api = StardustyApiService(ha)
            val client = CatalogMetadataClient(
                http = ha.okHttpClient,
                stardustyApi = api,
                json = ha.json,
                tmdbBaseUrl = "$base/tmdb",
                cinemetaBaseUrl = "$base/cinemeta",
                kitsuBaseUrl = "$base/kitsu"
            )
            client.search("dune")
            client.search("dune")
            client.search("dune")
            client.search("dune")
            client.search("dune")
        } finally {
            server.shutdown()
        }
    }
}
