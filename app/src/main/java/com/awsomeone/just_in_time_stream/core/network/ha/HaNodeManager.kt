package com.awsomeone.just_in_time_stream.core.network.ha

import com.awsomeone.just_in_time_stream.core.network.api.HealthResponse
import com.awsomeone.just_in_time_stream.core.network.api.RemoteConfigResponse
import com.awsomeone.just_in_time_stream.core.network.await
import com.awsomeone.just_in_time_stream.model.HANode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * High-Availability (HA) node router & failover manager matching Stardusty's web client:
 * - Parallel race of /remote-config.json and /api/remote-config
 * - 30s foreground /health poller (2,000 ms timeout)
 * - 45s node cooldown on HTTP 451 / 502 / 503 / 504 or network timeout
 * - Pre-flight /health check (cached 20s) before heavy stream/dub resolution when mirrors exist
 */
class HaNodeManager(
    initialOrigin: String = DEFAULT_ORIGIN,
    cacheDir: File? = null,
    val okHttpClient: OkHttpClient = createSharedOkHttpClient(cacheDir),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollerJob: Job? = null

    private val primaryOrigin = initialOrigin.trimEnd('/')
    private var activeOrigin = primaryOrigin
    private var lastHealthyCheckMs = 0L
    private var lastConfigFetchedMs = 0L
    private val cooldownUntilMs = ConcurrentHashMap<String, Long>()
    private val clientCache = ConcurrentHashMap<Long, OkHttpClient>()

    private val _remoteConfig = MutableStateFlow(RemoteConfigResponse(primaryApi = primaryOrigin))
    val remoteConfig: StateFlow<RemoteConfigResponse> = _remoteConfig.asStateFlow()

    private val _haNodes = MutableStateFlow(
        listOf(
            HANode("node-alpha", "Checking...", 0, primaryOrigin, isPrimary = true, isHealthy = true)
        )
    )
    val haNodes: StateFlow<List<HANode>> = _haNodes.asStateFlow()

    private val _activeOriginFlow = MutableStateFlow(primaryOrigin)
    val activeOriginFlow: StateFlow<String> = _activeOriginFlow.asStateFlow()

    fun startForegroundPolling() {
        if (pollerJob?.isActive == true) return
        pollerJob = scope.launch {
            fetchRemoteConfigIfNeeded()
            while (isActive) {
                probeAllNodes()
                delay(HEALTH_POLL_INTERVAL_MS)
            }
        }
    }

    fun stopForegroundPolling() {
        pollerJob?.cancel()
        pollerJob = null
    }

    suspend fun fetchRemoteConfigIfNeeded(force: Boolean = false): RemoteConfigResponse {
        val cfg = _remoteConfig.value
        val ttlMs = cfg.cacheTtlSeconds.coerceAtLeast(15) * 1000L
        if (!force && lastConfigFetchedMs > 0L && clock() - lastConfigFetchedMs < ttlMs) {
            return cfg
        }

        val mirrors = cfg.configMirrors.ifEmpty { listOf("/remote-config.json", "/api/remote-config") }
        val fetched = withContext(Dispatchers.IO) {
            val jobs = mirrors.map { path ->
                async {
                    runCatching {
                        val url = "$activeOrigin$path"
                        val req = Request.Builder()
                            .url(url)
                            .header("Referer", "$primaryOrigin/")
                            .build()
                        okHttpClient.newCall(req).await().use { resp ->
                            if (!resp.isSuccessful) return@runCatching null
                            val body = resp.body ?: return@runCatching null
                            @OptIn(ExperimentalSerializationApi::class)
                            json.decodeFromStream<RemoteConfigResponse>(body.byteStream())
                        }
                    }.getOrNull()
                }
            }
            var winner: RemoteConfigResponse? = null
            for (job in jobs) {
                val res = job.await()
                if (res != null && winner == null) {
                    winner = res
                }
            }
            winner
        }

        if (fetched != null) {
            val normalizedPrimary = fetched.primaryApi.ifBlank { primaryOrigin }.trimEnd('/')
            val normalized = fetched.copy(primaryApi = normalizedPrimary)
            _remoteConfig.value = normalized
            lastConfigFetchedMs = clock()
            activeOrigin = normalizedPrimary
            _activeOriginFlow.value = activeOrigin
        }
        return _remoteConfig.value
    }

    suspend fun probeAllNodes(): List<HANode> = withContext(Dispatchers.IO) {
        val origins = candidateOrigins()
        val updated = origins.mapIndexed { idx, origin ->
            async {
                val start = clock()
                val health = checkHealthOnce(origin)
                val latency = (clock() - start).toInt().coerceAtLeast(1)
                val inCooldown = isNodeInCooldown(origin)
                if (health != null && health.status == "ok") {
                    cooldownUntilMs.remove(origin)
                    if (origin == activeOrigin) lastHealthyCheckMs = clock()
                    HANode(
                        nodeId = health.node.ifBlank { if (idx == 0) "node-alpha" else "mirror-$idx" },
                        status = if (origin == activeOrigin) "ONLINE · Active" else "ONLINE · Standby",
                        latencyMs = latency,
                        mirrorUrl = origin,
                        isPrimary = origin == primaryOrigin,
                        isHealthy = true
                    )
                } else {
                    HANode(
                        nodeId = if (idx == 0) "node-alpha" else "mirror-$idx",
                        status = if (inCooldown) "COOLDOWN (45s)" else "UNREACHABLE",
                        latencyMs = latency,
                        mirrorUrl = origin,
                        isPrimary = origin == primaryOrigin,
                        isHealthy = false
                    )
                }
            }
        }.awaitAll()
        _haNodes.value = updated
        updated
    }

    private fun getClientForTimeout(timeoutMs: Long): OkHttpClient {
        return clientCache.getOrPut(timeoutMs) {
            okHttpClient.newBuilder()
                .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .build()
        }
    }

    /**
     * Executes an HA-managed GET request against Stardusty APIs with pre-flight /health,
     * 45s cooldown on 451/502/503/504/IOException, and automatic backup mirror retry.
     */
    suspend fun executeGet(
        pathAndQuery: String,
        isHeavyResolution: Boolean = false,
        customTimeoutMs: Long? = null
    ): String = withContext(Dispatchers.IO) {
        val cfg = _remoteConfig.value
        val origins = candidateOrigins()

        if (isHeavyResolution && origins.size > 1 && clock() - lastHealthyCheckMs > PREFLIGHT_CACHE_MS) {
            val healthy = checkHealthOnce(activeOrigin)?.status == "ok"
            if (healthy) {
                lastHealthyCheckMs = clock()
            } else {
                markCooldown(activeOrigin)
            }
        }

        val timeoutMs = customTimeoutMs ?: if (isHeavyResolution) {
            HEAVY_TIMEOUT_MS
        } else {
            cfg.timeoutMs.coerceIn(250, 3000).toLong()
        }

        val client = getClientForTimeout(timeoutMs)

        val ordered = buildOrderedOrigins(origins)
        var lastError: Throwable? = null

        for (origin in ordered) {
            val url = "$origin$pathAndQuery"
            val req = Request.Builder()
                .url(url)
                .header("Referer", "$primaryOrigin/")
                .header("Accept", "application/json")
                .build()
            try {
                client.newCall(req).await().use { resp ->
                    if (resp.code in FAILOVER_STATUS_CODES) {
                        markCooldown(origin)
                        lastError = IOException("HTTP ${resp.code} from $origin")
                        return@use
                    }
                    if (!resp.isSuccessful) {
                        throw IOException("HTTP ${resp.code} for $pathAndQuery")
                    }
                    val body = resp.body?.string() ?: throw IOException("Empty response body")
                    activeOrigin = origin
                    _activeOriginFlow.value = origin
                    return@withContext body
                }
            } catch (e: IOException) {
                markCooldown(origin)
                lastError = e
            }
        }

        throw lastError ?: IOException("All Stardusty API mirrors failed for $pathAndQuery")
    }

    fun resolveMediaUrl(relativeOrAbsolute: String): String {
        if (relativeOrAbsolute.startsWith("http://") || relativeOrAbsolute.startsWith("https://")) {
            return relativeOrAbsolute
        }
        val cdn = _remoteConfig.value.mediaCdnBase.trimEnd('/')
        val base = cdn.ifBlank { activeOrigin }
        val path = if (relativeOrAbsolute.startsWith("/")) relativeOrAbsolute else "/$relativeOrAbsolute"
        return "$base$path"
    }

    private suspend fun checkHealthOnce(origin: String): HealthResponse? {
        return runCatching {
            val client = getClientForTimeout(HEALTH_TIMEOUT_MS)
            val req = Request.Builder()
                .url("$origin/health")
                .header("Cache-Control", "no-store")
                .header("Referer", "$primaryOrigin/")
                .build()
            client.newCall(req).await().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body ?: return@runCatching null
                @OptIn(ExperimentalSerializationApi::class)
                json.decodeFromStream<HealthResponse>(body.byteStream())
            }
        }.getOrNull()
    }

    private fun candidateOrigins(): List<String> {
        val cfg = _remoteConfig.value
        val list = buildList {
            add(cfg.primaryApi.ifBlank { primaryOrigin }.trimEnd('/'))
            cfg.backupApis.forEach { add(it.trimEnd('/')) }
        }.distinct()
        return list
    }

    private fun buildOrderedOrigins(origins: List<String>): List<String> {
        val healthy = origins.filterNot { isNodeInCooldown(it) }
        val cooling = origins.filter { isNodeInCooldown(it) }
        val prioritized = healthy.sortedByDescending { it == activeOrigin }
        return prioritized + cooling
    }

    private fun markCooldown(origin: String) {
        cooldownUntilMs[origin] = clock() + COOLDOWN_MS
        if (origin == activeOrigin) {
            val next = candidateOrigins().firstOrNull { !isNodeInCooldown(it) }
            if (next != null) {
                activeOrigin = next
                _activeOriginFlow.value = next
            }
        }
    }

    fun isNodeInCooldown(origin: String): Boolean {
        val until = cooldownUntilMs[origin] ?: return false
        if (clock() >= until) {
            cooldownUntilMs.remove(origin)
            return false
        }
        return true
    }

    companion object {
        const val DEFAULT_ORIGIN = "https://stardusty.net"
        const val HEALTH_POLL_INTERVAL_MS = 30_000L
        const val HEALTH_TIMEOUT_MS = 2_000L
        const val PREFLIGHT_CACHE_MS = 20_000L
        const val COOLDOWN_MS = 45_000L
        const val HEAVY_TIMEOUT_MS = 12_000L
        const val DEFAULT_HTTP_CACHE_SIZE_BYTES = 50L * 1024 * 1024 // 50 MB
        val FAILOVER_STATUS_CODES = setOf(451, 502, 503, 504)

        fun createSharedOkHttpClient(
            cacheDir: File? = null,
            maxCacheSizeBytes: Long = DEFAULT_HTTP_CACHE_SIZE_BYTES
        ): OkHttpClient {
            val dispatcher = Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 16
            }
            val builder = OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)

            if (cacheDir != null) {
                val httpCacheDir = File(cacheDir, "http_cache").apply { mkdirs() }
                builder.cache(Cache(httpCacheDir, maxCacheSizeBytes))
            }

            return builder.build()
        }
    }
}
