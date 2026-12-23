package dev.artin.silicon.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.Copper
import dev.artin.silicon.ui.theme.CopperBright
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.JetBrainsMono
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.SpaceGrotesk
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Shown after the guided tour (and from Settings) with a preview of the real
 * medium 4×2 home-screen widget. "Add to home screen" asks the launcher to pin
 * the actual widget via AppWidgetManager.requestPinAppWidget.
 */
@Composable
fun WidgetPreviewDialog(
    title: String,
    cpuPercent: Int?,
    tempC: Float?,
    batteryPercent: Int,
    charging: Boolean,
    memoryPercent: Int,
    freqMhz: Int,
    onAdd: () -> Boolean,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var added by remember { mutableStateOf(false) }
    var pinFailed by remember { mutableStateOf(false) }
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(460, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
    }
    LaunchedEffect(added) {
        if (added) {
            delay(1100L)
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .graphicsLayer {
                        alpha = entrance.value
                        translationY = (1f - entrance.value) * 40f
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(scheme.surfaceContainer)
                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.9f), RoundedCornerShape(22.dp))
                    .padding(horizontal = Space.lg, vertical = Space.lg),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Overline("Home screen widget")
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (added) "Widget requested" else "Silicon 4×2 widget",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                lineHeight = 28.sp,
                            ),
                            color = scheme.onSurface,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button, onClick = onDismiss)
                            .semantics { contentDescription = "Close widget preview" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SiIcons.X,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.height(Space.xs))
                Text(
                    text = "Live CPU load where Android exposes it, plus thermals, battery and memory in one home-screen card. Tap to open Silicon, or tap refresh on the widget to update.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.md))
                WidgetMockup(
                    title = title,
                    cpuPercent = cpuPercent,
                    tempC = tempC,
                    batteryPercent = batteryPercent,
                    charging = charging,
                    memoryPercent = memoryPercent,
                    freqMhz = freqMhz,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.md))
                Text(
                    text = "MEDIUM 4×2   ·   RESIZABLE   ·   LIVE TELEMETRY",
                    style = DataText.tiny.copy(letterSpacing = 0.8.sp),
                    color = scheme.onSurfaceVariant,
                )
                if (added || pinFailed) {
                    Spacer(Modifier.height(Space.sm))
                    val tint = if (added) scheme.tertiary else scheme.error
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(32.dp)
                                .background(tint, RoundedCornerShape(2.dp)),
                        )
                        Spacer(Modifier.width(Space.sm))
                        Text(
                            text = if (added) {
                                "Check your home screen to place the widget."
                            } else {
                                "This launcher doesn't support one-tap pinning. Open the launcher's widget picker and choose Silicon."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                            color = scheme.onSurface,
                        )
                    }
                }
                Spacer(Modifier.height(Space.md))
                ActionButton(
                    text = if (added) "Added — check your home screen" else "Add to home screen",
                    icon = if (added) SiIcons.CircleCheck else SiIcons.LayoutGrid,
                    tone = ButtonTone.PRIMARY,
                    enabled = !added,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (onAdd()) {
                            added = true
                        } else {
                            pinFailed = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.xs))
                ActionButton(
                    text = "Not now",
                    tone = ButtonTone.GHOST,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun WidgetMockup(
    title: String,
    cpuPercent: Int?,
    tempC: Float?,
    batteryPercent: Int,
    charging: Boolean,
    memoryPercent: Int,
    freqMhz: Int,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val ink = Color(0xFFF0F3F7)
    val muted = Color(0xFF8D9CAF)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0B1118))
            .border(1.dp, Color(0xFF243140), shape),
    ) {
        Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Copper),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SiIcons.Cpu,
                        contentDescription = null,
                        tint = Color(0xFF1F0C04),
                        modifier = Modifier.size(15.dp),
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        ),
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "SILICON · LIVE",
                        style = DataText.tiny.copy(
                            fontFamily = JetBrainsMono,
                            fontSize = 7.5.sp,
                            letterSpacing = 0.8.sp,
                        ),
                        color = muted,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFF273445), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SiIcons.RefreshCw,
                        contentDescription = null,
                        tint = muted,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(Modifier.height(11.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1.15f)) {
                    Text(
                        text = cpuPercent?.let { "$it%" } ?: "—",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 25.sp,
                            lineHeight = 27.sp,
                        ),
                        color = if (cpuPercent != null) ink else muted,
                    )
                    Text(
                        text = "CPU LOAD",
                        style = DataText.tiny.copy(
                            fontFamily = JetBrainsMono,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.6.sp,
                        ),
                        color = muted,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(32.dp)
                        .background(Color(0xFF243140)),
                )
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tempC?.let { "${it.roundToInt()}°" } ?: "—",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                        ),
                        color = Color(0xFFFFB07A),
                    )
                    Text(
                        text = "THERMAL",
                        style = DataText.tiny.copy(
                            fontFamily = JetBrainsMono,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.6.sp,
                        ),
                        color = muted,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$batteryPercent%",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                        ),
                        color = if (charging) Color(0xFFFF9A62) else Color(0xFF6FE0A6),
                    )
                    Text(
                        text = if (charging) "CHARGING" else "BATTERY",
                        style = DataText.tiny.copy(
                            fontFamily = JetBrainsMono,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.6.sp,
                        ),
                        color = muted,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF202C3A)),
            ) {
                val cpuNow = cpuPercent
                if (cpuNow != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((cpuNow.coerceIn(0, 100) / 100f).coerceAtLeast(0.03f))
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(CopperBright),
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "RAM $memoryPercent% · ${if (freqMhz > 0) String.format(java.util.Locale.US, "%.1f", freqMhz / 1000f) + " GHz" else "— GHz"}",
                    style = DataText.tiny.copy(fontFamily = JetBrainsMono, fontSize = 9.sp),
                    color = muted,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Text(
                    text = "now",
                    style = DataText.tiny.copy(fontFamily = JetBrainsMono, fontSize = 9.sp),
                    color = muted,
                )
            }
        }
    }
}
