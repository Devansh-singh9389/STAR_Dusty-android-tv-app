package com.awsomeone.just_in_time_stream.core.media.download

import android.content.Context
import android.os.Environment
import android.os.StatFs
import com.awsomeone.just_in_time_stream.model.StorageTarget
import java.io.File
import kotlin.math.roundToInt

/**
 * Discovers real Internal app storage and any mounted External USB / SD storage roots
 * using Context.getExternalFilesDirs(null) + StatFs.
 */
object StorageDiscovery {

    fun discoverStorageRoots(context: Context): List<Pair<StorageTarget, File>> {
        val results = mutableListOf<Pair<StorageTarget, File>>()
        val internalDir = File(context.filesDir, "stardusty_downloads").apply { mkdirs() }
        results += buildTarget(
            id = "internal",
            label = "Internal Storage",
            isUsb = false,
            dir = internalDir
        ) to internalDir

        val externalDirs = context.getExternalFilesDirs(null).filterNotNull()
        externalDirs.forEachIndexed { idx, extRoot ->
            // Index 0 is typically emulated primary external storage; index >= 1 is USB/SD
            val isRemovable = runCatching { Environment.isExternalStorageRemovable(extRoot) }.getOrDefault(idx > 0)
            if (idx > 0 || isRemovable) {
                val dlDir = File(extRoot, "stardusty_downloads").apply { mkdirs() }
                val id = "usb_$idx"
                val label = if (isRemovable) "USB / External Drive ($idx)" else "External Storage ($idx)"
                results += buildTarget(id, label, isUsb = true, dir = dlDir) to dlDir
            }
        }
        return results
    }

    fun getDirectoryForStorageId(context: Context, storageId: String): File {
        return discoverStorageRoots(context)
            .firstOrNull { it.first.id == storageId }
            ?.second
            ?: File(context.filesDir, "stardusty_downloads").apply { mkdirs() }
    }

    private fun buildTarget(id: String, label: String, isUsb: Boolean, dir: File): StorageTarget {
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            val freeGb = ((stat.availableBytes / (1024.0 * 1024.0 * 1024.0)) * 10.0).roundToInt() / 10.0
            val totalGb = ((stat.totalBytes / (1024.0 * 1024.0 * 1024.0)) * 10.0).roundToInt() / 10.0
            StorageTarget(
                id = id,
                label = label,
                isUsb = isUsb,
                freeGb = freeGb,
                totalGb = totalGb.coerceAtLeast(freeGb),
                isMounted = true
            )
        }.getOrElse {
            StorageTarget(id = id, label = label, isUsb = isUsb, freeGb = 0.0, totalGb = 0.0, isMounted = false)
        }
    }
}
