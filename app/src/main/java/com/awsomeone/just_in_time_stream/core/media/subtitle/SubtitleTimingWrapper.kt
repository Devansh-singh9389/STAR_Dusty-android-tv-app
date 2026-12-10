package com.awsomeone.just_in_time_stream.core.media.subtitle

import java.util.Locale

/**
 * Shifts WebVTT cue timestamps by [offsetMs] (-5000..+5000 ms) so live D-pad subtitle
 * timing adjustments immediately apply to ExoPlayer external VTT tracks.
 */
object SubtitleTimingWrapper {

    private val CUE_LINE_REGEX = Regex(
        """((?:\d{2}:)?\d{2}:\d{2}[.,]\d{3})\s*-->\s*((?:\d{2}:)?\d{2}:\d{2}[.,]\d{3})(.*)"""
    )

    fun shiftWebVtt(rawVtt: String, offsetMs: Int): String {
        if (offsetMs == 0) return rawVtt
        val lines = rawVtt.lines()
        val out = StringBuilder(rawVtt.length)
        for (line in lines) {
            val match = CUE_LINE_REGEX.matchEntire(line.trimEnd())
            if (match != null) {
                val startMs = (parseTimestampMs(match.groupValues[1]) + offsetMs).coerceAtLeast(0L)
                val endMs = (parseTimestampMs(match.groupValues[2]) + offsetMs).coerceAtLeast(startMs + 100L)
                val suffix = match.groupValues[3]
                out.append(formatTimestampMs(startMs))
                    .append(" --> ")
                    .append(formatTimestampMs(endMs))
                    .append(suffix)
                    .append('\n')
            } else {
                out.append(line).append('\n')
            }
        }
        return out.toString()
    }

    internal fun parseTimestampMs(ts: String): Long {
        val normalized = ts.replace(',', '.')
        val parts = normalized.split(':', '.')
        return when (parts.size) {
            4 -> {
                val h = parts[0].toLongOrNull() ?: 0L
                val m = parts[1].toLongOrNull() ?: 0L
                val s = parts[2].toLongOrNull() ?: 0L
                val ms = parts[3].toLongOrNull() ?: 0L
                ((h * 3600 + m * 60 + s) * 1000L) + ms
            }
            3 -> {
                val m = parts[0].toLongOrNull() ?: 0L
                val s = parts[1].toLongOrNull() ?: 0L
                val ms = parts[2].toLongOrNull() ?: 0L
                ((m * 60 + s) * 1000L) + ms
            }
            else -> 0L
        }
    }

    internal fun formatTimestampMs(totalMs: Long): String {
        val clamped = totalMs.coerceAtLeast(0L)
        val h = clamped / 3_600_000L
        val m = (clamped % 3_600_000L) / 60_000L
        val s = (clamped % 60_000L) / 1000L
        val ms = clamped % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", h, m, s, ms)
    }
}
