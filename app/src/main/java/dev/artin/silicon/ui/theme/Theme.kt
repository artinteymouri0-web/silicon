package dev.artin.silicon.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun SiliconTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val baseColors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    val colors = if (darkTheme && amoled && !dynamicColor) {
        baseColors.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF05070A),
            surfaceContainer = Color(0xFF0A0E14),
            surfaceContainerHigh = Color(0xFF10161F),
            surfaceContainerHighest = Color(0xFF161F2B),
        )
    } else if (darkTheme && amoled) {
        baseColors.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF05070A),
            surfaceContainer = Color(0xFF0A0E14),
            surfaceContainerHigh = Color(0xFF10161F),
            surfaceContainerHighest = Color(0xFF161F2B),
        )
    } else {
        baseColors
    }
    val metrics = if (darkTheme) DarkMetrics else LightMetrics
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CompositionLocalProvider(LocalMetrics provides metrics) {
        MaterialTheme(
            colorScheme = colors,
            typography = SiliconTypography,
            shapes = SiliconShapes,
            content = content,
        )
    }
}

/** True when the active theme surface is dark, regardless of the system setting. */
@Composable
fun isDarkUi(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
