package dev.artin.silicon.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Brand
val Copper = Color(0xFFFF7A45)
val CopperBright = Color(0xFFFFA36E)
val CopperDeep = Color(0xFFD95B26)
val Ion = Color(0xFF4FD6E8)
val Mint = Color(0xFF6FE0A6)

// Dark palette — "obsidian lab"
val Obsidian = Color(0xFF070A0F)
val Graphite = Color(0xFF0C1118)
val GraphiteRaised = Color(0xFF111823)
val GraphiteHigh = Color(0xFF17202D)
val GraphiteHighest = Color(0xFF1F2A3A)
val Hairline = Color(0xFF263347)
val HairlineSoft = Color(0xFF1A2433)
val Mist = Color(0xFFF1F4F8)
val Slate = Color(0xFF97A4B7)
val SlateDim = Color(0xFF647083)

// Light palette — "titanium lab"
val Paper = Color(0xFFEDEFF2)
val Card = Color(0xFFF7F8FA)
val CardRaised = Color(0xFFFFFFFF)
val Ink = Color(0xFF0D1218)
val InkSoft = Color(0xFF4F5B6C)
val InkDim = Color(0xFF7B8798)
val Line = Color(0xFFC9D1DB)
val LineSoft = Color(0xFFDFE4EA)

val DarkColors = darkColorScheme(
    primary = Copper,
    onPrimary = Color(0xFF2A1108),
    primaryContainer = Color(0xFF482212),
    onPrimaryContainer = Color(0xFFFFD9C4),
    secondary = Ion,
    onSecondary = Color(0xFF04252B),
    secondaryContainer = Color(0xFF0F3740),
    onSecondaryContainer = Color(0xFFBDF1FA),
    tertiary = Mint,
    onTertiary = Color(0xFF06291A),
    tertiaryContainer = Color(0xFF123B29),
    onTertiaryContainer = Color(0xFFC8F5DC),
    background = Obsidian,
    onBackground = Mist,
    surface = Obsidian,
    onSurface = Mist,
    surfaceVariant = GraphiteRaised,
    onSurfaceVariant = Slate,
    outline = Hairline,
    outlineVariant = HairlineSoft,
    error = Color(0xFFFF625F),
    onError = Color(0xFF2B0605),
    errorContainer = Color(0xFF571B19),
    onErrorContainer = Color(0xFFFFDAD7),
    scrim = Color(0xFF000000),
    inverseSurface = Mist,
    inverseOnSurface = Color(0xFF10151C),
    inversePrimary = CopperDeep,
    surfaceTint = Copper,
    surfaceBright = GraphiteHighest,
    surfaceDim = Obsidian,
    surfaceContainerLowest = Color(0xFF05070A),
    surfaceContainerLow = Graphite,
    surfaceContainer = GraphiteRaised,
    surfaceContainerHigh = GraphiteHigh,
    surfaceContainerHighest = GraphiteHighest,
)

val LightColors = lightColorScheme(
    primary = Color(0xFFC24E17),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCC9),
    onPrimaryContainer = Color(0xFF3F1300),
    secondary = Color(0xFF0A7F92),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC4F1F8),
    onSecondaryContainer = Color(0xFF00363D),
    tertiary = Color(0xFF1E8556),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC6F0D9),
    onTertiaryContainer = Color(0xFF00391F),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Card,
    onSurfaceVariant = InkSoft,
    outline = Line,
    outlineVariant = LineSoft,
    error = Color(0xFFBF2F2C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2A3038),
    inverseOnSurface = Color(0xFFF0F2F5),
    inversePrimary = Color(0xFFFFB18F),
    surfaceTint = Color(0xFFC24E17),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE2E5E9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Card,
    surfaceContainer = Color(0xFFF0F2F5),
    surfaceContainerHigh = Color(0xFFE8EBEF),
    surfaceContainerHighest = Color(0xFFE0E4EA),
)
