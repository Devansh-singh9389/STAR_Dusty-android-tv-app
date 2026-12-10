package com.awsomeone.just_in_time_stream.core.network.cache

import com.awsomeone.just_in_time_stream.core.network.api.ResolveStreamResponse

/**
 * In-memory LRU stream cache (max 24 entries, 10-minute TTL), bypassed when isLive = true.
 */
class LruStreamCache(
    private val maxEntries: Int = 24,
    private val ttlMs: Long = 600_000L,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private data class Entry(
        val response: ResolveStreamResponse,
        val cachedAtMs: Long
    )

    private val map = object : LinkedHashMap<String, Entry>(maxEntries + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(key: String): ResolveStreamResponse? {
        val entry = map[key] ?: return null
        if (clock() - entry.cachedAtMs > ttlMs) {
            map.remove(key)
            return null
        }
        return entry.response
    }

    @Synchronized
    fun put(key: String, response: ResolveStreamResponse) {
        if (response.isLive || response.proxiedStreams.isEmpty()) return
        map[key] = Entry(response, clock())
    }

    @Synchronized
    fun clear() {
        map.clear()
    }

    companion object {
        fun buildKey(
            type: String,
            identifier: String,
            season: Int,
            episode: Int,
            server: String
        ): String = "$type:$identifier:$season:$episode:$server"
    }
}
