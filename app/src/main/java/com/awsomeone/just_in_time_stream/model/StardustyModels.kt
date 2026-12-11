package com.awsomeone.just_in_time_stream.model

import androidx.compose.runtime.Immutable
import java.io.Serializable

enum class MediaType {
    MOVIE, SERIES
}

enum class DownloadStatus {
    DOWNLOADING, READY, PAUSED, WATCHED
}

enum class AutoDeletePolicy(val label: String) {
    OFF("Off"),
    IMMEDIATELY("Immediately"),
    AFTER_24H("24 Hours After Watching")
}

enum class NetworkRule(val label: String) {
    WIFI_AND_ETHERNET("Wi-Fi & Ethernet"),
    WIFI_ONLY("Wi-Fi Only")
}

@Immutable
data class MediaItem(
    val id: Long,
    val tmdbId: Int = id.toInt(),
    val imdbId: String = "",
    val title: String,
    val type: MediaType = MediaType.MOVIE,
    val rating: String = "",
    val year: String = "",
    val duration: String = "",
    val ageRating: String = "",
    val genres: List<String> = emptyList(),
    val synopsis: String = "",
    val cardImageUrl: String = "",
    val posterImageUrl: String = "",
    val backgroundImageUrl: String = "",
    val logoUrl: String = "",
    val has4K: Boolean = false,
    val hasHindiDub: Boolean = false,
    val isDownloaded: Boolean = false,
    val isNewEpisode: Boolean = false,
    val isComingSoon: Boolean = false,
    val watchProgressPercent: Int = 0,
    val seasonCount: Int = 1,
    val episodes: List<Episode> = emptyList(),
    val videoUrl: String = "https://commondatastorage.googleapis.com/android-tv/Sample%20videos/Zeitgeist/Zeitgeist%202010_%20Year%20in%20Review.mp4",
    val popularity: Double = 0.0,
    val releaseDate: String = "",
    val voteCount: Int = 0,
    val matchScore: Int = 85,
    val category: String = "",
    val originalLanguage: String = "",
    val originCountries: List<String> = emptyList(),
    val recommendationMarkets: List<String> = emptyList(),
    val catalogStatus: String? = null,
    val catalogStatusDate: String? = null,
    val badge: String? = null,
    val ottPlatform: String? = null,
    val isLive: Boolean = false,
    val cast: List<String> = emptyList(),
    val director: String = ""
) : Serializable {
    val isRealTmdb: Boolean
        get() = tmdbId in 1 until 90_000_000

    val numericRating: Double
        get() = rating.toDoubleOrNull() ?: 0.0

    val displayMetadata: String
        get() = listOf(rating, year, duration, ageRating)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
}

@Immutable
data class Episode(
    val id: Long,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val duration: String,
    val synopsis: String = "",
    val thumbnailUrl: String = "",
    val airDate: String = "",
    val isDownloaded: Boolean = false,
    val downloadProgress: Int = 0,
    val watchProgressPercent: Int = 0
) : Serializable

@Immutable
data class StreamSource(
    val serverId: String,
    val serverName: String,
    val quality: String = "1080p HLS",
    val latencyMs: Int = 38,
    val isAuto: Boolean = false
) : Serializable

@Immutable
data class DubTrack(
    val langCode: String,
    val langName: String,
    val providerName: String,
    val isEmbeddedHls: Boolean = false
) : Serializable

@Immutable
data class SubtitleTrack(
    val langCode: String,
    val langName: String,
    val isDefault: Boolean = false
) : Serializable

@Immutable
data class DownloadItem(
    val id: String,
    val mediaId: Long,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String = "",
    val quality: String,
    val audioDub: String,
    val subtitlesSummary: String = "English + Hindi",
    val storageTarget: String,
    val progressPercent: Int,
    val sizeFormatted: String,
    val downloadSpeed: String,
    val status: DownloadStatus
) : Serializable

@Immutable
data class StorageTarget(
    val id: String,
    val label: String,
    val isUsb: Boolean,
    val freeGb: Double,
    val totalGb: Double,
    val isMounted: Boolean = true
)

@Immutable
data class HANode(
    val nodeId: String,
    val status: String,
    val latencyMs: Int,
    val mirrorUrl: String,
    val isPrimary: Boolean,
    val isHealthy: Boolean = true
) : Serializable
