package dev.artin.silicon.core

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.ConcurrentHashMap

/** Caches app labels and launcher icons so process rows stay cheap to scroll. */
object AppIconCache {

    private const val MAX_ICONS = 80
    private const val ICON_PX = 128

    private val icons = LruCache<String, ImageBitmap>(MAX_ICONS)
    private val labels = ConcurrentHashMap<String, String>()
    private val systemFlags = ConcurrentHashMap<String, Boolean>()

    /** Package names that failed to resolve — avoids repeated PackageManager lookups. */
    private val missing = ConcurrentHashMap.newKeySet<String>()

    fun icon(context: Context, packageName: String?): ImageBitmap? {
        if (packageName.isNullOrBlank()) return null
        icons.get(packageName)?.let { return it }
        if (packageName in missing) return null
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap: Bitmap = drawable.toBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
            val image = bitmap.asImageBitmap()
            icons.put(packageName, image)
            image
        }.getOrElse {
            missing.add(packageName)
            null
        }
    }

    fun label(context: Context, packageName: String): String? {
        labels[packageName]?.let { return it }
        if (packageName in missing) return null
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            val text = pm.getApplicationLabel(info).toString()
            labels[packageName] = text
            text
        }.getOrNull()
    }

    /** True for apps that live on the system image (or are updated system apps). */
    fun isSystemPackage(context: Context, packageName: String): Boolean {
        systemFlags[packageName]?.let { return it }
        val flag = runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            (info.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
        }.getOrDefault(false)
        systemFlags[packageName] = flag
        return flag
    }

    fun resolvePackageName(context: Context, uid: Int, processName: String): String? {
        val direct = processName.substringBefore(':')
        if (direct.contains('.') && runCatching { context.packageManager.getApplicationInfo(direct, 0) }.isSuccess) {
            return direct
        }
        return runCatching {
            val pkgs = context.packageManager.getPackagesForUid(uid) ?: return null
            when {
                pkgs.isEmpty() -> null
                pkgs.size == 1 -> pkgs[0]
                else -> pkgs.firstOrNull { processName.startsWith(it) } ?: pkgs[0]
            }
        }.getOrNull()
    }
}
