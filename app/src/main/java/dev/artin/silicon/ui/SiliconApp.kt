package dev.artin.silicon.ui

import android.Manifest
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.artin.silicon.MonitorViewModel
import dev.artin.silicon.R
import dev.artin.silicon.core.AppPrefs
import dev.artin.silicon.ui.components.BatteryGuideDialog
import dev.artin.silicon.ui.components.GpuBenchmarkDialog
import dev.artin.silicon.ui.components.SettingsDialog
import dev.artin.silicon.ui.components.SiliconDock
import dev.artin.silicon.ui.components.SnackbarPill
import dev.artin.silicon.ui.components.WidgetPreviewDialog
import dev.artin.silicon.ui.screens.HardwareScreen
import dev.artin.silicon.ui.screens.LiveScreen
import dev.artin.silicon.ui.screens.ProcessesScreen
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.widget.SiliconTileService
import dev.artin.silicon.widget.SiliconWidgetProvider
import dev.artin.silicon.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/** A navigation request coming from a launcher shortcut, widget or tile. */
data class AppShortcut(
    val id: Long,
    val page: Int,
    val replayTour: Boolean,
)

private data class ToastMessage(val id: Long, val text: String)

private const val PREFS_NAME = "silicon_prefs"
private const val KEY_ONBOARDING_DONE = "onboarding_done_v1"

@Composable
fun SiliconApp(
    vm: MonitorViewModel = viewModel(),
    prefs: AppPrefs? = null,
    shortcut: AppShortcut? = null,
    onShortcutHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val appPrefs = prefs ?: remember(context) { AppPrefs(context) }
    val ui by vm.uiState.collectAsStateWithLifecycle()
    val gpuBenchmark by vm.gpuBenchmark.collectAsStateWithLifecycle()
    val processes by vm.processState.collectAsStateWithLifecycle()
    val processExtras by vm.processExtras.collectAsStateWithLifecycle()
    // Kept as a State object (not read here) so 4 Hz network updates only recompose
    // the network panel inside the Live tab.
    val networkState = vm.networkState.collectAsStateWithLifecycle()

    // Pause polling while the app is in the background.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.setAppActive(true)
                Lifecycle.Event.ON_STOP -> vm.setAppActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val pagerState = rememberPagerState(pageCount = { 3 })
    LaunchedEffect(pagerState.currentPage) {
        vm.setProcessesActive(pagerState.currentPage == 1)
    }

    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    // Keep the home-screen widget's dark/light surface in step with the theme setting.
    LaunchedEffect(appPrefs.themeMode) {
        withContext(Dispatchers.IO) { runCatching { WidgetUpdater.updateAll(context) } }
    }

    var toast by remember { mutableStateOf<ToastMessage?>(null) }
    LaunchedEffect(Unit) {
        vm.events.collect { message ->
            toast = ToastMessage(id = System.nanoTime(), text = message)
        }
    }
    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(3600L)
            toast = null
        }
    }

    val dockBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // First launch shows the guided tour; afterwards the flag lives in private
    // SharedPreferences. The dashboard is still composed underneath so telemetry
    // and hardware detection are already warm when the tour finishes.
    val rawPrefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var showOnboarding by rememberSaveable {
        mutableStateOf(!rawPrefs.getBoolean(KEY_ONBOARDING_DONE, false))
    }
    var showWidgetDialog by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showGpuBenchmark by remember { mutableStateOf(false) }
    var showBatteryGuide by remember { mutableStateOf(false) }

    val finishOnboarding: () -> Unit = {
        rawPrefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
        showOnboarding = false
        // Let the dashboards settle in, then present the animated widget preview.
        scope.launch {
            delay(680L)
            showWidgetDialog = true
        }
    }

    // Handle app-shortcut / widget / tile navigation.
    LaunchedEffect(shortcut?.id) {
        val target = shortcut ?: return@LaunchedEffect
        if (target.replayTour) {
            showOnboarding = true
        } else {
            pagerState.animateScrollToPage(target.page.coerceIn(0, 2))
        }
        onShortcutHandled()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            appPrefs.applyTempAlerts(true)
        } else {
            appPrefs.applyTempAlerts(false)
            vm.showMessage("Notification permission is needed for temperature alerts")
        }
    }

    val onTempAlertsChange: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            appPrefs.applyTempAlerts(false)
        } else if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            appPrefs.applyTempAlerts(true)
        }
    }

    // As the tour dissolves, the dashboard eases up to full size beneath it.
    val reveal by animateFloatAsState(
        targetValue = if (showOnboarding) 0.965f else 1f,
        animationSpec = tween(
            durationMillis = 720,
            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
        ),
        label = "appReveal",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = reveal
                    scaleY = reveal
                },
        ) {
            Atmosphere {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    val pageModifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val offset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                .coerceIn(-1f, 1f)
                            val distance = abs(offset)
                            alpha = 1f - distance * 0.16f
                            val s = 1f - distance * 0.022f
                            scaleX = s
                            scaleY = s
                        }
                    Box(
                        modifier = pageModifier,
                        contentAlignment = Alignment.TopCenter,
                    ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .fillMaxSize(),
                    ) {
                    when (page) {
                        0 -> LiveScreen(
                            state = ui,
                            networkState = networkState,
                            onToggleLive = vm::toggleLive,
                            onOpenSettings = { showSettings = true },
                            onOpenBatteryGuide = { showBatteryGuide = true },
                            modifier = Modifier.fillMaxSize(),
                        )
                        1 -> ProcessesScreen(
                            state = processes,
                            monitor = ui,
                            extrasState = processExtras,
                            onLoadExtras = vm::loadProcessExtras,
                            onClearExtras = vm::clearProcessExtras,
                            onRefresh = vm::refreshProcesses,
                            onRequestShizuku = { vm.requestShizukuAccess() },
                            onRecheckAccess = { vm.recheckAccess() },
                            onKill = { vm.killProcess(it) },
                            modifier = Modifier.fillMaxSize(),
                        )
                        else -> HardwareScreen(
                            state = ui,
                            onReplayTour = { showOnboarding = true },
                            modifier = Modifier.fillMaxSize(),
                            onOpenWidgetPreview = { showWidgetDialog = true },
                            onOpenGpuBenchmark = { showGpuBenchmark = true },
                            onOpenBatteryGuide = { showBatteryGuide = true },
                            onMessage = vm::showMessage,
                        )
                    }
                    }
                    }
                }

                // Floating toast, above the dock.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = Space.lg,
                            end = Space.lg,
                            bottom = dockBottom + 94.dp,
                        ),
                ) {
                    AnimatedContent(
                        targetState = toast,
                        transitionSpec = {
                            (fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 2 }) togetherWith
                                (fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it / 3 }) using
                                SizeTransform(clip = false)
                        },
                        label = "snackbar",
                    ) { message ->
                        if (message != null) {
                            SnackbarPill(message = message.text)
                        }
                    }
                }

                SiliconDock(
                    currentPage = pagerState.currentPage,
                    onSelect = { index ->
                        if (index != pagerState.currentPage) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { pagerState.animateScrollToPage(index) }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = Space.sm),
                )
            }
        }

        AnimatedVisibility(
            visible = showOnboarding,
            enter = fadeIn(tween(320)),
            exit = fadeOut(tween(480)) + scaleOut(
                targetScale = 1.035f,
                animationSpec = tween(
                    durationMillis = 520,
                    easing = CubicBezierEasing(0.3f, 0f, 0.2f, 1f),
                ),
            ),
        ) {
            OnboardingScreen(onFinish = finishOnboarding)
        }
    }

    if (showSettings) {
        SettingsDialog(
            prefs = appPrefs,
            onDismiss = { showSettings = false },
            onOpenWidgetPreview = { showWidgetDialog = true },
            onTempAlertsChange = onTempAlertsChange,
            onOpenBatteryGuide = { showBatteryGuide = true },
            onAddQuickTile = {
                requestQuickTile(context, vm::showMessage)
            },
        )
    }

    if (showGpuBenchmark) {
        GpuBenchmarkDialog(
            state = gpuBenchmark,
            onStart = vm::startGpuBenchmark,
            onStop = vm::stopGpuBenchmark,
            onDismiss = { if (!gpuBenchmark.running) showGpuBenchmark = false },
        )
    }

    if (showBatteryGuide) {
        BatteryGuideDialog(onDismiss = { showBatteryGuide = false })
    }

    if (showWidgetDialog) {
        val telemetry = ui.telemetry
        WidgetPreviewDialog(
            title = ui.hardware?.soc?.marketingName ?: "Silicon telemetry",
            cpuPercent = telemetry?.cpu?.takeIf { it.supported }?.totalPercent?.roundToInt()?.coerceIn(0, 100),
            tempC = telemetry?.temperatures?.peakC ?: telemetry?.temperatures?.cpuC ?: telemetry?.battery?.temperatureC,
            batteryPercent = telemetry?.battery?.levelPercent ?: 0,
            charging = telemetry?.battery?.charging ?: false,
            memoryPercent = telemetry?.memory?.usedPercent?.roundToInt()?.coerceIn(0, 100) ?: 0,
            freqMhz = telemetry?.cpu?.avgFreqMhz ?: 0,
            onAdd = { requestPinWidget(context) },
            onDismiss = { showWidgetDialog = false },
        )
    }
}

private fun requestPinWidget(context: Context): Boolean {
    val manager = AppWidgetManager.getInstance(context) ?: return false
    if (!manager.isRequestPinAppWidgetSupported) return false
    val provider = ComponentName(context, SiliconWidgetProvider::class.java)
    return runCatching {
        manager.requestPinAppWidget(provider, null, null)
    }.getOrDefault(false)
}

private fun requestQuickTile(context: Context, onResult: (String) -> Unit) {
    val instructions = "Open Quick Settings → Edit, then drag Silicon into your tiles"
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        onResult(instructions)
        return
    }
    runCatching {
        val manager = context.getSystemService(StatusBarManager::class.java) ?: return@runCatching
        val component = ComponentName(context, SiliconTileService::class.java)
        val icon = Icon.createWithResource(context, R.drawable.ic_tile_silicon)
        manager.requestAddTileService(component, "Silicon", icon, context.mainExecutor) { result ->
            val message = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                    "Silicon tile added to Quick Settings"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                    "Silicon tile is already in Quick Settings"
                else -> instructions
            }
            onResult(message)
        }
    }.onFailure { onResult(instructions) }
}
