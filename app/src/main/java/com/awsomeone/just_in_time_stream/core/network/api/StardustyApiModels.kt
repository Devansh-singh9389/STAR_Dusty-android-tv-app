package com.awsomeone.just_in_time_stream.core.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class HealthResponse(
    val status: String = "",
    val node: String = "node-alpha",
    val ts: Long = 0L
)

@Serializable
data class RemoteConfigResponse(
    val version: String = "1",
    @SerialName("primary_web") val primaryWeb: String = "",
    @SerialName("backup_webs") val backupWebs: List<String> = emptyList(),
    @SerialName("primary_api") val primaryApi: String = "",
    @SerialName("backup_apis") val backupApis: List<String> = emptyList(),
    @SerialName("config_mirrors") val configMirrors: List<String> = listOf("/remote-config.json", "/api/remote-config"),
    @SerialName("timeout_ms") val timeoutMs: Int = 3000,
    @SerialName("cache_ttl_seconds") val cacheTtlSeconds: Int = 300,
    @SerialName("force_redirect_web") val forceRedirectWeb: Boolean = false,
    @SerialName("maintenance_notice") val maintenanceNotice: String? = null,
    @SerialName("media_cdn_base") val mediaCdnBase: String = ""
)

@Serializable
data class CatalogUpdatesResponse(
    val syncedAt: Long = 0L,
    val comingSoon: List<TmdbItemDto> = emptyList(),
    val newEpisodes: List<TmdbItemDto> = emptyList()
)

@Serializable
data class TmdbItemDto(
    val id: Long = 0L,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("catalog_status") val catalogStatus: String? = null
)

@Serializable
data class TmdbListResponse(
    val results: List<TmdbItemDto> = emptyList()
)

@Serializable
data class TitleLogoResponse(
    @SerialName("logo_path") val logoPath: String? = null
)

@Serializable
data class ResolveStreamResponse(
    val streams: List<String> = emptyList(),
    val proxiedStreams: List<String> = emptyList(),
    val qualitySources: QualitySourcesDto? = null,
    val subtitles: List<SubtitleDto> = emptyList(),
    val dubTracks: List<DubTrackDto> = emptyList(),
    val originalLanguage: LanguageInfoDto? = null,
    val youtubeId: String = "",
    val title: String = "",
    val tmdbId: String = "",
    val imdbId: String = "",
    val timestamp: Long = 0L,
    val isLive: Boolean = false,
    val activeServer: String = "vidqueen_auto",
    val unavailableReason: String? = null
)

@Serializable
data class QualitySourcesDto(
    @SerialName("480") val q480: String? = null,
    @SerialName("720") val q720: String? = null,
    @SerialName("1080") val q1080: String? = null,
    @SerialName("2160") val q2160: String? = null,
    val auto: String? = null,
    val availableHeights: List<Int> = emptyList()
)

@Serializable
data class SubtitleDto(
    val label: String = "",
    val lang: String = "",
    val url: String = ""
)

@Serializable
data class DubTrackDto(
    val id: String = "",
    val lang: String = "",
    val languageName: String = "",
    val nativeName: String = "",
    val label: String = "",
    val sourceType: String = "hls-dub",
    val streamUrl: String? = null,
    val audioTrackIndex: Int? = null,
    val isOriginal: Boolean = false,
    val provider: String = ""
)

@Serializable
data class LanguageInfoDto(
    val code: String = "en",
    val name: String = "English",
    val nativeName: String = "English"
)

@Serializable
data class DubLanguagesResponse(
    val originalLanguage: LanguageInfoDto? = null,
    val dubTracks: List<DubTrackDto> = emptyList()
)

@Serializable
data class ResolveDubResponse(
    val audioLang: String = "hi",
    val dubLabel: String = "",
    val dubTracks: List<DubTrackDto> = emptyList(),
    val proxiedStreams: List<String> = emptyList()
)

@Serializable
data class SubtitlesResponse(
    val subtitles: List<SubtitleDto> = emptyList()
)

// --- Cinemeta & Kitsu DTOs ---
@Serializable
data class CinemetaCatalogResponse(
    val metas: List<CinemetaMetaDto> = emptyList()
)

@Serializable
data class CinemetaMetaResponse(
    val meta: CinemetaMetaDto? = null
)

@Serializable
data class CinemetaMetaDto(
    val id: String = "",
    @SerialName("imdb_id") val imdbId: String? = null,
    val type: String = "movie",
    val name: String = "",
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val year: JsonElement? = null,
    val imdbRating: String? = null,
    val runtime: String? = null,
    val genres: List<String> = emptyList(),
    @SerialName("genre") val genreAlt: List<String> = emptyList(),
    val videos: List<CinemetaVideoDto> = emptyList()
) {
    val resolvedGenres: List<String> get() = genres.ifEmpty { genreAlt }
}

@Serializable
data class CinemetaVideoDto(
    val id: String = "",
    val title: String? = null,
    val name: String? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val overview: String? = null,
    val thumbnail: String? = null,
    val released: String? = null
)
