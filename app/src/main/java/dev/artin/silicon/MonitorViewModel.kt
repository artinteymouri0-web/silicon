package dev.artin.silicon

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.artin.silicon.core.AccessMode
import dev.artin.silicon.core.Fmt
import dev.artin.silicon.core.Shell
import dev.artin.silicon.data.BatteryInsights
import dev.artin.silicon.data.BatteryRateTracker
import dev.artin.silicon.data.HardwareInfo
import dev.artin.silicon.data.History
import dev.artin.silicon.data.KillOutcome
import dev.artin.silicon.data.MonitorRepository
import dev.artin.silicon.data.NetworkInfo
import dev.artin.silicon.data.ProcessInfo
import dev.artin.silicon.data.ProcessSnapshot
import dev.artin.silicon.data.StressPoint
import dev.artin.silicon.data.StressResult
import dev.artin.silicon.data.StressRunner
import dev.artin.silicon.data.TelemetrySnapshot
import dev.artin.silicon.data.ThermalInsights
import dev.artin.silicon.data.computeThermalInsights
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class MonitorUiState(
    val telemetry: TelemetrySnapshot? = null,
    val history: History = History(),
    val hardware: HardwareInfo? = null,
    val live: Boolean = true,
    val accessMode: AccessMode = AccessMode.LIMITED,
    val shizukuRunning: Boolean = false,
    val accessBusy: Boolean = true,
    val batteryInsights: BatteryInsights = BatteryInsights(),
    val thermalInsights: ThermalInsights = ThermalInsights(),
)

data class StressUiState(
    val running: Boolean = false,
    val durationSec: Int = 60,
    val points: List<StressPoint> = emptyList(),
    val result: StressResult? = null,
    val error: String? = null,
)

data class ProcessUiState(
    val items: List<ProcessInfo> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val error: String? = null,
)

/**
 * High-cadence network state, sampled four times a second so the throughput
 * readout and charts on the Live tab move smoothly instead of stepping once
 * per second with the rest of the telemetry.
 */
data class NetworkUiState(
    val info: NetworkInfo? = null,
    val rxHistory: List<Float> = emptyList(),
    val txHistory: List<Float> = emptyList(),
)

private const val NETWORK_SAMPLE_MS = 250L
private const val NETWORK_HISTORY = 64

@OptIn(ExperimentalCoroutinesApi::class)
class MonitorViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = MonitorRepository(app)

    private val _ui = MutableStateFlow(MonitorUiState())
    val uiState = _ui.asStateFlow()

    private val _processes = MutableStateFlow(ProcessUiState())
    val processState = _processes.asStateFlow()

    private val _network = MutableStateFlow(NetworkUiState())
    val networkState = _network.asStateFlow()

    private val _stress = MutableStateFlow(StressUiState())
    val stressState = _stress.asStateFlow()

    private val batteryTracker = BatteryRateTracker()
    private var stressJob: Job? = null

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val live = MutableStateFlow(true)
    private val appActive = MutableStateFlow(true)

    private var processesActive = false
    private var processJob: Job? = null
    private val processMutex = Mutex()

    init {
        // Keep the access tier mirrored into UI state.
        viewModelScope.launch {
            Shell.mode.collect { mode -> _ui.update { it.copy(accessMode = mode) } }
        }

        // First run: detect root / Shizuku and gather static hardware facts.
        viewModelScope.launch {
            val shizuku = withContext(Dispatchers.IO) {
                runCatching { Shell.probeRoot() }
                Shell.shizukuRunning()
            }
            _ui.update { it.copy(shizukuRunning = shizuku, accessBusy = false, accessMode = Shell.currentMode) }
            val hw = withContext(Dispatchers.IO) { runCatching { repo.loadHardware() }.getOrNull() }
            if (hw != null) _ui.update { it.copy(hardware = hw) }
        }

        // Network throughput: four samples per second while visible and not paused.
        viewModelScope.launch {
            combine(live, appActive) { isLive, isActive -> isLive && isActive }
                .distinctUntilChanged()
                .flatMapLatest { on -> if (on) networkTicker() else emptyFlow() }
                .collect {
                    val info = withContext(Dispatchers.IO) {
                        runCatching { repo.sampleNetworkFast() }.getOrNull()
                    } ?: return@collect
                    _network.update { s ->
                        NetworkUiState(
                            info = info,
                            rxHistory = (s.rxHistory + info.rxBytesPerSec).takeLast(NETWORK_HISTORY),
                            txHistory = (s.txHistory + info.txBytesPerSec).takeLast(NETWORK_HISTORY),
                        )
                    }
                }
        }

        // Live telemetry: one sample per second while visible and not paused.
        viewModelScope.launch {
            combine(live, appActive) { isLive, isActive -> isLive && isActive }
                .distinctUntilChanged()
                .flatMapLatest { on -> if (on) ticker() else emptyFlow() }
                .collect {
                    val snap = withContext(Dispatchers.IO) { runCatching { repo.sample() }.getOrNull() } ?: return@collect
                    val batteryInsights = batteryTracker.observe(snap.battery, snap.timeMs)
                    val thermalInsights = computeThermalInsights(snap.cpu, snap.temperatures)
                    _ui.update { s ->
                        s.copy(
                            telemetry = snap,
                            history = s.history.push(snap),
                            batteryInsights = batteryInsights,
                            thermalInsights = thermalInsights,
                        )
                    }
                }
        }
    }

    private fun ticker(): Flow<Unit> = flow {
        while (currentCoroutineContext().isActive) {
            emit(Unit)
            delay(1000L)
        }
    }

    /**
     * Fast network loop. It is deliberately separate from the 1 Hz telemetry loop so
     * throughput can be measured and animated at 4 Hz without re-reading thermals,
     * storage or memory that often. Paced against a fixed clock so the 250 ms chart
     * interpolation lines up with real arrivals.
     */
    private fun networkTicker(): Flow<Unit> = flow {
        while (currentCoroutineContext().isActive) {
            val started = SystemClock.elapsedRealtime()
            emit(Unit)
            val spent = SystemClock.elapsedRealtime() - started
            delay((NETWORK_SAMPLE_MS - spent).coerceAtLeast(60L))
        }
    }

    fun toggleLive() {
        live.value = !live.value
        _ui.update { it.copy(live = live.value) }
    }

    fun setAppActive(active: Boolean) {
        if (appActive.value == active) return
        appActive.value = active
        updateProcessLoop()
    }

    fun setProcessesActive(active: Boolean) {
        if (processesActive == active) return
        processesActive = active
        updateProcessLoop()
    }

    fun refreshProcesses() {
        viewModelScope.launch {
            fetchProcesses(firstLoad = _processes.value.items.isEmpty(), manual = true)
            checkAccessQuietly()
        }
    }

    private fun updateProcessLoop() {
        val shouldRun = processesActive && appActive.value
        if (shouldRun) {
            if (processJob?.isActive == true) return
            processJob = viewModelScope.launch {
                fetchProcesses(firstLoad = _processes.value.items.isEmpty())
                while (isActive) {
                    delay(2600L)
                    fetchProcesses(firstLoad = false)
                    checkAccessQuietly()
                }
            }
        } else {
            processJob?.cancel()
            processJob = null
            _processes.update { it.copy(refreshing = false) }
        }
    }

    private suspend fun checkAccessQuietly() {
        val prev = Shell.currentMode
        withContext(Dispatchers.IO) { Shell.refreshMode() }
        val now = Shell.currentMode
        if (now != prev) {
            _ui.update { it.copy(accessMode = now, shizukuRunning = Shell.shizukuRunning()) }
        }
    }

    private suspend fun fetchProcesses(firstLoad: Boolean, manual: Boolean = false) {
        processMutex.withLock {
            if (firstLoad || manual) {
                _processes.update { it.copy(refreshing = true, loading = it.items.isEmpty() && it.lastUpdatedMs == 0L) }
            }
            val snap: ProcessSnapshot = withContext(Dispatchers.IO) {
                Shell.refreshMode()
                val mode = Shell.currentMode
                runCatching { repo.sampleProcesses(mode) }.getOrElse {
                    ProcessSnapshot(mode = mode, error = it.message ?: "Process scan failed")
                }
            }
            _processes.update {
                it.copy(
                    items = snap.items,
                    loading = false,
                    refreshing = false,
                    lastUpdatedMs = System.currentTimeMillis(),
                    error = snap.error,
                )
            }
        }
    }

    fun killProcess(item: ProcessInfo) {
        viewModelScope.launch {
            val outcome: KillOutcome = withContext(Dispatchers.IO) {
                runCatching { repo.kill(item) }.getOrElse { KillOutcome(false, it.message ?: "Could not stop ${item.label}") }
            }
            val message = if (outcome.success) {
                "${outcome.message} · up to ${Fmt.bytes(item.rssBytes)} freed"
            } else outcome.message
            _events.tryEmit(message)
            delay(420L)
            fetchProcesses(firstLoad = false, manual = true)
        }
    }

    /** Ask Shizuku for permission, then poll until the grant lands (or the dialog is dismissed). */
    fun requestShizukuAccess() {
        val requested = runCatching { Shell.requestShizukuPermission() }.isSuccess
        if (!requested) {
            _events.tryEmit("Shizuku is not available on this device")
            return
        }
        viewModelScope.launch {
            repeat(40) {
                delay(500L)
                val granted = withContext(Dispatchers.IO) { Shell.shizukuGranted() }
                if (granted) {
                    Shell.refreshMode()
                    _ui.update { it.copy(accessMode = Shell.currentMode, shizukuRunning = true) }
                    refreshProcesses()
                    return@launch
                }
            }
        }
    }

    fun recheckAccess() {
        if (_ui.value.accessBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(accessBusy = true) }
            val (mode, shizuku) = withContext(Dispatchers.IO) {
                runCatching { Shell.probeRoot() }
                Shell.refreshMode()
                Shell.currentMode to Shell.shizukuRunning()
            }
            _ui.update { it.copy(accessBusy = false, accessMode = mode, shizukuRunning = shizuku) }
            refreshProcesses()
        }
    }

    // ── Stability lab ────────────────────────────────────────────────────────

    fun startStressTest(durationSec: Int) {
        if (stressJob?.isActive == true) return
        val duration = durationSec.coerceIn(15, 180)
        _stress.value = StressUiState(running = true, durationSec = duration)
        stressJob = viewModelScope.launch {
            try {
                val result = StressRunner(getApplication()).run(duration) { point ->
                    _stress.update { it.copy(points = it.points + point) }
                }
                _stress.update { it.copy(running = false, result = result) }
            } catch (cancelled: CancellationException) {
                _stress.update { it.copy(running = false) }
                throw cancelled
            } catch (error: Throwable) {
                _stress.update {
                    it.copy(running = false, error = error.message ?: "The stress test could not run")
                }
            }
        }
    }

    fun stopStressTest() {
        stressJob?.cancel()
        stressJob = null
        _stress.update { it.copy(running = false) }
    }

    fun resetStressTest(durationSec: Int = _stress.value.durationSec) {
        if (_stress.value.running) return
        _stress.value = StressUiState(durationSec = durationSec.coerceIn(15, 180))
    }

    override fun onCleared() {
        processJob?.cancel()
        stressJob?.cancel()
        super.onCleared()
    }
}
