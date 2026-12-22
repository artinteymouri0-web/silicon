package dev.artin.silicon.data

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/** One 500 ms sample taken while the CPU stress test is running. */
data class StressPoint(
    val tSec: Float,
    val loadPercent: Float,
    val avgFreqMhz: Int,
    val maxFreqMhz: Int,
    val topFreqMhz: Int,
    val tempC: Float?,
)

data class StressResult(
    val durationSec: Int,
    val samples: List<StressPoint>,
    val peakFreqMhz: Int,
    val sustainedFreqMhz: Int,
    val sustainedPercent: Int,
    val avgLoadPercent: Float,
    val peakTempC: Float?,
    val tempRiseC: Float?,
    val verdict: String,
    val detail: String,
)

/**
 * Loads every online core for a fixed window while sampling clocks and temperatures.
 * The workers are plain daemon threads spinning on a volatile accumulator, so the
 * benchmark does not depend on any external tool and stops deterministically.
 */
internal class StressRunner(context: Context) {

    private val appContext = context.applicationContext
    private val cpuReader = CpuReader()
    private val thermalReader = ThermalReader()
    private val batteryReader = BatteryReader(appContext)

    @Volatile
    private var sink: Double = 0.0

    suspend fun run(
        durationSec: Int,
        onProgress: (StressPoint) -> Unit,
    ): StressResult = withContext(Dispatchers.Default) {
        val cores = Runtime.getRuntime().availableProcessors().coerceIn(1, 16)
        val stop = AtomicBoolean(false)
        val workers = List(cores) { index ->
            Thread {
                var x = 1.000_001 + index * 0.137
                var acc = 0.0
                while (!stop.get()) {
                    x = (x * 1.000003 + 0.000_001) % 3.141_592
                    acc += x * x
                    if (acc > 1e9) acc *= 1e-9
                }
                sink += acc
            }.apply {
                name = "silicon-stress-$index"
                isDaemon = true
                priority = Thread.NORM_PRIORITY
                start()
            }
        }

        val points = ArrayList<StressPoint>(durationSec * 2 + 2)
        val start = SystemClock.elapsedRealtime()
        try {
            delay(220L)
            while (true) {
                val elapsed = SystemClock.elapsedRealtime() - start
                val t = elapsed / 1000f
                val cpu = runCatching { cpuReader.read() }.getOrNull()
                val temps = runCatching { thermalReader.read() }.getOrNull()
                val battery = runCatching { batteryReader.read() }.getOrNull()
                val peak = listOfNotNull(
                    temps?.peakC,
                    temps?.cpuC,
                    temps?.gpuC,
                    battery?.temperatureC,
                ).maxOrNull()
                val active = cpu?.cores?.filter { it.online && it.maxFreqMhz > 0 }.orEmpty()
                val maxFreq = active.maxOfOrNull { it.maxFreqMhz } ?: 0
                val topFreq = active.maxOfOrNull { it.freqMhz } ?: 0
                val freqCores = active.filter { it.freqMhz > 0 }.map { it.freqMhz }
                val avgFreq = if (freqCores.isEmpty()) 0 else freqCores.average().roundToInt()
                val point = StressPoint(
                    tSec = t,
                    loadPercent = cpu?.totalPercent ?: 0f,
                    avgFreqMhz = avgFreq,
                    maxFreqMhz = maxFreq,
                    topFreqMhz = topFreq,
                    tempC = peak,
                )
                points += point
                onProgress(point)
                if (elapsed >= durationSec * 1000L) break
                delay(500L)
            }
        } finally {
            stop.set(true)
            workers.forEach { runCatching { it.join(1500L) } }
        }
        summarize(durationSec, points)
    }

    private fun summarize(durationSec: Int, points: List<StressPoint>): StressResult {
        if (points.isEmpty()) {
            return StressResult(
                durationSec = durationSec,
                samples = emptyList(),
                peakFreqMhz = 0,
                sustainedFreqMhz = 0,
                sustainedPercent = 0,
                avgLoadPercent = 0f,
                peakTempC = null,
                tempRiseC = null,
                verdict = "No samples",
                detail = "The device did not return any telemetry during the test.",
            )
        }
        // Warm-up window: first 20% (minimum the first 3 samples).
        val warmupCount = maxOf(3, (points.size * 0.2f).roundToInt()).coerceAtMost(points.size)
        val warmup = points.take(warmupCount).mapNotNull { it.avgFreqMhz.takeIf { f -> f > 0 } }
        val allFreqs = points.mapNotNull { it.avgFreqMhz.takeIf { f -> f > 0 } }
        val peakFreq = warmup.maxOrNull()?.takeIf { it > 0 }
            ?: allFreqs.maxOrNull()
            ?: points.maxOf { it.topFreqMhz }
        val tailCount = maxOf(2, (points.size * 0.3f).roundToInt()).coerceAtMost(points.size)
        val tail = points.takeLast(tailCount).mapNotNull { it.avgFreqMhz.takeIf { f -> f > 0 } }
        val sustained = if (tail.isNotEmpty()) tail.average().roundToInt() else 0
        val sustainedPercent = if (peakFreq > 0 && sustained > 0) {
            (sustained.toFloat() / peakFreq.toFloat() * 100f).roundToInt().coerceIn(0, 100)
        } else 0

        val temps = points.mapNotNull { it.tempC }
        val peakTemp = temps.maxOrNull()
        val firstTemp = temps.firstOrNull()
        val rise = if (peakTemp != null && firstTemp != null) peakTemp - firstTemp else null

        val avgLoad = points.map { it.loadPercent }.average().toFloat().coerceIn(0f, 100f)
        val verdict = when {
            sustainedPercent >= 88 -> "Rock steady"
            sustainedPercent >= 76 -> "Strong sustained"
            sustainedPercent >= 62 -> "Moderate throttling"
            sustainedPercent > 0 -> "Heavy throttling"
            else -> "Clock data unavailable"
        }
        val detail = when {
            sustainedPercent >= 88 -> "Clocks barely moved under full load — excellent thermal headroom."
            sustainedPercent >= 76 -> "Most of the peak clock held through the run; mild thermal capping."
            sustainedPercent >= 62 -> "Clocks drop noticeably once the device warms up."
            sustainedPercent > 0 -> "The SoC limits its clocks aggressively to stay within thermal limits."
            else -> "This kernel does not expose live CPU clocks; only temperature and load were recorded."
        }
        return StressResult(
            durationSec = durationSec,
            samples = points,
            peakFreqMhz = peakFreq,
            sustainedFreqMhz = sustained,
            sustainedPercent = sustainedPercent,
            avgLoadPercent = avgLoad,
            peakTempC = peakTemp,
            tempRiseC = rise,
            verdict = verdict,
            detail = detail,
        )
    }
}
