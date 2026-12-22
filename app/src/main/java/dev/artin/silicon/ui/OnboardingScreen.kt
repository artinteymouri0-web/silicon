package dev.artin.silicon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.artin.silicon.ui.components.IconBadge
import dev.artin.silicon.ui.components.Overline
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.Copper
import dev.artin.silicon.ui.theme.CopperBright
import dev.artin.silicon.ui.theme.CopperDeep
import dev.artin.silicon.ui.theme.Ion
import dev.artin.silicon.ui.theme.Metric
import dev.artin.silicon.ui.theme.MetricPalette
import dev.artin.silicon.ui.theme.Space
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** How long each section stays on screen before the tour advances on its own. */
private const val TOUR_STEP_MS = 5800
private const val TOUR_SLIDE_MS = 700
private const val TOUR_ENTER_MS = 1300
private val TourEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val CtaInk = Color(0xFF2A1108)

private enum class TourMotif { PULSE, PROCESS, CIRCUIT, SHIELD }

private data class TourSatellite(val icon: ImageVector, val color: Color)

private data class TourFeature(val icon: ImageVector, val text: String, val color: Color)

private data class TourPage(
    val id: String,
    val number: String,
    val eyebrow: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color,
    val motif: TourMotif,
    val satellites: List<TourSatellite>,
    val features: List<TourFeature>,
)

@Composable
private fun rememberTourPages(): List<TourPage> {
    val m = Metric.colors
    return remember(m) { buildTourPages(m) }
}

private fun buildTourPages(m: MetricPalette): List<TourPage> = listOf(
    TourPage(
        id = "live",
        number = "01",
        eyebrow = "Live telemetry",
        title = "See your device breathe.",
        description = "A real-time pulse of your phone — CPU load and per-core clocks, " +
            "memory, thermals, battery, and network throughput that moves four times a second.",
        icon = SiIcons.Activity,
        accent = m.cpu,
        motif = TourMotif.PULSE,
        satellites = listOf(
            TourSatellite(SiIcons.Gauge, m.cpu),
            TourSatellite(SiIcons.MemoryStick, m.ram),
            TourSatellite(SiIcons.Thermometer, m.thermal),
            TourSatellite(SiIcons.Wifi, m.netDown),
        ),
        features = listOf(
            TourFeature(SiIcons.Activity, "CPU, memory, battery and thermals at 1 Hz", m.cpu),
            TourFeature(SiIcons.Wifi, "Download and upload graphs at 4 Hz", m.netDown),
            TourFeature(SiIcons.Gauge, "Per-core clocks and utilisation", m.thermal),
        ),
    ),
    TourPage(
        id = "processes",
        number = "02",
        eyebrow = "Process control",
        title = "Every process, in your control.",
        description = "Inspect what is running with app icons, memory, CPU and PID. " +
            "Search, sort and stop misbehaving apps — grant Shizuku or root to see every " +
            "process and take full control.",
        icon = SiIcons.Layers,
        accent = m.gpu,
        motif = TourMotif.PROCESS,
        satellites = listOf(
            TourSatellite(SiIcons.Search, m.gpu),
            TourSatellite(SiIcons.ListFilter, m.ram),
            TourSatellite(SiIcons.OctagonX, m.danger),
            TourSatellite(SiIcons.Terminal, m.storage),
        ),
        features = listOf(
            TourFeature(SiIcons.Search, "Search, filter and sort every process", m.gpu),
            TourFeature(SiIcons.OctagonX, "Stop apps that are draining battery", m.danger),
            TourFeature(SiIcons.Terminal, "Shizuku unlocks full system visibility", m.storage),
        ),
    ),
    TourPage(
        id = "hardware",
        number = "03",
        eyebrow = "Hardware inspector",
        title = "The silicon, decoded.",
        description = "Meet the chip inside your phone. A 3D die view plus exact details " +
            "for the SoC, CPU clusters, GPU, memory, storage, display, battery and software.",
        icon = SiIcons.Cpu,
        accent = m.ram,
        motif = TourMotif.CIRCUIT,
        satellites = listOf(
            TourSatellite(SiIcons.Zap, m.cpu),
            TourSatellite(SiIcons.MemoryStick, m.ram),
            TourSatellite(SiIcons.HardDrive, m.storage),
            TourSatellite(SiIcons.Layers2, m.thermal),
        ),
        features = listOf(
            TourFeature(SiIcons.Cpu, "3D chip and SoC identification", m.cpu),
            TourFeature(SiIcons.HardDrive, "Memory, storage and display specs", m.storage),
            TourFeature(SiIcons.Terminal, "Android, kernel and build details", m.thermal),
        ),
    ),
    TourPage(
        id = "privacy",
        number = "04",
        eyebrow = "Private by design",
        title = "Yours alone. Always local.",
        description = "Silicon has no internet permission, no accounts and no analytics. " +
            "Everything is read on this device. Root and Shizuku are optional and only " +
            "used for deeper process control.",
        icon = SiIcons.ShieldCheck,
        accent = m.success,
        motif = TourMotif.SHIELD,
        satellites = listOf(
            TourSatellite(SiIcons.Lock, m.success),
            TourSatellite(SiIcons.WifiOff, m.gpu),
            TourSatellite(SiIcons.Shield, m.ram),
            TourSatellite(SiIcons.Sparkles, m.cpu),
        ),
        features = listOf(
            TourFeature(SiIcons.WifiOff, "No internet permission at all", m.gpu),
            TourFeature(SiIcons.Lock, "No accounts, telemetry or cloud", m.success),
            TourFeature(SiIcons.ShieldCheck, "Root and Shizuku are optional", m.ram),
        ),
    ),
)

/**
 * First-launch tour. It plays automatically, one section at a time, with a slowly
 * orbiting hero illustration, live signal motifs and an animated accent that follows
 * the active page. Swiping, tapping Continue / a progress segment, or Skip all work
 * at any time; the countdown only runs while the activity is resumed and is paused
 * whenever a finger touches the pager.
 */
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = rememberTourPages()
    val scheme = MaterialTheme.colorScheme
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val current = pagerState.currentPage.coerceIn(0, pages.lastIndex)
    val accent by animateColorAsState(
        targetValue = pages[current].accent,
        animationSpec = tween(560),
        label = "tourAccent",
    )
    val dark = isSystemInDarkTheme()

    // Drifting aurora glows behind the tour, tinted by the active section.
    val aurora = rememberInfiniteTransition(label = "aurora")
    val driftA = aurora.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(17000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "driftA",
    )
    val driftB = aurora.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(23000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "driftB",
    )

    // The countdown pauses while the app is not in the foreground.
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // One shared segment fill: drives the progress bar and the auto-advance clock.
    val progress = remember { Animatable(0f) }
    LaunchedEffect(current, resumed) {
        if (!resumed) return@LaunchedEffect
        while (true) {
            // Never start counting while a swipe or a programmatic slide is moving.
            snapshotFlow { pagerState.isScrollInProgress }.filter { !it }.first()
            if (pagerState.currentPage != current) return@LaunchedEffect

            progress.snapTo(0f)
            val countdown = launch {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(TOUR_STEP_MS, easing = LinearEasing),
                )
            }
            val interrupt = launch {
                // A finger on the pager pauses the tour and resets this segment.
                snapshotFlow { pagerState.isScrollInProgress }.filter { it }.first()
                progress.snapTo(0f)
                countdown.cancel()
            }
            countdown.join()
            interrupt.cancel()
            if (progress.value < 0.999f) continue

            if (current >= pages.lastIndex) return@LaunchedEffect
            pagerState.animateScrollToPage(
                page = current + 1,
                animationSpec = tween(TOUR_SLIDE_MS, easing = TourEasing),
            )
            // If a gesture stopped the slide before the page settled, loop and retry.
            if (pagerState.currentPage != current) return@LaunchedEffect
        }
    }

    val goTo: (Int) -> Unit = { raw ->
        val target = raw.coerceIn(0, pages.lastIndex)
        if (target != pagerState.currentPage) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
                pagerState.animateScrollToPage(
                    page = target,
                    animationSpec = tween(TOUR_SLIDE_MS, easing = TourEasing),
                )
            }
        }
    }

    BackHandler {
        val page = pagerState.currentPage
        if (page > 0) goTo(page - 1) else onFinish()
    }

    // Gentle staggered entrance when the tour first appears.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(TOUR_ENTER_MS, easing = TourEasing))
    }

    val isLast = current >= pages.lastIndex
    val finishWithHaptic: () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onFinish()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Atmosphere {
            // Drifting aurora + accent wash that crossfades with the active section.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val a = driftA.value
                val b = driftB.value
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (dark) 0.20f else 0.13f),
                            accent.copy(alpha = 0.05f),
                            Color.Transparent,
                        ),
                        center = Offset(
                            size.width * (0.5f + 0.10f * (a - 0.5f)),
                            size.height * (0.31f + 0.06f * (b - 0.5f)),
                        ),
                        radius = size.width * 0.95f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Ion.copy(alpha = if (dark) 0.09f else 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(
                            size.width * (0.08f + 0.14f * b),
                            size.height * (0.64f + 0.10f * a),
                        ),
                        radius = size.width * 0.80f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (dark) 0.10f else 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(
                            size.width * (0.94f - 0.12f * a),
                            size.height * (0.84f - 0.08f * b),
                        ),
                        radius = size.width * 0.74f,
                    ),
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                TourTopBar(
                    canSkip = !isLast,
                    onSkip = finishWithHaptic,
                    modifier = Modifier.graphicsLayer {
                        val p = entrancePhase(entrance.value, 0f, 0.5f)
                        alpha = p
                        translationY = (1f - p) * -16.dp.toPx()
                    },
                )

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .graphicsLayer {
                            val p = entrancePhase(entrance.value, 0.1f, 0.9f)
                            alpha = p
                            val scale = 0.955f + 0.045f * p
                            scaleX = scale
                            scaleY = scale
                            translationY = (1f - p) * 22.dp.toPx()
                        },
                ) { index ->
                    TourPageView(
                        page = pages[index],
                        index = index,
                        pagerState = pagerState,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = Space.xxl, vertical = Space.md)
                        .graphicsLayer {
                            val p = entrancePhase(entrance.value, 0.32f, 1f)
                            alpha = p
                            translationY = (1f - p) * 28.dp.toPx()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TourProgress(
                        count = pages.size,
                        current = current,
                        progress = progress,
                        accent = accent,
                        onSelect = goTo,
                    )
                    Spacer(Modifier.height(Space.md))
                    TourCtaButton(
                        isLast = isLast,
                        accent = accent,
                        onClick = {
                            if (isLast) finishWithHaptic() else goTo(pagerState.currentPage + 1)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.sm))
                    TourHint(isLast = isLast)
                }
            }
        }
    }
}

@Composable
private fun TourHint(isLast: Boolean) {
    AnimatedContent(
        targetState = isLast,
        transitionSpec = {
            fadeIn(tween(280)) togetherWith fadeOut(tween(180))
        },
        contentAlignment = Alignment.Center,
        label = "tourHint",
    ) { last ->
        Text(
            text = if (last) {
                "Replay this tour anytime from Hardware"
            } else {
                "Plays on its own · Swipe or tap Continue"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
            modifier = Modifier.heightIn(min = 18.dp),
        )
    }
}

@Composable
private fun TourTopBar(
    canSkip: Boolean,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val skipInteraction = remember { MutableInteractionSource() }
    val skipPressed by skipInteraction.collectIsPressedAsState()
    val skipScale by animateFloatAsState(
        targetValue = if (skipPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f),
        label = "skipPress",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = Space.lg, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(11.dp),
                        ambientColor = Copper.copy(alpha = 0.5f),
                        spotColor = Copper.copy(alpha = 0.6f),
                    )
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(CopperBright, Copper, CopperDeep)))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SiIcons.Cpu,
                    contentDescription = null,
                    tint = CtaInk,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(Space.sm))
            Column {
                Text(
                    text = "SILICON",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 2.4.sp,
                    ),
                    color = scheme.onSurface,
                )
                Overline("System monitor", color = scheme.onSurfaceVariant.copy(alpha = 0.82f))
            }
        }
        AnimatedVisibility(
            visible = canSkip,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180)),
        ) {
            val shape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = skipScale
                        scaleY = skipScale
                    }
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .border(1.dp, scheme.outline.copy(alpha = 0.55f), shape)
                    .clickable(
                        interactionSource = skipInteraction,
                        indication = null,
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkip()
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(5.dp))
                Icon(
                    imageVector = SiIcons.X,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun TourProgress(
    count: Int,
    current: Int,
    progress: Animatable<Float, AnimationVector1D>,
    accent: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val active = index == current
            val segmentHeight by animateDpAsState(
                targetValue = if (active) 6.dp else 3.5.dp,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
                label = "segmentHeight",
            )
            val interaction = remember(index) { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                    ) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(segmentHeight),
                ) {
                    val radius = size.height / 2f
                    drawRoundRect(
                        color = scheme.onSurface.copy(alpha = if (index <= current) 0.13f else 0.085f),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                    // Reading progress.value here invalidates only this draw call.
                    val fill = when {
                        index < current -> 1f
                        index == current -> progress.value.coerceIn(0f, 1f)
                        else -> 0f
                    }
                    if (fill > 0f) {
                        val w = (size.width * fill).coerceIn(size.height, size.width)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.72f),
                                    accent,
                                    CopperBright.copy(alpha = 0.95f),
                                ),
                                startX = 0f,
                                endX = size.width.coerceAtLeast(1f),
                            ),
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                        if (index == current) {
                            // Glowing leading edge on the active segment.
                            val headX = w.coerceAtMost(size.width)
                            drawCircle(
                                color = accent.copy(alpha = 0.32f),
                                radius = size.height * 1.35f,
                                center = Offset(headX, size.height / 2f),
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.92f),
                                radius = size.height * 0.32f,
                                center = Offset(headX, size.height / 2f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TourCtaButton(
    isLast: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f),
        label = "ctaPress",
    )
    val nudge by animateDpAsState(
        targetValue = if (pressed) 4.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 650f),
        label = "ctaNudge",
    )
    val glowTransition = rememberInfiniteTransition(label = "ctaGlow")
    val glow by glowTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ctaGlowPulse",
    )
    val elevation by animateDpAsState(
        targetValue = if (isLast) 18.dp else 11.dp,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "ctaElevation",
    )
    val shape = RoundedCornerShape(50)

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        },
        contentAlignment = Alignment.Center,
    ) {
        // Soft accent halo, breathing gently and blooming on the final page.
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    val s = if (isLast) 1.06f else 1.035f
                    scaleX = s
                    scaleY = s * 1.14f
                    alpha = (if (isLast) 0.42f else 0.20f) + 0.24f * glow
                }
                .clip(shape)
                .background(accent.copy(alpha = 0.42f)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = accent.copy(alpha = 0.55f),
                    spotColor = accent.copy(alpha = 0.65f),
                )
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(CopperBright, Copper, CopperDeep)))
                .border(1.dp, Color.White.copy(alpha = 0.26f), shape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = Space.xl),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            AnimatedContent(
                targetState = isLast,
                transitionSpec = {
                    (fadeIn(tween(260)) + slideInVertically(tween(340, easing = TourEasing)) { it / 2 }) togetherWith
                        (fadeOut(tween(180)) + slideOutVertically(tween(240)) { -it / 2 })
                },
                contentAlignment = Alignment.Center,
                label = "ctaLabel",
            ) { last ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (last) {
                        Icon(
                            imageVector = SiIcons.Sparkles,
                            contentDescription = null,
                            tint = CtaInk,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (last) "Get started" else "Continue",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            letterSpacing = 0.3.sp,
                        ),
                        color = CtaInk,
                    )
                    if (!last) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = SiIcons.ArrowRight,
                            contentDescription = null,
                            tint = CtaInk,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { translationX = nudge.toPx() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TourPageView(
    page: TourPage,
    index: Int,
    pagerState: PagerState,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = page.accent

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        val heroHeight = (viewportHeight * 0.44f).coerceIn(220.dp, 250.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(horizontal = Space.xxl, vertical = Space.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SectionHero(
                page = page,
                index = index,
                pagerState = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight),
            )
            Spacer(Modifier.height(Space.xs))
            // Each block slides at its own rate while pages move, for a layered parallax.
            Row(
                modifier = Modifier.graphicsLayer {
                    val o = pageOffset(pagerState, index)
                    translationY = o * 12.dp.toPx()
                    alpha = (1f - abs(o) * 0.7f).coerceIn(0f, 1f)
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Spacer(Modifier.width(Space.sm))
                Overline(page.eyebrow, color = accent)
            }
            Spacer(Modifier.height(Space.sm))
            Text(
                text = page.title,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 30.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val o = pageOffset(pagerState, index)
                    translationY = o * 20.dp.toPx()
                    val s = 1f - abs(o) * 0.035f
                    scaleX = s
                    scaleY = s
                    alpha = (1f - abs(o) * 0.65f).coerceIn(0f, 1f)
                },
            )
            Spacer(Modifier.height(Space.md))
            Text(
                text = page.description,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = Space.xs)
                    .graphicsLayer {
                        val o = pageOffset(pagerState, index)
                        translationY = o * 30.dp.toPx()
                        alpha = (1f - abs(o) * 0.6f).coerceIn(0f, 1f)
                    },
            )
            Spacer(Modifier.height(Space.lg))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.xs)
                    .graphicsLayer {
                        val o = pageOffset(pagerState, index)
                        translationY = o * 42.dp.toPx()
                        alpha = (1f - abs(o) * 0.5f).coerceIn(0f, 1f)
                    },
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                page.features.forEach { feature ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            icon = feature.icon,
                            tint = feature.color,
                            size = 32.dp,
                            iconSize = 16.dp,
                        )
                        Spacer(Modifier.width(Space.md))
                        Text(
                            text = feature.text,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = scheme.onSurface.copy(alpha = 0.92f),
                        )
                    }
                }
            }
        }
    }
}

/** 0 when [index] is the settled page, near ±1 when it is a full page away. */
private fun pageOffset(pagerState: PagerState, index: Int): Float =
    (pagerState.currentPage - index) + pagerState.currentPageOffsetFraction

private fun entrancePhase(value: Float, start: Float, end: Float): Float =
    FastOutSlowInEasing.transform(((value - start) / (end - start)).coerceIn(0f, 1f))

@Composable
private fun SectionHero(
    page: TourPage,
    index: Int,
    pagerState: PagerState,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val scheme = MaterialTheme.colorScheme
    val accent = page.accent
    val transition = rememberInfiniteTransition(label = "hero-${page.id}")
    val spin = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(48000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit",
    )
    val spinSlow = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(76000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbitSlow",
    )
    val pulse = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse",
    )
    val halo = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "halo",
    )
    val sweep = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep",
    )
    val floaty = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "floaty",
    )

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val heroMin = min(maxWidth.value, maxHeight.value)
        val orbitRadius = (heroMin * 0.355f).coerceIn(82f, 104f)

        // Oversized ghost numeral behind the illustration.
        Text(
            text = page.number,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 106.sp,
                lineHeight = 106.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-4).sp,
            ),
            color = accent.copy(alpha = if (dark) 0.09f else 0.08f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 2.dp, end = 4.dp)
                .graphicsLayer {
                    val o = pageOffset(pagerState, index)
                    translationX = -o * 48.dp.toPx()
                    alpha = (1f - abs(o) * 0.6f).coerceIn(0f, 1f)
                },
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val o = abs(pageOffset(pagerState, index))
                    alpha = (1f - o * 0.5f).coerceIn(0f, 1f)
                    val s = 1f - o * 0.08f
                    scaleX = s
                    scaleY = s
                },
        ) {
            val c = center
            val base = size.minDimension
            val orbitPx = orbitRadius.dp.toPx()

            // Soft accent glow behind the whole cluster.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = (if (dark) 0.30f else 0.19f) + 0.05f * halo.value),
                        accent.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = base * 0.5f,
                ),
                radius = base * 0.5f,
                center = c,
            )

            // Section-specific signal motif, tucked behind the rings and orbit.
            when (page.motif) {
                TourMotif.PULSE -> drawPulseMotif(c, base, accent, sweep.value)
                TourMotif.PROCESS -> drawProcessMotif(c, orbitPx, accent, spinSlow.value)
                TourMotif.CIRCUIT -> drawCircuitMotif(c, base, accent, sweep.value, halo.value)
                TourMotif.SHIELD -> drawShieldMotif(c, orbitPx, accent, spin.value, spinSlow.value)
            }

            // Thin concentric rings.
            for (i in 0..2) {
                drawCircle(
                    color = accent.copy(alpha = 0.12f - i * 0.03f),
                    radius = base * (0.29f + i * 0.085f),
                    center = c,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            // Dashed orbit path the satellite badges travel along.
            drawCircle(
                color = accent.copy(alpha = 0.25f),
                radius = orbitPx,
                center = c,
                style = Stroke(
                    width = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        intervals = floatArrayOf(2.dp.toPx(), 7.dp.toPx()),
                        phase = spin.value * 0.35f,
                    ),
                ),
            )

            // Compass-like tick marks around the perimeter.
            val tickR = base * 0.452f
            val tickRotation = spin.value * 0.16f
            for (k in 0 until 48) {
                val a = Math.toRadians((k * 7.5f + tickRotation).toDouble())
                val major = k % 4 == 0
                val inner = tickR - (if (major) 6.dp.toPx() else 3.dp.toPx())
                val ca = cos(a).toFloat()
                val sa = sin(a).toFloat()
                drawLine(
                    color = accent.copy(alpha = if (major) 0.36f else 0.16f),
                    start = Offset(c.x + ca * inner, c.y + sa * inner),
                    end = Offset(c.x + ca * tickR, c.y + sa * tickR),
                    strokeWidth = if (major) 1.3.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Two out-of-phase pulse rings radiating from the tile.
            val p1 = pulse.value
            drawCircle(
                color = accent.copy(alpha = 0.28f * (1f - p1)),
                radius = orbitPx + 6.dp.toPx() + p1 * 26.dp.toPx(),
                center = c,
                style = Stroke(width = 1.6.dp.toPx()),
            )
            val p2 = (p1 + 0.5f) % 1f
            drawCircle(
                color = accent.copy(alpha = 0.2f * (1f - p2)),
                radius = orbitPx + 6.dp.toPx() + p2 * 26.dp.toPx(),
                center = c,
                style = Stroke(width = 1.2.dp.toPx()),
            )

            // Sparse twinkling specks for depth.
            val specks = floatArrayOf(
                -0.88f, -0.30f, 0.30f, 0.10f, -0.64f, 0.40f, 0.66f, -0.14f, 0.10f, -0.80f,
                -0.34f, -0.70f, 0.84f, 0.30f, -0.76f, -0.02f,
            )
            for (i in 0 until specks.size / 2) {
                val twinkle = 0.3f + 0.7f *
                    ((sin(((spin.value * 2.2f + i * 73f) * 0.01745f).toDouble()).toFloat() + 1f) * 0.5f)
                val sx = c.x + specks[i * 2] * base * 0.5f
                val sy = c.y + specks[(i * 2) + 1] * base * 0.5f
                drawCircle(
                    color = accent.copy(alpha = 0.34f * twinkle),
                    radius = (1.0f + (i % 3) * 0.55f).dp.toPx(),
                    center = Offset(sx, sy),
                )
            }

            // Fading motion trails behind each orbiting badge.
            page.satellites.forEachIndexed { i, sat ->
                val baseAngle = 225f + i * 90f + spin.value
                for (k in 1..2) {
                    val a = Math.toRadians((baseAngle - k * 8f).toDouble())
                    drawCircle(
                        color = sat.color.copy(alpha = if (k == 1) 0.32f else 0.14f),
                        radius = (if (k == 1) 2.2f else 1.4f).dp.toPx(),
                        center = Offset(
                            c.x + cos(a).toFloat() * orbitPx,
                            c.y + sin(a).toFloat() * orbitPx,
                        ),
                    )
                }
            }
        }

        // Hero glass tile with the section's primary icon.
        Box(
            modifier = Modifier
                .size(116.dp)
                .graphicsLayer {
                    val o = abs(pageOffset(pagerState, index))
                    val bob = (floaty.value - 0.5f) * 7.dp.toPx()
                    translationY = bob + o * 14.dp.toPx()
                    val scale = (1f - o * 0.10f) * (1f + 0.014f * halo.value)
                    scaleX = scale
                    scaleY = scale
                    rotationX = (floaty.value - 0.5f) * 9f
                    rotationY = (halo.value - 0.5f) * 11f
                    cameraDistance = 18f * density
                    alpha = (1f - o * 0.6f).coerceIn(0f, 1f)
                }
                .shadow(
                    elevation = 26.dp,
                    shape = RoundedCornerShape(36.dp),
                    ambientColor = accent.copy(alpha = 0.5f),
                    spotColor = accent.copy(alpha = 0.68f),
                )
                .clip(RoundedCornerShape(36.dp))
                .background(
                    Brush.linearGradient(
                        colors = if (dark) {
                            listOf(
                                accent.copy(alpha = 0.36f),
                                accent.copy(alpha = 0.13f),
                                scheme.surfaceContainerHigh.copy(alpha = 0.98f),
                            )
                        } else {
                            listOf(
                                Color.White,
                                accent.copy(alpha = 0.15f),
                                Color.White,
                            )
                        },
                    ),
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (dark) 0.42f else 0.95f),
                            accent.copy(alpha = 0.85f),
                            accent.copy(alpha = 0.22f),
                        ),
                    ),
                    shape = RoundedCornerShape(36.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            // Sliding specular glint across the glass.
            Canvas(modifier = Modifier.matchParentSize()) {
                val band = 34.dp.toPx()
                val x = -band * 2.5f + (size.width + band * 5f) * sweep.value
                val path = Path().apply {
                    moveTo(x + band * 1.4f, -2f)
                    lineTo(x + band * 2.6f, -2f)
                    lineTo(x, size.height + 2f)
                    lineTo(x - band * 1.2f, size.height + 2f)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (dark) 0.20f else 0.55f),
                            Color.Transparent,
                        ),
                        start = Offset(x + band * 1.4f, 0f),
                        end = Offset(x - band * 0.6f, size.height),
                    ),
                )
            }
            // Inner hairline frame.
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .border(1.dp, accent.copy(alpha = 0.16f), RoundedCornerShape(30.dp)),
            )
            // Soft aura right behind the glyph.
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.20f), Color.Transparent),
                        ),
                        shape = CircleShape,
                    ),
            )
            // Soft top sheen for a glassy finish.
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 9.dp)
                    .fillMaxWidth(0.62f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (dark) 0.14f else 0.62f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            Icon(
                imageVector = page.icon,
                contentDescription = page.title,
                tint = accent,
                modifier = Modifier
                    .size(54.dp)
                    .graphicsLayer {
                        val s = 1f + 0.045f * halo.value
                        scaleX = s
                        scaleY = s
                        rotationZ = (halo.value - 0.5f) * 4f
                    },
            )
        }

        // Satellite icon badges on the slow orbit.
        page.satellites.forEachIndexed { i, sat ->
            val baseAngle = 225f + i * 90f
            Box(
                modifier = Modifier.graphicsLayer {
                    val o = abs(pageOffset(pagerState, index))
                    val deg = baseAngle + spin.value
                    val rad = Math.toRadians(deg.toDouble())
                    val r = orbitRadius.dp.toPx()
                    val depth = 0.9f + 0.1f *
                        ((sin(rad + (spin.value * 0.01745f).toDouble()).toFloat() + 1f) * 0.5f)
                    translationX = cos(rad).toFloat() * r
                    translationY = sin(rad).toFloat() * r +
                        (halo.value - 0.5f) * 4.dp.toPx() * (if (i % 2 == 0) 1f else -1f)
                    val scale = (1f - o * 0.16f) * depth
                    scaleX = scale
                    scaleY = scale
                    alpha = (1f - o * 0.62f).coerceIn(0f, 1f)
                },
            ) {
                HeroBadge(icon = sat.icon, tint = sat.color, dark = dark)
            }
        }
    }
}

// ── Section motifs: one live mini-signal per part of the app ─────────────────

/** Live: an ECG trace with a travelling pulse and twitching signal bars. */
private fun DrawScope.drawPulseMotif(
    center: Offset,
    base: Float,
    color: Color,
    travel: Float,
) {
    val halfWidth = base * 0.485f
    val midY = center.y + base * 0.015f
    val amp = base * 0.0105f
    val xs = floatArrayOf(
        0f, 0.13f, 0.17f, 0.195f, 0.225f, 0.255f, 0.30f, 0.38f, 0.5f,
        0.62f, 0.70f, 0.745f, 0.775f, 0.805f, 0.835f, 0.88f, 0.94f, 1f,
    )
    val ys = floatArrayOf(
        0f, 0f, -1.2f, 0.7f, -8.2f, 3.0f, -0.4f, 0f, 0f,
        0f, 0f, -1.2f, 0.7f, -7.6f, 2.8f, 0f, 0f, 0f,
    )
    val pts = FloatArray(xs.size * 2)
    for (i in xs.indices) {
        pts[i * 2] = center.x - halfWidth + xs[i] * halfWidth * 2f
        pts[(i * 2) + 1] = midY + ys[i] * amp
    }
    drawPath(
        path = polylinePath(pts),
        color = color.copy(alpha = 0.24f),
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    // Comet of dots travelling left to right along the trace.
    for (k in 0..3) {
        val p = pointAlongPolyline(pts, travel - k * 0.028f)
        val r = when (k) {
            0 -> 2.3f
            1 -> 1.6f
            2 -> 1.15f
            else -> 0.85f
        }
        val a = when (k) {
            0 -> 0.95f
            1 -> 0.5f
            2 -> 0.3f
            else -> 0.16f
        }
        if (k == 0) {
            drawCircle(color = color.copy(alpha = 0.22f), radius = 6.dp.toPx(), center = p)
        }
        drawCircle(color = color.copy(alpha = a), radius = r.dp.toPx(), center = p)
    }
    // Tiny signal bars breathing at the outer edges.
    val barW = 2.4.dp.toPx()
    val barGap = 5.dp.toPx()
    for (side in 0..1) {
        val startX = if (side == 0) {
            7.dp.toPx()
        } else {
            size.width - 7.dp.toPx() - barW * 3 - barGap * 2
        }
        for (b in 0..2) {
            val wave = sin(((travel * 720f + b * 55f + side * 90f) * 0.01745f).toDouble()).toFloat()
            val h = (4f + (wave + 1f) * 3.5f).dp.toPx()
            val x = startX + b * (barW + barGap)
            drawRoundRect(
                color = color.copy(alpha = 0.22f + 0.10f * (b % 2)),
                topLeft = Offset(x, center.y + base * 0.25f - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

/** Processes: small task packets cycling along their own lane around the orbit. */
private fun DrawScope.drawProcessMotif(
    center: Offset,
    orbitPx: Float,
    color: Color,
    drift: Float,
) {
    val radius = orbitPx + 14.dp.toPx()
    for (k in 0 until 3) {
        val dir = if (k % 2 == 0) 1f else -1f
        val angle = drift * dir + k * 120f + 30f
        val rad = Math.toRadians(angle.toDouble())
        val pos = Offset(
            center.x + cos(rad).toFloat() * radius,
            center.y + sin(rad).toFloat() * radius,
        )
        for (t in 0..2) {
            val trailRad = Math.toRadians((angle - dir * (8f + t * 7f)).toDouble())
            drawCircle(
                color = color.copy(alpha = 0.24f - t * 0.07f),
                radius = (2.0f - t * 0.4f).dp.toPx(),
                center = Offset(
                    center.x + cos(trailRad).toFloat() * radius,
                    center.y + sin(trailRad).toFloat() * radius,
                ),
            )
        }
        rotate(degrees = angle + 90f, pivot = pos) {
            val w = 10.dp.toPx()
            val h = 4.dp.toPx()
            drawRoundRect(
                color = color.copy(alpha = 0.76f),
                topLeft = Offset(pos.x - w / 2f, pos.y - h / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.42f),
                topLeft = Offset(pos.x - w / 2f + 1.6.dp.toPx(), pos.y - h / 2f + 1.1.dp.toPx()),
                size = Size(3.4.dp.toPx(), 1.8.dp.toPx()),
                cornerRadius = CornerRadius(0.9.dp.toPx(), 0.9.dp.toPx()),
            )
        }
    }
}

/** Hardware: PCB traces fanning out of the tile with pulses running to the pads. */
private fun DrawScope.drawCircuitMotif(
    center: Offset,
    base: Float,
    color: Color,
    travel: Float,
    glow: Float,
) {
    val sxValues = floatArrayOf(-1f, 1f, -1f, 1f)
    val syValues = floatArrayOf(-1f, -1f, 1f, 1f)
    val u = floatArrayOf(0.235f, 0.27f, 0.31f, 0.31f)
    val v = floatArrayOf(0.235f, 0.235f, 0.275f, 0.30f)
    for (q in 0 until 4) {
        val sx = sxValues[q]
        val sy = syValues[q]
        val pts = FloatArray(8)
        for (i in 0 until 4) {
            pts[i * 2] = center.x + sx * u[i] * base
            pts[(i * 2) + 1] = center.y + sy * v[i] * base
        }
        drawPath(
            path = polylinePath(pts),
            color = color.copy(alpha = 0.22f),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Vias at the elbows.
        for (i in 1..2) {
            drawCircle(
                color = color.copy(alpha = 0.34f),
                radius = 1.7.dp.toPx(),
                center = Offset(pts[i * 2], pts[(i * 2) + 1]),
            )
        }
        // Solder pad at the end of the trace.
        val pad = Offset(pts[6], pts[7])
        drawCircle(
            color = color.copy(alpha = 0.22f + 0.10f * glow),
            radius = 6.5.dp.toPx(),
            center = pad,
        )
        drawCircle(color = color.copy(alpha = 0.85f), radius = 2.6.dp.toPx(), center = pad)
        drawCircle(color = Color.White.copy(alpha = 0.55f), radius = 1.0.dp.toPx(), center = pad)
        // Signal pulse racing from the die to the pad.
        val f = (travel + q * 0.25f) % 1f
        val p = pointAlongPolyline(pts, f)
        drawCircle(color = color.copy(alpha = 0.26f), radius = 5.dp.toPx(), center = p)
        drawCircle(color = color.copy(alpha = 0.95f), radius = 2.0.dp.toPx(), center = p)
    }
}

/** Privacy: counter-rotating containment arcs plus guardian markers. */
private fun DrawScope.drawShieldMotif(
    center: Offset,
    orbitPx: Float,
    color: Color,
    spin: Float,
    spinSlow: Float,
) {
    val outer = orbitPx + 15.dp.toPx()
    val inner = orbitPx - 15.dp.toPx()
    val alphas = floatArrayOf(0.36f, 0.28f, 0.22f, 0.16f)
    for (k in 0 until 4) {
        val outerArc = k % 2 == 0
        val r = if (outerArc) outer else inner
        val start = if (outerArc) spin + k * 90f else -spinSlow + k * 90f
        val sweep = if (outerArc) 54f else 72f
        drawArc(
            color = color.copy(alpha = alphas[k]),
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(
                width = (2.2f - k * 0.28f).dp.toPx(),
                cap = StrokeCap.Round,
            ),
        )
    }
    for (k in 0 until 8) {
        val a = Math.toRadians((k * 45f + 22.5f - spinSlow * 0.35f).toDouble())
        val r = orbitPx + 6.dp.toPx()
        drawCircle(
            color = color.copy(alpha = 0.28f),
            radius = 1.5.dp.toPx(),
            center = Offset(
                center.x + cos(a).toFloat() * r,
                center.y + sin(a).toFloat() * r,
            ),
        )
    }
}

// ── Shared helpers ───────────────────────────────────────────────────────────

private fun polylinePath(points: FloatArray): Path {
    val path = Path()
    if (points.size < 2) return path
    path.moveTo(points[0], points[1])
    var i = 2
    while (i + 1 < points.size) {
        path.lineTo(points[i], points[i + 1])
        i += 2
    }
    return path
}

private fun pointAlongPolyline(points: FloatArray, fraction: Float): Offset {
    if (points.size < 2) return Offset.Zero
    var total = 0f
    var i = 2
    while (i + 1 < points.size) {
        val dx = points[i] - points[i - 2]
        val dy = points[i + 1] - points[i - 1]
        total += sqrt(dx * dx + dy * dy)
        i += 2
    }
    if (total <= 0f) return Offset(points[0], points[1])
    var f = fraction % 1f
    if (f < 0f) f += 1f
    var target = f * total
    i = 2
    while (i + 1 < points.size) {
        val x0 = points[i - 2]
        val y0 = points[i - 1]
        val x1 = points[i]
        val y1 = points[i + 1]
        val dx = x1 - x0
        val dy = y1 - y0
        val seg = sqrt(dx * dx + dy * dy)
        if (target <= seg || i + 3 >= points.size) {
            val t = if (seg > 0f) (target / seg).coerceIn(0f, 1f) else 0f
            return Offset(x0 + dx * t, y0 + dy * t)
        }
        target -= seg
        i += 2
    }
    return Offset(points[points.size - 2], points[points.size - 1])
}

@Composable
private fun HeroBadge(
    icon: ImageVector,
    tint: Color,
    dark: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = Modifier
            .size(42.dp)
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = tint.copy(alpha = 0.32f),
                spotColor = tint.copy(alpha = 0.44f),
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (dark) {
                        listOf(
                            scheme.surfaceContainerHighest.copy(alpha = 0.98f),
                            tint.copy(alpha = 0.17f),
                            scheme.surfaceContainerHigh.copy(alpha = 0.98f),
                        )
                    } else {
                        listOf(
                            Color.White,
                            tint.copy(alpha = 0.10f),
                            Color.White,
                        )
                    },
                ),
            )
            .border(1.dp, tint.copy(alpha = 0.42f), shape),
        contentAlignment = Alignment.Center,
    ) {
        // Glassy highlight in the top-left corner.
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 7.dp, top = 6.dp)
                .width(11.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = if (dark) 0.16f else 0.55f)),
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
    }
}
