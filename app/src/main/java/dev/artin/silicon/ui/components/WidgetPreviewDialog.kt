package dev.artin.silicon.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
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
import dev.artin.silicon.ui.theme.SpaceGrotesk
import dev.artin.silicon.ui.theme.Space
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Shown after the guided tour (and from Settings) with an animated preview of the
 * real medium 4×2 home-screen widget. "Add to home screen" asks the launcher to pin
 * the actual widget via AppWidgetManager.requestPinAppWidget.
 */
@Composable
fun WidgetPreviewDialog(
    title: String,
    cpuPercent: Int,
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
        entrance.animateTo(1f, tween(620, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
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
                        scaleX = 0.9f + 0.1f * entrance.value
                        scaleY = 0.9f + 0.1f * entrance.value
                        translationY = (1f - entrance.value) * 56f
                    }
                    .shadow(28.dp, RoundedCornerShape(30.dp), ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.55f))
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                scheme.surfaceContainerHigh,
                                scheme.surfaceContainer,
                            ),
                        ),
                    )
                    .border(1.dp, scheme.outline.copy(alpha = 0.55f), RoundedCornerShape(30.dp))
                    .padding(horizontal = 18.dp, vertical = 18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Overline("Home screen widget", color = scheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (added) "Widget requested" else "Your chip, one glance away",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                lineHeight = 28.sp,
                            ),
                            color = scheme.onSurface,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest.copy(alpha = 0.7f))
                            .clickable(role = Role.Button, onClick = onDismiss)
                            .semantics { contentDescription = "Close widget preview" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SiIcons.X,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "A compact 4×2 widget that matches Silicon: live CPU load, thermals, battery and memory. Tap to open, tap the arrow to refresh.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                WidgetMockup(
                    title = title,
                    cpuPercent = cpuPercent,
                    tempC = tempC,
                    batteryPercent = batteryPercent,
                    charging = charging,
                    memoryPercent = memoryPercent,
                    freqMhz = freqMhz,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            // Gentle living tilt while the dialog settles in.
                            rotationZ = (1f - entrance.value) * -1.8f
                        },
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    MiniFeature("Live telemetry", SiIcons.Activity)
                    MiniFeature("Medium 4×2", SiIcons.LayoutGrid)
                    MiniFeature("Resizable", SiIcons.SlidersHorizontal)
                }
                if (added || pinFailed) {
                    Spacer(Modifier.height(10.dp))
                    val tint = if (added) scheme.tertiary else scheme.error
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(tint.copy(alpha = 0.10f))
                            .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (added) SiIcons.CircleCheck else SiIcons.Info,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(8.dp))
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
                Spacer(Modifier.height(16.dp))
                ActionButton(
                    text = when {
                        added -> "Added — check your home screen"
                        else -> "Add to home screen"
                    },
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
                Spacer(Modifier.height(8.dp))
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
private fun MiniFeature(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(scheme.surfaceContainerHighest.copy(alpha = 0.45f))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(11.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = DataText.tiny.copy(fontSize = 9.5.sp, letterSpacing = 0.1.sp),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun WidgetMockup(
    title: String,
    cpuPercent: Int,
    tempC: Float?,
    batteryPercent: Int,
    charging: Boolean,
    memoryPercent: Int,
    freqMhz: Int,
    modifier: Modifier = Modifier,
) {
    val shader = rememberInfiniteTransition(label = "widgetShimmer")
    val shimmer by shader.animateFloat(
        initialValue = -0.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "widgetShimmerPos",
    )
    val breathe = rememberInfiniteTransition(label = "widgetBreathe")
    val glow by breathe.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "widgetGlow",
    )
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .shadow(18.dp, shape, ambientColor = Color(0xFF000000).copy(alpha = 0.45f), spotColor = Color(0xFFFF7A45).copy(alpha = 0.18f))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF223147), Color(0xFF111925), Color(0xFF090D14)),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 420f),
                ),
            )
            .border(1.dp, Color(0xFF34465F), shape),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Copper.copy(alpha = 0.22f * glow), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, 0f),
                    radius = size.width * 0.7f,
                ),
                radius = size.width * 0.7f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, 0f),
            )
        }
        Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(CopperBright, Copper))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SiIcons.Cpu,
                        contentDescription = null,
                        tint = Color(0xFF2A1108),
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                        ),
                        color = Color(0xFFF1F4F8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "L I V E   T E L E M E T R Y",
                        style = DataText.tiny.copy(fontFamily = JetBrainsMono, fontSize = 7.5.sp, letterSpacing = 0.8.sp),
                        color = Color(0xFF8E9DB2),
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SiIcons.RefreshCw,
                        contentDescription = null,
                        tint = Color(0xFFB7C4D6),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Spacer(Modifier.height(11.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1.15f)) {
                    Text(
                        text = "$cpuPercent%",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            lineHeight = 28.sp,
                        ),
                        color = Color(0xFFF1F4F8),
                    )
                    Text(
                        text = "CPU LOAD",
                        style = DataText.tiny.copy(fontFamily = JetBrainsMono, fontSize = 8.5.sp, letterSpacing = 0.8.sp),
                        color = Color(0xFF8E9DB2),
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(34.dp)
                        .background(Color(0xFF2A3A50)),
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
                        style = DataText.tiny.copy(fontFamily = JetBrainsMono, fontSize = 8.5.sp, letterSpacing = 0.8.sp),
                        color = Color(0xFF8E9DB2),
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
                        style = DataText.tiny.copy(fontFamily = JetBrainsMono, fontSize = 8.5.sp, letterSpacing = 0.8.sp),
                        color = Color(0xFF8E9DB2),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x5597A4B7)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((cpuPercent.coerceIn(0, 100) / 100f).coerceAtLeast(0.03f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Copper, CopperBright))),
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "RAM $memoryPercent% · ${if (freqMhz > 0) String.format(java.util.Locale.US, "%.1f", freqMhz / 1000f) + " GHz" else "— GHz"}",
                    style = DataText.tiny.copy(fontFamily = JetBrainsMono, fontSize = 9.sp),
                    color = Color(0xFF8E9DB2),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Text(
                    text = "now",
                    style = DataText.tiny.copy(fontFamily = JetBrainsMono, fontSize = 9.sp),
                    color = Color(0xFF8E9DB2),
                )
            }
        }
        // Iridescent sheen sweeping across the glass card.
        Canvas(Modifier.matchParentSize()) {
            val bandWidth = size.width * 0.22f
            val x = size.width * shimmer
            val path = Path().apply {
                moveTo(x, 0f)
                lineTo(x + bandWidth, 0f)
                lineTo(x + bandWidth - size.height * 0.42f, size.height)
                lineTo(x - size.height * 0.42f, size.height)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.075f), Color.Transparent),
                    startX = x - size.height * 0.42f,
                    endX = x + bandWidth,
                ),
            )
        }
    }
}
