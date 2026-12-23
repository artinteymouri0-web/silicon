package dev.artin.silicon

import dev.artin.silicon.data.GpuBenchmarkMath
import dev.artin.silicon.data.GpuTierResult
import dev.artin.silicon.data.vertexLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpuBenchmarkMathTest {

    private fun probe(vertices: Int, frameMs: Float): GpuTierResult = GpuTierResult(
        vertices = vertices,
        fps = 1000f / frameMs,
        frameTimeMs = frameMs,
    )

    @Test
    fun ladderIsStrictlyIncreasingAndStartsWithCheapProbes() {
        val ladder = GpuBenchmarkMath.LADDER
        assertTrue(ladder.zipWithNext().all { (a, b) -> b > a })
        assertTrue(ladder.first() <= 2_000)
        assertTrue(GpuBenchmarkMath.PROBE_COUNT in 2..ladder.size)
        assertTrue(GpuBenchmarkMath.estimatedTierMemoryBytes(200_000) < GpuBenchmarkMath.safeMemoryBudget(64L * 1024 * 1024))
    }

    @Test
    fun frameTimeExtrapolationLimitsTheEstimate() {
        val probes = listOf(
            probe(10_000, 2.2f),
            probe(50_000, 10.2f),
            probe(200_000, 40.2f),
        )
        val estimate = GpuBenchmarkMath.estimate(probes, 8L * 1024 * 1024 * 1024)
        assertTrue(estimate.timeLimitVertices != null)
        assertTrue(estimate.estimatedVertices in 3_500_000..4_000_000)
        assertEquals("frame time", estimate.limitingFactor)
        assertTrue(GpuBenchmarkMath.shouldSkipTier(4_000_000, estimate, 8L * 1024 * 1024 * 1024))
        assertFalse(GpuBenchmarkMath.shouldSkipTier(2_000_000, estimate, 8L * 1024 * 1024 * 1024))
    }

    @Test
    fun memoryBudgetCapsFastGpus() {
        val probes = listOf(
            probe(10_000, 0.15f),
            probe(50_000, 0.65f),
            probe(200_000, 2.4f),
        )
        val estimate = GpuBenchmarkMath.estimate(probes, 8L * 1024 * 1024 * 1024)
        assertEquals("memory", estimate.limitingFactor)
        assertTrue(estimate.estimatedVertices in 3_840_000..3_850_000)
        assertTrue(GpuBenchmarkMath.shouldSkipTier(4_000_000, estimate, 8L * 1024 * 1024 * 1024))
        assertFalse(GpuBenchmarkMath.shouldSkipTier(1_000_000, estimate, 8L * 1024 * 1024 * 1024))
    }

    @Test
    fun lowMemoryDeviceSkipsHigherTiers() {
        val available = 64L * 1024 * 1024
        val estimate = GpuBenchmarkMath.estimate(emptyList(), available)
        assertTrue(estimate.estimatedVertices < 500_000)
        assertTrue(GpuBenchmarkMath.shouldSkipTier(500_000, estimate, available))
    }

    @Test
    fun vertexLabelsAreCompact() {
        assertEquals("1k", vertexLabel(1_000))
        assertEquals("200k", vertexLabel(200_000))
        assertEquals("1M", vertexLabel(1_000_000))
        assertEquals("2.4M", vertexLabel(2_400_000))
    }
}
