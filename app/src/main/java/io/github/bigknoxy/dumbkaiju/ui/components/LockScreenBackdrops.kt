package io.github.bigknoxy.dumbkaiju.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.data.KaijuBackdropStyle
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Compose Canvas lock screen backdrop dispatcher. All six art styles are
 * vector-only, zero-bitmap and 100% tinted from the active [KaijuPalette].
 */
@Composable
fun KaijuLockBackdrop(
    style: KaijuBackdropStyle,
    palette: KaijuPalette,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    when (style) {
        KaijuBackdropStyle.RADAR -> RadarBackdrop(
            palette = palette,
            animationsEnabled = animationsEnabled,
            modifier = modifier
        )

        KaijuBackdropStyle.HORIZON_GRID -> HorizonGridBackdrop(
            palette = palette,
            modifier = modifier
        )

        KaijuBackdropStyle.TOKYO_SKYLINE -> TokyoSkylineBackdrop(
            palette = palette,
            modifier = modifier
        )

        KaijuBackdropStyle.DITHER_MOON -> DitherMoonBackdrop(
            palette = palette,
            modifier = modifier
        )

        KaijuBackdropStyle.CRT_MONITOR -> CrtMonitorBackdrop(
            palette = palette,
            modifier = modifier
        )

        KaijuBackdropStyle.WIREFRAME_GLOBE -> WireframeGlobeBackdrop(
            palette = palette,
            modifier = modifier
        )
    }
}

@Composable
private fun RadarBackdrop(
    palette: KaijuPalette,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val sweepAngle = if (animationsEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "kaijuRadar")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radarSweep"
        )
        angle
    } else {
        0f
    }

    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 12f), 0f) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.43f)
        val minDim = min(w, h)
        val maxRadarR = minDim * 0.68f

        // Subtle radial ambient sonar glow
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to palette.accent.copy(alpha = 0.08f),
                    0.45f to palette.primary.copy(alpha = 0.04f),
                    1.0f to Color.Transparent
                ),
                center = center,
                radius = maxRadarR
            ),
            radius = maxRadarR,
            center = center
        )

        // Concentric sonar/radar rings
        val ringFractions = floatArrayOf(0.18f, 0.30f, 0.43f, 0.56f, 0.69f)
        ringFractions.forEachIndexed { index, frac ->
            val r = minDim * frac
            val isAccentRing = index == 2
            drawCircle(
                color = if (isAccentRing) {
                    palette.accent.copy(alpha = 0.16f)
                } else {
                    palette.primary.copy(alpha = 0.09f)
                },
                radius = r,
                center = center,
                style = Stroke(
                    width = if (isAccentRing) 1.3.dp.toPx() else 1.dp.toPx(),
                    pathEffect = if (index == 1 || index == 3) dashEffect else null
                )
            )
        }

        // Cardinal & diagonal tactical crosshairs
        val axisColor = palette.primary.copy(alpha = 0.07f)
        val diagColor = palette.primary.copy(alpha = 0.055f)
        val axisStroke = 1.dp.toPx()

        drawLine(axisColor, Offset(center.x, 0f), Offset(center.x, h), strokeWidth = axisStroke)
        drawLine(axisColor, Offset(0f, center.y), Offset(w, center.y), strokeWidth = axisStroke)

        val diagExtent = maxOf(w, h)
        drawLine(
            color = diagColor,
            start = Offset(center.x - diagExtent, center.y - diagExtent),
            end = Offset(center.x + diagExtent, center.y + diagExtent),
            strokeWidth = axisStroke
        )
        drawLine(
            color = diagColor,
            start = Offset(center.x + diagExtent, center.y - diagExtent),
            end = Offset(center.x - diagExtent, center.y + diagExtent),
            strokeWidth = axisStroke
        )

        // Degree ticks around the accent radar ring
        val tickRingR = minDim * 0.43f
        val tickLen = 6.dp.toPx()
        for (deg in 0 until 360 step 30) {
            val rad = deg * PI / 180.0
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            drawLine(
                color = palette.accent.copy(alpha = 0.22f),
                start = Offset(center.x + cosA * (tickRingR - tickLen * 0.5f), center.y + sinA * (tickRingR - tickLen * 0.5f)),
                end = Offset(center.x + cosA * (tickRingR + tickLen * 0.5f), center.y + sinA * (tickRingR + tickLen * 0.5f)),
                strokeWidth = 1.2.dp.toPx()
            )
        }

        // Lightweight animated 6s radar sweep beam + subtle trailing wedge
        if (animationsEnabled) {
            val sweepRadius = minDim * 0.62f
            rotate(degrees = sweepAngle, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.85f to Color.Transparent,
                            0.96f to palette.accent.copy(alpha = 0.06f),
                            1.0f to palette.primary.copy(alpha = 0.14f)
                        ),
                        center = center
                    ),
                    radius = sweepRadius,
                    center = center
                )
                drawLine(
                    color = palette.accent.copy(alpha = 0.26f),
                    start = center,
                    end = Offset(center.x + sweepRadius, center.y),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun HorizonGridBackdrop(
    palette: KaijuPalette,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizon = h * 0.47f
        val sunCenter = Offset(w * 0.5f, horizon - h * 0.15f)
        val sunRadius = min(w, h) * 0.17f

        // Warm atmospheric glow behind the sliced sun
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to palette.accent.copy(alpha = 0.16f),
                    0.55f to palette.primary.copy(alpha = 0.06f),
                    1.0f to Color.Transparent
                ),
                center = sunCenter,
                radius = sunRadius * 2.4f
            ),
            radius = sunRadius * 2.4f,
            center = sunCenter
        )

        // Sliced retro sun disk
        drawCircle(
            color = palette.accent.copy(alpha = 0.20f),
            radius = sunRadius,
            center = sunCenter
        )
        drawCircle(
            color = palette.accent.copy(alpha = 0.42f),
            radius = sunRadius,
            center = sunCenter,
            style = Stroke(width = 1.5.dp.toPx())
        )
        val sliceCount = 7
        for (i in 0 until sliceCount) {
            val t = i / (sliceCount - 1f)
            val y = sunCenter.y + sunRadius * (0.06f + t * 0.86f)
            val thickness = (1.5f + t * 5.5f).dp.toPx()
            drawLine(
                color = palette.background,
                start = Offset(sunCenter.x - sunRadius * 1.15f, y),
                end = Offset(sunCenter.x + sunRadius * 1.15f, y),
                strokeWidth = thickness
            )
        }

        // Deterministic sky stars above the horizon
        for (i in 0 until 30) {
            val fx = ((i * 37) % 100) / 100f
            val fy = ((i * 53) % 100) / 100f
            val alpha = if (i % 3 == 0) 0.26f else 0.13f
            drawCircle(
                color = palette.primary.copy(alpha = alpha),
                radius = 1.dp.toPx(),
                center = Offset(w * (0.04f + fx * 0.92f), h * 0.04f + fy * horizon * 0.78f)
            )
        }

        // Grid floor base wash
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    palette.primary.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                startY = horizon,
                endY = h
            ),
            topLeft = Offset(0f, horizon),
            size = Size(w, h - horizon)
        )

        // Horizontal perspective lines with accelerating spacing
        val rowCount = 11
        for (i in 1..rowCount) {
            val t = i / rowCount.toFloat()
            val y = horizon + (h - horizon) * (t * t)
            drawLine(
                color = palette.primary.copy(alpha = 0.10f + t * 0.18f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Vertical perspective lines converging on the vanishing point
        val colCount = 9
        for (i in -colCount..colCount) {
            val xBottom = w * 0.5f + i * (w / colCount)
            drawLine(
                color = palette.primary.copy(alpha = 0.10f),
                start = Offset(w * 0.5f, horizon),
                end = Offset(xBottom, h),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Bright horizon rule
        drawLine(
            color = palette.accent.copy(alpha = 0.55f),
            start = Offset(0f, horizon),
            end = Offset(w, horizon),
            strokeWidth = 1.8.dp.toPx()
        )
    }
}

@Composable
private fun TokyoSkylineBackdrop(
    palette: KaijuPalette,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val baseY = h * 0.78f
        val moonCenter = Offset(w * 0.79f, h * 0.20f)
        val moonRadius = min(w, h) * 0.072f

        // Crescent moon: lit disc with an offset background cutout
        drawCircle(
            color = palette.primary.copy(alpha = 0.16f),
            radius = moonRadius,
            center = moonCenter
        )
        drawCircle(
            color = palette.background,
            radius = moonRadius * 0.84f,
            center = Offset(moonCenter.x + moonRadius * 0.40f, moonCenter.y - moonRadius * 0.18f)
        )
        drawCircle(
            color = palette.primary.copy(alpha = 0.38f),
            radius = moonRadius,
            center = moonCenter,
            style = Stroke(width = 1.2.dp.toPx())
        )

        // Minimalist 1-bit skyline blocks
        val lefts = floatArrayOf(
            0.02f, 0.11f, 0.19f, 0.28f, 0.36f, 0.45f,
            0.54f, 0.62f, 0.71f, 0.80f, 0.89f
        )
        val widths = floatArrayOf(
            0.08f, 0.07f, 0.10f, 0.06f, 0.08f, 0.07f,
            0.09f, 0.06f, 0.08f, 0.07f, 0.09f
        )
        val heights = floatArrayOf(
            0.24f, 0.34f, 0.20f, 0.42f, 0.28f, 0.37f,
            0.23f, 0.45f, 0.31f, 0.26f, 0.36f
        )

        val outline = palette.primary.copy(alpha = 0.38f)
        val fill = palette.primary.copy(alpha = 0.07f)
        val strokePx = 1.2.dp.toPx()
        val cell = 5.dp.toPx()
        val margin = 4.dp.toPx()

        for (b in lefts.indices) {
            val left = w * lefts[b]
            val bw = w * widths[b]
            val builderTop = baseY - h * heights[b]
            val bh = baseY - builderTop

            drawRect(
                color = fill,
                topLeft = Offset(left, builderTop),
                size = Size(bw, bh)
            )
            drawRect(
                color = outline,
                topLeft = Offset(left, builderTop),
                size = Size(bw, bh),
                style = Stroke(width = strokePx)
            )

            val cols = ((bw - margin * 2f) / cell).toInt().coerceAtLeast(0)
            val rows = ((bh - margin * 2f) / cell).toInt().coerceAtLeast(0)
            for (c in 0 until cols) {
                for (r in 0 until rows) {
                    if ((c * 7 + r * 13 + b * 5) % 5 < 2) {
                        drawRect(
                            color = palette.accent.copy(alpha = 0.55f),
                            topLeft = Offset(
                                left + margin + c * cell + cell * 0.22f,
                                builderTop + margin + r * cell + cell * 0.22f
                            ),
                            size = Size(cell * 0.52f, cell * 0.52f)
                        )
                    }
                }
            }
        }

        // Ground rule + reflection hints
        drawLine(
            color = palette.primary.copy(alpha = 0.42f),
            start = Offset(0f, baseY),
            end = Offset(w, baseY),
            strokeWidth = 1.4.dp.toPx()
        )
        drawLine(
            color = palette.accent.copy(alpha = 0.20f),
            start = Offset(0f, baseY + 5.dp.toPx()),
            end = Offset(w, baseY + 5.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        for (i in 0 until 14) {
            val x = w * (0.04f + i * 0.07f)
            drawLine(
                color = palette.primary.copy(alpha = 0.10f),
                start = Offset(x, baseY + 10.dp.toPx()),
                end = Offset(x, h),
                strokeWidth = 1.dp.toPx()
            )
        }
    }
}

@Composable
private fun DitherMoonBackdrop(
    palette: KaijuPalette,
    modifier: Modifier = Modifier
) {
    val dashRing = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val minDim = min(w, h)
        val moonCenter = Offset(w * 0.5f, h * 0.34f)
        val moonRadius = minDim * 0.26f
        val moonPath = Path().apply {
            addOval(
                Rect(
                    left = moonCenter.x - moonRadius,
                    top = moonCenter.y - moonRadius,
                    right = moonCenter.x + moonRadius,
                    bottom = moonCenter.y + moonRadius
                )
            )
        }

        // Moon base wash and tactical orbit ring
        drawCircle(
            color = palette.primary.copy(alpha = 0.10f),
            radius = moonRadius,
            center = moonCenter
        )
        drawCircle(
            color = palette.primary.copy(alpha = 0.40f),
            radius = moonRadius,
            center = moonCenter,
            style = Stroke(width = 1.5.dp.toPx())
        )
        drawCircle(
            color = palette.accent.copy(alpha = 0.24f),
            radius = moonRadius * 1.12f,
            center = moonCenter,
            style = Stroke(width = 1.dp.toPx(), pathEffect = dashRing)
        )

        // Halftone dithered moon: dot size grows toward the lower limb
        val step = 5.dp.toPx()
        clipPath(moonPath) {
            var y = moonCenter.y - moonRadius
            var row = 0
            while (y <= moonCenter.y + moonRadius) {
                val t = ((y - (moonCenter.y - moonRadius)) / (2f * moonRadius)).coerceIn(0f, 1f)
                val dotRadius = (0.7f + t * 2.1f).dp.toPx()
                var x = moonCenter.x - moonRadius
                var col = 0
                while (x <= moonCenter.x + moonRadius) {
                    if ((col + row) % 2 == 0) {
                        drawCircle(
                            color = palette.accent.copy(alpha = 0.28f + t * 0.24f),
                            radius = dotRadius,
                            center = Offset(x, y)
                        )
                    }
                    x += step
                    col++
                }
                y += step
                row++
            }
        }

        // Crisp horizontal ocean lines under the moon
        val oceanTop = h * 0.64f
        val lineCount = 18
        for (i in 0 until lineCount) {
            val t = i / (lineCount - 1f)
            val y = oceanTop + t * (h - oceanTop)
            val inset = w * (0.03f + (i % 3) * 0.025f)
            drawLine(
                color = if (i % 4 == 0) {
                    palette.accent.copy(alpha = 0.16f + t * 0.12f)
                } else {
                    palette.primary.copy(alpha = 0.08f + t * 0.14f)
                },
                start = Offset(inset, y),
                end = Offset(w - inset, y),
                strokeWidth = (1f + t * 1.4f).dp.toPx()
            )
        }
    }
}

@Composable
private fun CrtMonitorBackdrop(
    palette: KaijuPalette,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val bodyLeft = w * 0.08f
        val bodyTop = h * 0.25f
        val bodyWidth = w * 0.84f
        val bodyHeight = h * 0.34f
        val neck = Offset(w * 0.5f, bodyTop)

        // Rabbit-ear antennas
        val antennaColor = palette.primary.copy(alpha = 0.35f)
        val antennaStroke = 1.6.dp.toPx()
        val leftTip = Offset(w * 0.29f, h * 0.10f)
        val rightTip = Offset(w * 0.71f, h * 0.10f)
        drawLine(
            color = antennaColor,
            start = neck,
            end = leftTip,
            strokeWidth = antennaStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = antennaColor,
            start = neck,
            end = rightTip,
            strokeWidth = antennaStroke,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = palette.accent.copy(alpha = 0.50f),
            radius = 2.4.dp.toPx(),
            center = leftTip
        )
        drawCircle(
            color = palette.accent.copy(alpha = 0.50f),
            radius = 2.4.dp.toPx(),
            center = rightTip
        )

        // Chassis body
        drawRoundRect(
            color = palette.surface.copy(alpha = 0.28f),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawRoundRect(
            color = palette.primary.copy(alpha = 0.40f),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )

        // Recessed screen glass
        val screenLeft = bodyLeft + bodyWidth * 0.06f
        val screenTop = bodyTop + bodyHeight * 0.13f
        val screenWidth = bodyWidth * 0.74f
        val screenHeight = bodyHeight * 0.72f
        drawRect(
            color = palette.background.copy(alpha = 0.55f),
            topLeft = Offset(screenLeft, screenTop),
            size = Size(screenWidth, screenHeight)
        )
        drawRect(
            color = palette.primary.copy(alpha = 0.35f),
            topLeft = Offset(screenLeft, screenTop),
            size = Size(screenWidth, screenHeight),
            style = Stroke(width = 1.2.dp.toPx())
        )

        // Dithered test-pattern screen bars
        clipRect(
            left = screenLeft,
            top = screenTop,
            right = screenLeft + screenWidth,
            bottom = screenTop + screenHeight
        ) {
            val barCount = 16
            for (i in 0 until barCount) {
                val t = i / barCount.toFloat()
                val barTop = screenTop + screenHeight * t
                val barColor = if (i % 2 == 0) palette.primary else palette.accent
                drawRect(
                    color = barColor.copy(alpha = 0.08f + (i % 3) * 0.045f),
                    topLeft = Offset(screenLeft + 2.dp.toPx(), barTop + 1.dp.toPx()),
                    size = Size(screenWidth - 4.dp.toPx(), screenHeight / barCount * 0.55f)
                )
            }
        }

        // Right control column: knobs + speaker grille
        val panelX = screenLeft + screenWidth + bodyWidth * 0.065f
        val knobRadius = 5.5.dp.toPx()
        drawCircle(
            color = palette.accent.copy(alpha = 0.42f),
            radius = knobRadius,
            center = Offset(panelX, bodyTop + bodyHeight * 0.30f),
            style = Stroke(width = 1.3.dp.toPx())
        )
        drawCircle(
            color = palette.primary.copy(alpha = 0.32f),
            radius = knobRadius,
            center = Offset(panelX, bodyTop + bodyHeight * 0.54f),
            style = Stroke(width = 1.3.dp.toPx())
        )
        for (i in 0 until 4) {
            val y = bodyTop + bodyHeight * (0.70f + i * 0.055f)
            drawLine(
                color = palette.primary.copy(alpha = 0.22f),
                start = Offset(panelX - knobRadius, y),
                end = Offset(panelX + knobRadius, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Stand base
        drawLine(
            color = palette.primary.copy(alpha = 0.28f),
            start = Offset(w * 0.5f, bodyTop + bodyHeight),
            end = Offset(w * 0.5f, h * 0.64f),
            strokeWidth = 2.dp.toPx()
        )
        drawLine(
            color = palette.primary.copy(alpha = 0.28f),
            start = Offset(w * 0.42f, h * 0.64f),
            end = Offset(w * 0.58f, h * 0.64f),
            strokeWidth = 2.dp.toPx()
        )
    }
}

@Composable
private fun WireframeGlobeBackdrop(
    palette: KaijuPalette,
    modifier: Modifier = Modifier
) {
    val dashRing = remember { PathEffect.dashPathEffect(floatArrayOf(7f, 9f), 0f) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.43f)
        val radius = min(w, h) * 0.31f
        val globePath = Path().apply {
            addOval(
                Rect(
                    left = center.x - radius,
                    top = center.y - radius,
                    right = center.x + radius,
                    bottom = center.y + radius
                )
            )
        }

        // Tactical ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to palette.accent.copy(alpha = 0.10f),
                    0.60f to palette.primary.copy(alpha = 0.04f),
                    1.0f to Color.Transparent
                ),
                center = center,
                radius = radius * 1.45f
            ),
            radius = radius * 1.45f,
            center = center
        )

        // Subtle global crosshairs
        drawLine(
            color = palette.primary.copy(alpha = 0.07f),
            start = Offset(center.x, 0f),
            end = Offset(center.x, h),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = palette.primary.copy(alpha = 0.07f),
            start = Offset(0f, center.y),
            end = Offset(w, center.y),
            strokeWidth = 1.dp.toPx()
        )

        drawCircle(
            color = palette.primary.copy(alpha = 0.12f),
            radius = radius,
            center = center
        )

        // Latitude / longitude wireframe
        clipPath(globePath) {
            val latitudes = floatArrayOf(-0.66f, -0.33f, 0f, 0.33f, 0.66f)
            for (lat in latitudes) {
                val y = center.y + lat * radius
                val rx = radius * sqrt((1f - lat * lat).coerceAtLeast(0f))
                val ry = rx * 0.20f
                val isEquator = lat == 0f
                drawOval(
                    color = if (isEquator) {
                        palette.accent.copy(alpha = 0.38f)
                    } else {
                        palette.primary.copy(alpha = 0.18f)
                    },
                    topLeft = Offset(center.x - rx, y - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = if (isEquator) 1.4.dp.toPx() else 1.dp.toPx())
                )
            }

            val meridianCount = 3
            for (i in -meridianCount..meridianCount) {
                if (i == 0) {
                    drawLine(
                        color = palette.primary.copy(alpha = 0.28f),
                        start = Offset(center.x, center.y - radius),
                        end = Offset(center.x, center.y + radius),
                        strokeWidth = 1.2.dp.toPx()
                    )
                } else {
                    val fraction = abs(i) / meridianCount.toFloat()
                    val rx = radius * fraction
                    drawOval(
                        color = palette.primary.copy(alpha = 0.18f),
                        topLeft = Offset(center.x - rx, center.y - radius),
                        size = Size(rx * 2f, radius * 2f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }

            // Tactical contact nodes
            drawCircle(
                color = palette.accent.copy(alpha = 0.55f),
                radius = 2.2.dp.toPx(),
                center = Offset(center.x + radius * 0.42f, center.y - radius * 0.18f)
            )
            drawCircle(
                color = palette.primary.copy(alpha = 0.45f),
                radius = 1.8.dp.toPx(),
                center = Offset(center.x - radius * 0.55f, center.y + radius * 0.22f)
            )
        }

        // Outer limb, orbit ring and degree ticks
        drawCircle(
            color = palette.primary.copy(alpha = 0.38f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.5.dp.toPx())
        )
        drawCircle(
            color = palette.accent.copy(alpha = 0.22f),
            radius = radius * 1.12f,
            center = center,
            style = Stroke(width = 1.dp.toPx(), pathEffect = dashRing)
        )
        val tickLen = 5.dp.toPx()
        for (deg in 0 until 360 step 45) {
            val rad = deg * PI / 180.0
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            drawLine(
                color = palette.accent.copy(alpha = 0.20f),
                start = Offset(
                    center.x + cosA * (radius * 1.12f - tickLen * 0.5f),
                    center.y + sinA * (radius * 1.12f - tickLen * 0.5f)
                ),
                end = Offset(
                    center.x + cosA * (radius * 1.12f + tickLen * 0.5f),
                    center.y + sinA * (radius * 1.12f + tickLen * 0.5f)
                ),
                strokeWidth = 1.dp.toPx()
            )
        }
    }
}
