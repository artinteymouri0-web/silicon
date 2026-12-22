package dev.artin.silicon.ui

import android.content.Context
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.artin.silicon.MonitorViewModel
import dev.artin.silicon.ui.components.SiliconDock
import dev.artin.silicon.ui.components.SnackbarPill
import dev.artin.silicon.ui.screens.HardwareScreen
import dev.artin.silicon.ui.screens.LiveScreen
import dev.artin.silicon.ui.screens.ProcessesScreen
import dev.artin.silicon.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ToastMessage(val id: Long, val text: String)

private const val PREFS_NAME = "silicon_prefs"
private const val KEY_ONBOARDING_DONE = "onboarding_done_v1"

@Composable
fun SiliconApp(vm: MonitorViewModel = viewModel()) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    val processes by vm.processState.collectAsStateWithLifecycle()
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
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var showOnboarding by rememberSaveable {
        mutableStateOf(!prefs.getBoolean(KEY_ONBOARDING_DONE, false))
    }
    val finishOnboarding: () -> Unit = {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
        showOnboarding = false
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
                    when (page) {
                        0 -> LiveScreen(
                            state = ui,
                            networkState = networkState,
                            onToggleLive = vm::toggleLive,
                        )
                        1 -> ProcessesScreen(
                            state = processes,
                            monitor = ui,
                            onRefresh = vm::refreshProcesses,
                            onRequestShizuku = { vm.requestShizukuAccess() },
                            onRecheckAccess = { vm.recheckAccess() },
                            onKill = { vm.killProcess(it) },
                        )
                        else -> HardwareScreen(
                            state = ui,
                            onReplayTour = { showOnboarding = true },
                        )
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
}
