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
    val rating: String = "8.5",
    val year: String = "2024",
    val duration: String = "2h 15m",
    val ageRating: String = "PG-13",
    val genres: List<String> = listOf("Sci-Fi", "Action"),
    val synopsis: String = "",
    val cardImageUrl: String = "",
    val posterImageUrl: String = "",
    val backgroundImageUrl: String = "",
    val logoUrl: String = "",
    val has4K: Boolean = true,
    val hasHindiDub: Boolean = true,
    val isDownloaded: Boolean = false,
    val isNewEpisode: Boolean = false,
    val isComingSoon: Boolean = false,
    val watchProgressPercent: Int = 0,
    val seasonCount: Int = 1,
    val episodes: List<Episode> = emptyList(),
    val videoUrl: String = "https://commondatastorage.googleapis.com/android-tv/Sample%20videos/Zeitgeist/Zeitgeist%202010_%20Year%20in%20Review.mp4"
) : Serializable

@Immutable
data class Episode(
    val id: Long,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val duration: String,
    val synopsis: String = "",
    val thumbnailUrl: String = "",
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
