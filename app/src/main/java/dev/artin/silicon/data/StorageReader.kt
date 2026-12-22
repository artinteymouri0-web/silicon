package dev.artin.silicon.data

import android.os.Environment
import android.os.StatFs
import java.io.File

internal object StorageReader {
    fun read(): StorageInfo {
        return runCatching {
            val path = Environment.getDataDirectory().path
            val stat = StatFs(path)
            StorageInfo(totalBytes = stat.blockCountLong * stat.blockSizeLong, freeBytes = stat.availableBlocksLong * stat.blockSizeLong)
        }.getOrElse { StorageInfo() }
    }

    fun totalBytes(): Long = runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        stat.blockCountLong * stat.blockSizeLong
    }.getOrDefault(0L)
}

/** Small sysfs/file helpers shared by readers. */
internal object SysFs {
    fun readText(path: String): String? = runCatching { File(path).readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
    fun readLong(path: String): Long? = readText(path)?.toLongOrNull()
}
