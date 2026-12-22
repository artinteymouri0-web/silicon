package dev.artin.silicon.data

import android.app.Application
import android.os.SystemClock
import dev.artin.silicon.core.AccessMode

internal class MonitorRepository(private val app: Application) {

    private val cpuReader = CpuReader()
    private val memoryReader = MemoryReader(app)
    private val thermalReader = ThermalReader()
    private val batteryReader = BatteryReader(app)
    private val networkReader = NetworkReader(app)
    private val gpuReader = GpuReader()
    private val processReader = ProcessReader(app)

    fun loadHardware(): HardwareInfo = HardwareCollector(app).collect(gpuReader)

    fun sample(): TelemetrySnapshot {
        val cpu = cpuReader.read()
        val memory = memoryReader.read()
        val battery = batteryReader.read()
        val rawTemps = thermalReader.read()
        val temps = run {
            val batteryC = rawTemps.batteryC ?: battery.temperatureC
            val peak = rawTemps.peakC ?: listOfNotNull(rawTemps.cpuC, rawTemps.gpuC, batteryC, rawTemps.skinC).maxOrNull()
            rawTemps.copy(batteryC = batteryC, peakC = peak)
        }
        val network = networkReader.read()
        val gpu = gpuReader.readRuntime()
        val storage = StorageReader.read()
        return TelemetrySnapshot(
            timeMs = System.currentTimeMillis(),
            cpu = cpu,
            memory = memory,
            temperatures = temps,
            battery = battery,
            network = network,
            gpu = gpu,
            storage = storage,
            uptimeSeconds = SystemClock.elapsedRealtime() / 1000L,
        )
    }

    fun sampleProcesses(mode: AccessMode): ProcessSnapshot = processReader.sample(mode)

    fun kill(item: ProcessInfo): KillOutcome = processReader.kill(item)
}
