package dev.artin.silicon.data

import java.io.File

/**
 * Reads thermal zones from sysfs. Android does not expose a public thermal API
 * to third-party apps, so this is best-effort: zones that SELinux hides are skipped.
 */
internal class ThermalReader {

    fun read(): Temperatures {
        val zones = ArrayList<ThermalReading>()
        val base = File("/sys/class/thermal")
        val dirs = base.listFiles { f -> f.name.startsWith("thermal_zone") } ?: emptyArray()
        val seen = HashSet<String>()
        for (dir in dirs.sortedBy { it.name }) {
            val type = runCatching { File(dir, "type").readText().trim() }.getOrNull().orEmpty()
            val raw = runCatching { File(dir, "temp").readText().trim().toFloatOrNull() }.getOrNull() ?: continue
            val temp = normalize(raw)
            if (temp == null) continue
            val key = type.ifEmpty { dir.name }
            if (!seen.add(key)) continue
            zones += ThermalReading(
                name = dir.name,
                type = key,
                tempC = temp,
                category = categorize(key),
            )
        }

        val sorted = zones.sortedWith(compareBy<ThermalReading> { it.category.ordinal }.thenByDescending { it.tempC })
        val cpu = sorted.filter { it.category == ThermalCategory.CPU }.maxOfOrNull { it.tempC }
        val gpu = sorted.filter { it.category == ThermalCategory.GPU }.maxOfOrNull { it.tempC }
        val battery = sorted.filter { it.category == ThermalCategory.BATTERY }.maxOfOrNull { it.tempC }
        val skin = sorted.filter { it.category == ThermalCategory.SKIN }.maxOfOrNull { it.tempC }
        val peak = sorted.filter { it.category != ThermalCategory.CHARGER }.maxOfOrNull { it.tempC } ?: sorted.maxOfOrNull { it.tempC }

        return Temperatures(
            zones = sorted,
            cpuC = cpu,
            gpuC = gpu,
            batteryC = battery,
            skinC = skin,
            peakC = peak,
        )
    }

    companion object {
        /** Normalises the three common sysfs scales (milli°C, deci°C, °C) to °C. */
        fun normalize(raw: Float): Float? {
            if (raw.isNaN() || raw <= 0f) return null
            val c = when {
                raw > 1000f -> raw / 1000f
                raw > 150f -> raw / 10f
                else -> raw
            }
            return if (c in 1f..150f) c else null
        }

        fun categorize(type: String): ThermalCategory {
            val t = type.lowercase()
            return when {
                t.contains("gpu") || t.contains("kgsl") || t.contains("gpuss") || t.contains("mali") -> ThermalCategory.GPU
                t.contains("batt") || t.contains("bms") -> ThermalCategory.BATTERY
                t.contains("skin") || t.contains("case") || t.contains("quiet") || t.contains("back") -> ThermalCategory.SKIN
                t.contains("cpu") || t.contains("cpuss") || t.contains("cluster") || t.contains("tsens") || t.contains("big") || t.contains("little") || t.contains("soc") || t.contains("apc") -> ThermalCategory.CPU
                t.contains("charg") || t.contains("usb") || t.contains("ibat") || t.contains("vbus") -> ThermalCategory.CHARGER
                else -> ThermalCategory.OTHER
            }
        }
    }
}
