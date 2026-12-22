package dev.artin.silicon.data

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import java.io.File

/**
 * GPU telemetry: an off-screen EGL context for the OpenGL identity strings and
 * devfreq/kgsl sysfs for live clocks + busy percentage (device-dependent).
 */
internal class GpuReader {

    private var staticInfo: GpuStaticInfo? = null

    fun staticInfo(): GpuStaticInfo {
        staticInfo?.let { return it }
        val gl = readGlIdentity()
        val info = GpuStaticInfo(renderer = gl.first, vendor = gl.second, glVersion = gl.third)
        staticInfo = info
        return info
    }

    fun readRuntime(): GpuRuntime {
        var curHz = 0L
        var maxHz = 0L
        var busy: Float? = null

        // Qualcomm KGSL
        val kgsl = File("/sys/class/kgsl/kgsl-3d0")
        if (kgsl.isDirectory) {
            curHz = firstPositive(
                readLong(File(kgsl, "gpuclk")),
                readLong(File(kgsl, "devfreq/cur_freq")),
                readLong(File(kgsl, "clock_mhz")) * 1_000_000L,
            )
            maxHz = firstPositive(
                readLong(File(kgsl, "max_gpuclk")),
                readLong(File(kgsl, "devfreq/max_freq")),
            )
            val busyText = readText(File(kgsl, "gpu_busy_percentage"))
            busy = parsePercent(busyText)
        }

        // Generic devfreq (Mali, Exynos Xclipse, Tensor, Adreno on some kernels)
        val devfreq = File("/sys/class/devfreq")
        val entries = devfreq.listFiles().orEmpty()
        for (entry in entries) {
            val name = (readText(File(entry, "name")) + " " + entry.name).lowercase()
            val isGpu = name.contains("gpu") || name.contains("kgsl") || name.contains("mali") || name.contains("3d0") || name.contains("xclipse")
            if (!isGpu) continue
            if (curHz <= 0L) curHz = firstPositive(readLong(File(entry, "cur_freq")))
            if (maxHz <= 0L) maxHz = firstPositive(readLong(File(entry, "max_freq")))
            if (busy == null) busy = parsePercent(readText(File(entry, "gpu_load"))) ?: parseLoad(File(entry, "load"))
            if (curHz > 0L || maxHz > 0L) break
        }

        return GpuRuntime(
            freqMhz = if (curHz > 0L) (curHz / 1_000_000L).toInt() else null,
            maxFreqMhz = if (maxHz > 0L) (maxHz / 1_000_000L).toInt() else null,
            loadPercent = busy?.coerceIn(0f, 100f),
        )
    }

    private fun parseLoad(file: File): Float? {
        // devfreq load format: "12@500000000" or "12 %"
        val text = readText(file) ?: return null
        val head = text.substringBefore('@').substringBefore('%').trim()
        return head.toFloatOrNull()
    }

    private fun parsePercent(text: String?): Float? {
        if (text.isNullOrBlank()) return null
        val cleaned = text.replace("%", "").trim()
        return cleaned.toFloatOrNull()
    }

    private fun firstPositive(vararg values: Long): Long = values.firstOrNull { it > 0L } ?: 0L

    private fun readLong(file: File): Long = runCatching { file.readText().trim().toLong() }.getOrDefault(0L)

    private fun readText(file: File): String? = runCatching { file.readText().trim() }.getOrNull()

    private fun readGlIdentity(): Triple<String?, String?, String?> {
        var display = EGL14.EGL_NO_DISPLAY
        var surface = EGL14.EGL_NO_SURFACE
        var context = EGL14.EGL_NO_CONTEXT
        return try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return Triple(null, null, null)
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return Triple(null, null, null)

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] <= 0) {
                return Triple(null, null, null)
            }
            val config = configs[0] ?: return Triple(null, null, null)
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            if (context == EGL14.EGL_NO_CONTEXT) return Triple(null, null, null)
            surface = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            if (surface == EGL14.EGL_NO_SURFACE) return Triple(null, null, null)
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return Triple(null, null, null)
            Triple(
                GLES20.glGetString(GLES20.GL_RENDERER),
                GLES20.glGetString(GLES20.GL_VENDOR),
                GLES20.glGetString(GLES20.GL_VERSION),
            )
        } catch (t: Throwable) {
            Triple(null, null, null)
        } finally {
            runCatching {
                if (display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                    if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                    EGL14.eglTerminate(display)
                }
            }
        }
    }
}
