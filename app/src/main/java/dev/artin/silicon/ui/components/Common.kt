package dev.artin.silicon.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.Card
import dev.artin.silicon.ui.theme.CardRaised
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.Graphite
import dev.artin.silicon.ui.theme.GraphiteRaised
import dev.artin.silicon.ui.theme.Hairline
import dev.artin.silicon.ui.theme.Line
import dev.artin.silicon.ui.theme.LineSoft
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.isDarkUi

/** Rounded graphite surface used for every card in the app. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(Space.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = isDarkUi()
    val shape = RoundedCornerShape(26.dp)
    val fill = if (dark) {
        Brush.verticalGradient(listOf(GraphiteRaised, Graphite))
    } else {
        Brush.verticalGradient(listOf(CardRaised, Card))
    }
    val border = if (dark) Hairline.copy(alpha = 0.55f) else LineSoft
    val base = Modifier
        .clip(shape)
        .background(fill)
        .border(1.dp, border, shape)
    val interactive = if (onClick != null) base.clickable(onClick = onClick) else base
    Column(
        modifier = modifier.then(interactive).padding(contentPadding),
        content = content,
    )
}

/** Inset tile used inside a [Panel]. Slightly lighter than the card so layers read clearly. */
@Composable
fun TileBox(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    contentPadding: PaddingValues = PaddingValues(Space.md),
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkUi()
    val shape = RoundedCornerShape(16.dp)
    val bg = if (dark) scheme.surfaceContainerHigh.copy(alpha = 0.62f) else scheme.surfaceContainerLowest.copy(alpha = 0.9f)
    val border = tint?.copy(alpha = 0.22f) ?: if (dark) scheme.outlineVariant.copy(alpha = 0.9f) else scheme.outline.copy(alpha = 0.55f)
    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun Overline(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 1.5.sp,
            fontWeight = FontWeight.Medium,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Small overline with a trailing slot, used at the top of every card. */
@Composable
fun CardHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Overline(title)
        trailing?.invoke()
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    circle: Boolean = false,
) {
    val shape = if (circle) CircleShape else RoundedCornerShape(34)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.24f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    container: Color = tint.copy(alpha = 0.12f),
    borderColor: Color? = null,
) {
    val shape = RoundedCornerShape(50)
    val border = if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier
    Row(
        modifier = modifier
            .clip(shape)
            .background(container)
            .then(border)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                fontSize = 11.5.sp,
            ),
            color = tint,
            maxLines = 1,
        )
    }
}

enum class ButtonTone { PRIMARY, DANGER, TONAL, GHOST }

/** Pill-shaped action button. Always at least 48dp tall for comfortable touch targets. */
@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: ButtonTone = ButtonTone.PRIMARY,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    val (container, content) = when (tone) {
        ButtonTone.PRIMARY -> scheme.primary to scheme.onPrimary
        ButtonTone.DANGER -> scheme.error to scheme.onError
        ButtonTone.TONAL -> scheme.surfaceContainerHighest to scheme.onSurface
        ButtonTone.GHOST -> Color.Transparent to scheme.onSurfaceVariant
    }
    val alpha = if (enabled) 1f else 0.38f
    val bgModifier = when (tone) {
        ButtonTone.GHOST -> Modifier.border(1.dp, scheme.outline.copy(alpha = 0.6f * alpha), shape)
        ButtonTone.PRIMARY, ButtonTone.DANGER -> Modifier.background(
            Brush.horizontalGradient(
                listOf(container.copy(alpha = alpha), container.copy(alpha = alpha * 0.86f)),
            ),
        )
        ButtonTone.TONAL -> Modifier.background(container.copy(alpha = alpha))
    }
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .then(bgModifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content.copy(alpha = alpha),
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = content.copy(alpha = alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Circular 48dp icon button with an optional spinning loading state. */
@Composable
fun IconActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    enabled: Boolean = true,
    loading: Boolean = false,
    size: Dp = 48.dp,
    iconSize: Dp = 20.dp,
) {
    val transition = rememberInfiniteTransition(label = "spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "spinAngle",
    )
    val alpha = if (enabled) 1f else 0.36f
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(container)
            .border(1.dp, borderColor, CircleShape)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (loading) SiIcons.LoaderCircle else icon,
            contentDescription = contentDescription,
            tint = tint.copy(alpha = alpha),
            modifier = Modifier
                .size(iconSize)
                .then(if (loading) Modifier.rotate(angle) else Modifier),
        )
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    icon: ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    TileBox(modifier = modifier, contentPadding = PaddingValues(horizontal = Space.md, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 1.1.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = DataText.medium,
                color = valueColor,
                maxLines = 1,
            )
            if (unit != null) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Label / value row used in hardware spec sheets. */
@Composable
fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    mono: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.82f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1.55f),
            style = if (mono) DataText.small else MaterialTheme.typography.bodyMedium,
            color = valueColor,
        )
    }
}

@Composable
fun LegendItem(
    color: Color,
    label: String,
    value: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        if (value != null) {
            Spacer(Modifier.width(5.dp))
            Text(
                text = value,
                style = DataText.tiny,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "shimmerAlpha",
    )
    Box(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha * 0.32f)),
    )
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Space.xxl, vertical = Space.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon = icon, tint = tint, size = 60.dp, iconSize = 26.dp, circle = true)
        Spacer(Modifier.height(Space.lg))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Space.lg))
            ActionButton(text = actionLabel, onClick = onAction, tone = ButtonTone.TONAL)
        }
    }
}
