package dev.artin.silicon.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import dev.artin.silicon.core.AccessMode
import dev.artin.silicon.ui.Atmosphere
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.Ion
import dev.artin.silicon.ui.theme.Metric
import dev.artin.silicon.ui.theme.MetricPalette
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.isDarkUi
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
private const val SHIZUKU_PLAY_URL =
    "https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"
private val GuideEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

private data class GuideInstruction(val title: String, val detail: String)

private data class GuidePage(
    val eyebrow: String,
    val title: String,
    val summary: String,
    val instructions: List<GuideInstruction>,
    val note: String?,
    val icon: ImageVector,
    val accent: Color,
    val satellites: List<ImageVector>,
)

/**
 * Full-screen, five-step Shizuku setup guide. Every screen is drawn with
 * Silicon's own tokens and typography: an animated instrument hero, tappable
 * progress rail, honest per-Android-version notes and a live access readout on
 * the final step. Shizuku is installed and started outside Silicon; the guide
 * opens the official Play listing (no INTERNET permission required) and lets
 * the user recheck or grant access when they come back.
 */
@Composable
fun ShizukuGuideDialog(
    accessMode: AccessMode,
    shizukuRunning: Boolean,
    accessBusy: Boolean,
    onRequestShizuku: () -> Unit,
    onRecheckAccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val metrics = Metric.colors
    val pages = remember(metrics) { buildGuidePages(metrics) }
    val haptics = LocalHapticFeedback.current
    val dark = isDarkUi()
    val compact = LocalConfiguration.current.screenHeightDp < 720
    var step by rememberSaveable { mutableIntStateOf(0) }
    val current = step.coerceIn(0, pages.lastIndex)
    val accent by animateColorAsState(
        targetValue = pages[current].accent,
        animationSpec = tween(520, easing = GuideEasing),
        label = "guideAccent",
    )
    val connected = accessMode != AccessMode.LIMITED
    var installed by remember { mutableStateOf(isShizukuInstalled(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                installed = isShizukuInstalled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var wasConnected by remember { mutableStateOf(connected) }
    LaunchedEffect(connected) {
        if (connected && !wasConnected) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasConnected = connected
    }

    val washTransition = rememberInfiniteTransition(label = "guideWash")
    val wash = washTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wash",
    )

    val goBack: () -> Unit = {
        if (current > 0) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            step = current - 1
        } else {
            onDismiss()
        }
    }
    val goTo: (Int) -> Unit = { index ->
        val target = index.coerceIn(0, pages.lastIndex)
        if (target != current) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            step = target
        }
    }

    Dialog(
        onDismissRequest = goBack,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            Atmosphere {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val a = wash.value
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = if (dark) 0.13f else 0.09f),
                                Color.Transparent,
                            ),
                            center = Offset(
                                size.width * (0.5f + 0.08f * (a - 0.5f)),
                                size.height * 0.16f,
                            ),
                            radius = size.width * 0.95f,
                        ),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Ion.copy(alpha = if (dark) 0.075f else 0.05f),
                                Color.Transparent,
                            ),
                            center = Offset(
                                size.width * (0.12f + 0.06f * a),
                                size.height * (0.74f - 0.04f * a),
                            ),
                            radius = size.width * 0.78f,
                        ),
                    )
                }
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
                        GuideHeader(accent = accent, onClose = onDismiss)
                        GuideProgress(steps = pages, current = current, accent = accent, onSelect = goTo)
                        Spacer(Modifier.height(Space.xs))
                        key(current) {
                            GuideHero(
                                page = pages[current],
                                step = current,
                                total = pages.size,
                                accent = accent,
                                completed = current == pages.lastIndex && connected,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Space.gutter)
                                    .height(if (compact) 184.dp else 204.dp),
                            )
                        }
                        Spacer(Modifier.height(Space.xs))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            AnimatedContent(
                                targetState = current,
                                transitionSpec = {
                                    val forward = targetState > initialState
                                    val dir = if (forward) 1 else -1
                                    (slideInHorizontally(tween(440, easing = GuideEasing)) { full ->
                                        (full * 0.14f * dir).toInt()
                                    } + fadeIn(tween(300, delayMillis = 60))) togetherWith
                                        (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { full ->
                                            (-full * 0.10f * dir).toInt()
                                        } + fadeOut(tween(180)))
                                },
                                contentAlignment = Alignment.TopStart,
                                label = "guideStep",
                                modifier = Modifier.fillMaxSize(),
                            ) { index ->
                                GuideStepPage(
                                    page = pages[index],
                                    index = index,
                                    total = pages.size,
                                    installed = installed,
                                    accessMode = accessMode,
                                    shizukuRunning = shizukuRunning,
                                    accessBusy = accessBusy,
                                )
                            }
                        }
                        GuideBottomBar(
                            step = current,
                            total = pages.size,
                            accessMode = accessMode,
                            shizukuRunning = shizukuRunning,
                            accessBusy = accessBusy,
                            onBack = goBack,
                            onNext = { goTo(current + 1) },
                            onDismiss = onDismiss,
                            onGrant = onRequestShizuku,
                            onRecheck = onRecheckAccess,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideHeader(
    accent: Color,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.gutter, end = Space.md, top = Space.sm, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Overline("Shizuku setup", color = accent)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Connect Shizuku",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    lineHeight = 28.sp,
                ),
                color = scheme.onSurface,
            )
        }
        IconActionButton(
            icon = SiIcons.X,
            contentDescription = "Close Shizuku setup guide",
            onClick = onClose,
            tint = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GuideProgress(
    steps: List<GuidePage>,
    current: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.md),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        steps.forEachIndexed { index, page ->
            val active = index <= current
            val fill by animateFloatAsState(
                targetValue = if (active) 1f else 0f,
                animationSpec = tween(420, easing = GuideEasing),
                label = "guideProgress$index",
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
private fun GuideBottomBar(
    step: Int,
    total: Int,
    accessMode: AccessMode,
    shizukuRunning: Boolean,
    accessBusy: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    onGrant: () -> Unit,
    onRecheck: () -> Unit,
) {
    val connected = accessMode != AccessMode.LIMITED
    val last = step == total - 1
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
        if (!last) {
            ActionButton(
                text = "Continue",
                onClick = onNext,
                tone = ButtonTone.PRIMARY,
                modifier = Modifier.weight(1.4f),
            )
        } else {
            when {
                connected -> ActionButton(
                    text = "Done",
                    onClick = onDismiss,
                    icon = SiIcons.CircleCheck,
                    tone = ButtonTone.PRIMARY,
                    modifier = Modifier.weight(1.4f),
                )
                shizukuRunning -> ActionButton(
                    text = "Grant access",
                    onClick = onGrant,
                    icon = SiIcons.ShieldCheck,
                    tone = ButtonTone.PRIMARY,
                    modifier = Modifier.weight(1.4f),
                )
                else -> ActionButton(
                    text = if (accessBusy) "Checking…" else "Check again",
                    onClick = onRecheck,
                    icon = SiIcons.RefreshCw,
                    tone = ButtonTone.PRIMARY,
                    enabled = !accessBusy,
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
    }
}

@Composable
private fun GuideStepPage(
    page: GuidePage,
    index: Int,
    total: Int,
    installed: Boolean,
    accessMode: AccessMode,
    shizukuRunning: Boolean,
    accessBusy: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter)
            .padding(top = Space.md, bottom = Space.sm),
    ) {
        Overline("Step ${index + 1} of $total", color = page.accent)
        Spacer(Modifier.height(4.dp))
        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineSmall.copy(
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
        InstructionsCard(page)
        page.note?.let { note ->
            Spacer(Modifier.height(Space.sm))
            NoteRow(note)
        }
        if (index == 0) {
            Spacer(Modifier.height(Space.md))
            InstallActions(accent = page.accent, installed = installed)
        }
        if (index == total - 1) {
            Spacer(Modifier.height(Space.md))
            ConnectionStatusCard(
                accessMode = accessMode,
                shizukuRunning = shizukuRunning,
                accessBusy = accessBusy,
                accent = page.accent,
            )
            Spacer(Modifier.height(Space.xs))
        }
    }
}

@Composable
private fun InstructionsCard(page: GuidePage) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkUi()
    val accent = page.accent
    val shape = RoundedCornerShape(18.dp)
    val background = if (dark) scheme.surfaceContainerHigh.copy(alpha = 0.45f) else scheme.surfaceContainerLowest
    val border = if (dark) scheme.outline.copy(alpha = 0.55f) else scheme.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        page.instructions.forEachIndexed { index, instruction ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${index + 1}",
                        style = DataText.tiny,
                        color = accent,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = instruction.title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                        ),
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = instruction.detail,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 17.5.sp,
                        ),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            if (index < page.instructions.lastIndex) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .padding(start = 36.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.outlineVariant.copy(alpha = if (dark) 0.55f else 0.85f)),
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun NoteRow(text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = SiIcons.Info,
            contentDescription = null,
            tint = scheme.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier
                .padding(top = 2.dp)
                .size(13.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.5.sp),
            color = scheme.onSurfaceVariant.copy(alpha = 0.92f),
        )
    }
}

@Composable
private fun InstallActions(
    accent: Color,
    installed: Boolean,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var error by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        ActionButton(
            text = if (installed) "View on Google Play" else "Download from Google Play",
            icon = SiIcons.Play,
            tone = ButtonTone.PRIMARY,
            onClick = {
                error = null
                if (!openShizukuPlay(context)) {
                    error = "Couldn't open Google Play. Search for Shizuku by RikkaApps in your app store."
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (installed) {
            ActionButton(
                text = "Open Shizuku",
                icon = SiIcons.Terminal,
                tone = ButtonTone.TONAL,
                onClick = {
                    error = null
                    if (!openShizukuApp(context)) {
                        error = "Shizuku is installed but couldn't be opened. Launch it from your app drawer."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (installed) {
                    "Shizuku is installed on this device. The listing opens Google Play so you can update it, or open the app now."
                } else {
                    "Official Shizuku app by RikkaApps, distributed through Google Play."
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.5.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.9f),
            )
        }
        error?.let { message ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = SiIcons.CircleAlert,
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(14.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = scheme.error,
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    accessMode: AccessMode,
    shizukuRunning: Boolean,
    accessBusy: Boolean,
    accent: Color,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkUi()
    val connected = accessMode != AccessMode.LIMITED
    val tint = when {
        connected -> Metric.colors.success
        shizukuRunning -> accent
        else -> Metric.colors.warning
    }
    val shape = RoundedCornerShape(18.dp)
    val pulse = rememberInfiniteTransition(label = "statusPulse")
    val glow = pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "statusPulseAlpha",
    )
    val title = when {
        accessMode == AccessMode.ROOT -> "Connected via root"
        accessMode == AccessMode.SHIZUKU -> "Connected via Shizuku"
        shizukuRunning -> "Shizuku is running"
        accessBusy -> "Checking access…"
        else -> "Waiting for Shizuku"
    }
    val rows: List<Pair<String, Pair<String, Boolean>>> = when (accessMode) {
        AccessMode.ROOT -> listOf(
            "Root shell" to ("Active" to true),
            "Silicon access" to ("Full visibility" to true),
        )
        AccessMode.SHIZUKU -> listOf(
            "Shizuku service" to ("Running" to true),
            "Shizuku permission" to ("Granted" to true),
        )
        AccessMode.LIMITED -> listOf(
            "Shizuku service" to (
                (if (shizukuRunning) "Running" else if (accessBusy) "Checking…" else "Not running") to
                    shizukuRunning
                ),
            "Silicon access" to ((if (accessBusy) "Checking…" else "Not granted") to false),
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clip(shape)
            .background(tint.copy(alpha = if (dark) 0.10f else 0.07f))
            .border(1.dp, tint.copy(alpha = 0.34f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .graphicsLayer { alpha = glow.value }
                    .clip(CircleShape)
                    .background(tint),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                ),
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (accessBusy) {
                Text(
                    text = "Checking…",
                    style = DataText.tiny,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        rows.forEach { (label, valuePair) ->
            val (value, ok) = valuePair
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (ok) SiIcons.CircleCheck else SiIcons.CircleAlert,
                    contentDescription = null,
                    tint = if (ok) Metric.colors.success else scheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    ),
                    color = if (ok) Metric.colors.success else scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(tint.copy(alpha = 0.20f)),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = when {
                connected -> "Full process visibility is active. Silicon can now list and stop every app and system process."
                shizukuRunning -> "Tap Grant access below and allow Shizuku's permission prompt."
                else -> "Start Shizuku from its app, then tap Check again."
            },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GuideHero(
    page: GuidePage,
    step: Int,
    total: Int,
    accent: Color,
    completed: Boolean,
    modifier: Modifier = Modifier,
) {
    val dark = isDarkUi()
    val shape = RoundedCornerShape(24.dp)
    val transition = rememberInfiniteTransition(label = "guideHero")
    val spin = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(52000, easing = LinearEasing), RepeatMode.Restart),
        label = "heroSpin",
    )
    val counterSpin = transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(74000, easing = LinearEasing), RepeatMode.Restart),
        label = "heroCounterSpin",
    )
    val pulse = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "heroPulse",
    )
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(760, easing = GuideEasing))
    }
    val centralIcon = if (completed) SiIcons.CircleCheck else page.icon
    val heroTop = if (dark) Color(0xFF101823) else Color(0xFFFFFFFF)
    val heroBottom = if (dark) Color(0xFF080C12) else Color(0xFFF2F4F7)
    val heroBorder = if (dark) accent.copy(alpha = 0.24f) else accent.copy(alpha = 0.22f)
    val satelliteBg = if (dark) Color(0xFF121B27) else Color(0xFFFFFFFF)
    val tileTop = if (dark) Color(0xFF1D2838) else Color(0xFFFFFFFF)
    val tileBottom = if (dark) Color(0xFF0E1621) else Color(0xFFEBEFF5)
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(heroTop, heroBottom)))
            .border(1.dp, heroBorder, shape)
            .clearAndSetSemantics {
                contentDescription = "Step ${step + 1} illustration: ${page.eyebrow}"
            },
        contentAlignment = Alignment.Center,
    ) {
        val heroSize = min(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val orbitRadius = heroSize * 0.375f
        Canvas(modifier = Modifier.fillMaxSize()) {
            val e = entrance.value
            val base = size.minDimension
            val c = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = (if (dark) 0.26f else 0.17f) * e),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = base * 0.62f,
                ),
                radius = base * 0.62f,
                center = c,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Ion.copy(alpha = (if (dark) 0.09f else 0.06f) * e),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.86f),
                    radius = base * 0.55f,
                ),
                radius = base * 0.55f,
                center = Offset(size.width * 0.14f, size.height * 0.86f),
            )

            val spacing = 22.dp.toPx()
            val dotColor = accent.copy(alpha = (if (dark) 0.05f else 0.045f) * e)
            val dotRadius = 1.dp.toPx()
            var y = spacing / 2f
            while (y < size.height) {
                var x = spacing / 2f
                while (x < size.width) {
                    drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
                    x += spacing
                }
                y += spacing
            }

            drawCircle(
                color = accent.copy(alpha = 0.12f * e),
                radius = base * 0.25f,
                center = c,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = accent.copy(alpha = 0.24f * e),
                radius = base * 0.375f,
                center = c,
                style = Stroke(
                    width = 1.1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        intervals = floatArrayOf(2.dp.toPx(), 7.dp.toPx()),
                        phase = spin.value * 0.08f,
                    ),
                ),
            )
            val tickR = base * 0.455f
            val tickRot = counterSpin.value * 0.12f
            for (k in 0 until 40) {
                val a = Math.toRadians((k * 9f + tickRot).toDouble())
                val major = k % 5 == 0
                val inner = tickR - (if (major) 5.dp.toPx() else 2.5.dp.toPx())
                val ca = cos(a).toFloat()
                val sa = sin(a).toFloat()
                drawLine(
                    color = accent.copy(alpha = (if (major) 0.24f else 0.11f) * e),
                    start = Offset(c.x + ca * inner, c.y + sa * inner),
                    end = Offset(c.x + ca * tickR, c.y + sa * tickR),
                    strokeWidth = if (major) 1.2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = (if (dark) 0.24f else 0.15f) * e),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = base * 0.31f,
                ),
                radius = base * 0.31f,
                center = c,
            )

            when (step) {
                0 -> drawInstallMotif(c, base, accent, pulse.value, spin.value, e)
                1 -> drawWirelessMotif(c, base, accent, pulse.value, e)
                2 -> drawPairMotif(c, base, accent, pulse.value, spin.value, e)
                3 -> drawStartMotif(c, base, accent, pulse.value, spin.value, e)
                else -> drawGrantMotif(
                    center = c,
                    base = base,
                    accent = accent,
                    pulse = pulse.value,
                    spin = spin.value,
                    counterSpin = counterSpin.value,
                    entrance = e,
                    completed = completed,
                )
            }
        }

        page.satellites.take(4).forEachIndexed { index, icon ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .graphicsLayer {
                        val e = entrance.value
                        val angle = Math.toRadians((45.0 + index * 90.0 + spin.value * 0.34).toDouble())
                        val r = orbitRadius * (0.72f + 0.28f * e)
                        translationX = cos(angle).toFloat() * r
                        translationY = sin(angle).toFloat() * r
                        val s = 0.72f + 0.28f * e
                        scaleX = s
                        scaleY = s
                        alpha = e
                    }
                    .clip(CircleShape)
                    .background(satelliteBg)
                    .border(1.dp, accent.copy(alpha = 0.38f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.95f),
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(74.dp)
                .graphicsLayer {
                    val e = entrance.value
                    alpha = e
                    val s = 0.84f + 0.16f * e
                    scaleX = s
                    scaleY = s
                    rotationZ = (1f - e) * -7f
                }
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(tileTop, tileBottom)))
                .border(1.dp, accent.copy(alpha = 0.58f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = centralIcon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(32.dp),
            )
        }

        Text(
            text = "${(step + 1).toString().padStart(2, '0')} / ${total.toString().padStart(2, '0')}",
            style = DataText.tiny.copy(letterSpacing = 0.9.sp),
            color = accent.copy(alpha = 0.82f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = Space.md, top = Space.sm),
        )
    }
}

private fun DrawScope.drawInstallMotif(
    center: Offset,
    base: Float,
    accent: Color,
    pulse: Float,
    spin: Float,
    entrance: Float,
) {
    for (k in 0 until 2) {
        val start = spin * (if (k == 0) 1f else -0.65f) + k * 155f
        val radius = base * (0.31f + k * 0.045f)
        drawArc(
            color = accent.copy(alpha = (0.34f - k * 0.12f) * entrance),
            startAngle = start,
            sweepAngle = 62f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )
    }
    val top = center.y - base * 0.47f
    val bottom = center.y - base * 0.21f
    for (k in 0 until 7) {
        val phase = (pulse + k * 0.143f) % 1f
        val x = center.x + (k - 3) * base * 0.075f
        val y = top + (bottom - top) * phase
        val fade = (1f - abs(phase - 0.45f) / 0.55f).coerceIn(0f, 1f)
        drawLine(
            color = accent.copy(alpha = fade * 0.62f * entrance),
            start = Offset(x, y),
            end = Offset(x, y + 5.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawWirelessMotif(
    center: Offset,
    base: Float,
    accent: Color,
    pulse: Float,
    entrance: Float,
) {
    for (side in 0 until 2) {
        val start = if (side == 0) -48f else 132f
        for (k in 0 until 3) {
            val f = (pulse + k * 0.333f) % 1f
            val radius = base * (0.255f + 0.205f * f)
            drawArc(
                color = accent.copy(alpha = (1f - f) * 0.50f * entrance),
                startAngle = start,
                sweepAngle = 96f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
    for (side in 0 until 2) {
        val start = if (side == 0) -36f else 144f
        for (k in 0 until 2) {
            val radius = base * (0.245f + k * 0.048f)
            drawArc(
                color = accent.copy(alpha = (0.30f - k * 0.10f) * entrance),
                startAngle = start,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

private fun DrawScope.drawPairMotif(
    center: Offset,
    base: Float,
    accent: Color,
    pulse: Float,
    spin: Float,
    entrance: Float,
) {
    val p0 = Offset(center.x - base * 0.33f, center.y)
    val p1 = Offset(center.x - base * 0.13f, center.y - base * 0.30f)
    val p2 = Offset(center.x + base * 0.13f, center.y - base * 0.30f)
    val p3 = Offset(center.x + base * 0.33f, center.y)
    val path = Path().apply {
        moveTo(p0.x, p0.y)
        cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
    }
    drawPath(
        path = path,
        color = accent.copy(alpha = 0.30f * entrance),
        style = Stroke(
            width = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(
                intervals = floatArrayOf(3.dp.toPx(), 6.dp.toPx()),
                phase = -spin * 0.22f,
            ),
        ),
    )
    for (node in listOf(p0, p3)) {
        drawCircle(color = accent.copy(alpha = 0.13f * entrance), radius = 10.dp.toPx(), center = node)
        drawCircle(
            color = accent.copy(alpha = 0.55f * entrance),
            radius = 6.5.dp.toPx(),
            center = node,
            style = Stroke(width = 1.2.dp.toPx()),
        )
        drawCircle(color = accent.copy(alpha = 0.95f * entrance), radius = 3.dp.toPx(), center = node)
    }
    val head = cubicPoint(p0, p1, p2, p3, pulse)
    val trail = cubicPoint(p0, p1, p2, p3, (pulse + 0.5f) % 1f)
    drawCircle(color = accent.copy(alpha = 0.20f * entrance), radius = 7.dp.toPx(), center = head)
    drawCircle(color = accent.copy(alpha = 0.95f * entrance), radius = 2.7.dp.toPx(), center = head)
    drawCircle(color = accent.copy(alpha = 0.45f * entrance), radius = 2.dp.toPx(), center = trail)
}

private fun DrawScope.drawStartMotif(
    center: Offset,
    base: Float,
    accent: Color,
    pulse: Float,
    spin: Float,
    entrance: Float,
) {
    for (k in 0 until 3) {
        val f = (pulse + k * 0.333f) % 1f
        val radius = base * (0.225f + 0.225f * f)
        drawCircle(
            color = accent.copy(alpha = (1f - f) * (1f - f) * 0.52f * entrance),
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )
    }
    val ringRadius = base * 0.305f
    for (k in 0 until 2) {
        drawArc(
            color = accent.copy(alpha = 0.52f * entrance),
            startAngle = spin * 1.25f + k * 180f,
            sweepAngle = 44f,
            useCenter = false,
            topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
            size = Size(ringRadius * 2f, ringRadius * 2f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawGrantMotif(
    center: Offset,
    base: Float,
    accent: Color,
    pulse: Float,
    spin: Float,
    counterSpin: Float,
    entrance: Float,
    completed: Boolean,
) {
    val outer = base * 0.445f
    val inner = base * 0.315f
    for (k in 0 until 4) {
        val isOuter = k % 2 == 0
        val radius = if (isOuter) outer else inner
        val start = if (isOuter) spin * 1.2f + k * 90f else -counterSpin * 0.8f + k * 90f
        val sweep = if (isOuter) 42f else 56f
        drawArc(
            color = accent.copy(alpha = (0.34f - k * 0.055f) * entrance),
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = (2f - k * 0.25f).dp.toPx(), cap = StrokeCap.Round),
        )
    }
    if (completed) {
        for (k in 0 until 2) {
            val f = (pulse + k * 0.5f) % 1f
            val radius = base * (0.235f + 0.225f * f)
            drawCircle(
                color = accent.copy(alpha = (1f - f) * 0.42f * entrance),
                radius = radius,
                center = center,
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }
    } else {
        val radius = base * 0.265f
        drawCircle(
            color = accent.copy(alpha = 0.28f * entrance),
            radius = radius,
            center = center,
            style = Stroke(
                width = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(
                    intervals = floatArrayOf(3.dp.toPx(), 6.dp.toPx()),
                    phase = spin * 0.06f,
                ),
            ),
        )
    }
}

private fun cubicPoint(
    p0: Offset,
    p1: Offset,
    p2: Offset,
    p3: Offset,
    t: Float,
): Offset {
    val u = 1f - t
    val x = u * u * u * p0.x + 3f * u * u * t * p1.x + 3f * u * t * t * p2.x + t * t * t * p3.x
    val y = u * u * u * p0.y + 3f * u * u * t * p1.y + 3f * u * t * t * p2.y + t * t * t * p3.y
    return Offset(x, y)
}

private fun buildGuidePages(m: MetricPalette): List<GuidePage> = listOf(
    GuidePage(
        eyebrow = "Install",
        title = "Get Shizuku on your phone.",
        summary = "Shizuku lets Silicon borrow Android's ADB shell without root, so every app and system process becomes visible.",
        instructions = listOf(
            GuideInstruction("Install the official app", "Download Shizuku by RikkaApps from Google Play."),
            GuideInstruction("Open Shizuku once", "Launch it once so Android registers its service."),
        ),
        note = "No root needed. Wireless debugging setup requires Android 11 or newer.",
        icon = SiIcons.Play,
        accent = m.cpu,
        satellites = listOf(SiIcons.Play, SiIcons.Terminal, SiIcons.ShieldCheck, SiIcons.Layers),
    ),
    GuidePage(
        eyebrow = "Wireless debugging",
        title = "Turn on wireless debugging.",
        summary = "This is Android's built-in ADB bridge. Shizuku uses it to start a privileged shell.",
        instructions = listOf(
            GuideInstruction("Unlock Developer options", "Open Settings → About phone and tap Build number seven times."),
            GuideInstruction("Enable USB debugging", "In Developer options (usually under System), turn on USB debugging."),
            GuideInstruction("Switch on Wireless debugging", "Open Wireless debugging in Developer options and enable it."),
        ),
        note = "Requires Android 11 or newer. On Android 10 and older, Shizuku has to be started from a computer with ADB.",
        icon = SiIcons.Wifi,
        accent = m.gpu,
        satellites = listOf(SiIcons.Wifi, SiIcons.SlidersHorizontal, SiIcons.Terminal, SiIcons.Shield),
    ),
    GuidePage(
        eyebrow = "Pair",
        title = "Pair Shizuku once.",
        summary = "Pairing lets Shizuku talk to Android's wireless debugging service. It only needs to be done once.",
        instructions = listOf(
            GuideInstruction("Start pairing in Shizuku", "Open Shizuku → Wireless debugging → Start pairing. Allow notifications if asked."),
            GuideInstruction("Get a code from Android", "In Settings → Wireless debugging, tap Pair device with pairing code. Keep the popup open."),
            GuideInstruction("Enter the code in Shizuku", "Type the 6-digit code when Shizuku's notification asks for it."),
        ),
        note = "If Shizuku keeps searching for the pairing service, allow it to run in the background and keep both apps open.",
        icon = SiIcons.Hash,
        accent = m.ram,
        satellites = listOf(SiIcons.Hash, SiIcons.Wifi, SiIcons.Terminal, SiIcons.ShieldCheck),
    ),
    GuidePage(
        eyebrow = "Start",
        title = "Start Shizuku and keep it alive.",
        summary = "With pairing done, start Shizuku's service from its app. It stays active through its ongoing notification.",
        instructions = listOf(
            GuideInstruction("Tap Start", "In Shizuku, under Wireless debugging, tap Start."),
            GuideInstruction("Keep the notification", "Don't dismiss Shizuku's ongoing notification or turn off Wireless debugging."),
            GuideInstruction("After a reboot", "Open Shizuku and start it again. Pairing is saved and does not need to be repeated."),
        ),
        note = "If Shizuku stops on its own, allow it to run in the background and keep Developer options enabled.",
        icon = SiIcons.Power,
        accent = m.thermal,
        satellites = listOf(SiIcons.Power, SiIcons.Bell, SiIcons.Terminal, SiIcons.Zap),
    ),
    GuidePage(
        eyebrow = "Connect",
        title = "Grant Silicon access.",
        summary = "Shizuku asks once for permission to expose its shell to Silicon. Allow it and the full process list unlocks.",
        instructions = listOf(
            GuideInstruction("Tap Grant access below", "Shizuku shows its permission prompt. Choose Allow."),
            GuideInstruction("Return to Processes", "Silicon checks the connection and lists every app and system process."),
        ),
        note = "Rooted device? Silicon also detects root on Recheck and can skip Shizuku entirely.",
        icon = SiIcons.ShieldCheck,
        accent = m.success,
        satellites = listOf(SiIcons.ShieldCheck, SiIcons.CircleCheck, SiIcons.Layers, SiIcons.Terminal),
    ),
)

private fun isShizukuInstalled(context: Context): Boolean =
    runCatching { context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) }.isSuccess

private fun openShizukuPlay(context: Context): Boolean {
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$SHIZUKU_PACKAGE"))
    if (runCatching { context.startActivity(market) }.isSuccess) return true
    val web = Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_PLAY_URL))
    return runCatching { context.startActivity(web) }.isSuccess
}

private fun openShizukuApp(context: Context): Boolean {
    val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
    return runCatching { context.startActivity(launch) }.isSuccess
}


