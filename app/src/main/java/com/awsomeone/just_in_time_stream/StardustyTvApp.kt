package com.awsomeone.just_in_time_stream

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.crossfade
import com.awsomeone.just_in_time_stream.core.database.StardustyDatabase
import com.awsomeone.just_in_time_stream.core.database.UserPreferencesStore
import com.awsomeone.just_in_time_stream.core.model.DeviceTier
import com.awsomeone.just_in_time_stream.core.model.DeviceTierDetector
import com.awsomeone.just_in_time_stream.core.network.api.CatalogMetadataClient
import com.awsomeone.just_in_time_stream.core.network.api.StardustyApiService
import com.awsomeone.just_in_time_stream.core.network.ha.HaNodeManager
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import okio.Path.Companion.toOkioPath

class StardustyTvApp : Application(), SingletonImageLoader.Factory {

    lateinit var detectedTier: DeviceTier
        private set

    lateinit var haNodeManager: HaNodeManager
        private set

    lateinit var stardustyApi: StardustyApiService
        private set

    lateinit var catalogClient: CatalogMetadataClient
        private set

    lateinit var database: StardustyDatabase
        private set

    lateinit var preferencesStore: UserPreferencesStore
        private set

    override fun onCreate() {
        super.onCreate()
        detectedTier = DeviceTierDetector.detect(this)
        haNodeManager = HaNodeManager(cacheDir = cacheDir)
        stardustyApi = StardustyApiService(haNodeManager)
        catalogClient = CatalogMetadataClient(
            http = haNodeManager.okHttpClient,
            stardustyApi = stardustyApi,
            json = haNodeManager.json
        )
        database = StardustyDatabase.build(this)
        preferencesStore = UserPreferencesStore(this)

        StardustyRepository.initialize(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val tier = if (::detectedTier.isInitialized) detectedTier else DeviceTier.STANDARD
        val memPercent = when (tier) {
            DeviceTier.LOW_RAM -> 0.10
            DeviceTier.STANDARD -> 0.15
            DeviceTier.FLAGSHIP -> 0.20
        }
        val crossfadeMs = when (tier) {
            DeviceTier.LOW_RAM -> 0
            DeviceTier.STANDARD -> 120
            DeviceTier.FLAGSHIP -> 200
        }

        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { haNodeManager.okHttpClient }))
            }
            .allowHardware(true)
            .crossfade(crossfadeMs > 0)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, memPercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_img_cache").toOkioPath())
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            .build()
    }
}
