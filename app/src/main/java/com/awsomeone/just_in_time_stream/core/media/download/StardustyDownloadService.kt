package com.awsomeone.just_in_time_stream.core.media.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Scheduler
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.awsomeone.just_in_time_stream.R
import com.awsomeone.just_in_time_stream.StardustyTvApp
import com.awsomeone.just_in_time_stream.core.database.DownloadJobEntity
import com.awsomeone.just_in_time_stream.core.database.DownloadSubtitleEntity
import com.awsomeone.just_in_time_stream.core.network.await
import com.awsomeone.just_in_time_stream.core.model.DeviceTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
object StardustyDownloadRuntime {
    const val CHANNEL_ID = "stardusty_downloads"
    const val JOB_ID = 1001

    @Volatile
    private var downloadManager: DownloadManager? = null
    private var cache: SimpleCache? = null
    private var dbProvider: StandaloneDatabaseProvider? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun getOrCreateDownloadManager(context: Context): DownloadManager {
        downloadManager?.let { return it }
        synchronized(this) {
            downloadManager?.let { return it }
            val app = context.applicationContext as StardustyTvApp
            val dbProv = StandaloneDatabaseProvider(context.applicationContext).also { dbProvider = it }
            val dlDir = File(context.applicationContext.filesDir, "stardusty_media3_cache").apply { mkdirs() }
            val simpleCache = SimpleCache(dlDir, NoOpCacheEvictor(), dbProv).also { cache = it }

            val okHttpFactory = OkHttpDataSource.Factory(app.haNodeManager.okHttpClient)
                .setDefaultRequestProperties(mapOf("Referer" to "https://stardusty.net/"))

            val threadCount = when (app.detectedTier) {
                DeviceTier.LOW_RAM -> 2
                DeviceTier.STANDARD -> 3
                DeviceTier.FLAGSHIP -> 4
            }

            val manager = DownloadManager(
                context.applicationContext,
                dbProv,
                simpleCache,
                okHttpFactory,
                Executors.newFixedThreadPool(threadCount)
            ).apply {
                maxParallelDownloads = 1
            }

            startProgressSyncLoop(app, manager)
            downloadManager = manager
            return manager
        }
    }

    fun getCache(context: Context): SimpleCache {
        getOrCreateDownloadManager(context)
        return cache!!
    }

    private fun startProgressSyncLoop(app: StardustyTvApp, manager: DownloadManager) {
        scope.launch {
            val downloadDao = app.database.downloadDao()
            while (isActive) {
                runCatching {
                    val cursor = manager.downloadIndex.getDownloads()
                    cursor.use {
                        while (it.moveToNext()) {
                            val dl = it.download
                            val statusStr = when (dl.state) {
                                Download.STATE_COMPLETED -> "READY"
                                Download.STATE_STOPPED -> "PAUSED"
                                Download.STATE_FAILED -> "FAILED"
                                else -> "DOWNLOADING"
                            }
                            val pct = dl.percentDownloaded.toInt().coerceIn(0, 100)
                            val speedLabel = when (dl.state) {
                                Download.STATE_COMPLETED -> "Ready"
                                Download.STATE_STOPPED -> "Paused"
                                Download.STATE_FAILED -> "Failed"
                                else -> "Active"
                            }
                            downloadDao.updateProgress(
                                jobId = dl.request.id,
                                status = statusStr,
                                progress = pct,
                                downloaded = dl.bytesDownloaded,
                                total = dl.contentLength.coerceAtLeast(dl.bytesDownloaded),
                                speed = speedLabel
                            )
                        }
                    }
                }
                delay(1_000L)
            }
        }
    }

    suspend fun enqueueJob(
        app: StardustyTvApp,
        job: DownloadJobEntity,
        subtitleUrls: List<Triple<String, String, String>> // (lang, label, url)
    ) {
        val dao = app.database.downloadDao()
        dao.upsertJob(job)

        // Download UTF-8 .vtt sidecars locally
        val storageDir = StorageDiscovery.getDirectoryForStorageId(app, job.storageRootId)
        val vttDir = File(storageDir, "subs/${job.jobId}").apply { mkdirs() }
        val savedSubs = mutableListOf<DownloadSubtitleEntity>()
        subtitleUrls.forEach { (lang, label, rawUrl) ->
            val fullUrl = app.stardustyApi.resolveMediaUrl(rawUrl)
            runCatching {
                val req = Request.Builder().url(fullUrl).header("Referer", "https://stardusty.net/").build()
                app.haNodeManager.okHttpClient.newCall(req).await().use { resp ->
                    if (resp.isSuccessful) {
                        val vttBody = resp.body?.string() ?: return@use
                        val outFile = File(vttDir, "$lang.vtt")
                        outFile.writeText(vttBody, Charsets.UTF_8)
                        savedSubs += DownloadSubtitleEntity(
                            jobId = job.jobId,
                            lang = lang,
                            label = label,
                            localVttPath = outFile.absolutePath
                        )
                    }
                }
            }
        }
        if (savedSubs.isNotEmpty()) {
            dao.upsertSubtitles(savedSubs)
        }

        // Dispatch Media3 DownloadRequest
        if (job.sourceUrl.isNotBlank()) {
            val resolvedStreamUrl = app.stardustyApi.resolveMediaUrl(job.sourceUrl)
            val request = DownloadRequest.Builder(job.jobId, Uri.parse(resolvedStreamUrl)).build()
            DownloadService.sendAddDownload(
                app,
                StardustyDownloadService::class.java,
                request,
                false
            )
        }
    }
}

@OptIn(UnstableApi::class)
class StardustyDownloadService : DownloadService(
    StardustyDownloadRuntime.JOB_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    StardustyDownloadRuntime.CHANNEL_ID,
    R.string.app_name,
    0
) {
    private lateinit var notificationHelper: DownloadNotificationHelper

    override fun onCreate() {
        ensureNotificationChannel()
        notificationHelper = DownloadNotificationHelper(this, StardustyDownloadRuntime.CHANNEL_ID)
        super.onCreate()
    }

    override fun getDownloadManager(): DownloadManager =
        StardustyDownloadRuntime.getOrCreateDownloadManager(this)

    override fun getScheduler(): Scheduler? = null

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int
    ): Notification {
        return notificationHelper.buildProgressNotification(
            this,
            android.R.drawable.stat_sys_download,
            null,
            null,
            downloads,
            notMetRequirements
        )
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(StardustyDownloadRuntime.CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        StardustyDownloadRuntime.CHANNEL_ID,
                        "Stardusty Offline Downloads",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
    }
}
