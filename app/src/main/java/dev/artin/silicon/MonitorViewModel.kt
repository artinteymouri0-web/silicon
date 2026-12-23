package dev.artin.silicon

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.artin.silicon.core.AccessMode
import dev.artin.silicon.core.AppPrefs
import dev.artin.silicon.core.Fmt
import dev.artin.silicon.core.Shell
import dev.artin.silicon.data.BatteryInsights
import dev.artin.silicon.data.BatteryRateTracker
import dev.artin.silicon.data.GpuBenchmarkResult
import dev.artin.silicon.data.GpuBenchmarkRunner
import dev.artin.silicon.data.GpuBenchmarkUpdate
import dev.artin.silicon.data.GpuCrashEstimate
import dev.artin.silicon.data.GpuTierResult
import dev.artin.silicon.data.HardwareInfo
import dev.artin.silicon.data.History
import dev.artin.silicon.data.KillOutcome
import dev.artin.silicon.data.MonitorRepository
import dev.artin.silicon.data.NetworkInfo
import dev.artin.silicon.data.ProcessExtras
import dev.artin.silicon.data.ProcessInfo
import dev.artin.silicon.data.ProcessSnapshot
import dev.artin.silicon.data.TelemetrySnapshot
import dev.artin.silicon.data.ThermalInsights
import dev.artin.silicon.data.computeThermalInsights
import dev.artin.silicon.widget.WidgetUpdater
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

data class ProcessUiState(
    val items: List<ProcessInfo> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val error: String? = null,
)

data class GpuBenchmarkUiState(
    val running: Boolean = false,
    val finished: Boolean = false,
    val phase: String = "Idle",
    val currentVertices: Int = 0,
    val currentFps: Float? = null,
    val progress: Float? = null,
    val results: List<GpuTierResult> = emptyList(),
    val estimate: GpuCrashEstimate? = null,
    val skippedVertices: List<Int> = emptyList(),
    val renderer: String? = null,
    val notes: List<String> = emptyList(),
    val abortedReason: String? = null,
    val error: String? = null,
)

data class ProcessExtrasState(
    val pid: Int = -1,
    val loading: Boolean = false,
    val extras: ProcessExtras? = null,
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

    private val _processExtras = MutableStateFlow(ProcessExtrasState())
    val processExtras = _processExtras.asStateFlow()

    private val _gpuBenchmark = MutableStateFlow(GpuBenchmarkUiState())
    val gpuBenchmark = _gpuBenchmark.asStateFlow()

    private val batteryTracker = BatteryRateTracker()
    private var extraJob: Job? = null
    private var telemetryTicks = 0
    private var tempAlertLatched = false
    private var lastTempAlertAtMs = 0L

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val live = MutableStateFlow(true)
    private val appActive = MutableStateFlow(true)

    private var processesActive = false
    private var processJob: Job? = null
    private var gpuJob: Job? = null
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
            if (hw != null) {
                _ui.update { it.copy(hardware = hw) }
                runCatching { WidgetUpdater.storeSocName(getApplication(), hw.soc.marketingName) }
            }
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
                    val peak = snap.temperatures.peakC ?: snap.temperatures.cpuC ?: snap.temperatures.batteryC
                    checkTemperatureAlert(peak)
                    telemetryTicks += 1
                    if (telemetryTicks % 5 == 0) {
                        viewModelScope.launch(Dispatchers.IO) {
                            runCatching { WidgetUpdater.updateAll(getApplication()) }
                        }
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
        val prevShizuku = _ui.value.shizukuRunning
        val (now, shizuku) = withContext(Dispatchers.IO) {
            Shell.refreshMode()
            Shell.currentMode to Shell.shizukuRunning()
        }
        if (now != prev || shizuku != prevShizuku) {
            _ui.update { it.copy(accessMode = now, shizukuRunning = shizuku) }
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

    // ── Thermal alert notifications ──────────────────────────────────────────

    private fun checkTemperatureAlert(peakC: Float?) {
        if (peakC == null) return
        val app = getApplication<Application>()
        val prefs = app.getSharedPreferences(AppPrefs.PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(AppPrefs.KEY_TEMP_ALERT, false)) {
            tempAlertLatched = false
            return
        }
        val threshold = prefs.getInt(AppPrefs.KEY_TEMP_THRESHOLD, AppPrefs.DEFAULT_TEMP_THRESHOLD).toFloat()
        val now = SystemClock.elapsedRealtime()
        if (peakC >= threshold) {
            if (!tempAlertLatched && now - lastTempAlertAtMs >= 5 * 60_000L) {
                tempAlertLatched = true
                lastTempAlertAtMs = now
                postTemperatureAlert(peakC, threshold)
            }
        } else if (peakC <= threshold - 2f) {
            tempAlertLatched = false
        }
    }

    private fun postTemperatureAlert(peakC: Float, threshold: Float) {
        runCatching {
            val app = getApplication<Application>()
            val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_THERMAL,
                    "Thermal alerts",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Warns when device temperature crosses your chosen limit"
                }
                manager.createNotificationChannel(channel)
            }
            val open = Intent(app, MainActivity::class.java).apply {
                action = WidgetUpdater.ACTION_OPEN_LIVE
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val contentIntent = PendingIntent.getActivity(app, 301, open, flags)
            val text = "Peak temperature is ${Fmt.tempC(peakC, 1)} — above your ${threshold.toInt()}°C limit."
            val notification = NotificationCompat.Builder(app, CHANNEL_THERMAL)
                .setSmallIcon(R.drawable.ic_stat_silicon)
                .setContentTitle("Silicon thermal alert")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .build()
            if (NotificationManagerCompat.from(app).areNotificationsEnabled()) {
                NotificationManagerCompat.from(app).notify(NOTIFICATION_ID_THERMAL, notification)
            }
        }
    }

    // ── Process extras ───────────────────────────────────────────────────────

    fun loadProcessExtras(item: ProcessInfo) {
        extraJob?.cancel()
        _processExtras.value = ProcessExtrasState(pid = item.pid, loading = true, extras = null)
        extraJob = viewModelScope.launch {
            val mode = withContext(Dispatchers.IO) {
                Shell.refreshMode()
                Shell.currentMode
            }
            val result = withContext(Dispatchers.IO) {
                runCatching { repo.processDetails(item, mode) }.getOrElse {
                    ProcessExtras(note = it.message ?: "Could not read process details")
                }
            }
            _processExtras.value = ProcessExtrasState(pid = item.pid, loading = false, extras = result)
        }
    }

    fun clearProcessExtras() {
        extraJob?.cancel()
        _processExtras.value = ProcessExtrasState()
    }

    fun showMessage(text: String) {
        _events.tryEmit(text)
    }

    // ── GPU vertex benchmark ─────────────────────────────────────────────────

    fun startGpuBenchmark() {
        if (gpuJob?.isActive == true) return
        _gpuBenchmark.value = GpuBenchmarkUiState(
            running = true,
            phase = "Starting off-screen OpenGL ES 2.0 context…",
        )
        gpuJob = viewModelScope.launch {
            try {
                val result: GpuBenchmarkResult = withContext(Dispatchers.Default) {
                    val activeJob = currentCoroutineContext()[Job]
                    GpuBenchmarkRunner(getApplication()).run(
                        isCancelled = { activeJob?.isActive != true },
                        onUpdate = { update -> applyGpuUpdate(update) },
                    )
                }
                _gpuBenchmark.update { state ->
                    state.copy(
                        running = false,
                        finished = true,
                        phase = if (result.unsupportedReason != null) "Unavailable" else "Complete",
                        currentVertices = 0,
                        currentFps = null,
                        progress = 1f,
                        results = result.results,
                        estimate = result.estimate ?: state.estimate,
                        skippedVertices = result.skippedVertices,
                        renderer = result.renderer ?: state.renderer,
                        notes = result.notes,
                        abortedReason = result.abortedReason,
                        error = result.unsupportedReason ?: state.error,
                    )
                }
            } catch (cancelled: CancellationException) {
                _gpuBenchmark.update {
                    it.copy(
                        running = false,
                        phase = "Stopped",
                        currentVertices = 0,
                        currentFps = null,
                    )
                }
                throw cancelled
            } catch (error: Throwable) {
                _gpuBenchmark.update {
                    it.copy(
                        running = false,
                        finished = true,
                        phase = "Failed",
                        currentVertices = 0,
                        currentFps = null,
                        error = error.message ?: "The GPU benchmark could not run",
                    )
                }
            }
        }
    }

    fun stopGpuBenchmark() {
        gpuJob?.cancel()
        _gpuBenchmark.update {
            it.copy(
                running = false,
                phase = "Stopped",
                currentVertices = 0,
                currentFps = null,
            )
        }
    }

    private fun applyGpuUpdate(update: GpuBenchmarkUpdate) {
        _gpuBenchmark.update { state ->
            state.copy(
                phase = update.phase.ifBlank { state.phase },
                currentVertices = update.currentVertices,
                currentFps = update.currentFps,
                progress = update.progress ?: state.progress,
                results = update.results,
                estimate = update.estimate ?: state.estimate,
                skippedVertices = update.skippedVertices,
                renderer = update.renderer ?: state.renderer,
                error = update.error ?: state.error,
            )
        }
    }

    override fun onCleared() {
        processJob?.cancel()
        extraJob?.cancel()
        gpuJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val CHANNEL_THERMAL = "silicon_thermal_alerts"
        private const val NOTIFICATION_ID_THERMAL = 4201
    }
}
