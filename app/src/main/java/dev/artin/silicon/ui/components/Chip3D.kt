package dev.artin.silicon.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.artin.silicon.core.SocBrand
import dev.artin.silicon.core.SocProfile
import dev.artin.silicon.ui.theme.JetBrainsMono
import dev.artin.silicon.ui.theme.SpaceGrotesk
import dev.artin.silicon.ui.theme.isDarkUi
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class ChipPalette(
    val dieHighlight: Color,
    val dieTop: Color,
    val dieMid: Color,
    val dieBottom: Color,
    val glow: Color,
    val pin: Color,
    val pinDim: Color,
    val packageTop: Color = PackageTop,
    val packageMid: Color = PackageMid,
    val packageBottom: Color = PackageBottom,
)

private val PackageTop = Color(0xFF2C3646)
private val PackageMid = Color(0xFF161E2A)
private val PackageBottom = Color(0xFF090D14)

fun chipPalette(brand: SocBrand): ChipPalette = when (brand) {
    SocBrand.SNAPDRAGON -> ChipPalette(
        dieHighlight = Color(0xFFFFD3A8), dieTop = Color(0xFFFFA25E), dieMid = Color(0xFFDD5A1F), dieBottom = Color(0xFF5E1B07),
        glow = Color(0xFFFF7A45), pin = Color(0xFFF4C768), pinDim = Color(0xFF8A6B33),
    )
    SocBrand.DIMENSITY -> ChipPalette(
        dieHighlight = Color(0xFFFFE7A8), dieTop = Color(0xFFFFC24D), dieMid = Color(0xFFE08A12), dieBottom = Color(0xFF6E3F04),
        glow = Color(0xFFFFB938), pin = Color(0xFFEFD08A), pinDim = Color(0xFF877148),
    )
    SocBrand.EXYNOS -> ChipPalette(
        dieHighlight = Color(0xFFBBDCFF), dieTop = Color(0xFF6FA8FF), dieMid = Color(0xFF2D68D8), dieBottom = Color(0xFF112A63),
        glow = Color(0xFF4F8EF7), pin = Color(0xFFD5DDEA), pinDim = Color(0xFF6C7B92),
    )
    SocBrand.TENSOR -> ChipPalette(
        dieHighlight = Color(0xFFC9F7D8), dieTop = Color(0xFF6EDCA0), dieMid = Color(0xFF25A065), dieBottom = Color(0xFF0C4529),
        glow = Color(0xFF4FD18B), pin = Color(0xFFD9E6DD), pinDim = Color(0xFF6D8579),
    )
    SocBrand.KIRIN -> ChipPalette(
        dieHighlight = Color(0xFFFFC4BE), dieTop = Color(0xFFFF7A72), dieMid = Color(0xFFCC3A3A), dieBottom = Color(0xFF55101A),
        glow = Color(0xFFFF625F), pin = Color(0xFFEBCB8B), pinDim = Color(0xFF86704A),
    )
    SocBrand.GENERIC -> ChipPalette(
        dieHighlight = Color(0xFFE7ECF3), dieTop = Color(0xFFAEBACB), dieMid = Color(0xFF6F7F94), dieBottom = Color(0xFF2C3644),
        glow = Color(0xFF9FB3C8), pin = Color(0xFFCBD5E1), pinDim = Color(0xFF6B7889),
    )
}

/**
 * The showpiece: a package-and-die illustration drawn entirely in Compose Canvas.
 * It idles with a slow bob and orbiting sparks, and can be grabbed and tilted —
 * the die floats above the package for a subtle parallax depth effect.
 */
@OptIn(ExperimentalTextApi::class)
@Composable
fun ChipHero(
    soc: SocProfile,
    loadPercent: Float = 0f,
    tempC: Float? = null,
    modifier: Modifier = Modifier,
) {
    val dark = isDarkUi()
    val palette = remember(soc.brand) { chipPalette(soc.brand) }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val brandText = soc.dieBrand.uppercase(Locale.US)
    val modelText = soc.dieModel.ifBlank { soc.marketingName }
    val vendorText = soc.vendor.uppercase(Locale.US)
    val nodeText = soc.nodeNm?.let { "$it nm" } ?: ""

    val brandStyle = remember(brandText) {
        TextStyle(
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (brandText.length > 10) 9.sp else 11.5.sp,
            letterSpacing = 1.7.sp,
        )
    }
    val modelStyle = remember(modelText) {
        TextStyle(
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = when {
                modelText.length > 11 -> 13.sp
                modelText.length > 8 -> 16.sp
                else -> 20.sp
            },
            letterSpacing = (-0.2).sp,
        )
    }
    val vendorStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Medium,
            fontSize = 7.sp,
            letterSpacing = 1.3.sp,
        )
    }
    val nodeStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Medium,
            fontSize = 7.sp,
            letterSpacing = 0.4.sp,
        )
    }

    val brandLayout = remember(brandText, brandStyle, density, textMeasurer) {
        textMeasurer.measure(brandText, style = brandStyle)
    }
    val modelLayout = remember(modelText, modelStyle, density, textMeasurer) {
        textMeasurer.measure(modelText, style = modelStyle)
    }
    val vendorLayout = remember(vendorText, vendorStyle, density, textMeasurer) {
        textMeasurer.measure(vendorText, style = vendorStyle)
    }
    val nodeLayout = remember(nodeText, nodeStyle, density, textMeasurer) {
        if (nodeText.isBlank()) null else textMeasurer.measure(nodeText, style = nodeStyle)
    }

    var dragging by remember { mutableStateOf(false) }
    var dragTiltX by remember { mutableFloatStateOf(0f) }
    var dragTiltY by remember { mutableFloatStateOf(0f) }
    val releaseSpec = remember {
        spring<Float>(dampingRatio = 0.52f, stiffness = Spring.StiffnessLow)
    }
    val tiltX by animateFloatAsState(
        targetValue = if (dragging) dragTiltX else 0f,
        animationSpec = if (dragging) tween(110) else releaseSpec,
        label = "chipTiltX",
    )
    val tiltY by animateFloatAsState(
        targetValue = if (dragging) dragTiltY else 0f,
        animationSpec = if (dragging) tween(110) else releaseSpec,
        label = "chipTiltY",
    )

    // A single continuous clock whose speed follows the real CPU load. Keeping one
    // accumulator (instead of keying an infinite transition) means the motion never
    // jumps when load changes, it simply breathes faster under pressure.
    val loadNow = rememberUpdatedState(loadPercent.coerceIn(0f, 100f))
    val energy = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    energy.floatValue += dt * (0.55f + (loadNow.value / 100f) * 2.1f)
                }
                last = now
            }
        }
    }
    val seconds = energy.floatValue
    val wobble = (seconds / 3.1f) % 1f
    val chase = (seconds / 1.27f) % 1f
    val sweep = (seconds / 2.15f) % 1f
    val loadFraction = loadPercent.coerceIn(0f, 100f) / 100f
    val heat = tempC?.let { ((it - 38f) / 20f).coerceIn(0f, 1f) } ?: 0f
    val thermalTint = if (tempC != null && tempC >= 42f) {
        lerp(palette.glow, Color(0xFFFF4C38), ((tempC - 42f) / 14f).coerceIn(0f, 1f))
    } else palette.glow

    val wobbleRad = wobble * 2f * PI.toFloat()
    val idleTiltY = if (dragging) 0f else sin(wobbleRad) * 3.0f
    val idleTiltX = if (dragging) 0f else cos(wobbleRad * 0.5f) * 1.5f
    val totalY = tiltY + idleTiltY
    val totalX = tiltX + idleTiltX

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(284.dp)
            .semantics {
                contentDescription = buildString {
                    append("Interactive chip for ${soc.marketingName}")
                    if (loadPercent > 0f) append(", ${loadPercent.toInt()} percent CPU load")
                    tempC?.let { append(", ${"%.1f".format(Locale.US, it)} degrees") }
                    append(". Drag to tilt the die.")
                }
            }
            .pointerInput(soc.marketingName) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        dragging = false
                        dragTiltX = 0f
                        dragTiltY = 0f
                    },
                    onDragCancel = {
                        dragging = false
                        dragTiltX = 0f
                        dragTiltY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragTiltY = (dragTiltY + dragAmount.x * 0.26f).coerceIn(-34f, 34f)
                        dragTiltX = (dragTiltX - dragAmount.y * 0.24f).coerceIn(-26f, 26f)
                    },
                )
            },
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val cx = w / 2f
        val cy = h / 2f + 4.dp.toPx()
        val side = min(w * 0.62f, 242.dp.toPx())
        val half = side / 2f
        val corner = 25.dp.toPx()
        val center = Offset(cx, cy)

        val dx = totalY * 1.05.dp.toPx()
        val dy = totalX * 0.9.dp.toPx()
        val rot = totalY * 0.24f
        val pulse = 0.5f + 0.5f * sin(wobbleRad).toFloat()
        val glowAlpha = (if (dark) 0.24f else 0.15f) + 0.07f * pulse + 0.10f * loadFraction + 0.08f * heat
        val ink = if (dark) Color(0xFF1E0B04) else Color(0xFF2A1207)

        rotate(degrees = rot, pivot = center) {
            translate(left = dx, top = dy) {
                // ── Contact shadow ───────────────────────────────────────────
                for (i in 0..2) {
                    val f = 1f - i * 0.09f
                    drawOval(
                        color = Color.Black.copy(alpha = if (dark) 0.10f else 0.05f),
                        topLeft = Offset(cx - half * 1.16f * f, cy + half * 0.86f - i * 1.5.dp.toPx()),
                        size = Size(side * 1.16f * 2f * f, side * 0.30f),
                    )
                }

                // ── Heat aura behind the chip ────────────────────────────────
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            thermalTint.copy(alpha = glowAlpha),
                            thermalTint.copy(alpha = glowAlpha * 0.35f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = side * 0.98f,
                    ),
                    radius = side * 0.98f,
                    center = center,
                )

                // Heat waves radiate out once the SoC starts running warm.
                if (heat > 0.04f) {
                    for (k in 0..1) {
                        val ringT = ((seconds * 0.24f) + k * 0.5f) % 1f
                        drawCircle(
                            color = thermalTint.copy(alpha = 0.24f * heat * (1f - ringT)),
                            radius = side * (0.50f + ringT * 0.50f),
                            center = center,
                            style = Stroke(width = 1.6.dp.toPx() * (1f - ringT * 0.55f)),
                        )
                    }
                }

                // ── Orbiting sparks ──────────────────────────────────────────
                val sparkCount = if (loadFraction > 0.6f) 4 else 3
                for (i in 0 until sparkCount) {
                    val ang = (wobble + i / sparkCount.toFloat()) * 2f * PI.toFloat()
                    val rad = side * (0.73f + 0.055f * i)
                    val pos = Offset(
                        cx + cos(ang) * rad,
                        cy + sin(ang) * rad * 0.94f,
                    )
                    drawCircle(
                        color = thermalTint.copy(alpha = 0.22f + 0.12f * loadFraction),
                        radius = (5.dp.toPx() + 2.dp.toPx() * loadFraction),
                        center = pos,
                    )
                    drawCircle(color = thermalTint.copy(alpha = 0.9f), radius = 1.9.dp.toPx(), center = pos)
                }

                // ── Pins, traces & travelling light pulse ────────────────────
                val pinLen = 17.dp.toPx()
                val pinThick = 6.4.dp.toPx()
                val pinCount = 9
                val spread = side * 0.66f
                val step = spread / (pinCount - 1)
                val pinRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                val overlap = 2.dp.toPx()

                for (i in 0 until pinCount) {
                    val y = cy - spread / 2f + i * step - pinThick / 2f
                    val wave = 0.5f + 0.5f * sin(2f * PI.toFloat() * (chase * 2f - i * 0.11f))
                    val c = lerp(palette.pinDim, palette.pin, wave.coerceIn(0f, 1f))

                    // Left pin
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(c.copy(alpha = 0.30f), c),
                            startX = cx - half - pinLen,
                            endX = cx - half + overlap,
                        ),
                        topLeft = Offset(cx - half - pinLen, y),
                        size = Size(pinLen + overlap, pinThick),
                        cornerRadius = pinRadius,
                    )
                    // Right pin
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(c, c.copy(alpha = 0.30f)),
                            startX = cx + half - overlap,
                            endX = cx + half + pinLen,
                        ),
                        topLeft = Offset(cx + half - overlap, y),
                        size = Size(pinLen + overlap, pinThick),
                        cornerRadius = pinRadius,
                    )

                    if (i == 1 || i == 4 || i == 7) {
                        val trace = palette.pin.copy(alpha = 0.20f + 0.28f * wave.coerceIn(0f, 1f))
                        val midY = y + pinThick / 2f
                        val bend = 4.dp.toPx()
                        val reach = 13.dp.toPx()
                        val leftPath = Path().apply {
                            moveTo(cx - half - pinLen, midY)
                            lineTo(cx - half - pinLen - 4.dp.toPx(), midY)
                            lineTo(cx - half - pinLen - 4.dp.toPx() - bend, midY - bend)
                            lineTo(cx - half - pinLen - 4.dp.toPx() - reach, midY - bend)
                        }
                        drawPath(
                            path = leftPath,
                            color = trace,
                            style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawCircle(
                            color = trace,
                            radius = 1.8.dp.toPx(),
                            center = Offset(cx - half - pinLen - 4.dp.toPx() - reach, midY - bend),
                        )

                        val rightPath = Path().apply {
                            moveTo(cx + half + pinLen, midY)
                            lineTo(cx + half + pinLen + 4.dp.toPx(), midY)
                            lineTo(cx + half + pinLen + 4.dp.toPx() + bend, midY + bend)
                            lineTo(cx + half + pinLen + 4.dp.toPx() + reach, midY + bend)
                        }
                        drawPath(
                            path = rightPath,
                            color = trace,
                            style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawCircle(
                            color = trace,
                            radius = 1.8.dp.toPx(),
                            center = Offset(cx + half + pinLen + 4.dp.toPx() + reach, midY + bend),
                        )
                    }
                }

                // ── Package extrusion (thickness) ────────────────────────────
                for (layer in 3 downTo 1) {
                    val off = layer * 4.2.dp.toPx()
                    drawRoundRect(
                        color = lerp(palette.packageMid, palette.packageBottom, layer / 3f),
                        topLeft = Offset(cx - half, cy - half + off),
                        size = Size(side, side),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }

                // ── Package top surface ──────────────────────────────────────
                val pkgTop = Offset(cx - half, cy - half)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(palette.packageTop, palette.packageMid, palette.packageBottom),
                        start = Offset(cx - half * 0.5f, pkgTop.y),
                        end = Offset(cx + half * 0.55f, pkgTop.y + side),
                    ),
                    topLeft = pkgTop,
                    size = Size(side, side),
                    cornerRadius = CornerRadius(corner, corner),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.15f),
                    topLeft = pkgTop,
                    size = Size(side, side),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                val inset = 7.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.06f),
                    topLeft = pkgTop + Offset(inset, inset),
                    size = Size(side - inset * 2f, side - inset * 2f),
                    cornerRadius = CornerRadius(corner - inset, corner - inset),
                    style = Stroke(width = 1.dp.toPx()),
                )
                // Pin-1 orientation dot
                drawCircle(
                    color = Color.White.copy(alpha = 0.30f),
                    radius = 2.4.dp.toPx(),
                    center = Offset(pkgTop.x + 18.dp.toPx(), pkgTop.y + 18.dp.toPx()),
                )

                // Decoupling capacitors on the substrate
                val capW = 11.dp.toPx()
                val capH = 5.dp.toPx()
                val caps = listOf(
                    Offset(cx + half - 31.dp.toPx(), pkgTop.y + 16.dp.toPx()),
                    Offset(pkgTop.x + 16.dp.toPx(), pkgTop.y + side - 21.dp.toPx()),
                    Offset(cx + half - 31.dp.toPx(), pkgTop.y + side - 21.dp.toPx()),
                )
                for (p in caps) {
                    drawRoundRect(
                        color = Color(0xFFB08A4A).copy(alpha = 0.85f),
                        topLeft = p,
                        size = Size(capW, capH),
                        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color(0xFF1B2330),
                        topLeft = p + Offset(capW * 0.3f, 0f),
                        size = Size(capW * 0.4f, capH),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                    )
                }

                // ── The die (silicon) ────────────────────────────────────────
                val dieSize = side * 0.56f
                val dieHalf = dieSize / 2f
                val dieCenter = Offset(
                    cx + totalY * 0.55.dp.toPx(),
                    cy + totalX * 0.45.dp.toPx(),
                )
                val dieTop = Offset(dieCenter.x - dieHalf, dieCenter.y - dieHalf)
                val dieR = 13.dp.toPx()

                // Halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            thermalTint.copy(alpha = 0.42f + 0.18f * pulse + 0.10f * loadFraction),
                            thermalTint.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        center = dieCenter,
                        radius = dieSize * 0.95f,
                    ),
                    radius = dieSize * 0.95f,
                    center = dieCenter,
                )

                // Drop shadow
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.48f),
                    topLeft = dieTop + Offset(0f, 3.dp.toPx()),
                    size = Size(dieSize, dieSize),
                    cornerRadius = CornerRadius(dieR, dieR),
                )

                // Die gradient body
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.dieHighlight,
                            palette.dieTop,
                            palette.dieMid,
                            palette.dieBottom,
                        ),
                        start = Offset(dieTop.x + dieSize * 0.12f, dieTop.y),
                        end = Offset(dieTop.x + dieSize * 0.78f, dieTop.y + dieSize),
                    ),
                    topLeft = dieTop,
                    size = Size(dieSize, dieSize),
                    cornerRadius = CornerRadius(dieR, dieR),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.48f),
                    topLeft = dieTop,
                    size = Size(dieSize, dieSize),
                    cornerRadius = CornerRadius(dieR, dieR),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                val dieInset = 4.dp.toPx()
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.18f),
                    topLeft = dieTop + Offset(dieInset, dieInset),
                    size = Size(dieSize - dieInset * 2f, dieSize - dieInset * 2f),
                    cornerRadius = CornerRadius(dieR - dieInset, dieR - dieInset),
                    style = Stroke(width = 1.dp.toPx()),
                )

                // ── Etched marking ───────────────────────────────────────────
                val etchLift = 0.8.dp.toPx()

                val brandX = dieCenter.x - brandLayout.size.width / 2f
                val brandY = dieTop.y + dieSize * 0.25f - brandLayout.size.height / 2f
                drawText(brandLayout, color = Color.White, alpha = 0.38f, topLeft = Offset(brandX, brandY - etchLift))
                drawText(brandLayout, color = ink, alpha = 0.66f, topLeft = Offset(brandX, brandY))

                // Thin divider etched between brand and model
                drawLine(
                    color = ink.copy(alpha = 0.26f),
                    start = Offset(dieCenter.x - dieSize * 0.17f, dieTop.y + dieSize * 0.365f),
                    end = Offset(dieCenter.x + dieSize * 0.17f, dieTop.y + dieSize * 0.365f),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(dieCenter.x - dieSize * 0.17f, dieTop.y + dieSize * 0.365f + 1.2.dp.toPx()),
                    end = Offset(dieCenter.x + dieSize * 0.17f, dieTop.y + dieSize * 0.365f + 1.2.dp.toPx()),
                    strokeWidth = 0.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                val modelX = dieCenter.x - modelLayout.size.width / 2f
                val modelY = dieTop.y + dieSize * 0.57f - modelLayout.size.height / 2f
                drawText(modelLayout, color = Color.White, alpha = 0.36f, topLeft = Offset(modelX, modelY - etchLift * 1.3f))
                drawText(modelLayout, color = ink, alpha = 0.80f, topLeft = Offset(modelX, modelY))

                val vendorX = dieCenter.x - vendorLayout.size.width / 2f
                val vendorY = dieTop.y + dieSize * 0.755f - vendorLayout.size.height / 2f
                drawText(vendorLayout, color = Color.White, alpha = 0.26f, topLeft = Offset(vendorX, vendorY - etchLift * 0.7f))
                drawText(vendorLayout, color = ink, alpha = 0.52f, topLeft = Offset(vendorX, vendorY))

                if (nodeLayout != null) {
                    val nx = dieTop.x + dieSize - 10.dp.toPx() - nodeLayout.size.width
                    val ny = dieTop.y + dieSize - 9.dp.toPx() - nodeLayout.size.height
                    drawText(nodeLayout, color = Color.White, alpha = 0.24f, topLeft = Offset(nx, ny - etchLift * 0.6f))
                    drawText(nodeLayout, color = ink, alpha = 0.50f, topLeft = Offset(nx, ny))
                }

                // ── Light sweep gliding across the die ───────────────────────
                val dieClip = Path().apply {
                    addRoundRect(
                        RoundRect(
                            Rect(dieTop.x, dieTop.y, dieTop.x + dieSize, dieTop.y + dieSize),
                            CornerRadius(dieR, dieR),
                        ),
                    )
                }
                clipPath(dieClip) {
                    val band = 44.dp.toPx()
                    val sweepX = dieTop.x - band + (dieSize + band * 2f) * sweep
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.30f),
                                Color.Transparent,
                            ),
                            start = Offset(sweepX - band, dieTop.y),
                            end = Offset(sweepX + band, dieTop.y + dieSize * 0.45f),
                        ),
                        topLeft = dieTop,
                        size = Size(dieSize, dieSize),
                    )
                }
            }
        }
    }
}
