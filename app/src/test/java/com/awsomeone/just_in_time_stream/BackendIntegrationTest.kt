package com.awsomeone.just_in_time_stream

import com.awsomeone.just_in_time_stream.core.media.subtitle.SubtitleTimingWrapper
import com.awsomeone.just_in_time_stream.core.network.api.CatalogStore
import com.awsomeone.just_in_time_stream.core.network.api.CinemetaCatalogResponse
import com.awsomeone.just_in_time_stream.core.network.api.DubLanguagesResponse
import com.awsomeone.just_in_time_stream.core.network.api.ResolveStreamResponse
import com.awsomeone.just_in_time_stream.core.network.api.StardustyCuratedCatalog
import com.awsomeone.just_in_time_stream.core.network.cache.LruStreamCache
import com.awsomeone.just_in_time_stream.core.network.ha.HaNodeManager
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendIntegrationTest {

    @Test
    fun lruStreamCache_evictsAndRespectsTtlAndLiveBypass() {
        var now = 1_000L
        val cache = LruStreamCache(maxEntries = 2, ttlMs = 600_000L, clock = { now })

        val r1 = ResolveStreamResponse(proxiedStreams = listOf("/api/hls-proxy?url=1"), isLive = false)
        val r2 = ResolveStreamResponse(proxiedStreams = listOf("/api/hls-proxy?url=2"), isLive = false)
        val r3 = ResolveStreamResponse(proxiedStreams = listOf("/api/hls-proxy?url=3"), isLive = false)
        val live = ResolveStreamResponse(proxiedStreams = listOf("/api/hls-proxy?url=live"), isLive = true)

        cache.put("k1", r1)
        cache.put("k2", r2)
        cache.put("live", live)
        assertNull(cache.get("live"))

        cache.put("k3", r3)
        assertNull(cache.get("k1")) // evicted oldest
        assertNotNull(cache.get("k2"))

        now += 700_000L
        assertNull(cache.get("k2")) // expired TTL
    }

    @Test
    fun subtitleTimingWrapper_shiftsTimestampsAndClampsAtZero() {
        val sample = """
            WEBVTT

            1
            00:00:01.000 --> 00:00:03.500
            Hello world
        """.trimIndent()

        val forward = SubtitleTimingWrapper.shiftWebVtt(sample, 500)
        assertTrue(forward.contains("00:00:01.500 --> 00:00:04.000"))

        val clamped = SubtitleTimingWrapper.shiftWebVtt(sample, -2000)
        assertTrue(clamped.contains("00:00:00.000 --> 00:00:01.500"))
    }

    @Test
    fun stardustyApiSerialization_parsesResolveStreamAndDubs() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val streamJson = """
            {
              "streams": ["https://example.com/playlist.m3u8"],
              "proxiedStreams": ["/api/hls-proxy?url=https%3A%2F%2Fexample.com%2Fplaylist.m3u8"],
              "qualitySources": {"1080": "/api/hls-proxy?url=1080", "availableHeights": [1080, 720]},
              "subtitles": [{"label": "English", "lang": "en", "url": "/api/subtitle-proxy?url=sub"}],
              "dubTracks": [{"id": "vr:hi:vega", "lang": "hi", "languageName": "Hindi", "nativeName": "हिन्दी", "label": "Hindi", "sourceType": "hls-dub", "streamUrl": "/api/hls-master?v=abc", "provider": "VidRock"}],
              "activeServer": "vidqueen_auto"
            }
        """.trimIndent()

        val parsed = json.decodeFromString<ResolveStreamResponse>(streamJson)
        assertEquals(1, parsed.proxiedStreams.size)
        assertEquals("/api/hls-proxy?url=1080", parsed.qualitySources?.q1080)
        assertEquals("en", parsed.subtitles.first().lang)

        val dubJson = """{"dubTracks": [{"id": "1", "lang": "hi", "languageName": "Hindi", "nativeName": "हिन्दी", "label": "Hindi", "sourceType": "hls-dub", "provider": "VidRock"}]}"""
        val dubParsed = json.decodeFromString<DubLanguagesResponse>(dubJson)
        assertEquals("hi", dubParsed.dubTracks.first().lang)
    }

    @Test
    fun haNodeManager_failsOverOn503AndRespectsCooldown() = runBlocking {
        val primary = MockWebServer()
        val backup = MockWebServer()
        primary.start()
        backup.start()

        try {
            val primaryUrl = primary.url("/").toString().trimEnd('/')
            val backupUrl = backup.url("/").toString().trimEnd('/')

            // Remote config points primary + backup
            val cfgJson = """{"version":"1","primary_api":"$primaryUrl","backup_apis":["$backupUrl"],"media_cdn_base":"https://cdn.stardusty.net"}"""
            primary.enqueue(MockResponse().setResponseCode(200).setBody(cfgJson))
            primary.enqueue(MockResponse().setResponseCode(200).setBody(cfgJson))

            // Primary returns 503 on /api/catalog/updates, backup returns 200
            primary.enqueue(MockResponse().setResponseCode(200).setBody("""{"status":"ok","node":"node-alpha","ts":1}"""))
            primary.enqueue(MockResponse().setResponseCode(503))
            backup.enqueue(MockResponse().setResponseCode(200).setBody("""{"syncedAt":123,"comingSoon":[],"newEpisodes":[]}"""))

            val ha = HaNodeManager(initialOrigin = primaryUrl)
            ha.fetchRemoteConfigIfNeeded(force = true)

            val result = ha.executeGet("/api/catalog/updates", isHeavyResolution = true)
            assertTrue(result.contains("syncedAt"))
            assertTrue(ha.isNodeInCooldown(primaryUrl))
            assertEquals("https://cdn.stardusty.net/api/img?url=x", ha.resolveMediaUrl("/api/img?url=x"))
        } finally {
            primary.shutdown()
            backup.shutdown()
        }
    }

    @Test
    fun cinemetaDto_parsesGenreAltAndBlankRating() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val payload = """
            {
              "metas": [
                {
                  "id": "tt36475261",
                  "type": "series",
                  "name": "Pride and Prejudice",
                  "genre": ["Drama", "Romance"],
                  "imdbRating": "",
                  "year": "2026–"
                }
              ]
            }
        """.trimIndent()
        val parsed = json.decodeFromString<CinemetaCatalogResponse>(payload)
        assertEquals(1, parsed.metas.size)
        assertEquals(listOf("Drama", "Romance"), parsed.metas.first().resolvedGenres)
    }

    @Test
    fun catalogStore_startsEmptyAndHas40Markets45OttAnd10Studios() {
        val store = CatalogStore()
        assertTrue(store.snapshot().isEmpty())
        assertTrue(StardustyCuratedCatalog.markets.size >= 41) // GLOBAL + 40 countries
        assertTrue(StardustyCuratedCatalog.ottPlatforms.size >= 45)
        assertEquals(10, StardustyCuratedCatalog.studios.size)
    }
}
