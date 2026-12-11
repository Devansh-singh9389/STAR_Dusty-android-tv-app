package com.awsomeone.just_in_time_stream.core.network.api

import com.awsomeone.just_in_time_stream.core.network.cache.LruStreamCache
import com.awsomeone.just_in_time_stream.core.network.ha.HaNodeManager
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Typed client for all Stardusty Express backend endpoints behind HaNodeManager.
 */
class StardustyApiService(
    private val ha: HaNodeManager,
    private val streamCache: LruStreamCache = LruStreamCache()
) {
    private val json = ha.json

    suspend fun getCatalogUpdates(): CatalogUpdatesResponse {
        val raw = runCatching {
            ha.executeGet("/api/catalog/updates", isHeavyResolution = false, customTimeoutMs = 6_500L)
        }.getOrElse {
            ha.executeGet("/api/catalog/updates", isHeavyResolution = false, customTimeoutMs = 6_500L)
        }
        return json.decodeFromString(raw)
    }

    suspend fun getTitleLogo(type: String, tmdbId: Int): String? {
        if (tmdbId <= 0 || tmdbId >= 90_000_000) return null
        val raw = ha.executeGet("/api/title-logo?type=$type&id=$tmdbId")
        val dto = json.decodeFromString<TitleLogoResponse>(raw)
        val path = dto.logoPath?.takeIf { LOGO_PATH_REGEX.matches(it) } ?: return null
        return buildImageProxyUrl("https://image.tmdb.org/t/p/original$path")
    }

    suspend fun getTrailerKey(type: String, tmdbId: Int, title: String = ""): String? {
        if (tmdbId in 1 until 90_000_000) {
            val primaryKey = runCatching {
                val raw = ha.executeGet("/api/trailer?type=$type&id=$tmdbId")
                json.decodeFromString<TrailerResponse>(raw).key?.takeIf { YOUTUBE_KEY_REGEX.matches(it) }
            }.getOrNull()
            if (primaryKey != null) return primaryKey
        }
        val qs = buildQuery(
            "type" to type,
            "id" to if (tmdbId in 1 until 90_000_000) tmdbId.toString() else "",
            "title" to title
        )
        if (qs.isBlank()) return null
        return runCatching {
            val raw = ha.executeGet("/api/resolve-youtube?$qs")
            json.decodeFromString<ResolveYoutubeResponse>(raw).youtubeId
                .takeIf { it.isNotBlank() && YOUTUBE_KEY_REGEX.matches(it) }
        }.getOrNull()
    }

    companion object {
        private val LOGO_PATH_REGEX = Regex("^/[a-zA-Z0-9_-][a-zA-Z0-9._-]*$")
        private val YOUTUBE_KEY_REGEX = Regex("^[\\w-]{11}$")
    }

    suspend fun resolveStream(
        type: String,
        imdbId: String,
        tmdbId: Int,
        season: Int = 1,
        episode: Int = 1,
        title: String,
        category: String = "",
        server: String = "vidqueen_auto",
        isLive: Boolean = false
    ): ResolveStreamResponse {
        val identifier = imdbId.ifBlank { if (tmdbId in 1 until 90_000_000) tmdbId.toString() else title }
        val cacheKey = LruStreamCache.buildKey(type, identifier, season, episode, server)
        if (!isLive) {
            streamCache.get(cacheKey)?.let { return it }
        }

        val qs = buildQuery(
            "type" to type,
            "imdbId" to imdbId.takeIf { it.startsWith("tt") }.orEmpty(),
            "tmdbId" to if (tmdbId in 1 until 90_000_000) tmdbId.toString() else "",
            "season" to season.toString(),
            "episode" to episode.toString(),
            "title" to title,
            "category" to category,
            "server" to server,
            "isLive" to if (isLive) "1" else ""
        )
        val raw = ha.executeGet("/api/resolve-stream?$qs", isHeavyResolution = true)
        val parsed = json.decodeFromString<ResolveStreamResponse>(raw)
        if (!isLive && parsed.proxiedStreams.isNotEmpty()) {
            streamCache.put(cacheKey, parsed)
        }
        return parsed
    }

    suspend fun prewarmStream(
        type: String,
        imdbId: String,
        tmdbId: Int,
        season: Int = 1,
        episode: Int = 1,
        title: String,
        server: String = "vidqueen_auto"
    ) {
        val qs = buildQuery(
            "type" to type,
            "imdbId" to imdbId.takeIf { it.startsWith("tt") }.orEmpty(),
            "tmdbId" to if (tmdbId in 1 until 90_000_000) tmdbId.toString() else "",
            "season" to season.toString(),
            "episode" to episode.toString(),
            "title" to title,
            "server" to server
        )
        runCatching { ha.executeGet("/api/prewarm-stream?$qs", isHeavyResolution = false) }
    }

    suspend fun getDubLanguages(
        type: String,
        imdbId: String,
        tmdbId: Int,
        season: Int = 1,
        episode: Int = 1,
        title: String,
        existingStreams: List<String> = emptyList()
    ): DubLanguagesResponse {
        val qs = buildQuery(
            "type" to type,
            "imdbId" to imdbId.takeIf { it.startsWith("tt") }.orEmpty(),
            "tmdbId" to if (tmdbId in 1 until 90_000_000) tmdbId.toString() else "",
            "season" to season.toString(),
            "episode" to episode.toString(),
            "title" to title,
            "existingStreams" to existingStreams.joinToString("|")
        )
        val raw = ha.executeGet("/api/dub-languages?$qs", isHeavyResolution = true)
        return json.decodeFromString(raw)
    }

    suspend fun resolveDub(
        type: String,
        imdbId: String,
        tmdbId: Int,
        season: Int = 1,
        episode: Int = 1,
        title: String,
        lang: String
    ): ResolveDubResponse {
        val qs = buildQuery(
            "type" to type,
            "imdbId" to imdbId.takeIf { it.startsWith("tt") }.orEmpty(),
            "tmdbId" to if (tmdbId in 1 until 90_000_000) tmdbId.toString() else "",
            "season" to season.toString(),
            "episode" to episode.toString(),
            "title" to title,
            "lang" to lang
        )
        val raw = ha.executeGet("/api/resolve-dub?$qs", isHeavyResolution = true)
        return json.decodeFromString(raw)
    }

    suspend fun getSubtitles(
        type: String,
        imdbId: String,
        tmdbId: Int,
        season: Int = 1,
        episode: Int = 1
    ): SubtitlesResponse {
        val qs = buildQuery(
            "type" to type,
            "imdbId" to imdbId.takeIf { it.startsWith("tt") }.orEmpty(),
            "tmdbId" to if (tmdbId in 1 until 90_000_000) tmdbId.toString() else "",
            "season" to season.toString(),
            "episode" to episode.toString()
        )
        val raw = ha.executeGet("/api/subtitles?$qs", isHeavyResolution = false)
        return json.decodeFromString(raw)
    }

    fun resolveMediaUrl(relativeOrAbsolute: String): String = ha.resolveMediaUrl(relativeOrAbsolute)

    fun buildImageProxyUrl(rawImageUrl: String): String {
        if (rawImageUrl.isBlank()) return ""
        if (rawImageUrl.contains("/api/img")) return ha.resolveMediaUrl(rawImageUrl)
        return if (rawImageUrl.contains("image.tmdb.org")) {
            ha.resolveMediaUrl("/api/img?url=${encode(rawImageUrl)}")
        } else {
            rawImageUrl
        }
    }

    private fun buildQuery(vararg params: Pair<String, String>): String {
        return params
            .filter { it.second.isNotBlank() }
            .joinToString("&") { (k, v) -> "$k=${encode(v)}" }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}
