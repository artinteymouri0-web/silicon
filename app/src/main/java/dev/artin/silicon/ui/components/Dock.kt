package dev.artin.silicon.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.CardRaised
import dev.artin.silicon.ui.theme.Copper
import dev.artin.silicon.ui.theme.CopperDeep
import dev.artin.silicon.ui.theme.GraphiteHigh
import dev.artin.silicon.ui.theme.Hairline
import dev.artin.silicon.ui.theme.Line
import dev.artin.silicon.ui.theme.isDarkUi

private data class DockItem(val icon: ImageVector, val label: String)

private val dockItems = listOf(
    DockItem(SiIcons.Activity, "Live"),
    DockItem(SiIcons.Layers, "Processes"),
    DockItem(SiIcons.Cpu, "Hardware"),
)

/**
 * Floating navigation dock. The active tab fills with the copper gradient and
 * scales up with a spring; inactive tabs stay quiet.
 */
@Composable
fun SiliconDock(
    currentPage: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isDarkUi()
    val shape = RoundedCornerShape(28.dp)

    Row(
        modifier = modifier
            .shadow(
                elevation = if (dark) 22.dp else 18.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.5f else 0.18f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.6f else 0.22f),
            )
            .clip(shape)
            .background(if (dark) GraphiteHigh.copy(alpha = 0.97f) else CardRaised.copy(alpha = 0.98f))
            .border(1.dp, if (dark) Hairline.copy(alpha = 0.9f) else Line, shape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dockItems.forEachIndexed { index, item ->
            DockTab(
                item = item,
                selected = index == currentPage,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun DockTab(
    item: DockItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val startColor by animateColorAsState(
        targetValue = if (selected) Copper else Color.Transparent,
        animationSpec = tween(240),
        label = "dockStart",
    )
    val endColor by animateColorAsState(
        targetValue = if (selected) CopperDeep else Color.Transparent,
        animationSpec = tween(240),
        label = "dockEnd",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color(0xFF2A1108) else (if (isDarkUi()) Color(0xFF97A4B7) else Color(0xFF4F5B6C)),
        animationSpec = tween(220),
        label = "dockContent",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "dockScale",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 0.94f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "dockIconScale",
    )
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .width(90.dp)
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(startColor, endColor)))
            .clickable(role = Role.Tab) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics {
                role = Role.Tab
                this.selected = selected
                contentDescription = item.label
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 0.2.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
        )
    }
}

/** Pill-shaped toast that floats above the dock. */
@Composable
fun SnackbarPill(
    message: String,
    modifier: Modifier = Modifier,
) {
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.4f))
            .clip(shape)
            .background(scheme.inverseSurface)
            .border(1.dp, scheme.inverseOnSurface.copy(alpha = 0.12f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = SiIcons.Info,
            contentDescription = null,
            tint = scheme.inversePrimary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = scheme.inverseOnSurface,
        )
    }
}
