package dev.artin.silicon.core

import android.content.pm.PackageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

enum class AccessMode { ROOT, SHIZUKU, LIMITED }

data class ShellResult(val stdout: String, val stderr: String, val exitCode: Int) {
    val ok: Boolean get() = exitCode == 0
    val errorText: String get() = stderr.trim().ifEmpty { stdout.trim() }.lines().firstOrNull { it.isNotBlank() }.orEmpty()
}

/**
 * Privileged command bridge. Three tiers, best first:
 *  1. ROOT    — `su -c` (full visibility and control)
 *  2. SHIZUKU — ADB-level shell via the Shizuku app (full /proc visibility + `am force-stop`)
 *  3. LIMITED — no privileges; Android hides other processes from us
 */
object Shell {

    private val _mode = MutableStateFlow(AccessMode.LIMITED)
    val mode: StateFlow<AccessMode> = _mode

    @Volatile
    private var rootGranted = false

    @Volatile
    private var lastRootProbe = 0L

    private const val SHIZUKU_REQUEST_CODE = 4242
    private val listenerRegistered = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val currentMode: AccessMode get() = _mode.value

    /** Blocking probe — call from an IO dispatcher. Never call on the main thread. */
    fun probeRoot(): Boolean {
        val ok = runCatching {
            val process = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
            val finished = process.waitFor(1600, TimeUnit.MILLISECONDS)
            val output = if (finished) process.inputStream.bufferedReader().use { it.readText() } else ""
            if (!finished) process.destroyForcibly()
            finished && output.contains("uid=0")
        }.getOrDefault(false)
        rootGranted = ok
        lastRootProbe = System.currentTimeMillis()
        refreshMode()
        return ok
    }

    fun shizukuRunning(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun shizukuGranted(): Boolean = runCatching {
        shizukuRunning() && (Shizuku.isPreV11() || Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED)
    }.getOrDefault(false)

    /** Cheap re-evaluation of the active tier. */
    fun refreshMode() {
        _mode.value = when {
            rootGranted -> AccessMode.ROOT
            shizukuGranted() -> AccessMode.SHIZUKU
            else -> AccessMode.LIMITED
        }
    }

    /** Called from a composable click (main thread). Shows Shizuku's own consent dialog. */
    fun requestShizukuPermission() {
        runCatching {
            if (listenerRegistered.compareAndSet(false, true)) {
                Shizuku.addRequestPermissionResultListener { requestCode, _ ->
                    if (requestCode == SHIZUKU_REQUEST_CODE) {
                        scope.launch {
                            delay(150)
                            refreshMode()
                        }
                    }
                }
            }
            Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
        }
    }

    /** Forget a previously granted root decision so the next probe can ask again. */
    fun resetRootProbe() {
        rootGranted = false
        lastRootProbe = 0L
        refreshMode()
    }

    fun run(cmd: String, timeoutMs: Long = 9000L): ShellResult = when (_mode.value) {
        AccessMode.ROOT -> runRoot(cmd, timeoutMs)
        AccessMode.SHIZUKU -> runShizuku(cmd, timeoutMs)
        AccessMode.LIMITED -> ShellResult("", "No privileged access", -1)
    }

    private fun runRoot(cmd: String, timeoutMs: Long): ShellResult = runCatching {
        exec(ProcessBuilder("su", "-c", cmd).start(), timeoutMs)
    }.getOrElse { ShellResult("", it.message ?: "su failed", -1) }

    private fun runShizuku(cmd: String, timeoutMs: Long): ShellResult = runCatching {
        if (!shizukuRunning()) return ShellResult("", "Shizuku is not running", -1)
        val process = newShizukuProcess(arrayOf("sh", "-c", cmd))
            ?: return ShellResult("", "Shizuku call failed", -1)
        exec(process, timeoutMs)
    }.getOrElse { ShellResult("", it.message ?: "Shizuku call failed", -1) }

    /**
     * Shizuku's remote `newProcess` helper is private in API 13.x (it is deprecated
     * for removal in 14), so invoke it reflectively. Release builds are not minified,
     * keeping the original method name intact.
     */
    private fun newShizukuProcess(cmd: Array<String>): Process? = runCatching {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        )
        method.isAccessible = true
        method.invoke(null, cmd, null, null) as? Process
    }.getOrNull()

    private fun exec(process: Process, timeoutMs: Long): ShellResult {
        val out = StringBuilder()
        val err = StringBuilder()
        val tOut = Thread {
            runCatching { process.inputStream.bufferedReader().forEachLine { out.appendLine(it) } }
        }.apply { isDaemon = true; start() }
        val tErr = Thread {
            runCatching { process.errorStream.bufferedReader().forEachLine { err.appendLine(it) } }
        }.apply { isDaemon = true; start() }
        val finished = runCatching { process.waitFor(timeoutMs, TimeUnit.MILLISECONDS) }.getOrDefault(false)
        if (!finished) {
            runCatching { process.destroyForcibly() }
            tOut.join(250)
            tErr.join(250)
            return ShellResult(out.toString(), "Command timed out", -1)
        }
        tOut.join(400)
        tErr.join(400)
        val code = runCatching { process.exitValue() }.getOrDefault(-1)
        return ShellResult(out.toString().trimEnd('\n'), err.toString().trimEnd('\n'), code)
    }
}
