package com.awsomeone.just_in_time_stream.core.database

data class WatchProgressEntity(
    val mediaId: Long,
    val title: String,
    val imdbId: String,
    val mediaType: String,
    val posterUrl: String,
    val cardUrl: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val positionMs: Long,
    val durationMs: Long,
    val progressPercent: Int,
    val updatedAt: Long
)

data class WatchlistEntity(
    val mediaId: Long,
    val title: String,
    val imdbId: String,
    val mediaType: String,
    val cardUrl: String,
    val addedAt: Long
)

data class DownloadJobEntity(
    val jobId: String,
    val mediaId: Long,
    val mediaType: String,
    val imdbId: String,
    val tmdbId: Int,
    val title: String,
    val subtitle: String,
    val season: Int,
    val episode: Int,
    val thumbnailUrl: String,
    val serverId: String,
    val qualityHeight: Int,
    val qualityLabel: String,
    val audioLang: String,
    val audioLabel: String,
    val subtitlesSummary: String,
    val sourceUrl: String,
    val storageRootId: String,
    val storageLabel: String,
    val status: String,
    val progressPercent: Int,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val downloadSpeed: String,
    val priorityOrder: Int,
    val autoDownloaded: Boolean,
    val watchedCompletedAt: Long?,
    val createdAt: Long
)

data class DownloadSubtitleEntity(
    val jobId: String,
    val lang: String,
    val label: String,
    val localVttPath: String
)

data class WatchHistoryEntity(
    val mediaId: Long,
    val title: String,
    val imdbId: String,
    val tmdbId: Int,
    val mediaType: String,
    val posterUrl: String,
    val cardUrl: String,
    val rating: String,
    val year: String,
    val genresCsv: String,
    val watchedAt: Long
)

data class TrailerHistoryEntity(
    val mediaId: Long,
    val title: String,
    val imdbId: String,
    val tmdbId: Int,
    val mediaType: String,
    val posterUrl: String,
    val cardUrl: String,
    val rating: String,
    val year: String,
    val youtubeKey: String,
    val watchedAt: Long
)

data class RecentSearchEntity(
    val query: String,
    val searchedAt: Long
)
