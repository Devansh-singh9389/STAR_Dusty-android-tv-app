package com.awsomeone.just_in_time_stream.core.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

interface WatchProgressDao {
    fun observeContinueWatching(): Flow<List<WatchProgressEntity>>
    suspend fun getProgress(mediaId: Long): WatchProgressEntity?
    suspend fun upsert(entity: WatchProgressEntity)
}

interface WatchlistDao {
    fun observeIds(): Flow<List<Long>>
    fun observeItems(): Flow<List<WatchlistEntity>>
    suspend fun isSaved(mediaId: Long): Boolean
    suspend fun insert(entity: WatchlistEntity)
    suspend fun delete(mediaId: Long)
}

interface WatchHistoryDao {
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>>
    suspend fun upsert(entity: WatchHistoryEntity)
}

interface TrailerHistoryDao {
    fun observeTrailerHistory(): Flow<List<TrailerHistoryEntity>>
    suspend fun upsert(entity: TrailerHistoryEntity)
}

interface RecentSearchDao {
    fun observeRecentSearches(): Flow<List<String>>
    suspend fun record(query: String)
    suspend fun clear()
}

interface DownloadDao {
    fun observeAllJobs(): Flow<List<DownloadJobEntity>>
    suspend fun getCompletedJob(mediaId: Long, season: Int, episode: Int): DownloadJobEntity?
    suspend fun getJob(jobId: String): DownloadJobEntity?
    suspend fun getSubtitlesForJob(jobId: String): List<DownloadSubtitleEntity>
    suspend fun upsertJob(job: DownloadJobEntity)
    suspend fun upsertSubtitles(subs: List<DownloadSubtitleEntity>)
    suspend fun updateProgress(jobId: String, status: String, progress: Int, downloaded: Long, total: Long, speed: String)
    suspend fun updatePriority(jobId: String, priority: Int)
    suspend fun deleteJob(jobId: String)
    suspend fun deleteWatched()
}

/**
 * Lightweight SQLite WAL database with reactive StateFlow observers (zero KSP/codegen overhead).
 */
class StardustyDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "stardusty_tv.db", null, 2) {

    private val watchProgressFlow = MutableStateFlow<List<WatchProgressEntity>>(emptyList())
    private val watchlistIdsFlow = MutableStateFlow<List<Long>>(emptyList())
    private val watchlistItemsFlow = MutableStateFlow<List<WatchlistEntity>>(emptyList())
    private val downloadJobsFlow = MutableStateFlow<List<DownloadJobEntity>>(emptyList())
    private val watchHistoryFlow = MutableStateFlow<List<WatchHistoryEntity>>(emptyList())
    private val trailerHistoryFlow = MutableStateFlow<List<TrailerHistoryEntity>>(emptyList())
    private val recentSearchesFlow = MutableStateFlow<List<String>>(emptyList())

    init {
        setWriteAheadLoggingEnabled(true)
        refreshWatchProgress()
        refreshWatchlist()
        refreshDownloads()
        refreshWatchHistory()
        refreshTrailerHistory()
        refreshRecentSearches()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS watch_progress (
                mediaId INTEGER PRIMARY KEY,
                title TEXT NOT NULL,
                imdbId TEXT NOT NULL,
                mediaType TEXT NOT NULL,
                posterUrl TEXT NOT NULL,
                cardUrl TEXT NOT NULL,
                seasonNumber INTEGER NOT NULL,
                episodeNumber INTEGER NOT NULL,
                positionMs INTEGER NOT NULL,
                durationMs INTEGER NOT NULL,
                progressPercent INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS watchlist (
                mediaId INTEGER PRIMARY KEY,
                title TEXT NOT NULL,
                imdbId TEXT NOT NULL,
                mediaType TEXT NOT NULL,
                cardUrl TEXT NOT NULL,
                addedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS download_jobs (
                jobId TEXT PRIMARY KEY,
                mediaId INTEGER NOT NULL,
                mediaType TEXT NOT NULL,
                imdbId TEXT NOT NULL,
                tmdbId INTEGER NOT NULL,
                title TEXT NOT NULL,
                subtitle TEXT NOT NULL,
                season INTEGER NOT NULL,
                episode INTEGER NOT NULL,
                thumbnailUrl TEXT NOT NULL,
                serverId TEXT NOT NULL,
                qualityHeight INTEGER NOT NULL,
                qualityLabel TEXT NOT NULL,
                audioLang TEXT NOT NULL,
                audioLabel TEXT NOT NULL,
                subtitlesSummary TEXT NOT NULL,
                sourceUrl TEXT NOT NULL,
                storageRootId TEXT NOT NULL,
                storageLabel TEXT NOT NULL,
                status TEXT NOT NULL,
                progressPercent INTEGER NOT NULL,
                downloadedBytes INTEGER NOT NULL,
                totalBytes INTEGER NOT NULL,
                downloadSpeed TEXT NOT NULL,
                priorityOrder INTEGER NOT NULL,
                autoDownloaded INTEGER NOT NULL,
                watchedCompletedAt INTEGER,
                createdAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS download_subtitles (
                jobId TEXT NOT NULL,
                lang TEXT NOT NULL,
                label TEXT NOT NULL,
                localVttPath TEXT NOT NULL,
                PRIMARY KEY (jobId, lang)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS watch_history (
                mediaId INTEGER PRIMARY KEY,
                title TEXT NOT NULL,
                imdbId TEXT NOT NULL,
                tmdbId INTEGER NOT NULL,
                mediaType TEXT NOT NULL,
                posterUrl TEXT NOT NULL,
                cardUrl TEXT NOT NULL,
                rating TEXT NOT NULL,
                year TEXT NOT NULL,
                genresCsv TEXT NOT NULL,
                watchedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS trailer_history (
                mediaId INTEGER PRIMARY KEY,
                title TEXT NOT NULL,
                imdbId TEXT NOT NULL,
                tmdbId INTEGER NOT NULL,
                mediaType TEXT NOT NULL,
                posterUrl TEXT NOT NULL,
                cardUrl TEXT NOT NULL,
                rating TEXT NOT NULL,
                year TEXT NOT NULL,
                youtubeKey TEXT NOT NULL,
                watchedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS recent_searches (
                query TEXT PRIMARY KEY,
                searchedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    fun watchProgressDao(): WatchProgressDao = object : WatchProgressDao {
        override fun observeContinueWatching(): Flow<List<WatchProgressEntity>> = watchProgressFlow.asStateFlow()

        override suspend fun getProgress(mediaId: Long): WatchProgressEntity? {
            return watchProgressFlow.value.firstOrNull { it.mediaId == mediaId }
        }

        override suspend fun upsert(entity: WatchProgressEntity) {
            val cv = ContentValues().apply {
                put("mediaId", entity.mediaId)
                put("title", entity.title)
                put("imdbId", entity.imdbId)
                put("mediaType", entity.mediaType)
                put("posterUrl", entity.posterUrl)
                put("cardUrl", entity.cardUrl)
                put("seasonNumber", entity.seasonNumber)
                put("episodeNumber", entity.episodeNumber)
                put("positionMs", entity.positionMs)
                put("durationMs", entity.durationMs)
                put("progressPercent", entity.progressPercent)
                put("updatedAt", entity.updatedAt)
            }
            writableDatabase.insertWithOnConflict("watch_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            refreshWatchProgress()
        }
    }

    fun watchlistDao(): WatchlistDao = object : WatchlistDao {
        override fun observeIds(): Flow<List<Long>> = watchlistIdsFlow.asStateFlow()
        override fun observeItems(): Flow<List<WatchlistEntity>> = watchlistItemsFlow.asStateFlow()

        override suspend fun isSaved(mediaId: Long): Boolean = mediaId in watchlistIdsFlow.value

        override suspend fun insert(entity: WatchlistEntity) {
            val cv = ContentValues().apply {
                put("mediaId", entity.mediaId)
                put("title", entity.title)
                put("imdbId", entity.imdbId)
                put("mediaType", entity.mediaType)
                put("cardUrl", entity.cardUrl)
                put("addedAt", entity.addedAt)
            }
            writableDatabase.insertWithOnConflict("watchlist", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            refreshWatchlist()
        }

        override suspend fun delete(mediaId: Long) {
            writableDatabase.delete("watchlist", "mediaId = ?", arrayOf(mediaId.toString()))
            refreshWatchlist()
        }
    }

    fun downloadDao(): DownloadDao = object : DownloadDao {
        override fun observeAllJobs(): Flow<List<DownloadJobEntity>> = downloadJobsFlow.asStateFlow()

        override suspend fun getCompletedJob(mediaId: Long, season: Int, episode: Int): DownloadJobEntity? {
            return downloadJobsFlow.value.firstOrNull {
                it.mediaId == mediaId && it.season == season && it.episode == episode &&
                    (it.status == "READY" || it.status == "WATCHED")
            }
        }

        override suspend fun getJob(jobId: String): DownloadJobEntity? {
            return downloadJobsFlow.value.firstOrNull { it.jobId == jobId }
        }

        override suspend fun getSubtitlesForJob(jobId: String): List<DownloadSubtitleEntity> {
            val list = mutableListOf<DownloadSubtitleEntity>()
            readableDatabase.rawQuery(
                "SELECT jobId, lang, label, localVttPath FROM download_subtitles WHERE jobId = ?",
                arrayOf(jobId)
            ).use { c ->
                while (c.moveToNext()) {
                    list += DownloadSubtitleEntity(
                        jobId = c.getString(0),
                        lang = c.getString(1),
                        label = c.getString(2),
                        localVttPath = c.getString(3)
                    )
                }
            }
            return list
        }

        override suspend fun upsertJob(job: DownloadJobEntity) {
            val cv = ContentValues().apply {
                put("jobId", job.jobId)
                put("mediaId", job.mediaId)
                put("mediaType", job.mediaType)
                put("imdbId", job.imdbId)
                put("tmdbId", job.tmdbId)
                put("title", job.title)
                put("subtitle", job.subtitle)
                put("season", job.season)
                put("episode", job.episode)
                put("thumbnailUrl", job.thumbnailUrl)
                put("serverId", job.serverId)
                put("qualityHeight", job.qualityHeight)
                put("qualityLabel", job.qualityLabel)
                put("audioLang", job.audioLang)
                put("audioLabel", job.audioLabel)
                put("subtitlesSummary", job.subtitlesSummary)
                put("sourceUrl", job.sourceUrl)
                put("storageRootId", job.storageRootId)
                put("storageLabel", job.storageLabel)
                put("status", job.status)
                put("progressPercent", job.progressPercent)
                put("downloadedBytes", job.downloadedBytes)
                put("totalBytes", job.totalBytes)
                put("downloadSpeed", job.downloadSpeed)
                put("priorityOrder", job.priorityOrder)
                put("autoDownloaded", if (job.autoDownloaded) 1 else 0)
                if (job.watchedCompletedAt != null) put("watchedCompletedAt", job.watchedCompletedAt) else putNull("watchedCompletedAt")
                put("createdAt", job.createdAt)
            }
            writableDatabase.insertWithOnConflict("download_jobs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            refreshDownloads()
        }

        override suspend fun upsertSubtitles(subs: List<DownloadSubtitleEntity>) {
            subs.forEach { s ->
                val cv = ContentValues().apply {
                    put("jobId", s.jobId)
                    put("lang", s.lang)
                    put("label", s.label)
                    put("localVttPath", s.localVttPath)
                }
                writableDatabase.insertWithOnConflict("download_subtitles", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
        }

        override suspend fun updateProgress(
            jobId: String,
            status: String,
            progress: Int,
            downloaded: Long,
            total: Long,
            speed: String
        ) {
            val cv = ContentValues().apply {
                put("status", status)
                put("progressPercent", progress)
                put("downloadedBytes", downloaded)
                put("totalBytes", total)
                put("downloadSpeed", speed)
            }
            writableDatabase.update("download_jobs", cv, "jobId = ?", arrayOf(jobId))
            refreshDownloads()
        }

        override suspend fun updatePriority(jobId: String, priority: Int) {
            val cv = ContentValues().apply { put("priorityOrder", priority) }
            writableDatabase.update("download_jobs", cv, "jobId = ?", arrayOf(jobId))
            refreshDownloads()
        }

        override suspend fun deleteJob(jobId: String) {
            writableDatabase.delete("download_jobs", "jobId = ?", arrayOf(jobId))
            writableDatabase.delete("download_subtitles", "jobId = ?", arrayOf(jobId))
            refreshDownloads()
        }

        override suspend fun deleteWatched() {
            writableDatabase.delete("download_jobs", "status = ?", arrayOf("WATCHED"))
            refreshDownloads()
        }
    }

    private fun refreshWatchProgress() {
        val list = mutableListOf<WatchProgressEntity>()
        readableDatabase.rawQuery(
            "SELECT mediaId, title, imdbId, mediaType, posterUrl, cardUrl, seasonNumber, episodeNumber, positionMs, durationMs, progressPercent, updatedAt FROM watch_progress ORDER BY updatedAt DESC LIMIT 20",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += WatchProgressEntity(
                    mediaId = c.getLong(0),
                    title = c.getString(1),
                    imdbId = c.getString(2),
                    mediaType = c.getString(3),
                    posterUrl = c.getString(4),
                    cardUrl = c.getString(5),
                    seasonNumber = c.getInt(6),
                    episodeNumber = c.getInt(7),
                    positionMs = c.getLong(8),
                    durationMs = c.getLong(9),
                    progressPercent = c.getInt(10),
                    updatedAt = c.getLong(11)
                )
            }
        }
        watchProgressFlow.value = list
    }

    fun watchHistoryDao(): WatchHistoryDao = object : WatchHistoryDao {
        override fun observeWatchHistory(): Flow<List<WatchHistoryEntity>> = watchHistoryFlow.asStateFlow()

        override suspend fun upsert(entity: WatchHistoryEntity) {
            val cv = ContentValues().apply {
                put("mediaId", entity.mediaId)
                put("title", entity.title)
                put("imdbId", entity.imdbId)
                put("tmdbId", entity.tmdbId)
                put("mediaType", entity.mediaType)
                put("posterUrl", entity.posterUrl)
                put("cardUrl", entity.cardUrl)
                put("rating", entity.rating)
                put("year", entity.year)
                put("genresCsv", entity.genresCsv)
                put("watchedAt", entity.watchedAt)
            }
            writableDatabase.insertWithOnConflict("watch_history", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            refreshWatchHistory()
        }
    }

    fun trailerHistoryDao(): TrailerHistoryDao = object : TrailerHistoryDao {
        override fun observeTrailerHistory(): Flow<List<TrailerHistoryEntity>> = trailerHistoryFlow.asStateFlow()

        override suspend fun upsert(entity: TrailerHistoryEntity) {
            val cv = ContentValues().apply {
                put("mediaId", entity.mediaId)
                put("title", entity.title)
                put("imdbId", entity.imdbId)
                put("tmdbId", entity.tmdbId)
                put("mediaType", entity.mediaType)
                put("posterUrl", entity.posterUrl)
                put("cardUrl", entity.cardUrl)
                put("rating", entity.rating)
                put("year", entity.year)
                put("youtubeKey", entity.youtubeKey)
                put("watchedAt", entity.watchedAt)
            }
            writableDatabase.insertWithOnConflict("trailer_history", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            refreshTrailerHistory()
        }
    }

    fun recentSearchDao(): RecentSearchDao = object : RecentSearchDao {
        override fun observeRecentSearches(): Flow<List<String>> = recentSearchesFlow.asStateFlow()

        override suspend fun record(query: String) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return
            val cv = ContentValues().apply {
                put("query", trimmed)
                put("searchedAt", System.currentTimeMillis())
            }
            writableDatabase.insertWithOnConflict("recent_searches", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            writableDatabase.execSQL(
                "DELETE FROM recent_searches WHERE query NOT IN (SELECT query FROM recent_searches ORDER BY searchedAt DESC LIMIT 8)"
            )
            refreshRecentSearches()
        }

        override suspend fun clear() {
            writableDatabase.delete("recent_searches", null, null)
            refreshRecentSearches()
        }
    }

    private fun refreshWatchlist() {
        val ids = mutableListOf<Long>()
        val items = mutableListOf<WatchlistEntity>()
        readableDatabase.rawQuery(
            "SELECT mediaId, title, imdbId, mediaType, cardUrl, addedAt FROM watchlist ORDER BY addedAt DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                ids += id
                items += WatchlistEntity(
                    mediaId = id,
                    title = c.getString(1),
                    imdbId = c.getString(2),
                    mediaType = c.getString(3),
                    cardUrl = c.getString(4),
                    addedAt = c.getLong(5)
                )
            }
        }
        watchlistIdsFlow.value = ids
        watchlistItemsFlow.value = items
    }

    private fun refreshWatchHistory() {
        val list = mutableListOf<WatchHistoryEntity>()
        readableDatabase.rawQuery(
            "SELECT mediaId, title, imdbId, tmdbId, mediaType, posterUrl, cardUrl, rating, year, genresCsv, watchedAt FROM watch_history ORDER BY watchedAt DESC LIMIT 30",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += WatchHistoryEntity(
                    mediaId = c.getLong(0),
                    title = c.getString(1),
                    imdbId = c.getString(2),
                    tmdbId = c.getInt(3),
                    mediaType = c.getString(4),
                    posterUrl = c.getString(5),
                    cardUrl = c.getString(6),
                    rating = c.getString(7),
                    year = c.getString(8),
                    genresCsv = c.getString(9),
                    watchedAt = c.getLong(10)
                )
            }
        }
        watchHistoryFlow.value = list
    }

    private fun refreshTrailerHistory() {
        val list = mutableListOf<TrailerHistoryEntity>()
        readableDatabase.rawQuery(
            "SELECT mediaId, title, imdbId, tmdbId, mediaType, posterUrl, cardUrl, rating, year, youtubeKey, watchedAt FROM trailer_history ORDER BY watchedAt DESC LIMIT 20",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += TrailerHistoryEntity(
                    mediaId = c.getLong(0),
                    title = c.getString(1),
                    imdbId = c.getString(2),
                    tmdbId = c.getInt(3),
                    mediaType = c.getString(4),
                    posterUrl = c.getString(5),
                    cardUrl = c.getString(6),
                    rating = c.getString(7),
                    year = c.getString(8),
                    youtubeKey = c.getString(9),
                    watchedAt = c.getLong(10)
                )
            }
        }
        trailerHistoryFlow.value = list
    }

    private fun refreshRecentSearches() {
        val list = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT query FROM recent_searches ORDER BY searchedAt DESC LIMIT 8",
            null
        ).use { c ->
            while (c.moveToNext()) list += c.getString(0)
        }
        recentSearchesFlow.value = list
    }

    private fun refreshDownloads() {
        val list = mutableListOf<DownloadJobEntity>()
        readableDatabase.rawQuery(
            "SELECT jobId, mediaId, mediaType, imdbId, tmdbId, title, subtitle, season, episode, thumbnailUrl, serverId, qualityHeight, qualityLabel, audioLang, audioLabel, subtitlesSummary, sourceUrl, storageRootId, storageLabel, status, progressPercent, downloadedBytes, totalBytes, downloadSpeed, priorityOrder, autoDownloaded, watchedCompletedAt, createdAt FROM download_jobs ORDER BY priorityOrder DESC, createdAt DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += DownloadJobEntity(
                    jobId = c.getString(0),
                    mediaId = c.getLong(1),
                    mediaType = c.getString(2),
                    imdbId = c.getString(3),
                    tmdbId = c.getInt(4),
                    title = c.getString(5),
                    subtitle = c.getString(6),
                    season = c.getInt(7),
                    episode = c.getInt(8),
                    thumbnailUrl = c.getString(9),
                    serverId = c.getString(10),
                    qualityHeight = c.getInt(11),
                    qualityLabel = c.getString(12),
                    audioLang = c.getString(13),
                    audioLabel = c.getString(14),
                    subtitlesSummary = c.getString(15),
                    sourceUrl = c.getString(16),
                    storageRootId = c.getString(17),
                    storageLabel = c.getString(18),
                    status = c.getString(19),
                    progressPercent = c.getInt(20),
                    downloadedBytes = c.getLong(21),
                    totalBytes = c.getLong(22),
                    downloadSpeed = c.getString(23),
                    priorityOrder = c.getInt(24),
                    autoDownloaded = c.getInt(25) == 1,
                    watchedCompletedAt = if (c.isNull(26)) null else c.getLong(26),
                    createdAt = c.getLong(27)
                )
            }
        }
        downloadJobsFlow.value = list
    }

    companion object {
        fun build(context: Context): StardustyDatabase = StardustyDatabase(context)
    }
}
