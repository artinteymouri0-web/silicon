package dev.artin.silicon.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Silicon's stroke icon set. Path data adapted from Lucide Icons v0.469.0 (ISC License).
 * https://lucide.dev — Copyright (c) Lucide Contributors.
 * Generated file: edit the generator, not this file.
 */
private fun si(name: String, vararg paths: String): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    paths.forEach { d ->
        builder.addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}

object SiIcons {
    val Activity: ImageVector by lazy { si("Activity", "M22 12h-2.48a2 2 0 0 0-1.93 1.46l-2.35 8.36a.25.25 0 0 1-.48 0L9.24 2.18a.25.25 0 0 0-.48 0l-2.35 8.36A2 2 0 0 1 4.49 12H2") }
    val ArrowDownWideNarrow: ImageVector by lazy { si("ArrowDownWideNarrow", "m3 16 4 4 4-4", "M7 20V4", "M11 4h10", "M11 8h7", "M11 12h4") }
    val ArrowDown: ImageVector by lazy { si("ArrowDown", "M12 5v14", "m19 12-7 7-7-7") }
    val ArrowRight: ImageVector by lazy { si("ArrowRight", "M5 12h14", "m12 5 7 7-7 7") }
    val ArrowUpNarrowWide: ImageVector by lazy { si("ArrowUpNarrowWide", "m3 8 4-4 4 4", "M7 4v16", "M11 12h4", "M11 16h7", "M11 20h10") }
    val ArrowUp: ImageVector by lazy { si("ArrowUp", "m5 12 7-7 7 7", "M12 19V5") }
    val BatteryCharging: ImageVector by lazy { si("BatteryCharging", "M15 7h1a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2h-2", "M6 7H4a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2h1", "m11 7-3 5h4l-3 5", "M 22 11 L 22 13") }
    val BatteryFull: ImageVector by lazy { si("BatteryFull", "M 4 7 H 16 A 2 2 0 0 1 18 9 V 15 A 2 2 0 0 1 16 17 H 4 A 2 2 0 0 1 2 15 V 9 A 2 2 0 0 1 4 7 Z", "M 22 11 L 22 13", "M 6 11 L 6 13", "M 10 11 L 10 13", "M 14 11 L 14 13") }
    val BatteryMedium: ImageVector by lazy { si("BatteryMedium", "M 4 7 H 16 A 2 2 0 0 1 18 9 V 15 A 2 2 0 0 1 16 17 H 4 A 2 2 0 0 1 2 15 V 9 A 2 2 0 0 1 4 7 Z", "M 22 11 L 22 13", "M 6 11 L 6 13", "M 10 11 L 10 13") }
    val Bell: ImageVector by lazy { si("Bell", "M10.268 21a2 2 0 0 0 3.464 0", "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326") }
    val ChevronDown: ImageVector by lazy { si("ChevronDown", "m6 9 6 6 6-6") }
    val ChevronRight: ImageVector by lazy { si("ChevronRight", "m9 18 6-6-6-6") }
    val ChevronUp: ImageVector by lazy { si("ChevronUp", "m18 15-6-6-6 6") }
    val CircleAlert: ImageVector by lazy { si("CircleAlert", "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z", "M 12 8 L 12 12", "M 12 16 L 12.01 16") }
    val CircleCheck: ImageVector by lazy { si("CircleCheck", "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z", "m9 12 2 2 4-4") }
    val CirclePause: ImageVector by lazy { si("CirclePause", "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z", "M 10 15 L 10 9", "M 14 15 L 14 9") }
    val CirclePlay: ImageVector by lazy { si("CirclePlay", "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z", "M 10 8 L 16 12 L 10 16 L 10 8 Z") }
    val CircleStop: ImageVector by lazy { si("CircleStop", "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z", "M 10 9 H 14 A 1 1 0 0 1 15 10 V 14 A 1 1 0 0 1 14 15 H 10 A 1 1 0 0 1 9 14 V 10 A 1 1 0 0 1 10 9 Z") }
    val Clock: ImageVector by lazy { si("Clock", "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z", "M 12 6 L 12 12 L 16 14") }
    val Cpu: ImageVector by lazy { si("Cpu", "M 6 4 H 18 A 2 2 0 0 1 20 6 V 18 A 2 2 0 0 1 18 20 H 6 A 2 2 0 0 1 4 18 V 6 A 2 2 0 0 1 6 4 Z", "M 10 9 H 14 A 1 1 0 0 1 15 10 V 14 A 1 1 0 0 1 14 15 H 10 A 1 1 0 0 1 9 14 V 10 A 1 1 0 0 1 10 9 Z", "M15 2v2", "M15 20v2", "M2 15h2", "M2 9h2", "M20 15h2", "M20 9h2", "M9 2v2", "M9 20v2") }
    val ExternalLink: ImageVector by lazy { si("ExternalLink", "M15 3h6v6", "M10 14 21 3", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6") }
    val Flame: ImageVector by lazy { si("Flame", "M8.5 14.5A2.5 2.5 0 0 0 11 12c0-1.38-.5-2-1-3-1.072-2.143-.224-4.054 2-6 .5 2.5 2 4.9 4 6.5 2 1.6 3 3.5 3 5.5a7 7 0 1 1-14 0c0-1.153.433-2.294 1-3a2.5 2.5 0 0 0 2.5 2.5z") }
    val FlaskConical: ImageVector by lazy { si("FlaskConical", "M14 2v6a2 2 0 0 0 .245.96l5.51 10.08A2 2 0 0 1 18 22H6a2 2 0 0 1-1.755-2.96l5.51-10.08A2 2 0 0 0 10 8V2", "M6.453 15h11.094", "M8.5 2h7") }
    val Gauge: ImageVector by lazy { si("Gauge", "m12 14 4-4", "M3.34 19a10 10 0 1 1 17.32 0") }
    val HardDrive: ImageVector by lazy { si("HardDrive", "M 22 12 L 2 12", "M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z", "M 6 16 L 6.01 16", "M 10 16 L 10.01 16") }
    val Hash: ImageVector by lazy { si("Hash", "M 4 9 L 20 9", "M 4 15 L 20 15", "M 10 3 L 8 21", "M 16 3 L 14 21") }
    val Info: ImageVector by lazy { si("Info", "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z", "M12 16v-4", "M12 8h.01") }
    val Layers2: ImageVector by lazy { si("Layers2", "m16.02 12 5.48 3.13a1 1 0 0 1 0 1.74L13 21.74a2 2 0 0 1-2 0l-8.5-4.87a1 1 0 0 1 0-1.74L7.98 12", "M13 13.74a2 2 0 0 1-2 0L2.5 8.87a1 1 0 0 1 0-1.74L11 2.26a2 2 0 0 1 2 0l8.5 4.87a1 1 0 0 1 0 1.74Z") }
    val Layers: ImageVector by lazy { si("Layers", "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z", "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12", "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17") }
    val LayoutGrid: ImageVector by lazy { si("LayoutGrid", "M 4 3 H 9 A 1 1 0 0 1 10 4 V 9 A 1 1 0 0 1 9 10 H 4 A 1 1 0 0 1 3 9 V 4 A 1 1 0 0 1 4 3 Z", "M 15 3 H 20 A 1 1 0 0 1 21 4 V 9 A 1 1 0 0 1 20 10 H 15 A 1 1 0 0 1 14 9 V 4 A 1 1 0 0 1 15 3 Z", "M 15 14 H 20 A 1 1 0 0 1 21 15 V 20 A 1 1 0 0 1 20 21 H 15 A 1 1 0 0 1 14 20 V 15 A 1 1 0 0 1 15 14 Z", "M 4 14 H 9 A 1 1 0 0 1 10 15 V 20 A 1 1 0 0 1 9 21 H 4 A 1 1 0 0 1 3 20 V 15 A 1 1 0 0 1 4 14 Z") }
    val ListFilter: ImageVector by lazy { si("ListFilter", "M3 6h18", "M7 12h10", "M10 18h4") }
    val ListRestart: ImageVector by lazy { si("ListRestart", "M21 6H3", "M7 12H3", "M7 18H3", "M12 18a5 5 0 0 0 9-3 4.5 4.5 0 0 0-4.5-4.5c-1.33 0-2.54.54-3.41 1.41L11 14", "M11 10v4h4") }
    val LoaderCircle: ImageVector by lazy { si("LoaderCircle", "M21 12a9 9 0 1 1-6.219-8.56") }
    val Lock: ImageVector by lazy { si("Lock", "M 5 11 H 19 A 2 2 0 0 1 21 13 V 20 A 2 2 0 0 1 19 22 H 5 A 2 2 0 0 1 3 20 V 13 A 2 2 0 0 1 5 11 Z", "M7 11V7a5 5 0 0 1 10 0v4") }
    val MemoryStick: ImageVector by lazy { si("MemoryStick", "M6 19v-3", "M10 19v-3", "M14 19v-3", "M18 19v-3", "M8 11V9", "M16 11V9", "M12 11V9", "M2 15h20", "M2 7a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v1.1a2 2 0 0 0 0 3.837V17a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-5.1a2 2 0 0 0 0-3.837Z") }
    val Move3d: ImageVector by lazy { si("Move3d", "M5 3v16h16", "m5 19 6-6", "m2 6 3-3 3 3", "m18 16 3 3-3 3") }
    val OctagonX: ImageVector by lazy { si("OctagonX", "m15 9-6 6", "M2.586 16.726A2 2 0 0 1 2 15.312V8.688a2 2 0 0 1 .586-1.414l4.688-4.688A2 2 0 0 1 8.688 2h6.624a2 2 0 0 1 1.414.586l4.688 4.688A2 2 0 0 1 22 8.688v6.624a2 2 0 0 1-.586 1.414l-4.688 4.688a2 2 0 0 1-1.414.586H8.688a2 2 0 0 1-1.414-.586z", "m9 9 6 6") }
    val Pause: ImageVector by lazy { si("Pause", "M 15 4 H 17 A 1 1 0 0 1 18 5 V 19 A 1 1 0 0 1 17 20 H 15 A 1 1 0 0 1 14 19 V 5 A 1 1 0 0 1 15 4 Z", "M 7 4 H 9 A 1 1 0 0 1 10 5 V 19 A 1 1 0 0 1 9 20 H 7 A 1 1 0 0 1 6 19 V 5 A 1 1 0 0 1 7 4 Z") }
    val Play: ImageVector by lazy { si("Play", "M 6 3 L 20 12 L 6 21 L 6 3 Z") }
    val PowerOff: ImageVector by lazy { si("PowerOff", "M18.36 6.64A9 9 0 0 1 20.77 15", "M6.16 6.16a9 9 0 1 0 12.68 12.68", "M12 2v4", "m2 2 20 20") }
    val Power: ImageVector by lazy { si("Power", "M12 2v10", "M18.4 6.6a9 9 0 1 1-12.77.04") }
    val RefreshCw: ImageVector by lazy { si("RefreshCw", "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8", "M21 3v5h-5", "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16", "M8 16H3v5") }
    val Rotate3d: ImageVector by lazy { si("Rotate3d", "M16.466 7.5C15.643 4.237 13.952 2 12 2 9.239 2 7 6.477 7 12s2.239 10 5 10c.342 0 .677-.069 1-.2", "m15.194 13.707 3.814 1.86-1.86 3.814", "M19 15.57c-1.804.885-4.274 1.43-7 1.43-5.523 0-10-2.239-10-5s4.477-5 10-5c4.838 0 8.873 1.718 9.8 4") }
    val RotateCw: ImageVector by lazy { si("RotateCw", "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8", "M21 3v5h-5") }
    val Search: ImageVector by lazy { si("Search", "M 3 11 a 8 8 0 1 0 16 0 a 8 8 0 1 0 -16 0 Z", "m21 21-4.3-4.3") }
    val Share2: ImageVector by lazy { si("Share2", "M 15 5 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0 Z", "M 3 12 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0 Z", "M 15 19 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0 Z", "M 8.59 13.51 L 15.42 17.49", "M 15.41 6.51 L 8.59 10.49") }
    val ShieldCheck: ImageVector by lazy { si("ShieldCheck", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z", "m9 12 2 2 4-4") }
    val Shield: ImageVector by lazy { si("Shield", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z") }
    val Skull: ImageVector by lazy { si("Skull", "m12.5 17-.5-1-.5 1h1z", "M15 22a1 1 0 0 0 1-1v-1a2 2 0 0 0 1.56-3.25 8 8 0 1 0-11.12 0A2 2 0 0 0 8 20v1a1 1 0 0 0 1 1z", "M 14 12 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0 Z", "M 8 12 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0 Z") }
    val SlidersHorizontal: ImageVector by lazy { si("SlidersHorizontal", "M 21 4 L 14 4", "M 10 4 L 3 4", "M 21 12 L 12 12", "M 8 12 L 3 12", "M 21 20 L 16 20", "M 12 20 L 3 20", "M 14 2 L 14 6", "M 8 10 L 8 14", "M 16 18 L 16 22") }
    val Snowflake: ImageVector by lazy { si("Snowflake", "m10 20-1.25-2.5L6 18", "M10 4 8.75 6.5 6 6", "m14 20 1.25-2.5L18 18", "m14 4 1.25 2.5L18 6", "m17 21-3-6h-4", "m17 3-3 6 1.5 3", "M2 12h6.5L10 9", "m20 10-1.5 2 1.5 2", "M22 12h-6.5L14 15", "m4 10 1.5 2L4 14", "m7 21 3-6-1.5-3", "m7 3 3 6h4") }
    val Sparkles: ImageVector by lazy { si("Sparkles", "M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063a2 2 0 0 0-1.437 1.437l-1.582 6.135a.5.5 0 0 1-.963 0z", "M20 3v4", "M22 5h-4", "M4 17v2", "M5 18H3") }
    val Terminal: ImageVector by lazy { si("Terminal", "M 4 17 L 10 11 L 4 5", "M 12 19 L 20 19") }
    val Thermometer: ImageVector by lazy { si("Thermometer", "M14 4v10.54a4 4 0 1 1-4 0V4a2 2 0 0 1 4 0Z") }
    val Timer: ImageVector by lazy { si("Timer", "M 10 2 L 14 2", "M 12 14 L 15 11", "M 4 14 a 8 8 0 1 0 16 0 a 8 8 0 1 0 -16 0 Z") }
    val TriangleAlert: ImageVector by lazy { si("TriangleAlert", "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3", "M12 9v4", "M12 17h.01") }
    val WifiOff: ImageVector by lazy { si("WifiOff", "M12 20h.01", "M8.5 16.429a5 5 0 0 1 7 0", "M5 12.859a10 10 0 0 1 5.17-2.69", "M19 12.859a10 10 0 0 0-2.007-1.523", "M2 8.82a15 15 0 0 1 4.177-2.643", "M22 8.82a15 15 0 0 0-11.288-3.764", "m2 2 20 20") }
    val Wifi: ImageVector by lazy { si("Wifi", "M12 20h.01", "M2 8.82a15 15 0 0 1 20 0", "M5 12.859a10 10 0 0 1 14 0", "M8.5 16.429a5 5 0 0 1 7 0") }
    val Wind: ImageVector by lazy { si("Wind", "M12.8 19.6A2 2 0 1 0 14 16H2", "M17.5 8a2.5 2.5 0 1 1 2 4H2", "M9.8 4.4A2 2 0 1 1 11 8H2") }
    val X: ImageVector by lazy { si("X", "M18 6 6 18", "m6 6 12 12") }
    val Zap: ImageVector by lazy { si("Zap", "M4 14a1 1 0 0 1-.78-1.63l9.9-10.2a.5.5 0 0 1 .86.46l-1.92 6.02A1 1 0 0 0 13 10h7a1 1 0 0 1 .78 1.63l-9.9 10.2a.5.5 0 0 1-.86-.46l1.92-6.02A1 1 0 0 0 11 14z") }
}
