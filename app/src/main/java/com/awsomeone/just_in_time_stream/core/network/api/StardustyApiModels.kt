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
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    val overview: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("last_air_date") val lastAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
    val popularity: Double = 0.0,
    val adult: Boolean = false,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("origin_country") val originCountry: List<String> = emptyList(),
    @SerialName("catalog_status") val catalogStatus: String? = null,
    @SerialName("catalog_date") val catalogDate: String? = null,
    @SerialName("catalog_note") val catalogNote: String? = null
)

@Serializable
data class TmdbListResponse(
    val page: Int = 1,
    val results: List<TmdbItemDto> = emptyList(),
    @SerialName("total_pages") val totalPages: Int = 1,
    @SerialName("total_results") val totalResults: Int = 0
)

@Serializable
data class TmdbFindResponse(
    @SerialName("tv_results") val tvResults: List<TmdbItemDto> = emptyList(),
    @SerialName("movie_results") val movieResults: List<TmdbItemDto> = emptyList()
)

@Serializable
data class TmdbSeasonSummaryDto(
    @SerialName("season_number") val seasonNumber: Int = 1,
    @SerialName("episode_count") val episodeCount: Int = 0,
    val name: String? = null,
    @SerialName("poster_path") val posterPath: String? = null
)

@Serializable
data class TmdbGenreDto(
    val id: Int = 0,
    val name: String = ""
)

@Serializable
data class TmdbCountryDto(
    @SerialName("iso_3166_1") val iso: String = "",
    val name: String = ""
)

@Serializable
data class TmdbTvDetailsResponse(
    val id: Long = 0L,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("number_of_seasons") val numberOfSeasons: Int = 1,
    @SerialName("origin_country") val originCountry: List<String> = emptyList(),
    @SerialName("original_language") val originalLanguage: String? = null,
    val genres: List<TmdbGenreDto> = emptyList(),
    val seasons: List<TmdbSeasonSummaryDto> = emptyList(),
    @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList()
)

@Serializable
data class TmdbMovieDetailsResponse(
    val id: Long = 0L,
    val title: String? = null,
    val overview: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    val runtime: Int? = null,
    @SerialName("imdb_id") val imdbId: String? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("production_countries") val productionCountries: List<TmdbCountryDto> = emptyList(),
    val genres: List<TmdbGenreDto> = emptyList()
)

@Serializable
data class TmdbSeasonDetailResponse(
    @SerialName("season_number") val seasonNumber: Int = 1,
    val episodes: List<TmdbEpisodeDto> = emptyList()
)

@Serializable
data class TmdbEpisodeDto(
    val id: Long = 0L,
    @SerialName("season_number") val seasonNumber: Int = 1,
    @SerialName("episode_number") val episodeNumber: Int = 1,
    val name: String? = null,
    val overview: String? = null,
    val runtime: Int? = null,
    @SerialName("air_date") val airDate: String? = null,
    @SerialName("still_path") val stillPath: String? = null
)

@Serializable
data class TmdbImageAssetDto(
    @SerialName("file_path") val filePath: String = "",
    val width: Int = 0,
    val height: Int = 0,
    @SerialName("iso_639_1") val iso6391: String? = null
)

@Serializable
data class TmdbImagesResponse(
    val backdrops: List<TmdbImageAssetDto> = emptyList(),
    val posters: List<TmdbImageAssetDto> = emptyList(),
    val logos: List<TmdbImageAssetDto> = emptyList()
)

@Serializable
data class TitleLogoResponse(
    @SerialName("logo_path") val logoPath: String? = null
)

@Serializable
data class TrailerResponse(
    val key: String? = null
)

@Serializable
data class ResolveYoutubeResponse(
    val youtubeId: String = ""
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
    val country: String? = null,
    val genres: List<String> = emptyList(),
    @SerialName("genre") val genreAlt: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val released: String? = null,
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
