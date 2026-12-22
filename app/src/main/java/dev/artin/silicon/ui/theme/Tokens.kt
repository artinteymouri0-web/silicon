package dev.artin.silicon.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Spacing tokens. Nothing in the UI uses raw dp for layout rhythm. */
object Space {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val huge = 40.dp
    val giant = 56.dp

    /** Horizontal page gutter. */
    val gutter = 18.dp

    /** Extra bottom padding so scroll content clears the floating dock. */
    val dockClearance = 118.dp
}

@Immutable
data class MetricPalette(
    val cpu: Color,
    val cpuSoft: Color,
    val gpu: Color,
    val ram: Color,
    val ramSoft: Color,
    val storage: Color,
    val thermal: Color,
    val battery: Color,
    val netDown: Color,
    val netUp: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    val spotlight: Color,
    val chipHighlight: Color,
    val dieTop: Color,
    val dieMid: Color,
    val dieBottom: Color,
    val packageTop: Color,
    val packageMid: Color,
    val packageBottom: Color,
)

val DarkMetrics = MetricPalette(
    cpu = Color(0xFFFF8752),
    cpuSoft = Color(0xFFFFB58E),
    gpu = Color(0xFF4FD6E8),
    ram = Color(0xFF8EA6FF),
    ramSoft = Color(0xFF5F74C9),
    storage = Color(0xFF6FE0A6),
    thermal = Color(0xFFFFC857),
    battery = Color(0xFFA6E05F),
    netDown = Color(0xFF58D5E8),
    netUp = Color(0xFFFF9B66),
    danger = Color(0xFFFF625F),
    success = Color(0xFF6FE0A6),
    warning = Color(0xFFFFC857),
    spotlight = Color(0xFF2B160C),
    chipHighlight = Color(0xFFFFE2CC),
    dieTop = Color(0xFFFFB377),
    dieMid = Color(0xFFD2551F),
    dieBottom = Color(0xFF4E1608),
    packageTop = Color(0xFF343D4C),
    packageMid = Color(0xFF1A212C),
    packageBottom = Color(0xFF0B0F15),
)

val LightMetrics = MetricPalette(
    cpu = Color(0xFFC24E17),
    cpuSoft = Color(0xFFE9A27E),
    gpu = Color(0xFF0A7F92),
    ram = Color(0xFF4F63CE),
    ramSoft = Color(0xFF9BA8EE),
    storage = Color(0xFF1E8556),
    thermal = Color(0xFFB26A00),
    battery = Color(0xFF5B8A15),
    netDown = Color(0xFF0A7F92),
    netUp = Color(0xFFC24E17),
    danger = Color(0xFFBF2F2C),
    success = Color(0xFF1E8556),
    warning = Color(0xFFB26A00),
    spotlight = Color(0xFFF3D9C7),
    chipHighlight = Color(0xFFFFF1E4),
    dieTop = Color(0xFFFFC08C),
    dieMid = Color(0xFFDD6A2E),
    dieBottom = Color(0xFF7A2A0D),
    packageTop = Color(0xFF596479),
    packageMid = Color(0xFF2E3848),
    packageBottom = Color(0xFF141A23),
)

val LocalMetrics = staticCompositionLocalOf { DarkMetrics }

object Metric {
    val colors: MetricPalette
        @Composable get() = LocalMetrics.current
}
