package com.awsomeone.just_in_time_stream.core.model

import android.app.ActivityManager
import android.content.Context
import androidx.core.content.getSystemService

enum class DeviceTier(val label: String) {
    LOW_RAM("Low-RAM Optimized"),
    STANDARD("Standard TV"),
    FLAGSHIP("Flagship 4K")
}

enum class PerformanceOverride(val label: String) {
    AUTO("Auto"),
    FORCE_LOW_RAM("Force Low-RAM"),
    FORCE_HIGH_QUALITY("Force High Quality")
}

object DeviceTierDetector {
    fun detect(context: Context): DeviceTier {
        val am = context.getSystemService<ActivityManager>() ?: return DeviceTier.STANDARD
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024 * 1024)
        return when {
            am.isLowRamDevice || totalMb <= 1600 -> DeviceTier.LOW_RAM
            totalMb >= 3000 -> DeviceTier.FLAGSHIP
            else -> DeviceTier.STANDARD
        }
    }
}
