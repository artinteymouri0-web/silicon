package dev.artin.silicon.data

import java.util.Locale
import kotlin.math.min

data class GpuTierResult(
    val vertices: Int,
    val drawVertices: Int = (vertices / 3) * 3,
    val fps: Float? = null,
    val frameTimeMs: Float? = null,
    val skipped: Boolean = false,
    val note: String? = null,
)

data class GpuCrashEstimate(
    val estimatedVertices: Int,
    val limitingFactor: String,
    val memoryLimitVertices: Int,
    val timeLimitVertices: Int?,
)

data class GpuBenchmarkResult(
    val renderer: String? = null,
    val vendor: String? = null,
    val results: List<GpuTierResult> = emptyList(),
    val estimate: GpuCrashEstimate? = null,
    val skippedVertices: List<Int> = emptyList(),
    val safeCeilingVertices: Int? = null,
    val notes: List<String> = emptyList(),
    val unsupportedReason: String? = null,
    val abortedReason: String? = null,
)

data class GpuBenchmarkUpdate(
    val phase: String = "",
    val currentVertices: Int = 0,
    val currentFps: Float? = null,
    val progress: Float? = null,
    val results: List<GpuTierResult> = emptyList(),
    val estimate: GpuCrashEstimate? = null,
    val skippedVertices: List<Int> = emptyList(),
    val renderer: String? = null,
    val error: String? = null,
)

fun vertexLabel(vertices: Int): String = when {
    vertices >= 1_000_000 -> {
        val millions = vertices / 1_000_000f
        if (millions >= 10f) {
            String.format(Locale.US, "%.0fM", millions)
        } else {
            String.format(Locale.US, "%.1fM", millions).replace(".0M", "M")
        }
    }
    vertices >= 1_000 -> String.format(Locale.US, "%.0fk", vertices / 1_000f)
    else -> vertices.toString()
}

/**
 * Pure estimation helpers so the benchmark policy can be unit-tested without a GPU.
 * Early probe frame times are fitted linearly (time = a + b × vertices); the likely
 * crash point is the lower of the 750 ms frame ceiling and the safe memory budget.
 */
object GpuBenchmarkMath {
    val LADDER = listOf(1_000, 10_000, 50_000, 200_000, 500_000, 1_000_000, 2_000_000, 4_000_000, 8_000_000)
    const val PROBE_COUNT = 4
    const val BYTES_PER_VERTEX = 12L
    const val CPU_GPU_COPY_FACTOR = 2L
    const val FIXED_OVERHEAD_BYTES = 8L * 1024 * 1024
    const val MAX_MEMORY_BUDGET_BYTES = 96L * 1024 * 1024
    const val MAX_SAFE_FRAME_MS = 750f
    const val RISK_MARGIN = 0.6f

    fun safeMemoryBudget(availableBytes: Long): Long {
        val available = if (availableBytes > 0L) availableBytes else 512L * 1024 * 1024
        return min(available / 8L, MAX_MEMORY_BUDGET_BYTES).coerceAtLeast(16L * 1024 * 1024)
    }

    fun estimatedTierMemoryBytes(vertices: Int): Long =
        FIXED_OVERHEAD_BYTES + vertices.toLong() * BYTES_PER_VERTEX * CPU_GPU_COPY_FACTOR

    fun memoryLimitVertices(availableBytes: Long): Int {
        val usable = (safeMemoryBudget(availableBytes) - FIXED_OVERHEAD_BYTES).coerceAtLeast(0L)
        return (usable / (BYTES_PER_VERTEX * CPU_GPU_COPY_FACTOR)).coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
    }

    fun estimate(probes: List<GpuTierResult>, availableBytes: Long): GpuCrashEstimate {
        val memoryLimit = memoryLimitVertices(availableBytes)
        val measured = probes.filter { !it.skipped && it.fps != null && it.frameTimeMs != null && it.vertices > 0 }
        val fit = measured.takeLast(3)
        var timeLimit: Int? = null
        if (fit.size >= 2) {
            val xs = fit.map { it.vertices.toDouble() }
            val ys = fit.map { (it.frameTimeMs ?: 0f).toDouble() }
            val meanX = xs.average()
            val meanY = ys.average()
            var numerator = 0.0
            var denominator = 0.0
            for (i in xs.indices) {
                val dx = xs[i] - meanX
                numerator += dx * (ys[i] - meanY)
                denominator += dx * dx
            }
            if (denominator > 1e-9) {
                val slope = numerator / denominator
                val intercept = meanY - slope * meanX
                if (slope > 1e-12) {
                    val limit = (MAX_SAFE_FRAME_MS - intercept) / slope
                    if (limit.isFinite() && limit > 0.0) {
                        timeLimit = limit.toInt().coerceAtLeast(1)
                    }
                }
            }
        }
        val estimated = if (timeLimit != null) min(memoryLimit, timeLimit) else memoryLimit
        val limiting = when {
            timeLimit != null && timeLimit < memoryLimit -> "frame time"
            timeLimit != null && timeLimit == memoryLimit -> "frame time and memory"
            else -> "memory"
        }
        return GpuCrashEstimate(
            estimatedVertices = estimated.coerceAtLeast(1),
            limitingFactor = limiting,
            memoryLimitVertices = memoryLimit,
            timeLimitVertices = timeLimit,
        )
    }

    fun shouldSkipTier(vertices: Int, estimate: GpuCrashEstimate, availableBytes: Long): Boolean {
        val cutoff = (estimate.estimatedVertices * RISK_MARGIN).toInt().coerceAtLeast(1)
        return vertices >= cutoff ||
            vertices >= estimate.estimatedVertices ||
            estimatedTierMemoryBytes(vertices) > safeMemoryBudget(availableBytes)
    }
}
