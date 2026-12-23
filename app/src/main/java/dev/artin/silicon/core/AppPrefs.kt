package dev.artin.silicon.core

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light");

    companion object {
        fun from(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/**
 * Reactive wrapper around the private SharedPreferences file. State properties are
 * Compose snapshot state so toggling a setting updates the UI immediately and still
 * persists across launches. The monitoring loops read the raw preferences directly.
 */
class AppPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeMode by mutableStateOf(ThemeMode.from(prefs.getString(KEY_THEME_MODE, null)))
        private set
    var amoled by mutableStateOf(prefs.getBoolean(KEY_AMOLED, false))
        private set
    var dynamicColor by mutableStateOf(prefs.getBoolean(KEY_DYNAMIC_COLOR, false))
        private set
    var tempAlerts by mutableStateOf(prefs.getBoolean(KEY_TEMP_ALERT, false))
        private set
    var tempThresholdC by mutableIntStateOf(prefs.getInt(KEY_TEMP_THRESHOLD, DEFAULT_TEMP_THRESHOLD))
        private set

    fun applyThemeMode(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
    }

    fun applyAmoled(enabled: Boolean) {
        amoled = enabled
        prefs.edit().putBoolean(KEY_AMOLED, enabled).apply()
    }

    fun applyDynamicColor(enabled: Boolean) {
        dynamicColor = enabled
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }

    fun applyTempAlerts(enabled: Boolean) {
        tempAlerts = enabled
        prefs.edit().putBoolean(KEY_TEMP_ALERT, enabled).apply()
    }

    fun applyTempThreshold(celsius: Int) {
        val clamped = celsius.coerceIn(40, 65)
        tempThresholdC = clamped
        prefs.edit().putInt(KEY_TEMP_THRESHOLD, clamped).apply()
    }

    companion object {
        const val PREFS_NAME = "silicon_prefs"
        const val KEY_ONBOARDING_DONE = "onboarding_done_v1"
        const val KEY_WIDGET_PROMPT_SEEN = "widget_prompt_seen_v1"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_AMOLED = "theme_amoled"
        const val KEY_DYNAMIC_COLOR = "theme_dynamic"
        const val KEY_TEMP_ALERT = "temp_alert_enabled"
        const val KEY_TEMP_THRESHOLD = "temp_alert_threshold"
        const val DEFAULT_TEMP_THRESHOLD = 48
    }
}
