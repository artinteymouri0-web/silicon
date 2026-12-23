package dev.artin.silicon

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.artin.silicon.core.AppPrefs
import dev.artin.silicon.core.ThemeMode
import dev.artin.silicon.ui.AppShortcut
import dev.artin.silicon.ui.SiliconApp
import dev.artin.silicon.ui.theme.SiliconTheme

class MainActivity : ComponentActivity() {

    private val prefs by lazy { AppPrefs(applicationContext) }
    private val shortcut = mutableStateOf<AppShortcut?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            val dark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            SiliconTheme(
                darkTheme = dark,
                amoled = prefs.amoled,
                dynamicColor = prefs.dynamicColor,
            ) {
                SiliconApp(
                    prefs = prefs,
                    shortcut = shortcut.value,
                    onShortcutHandled = { shortcut.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val action = intent?.action ?: return
        val now = System.nanoTime()
        val target = when (action) {
            ACTION_OPEN_LIVE -> AppShortcut(now, page = 0, replayTour = false)
            ACTION_OPEN_PROCESSES -> AppShortcut(now, page = 1, replayTour = false)
            ACTION_OPEN_HARDWARE -> AppShortcut(now, page = 2, replayTour = false)
            ACTION_REPLAY_TOUR -> AppShortcut(now, page = 2, replayTour = true)
            else -> null
        }
        if (target != null) shortcut.value = target
    }

    companion object {
        const val ACTION_OPEN_LIVE = "dev.artin.silicon.action.OPEN_LIVE"
        const val ACTION_OPEN_PROCESSES = "dev.artin.silicon.action.OPEN_PROCESSES"
        const val ACTION_OPEN_HARDWARE = "dev.artin.silicon.action.OPEN_HARDWARE"
        const val ACTION_REPLAY_TOUR = "dev.artin.silicon.action.REPLAY_TOUR"
    }
}
