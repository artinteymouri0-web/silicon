package dev.artin.silicon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import dev.artin.silicon.ui.components.ActionButton
import dev.artin.silicon.ui.components.ButtonTone
import dev.artin.silicon.ui.components.IconBadge
import dev.artin.silicon.ui.components.Overline
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.Copper
import dev.artin.silicon.ui.theme.CopperBright
import dev.artin.silicon.ui.theme.CopperDeep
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

/** How long each section stays on screen before the tour advances on its own. */
private const val TOUR_STEP_MS = 5600
private const val TOUR_SLIDE_MS = 620
private val TourEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val TOUR_ENTER_MS = 1150

private data class TourSatellite(val icon: ImageVector, val color: Color)

private data class TourFeature(val icon: ImageVector, val text: String, val color: Color)

private data class TourPage(
    val id: String,
    val eyebrow: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color,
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
        eyebrow = "01 · Live telemetry",
        title = "See your device breathe.",
        description = "A real-time pulse of your phone — CPU load and per-core clocks, " +
            "memory, thermals, battery, and network throughput that moves four times a second.",
        icon = SiIcons.Activity,
        accent = m.cpu,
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
        eyebrow = "02 · Process control",
        title = "Every process, in your control.",
        description = "Inspect what is running with app icons, memory, CPU and PID. " +
            "Search, sort and stop misbehaving apps — grant Shizuku or root to see every " +
            "process and take full control.",
        icon = SiIcons.Layers,
        accent = m.gpu,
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
        eyebrow = "03 · Hardware inspector",
        title = "The silicon, decoded.",
        description = "Meet the chip inside your phone. A 3D die view plus exact details " +
            "for the SoC, CPU clusters, GPU, memory, storage, display, battery and software.",
        icon = SiIcons.Cpu,
        accent = m.ram,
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
        eyebrow = "04 · Private by design",
        title = "Yours alone. Always local.",
        description = "Silicon has no internet permission, no accounts and no analytics. " +
            "Everything is read on this device. Root and Shizuku are optional and only " +
            "used for deeper process control.",
        icon = SiIcons.ShieldCheck,
        accent = m.success,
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
 * First-launch tour. It plays automatically, one section at a time, with a slow
 * orbiting hero illustration and an animated accent that follows the active page.
 * Swiping, tapping Next / a progress segment, or Skip all work at any time; the
 * tour only runs while the activity is resumed so it never races ahead in the
 * background.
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
        animationSpec = tween(520),
        label = "tourAccent",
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

    val dark = isSystemInDarkTheme()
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
            // Soft accent wash that crossfades with the active section.
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (dark) 0.14f else 0.10f),
                            accent.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.34f),
                        radius = size.width * 0.95f,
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
                        translationY = (1f - p) * -14.dp.toPx()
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
                            val scale = 0.96f + 0.04f * p
                            scaleX = scale
                            scaleY = scale
                            translationY = (1f - p) * 20.dp.toPx()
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
                            translationY = (1f - p) * 26.dp.toPx()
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
                    ActionButton(
                        text = if (isLast) "Get started" else "Next",
                        icon = if (isLast) SiIcons.Sparkles else SiIcons.ArrowRight,
                        tone = ButtonTone.PRIMARY,
                        onClick = {
                            if (isLast) finishWithHaptic() else goTo(pagerState.currentPage + 1)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    )
                    Spacer(Modifier.height(Space.sm))
                    AnimatedContentHint(isLast = isLast)
                }
            }
        }
    }
}

@Composable
private fun AnimatedContentHint(isLast: Boolean) {
    Text(
        text = if (isLast) {
            "Replay this tour anytime from Hardware"
        } else {
            "Slides play on their own · Swipe or tap Next"
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 18.dp),
    )
}

@Composable
private fun TourTopBar(
    canSkip: Boolean,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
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
                    tint = Color(0xFF2A1108),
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
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .border(1.dp, scheme.outline.copy(alpha = 0.55f), shape)
                    .clickable {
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
    ) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                ) {
                    val radius = size.height / 2f
                    drawRoundRect(
                        color = scheme.onSurface.copy(alpha = 0.13f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
                    )
                    // Reading progress.value here invalidates only this draw call.
                    val fill = when {
                        index < current -> 1f
                        index == current -> progress.value.coerceIn(0f, 1f)
                        else -> 0f
                    }
                    if (fill > 0f) {
                        drawRoundRect(
                            color = accent,
                            size = androidx.compose.ui.geometry.Size(size.width * fill, size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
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
            Spacer(Modifier.height(Space.sm))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val o = abs(pageOffset(pagerState, index))
                        alpha = (1f - o * 0.55f).coerceIn(0f, 1f)
                        translationY = o * 22.dp.toPx()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                )
                Spacer(Modifier.height(Space.md))
                Text(
                    text = page.description,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = Space.xs),
                )
                Spacer(Modifier.height(Space.lg))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.xs),
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    page.features.forEach { feature ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(
                                icon = feature.icon,
                                tint = feature.color,
                                size = 30.dp,
                                iconSize = 15.dp,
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
        animationSpec = infiniteRepeatable(tween(46000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit",
    )
    val pulse = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse",
    )
    val halo = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "halo",
    )

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val heroMin = min(maxWidth.value, maxHeight.value)
        val orbitRadius = (heroMin * 0.355f).coerceIn(82f, 104f)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val o = abs(pageOffset(pagerState, index))
                    alpha = (1f - o * 0.55f).coerceIn(0f, 1f)
                    val s = 1f - o * 0.07f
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
                color = accent.copy(alpha = 0.26f),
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
                radius = orbitPx + 7.dp.toPx() + p1 * 24.dp.toPx(),
                center = c,
                style = Stroke(width = 1.6.dp.toPx()),
            )
            val p2 = (p1 + 0.5f) % 1f
            drawCircle(
                color = accent.copy(alpha = 0.2f * (1f - p2)),
                radius = orbitPx + 7.dp.toPx() + p2 * 24.dp.toPx(),
                center = c,
                style = Stroke(width = 1.2.dp.toPx()),
            )

            // Sparse twinkling specks for depth.
            val specks = floatArrayOf(
                -0.86f, -0.34f, 0.28f, 0.12f, -0.62f, 0.39f, 0.64f, -0.13f, 0.10f, -0.78f,
            )
            for (i in 0 until specks.size / 2) {
                val twinkle = 0.35f + 0.65f * ((sin(((spin.value * 2.2f + i * 73f) * 0.01745f).toDouble()).toFloat() + 1f) * 0.5f)
                val sx = c.x + specks[i * 2] * base * 0.5f
                val sy = c.y + specks[(i * 2) + 1] * base * 0.5f
                drawCircle(
                    color = accent.copy(alpha = 0.32f * twinkle),
                    radius = (1.1f + (i % 3) * 0.55f).dp.toPx(),
                    center = Offset(sx, sy),
                )
            }
        }

        // Hero glass tile with the section's primary icon.
        Box(
            modifier = Modifier
                .size(112.dp)
                .graphicsLayer {
                    val o = abs(pageOffset(pagerState, index))
                    val scale = 1f - o * 0.10f + 0.014f * halo.value
                    scaleX = scale
                    scaleY = scale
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
                            Color.White.copy(alpha = if (dark) 0.40f else 0.95f),
                            accent.copy(alpha = 0.85f),
                            accent.copy(alpha = 0.22f),
                        ),
                    ),
                    shape = RoundedCornerShape(36.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            // Soft top sheen for a glassy finish.
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 9.dp)
                    .fillMaxWidth(0.66f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (dark) 0.14f else 0.65f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            Icon(
                imageVector = page.icon,
                contentDescription = page.title,
                tint = accent,
                modifier = Modifier.size(54.dp),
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
                    val depth = 0.9f + 0.1f * ((sin(rad + (spin.value * 0.01745f).toDouble()).toFloat() + 1f) * 0.5f)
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
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
    }
}
