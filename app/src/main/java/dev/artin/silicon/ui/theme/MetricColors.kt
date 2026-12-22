package dev.artin.silicon.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Load-dependent accent: copper at rest, amber under pressure, red at the limit. */
@Composable
fun loadColor(percent: Float): Color {
    val m = Metric.colors
    return when {
        percent >= 90f -> m.danger
        percent >= 70f -> m.warning
        else -> m.cpu
    }
}

/** Thermal severity ramp shared by CPU, GPU, skin and battery sensors. */
@Composable
fun tempColor(tempC: Float?): Color {
    val m = Metric.colors
    if (tempC == null) return MaterialTheme.colorScheme.onSurfaceVariant
    return when {
        tempC >= 56f -> m.danger
        tempC >= 47f -> m.warning
        tempC >= 40f -> lerp(m.success, m.warning, ((tempC - 40f) / 7f).coerceIn(0f, 1f))
        else -> m.success
    }
}

/** Battery level ramp. */
@Composable
fun batteryColor(percent: Int): Color {
    val m = Metric.colors
    return when {
        percent <= 15 -> m.danger
        percent <= 30 -> m.warning
        else -> m.battery
    }
}
