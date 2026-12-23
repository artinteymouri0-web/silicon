package dev.artin.silicon.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import dev.artin.silicon.R
import dev.artin.silicon.data.HardwareInfo
import dev.artin.silicon.data.StressResult
import dev.artin.silicon.data.TelemetrySnapshot
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Exports shareable artifacts: a rendered spec card and text/JSON system reports. */
object ShareExport {

    data class ExportResult(val ok: Boolean, val message: String)

    fun shareSpecCard(
        context: Context,
        hardware: HardwareInfo,
        telemetry: TelemetrySnapshot?,
    ): ExportResult = runCatching {
        val bitmap = renderSpecCard(context, hardware, telemetry)
        val file = File(context.cacheDir, "silicon-spec-card.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "My device spec card from Silicon")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = android.content.ClipData.newRawUri("spec-card", uri)
        }
        context.startActivity(Intent.createChooser(send, "Share spec card"))
        ExportResult(true, "Spec card ready to share")
    }.getOrElse { ExportResult(false, it.message ?: "Could not create the spec card") }

    fun shareReport(
        context: Context,
        content: String,
        fileName: String,
        mime: String,
        chooserTitle: String,
    ): ExportResult = runCatching {
        val file = File(context.cacheDir, fileName)
        file.writeText(content)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Silicon system report")
            putExtra(Intent.EXTRA_TEXT, if (mime.startsWith("text/")) content.take(120_000) else "Silicon system report")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = android.content.ClipData.newRawUri("system-report", uri)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
        ExportResult(true, "System report ready to share")
    }.getOrElse { ExportResult(false, it.message ?: "Could not create the report") }

    // ── Spec card renderer ──────────────────────────────────────────────────

    private const val CARD_W = 1080
    private const val CARD_H = 1350

    private fun renderSpecCard(
        context: Context,
        hw: HardwareInfo,
        telemetry: TelemetrySnapshot?,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val title = typeface(context, R.font.space_grotesk_bold, Typeface.DEFAULT_BOLD)
        val semi = typeface(context, R.font.space_grotesk_semibold, Typeface.DEFAULT_BOLD)
        val medium = typeface(context, R.font.space_grotesk_medium, Typeface.DEFAULT_BOLD)
        val mono = typeface(context, R.font.jetbrains_mono_medium, Typeface.MONOSPACE)
        val regular = typeface(context, R.font.inter_regular, Typeface.DEFAULT)

        // Background + warm aurora.
        canvas.drawColor(Color.parseColor("#070A0F"))
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                880f, 80f, 780f,
                intArrayOf(Color.parseColor("#4A2113"), Color.parseColor("#1B1210"), Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), glow)
        val cool = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                80f, 1320f, 620f,
                intArrayOf(Color.parseColor("#0F2B33"), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), cool)
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10FFFFFF")
            strokeWidth = 1.5f
        }
        var gy = 120f
        while (gy < CARD_H) {
            canvas.drawLine(48f, gy, CARD_W - 48f, gy, grid)
            gy += 96f
        }
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#33455C")
        }
        canvas.drawRoundRect(RectF(30f, 30f, CARD_W - 30f, CARD_H - 30f), 56f, 56f, frame)

        fun text(
            value: String,
            x: Float,
            y: Float,
            size: Float,
            color: Int,
            tf: Typeface,
            letterSpacing: Float = 0f,
            align: Paint.Align = Paint.Align.LEFT,
        ) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = size
                typeface = tf
                textAlign = align
                this.letterSpacing = letterSpacing
            }
            canvas.drawText(value, x, y, p)
        }

        fun fitText(
            value: String,
            x: Float,
            y: Float,
            maxWidth: Float,
            size: Float,
            minSize: Float,
            color: Int,
            tf: Typeface,
        ) {
            var s = size
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                typeface = tf
            }
            p.textSize = s
            while (p.measureText(value) > maxWidth && s > minSize) {
                s -= 2f
                p.textSize = s
            }
            var out = value
            if (p.measureText(out) > maxWidth) {
                while (out.length > 4 && p.measureText("$out…") > maxWidth) out = out.dropLast(1)
                out = "$out…"
            }
            canvas.drawText(out, x, y, p)
        }

        // Top bar.
        val copper = Color.parseColor("#FF7A45")
        val onDark = Color.parseColor("#F1F4F8")
        val muted = Color.parseColor("#97A4B7")
        val dim = Color.parseColor("#6C7B90")
        canvas.drawCircle(92f, 98f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = copper })
        text("SILICON", 118f, 110f, 38f, onDark, title, 0.16f)
        text("DEVICE SPEC CARD", CARD_W - 84f, 108f, 22f, muted, mono, 0.14f, Paint.Align.RIGHT)

        // Hero tile.
        val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                84f, 170f, 284f, 370f,
                Color.parseColor("#FFA36E"), Color.parseColor("#D95B26"),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(RectF(84f, 170f, 284f, 370f), 46f, 46f, tile)
        val tileStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#55FFE1D0")
        }
        canvas.drawRoundRect(RectF(84f, 170f, 284f, 370f), 46f, 46f, tileStroke)
        // Stylized die + pins.
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CC42140A")
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0..3) {
            val offset = 122f + i * 28f
            canvas.drawLine(offset, 196f, offset, 176f, pinPaint)
            canvas.drawLine(offset, 344f, offset, 364f, pinPaint)
            canvas.drawLine(110f, offset, 90f, offset, pinPaint)
            canvas.drawLine(258f, offset, 278f, offset, pinPaint)
        }
        val die = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A1108") }
        canvas.drawRoundRect(RectF(130f, 216f, 238f, 324f), 24f, 24f, die)
        text("S", 184f, 291f, 78f, Color.parseColor("#FFD9C4"), title, align = Paint.Align.CENTER)
        text("SILICON INSIDE", 184f, 400f, 17f, dim, mono, 0.14f, Paint.Align.CENTER)

        // SoC block.
        val vendorLine = buildString {
            append(hw.soc.vendor.uppercase(Locale.US))
            hw.soc.nodeNm?.let { append(" · $it NM") }
            hw.soc.year?.let { append(" · $it") }
        }
        text(vendorLine, 330f, 214f, 23f, copper, mono, 0.10f)
        val nameLines = wrapTwoLines(hw.soc.marketingName, 62f, title, 640f)
        text(nameLines[0], 326f, 286f, 62f, onDark, title)
        if (nameLines.size > 1) {
            text(nameLines[1], 326f, 356f, 62f, onDark, title)
        } else {
            text(hw.soc.socModel, 330f, 344f, 30f, muted, mono)
        }
        if (nameLines.size > 1) {
            text(hw.soc.socModel, 330f, 394f, 26f, muted, mono)
        }
        val deviceName = "${hw.manufacturer} ${hw.model}".trim()
        fitText(deviceName, 330f, 424f, 640f, 27f, 18f, muted, regular)

        // Divider + triple stats.
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#263347")
            strokeWidth = 2f
        }
        canvas.drawLine(84f, 468f, CARD_W - 84f, 468f, divider)
        val statX = floatArrayOf(84f, 420f, 742f)
        val statLabels = arrayOf("CPU CORES", "MEMORY", "STORAGE")
        val statValues = arrayOf(
            hw.cpuCoreCount.toString(),
            Fmt.bytes(hw.ramTotalBytes),
            Fmt.bytes(hw.storageTotalBytes),
        )
        statLabels.forEachIndexed { i, label ->
            text(label, statX[i], 520f, 21f, muted, mono, 0.10f)
            fitText(statValues[i], statX[i], 580f, 300f, 52f, 30f, onDark, semi)
        }

        // GPU card.
        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0E1622") }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#1F2E42")
        }
        canvas.drawRoundRect(RectF(84f, 632f, CARD_W - 84f, 748f), 26f, 26f, card)
        canvas.drawRoundRect(RectF(84f, 632f, CARD_W - 84f, 748f), 26f, 26f, cardStroke)
        text("GPU", 118f, 678f, 20f, copper, mono, 0.12f)
        val gpu = hw.gpu.modelName ?: hw.gpu.renderer ?: "Not exposed by the platform"
        fitText(gpu, 118f, 724f, 800f, 33f, 22f, onDark, semi)

        // Two-column spec grid.
        val displayHz = hw.display.refreshRateHz?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
        val resText = if (hw.display.widthPx > 0) "${hw.display.widthPx} × ${hw.display.heightPx} · $displayHz Hz" else "Not exposed"
        val kernelShort = hw.kernelVersion.substringBefore(' ').take(28)
        val cells = listOf(
            "DISPLAY" to resText,
            "ANDROID" to "${hw.androidRelease} · API ${hw.sdkInt}",
            "CPU CLUSTERS" to hw.clusters.joinToString(" · ") { "${it.coreIndices.size}× ${Fmt.freqLabel(it.maxFreqMhz)}" },
            "SECURITY PATCH" to hw.securityPatch,
            "KERNEL" to kernelShort,
            "BUILD" to hw.buildId,
        )
        val cellW = (CARD_W - 168f - 36f) / 2f
        cells.forEachIndexed { index, (label, value) ->
            val col = index % 2
            val row = index / 2
            val x = 84f + col * (cellW + 36f)
            val y = 812f + row * 104f
            text(label, x, y, 20f, muted, mono, 0.10f)
            fitText(value, x, y + 38f, cellW, 31f, 20f, onDark, medium)
        }

        // Pills.
        val pills = buildList {
            add(hw.soc.vendor)
            hw.soc.nodeNm?.let { add("$it nm") }
            hw.soc.year?.let { add(it.toString()) }
            add(hw.soc.socModel)
            if (hw.is64Bit) add("64-bit")
        }
        var px = 84f
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#162131") }
        val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#2E4058")
        }
        val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 24f
            typeface = mono
            color = Color.parseColor("#D5DFED")
        }
        for (pill in pills) {
            val w = pillText.measureText(pill) + 44f
            if (px + w > CARD_W - 84f) break
            canvas.drawRoundRect(RectF(px, 1156f, px + w, 1214f), 29f, 29f, pillPaint)
            canvas.drawRoundRect(RectF(px, 1156f, px + w, 1214f), 29f, 29f, pillStroke)
            canvas.drawText(pill, px + 22f, 1192f, pillText)
            px += w + 14f
        }

        // Footer.
        text("Measured on-device · offline & privacy-first", 84f, 1274f, 23f, dim, regular)
        val date = SimpleDateFormat("MMM yyyy", Locale.US).format(Date())
        text(date.uppercase(Locale.US), CARD_W - 84f, 1274f, 21f, dim, mono, 0.08f, Paint.Align.RIGHT)
        return bitmap
    }

    private fun typeface(context: Context, fontRes: Int, fallback: Typeface): Typeface =
        runCatching { context.resources.getFont(fontRes) }.getOrDefault(fallback)

    private fun wrapTwoLines(text: String, size: Float, tf: Typeface, maxWidth: Float): List<String> {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = tf
        }
        if (p.measureText(text) <= maxWidth) return listOf(text)
        val words = text.split(' ')
        if (words.size < 2) return listOf(text)
        var first = ""
        var splitAt = -1
        for (i in words.indices) {
            val candidate = if (first.isEmpty()) words[i] else "$first ${words[i]}"
            if (p.measureText(candidate) <= maxWidth) {
                first = candidate
                splitAt = i
            } else break
        }
        if (splitAt < 0 || splitAt >= words.lastIndex) return listOf(text)
        val second = words.drop(splitAt + 1).joinToString(" ")
        return listOf(first, second)
    }

    // ── Reports ─────────────────────────────────────────────────────────────

    fun buildReportText(
        hardware: HardwareInfo?,
        telemetry: TelemetrySnapshot?,
        stress: StressResult? = null,
        generatedAtMs: Long = System.currentTimeMillis(),
    ): String = buildString {
        appendLine("SILICON SYSTEM REPORT")
        appendLine("Generated ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date(generatedAtMs))}")
        appendLine("All values read on-device. No network connection is used.")
        appendLine()
        if (hardware != null) {
            appendLine("[DEVICE]")
            appendLine("Manufacturer: ${hardware.manufacturer}")
            appendLine("Model: ${hardware.model} (${hardware.device})")
            appendLine("Brand: ${hardware.brand} · Board: ${hardware.board}")
            appendLine("SoC: ${hardware.soc.marketingName} (${hardware.soc.socModel})")
            appendLine("SoC vendor: ${hardware.soc.vendor}")
            hardware.soc.nodeNm?.let { appendLine("Process node: $it nm") }
            hardware.soc.year?.let { appendLine("Launch year: $it") }
            appendLine("Android: ${hardware.androidRelease} (API ${hardware.sdkInt})")
            appendLine("Build: ${hardware.buildId} · Security patch: ${hardware.securityPatch}")
            appendLine("Kernel: ${hardware.kernelVersion}")
            appendLine("ABIs: ${hardware.abis.joinToString(", ")} · 64-bit: ${hardware.is64Bit}")
            appendLine("CPU cores: ${hardware.cpuCoreCount}")
            hardware.clusters.forEach { cluster ->
                appendLine("Cluster ${cluster.label}: cores ${cluster.coreIndices.joinToString(",")} up to ${Fmt.freqLabel(cluster.maxFreqMhz)}")
            }
            if (hardware.governors.isNotEmpty()) appendLine("Governors: ${hardware.governors.joinToString(", ")}")
            appendLine("GPU: ${hardware.gpu.modelName ?: hardware.gpu.renderer ?: "—"}")
            appendLine("RAM: ${Fmt.bytes(hardware.ramTotalBytes)} · Storage: ${Fmt.bytes(hardware.storageTotalBytes)}")
            appendLine("Display: ${hardware.display.widthPx}×${hardware.display.heightPx} @ ${hardware.display.refreshRateHz ?: "—"} Hz, ${hardware.display.densityDpi} dpi")
            appendLine("Fingerprint: ${hardware.buildFingerprint}")
            appendLine()
        } else {
            appendLine("[DEVICE]")
            appendLine("Hardware inventory is still loading.")
            appendLine()
        }
        if (telemetry != null) {
            appendLine("[LIVE TELEMETRY]")
            appendLine("CPU load: ${Fmt.percent(telemetry.cpu.totalPercent, 1)} · Avg clock: ${Fmt.freqLabel(telemetry.cpu.avgFreqMhz)}")
            telemetry.cpu.cores.forEach { core ->
                appendLine("  Core ${core.index} (${core.tier.label}): ${Fmt.percent(core.usagePercent, 0)} at ${Fmt.freqLabel(core.freqMhz)} (max ${Fmt.freqLabel(core.maxFreqMhz)})${if (core.governor != null) " · ${core.governor}" else ""}")
            }
            appendLine("Memory: ${Fmt.bytes(telemetry.memory.usedBytes)} / ${Fmt.bytes(telemetry.memory.totalBytes)} (${Fmt.percent(telemetry.memory.usedPercent, 1)})")
            appendLine("Swap: ${Fmt.bytes(telemetry.memory.swapUsedBytes)} / ${Fmt.bytes(telemetry.memory.swapTotalBytes)}")
            appendLine("Thermal peak: ${telemetry.temperatures.peakC?.let { Fmt.tempC(it, 1) } ?: "—"}")
            telemetry.temperatures.zones.take(12).forEach { zone ->
                appendLine("  ${zone.type}: ${Fmt.tempC(zone.tempC, 1)}")
            }
            appendLine("Battery: ${telemetry.battery.levelPercent}% · ${telemetry.battery.status} · ${Fmt.watts(telemetry.battery.powerW)}")
            appendLine("Battery detail: ${telemetry.battery.charging.let { if (it) "charging" else "on battery" }} via ${telemetry.battery.plugType}, ${Fmt.milliamps(telemetry.battery.currentMa)}, ${Fmt.volts(telemetry.battery.voltageV)}")
            appendLine("Battery temp: ${telemetry.battery.temperatureC?.let { Fmt.tempC(it, 1) } ?: "—"} · Health: ${telemetry.battery.health} · Chemistry: ${telemetry.battery.technology}")
            appendLine("Network: ${telemetry.network.transport} · RX ${Fmt.rate(telemetry.network.rxBytesPerSec)} · TX ${Fmt.rate(telemetry.network.txBytesPerSec)}")
            telemetry.network.wifiStandard?.let { appendLine("Wi-Fi: $it · ${telemetry.network.wifiBand ?: "—"} · ${telemetry.network.wifiRssiDbm?.let { r -> "$r dBm (${telemetry.network.wifiSignalLabel ?: "—"})" } ?: "RSSI —"}") }
            telemetry.network.ipAddress?.let { appendLine("Wi-Fi IP: $it") }
            appendLine("Storage: ${Fmt.bytes(telemetry.storage.usedBytes)} used of ${Fmt.bytes(telemetry.storage.totalBytes)}")
            appendLine("Uptime: ${Fmt.durationMinutes((telemetry.uptimeSeconds / 60).toInt())}")
            appendLine()
        }
        if (stress != null) {
            appendLine("[STABILITY LAB]")
            appendLine("Duration: ${stress.durationSec}s · Verdict: ${stress.verdict}")
            appendLine("Peak clock: ${Fmt.freqLabel(stress.peakFreqMhz)} · Sustained: ${Fmt.freqLabel(stress.sustainedFreqMhz)} (${stress.sustainedPercent}% of peak)")
            appendLine("Average load: ${Fmt.percent(stress.avgLoadPercent, 1)} · Peak temp: ${stress.peakTempC?.let { Fmt.tempC(it, 1) } ?: "—"} · Rise: ${stress.tempRiseC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—"}")
            appendLine(stress.detail)
            appendLine()
        }
        appendLine("— Silicon")
    }

    fun buildReportJson(
        hardware: HardwareInfo?,
        telemetry: TelemetrySnapshot?,
        stress: StressResult? = null,
        generatedAtMs: Long = System.currentTimeMillis(),
    ): String = buildString {
        append("{\n")
        append("  \"generator\": \"Silicon\",\n")
        append("  \"generatedAt\": ${generatedAtMs},\n")
        append("  \"offline\": true,\n")
        if (hardware != null) {
            append("  \"hardware\": {\n")
            append("    \"manufacturer\": ${json(hardware.manufacturer)},\n")
            append("    \"model\": ${json(hardware.model)},\n")
            append("    \"device\": ${json(hardware.device)},\n")
            append("    \"board\": ${json(hardware.board)},\n")
            append("    \"soc\": {\n")
            append("      \"name\": ${json(hardware.soc.marketingName)},\n")
            append("      \"model\": ${json(hardware.soc.socModel)},\n")
            append("      \"vendor\": ${json(hardware.soc.vendor)},\n")
            append("      \"nodeNm\": ${hardware.soc.nodeNm ?: "null"},\n")
            append("      \"year\": ${hardware.soc.year ?: "null"}\n")
            append("    },\n")
            append("    \"android\": ${json(hardware.androidRelease)},\n")
            append("    \"sdkInt\": ${hardware.sdkInt},\n")
            append("    \"securityPatch\": ${json(hardware.securityPatch)},\n")
            append("    \"kernel\": ${json(hardware.kernelVersion)},\n")
            append("    \"buildId\": ${json(hardware.buildId)},\n")
            append("    \"abis\": [${hardware.abis.joinToString(", ") { json(it) }}],\n")
            append("    \"cpuCoreCount\": ${hardware.cpuCoreCount},\n")
            append("    \"ramTotalBytes\": ${hardware.ramTotalBytes},\n")
            append("    \"storageTotalBytes\": ${hardware.storageTotalBytes},\n")
            append("    \"gpu\": ${json(hardware.gpu.modelName ?: hardware.gpu.renderer ?: "")},\n")
            append("    \"display\": {\n")
            append("      \"widthPx\": ${hardware.display.widthPx},\n")
            append("      \"heightPx\": ${hardware.display.heightPx},\n")
            append("      \"densityDpi\": ${hardware.display.densityDpi},\n")
            append("      \"refreshRateHz\": ${hardware.display.refreshRateHz ?: "null"}\n")
            append("    }\n")
            append("  },\n")
        } else {
            append("  \"hardware\": null,\n")
        }
        if (telemetry != null) {
            append("  \"telemetry\": {\n")
            append("    \"timestampMs\": ${telemetry.timeMs},\n")
            append("    \"cpuPercent\": ${jsonNum(telemetry.cpu.totalPercent)},\n")
            append("    \"avgFreqMhz\": ${telemetry.cpu.avgFreqMhz},\n")
            append("    \"cores\": [\n")
            telemetry.cpu.cores.forEachIndexed { i, core ->
                append("      {\"index\": ${core.index}, \"tier\": ${json(core.tier.label)}, \"usagePercent\": ${jsonNum(core.usagePercent)}, \"freqMhz\": ${core.freqMhz}, \"maxFreqMhz\": ${core.maxFreqMhz}, \"governor\": ${json(core.governor ?: "")}}")
                append(if (i < telemetry.cpu.cores.lastIndex) ",\n" else "\n")
            }
            append("    ],\n")
            append("    \"memory\": {\"totalBytes\": ${telemetry.memory.totalBytes}, \"usedBytes\": ${telemetry.memory.usedBytes}, \"usedPercent\": ${jsonNum(telemetry.memory.usedPercent)}},\n")
            append("    \"temperatures\": {\"peakC\": ${telemetry.temperatures.peakC?.let { jsonNum(it) } ?: "null"}, \"cpuC\": ${telemetry.temperatures.cpuC?.let { jsonNum(it) } ?: "null"}, \"gpuC\": ${telemetry.temperatures.gpuC?.let { jsonNum(it) } ?: "null"}, \"batteryC\": ${telemetry.temperatures.batteryC?.let { jsonNum(it) } ?: "null"}},\n")
            append("    \"battery\": {\"levelPercent\": ${telemetry.battery.levelPercent}, \"charging\": ${telemetry.battery.charging}, \"status\": ${json(telemetry.battery.status)}, \"currentMa\": ${jsonNum(telemetry.battery.currentMa)}, \"voltageV\": ${jsonNum(telemetry.battery.voltageV)}, \"powerW\": ${jsonNum(telemetry.battery.powerW)}, \"temperatureC\": ${telemetry.battery.temperatureC?.let { jsonNum(it) } ?: "null"}, \"health\": ${json(telemetry.battery.health)}, \"technology\": ${json(telemetry.battery.technology)}},\n")
            append("    \"network\": {\"transport\": ${json(telemetry.network.transport)}, \"wifiStandard\": ${json(telemetry.network.wifiStandard ?: "")}, \"wifiBand\": ${json(telemetry.network.wifiBand ?: "")}, \"wifiRssiDbm\": ${telemetry.network.wifiRssiDbm ?: "null"}, \"ipAddress\": ${json(telemetry.network.ipAddress ?: "")}, \"rxBytesPerSec\": ${jsonNum(telemetry.network.rxBytesPerSec)}, \"txBytesPerSec\": ${jsonNum(telemetry.network.txBytesPerSec)}},\n")
            append("    \"storage\": {\"totalBytes\": ${telemetry.storage.totalBytes}, \"freeBytes\": ${telemetry.storage.freeBytes}},\n")
            append("    \"uptimeSeconds\": ${telemetry.uptimeSeconds}\n")
            append("  },\n")
        } else {
            append("  \"telemetry\": null,\n")
        }
        if (stress != null) {
            append("  \"stress\": {\n")
            append("    \"durationSec\": ${stress.durationSec},\n")
            append("    \"verdict\": ${json(stress.verdict)},\n")
            append("    \"peakFreqMhz\": ${stress.peakFreqMhz},\n")
            append("    \"sustainedFreqMhz\": ${stress.sustainedFreqMhz},\n")
            append("    \"sustainedPercent\": ${stress.sustainedPercent},\n")
            append("    \"avgLoadPercent\": ${jsonNum(stress.avgLoadPercent)},\n")
            append("    \"peakTempC\": ${stress.peakTempC?.let { jsonNum(it) } ?: "null"},\n")
            append("    \"tempRiseC\": ${stress.tempRiseC?.let { jsonNum(it) } ?: "null"},\n")
            append("    \"samples\": [\n")
            stress.samples.forEachIndexed { i, p ->
                append("      {\"t\": ${jsonNum(p.tSec)}, \"load\": ${jsonNum(p.loadPercent)}, \"avgMhz\": ${p.avgFreqMhz}, \"maxMhz\": ${p.maxFreqMhz}, \"topMhz\": ${p.topFreqMhz}, \"tempC\": ${p.tempC?.let { jsonNum(it) } ?: "null"}}")
                append(if (i < stress.samples.lastIndex) ",\n" else "\n")
            }
            append("    ]\n")
            append("  }\n")
        } else {
            append("  \"stress\": null\n")
        }
        append("}\n")
    }

    private fun json(value: String): String = buildString {
        append('"')
        for (c in value) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c.code < 0x20) append(String.format(Locale.US, "\\u%04x", c.code)) else append(c)
            }
        }
        append('"')
    }

    private fun jsonNum(value: Float): String =
        if (value.isFinite()) String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.') else "null"
}
