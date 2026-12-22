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
import rikka.shizuku.ShizukuRemoteProcess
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

    @Volatile
    private var shizukuProcessError: String? = null

    private fun runShizuku(cmd: String, timeoutMs: Long): ShellResult = runCatching {
        if (!shizukuRunning()) return ShellResult("", "Shizuku is not running", -1)
        val process = newShizukuProcess(arrayOf("sh", "-c", cmd))
        if (process == null) {
            val reason = shizukuProcessError?.takeIf { it.isNotBlank() }
            return ShellResult(
                "",
                if (reason != null) "Shizuku could not start a shell: $reason" else "Shizuku could not start a shell",
                -1,
            )
        }
        exec(process, timeoutMs)
    }.getOrElse { ShellResult("", it.message ?: "Shizuku call failed", -1) }

    /**
     * Shizuku's remote `newProcess` helper is private in API 13.x (it is deprecated
     * for removal in 14), so invoke it reflectively. Release builds are not minified,
     * keeping the original method name intact. Falls back to any 3-argument
     * `newProcess` overload so a signature tweak does not break process scanning.
     */
    private fun newShizukuProcess(cmd: Array<String>): Process? = runCatching {
        val method = runCatching {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
        }.getOrElse {
            Shizuku::class.java.declaredMethods.firstOrNull { m ->
                m.name == "newProcess" && m.parameterTypes.size == 3
            } ?: error("newProcess is not available in this Shizuku version")
        }
        method.isAccessible = true
        method.invoke(null, cmd, null, null) as? Process
    }.onFailure {
        val cause = it.cause ?: it
        shizukuProcessError = cause.message ?: cause.javaClass.simpleName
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
        val finished = awaitExit(process, timeoutMs)
        if (!finished) {
            runCatching { process.destroyForcibly() }
            tOut.join(250)
            tErr.join(250)
            return ShellResult(out.toString(), "Command timed out", -1)
        }
        // Give the reader threads time to drain the last chunks of a large listing.
        tOut.join(1500)
        tErr.join(400)
        val code = runCatching { process.exitValue() }.getOrDefault(-1)
        return ShellResult(out.toString().trimEnd('\n'), err.toString().trimEnd('\n'), code)
    }

    /**
     * Waits for [process] to exit.
     *
     * `ShizukuRemoteProcess` does not override `Process.waitFor(timeout, unit)`: the
     * inherited implementation polls `exitValue()`, and Shizuku's `exitValue()` throws
     * (wrapped as a RuntimeException) while the remote command is still running, so the
     * default loop gives up on its first poll and every command looked timed out.
     * Shizuku exposes `waitForTimeout(timeout, unit)` instead, which blocks on the server.
     */
    private fun awaitExit(process: Process, timeoutMs: Long): Boolean {
        if (process is ShizukuRemoteProcess) {
            val viaShizuku = runCatching { process.waitForTimeout(timeoutMs, TimeUnit.MILLISECONDS) }.getOrNull()
            if (viaShizuku != null) return viaShizuku
        }
        // Fallback: poll exitValue() without letting its "still running" exception
        // count as an exit (that is the trap in Process.waitFor(timeout, unit)).
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            val exited = runCatching { process.exitValue() }.isSuccess
            if (exited) return true
            if (System.currentTimeMillis() >= deadline) return false
            runCatching { Thread.sleep(40L) }
        }
    }
}
