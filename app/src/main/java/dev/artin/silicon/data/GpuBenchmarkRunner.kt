package dev.artin.silicon.data

import android.app.ActivityManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import kotlinx.coroutines.CancellationException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.math.sqrt

private class GpuUnsupportedException(message: String) : Exception(message)
private class GpuRenderException(message: String) : Exception(message)

/**
 * Off-screen OpenGL ES 2.0 vertex benchmark. Each tier uploads a real triangle mesh
 * and measures delivered frames with glFinish so the FPS is honest rather than a
 * count of queued commands. After four cheap probes the estimator predicts the
 * likely crash vertex count from frame-time slope and device memory; risky tiers
 * are recorded as skipped and never submitted to the driver.
 */
internal class GpuBenchmarkRunner(context: Context) {

    private val appContext = context.applicationContext

    fun run(
        isCancelled: () -> Boolean,
        onUpdate: (GpuBenchmarkUpdate) -> Unit,
    ): GpuBenchmarkResult {
        val availableBytes = readAvailableMemory()
        val renderer = try {
            OffscreenRenderer.create()
        } catch (t: Throwable) {
            val reason = t.message?.takeIf { it.isNotBlank() }
                ?: "Could not create an off-screen OpenGL ES 2.0 context on this device"
            return GpuBenchmarkResult(unsupportedReason = reason)
        }

        val results = mutableListOf<GpuTierResult>()
        val skipped = mutableListOf<Int>()
        val notes = mutableListOf<String>()
        var estimate: GpuCrashEstimate? = null
        var abortedReason: String? = null
        var rendererName: String? = null
        var vendorName: String? = null

        try {
            rendererName = renderer.renderer
            vendorName = renderer.vendor
            onUpdate(
                GpuBenchmarkUpdate(
                    phase = "Context ready",
                    renderer = rendererName,
                    results = results.toList(),
                ),
            )

            val ladder = GpuBenchmarkMath.LADDER
            var stopLadder = false
            for ((index, vertices) in ladder.withIndex()) {
                if (isCancelled()) throw CancellationException("Benchmark cancelled")
                if (stopLadder) {
                    skipped += vertices
                    results += GpuTierResult(
                        vertices = vertices,
                        skipped = true,
                        note = "Skipped — stopped after an earlier tier slowed down",
                    )
                    continue
                }

                val successfulProbes = results.count { !it.skipped && it.fps != null }
                if (estimate == null && successfulProbes >= GpuBenchmarkMath.PROBE_COUNT) {
                    estimate = GpuBenchmarkMath.estimate(results, availableBytes)
                    onUpdate(
                        GpuBenchmarkUpdate(
                            phase = "Estimated crash threshold",
                            progress = index / ladder.size.toFloat(),
                            results = results.toList(),
                            estimate = estimate,
                            skippedVertices = skipped.toList(),
                            renderer = rendererName,
                        ),
                    )
                }

                val currentEstimate = estimate
                if (currentEstimate != null && GpuBenchmarkMath.shouldSkipTier(vertices, currentEstimate, availableBytes)) {
                    skipped += vertices
                    val memoryBlocked = GpuBenchmarkMath.estimatedTierMemoryBytes(vertices) >
                        GpuBenchmarkMath.safeMemoryBudget(availableBytes)
                    results += GpuTierResult(
                        vertices = vertices,
                        skipped = true,
                        note = if (memoryBlocked) {
                            "Skipped — vertex buffer would exceed the safe memory budget"
                        } else {
                            "Skipped — at or above the estimated crash range"
                        },
                    )
                    onUpdate(
                        GpuBenchmarkUpdate(
                            phase = "Skipping risky tier ${vertexLabel(vertices)}",
                            progress = (index + 1) / ladder.size.toFloat(),
                            results = results.toList(),
                            estimate = currentEstimate,
                            skippedVertices = skipped.toList(),
                            renderer = rendererName,
                        ),
                    )
                    continue
                }

                onUpdate(
                    GpuBenchmarkUpdate(
                        phase = if (index < GpuBenchmarkMath.PROBE_COUNT) {
                            "Initial probe ${index + 1} of ${GpuBenchmarkMath.PROBE_COUNT}"
                        } else {
                            "Measuring ${vertexLabel(vertices)} vertices"
                        },
                        currentVertices = vertices,
                        currentFps = null,
                        progress = index / ladder.size.toFloat(),
                        results = results.toList(),
                        estimate = estimate,
                        skippedVertices = skipped.toList(),
                        renderer = rendererName,
                    ),
                )

                try {
                    val result = renderer.measure(
                        vertices = vertices,
                        isCancelled = isCancelled,
                    ) { fps ->
                        onUpdate(
                            GpuBenchmarkUpdate(
                                phase = "Measuring ${vertexLabel(vertices)} vertices",
                                currentVertices = vertices,
                                currentFps = fps,
                                progress = (index + 0.5f) / ladder.size.toFloat(),
                                results = results.toList(),
                                estimate = estimate,
                                skippedVertices = skipped.toList(),
                                renderer = rendererName,
                            ),
                        )
                    }
                    val frameMs = result.frameTimeMs
                    val verySlow = frameMs != null && frameMs > GpuBenchmarkMath.MAX_SAFE_FRAME_MS * 0.5f
                    val stored = if (verySlow) {
                        val ms = frameMs ?: 0f
                        notes += "Frame time reached ${String.format(Locale.US, "%.0f", ms)} ms at ${vertexLabel(vertices)} vertices — remaining tiers were skipped."
                        result.copy(note = "Slow frame — ladder stopped here")
                    } else {
                        result
                    }
                    results += stored
                    onUpdate(
                        GpuBenchmarkUpdate(
                            phase = "Measured ${vertexLabel(vertices)} vertices",
                            progress = (index + 1) / ladder.size.toFloat(),
                            results = results.toList(),
                            estimate = estimate,
                            skippedVertices = skipped.toList(),
                            renderer = rendererName,
                        ),
                    )
                    if (verySlow) {
                        stopLadder = true
                        val ms = frameMs ?: 0f
                        abortedReason = "Stopped after a ${String.format(Locale.US, "%.0f", ms)} ms frame at ${vertexLabel(vertices)} vertices."
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (t: Throwable) {
                    val message = t.message?.takeIf { it.isNotBlank() } ?: "GPU rendering failed"
                    results += GpuTierResult(
                        vertices = vertices,
                        fps = null,
                        note = "Failed — $message",
                    )
                    abortedReason = "Stopped at ${vertexLabel(vertices)} vertices: $message"
                    stopLadder = true
                    onUpdate(
                        GpuBenchmarkUpdate(
                            phase = "Rendering failed",
                            results = results.toList(),
                            estimate = estimate,
                            skippedVertices = skipped.toList(),
                            renderer = rendererName,
                            error = abortedReason,
                        ),
                    )
                }
            }

            if (estimate == null) {
                estimate = GpuBenchmarkMath.estimate(results, availableBytes)
            }
            onUpdate(
                GpuBenchmarkUpdate(
                    phase = "Complete",
                    progress = 1f,
                    results = results.toList(),
                    estimate = estimate,
                    skippedVertices = skipped.toList(),
                    renderer = rendererName,
                    error = abortedReason,
                ),
            )
        } finally {
            renderer.close()
        }

        val safeCeiling = results
            .filter { !it.skipped && it.fps != null }
            .maxOfOrNull { it.vertices }

        return GpuBenchmarkResult(
            renderer = rendererName,
            vendor = vendorName,
            results = results.toList(),
            estimate = estimate,
            skippedVertices = skipped.toList(),
            safeCeilingVertices = safeCeiling,
            notes = notes.toList(),
            abortedReason = abortedReason,
        )
    }

    private fun readAvailableMemory(): Long {
        return runCatching {
            val manager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val info = ActivityManager.MemoryInfo()
            manager?.getMemoryInfo(info)
            info.availMem
        }.getOrNull()?.takeIf { it > 0L } ?: (512L * 1024 * 1024)
    }
}

private class OffscreenRenderer private constructor(
    private val display: EGLDisplay,
    private val context: EGLContext,
    private val surface: EGLSurface,
    private val program: Int,
    private val aPosition: Int,
    private val uAngle: Int,
    val renderer: String?,
    val vendor: String?,
) {

    private val bufferIds = IntArray(1)

    fun measure(
        vertices: Int,
        isCancelled: () -> Boolean,
        onSample: (Float) -> Unit,
    ): GpuTierResult {
        if (EGL14.eglGetCurrentContext() == EGL14.EGL_NO_CONTEXT) {
            throw GpuRenderException("GPU context was lost")
        }
        val drawVertices = (vertices / 3) * 3
        if (drawVertices < 3) throw GpuRenderException("Vertex count is too small to draw")

        var vbo = 0
        try {
            val data = buildVertices(drawVertices)
            GLES20.glGenBuffers(1, bufferIds, 0)
            vbo = bufferIds[0]
            if (vbo == 0) throw GpuRenderException("Could not allocate a vertex buffer")
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glBufferData(
                GLES20.GL_ARRAY_BUFFER,
                drawVertices * 3 * 4,
                data,
                GLES20.GL_STATIC_DRAW,
            )
            checkGlError("Uploading ${vertexLabel(vertices)} vertices")

            GLES20.glViewport(0, 0, VIEWPORT_SIZE, VIEWPORT_SIZE)
            GLES20.glUseProgram(program)
            GLES20.glEnableVertexAttribArray(aPosition)
            GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 12, 0)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glClearColor(0.03f, 0.04f, 0.06f, 1f)

            drawFrame(drawVertices, 0f)
            GLES20.glFinish()
            drawFrame(drawVertices, 0.37f)
            GLES20.glFinish()
            checkGlError("Warming up ${vertexLabel(vertices)} vertices")

            val startNs = System.nanoTime()
            var frames = 0
            var lastSampleNs = startNs
            while (frames < MAX_FRAMES) {
                if (isCancelled()) throw CancellationException("Benchmark cancelled")
                drawFrame(drawVertices, frames * 0.017f)
                GLES20.glFinish()
                checkGlError("Drawing ${vertexLabel(vertices)} vertices")
                frames += 1
                val now = System.nanoTime()
                val elapsedNs = (now - startNs).coerceAtLeast(1L)
                if (now - lastSampleNs >= SAMPLE_INTERVAL_NS) {
                    onSample(frames * 1_000_000_000f / elapsedNs)
                    lastSampleNs = now
                }
                if (elapsedNs >= MIN_MEASURE_NS) break
                if (frames >= 2 && elapsedNs / frames > 500_000_000L) break
            }
            val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1L)
            val fps = frames * 1_000_000_000f / elapsedNs
            val frameMs = elapsedNs.toFloat() / 1_000_000f / frames.coerceAtLeast(1)
            return GpuTierResult(
                vertices = vertices,
                drawVertices = drawVertices,
                fps = fps,
                frameTimeMs = frameMs,
            )
        } finally {
            if (vbo != 0) {
                runCatching {
                    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                    GLES20.glDeleteBuffers(1, intArrayOf(vbo), 0)
                }
            }
        }
    }

    private fun drawFrame(drawVertices: Int, angle: Float) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUniform1f(uAngle, angle)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, drawVertices)
    }

    private fun checkGlError(operation: String) {
        val error = GLES20.glGetError()
        if (error != GLES20.GL_NO_ERROR) {
            throw GpuRenderException("$operation failed (GL error 0x${Integer.toHexString(error)})")
        }
    }

    private fun buildVertices(drawVertices: Int): FloatBuffer {
        val buffer = ByteBuffer
            .allocateDirect(drawVertices * 3 * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        val triangles = drawVertices / 3
        val cols = ceil(sqrt(triangles.toDouble())).toInt().coerceAtLeast(1)
        val rows = (triangles + cols - 1) / cols
        val cellWidth = 2f / cols
        val cellHeight = 2f / rows
        var triangle = 0
        while (triangle < triangles) {
            val cx = triangle % cols
            val cy = triangle / cols
            val x0 = -1f + cx * cellWidth
            val y0 = -1f + cy * cellHeight
            val z = sin((cx + cy) * 0.05f) * 0.35f
            buffer.put(x0)
            buffer.put(y0)
            buffer.put(z)
            buffer.put(x0 + cellWidth)
            buffer.put(y0)
            buffer.put(z)
            buffer.put(x0)
            buffer.put(y0 + cellHeight)
            buffer.put(z)
            triangle += 1
        }
        buffer.position(0)
        return buffer
    }

    fun close() {
        runCatching {
            if (program != 0) GLES20.glDeleteProgram(program)
        }
        runCatching {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
        }
    }

    companion object {
        private const val VIEWPORT_SIZE = 512
        private const val MIN_MEASURE_NS = 800_000_000L
        private const val SAMPLE_INTERVAL_NS = 180_000_000L
        private const val MAX_FRAMES = 360

        private const val VERTEX_SHADER = """
            attribute vec3 aPos;
            uniform float uAngle;
            varying vec3 vColor;
            void main() {
                float c = cos(uAngle);
                float s = sin(uAngle);
                vec3 p = vec3(aPos.x * c - aPos.y * s, aPos.x * s + aPos.y * c, aPos.z);
                gl_Position = vec4(p.x, p.y, p.z * 0.55 + 0.15, 1.0);
                vColor = vec3(0.50 + 0.35 * p.x, 0.42 + 0.25 * p.y, 0.92);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec3 vColor;
            void main() {
                gl_FragColor = vec4(vColor, 1.0);
            }
        """

        fun create(): OffscreenRenderer {
            val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) {
                throw GpuUnsupportedException("No EGL display is available for off-screen rendering")
            }
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                throw GpuUnsupportedException("EGL could not initialize on this device")
            }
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
                EGL14.eglTerminate(display)
                throw GpuUnsupportedException("This GPU has no off-screen OpenGL ES 2.0 config")
            }
            val config = configs[0]
            if (config == null) {
                EGL14.eglTerminate(display)
                throw GpuUnsupportedException("This GPU has no off-screen OpenGL ES 2.0 config")
            }
            val context = EGL14.eglCreateContext(
                display,
                config,
                EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
                0,
            )
            if (context == EGL14.EGL_NO_CONTEXT) {
                EGL14.eglTerminate(display)
                throw GpuUnsupportedException("Could not create an OpenGL ES 2.0 context")
            }
            val surface = EGL14.eglCreatePbufferSurface(
                display,
                config,
                intArrayOf(
                    EGL14.EGL_WIDTH, VIEWPORT_SIZE,
                    EGL14.EGL_HEIGHT, VIEWPORT_SIZE,
                    EGL14.EGL_NONE,
                ),
                0,
            )
            if (surface == EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
                throw GpuUnsupportedException("Could not create an off-screen render surface")
            }
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                EGL14.eglDestroySurface(display, surface)
                EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
                throw GpuUnsupportedException("Could not activate the off-screen OpenGL context")
            }

            val renderer = GLES20.glGetString(GLES20.GL_RENDERER)
            val vendor = GLES20.glGetString(GLES20.GL_VENDOR)
            while (GLES20.glGetError() != GLES20.GL_NO_ERROR) {
                // Clear any setup noise before measuring.
            }
            val program = try {
                buildProgram()
            } catch (t: Throwable) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                EGL14.eglDestroySurface(display, surface)
                EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
                throw GpuUnsupportedException(t.message ?: "OpenGL ES 2.0 shaders could not compile on this GPU")
            }
            val position = GLES20.glGetAttribLocation(program, "aPos")
            val angle = GLES20.glGetUniformLocation(program, "uAngle")
            if (position < 0 || angle < 0) {
                GLES20.glDeleteProgram(program)
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                EGL14.eglDestroySurface(display, surface)
                EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
                throw GpuUnsupportedException("GPU shader bindings are unavailable on this driver")
            }
            return OffscreenRenderer(
                display = display,
                context = context,
                surface = surface,
                program = program,
                aPosition = position,
                uAngle = angle,
                renderer = renderer,
                vendor = vendor,
            )
        }

        private fun buildProgram(): Int {
            val vertex = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
            val fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
            val program = GLES20.glCreateProgram()
            if (program == 0) {
                GLES20.glDeleteShader(vertex)
                GLES20.glDeleteShader(fragment)
                throw GpuUnsupportedException("Could not allocate an OpenGL program")
            }
            GLES20.glAttachShader(program, vertex)
            GLES20.glAttachShader(program, fragment)
            GLES20.glLinkProgram(program)
            val status = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
            val log = if (status[0] == 0) GLES20.glGetProgramInfoLog(program) else null
            GLES20.glDeleteShader(vertex)
            GLES20.glDeleteShader(fragment)
            if (status[0] == 0) {
                GLES20.glDeleteProgram(program)
                throw GpuUnsupportedException("GPU shader link failed: ${log?.take(140) ?: "unknown error"}")
            }
            return program
        }

        private fun compileShader(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            if (shader == 0) throw GpuUnsupportedException("Could not allocate an OpenGL shader")
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES20.glGetShaderInfoLog(shader)
                GLES20.glDeleteShader(shader)
                throw GpuUnsupportedException("GPU shader compile failed: ${log?.take(140) ?: "unknown error"}")
            }
            return shader
        }
    }
}
