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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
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
import dev.artin.silicon.core.BatteryPowerCenter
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
    onOpenBatteryGuide: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val powerStatus = remember { BatteryPowerCenter.status(context) }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Overline("Preferences")
                        Spacer(Modifier.height(2.dp))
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
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.55f))
                                .border(
                                    1.dp,
                                    if (selected) Color.Transparent else scheme.outlineVariant.copy(alpha = 0.85f),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable(role = Role.RadioButton) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    prefs.applyThemeMode(mode)
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.30f))
                            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                            .padding(horizontal = Space.md, vertical = Space.sm),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Alert threshold",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = "Notify once when peak temperature reaches this limit",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${prefs.tempThresholdC}°",
                                style = DataText.medium,
                                color = scheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(Space.xs))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RoundStepButton("−", enabled = prefs.tempThresholdC > 40, description = "Lower alert threshold") {
                                prefs.applyTempThreshold(prefs.tempThresholdC - 1)
                            }
                            Spacer(Modifier.width(Space.sm))
                            RoundStepButton("+", enabled = prefs.tempThresholdC < 65, description = "Raise alert threshold") {
                                prefs.applyTempThreshold(prefs.tempThresholdC + 1)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(Space.md))
                Overline("Background reliability")
                Spacer(Modifier.height(Space.sm))
                TileBox(
                    modifier = Modifier.fillMaxWidth(),
                    tint = when (powerStatus.unrestricted) {
                        true -> m.success
                        false -> m.warning
                        null -> null
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when (powerStatus.unrestricted) {
                                true -> SiIcons.CircleCheck
                                false -> SiIcons.TriangleAlert
                                null -> SiIcons.Power
                            },
                            contentDescription = null,
                            tint = when (powerStatus.unrestricted) {
                                true -> m.success
                                false -> m.warning
                                null -> scheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(Space.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Battery restrictions",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = when (powerStatus.unrestricted) {
                                    true -> "No restrictions — background monitoring can run"
                                    false -> "${powerStatus.title} — guide opens Power settings"
                                    null -> "Status unavailable — open the guide for the Power steps"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(Space.sm))
                ActionButton(
                    text = "Battery optimization guide",
                    icon = SiIcons.Power,
                    tone = ButtonTone.TONAL,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                        onOpenBatteryGuide()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = "Shows every OEM path to Settings → Power → No restrictions and opens the right battery page automatically.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = scheme.onSurfaceVariant,
                )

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
                    text = "The tile shows live temperature, battery and CPU load where Android exposes it while the quick panel is open. Long-press the Silicon tile in Quick Settings to move or remove it.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = scheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(Space.md))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.outlineVariant.copy(alpha = 0.5f)),
                )
                Spacer(Modifier.height(Space.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = SiIcons.ShieldCheck,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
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
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Switch) { onChange(!checked) }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint.copy(alpha = if (enabled) 0.9f else 0.4f),
            modifier = Modifier.size(19.dp),
        )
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
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.55f))
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.4f),
        )
    }
}
