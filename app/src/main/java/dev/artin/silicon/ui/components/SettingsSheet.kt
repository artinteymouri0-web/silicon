package dev.artin.silicon.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.artin.silicon.core.AppPrefs
import dev.artin.silicon.core.ThemeMode
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.Metric
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.SpaceGrotesk

@Composable
fun SettingsDialog(
    prefs: AppPrefs,
    onDismiss: () -> Unit,
    onOpenWidgetPreview: () -> Unit,
    onTempAlertsChange: (Boolean) -> Unit,
    onAddQuickTile: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val haptics = LocalHapticFeedback.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Panel(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentPadding = PaddingValues(Space.lg),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(icon = SiIcons.SlidersHorizontal, tint = m.gpu, size = 40.dp, iconSize = 18.dp)
                    Spacer(Modifier.width(Space.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Overline("Preferences", color = m.gpu)
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = scheme.onSurface,
                        )
                    }
                    IconActionButton(
                        icon = SiIcons.X,
                        contentDescription = "Close settings",
                        onClick = onDismiss,
                        size = 40.dp,
                        iconSize = 16.dp,
                        tint = scheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(Space.lg))
                Overline("Appearance")
                Spacer(Modifier.height(Space.sm))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = prefs.themeMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.7f))
                                .border(
                                    1.dp,
                                    if (selected) Color.Transparent else scheme.outline.copy(alpha = 0.5f),
                                    RoundedCornerShape(50),
                                )
                                .clickable(role = Role.RadioButton) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    prefs.applyThemeMode(mode)
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                ),
                                color = if (selected) scheme.onPrimary else scheme.onSurface,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(Space.sm))
                ToggleRow(
                    title = "AMOLED black",
                    description = "True black surfaces in dark mode for OLED panels",
                    checked = prefs.amoled,
                    enabled = prefs.themeMode != ThemeMode.LIGHT,
                    icon = SiIcons.Snowflake,
                    tint = m.storage,
                    onChange = { prefs.applyAmoled(it) },
                )
                ToggleRow(
                    title = "Dynamic color",
                    description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        "Use Material You wallpaper colors on Android 12+"
                    } else {
                        "Requires Android 12 or newer"
                    },
                    checked = prefs.dynamicColor,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    icon = SiIcons.Sparkles,
                    tint = m.gpu,
                    onChange = { prefs.applyDynamicColor(it) },
                )

                Spacer(Modifier.height(Space.md))
                Overline("Thermal alerts")
                Spacer(Modifier.height(Space.sm))
                ToggleRow(
                    title = "Temperature notifications",
                    description = "Local notification when peak temperature crosses your limit",
                    checked = prefs.tempAlerts,
                    icon = SiIcons.Bell,
                    tint = m.thermal,
                    onChange = onTempAlertsChange,
                )
                if (prefs.tempAlerts) {
                    Spacer(Modifier.height(Space.sm))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.55f))
                            .border(1.dp, scheme.outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .padding(horizontal = Space.md, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alert threshold",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = "Notify once when the peak sensor reaches this temperature",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        RoundStepButton("−", enabled = prefs.tempThresholdC > 40, description = "Lower alert threshold") {
                            prefs.applyTempThreshold(prefs.tempThresholdC - 1)
                        }
                        Text(
                            text = "${prefs.tempThresholdC}°",
                            style = DataText.medium,
                            color = scheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        RoundStepButton("+", enabled = prefs.tempThresholdC < 65, description = "Raise alert threshold") {
                            prefs.applyTempThreshold(prefs.tempThresholdC + 1)
                        }
                    }
                }

                Spacer(Modifier.height(Space.md))
                Overline("Home screen & quick panel")
                Spacer(Modifier.height(Space.sm))
                ActionButton(
                    text = "Preview home-screen widget",
                    icon = SiIcons.LayoutGrid,
                    tone = ButtonTone.TONAL,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                        onOpenWidgetPreview()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.sm))
                ActionButton(
                    text = "Add Quick Settings tile",
                    icon = SiIcons.SlidersHorizontal,
                    tone = ButtonTone.GHOST,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddQuickTile()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = "The tile shows live CPU load and temperature while the quick panel is open. Long-press the Silicon tile in Quick Settings to move or remove it.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = scheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(Space.md))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.tertiary.copy(alpha = 0.08f))
                        .border(1.dp, scheme.tertiary.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .padding(horizontal = Space.md, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = SiIcons.ShieldCheck,
                        contentDescription = null,
                        tint = scheme.tertiary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(Space.sm))
                    Text(
                        text = "Everything stays on-device. Silicon requests no internet permission.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(Space.sm))
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Switch) { onChange(!checked) }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon = icon, tint = tint.copy(alpha = if (enabled) 1f else 0.4f), size = 36.dp, iconSize = 17.dp)
        Spacer(Modifier.width(Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) scheme.onSurface else scheme.onSurface.copy(alpha = 0.45f),
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                color = scheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
            )
        }
        Spacer(Modifier.width(Space.sm))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = scheme.onPrimary,
                checkedTrackColor = scheme.primary,
                uncheckedThumbColor = scheme.onSurfaceVariant,
                uncheckedTrackColor = scheme.surfaceContainerHighest,
                uncheckedBorderColor = scheme.outline.copy(alpha = 0.7f),
            ),
        )
    }
}

@Composable
private fun RoundStepButton(
    label: String,
    enabled: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (enabled) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh.copy(alpha = 0.4f))
            .border(1.dp, if (enabled) scheme.primary.copy(alpha = 0.4f) else scheme.outline.copy(alpha = 0.3f), CircleShape)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = if (enabled) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.4f),
        )
    }
}
