package dev.artin.silicon.data

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20

/**
 * GPU identity from an off-screen EGL context: renderer, vendor and GL version.
 * Live devfreq/kgsl clocks live behind privileged sysfs nodes and are not part of
 * the public app surface.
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
