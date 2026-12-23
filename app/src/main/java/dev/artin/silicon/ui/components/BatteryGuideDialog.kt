package dev.artin.silicon.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.artin.silicon.core.BatteryGuideProfile
import dev.artin.silicon.core.BatteryPowerCenter
import dev.artin.silicon.core.BatteryPowerStatus
import dev.artin.silicon.core.BatterySettingsLaunch
import dev.artin.silicon.ui.Atmosphere
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.Metric
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.SpaceGrotesk
import dev.artin.silicon.ui.theme.isDarkUi
import kotlin.math.min

private data class BatteryGuidePage(
    val eyebrow: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
)

private val batteryPageSpecs = listOf(
    BatteryGuidePage(
        eyebrow = "Why",
        title = "Keep Silicon awake",
        summary = "Battery savers pause background work. One setting — Power → No restrictions for Silicon — keeps live monitoring, widget updates and thermal alerts reliable. Nothing leaves your phone.",
        icon = SiIcons.Power,
    ),
    BatteryGuidePage(
        eyebrow = "Open power",
        title = "Jump straight there",
        summary = "Silicon picks the battery page for your phone and opens it automatically. You only need to choose No restrictions for Silicon.",
        icon = SiIcons.ExternalLink,
    ),
    BatteryGuidePage(
        eyebrow = "Select",
        title = "Choose No restrictions",
        summary = "Different Android skins use different words for the same choice. Select the least restrictive option for Silicon.",
        icon = SiIcons.ShieldCheck,
    ),
    BatteryGuidePage(
        eyebrow = "Verify",
        title = "Check access",
        summary = "Android reports Silicon's real status below. Return from Settings and this card refreshes automatically.",
        icon = SiIcons.CircleCheck,
    ),
)

/**
 * Complete battery-optimization guide. It reads live Android state, explains the
 * Power → "No restrictions" step for every major OEM skin, and launches the most
 * specific resolvable OEM battery page so the user only has to pick the option.
 */
@Composable
fun BatteryGuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val m = Metric.colors
    val profile = remember(context) { BatteryPowerCenter.profile(context) }
    val recommended = remember(context) { BatteryPowerCenter.recommendedRoute(context) }
    var status by remember(context) { mutableStateOf(BatteryPowerCenter.status(context)) }
    var lastLaunch by remember { mutableStateOf<BatterySettingsLaunch?>(null) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    val current = step.coerceIn(0, batteryPageSpecs.lastIndex)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = BatteryPowerCenter.status(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var wasUnrestricted by remember { mutableStateOf(status.unrestricted == true) }
    LaunchedEffect(status.unrestricted) {
        val now = status.unrestricted == true
        if (now && !wasUnrestricted) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasUnrestricted = now
    }

    val accent by animateColorAsState(
        targetValue = if (status.unrestricted == true) m.success else m.battery,
        animationSpec = tween(460),
        label = "batteryGuideAccent",
    )
    val lastPage = current == batteryPageSpecs.lastIndex

    val openPowerSettings: () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val launch = BatteryPowerCenter.open(context)
        lastLaunch = launch
        step = 2
    }
    val goBack: () -> Unit = {
        if (current > 0) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            step = current - 1
        } else {
            onDismiss()
        }
    }
    val goTo: (Int) -> Unit = { target ->
        val clamped = target.coerceIn(0, batteryPageSpecs.lastIndex)
        if (clamped != current) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            step = clamped
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            Atmosphere {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        BatteryGuideHeader(accent = accent, onClose = onDismiss)
                        BatteryGuideProgress(current = current, accent = accent, onSelect = goTo)
                        Spacer(Modifier.height(Space.xs))
                        key(current) {
                            BatteryHero(
                                step = current,
                                unrestricted = status.unrestricted == true,
                                accent = accent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Space.gutter)
                                    .height(156.dp),
                            )
                        }
                        Spacer(Modifier.height(Space.sm))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            AnimatedContent(
                                targetState = current,
                                transitionSpec = {
                                    val dir = if (targetState > initialState) 1 else -1
                                    (slideInHorizontally(tween(380, easing = FastOutSlowInEasing)) { full ->
                                        (full * 0.12f * dir).toInt()
                                    } + fadeIn(tween(260, delayMillis = 50))) togetherWith
                                        (slideOutHorizontally(tween(240)) { full ->
                                            (-full * 0.09f * dir).toInt()
                                        } + fadeOut(tween(160)))
                                },
                                contentAlignment = Alignment.TopStart,
                                label = "batteryGuideStep",
                                modifier = Modifier.fillMaxSize(),
                            ) { index ->
                                BatteryStepPage(
                                    page = batteryPageSpecs[index],
                                    index = index,
                                    total = batteryPageSpecs.size,
                                    profile = profile,
                                    recommendedLabel = recommended?.label ?: "System battery settings",
                                    status = status,
                                    accent = accent,
                                    lastLaunch = lastLaunch,
                                    onOpenSettings = openPowerSettings,
                                    onRecheck = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        status = BatteryPowerCenter.status(context)
                                    },
                                )
                            }
                        }
                        BatteryGuideBottomBar(
                            step = current,
                            last = lastPage,
                            unrestricted = status.unrestricted == true,
                            accent = accent,
                            onBack = goBack,
                            onNext = { goTo(current + 1) },
                            onDismiss = onDismiss,
                            onOpenSettings = openPowerSettings,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryGuideHeader(accent: Color, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.gutter, end = Space.md, top = Space.sm, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Overline("Battery guide", color = accent)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "No restrictions",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    lineHeight = 28.sp,
                ),
                color = scheme.onSurface,
            )
        }
        IconActionButton(
            icon = SiIcons.X,
            contentDescription = "Close battery guide",
            onClick = onClose,
            tint = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BatteryGuideProgress(current: Int, accent: Color, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.md),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        batteryPageSpecs.forEachIndexed { index, page ->
            val fill by animateFloatAsState(
                targetValue = if (index <= current) 1f else 0f,
                animationSpec = tween(360),
                label = "batteryProgress$index",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .semantics { contentDescription = "Step ${index + 1}: ${page.eyebrow}" }
                    .clickable(role = Role.Tab) { onSelect(index) },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(scheme.outline.copy(alpha = 0.55f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fill.coerceIn(0f, 1f))
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (index == current) accent else accent.copy(alpha = 0.55f)),
                )
            }
        }
    }
}

@Composable
private fun BatteryHero(
    step: Int,
    unrestricted: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val dark = isDarkUi()
    val shape = RoundedCornerShape(24.dp)
    val transition = rememberInfiniteTransition(label = "batteryHero")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "batteryPulse",
    )
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "batteryShimmer",
    )
    val heroTop = if (dark) Color(0xFF101823) else Color(0xFFFFFFFF)
    val heroBottom = if (dark) Color(0xFF080C12) else Color(0xFFF2F4F7)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(heroTop, heroBottom)))
            .border(1.dp, accent.copy(alpha = 0.24f), shape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val base = min(size.width, size.height).toFloat()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (dark) 0.22f else 0.14f),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = base * 0.78f,
                ),
                radius = base * 0.78f,
                center = c,
            )
            // Faint dot lattice echoing the app background.
            val spacing = 21.dp.toPx()
            val dot = accent.copy(alpha = if (dark) 0.07f else 0.055f)
            var dy = spacing / 2f
            while (dy < size.height) {
                var dx = spacing / 2f
                while (dx < size.width) {
                    drawCircle(color = dot, radius = 1.dp.toPx(), center = Offset(dx, dy))
                    dx += spacing
                }
                dy += spacing
            }

            val bodyW = base * 1.04f
            val bodyH = base * 0.48f
            val bodyLeft = c.x - bodyW / 2f - base * 0.03f
            val bodyTop = c.y - bodyH / 2f
            val corner = CornerRadius(bodyH * 0.22f, bodyH * 0.22f)
            val pad = base * 0.045f
            val innerW = bodyW - pad * 2f
            val innerH = bodyH - pad * 2f
            val level = if (unrestricted) 0.88f else 0.38f + 0.12f * pulse
            drawRoundRect(
                color = accent.copy(alpha = 0.14f),
                topLeft = Offset(bodyLeft + pad, bodyTop + pad),
                size = Size(innerW, innerH),
                cornerRadius = CornerRadius(innerH * 0.20f, innerH * 0.20f),
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.68f),
                topLeft = Offset(bodyLeft + pad, bodyTop + pad),
                size = Size(innerW * level, innerH),
                cornerRadius = CornerRadius(innerH * 0.20f, innerH * 0.20f),
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.78f),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = corner,
                style = Stroke(width = 2.dp.toPx()),
            )
            val termW = base * 0.055f
            val termH = bodyH * 0.38f
            drawRoundRect(
                color = accent.copy(alpha = 0.78f),
                topLeft = Offset(bodyLeft + bodyW + base * 0.012f, c.y - termH / 2f),
                size = Size(termW, termH),
                cornerRadius = CornerRadius(termW * 0.5f, termW * 0.5f),
            )
            val headX = bodyLeft - base * 0.25f + (bodyW + base * 0.5f) * shimmer
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = if (dark) 0.22f else 0.45f), Color.Transparent),
                    startX = headX - base * 0.18f,
                    endX = headX + base * 0.18f,
                ),
                start = Offset(headX, bodyTop - base * 0.08f),
                end = Offset(headX, bodyTop + bodyH + base * 0.08f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )

            if (unrestricted) {
                val cx = bodyLeft + bodyW * 0.5f
                val cy = c.y
                val r = base * 0.15f
                drawCircle(color = heroTop.copy(alpha = 0.92f), radius = r, center = Offset(cx, cy))
                drawCircle(color = accent, radius = r, center = Offset(cx, cy), style = Stroke(width = 2.dp.toPx()))
                val check = Path().apply {
                    moveTo(cx - r * 0.42f, cy + r * 0.02f)
                    lineTo(cx - r * 0.10f, cy + r * 0.34f)
                    lineTo(cx + r * 0.48f, cy - r * 0.32f)
                }
                drawPath(
                    path = check,
                    color = accent,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            } else {
                // Orbit pulse reinforces the "background work is paused" idea.
                val ringR = base * (0.10f + 0.04f * pulse)
                drawCircle(
                    color = accent.copy(alpha = 0.28f * (1f - pulse * 0.5f)),
                    radius = ringR,
                    center = Offset(bodyLeft - base * 0.12f, bodyTop + bodyH * 0.28f),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
                drawCircle(
                    color = accent.copy(alpha = 0.75f),
                    radius = 2.4.dp.toPx(),
                    center = Offset(bodyLeft - base * 0.12f, bodyTop + bodyH * 0.28f),
                )
            }
            // Step pips at the bottom centre.
            val pipY = size.height - 14.dp.toPx()
            val pipGap = 9.dp.toPx()
            val startX = c.x - pipGap * (batteryPageSpecs.size - 1) / 2f
            for (i in batteryPageSpecs.indices) {
                drawCircle(
                    color = if (i == step) accent else accent.copy(alpha = 0.28f),
                    radius = if (i == step) 3.2.dp.toPx() else 2.dp.toPx(),
                    center = Offset(startX + i * pipGap, pipY),
                )
            }
        }
    }
}

@Composable
private fun BatteryStepPage(
    page: BatteryGuidePage,
    index: Int,
    total: Int,
    profile: BatteryGuideProfile,
    recommendedLabel: String,
    status: BatteryPowerStatus,
    accent: Color,
    lastLaunch: BatterySettingsLaunch?,
    onOpenSettings: () -> Unit,
    onRecheck: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter)
            .padding(top = Space.sm, bottom = Space.md),
    ) {
        Overline("Step ${index + 1} of $total · ${profile.oem.label}", color = accent)
        Spacer(Modifier.height(4.dp))
        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                lineHeight = 28.sp,
            ),
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = page.summary,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.md))

        when (index) {
            0 -> {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    GuideBullet(
                        icon = SiIcons.Activity,
                        tint = m.gpu,
                        title = "Background monitoring",
                        detail = "Live CPU, GPU, memory and thermal sampling continues when you leave Silicon.",
                    )
                    GuideBullet(
                        icon = SiIcons.Bell,
                        tint = m.battery,
                        title = "Widgets and alerts",
                        detail = "Home-screen widget updates and temperature warnings are not frozen by Doze.",
                    )
                    GuideBullet(
                        icon = SiIcons.ShieldCheck,
                        tint = m.success,
                        title = "Still private",
                        detail = "This changes Android's power policy for Silicon only. No internet permission is requested.",
                    )
                }
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = "Your phone uses ${profile.title}. The next step opens the right power page automatically.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                    color = scheme.onSurfaceVariant,
                )
            }
            1 -> {
                RouteCard(profile = profile, recommendedLabel = recommendedLabel, accent = accent)
                lastLaunch?.takeIf { !it.launched }?.let { launch ->
                    Spacer(Modifier.height(Space.sm))
                    Text(
                        text = launch.message,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                        color = m.warning,
                    )
                }
                Spacer(Modifier.height(Space.md))
                ActionButton(
                    text = "Open power settings",
                    icon = SiIcons.ExternalLink,
                    tone = ButtonTone.PRIMARY,
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = "Silicon tries the OEM power page first, then falls back to the standard Android battery screen.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                    color = scheme.onSurfaceVariant,
                )
            }
            2 -> {
                OptionCard(status = status, accent = accent)
                Spacer(Modifier.height(Space.md))
                RouteCard(profile = profile, recommendedLabel = recommendedLabel, accent = accent)
                lastLaunch?.let { launch ->
                    Spacer(Modifier.height(Space.sm))
                    Text(
                        text = if (launch.launched) {
                            "Opened ${launch.route?.label ?: "power settings"}. Choose No restrictions for Silicon, then come back."
                        } else {
                            launch.message
                        },
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                        color = if (launch.launched) m.success else m.warning,
                    )
                }
                Spacer(Modifier.height(Space.md))
                ActionButton(
                    text = "Open power settings",
                    icon = SiIcons.ExternalLink,
                    tone = ButtonTone.PRIMARY,
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            else -> {
                BatteryStatusCard(status = status, accent = accent)
                Spacer(Modifier.height(Space.md))
                if (status.unrestricted == true) {
                    TileBox(modifier = Modifier.fillMaxWidth(), tint = m.success) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = SiIcons.CircleCheck,
                                contentDescription = null,
                                tint = m.success,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(Space.sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Silicon is unrestricted",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = "Background monitoring, widget refreshes and thermal alerts can run normally.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "If Android still reports restrictions, open the power settings again and choose No restrictions. On Xiaomi/HyperOS also allow Autostart; on Samsung check Never sleeping apps.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        ActionButton(
                            text = "Recheck status",
                            icon = SiIcons.RefreshCw,
                            tone = ButtonTone.TONAL,
                            onClick = onRecheck,
                            modifier = Modifier.weight(1f),
                        )
                        ActionButton(
                            text = "Open settings",
                            icon = SiIcons.ExternalLink,
                            tone = ButtonTone.PRIMARY,
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(Space.md))
                Text(
                    text = "Status is read from Android's battery-optimization and background-restriction APIs on this device. Some OEM skins keep an extra autostart switch that Android does not expose here.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun GuideBullet(
    icon: ImageVector,
    tint: Color,
    title: String,
    detail: String,
) {
    val scheme = MaterialTheme.colorScheme
    TileBox(modifier = Modifier.fillMaxWidth(), tint = tint) {
        Row(verticalAlignment = Alignment.Top) {
            IconBadge(icon = icon, tint = tint, size = 34.dp, iconSize = 17.dp)
            Spacer(Modifier.width(Space.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RouteCard(
    profile: BatteryGuideProfile,
    recommendedLabel: String,
    accent: Color,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.34f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .padding(Space.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = SiIcons.Power,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Overline("Automatic route", color = accent)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = profile.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Will open: $recommendedLabel",
            style = DataText.tiny,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.sm))
        profile.steps.forEachIndexed { i, line ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = (i + 1).toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = accent,
                    )
                }
                Spacer(Modifier.width(Space.sm))
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Power section → Silicon → No restrictions is the goal on every phone. If your OEM screen differs, look for Battery or Power.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OptionCard(status: BatteryPowerStatus, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.34f))
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .padding(Space.md),
    ) {
        Overline("Target option")
        Spacer(Modifier.height(Space.sm))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(m.success.copy(alpha = 0.12f))
                .border(1.dp, m.success.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(horizontal = Space.md, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(icon = SiIcons.CircleCheck, tint = m.success, size = 34.dp, iconSize = 18.dp, circle = true)
            Spacer(Modifier.width(Space.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "No restrictions",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                )
                Text(
                    text = "Also called Unrestricted · Don't optimize · Allow background activity",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(Space.sm))
        Text(
            text = if (status.unrestricted == true) {
                "Android already reports ${
                    status.title
                } for Silicon. Nothing else is required here."
            } else {
                "If the screen asks about battery optimization, battery saver or background usage, pick the option above — not Optimized, Restricted or Put to sleep."
            },
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BatteryStatusCard(status: BatteryPowerStatus, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val tint = when (status.unrestricted) {
        true -> m.success
        false -> m.warning
        null -> scheme.onSurfaceVariant
    }
    TileBox(modifier = Modifier.fillMaxWidth(), tint = tint) {
        Row(verticalAlignment = Alignment.Top) {
            IconBadge(
                icon = when (status.unrestricted) {
                    true -> SiIcons.CircleCheck
                    false -> SiIcons.TriangleAlert
                    null -> SiIcons.Info
                },
                tint = tint,
                size = 36.dp,
                iconSize = 18.dp,
            )
            Spacer(Modifier.width(Space.md))
            Column(modifier = Modifier.weight(1f)) {
                Overline("Live Android status", color = accent)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = status.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (status.unrestricted == true) tint else scheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = status.detail,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                    color = scheme.onSurfaceVariant,
                )
                status.ignoringOptimizations?.let { ignoring ->
                    Spacer(Modifier.height(6.dp))
                    val background = status.backgroundRestricted?.let {
                        " · Background: ${if (it) "Restricted" else "Allowed"}"
                    }.orEmpty()
                    Text(
                        text = "Battery optimization: ${if (ignoring) "Unrestricted" else "Optimized"}$background",
                        style = DataText.tiny,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryGuideBottomBar(
    step: Int,
    last: Boolean,
    unrestricted: Boolean,
    accent: Color,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.gutter, vertical = Space.md),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (step > 0) {
            ActionButton(
                text = "Back",
                onClick = onBack,
                tone = ButtonTone.GHOST,
                modifier = Modifier.weight(1f),
            )
        }
        when {
            step == 0 -> ActionButton(
                text = "Continue",
                onClick = onNext,
                tone = ButtonTone.PRIMARY,
                modifier = Modifier.weight(1.4f),
            )
            step == 1 -> ActionButton(
                text = "Open power settings",
                icon = SiIcons.ExternalLink,
                onClick = onOpenSettings,
                tone = ButtonTone.PRIMARY,
                modifier = Modifier.weight(1.5f),
            )
            step == 2 -> ActionButton(
                text = "Verify status",
                icon = SiIcons.CircleCheck,
                onClick = onNext,
                tone = ButtonTone.PRIMARY,
                modifier = Modifier.weight(1.4f),
            )
            last && unrestricted -> ActionButton(
                text = "Done",
                icon = SiIcons.CircleCheck,
                onClick = onDismiss,
                tone = ButtonTone.PRIMARY,
                modifier = Modifier.weight(1.4f),
            )
            else -> ActionButton(
                text = "Open power settings",
                icon = SiIcons.ExternalLink,
                onClick = onOpenSettings,
                tone = ButtonTone.PRIMARY,
                modifier = Modifier.weight(1.5f),
            )
        }
    }
}
