package dev.artin.silicon.data

import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import dev.artin.silicon.core.AccessMode
import dev.artin.silicon.core.AppIconCache
import dev.artin.silicon.core.Shell
import java.io.File

enum class ProcessOwner(val label: String) { APP("App"), SYSTEM("System"), NATIVE("Native") }

data class ProcessInfo(
    val pid: Int,
    val ppid: Int,
    val name: String,
    val packageName: String?,
    val label: String,
    val uid: Int,
    val owner: ProcessOwner,
    val rssBytes: Long,
    val cpuPercent: Float,
    val threads: Int,
    val state: String,
    val startedAtMs: Long?,
    val protected: Boolean,
    val cpuTimeMs: Long = 0L,
)

data class ProcessSnapshot(
    val items: List<ProcessInfo> = emptyList(),
    val timestampMs: Long = 0L,
    val mode: AccessMode = AccessMode.LIMITED,
    val error: String? = null,
)

data class KillOutcome(val success: Boolean, val message: String)

data class ProcessExtras(
    val services: List<String> = emptyList(),
    val wakelocks: List<String> = emptyList(),
    val note: String? = null,
)

/**
 * Enumerates processes. With root or Shizuku it reads /proc through a shell so
 * SELinux cannot hide other apps; in LIMITED mode it reads only what the
 * untrusted_app domain is allowed to see (usually just a handful of entries).
 */
internal class ProcessReader(private val context: Context) {

    private var prevTicks: Map<Int, Long> = emptyMap()
    private var prevTimeMs: Long = 0L
    private val ownPid = android.os.Process.myPid()
    private val pageSizeKb: Long by lazy { readPageSizeKb() }

    fun sample(mode: AccessMode): ProcessSnapshot {
        var shellFailure: String? = null
        val raw: List<RawProc> = when (mode) {
            AccessMode.ROOT, AccessMode.SHIZUKU -> {
                val scan = readViaShell()
                shellFailure = scan.second
                scan.first
            }
            AccessMode.LIMITED -> readLocally()
        }
        if (raw.isEmpty()) {
            val detail = when {
                mode == AccessMode.LIMITED -> null
                !shellFailure.isNullOrBlank() -> "Shell: $shellFailure"
                else -> "Could not read the process table"
            }
            return ProcessSnapshot(
                timestampMs = System.currentTimeMillis(),
                mode = mode,
                error = detail,
            )
        }

        val now = System.currentTimeMillis()
        val elapsedSec = if (prevTimeMs > 0L) (now - prevTimeMs) / 1000.0 else 0.0
        val newTicks = HashMap<Int, Long>(raw.size)
        val uptimeSec = SystemClock.elapsedRealtime() / 1000L
        val ownPackage = context.packageName

        val items = ArrayList<ProcessInfo>(raw.size)
        for (p in raw) {
            if (p.pid == ownPid || p.pid <= 1) continue
            // Kernel threads (empty cmdline, uid 0, no RSS) are noise in a process manager.
            if (p.uid == 0 && p.command.isEmpty() && p.rssKb <= 0L) continue

            val ticks = p.utime + p.stime
            newTicks[p.pid] = ticks
            val cpu = if (elapsedSec > 0.05) {
                val prev = prevTicks[p.pid]
                if (prev != null) {
                    ((ticks - prev).coerceAtLeast(0L) / 100.0 / elapsedSec * 100.0).toFloat().coerceIn(0f, 1600f)
                } else 0f
            } else 0f

            val processName = p.processName
            val pkg = if (p.uid >= 10_000) AppIconCache.resolvePackageName(context, p.uid, processName) else null
            val owner = when {
                pkg != null -> if (AppIconCache.isSystemPackage(context, pkg)) ProcessOwner.SYSTEM else ProcessOwner.APP
                p.uid == 1000 || p.uid == 0 -> ProcessOwner.SYSTEM
                else -> ProcessOwner.NATIVE
            }
            val label = when {
                pkg != null -> AppIconCache.label(context, pkg) ?: processName
                else -> processName.ifBlank { p.comm }
            }
            val protected = isProtected(p.pid, p.comm, processName, pkg, ownPackage, owner)
            val startSec = p.startTicks / 100.0
            val startedAt = if (p.startTicks > 0) now - ((uptimeSec - startSec) * 1000.0).toLong() else null

            items += ProcessInfo(
                pid = p.pid,
                ppid = p.ppid,
                name = processName.ifBlank { p.comm },
                packageName = pkg,
                label = label,
                uid = p.uid,
                owner = owner,
                rssBytes = p.rssKb.coerceAtLeast(0L) * 1024L,
                cpuPercent = cpu,
                threads = p.threads,
                state = p.state,
                startedAtMs = startedAt?.takeIf { it > 0 && it <= now + 1000 },
                protected = protected,
                cpuTimeMs = ticks * 10L,
            )
        }

        prevTicks = newTicks
        prevTimeMs = now
        return ProcessSnapshot(
            items = items.sortedWith(compareByDescending<ProcessInfo> { it.rssBytes }.thenBy { it.pid }),
            timestampMs = now,
            mode = mode,
        )
    }

    // ── Privileged path ──────────────────────────────────────────────────────

    /**
     * Reads the process table through the privileged shell (root or Shizuku).
     *
     * The whole scan is one POSIX `sh` script that uses only shell builtins and flushes
     * its buffer in bounded chunks. A single buffered `printf` overflows ARG_MAX
     * ("Argument list too long") once a device exposes several hundred processes, while
     * a small chunk stays well under the exec limit even when `printf` is not a builtin.
     * Fields are separated by literal tabs (no octal escapes that vary between shells).
     * Returns the parsed rows plus an error detail when nothing came back, so the UI can
     * explain *why* instead of showing a generic failure.
     */
    private fun readViaShell(): Pair<List<RawProc>, String?> {
        val tab = "\t"
        val nl = "\n"
        val script = """
            out=
            for p in /proc/[0-9]*; do
              [ -r "${'$'}p/stat" ] || continue
              pid=${'$'}{p#/proc/}
              IFS= read -r st < "${'$'}p/stat" 2>/dev/null || continue
              rss=0
              uid=0
              while read k v rest; do
                case "${'$'}k" in
                  Uid:*) uid=${'$'}v ;;
                  VmRSS:*) rss=${'$'}v; break ;;
                esac
              done < "${'$'}p/status" 2>/dev/null
              cmd=
              IFS= read -r cmd < "${'$'}p/cmdline" 2>/dev/null
              out="${'$'}out${'$'}pid$tab${'$'}st$tab${'$'}rss$tab${'$'}uid$tab${'$'}cmd$nl"
              if [ "${'$'}{#out}" -ge 16000 ]; then
                printf '%s' "${'$'}out"
                out=
              fi
            done
            if [ -n "${'$'}out" ]; then
              printf '%s' "${'$'}out"
            fi
        """.trimIndent()
        val result = Shell.run(script, timeoutMs = 12000L)
        if (result.stdout.isBlank()) {
            val detail = when {
                !result.ok -> result.errorText.ifBlank { "shell exited with code ${result.exitCode}" }
                result.stderr.isNotBlank() -> result.stderr.trim().lines().first()
                else -> "the shell returned no process data"
            }
            return emptyList<RawProc>() to detail
        }
        val out = ArrayList<RawProc>(256)
        for (line in result.stdout.lineSequence()) {
            if (line.isBlank()) continue
            val parts = line.split('\t', limit = 5)
            if (parts.size < 5) continue
            val pid = parts[0].trim().toIntOrNull() ?: continue
            val stat = parseStat(pid, parts[1]) ?: continue
            val rssKb = parts[2].trim().toLongOrNull()?.takeIf { it > 0L } ?: (stat.rssPages * pageSizeKb)
            val uid = parts[3].trim().toIntOrNull() ?: 0
            val cmdRaw = parts[4]
            out += RawProc(
                pid = pid, ppid = stat.ppid, comm = stat.comm, command = sanitizeCommand(cmdRaw),
                state = stat.state, utime = stat.utime, stime = stat.stime, threads = stat.threads,
                startTicks = stat.startTicks, rssKb = rssKb, uid = uid,
            )
        }
        return out to null
    }

    // ── Unprivileged fallback ────────────────────────────────────────────────

    private fun readLocally(): List<RawProc> {
        val out = ArrayList<RawProc>()
        val dirs = File("/proc").listFiles { f -> f.isDirectory && f.name.all { it.isDigit() } } ?: return out
        for (dir in dirs) {
            val pid = dir.name.toIntOrNull() ?: continue
            val statLine = runCatching { File(dir, "stat").readText() }.getOrNull() ?: continue
            val stat = parseStat(pid, statLine.trim()) ?: continue
            var rssKb = stat.rssPages * pageSizeKb
            var uid = 0
            runCatching { File(dir, "status").readLines() }.getOrNull()?.forEach { line ->
                when {
                    line.startsWith("VmRSS:") -> rssKb = line.substringAfter(':').trim().substringBefore(' ').toLongOrNull() ?: rssKb
                    line.startsWith("Uid:") -> uid = line.substringAfter(':').trim().substringBefore(' ').toIntOrNull() ?: uid
                }
            }
            val cmd = runCatching {
                val bytes = File(dir, "cmdline").readBytes()
                val end = bytes.indexOf(0.toByte()).let { if (it < 0) bytes.size else it }
                String(bytes, 0, end, Charsets.UTF_8)
            }.getOrNull().orEmpty()
            out += RawProc(
                pid = pid, ppid = stat.ppid, comm = stat.comm, command = sanitizeCommand(cmd),
                state = stat.state, utime = stat.utime, stime = stat.stime, threads = stat.threads,
                startTicks = stat.startTicks, rssKb = rssKb, uid = uid,
            )
        }
        return out
    }

    // ── Killing ──────────────────────────────────────────────────────────────

    fun kill(item: ProcessInfo): KillOutcome {
        if (item.protected) return KillOutcome(false, "${item.label} is protected")
        val mode = Shell.currentMode
        if (mode == AccessMode.LIMITED) {
            val pkg = item.packageName
            if (pkg != null && item.owner == ProcessOwner.APP) {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val ok = runCatching { am?.killBackgroundProcesses(pkg) != null }.getOrDefault(false)
                return if (ok) KillOutcome(true, "Asked Android to stop ${item.label}")
                else KillOutcome(false, "Android refused to stop ${item.label}")
            }
            return KillOutcome(false, "Root or Shizuku is required to stop this process")
        }

        val pkg = item.packageName
        if (pkg != null) {
            val stop = Shell.run("am force-stop ${shellToken(pkg)}")
            val stopFailed = !stop.ok || stop.stdout.contains("Error", ignoreCase = true) || stop.stdout.contains("Exception", ignoreCase = true) || stop.stderr.isNotBlank()
            if (!stopFailed) {
                return KillOutcome(true, "Stopped ${item.label}")
            }
            if (mode == AccessMode.SHIZUKU) {
                return KillOutcome(false, stop.errorText.ifBlank { "Could not stop ${item.label}" })
            }
        }

        if (mode == AccessMode.ROOT) {
            val res = Shell.run("kill -9 ${item.pid}")
            return if (res.ok && res.stderr.isBlank()) KillOutcome(true, "Killed ${item.label}")
            else KillOutcome(false, res.errorText.ifBlank { "Could not kill ${item.label}" })
        }
        return KillOutcome(false, "Shizuku cannot kill native process ${item.label}; root is required")
    }

    // ── Services & wake locks (privileged) ───────────────────────────────────

    fun details(item: ProcessInfo, mode: AccessMode): ProcessExtras {
        if (mode == AccessMode.LIMITED) {
            return ProcessExtras(
                note = "Root or Shizuku is required to list services and wake locks for other processes.",
            )
        }
        val pkg = item.packageName
        val services = if (!pkg.isNullOrBlank()) {
            val result = Shell.run("dumpsys activity services ${shellToken(pkg)}", timeoutMs = 5000L)
            parseServices(result.stdout, pkg)
        } else {
            emptyList()
        }
        val allWakelocks = runCatching {
            val result = Shell.run("dumpsys power", timeoutMs = 5000L)
            parseWakelocks(result.stdout)
        }.getOrDefault(emptyList())
        val matched = allWakelocks.filter { wk ->
            val text = wk.second
            text.contains("uid=${item.uid}") ||
                (!pkg.isNullOrBlank() && text.contains(pkg)) ||
                text.contains(item.name)
        }.map { it.first }.distinct().take(8)
        val wakelocks = if (matched.isNotEmpty()) {
            matched
        } else {
            allWakelocks.map { it.first }.distinct().take(5)
        }
        val note = when {
            wakelocks.isNotEmpty() && matched.isEmpty() ->
                "No wake locks attributed to this process; showing active device wake locks."
            services.isEmpty() && wakelocks.isEmpty() && pkg.isNullOrBlank() ->
                "No package is associated with this native process."
            else -> null
        }
        return ProcessExtras(services = services, wakelocks = wakelocks, note = note)
    }

    private fun parseServices(output: String, pkg: String): List<String> {
        if (output.isBlank()) return emptyList()
        val out = LinkedHashSet<String>()
        val regex = Regex("ServiceRecord\\{[^}]*?\\s([^\\s}]+/[^\\s}]+)\\}")
        for (line in output.lineSequence()) {
            if (!line.contains("ServiceRecord{")) continue
            val raw = regex.find(line)?.groupValues?.getOrNull(1) ?: continue
            val readable = if (raw.startsWith("$pkg/")) {
                val suffix = raw.substringAfter('/')
                if (suffix.startsWith(".")) pkg + suffix else suffix
            } else raw
            out += readable
            if (out.size >= 12) break
        }
        return out.toList()
    }

    /** Returns (tag, raw line) pairs from the "Wake Locks" block of dumpsys power. */
    private fun parseWakelocks(output: String): List<Pair<String, String>> {
        if (output.isBlank()) return emptyList()
        val lines = output.lines()
        val start = lines.indexOfFirst { it.trimStart().startsWith("Wake Locks: size=") }
        if (start < 0) return emptyList()
        val out = ArrayList<Pair<String, String>>()
        for (i in start + 1 until lines.size) {
            val line = lines[i]
            if (line.isBlank()) break
            if (!line.startsWith(" ") && !line.startsWith("\t")) break
            val tag = Regex("'([^']+)'").find(line)?.groupValues?.getOrNull(1) ?: continue
            out += tag to line
        }
        return out
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private data class RawProc(
        val pid: Int, val ppid: Int, val comm: String, val command: String,
        val state: String, val utime: Long, val stime: Long, val threads: Int,
        val startTicks: Long, val rssKb: Long, val uid: Int,
    ) {
        val processName: String get() = command.ifBlank { comm }
    }

    private data class StatFields(
        val comm: String, val state: String, val ppid: Int, val utime: Long, val stime: Long,
        val threads: Int, val startTicks: Long, val rssPages: Long,
    )

    private fun parseStat(pid: Int, line: String): StatFields? {
        val open = line.indexOf('(')
        val close = line.lastIndexOf(')')
        if (open < 0 || close <= open) return null
        val comm = line.substring(open + 1, close)
        val rest = line.substring(close + 1).trim().split(Regex("\\s+"))
        if (rest.size < 22) return null
        return StatFields(
            comm = comm,
            state = stateLabel(rest[0]),
            ppid = rest[1].toIntOrNull() ?: 0,
            utime = rest[11].toLongOrNull() ?: 0L,
            stime = rest[12].toLongOrNull() ?: 0L,
            threads = rest[17].toIntOrNull() ?: 0,
            startTicks = rest[19].toLongOrNull() ?: 0L,
            rssPages = rest[21].toLongOrNull() ?: 0L,
        )
    }

    private fun stateLabel(code: String): String = when (code.firstOrNull()) {
        'R' -> "Running"
        'S' -> "Sleeping"
        'D' -> "Disk sleep"
        'Z' -> "Zombie"
        'T', 't' -> "Stopped"
        'I' -> "Idle"
        'X', 'x' -> "Dead"
        'W' -> "Paging"
        else -> "Unknown"
    }

    private fun sanitizeCommand(raw: String): String {
        val clean = raw.replace("\u0000", " ").trim()
        if (clean.isEmpty()) return ""
        // cmdline is NUL-separated argv; first token is the process name.
        return clean.substringBefore(' ').substringBefore('\u0000')
    }

    private fun isProtected(pid: Int, comm: String, processName: String, pkg: String?, ownPkg: String, owner: ProcessOwner): Boolean {
        if (pid <= 1) return true
        val n = comm.lowercase()
        if (n.startsWith("kworker") || n.startsWith("kswapd") || n.startsWith("migration/") || n.startsWith("rcu") ||
            n.startsWith("irq/") || n.startsWith("kcompactd") || n.startsWith("jbd2") || n.startsWith("hwrng") || n == "init"
        ) return true
        if (n in CORE_PROCESSES) return true
        val p = (pkg ?: processName).lowercase()
        if (p == ownPkg.lowercase() || p.startsWith(ownPkg.lowercase() + ":")) return true
        if (p in PROTECTED_PACKAGES) return true
        if (processName.lowercase() in CORE_PROCESSES) return true
        return false
    }

    private fun readPageSizeKb(): Long {
        val kb = runCatching {
            File("/proc/self/smaps").useLines { lines ->
                lines.firstOrNull { it.startsWith("KernelPageSize:") }
                    ?.substringAfter(':')?.trim()?.substringBefore(' ')?.toLongOrNull()
            }
        }.getOrNull()
        return if (kb != null && kb > 0) kb else 4L
    }

    private fun shellToken(value: String): String {
        // Package names are validated [A-Za-z0-9_.]; fall back to single quotes if anything else sneaks in.
        return if (value.all { it.isLetterOrDigit() || it == '.' || it == '_' || it == ':' }) value
        else "'" + value.replace("'", "'\\''") + "'"
    }

    companion object {
        private val CORE_PROCESSES = setOf(
            "init", "system_server", "zygote", "zygote64", "zygote32", "surfaceflinger", "servicemanager",
            "hwservicemanager", "vold", "adbd", "ueventd", "logd", "netd", "tombstoned", "installd", "keystore",
            "gatekeeperd", "healthd", "lmkd", "magiskd", "magisk", "su", "daemonsu", "apexd", "credstore",
            "statsd", "traced", "traced_probes", "bpfloader", "vendor_init",
        )
        private val PROTECTED_PACKAGES = setOf(
            "android", "com.android.systemui", "com.android.phone", "com.android.providers.telephony",
            "com.android.bluetooth", "com.android.networkstack", "com.google.android.networkstack",
        )
    }
}
