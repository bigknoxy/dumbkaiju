package io.github.bigknoxy.dumbkaiju.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class KaijuEmblem(
    val code: String,
    val displayName: String
) {
    ALPHA_TITAN("TITAN-01", "ATOMIC SAURIAN"),
    SOLAR_SERAPH("TITAN-02", "LUMINOUS WING"),
    TOXIC_SLUDGE("TITAN-03", "SMOG ENTITY"),
    CYBER_TITAN("TITAN-04", "MECHA-UNIT"),
    TRI_HYDRA("TITAN-05", "GOLDEN HYDRA"),
    MAGMA_RAPTOR("TITAN-06", "VOLCANIC WING"),
    APEX_PRIMATE("TITAN-07", "SKULL TITAN"),
    CRYSTAL_TITAN("TITAN-08", "ASTRO CRYSTAL"),
    PRISM_CHICKEN("TITAN-09", "PRISM SHRIEK")
}

/**
 * Lightweight, zero-bitmap vector Kaiju Guardian emblem that adapts to the active
 * KaijuThemeMode and supports a 900ms tap-to-roar animation:
 * expanding concentric shockwave rings, dorsal/accent flash, subtle horizontal
 * micro-shake, and radial energy burst.
 */
@Composable
fun KaijuCrestEmblem(
    themeMode: KaijuThemeMode,
    emblem: KaijuEmblem = KaijuEmblem.ALPHA_TITAN,
    isRoaring: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val palette = LocalKaijuPalette.current
    val primary = palette.primary
    val accent = palette.accent
    val bg = palette.background

    val roarProgress = remember { Animatable(0f) }
    val shakeOffsetPx = remember { Animatable(0f) }

    LaunchedEffect(isRoaring) {
        if (isRoaring) {
            roarProgress.snapTo(0f)
            shakeOffsetPx.snapTo(0f)
            val progressJob = launch {
                roarProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 900, easing = LinearEasing)
                )
            }
            val shakeJob = launch {
                val amplitudes = listOf(8f, -8f, 7f, -7f, 5.5f, -5.5f, 4f, -4f, 2.5f, -2.5f, 1.5f, -1.5f, 0f)
                for (amp in amplitudes) {
                    shakeOffsetPx.animateTo(
                        targetValue = amp,
                        animationSpec = tween(durationMillis = 55, easing = LinearEasing)
                    )
                }
            }
            progressJob.join()
            shakeJob.join()
        } else {
            roarProgress.snapTo(0f)
            shakeOffsetPx.snapTo(0f)
        }
    }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { translationX = shakeOffsetPx.value }
            .then(clickModifier)
    ) {
        val w = this.size.width
        val h = this.size.height
        val progress = roarProgress.value

        val flashPulse = if (progress > 0f) {
            abs(sin(progress * PI * 3.0)).toFloat()
        } else {
            0f
        }
        val activeAccent = if (progress > 0f) {
            lerp(accent, Color.White, flashPulse * 0.65f)
        } else {
            accent
        }

        if (progress > 0f) {
            drawRoarShockwaves(w, h, progress, activeAccent)
        }

        if (themeMode == KaijuThemeMode.PIXEL_8BIT) {
            drawPixelGuardian(emblem, w, h, primary, activeAccent, bg)
        } else {
            drawTacticalGuardian(emblem, w, h, primary, activeAccent, bg, progress)
        }

        if (progress > 0f) {
            drawRoarEnergyBurst(w, h, progress, activeAccent)
        }
    }
}

private fun DrawScope.drawRoarShockwaves(
    w: Float,
    h: Float,
    progress: Float,
    accent: Color
) {
    val center = Offset(w * 0.5f, h * 0.5f)

    // Primary expanding shockwave ring
    val radius1 = w * (0.34f + progress * 0.42f)
    val alpha1 = ((1f - progress) * 0.9f).coerceIn(0f, 1f)
    drawCircle(
        color = accent.copy(alpha = alpha1),
        radius = radius1,
        center = center,
        style = Stroke(width = w * (0.045f * (1f - progress * 0.5f)))
    )

    // Secondary delayed concentric shockwave ring
    if (progress > 0.22f) {
        val p2 = ((progress - 0.22f) / 0.78f).coerceIn(0f, 1f)
        val radius2 = w * (0.28f + p2 * 0.44f)
        val alpha2 = ((1f - p2) * 0.75f).coerceIn(0f, 1f)
        drawCircle(
            color = accent.copy(alpha = alpha2),
            radius = radius2,
            center = center,
            style = Stroke(width = w * (0.032f * (1f - p2 * 0.4f)))
        )
    }
}

private fun DrawScope.drawRoarEnergyBurst(
    w: Float,
    h: Float,
    progress: Float,
    accent: Color
) {
    val burstEnvelope = sin(progress * PI).toFloat().coerceIn(0f, 1f)
    if (burstEnvelope <= 0.02f) return

    val cx = w * 0.5f
    val cy = h * 0.5f
    val rayCount = 8
    val innerR = w * (0.36f + progress * 0.08f)
    val outerR = w * (0.48f + progress * 0.22f)

    for (i in 0 until rayCount) {
        val angleRad = (i * (360.0 / rayCount) + 22.5) * PI / 180.0
        val start = Offset(
            x = cx + (cos(angleRad) * innerR).toFloat(),
            y = cy + (sin(angleRad) * innerR).toFloat()
        )
        val end = Offset(
            x = cx + (cos(angleRad) * outerR).toFloat(),
            y = cy + (sin(angleRad) * outerR).toFloat()
        )
        drawLine(
            color = accent.copy(alpha = burstEnvelope * 0.85f),
            start = start,
            end = end,
            strokeWidth = w * 0.03f,
            cap = StrokeCap.Square
        )
    }
}

private fun DrawScope.drawTacticalGuardian(
    emblem: KaijuEmblem,
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    roarProgress: Float
) {
    val center = Offset(w * 0.5f, h * 0.5f)
    val roarEnvelope = if (roarProgress > 0f) {
        sin(roarProgress * PI).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    // Vibrant radial energy aura behind the silhouette (intensifies during roar)
    val auraRadius = w * (0.49f + roarEnvelope * 0.07f)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to accent.copy(alpha = (0.28f + roarEnvelope * 0.26f).coerceIn(0f, 1f)),
                0.55f to primary.copy(alpha = (0.12f + roarEnvelope * 0.14f).coerceIn(0f, 1f)),
                1.0f to Color.Transparent
            ),
            center = center,
            radius = auraRadius
        ),
        radius = auraRadius,
        center = center
    )

    // Double-ring glow on outer tactical radar circle + inner hairline ring
    val outerRadius = w * 0.47f
    drawCircle(
        color = primary.copy(alpha = 0.14f + roarEnvelope * 0.18f),
        radius = outerRadius,
        center = center,
        style = Stroke(width = w * 0.055f)
    )
    drawCircle(
        color = primary.copy(alpha = if (roarProgress > 0f) 0.72f else 0.42f),
        radius = outerRadius,
        center = center,
        style = Stroke(width = w * 0.02f)
    )
    drawCircle(
        color = primary.copy(alpha = if (roarProgress > 0f) 0.36f else 0.18f),
        radius = w * 0.425f,
        center = center,
        style = Stroke(width = w * 0.01f)
    )

    // Crisp N/S/E/W tactical radar crosshair ticks
    val tickInner = w * 0.40f
    val tickOuter = w * 0.495f
    val tickColor = primary.copy(alpha = if (roarProgress > 0f) 0.90f else 0.65f)
    val tickAccent = accent.copy(alpha = if (roarProgress > 0f) 0.95f else 0.70f)
    for (dir in 0 until 4) {
        val angleRad = dir * (PI / 2.0)
        val cosA = cos(angleRad).toFloat()
        val sinA = sin(angleRad).toFloat()
        drawLine(
            color = tickColor,
            start = Offset(center.x + cosA * tickInner, center.y + sinA * tickInner),
            end = Offset(center.x + cosA * tickOuter, center.y + sinA * tickOuter),
            strokeWidth = w * 0.022f,
            cap = StrokeCap.Square
        )
        drawLine(
            color = tickAccent,
            start = Offset(center.x + cosA * (w * 0.455f), center.y + sinA * (w * 0.455f)),
            end = Offset(center.x + cosA * tickOuter, center.y + sinA * tickOuter),
            strokeWidth = w * 0.014f,
            cap = StrokeCap.Square
        )
    }

    val rimHighlight = lerp(primary, Color.White, 0.45f)
    val coreGlow = lerp(accent, Color.White, 0.55f)

    when (emblem) {
        KaijuEmblem.ALPHA_TITAN -> drawAlphaTitan(w, h, primary, accent, bg, rimHighlight, coreGlow, roarProgress)
        KaijuEmblem.SOLAR_SERAPH -> drawSolarSeraph(w, h, primary, accent, bg, rimHighlight, coreGlow)
        KaijuEmblem.TOXIC_SLUDGE -> drawToxicSludge(w, h, primary, accent, bg, rimHighlight, coreGlow)
        KaijuEmblem.CYBER_TITAN -> drawCyberTitan(w, h, primary, accent, bg, rimHighlight, coreGlow)
        KaijuEmblem.TRI_HYDRA -> drawTriHydra(w, h, primary, accent, bg, rimHighlight, coreGlow)
        KaijuEmblem.MAGMA_RAPTOR -> drawMagmaRaptor(w, h, primary, accent, bg, rimHighlight, coreGlow)
        KaijuEmblem.APEX_PRIMATE -> drawApexPrimate(w, h, primary, accent, bg, rimHighlight, coreGlow)
        KaijuEmblem.CRYSTAL_TITAN -> drawCrystalTitan(w, h, primary, accent, bg, rimHighlight, coreGlow)
        KaijuEmblem.PRISM_CHICKEN -> drawPrismChicken(w, h, primary, accent, bg, rimHighlight, coreGlow)
    }
}

private fun DrawScope.drawPathWithRim(
    path: Path,
    fillColor: Color,
    rimColor: Color,
    rimWidth: Float
) {
    drawPath(path = path, color = fillColor)
    drawPath(
        path = path,
        color = rimColor,
        style = Stroke(width = rimWidth, join = StrokeJoin.Miter)
    )
}

private fun DrawScope.drawGlowingCircle(
    center: Offset,
    socketRadius: Float,
    irisRadius: Float,
    bg: Color,
    accent: Color,
    coreGlow: Color
) {
    drawCircle(color = bg, radius = socketRadius, center = center)
    drawCircle(color = accent, radius = irisRadius, center = center)
    drawCircle(color = coreGlow, radius = irisRadius * 0.52f, center = center)
}

private fun DrawScope.drawGlowingRectEye(
    topLeft: Offset,
    size: Size,
    bg: Color,
    accent: Color,
    coreGlow: Color
) {
    drawRect(color = bg, topLeft = topLeft, size = size)
    val padX = size.width * 0.14f
    val padY = size.height * 0.20f
    drawRect(
        color = accent,
        topLeft = Offset(topLeft.x + padX, topLeft.y + padY),
        size = Size(size.width - padX * 2f, size.height - padY * 2f)
    )
    val corePadX = size.width * 0.28f
    val corePadY = size.height * 0.34f
    drawRect(
        color = coreGlow,
        topLeft = Offset(topLeft.x + corePadX, topLeft.y + corePadY),
        size = Size(size.width - corePadX * 2f, size.height - corePadY * 2f)
    )
}

private fun DrawScope.drawAlphaTitan(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color,
    roarProgress: Float
) {
    val fins = Path().apply {
        moveTo(w * 0.34f, h * 0.28f)
        lineTo(w * 0.22f, h * 0.14f)
        lineTo(w * 0.42f, h * 0.22f)
        close()
        moveTo(w * 0.28f, h * 0.46f)
        lineTo(w * 0.13f, h * 0.36f)
        lineTo(w * 0.33f, h * 0.37f)
        close()
        moveTo(w * 0.24f, h * 0.64f)
        lineTo(w * 0.10f, h * 0.58f)
        lineTo(w * 0.29f, h * 0.54f)
        close()
    }
    // Outer dorsal glow halo + vivid dorsal plates + glowing inner spines
    drawPath(
        path = fins,
        color = accent.copy(alpha = 0.35f),
        style = Stroke(width = w * 0.032f, join = StrokeJoin.Miter)
    )
    drawPath(path = fins, color = accent)
    val finCores = Path().apply {
        moveTo(w * 0.35f, h * 0.26f)
        lineTo(w * 0.25f, h * 0.17f)
        lineTo(w * 0.39f, h * 0.22f)
        close()
        moveTo(w * 0.28f, h * 0.43f)
        lineTo(w * 0.17f, h * 0.375f)
        lineTo(w * 0.31f, h * 0.39f)
        close()
        moveTo(w * 0.24f, h * 0.61f)
        lineTo(w * 0.14f, h * 0.58f)
        lineTo(w * 0.27f, h * 0.56f)
        close()
    }
    drawPath(path = finCores, color = coreGlow)

    val body = Path().apply {
        moveTo(w * 0.26f, h * 0.86f)
        lineTo(w * 0.30f, h * 0.48f)
        lineTo(w * 0.36f, h * 0.26f)
        lineTo(w * 0.52f, h * 0.20f)
        lineTo(w * 0.78f, h * 0.26f)
        lineTo(w * 0.84f, h * 0.36f)
        lineTo(w * 0.60f, h * 0.40f)
        lineTo(w * 0.78f, h * 0.48f)
        lineTo(w * 0.74f, h * 0.56f)
        lineTo(w * 0.54f, h * 0.54f)
        lineTo(w * 0.62f, h * 0.86f)
        close()
    }
    drawPathWithRim(body, primary, rimHighlight.copy(alpha = 0.88f), w * 0.018f)

    // Neck gill vents for crisp tactical definition
    for (i in 0..2) {
        val y = h * (0.58f + i * 0.065f)
        drawLine(
            color = bg,
            start = Offset(w * 0.40f, y),
            end = Offset(w * 0.47f, y + h * 0.02f),
            strokeWidth = w * 0.018f
        )
    }

    drawGlowingRectEye(
        topLeft = Offset(w * 0.54f, h * 0.27f),
        size = Size(w * 0.095f, h * 0.06f),
        bg = bg,
        accent = accent,
        coreGlow = coreGlow
    )

    if (roarProgress > 0f) {
        val beamAlpha = sin(roarProgress * PI).toFloat().coerceIn(0f, 1f)
        val beam = Path().apply {
            moveTo(w * 0.64f, h * 0.41f)
            lineTo(w * 0.94f, h * 0.34f)
            lineTo(w * 0.94f, h * 0.50f)
            close()
        }
        drawPath(path = beam, color = accent.copy(alpha = beamAlpha * 0.75f))
        val beamCore = Path().apply {
            moveTo(w * 0.64f, h * 0.41f)
            lineTo(w * 0.92f, h * 0.38f)
            lineTo(w * 0.92f, h * 0.46f)
            close()
        }
        drawPath(path = beamCore, color = coreGlow.copy(alpha = beamAlpha * 0.92f))
    }
}

private fun DrawScope.drawSolarSeraph(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color
) {
    // Symmetrical twin-winged moth guardian
    val leftWing = Path().apply {
        moveTo(w * 0.46f, h * 0.36f)
        lineTo(w * 0.14f, h * 0.20f)
        lineTo(w * 0.10f, h * 0.46f)
        lineTo(w * 0.28f, h * 0.56f)
        lineTo(w * 0.18f, h * 0.74f)
        lineTo(w * 0.40f, h * 0.68f)
        lineTo(w * 0.46f, h * 0.58f)
        close()
    }
    val rightWing = Path().apply {
        moveTo(w * 0.54f, h * 0.36f)
        lineTo(w * 0.86f, h * 0.20f)
        lineTo(w * 0.90f, h * 0.46f)
        lineTo(w * 0.72f, h * 0.56f)
        lineTo(w * 0.82f, h * 0.74f)
        lineTo(w * 0.60f, h * 0.68f)
        lineTo(w * 0.54f, h * 0.58f)
        close()
    }
    val rimWidth = w * 0.017f
    drawPathWithRim(leftWing, primary, rimHighlight.copy(alpha = 0.85f), rimWidth)
    drawPathWithRim(rightWing, primary, rimHighlight.copy(alpha = 0.85f), rimWidth)

    // Luminous solar wing vein arcs
    drawLine(
        color = accent,
        start = Offset(w * 0.42f, h * 0.40f),
        end = Offset(w * 0.17f, h * 0.25f),
        strokeWidth = w * 0.022f
    )
    drawLine(
        color = coreGlow,
        start = Offset(w * 0.42f, h * 0.40f),
        end = Offset(w * 0.19f, h * 0.26f),
        strokeWidth = w * 0.01f
    )
    drawLine(
        color = accent,
        start = Offset(w * 0.58f, h * 0.40f),
        end = Offset(w * 0.83f, h * 0.25f),
        strokeWidth = w * 0.022f
    )
    drawLine(
        color = coreGlow,
        start = Offset(w * 0.58f, h * 0.40f),
        end = Offset(w * 0.81f, h * 0.26f),
        strokeWidth = w * 0.01f
    )

    // Feathery antennae with glowing tips
    drawLine(
        color = accent,
        start = Offset(w * 0.46f, h * 0.28f),
        end = Offset(w * 0.36f, h * 0.14f),
        strokeWidth = w * 0.03f
    )
    drawLine(
        color = coreGlow,
        start = Offset(w * 0.46f, h * 0.28f),
        end = Offset(w * 0.36f, h * 0.14f),
        strokeWidth = w * 0.012f
    )
    drawLine(
        color = accent,
        start = Offset(w * 0.54f, h * 0.28f),
        end = Offset(w * 0.64f, h * 0.14f),
        strokeWidth = w * 0.03f
    )
    drawLine(
        color = coreGlow,
        start = Offset(w * 0.54f, h * 0.28f),
        end = Offset(w * 0.64f, h * 0.14f),
        strokeWidth = w * 0.012f
    )
    drawCircle(color = coreGlow, radius = w * 0.02f, center = Offset(w * 0.36f, h * 0.14f))
    drawCircle(color = coreGlow, radius = w * 0.02f, center = Offset(w * 0.64f, h * 0.14f))

    // Central thorax & abdomen
    val body = Path().apply {
        moveTo(w * 0.50f, h * 0.24f)
        lineTo(w * 0.58f, h * 0.38f)
        lineTo(w * 0.54f, h * 0.80f)
        lineTo(w * 0.50f, h * 0.86f)
        lineTo(w * 0.46f, h * 0.80f)
        lineTo(w * 0.42f, h * 0.38f)
        close()
    }
    drawPathWithRim(body, primary, rimHighlight.copy(alpha = 0.90f), rimWidth)

    // Glowing wing eye-spots
    drawGlowingCircle(
        center = Offset(w * 0.26f, h * 0.38f),
        socketRadius = w * 0.075f,
        irisRadius = w * 0.048f,
        bg = bg,
        accent = accent,
        coreGlow = coreGlow
    )
    drawGlowingCircle(
        center = Offset(w * 0.74f, h * 0.38f),
        socketRadius = w * 0.075f,
        irisRadius = w * 0.048f,
        bg = bg,
        accent = accent,
        coreGlow = coreGlow
    )

    // Glowing thorax core
    drawGlowingCircle(
        center = Offset(w * 0.50f, h * 0.44f),
        socketRadius = w * 0.048f,
        irisRadius = w * 0.032f,
        bg = bg,
        accent = accent,
        coreGlow = coreGlow
    )
}

private fun DrawScope.drawToxicSludge(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color
) {
    val rimWidth = w * 0.018f
    val shadowTone = lerp(primary, bg, 0.42f)

    // 1. Tall rounded-dome melting silhouette with heavy dripping shoulders & stalactite base
    val sludgeBody = Path().apply {
        moveTo(w * 0.50f, h * 0.12f)
        // Right dome & wide brow
        cubicTo(
            w * 0.67f, h * 0.12f,
            w * 0.77f, h * 0.22f,
            w * 0.79f, h * 0.36f
        )
        // Right melting cheek into outstretched heavy shoulder/arm
        cubicTo(
            w * 0.82f, h * 0.47f,
            w * 0.89f, h * 0.52f,
            w * 0.89f, h * 0.62f
        )
        // Layered stalactite dripping tendrils across base (right to left)
        lineTo(w * 0.87f, h * 0.76f)
        lineTo(w * 0.82f, h * 0.65f)
        lineTo(w * 0.76f, h * 0.84f)
        lineTo(w * 0.70f, h * 0.67f)
        lineTo(w * 0.63f, h * 0.88f)
        lineTo(w * 0.57f, h * 0.70f)
        lineTo(w * 0.50f, h * 0.91f)
        lineTo(w * 0.43f, h * 0.70f)
        lineTo(w * 0.37f, h * 0.88f)
        lineTo(w * 0.30f, h * 0.67f)
        lineTo(w * 0.24f, h * 0.84f)
        lineTo(w * 0.18f, h * 0.65f)
        lineTo(w * 0.13f, h * 0.76f)
        lineTo(w * 0.11f, h * 0.62f)
        // Left outstretched heavy shoulder/arm back up to wide brow & tall dome
        cubicTo(
            w * 0.11f, h * 0.52f,
            w * 0.18f, h * 0.47f,
            w * 0.21f, h * 0.36f
        )
        cubicTo(
            w * 0.23f, h * 0.22f,
            w * 0.33f, h * 0.12f,
            w * 0.50f, h * 0.12f
        )
        close()
    }
    drawPathWithRim(sludgeBody, primary, rimHighlight.copy(alpha = 0.90f), rimWidth)

    // 2. Layered oozing sludge folds & cheeks (for sculpted melting mass depth)
    val oozingCheekL = Path().apply {
        moveTo(w * 0.17f, h * 0.54f)
        quadraticTo(w * 0.24f, h * 0.60f, w * 0.32f, h * 0.58f)
        lineTo(w * 0.27f, h * 0.71f)
        lineTo(w * 0.22f, h * 0.61f)
        close()
    }
    val oozingCheekR = Path().apply {
        moveTo(w * 0.83f, h * 0.54f)
        quadraticTo(w * 0.76f, h * 0.60f, w * 0.68f, h * 0.58f)
        lineTo(w * 0.73f, h * 0.71f)
        lineTo(w * 0.78f, h * 0.61f)
        close()
    }
    drawPath(path = oozingCheekL, color = shadowTone)
    drawPath(path = oozingCheekR, color = shadowTone)

    // Prominent vertical central ridge between the huge eyes
    val centralRidgeShadow = Path().apply {
        moveTo(w * 0.475f, h * 0.22f)
        lineTo(w * 0.525f, h * 0.22f)
        lineTo(w * 0.535f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.68f)
        lineTo(w * 0.465f, h * 0.60f)
        close()
    }
    drawPath(path = centralRidgeShadow, color = shadowTone)
    drawLine(
        color = rimHighlight.copy(alpha = 0.80f),
        start = Offset(w * 0.50f, h * 0.23f),
        end = Offset(w * 0.50f, h * 0.65f),
        strokeWidth = w * 0.014f,
        cap = StrokeCap.Round
    )

    // 3. Two HUGE vertical almond/oval eyes angled slightly inward + thick oozing eyelid ridges
    drawSmogAlmondEye(
        center = Offset(w * 0.345f, h * 0.435f),
        eyeW = w * 0.165f,
        eyeH = h * 0.255f,
        angleDeg = -11f,
        primary = primary,
        accent = accent,
        bg = bg,
        rimHighlight = rimHighlight,
        coreGlow = coreGlow
    )
    drawSmogAlmondEye(
        center = Offset(w * 0.655f, h * 0.435f),
        eyeW = w * 0.165f,
        eyeH = h * 0.255f,
        angleDeg = 11f,
        primary = primary,
        accent = accent,
        bg = bg,
        rimHighlight = rimHighlight,
        coreGlow = coreGlow
    )

    // 4. Lower jaw oozing folds + glowing toxic droplets & bubbles
    drawCircle(color = accent, radius = w * 0.025f, center = Offset(w * 0.50f, h * 0.72f))
    drawCircle(color = coreGlow, radius = w * 0.012f, center = Offset(w * 0.495f, h * 0.715f))

    drawCircle(color = accent, radius = w * 0.019f, center = Offset(w * 0.24f, h * 0.90f))
    drawCircle(color = coreGlow, radius = w * 0.009f, center = Offset(w * 0.236f, h * 0.896f))

    drawCircle(color = accent, radius = w * 0.022f, center = Offset(w * 0.50f, h * 0.955f))
    drawCircle(color = coreGlow, radius = w * 0.010f, center = Offset(w * 0.496f, h * 0.951f))

    drawCircle(color = accent, radius = w * 0.019f, center = Offset(w * 0.76f, h * 0.90f))
    drawCircle(color = coreGlow, radius = w * 0.009f, center = Offset(w * 0.756f, h * 0.896f))
}

private fun DrawScope.drawSmogAlmondEye(
    center: Offset,
    eyeW: Float,
    eyeH: Float,
    angleDeg: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color
) {
    val lidColor = lerp(primary, bg, 0.52f)
    val irisGlow = lerp(primary, Color.White, 0.55f)

    fun buildAlmond(halfW: Float, halfH: Float): Path = Path().apply {
        moveTo(center.x, center.y - halfH)
        cubicTo(
            center.x + halfW * 1.15f, center.y - halfH * 0.48f,
            center.x + halfW * 1.15f, center.y + halfH * 0.48f,
            center.x, center.y + halfH
        )
        cubicTo(
            center.x - halfW * 1.15f, center.y + halfH * 0.48f,
            center.x - halfW * 1.15f, center.y - halfH * 0.48f,
            center.x, center.y - halfH
        )
        close()
    }

    val halfW = eyeW * 0.5f
    val halfH = eyeH * 0.5f

    rotate(degrees = angleDeg, pivot = center) {
        // Thick oozing eyelid ridge & dark eye socket
        val outerRidge = buildAlmond(halfW * 1.18f, halfH * 1.12f)
        drawPath(path = outerRidge, color = lidColor)
        drawPath(
            path = outerRidge,
            color = rimHighlight.copy(alpha = 0.65f),
            style = Stroke(width = eyeW * 0.08f)
        )

        val socket = buildAlmond(halfW, halfH)
        drawPath(path = socket, color = bg)

        // Vibrant accent outer glow fill (crimson/amber)
        val accentFill = buildAlmond(halfW * 0.88f, halfH * 0.90f)
        drawPath(path = accentFill, color = accent)

        // Bright glowing inner iris
        val innerIris = buildAlmond(halfW * 0.52f, halfH * 0.60f)
        drawPath(path = innerIris, color = irisGlow)

        // Dark pinpoint pupil + subtle core glint
        val pupil = buildAlmond(halfW * 0.22f, halfH * 0.28f)
        drawPath(path = pupil, color = bg)
        drawCircle(
            color = coreGlow,
            radius = eyeW * 0.055f,
            center = Offset(center.x - halfW * 0.14f, center.y - halfH * 0.18f)
        )
    }
}

private fun DrawScope.drawCyberTitan(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color
) {
    val rimWidth = w * 0.017f

    // Angular shoulder missile pods with rim + glowing warheads
    drawRect(color = primary, topLeft = Offset(w * 0.14f, h * 0.42f), size = Size(w * 0.14f, h * 0.20f))
    drawRect(
        color = rimHighlight.copy(alpha = 0.85f),
        topLeft = Offset(w * 0.14f, h * 0.42f),
        size = Size(w * 0.14f, h * 0.20f),
        style = Stroke(width = rimWidth)
    )
    drawRect(color = primary, topLeft = Offset(w * 0.72f, h * 0.42f), size = Size(w * 0.14f, h * 0.20f))
    drawRect(
        color = rimHighlight.copy(alpha = 0.85f),
        topLeft = Offset(w * 0.72f, h * 0.42f),
        size = Size(w * 0.14f, h * 0.20f),
        style = Stroke(width = rimWidth)
    )
    drawGlowingRectEye(
        topLeft = Offset(w * 0.165f, h * 0.445f),
        size = Size(w * 0.09f, h * 0.06f),
        bg = bg,
        accent = accent,
        coreGlow = coreGlow
    )
    drawGlowingRectEye(
        topLeft = Offset(w * 0.745f, h * 0.445f),
        size = Size(w * 0.09f, h * 0.06f),
        bg = bg,
        accent = accent,
        coreGlow = coreGlow
    )

    // Angular armored cybernetic torso + head
    val mechaBody = Path().apply {
        moveTo(w * 0.32f, h * 0.86f)
        lineTo(w * 0.28f, h * 0.44f)
        lineTo(w * 0.36f, h * 0.36f)
        lineTo(w * 0.34f, h * 0.20f)
        lineTo(w * 0.44f, h * 0.14f)
        lineTo(w * 0.56f, h * 0.14f)
        lineTo(w * 0.66f, h * 0.20f)
        lineTo(w * 0.64f, h * 0.36f)
        lineTo(w * 0.72f, h * 0.44f)
        lineTo(w * 0.68f, h * 0.86f)
        close()
    }
    drawPathWithRim(mechaBody, primary, rimHighlight.copy(alpha = 0.90f), rimWidth)

    // Glowing optic visor with bright laser core line
    drawRect(color = bg, topLeft = Offset(w * 0.37f, h * 0.23f), size = Size(w * 0.26f, h * 0.07f))
    drawRect(color = accent, topLeft = Offset(w * 0.39f, h * 0.245f), size = Size(w * 0.22f, h * 0.04f))
    drawRect(color = coreGlow, topLeft = Offset(w * 0.41f, h * 0.256f), size = Size(w * 0.18f, h * 0.018f))

    // Chest reactor core vent
    drawGlowingRectEye(
        topLeft = Offset(w * 0.42f, h * 0.50f),
        size = Size(w * 0.16f, h * 0.12f),
        bg = bg,
        accent = accent,
        coreGlow = coreGlow
    )
}

private fun DrawScope.drawTriHydra(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color
) {
    val rimWidth = w * 0.017f

    // Broad fanned lightning dragon wings
    val wings = Path().apply {
        moveTo(w * 0.40f, h * 0.50f)
        lineTo(w * 0.10f, h * 0.28f)
        lineTo(w * 0.14f, h * 0.46f)
        lineTo(w * 0.10f, h * 0.58f)
        lineTo(w * 0.22f, h * 0.68f)
        lineTo(w * 0.42f, h * 0.66f)
        close()

        moveTo(w * 0.60f, h * 0.50f)
        lineTo(w * 0.90f, h * 0.28f)
        lineTo(w * 0.86f, h * 0.46f)
        lineTo(w * 0.90f, h * 0.58f)
        lineTo(w * 0.78f, h * 0.68f)
        lineTo(w * 0.58f, h * 0.66f)
        close()
    }
    drawPathWithRim(wings, primary, rimHighlight.copy(alpha = 0.85f), rimWidth)

    // Glowing wing lightning ribs
    drawLine(color = accent, start = Offset(w * 0.38f, h * 0.52f), end = Offset(w * 0.14f, h * 0.33f), strokeWidth = w * 0.02f)
    drawLine(color = coreGlow, start = Offset(w * 0.38f, h * 0.52f), end = Offset(w * 0.16f, h * 0.35f), strokeWidth = w * 0.009f)
    drawLine(color = accent, start = Offset(w * 0.62f, h * 0.52f), end = Offset(w * 0.86f, h * 0.33f), strokeWidth = w * 0.02f)
    drawLine(color = coreGlow, start = Offset(w * 0.62f, h * 0.52f), end = Offset(w * 0.84f, h * 0.35f), strokeWidth = w * 0.009f)

    // Central torso & three serpentine necks/heads
    val hydraBody = Path().apply {
        moveTo(w * 0.38f, h * 0.86f)
        lineTo(w * 0.40f, h * 0.54f)
        // Left neck & head
        lineTo(w * 0.24f, h * 0.34f)
        lineTo(w * 0.20f, h * 0.22f)
        lineTo(w * 0.30f, h * 0.20f)
        lineTo(w * 0.34f, h * 0.30f)
        lineTo(w * 0.44f, h * 0.46f)
        // Center neck & head
        lineTo(w * 0.45f, h * 0.20f)
        lineTo(w * 0.50f, h * 0.12f)
        lineTo(w * 0.55f, h * 0.20f)
        lineTo(w * 0.56f, h * 0.46f)
        // Right neck & head
        lineTo(w * 0.66f, h * 0.30f)
        lineTo(w * 0.70f, h * 0.20f)
        lineTo(w * 0.80f, h * 0.22f)
        lineTo(w * 0.76f, h * 0.34f)
        lineTo(w * 0.60f, h * 0.54f)
        lineTo(w * 0.62f, h * 0.86f)
        close()
    }
    drawPathWithRim(hydraBody, primary, rimHighlight.copy(alpha = 0.90f), rimWidth)

    // Glowing eyes on all 3 heads
    drawGlowingCircle(Offset(w * 0.26f, h * 0.25f), w * 0.032f, w * 0.022f, bg, accent, coreGlow)
    drawGlowingCircle(Offset(w * 0.50f, h * 0.21f), w * 0.035f, w * 0.024f, bg, accent, coreGlow)
    drawGlowingCircle(Offset(w * 0.74f, h * 0.25f), w * 0.032f, w * 0.022f, bg, accent, coreGlow)

    // Lightning crest on center head + chest arc core
    drawLine(
        color = accent,
        start = Offset(w * 0.50f, h * 0.12f),
        end = Offset(w * 0.50f, h * 0.055f),
        strokeWidth = w * 0.034f
    )
    drawLine(
        color = coreGlow,
        start = Offset(w * 0.50f, h * 0.12f),
        end = Offset(w * 0.50f, h * 0.055f),
        strokeWidth = w * 0.015f
    )
    drawGlowingCircle(Offset(w * 0.50f, h * 0.60f), w * 0.044f, w * 0.028f, bg, accent, coreGlow)
}

private fun DrawScope.drawMagmaRaptor(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color
) {
    val rimWidth = w * 0.017f

    // Swept volcanic pterosaur wings
    val wings = Path().apply {
        moveTo(w * 0.44f, h * 0.46f)
        lineTo(w * 0.10f, h * 0.22f)
        lineTo(w * 0.16f, h * 0.52f)
        lineTo(w * 0.36f, h * 0.62f)
        close()

        moveTo(w * 0.56f, h * 0.46f)
        lineTo(w * 0.90f, h * 0.22f)
        lineTo(w * 0.84f, h * 0.52f)
        lineTo(w * 0.64f, h * 0.62f)
        close()
    }
    drawPathWithRim(wings, primary, rimHighlight.copy(alpha = 0.85f), rimWidth)

    // Volcanic wing ridge accents with molten cores
    drawLine(color = accent, start = Offset(w * 0.13f, h * 0.25f), end = Offset(w * 0.38f, h * 0.48f), strokeWidth = w * 0.028f)
    drawLine(color = coreGlow, start = Offset(w * 0.14f, h * 0.26f), end = Offset(w * 0.37f, h * 0.47f), strokeWidth = w * 0.012f)
    drawLine(color = accent, start = Offset(w * 0.87f, h * 0.25f), end = Offset(w * 0.62f, h * 0.48f), strokeWidth = w * 0.028f)
    drawLine(color = coreGlow, start = Offset(w * 0.86f, h * 0.26f), end = Offset(w * 0.63f, h * 0.47f), strokeWidth = w * 0.012f)

    // Sharp crested pterosaur head & chest
    val torso = Path().apply {
        moveTo(w * 0.40f, h * 0.84f)
        lineTo(w * 0.42f, h * 0.44f)
        // Twin swept head crests
        lineTo(w * 0.30f, h * 0.14f)
        lineTo(w * 0.46f, h * 0.24f)
        lineTo(w * 0.54f, h * 0.14f)
        lineTo(w * 0.58f, h * 0.28f)
        // Sharp pointed beak
        lineTo(w * 0.80f, h * 0.34f)
        lineTo(w * 0.60f, h * 0.42f)
        lineTo(w * 0.60f, h * 0.84f)
        close()
    }
    drawPathWithRim(torso, primary, rimHighlight.copy(alpha = 0.90f), rimWidth)

    // Fierce eye + blazing chest magma core
    drawGlowingCircle(Offset(w * 0.55f, h * 0.32f), w * 0.042f, w * 0.027f, bg, accent, coreGlow)

    val emberOuter = Path().apply {
        moveTo(w * 0.50f, h * 0.50f)
        lineTo(w * 0.57f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.70f)
        lineTo(w * 0.43f, h * 0.60f)
        close()
    }
    val emberInner = Path().apply {
        moveTo(w * 0.50f, h * 0.54f)
        lineTo(w * 0.54f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.66f)
        lineTo(w * 0.46f, h * 0.60f)
        close()
    }
    drawPath(path = emberOuter, color = accent)
    drawPath(path = emberInner, color = coreGlow)
}

private fun DrawScope.drawApexPrimate(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color
) {
    // Broad-shouldered apex primate silhouette
    val silhouette = Path().apply {
        moveTo(w * 0.16f, h * 0.86f)
        lineTo(w * 0.14f, h * 0.50f)
        lineTo(w * 0.24f, h * 0.36f)
        lineTo(w * 0.34f, h * 0.34f)
        // Cranial dome
        lineTo(w * 0.36f, h * 0.20f)
        lineTo(w * 0.50f, h * 0.14f)
        lineTo(w * 0.64f, h * 0.20f)
        lineTo(w * 0.66f, h * 0.34f)
        lineTo(w * 0.76f, h * 0.36f)
        lineTo(w * 0.86f, h * 0.50f)
        lineTo(w * 0.84f, h * 0.86f)
        lineTo(w * 0.68f, h * 0.86f)
        lineTo(w * 0.64f, h * 0.66f)
        lineTo(w * 0.36f, h * 0.66f)
        lineTo(w * 0.32f, h * 0.86f)
        close()
    }
    drawPathWithRim(silhouette, primary, rimHighlight.copy(alpha = 0.88f), w * 0.018f)

    // Fierce brow cutout & glowing eyes
    drawRect(color = bg, topLeft = Offset(w * 0.38f, h * 0.26f), size = Size(w * 0.24f, h * 0.06f))
    drawRect(color = accent, topLeft = Offset(w * 0.40f, h * 0.275f), size = Size(w * 0.07f, h * 0.03f))
    drawRect(color = coreGlow, topLeft = Offset(w * 0.415f, h * 0.282f), size = Size(w * 0.04f, h * 0.016f))
    drawRect(color = accent, topLeft = Offset(w * 0.53f, h * 0.275f), size = Size(w * 0.07f, h * 0.03f))
    drawRect(color = coreGlow, topLeft = Offset(w * 0.545f, h * 0.282f), size = Size(w * 0.04f, h * 0.016f))

    // Bared roar mouth with fang highlights + glowing battle chest scar
    drawRect(color = bg, topLeft = Offset(w * 0.42f, h * 0.37f), size = Size(w * 0.16f, h * 0.055f))
    drawRect(color = rimHighlight, topLeft = Offset(w * 0.435f, h * 0.37f), size = Size(w * 0.025f, h * 0.022f))
    drawRect(color = rimHighlight, topLeft = Offset(w * 0.54f, h * 0.37f), size = Size(w * 0.025f, h * 0.022f))

    drawLine(
        color = accent,
        start = Offset(w * 0.39f, h * 0.49f),
        end = Offset(w * 0.61f, h * 0.61f),
        strokeWidth = w * 0.034f
    )
    drawLine(
        color = coreGlow,
        start = Offset(w * 0.40f, h * 0.495f),
        end = Offset(w * 0.60f, h * 0.605f),
        strokeWidth = w * 0.014f
    )
}

private fun DrawScope.drawCrystalTitan(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color
) {
    val rimWidth = w * 0.017f

    // Jagged crystalline shoulder spires & crown horn
    val spires = Path().apply {
        // Left shoulder spire cluster
        moveTo(w * 0.30f, h * 0.52f)
        lineTo(w * 0.14f, h * 0.20f)
        lineTo(w * 0.26f, h * 0.26f)
        lineTo(w * 0.30f, h * 0.16f)
        lineTo(w * 0.38f, h * 0.42f)
        close()
        // Right shoulder spire cluster
        moveTo(w * 0.70f, h * 0.52f)
        lineTo(w * 0.86f, h * 0.20f)
        lineTo(w * 0.74f, h * 0.26f)
        lineTo(w * 0.70f, h * 0.16f)
        lineTo(w * 0.62f, h * 0.42f)
        close()
        // Crown crystal horn
        moveTo(w * 0.45f, h * 0.24f)
        lineTo(w * 0.50f, h * 0.08f)
        lineTo(w * 0.55f, h * 0.24f)
        close()
    }
    drawPathWithRim(spires, accent, coreGlow, w * 0.014f)

    // Inner crystal facet highlights
    val spireFacets = Path().apply {
        moveTo(w * 0.28f, h * 0.42f)
        lineTo(w * 0.17f, h * 0.23f)
        lineTo(w * 0.28f, h * 0.31f)
        close()
        moveTo(w * 0.72f, h * 0.42f)
        lineTo(w * 0.83f, h * 0.23f)
        lineTo(w * 0.72f, h * 0.31f)
        close()
        moveTo(w * 0.48f, h * 0.22f)
        lineTo(w * 0.50f, h * 0.11f)
        lineTo(w * 0.52f, h * 0.22f)
        close()
    }
    drawPath(path = spireFacets, color = coreGlow)

    // Armored saurian head & torso
    val body = Path().apply {
        moveTo(w * 0.28f, h * 0.86f)
        lineTo(w * 0.26f, h * 0.48f)
        lineTo(w * 0.38f, h * 0.34f)
        lineTo(w * 0.42f, h * 0.22f)
        lineTo(w * 0.58f, h * 0.22f)
        lineTo(w * 0.62f, h * 0.34f)
        lineTo(w * 0.74f, h * 0.48f)
        lineTo(w * 0.72f, h * 0.86f)
        close()
    }
    drawPathWithRim(body, primary, rimHighlight.copy(alpha = 0.90f), rimWidth)

    // Glowing eyes
    drawGlowingRectEye(
        topLeft = Offset(w * 0.41f, h * 0.28f),
        size = Size(w * 0.07f, h * 0.045f),
        bg = bg,
        accent = accent,
        coreGlow = coreGlow
    )
    drawGlowingRectEye(
        topLeft = Offset(w * 0.52f, h * 0.28f),
        size = Size(w * 0.07f, h * 0.045f),
        bg = bg,
        accent = accent,
        coreGlow = coreGlow
    )

    // Crystal chest core with dark setting + glowing inner facet
    val coreSetting = Path().apply {
        moveTo(w * 0.50f, h * 0.42f)
        lineTo(w * 0.60f, h * 0.56f)
        lineTo(w * 0.50f, h * 0.70f)
        lineTo(w * 0.40f, h * 0.56f)
        close()
    }
    val coreOuter = Path().apply {
        moveTo(w * 0.50f, h * 0.45f)
        lineTo(w * 0.575f, h * 0.56f)
        lineTo(w * 0.50f, h * 0.67f)
        lineTo(w * 0.425f, h * 0.56f)
        close()
    }
    val coreInner = Path().apply {
        moveTo(w * 0.50f, h * 0.495f)
        lineTo(w * 0.54f, h * 0.56f)
        lineTo(w * 0.50f, h * 0.625f)
        lineTo(w * 0.46f, h * 0.56f)
        close()
    }
    drawPath(path = coreSetting, color = bg)
    drawPath(path = coreOuter, color = accent)
    drawPath(path = coreInner, color = coreGlow)
}


private fun DrawScope.drawPrismChicken(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
    rimHighlight: Color,
    coreGlow: Color
) {
    // Light themes keep the iconic silhouette using palette ink while still
    // carrying a softened rainbow; dark themes explode into full neon bands.
    val isLight = bg.luminance() > 0.45f
    val ink = if (isLight) primary else Color(0xFF0A0A18)
    val outline = w * 0.020f

    fun adapt(color: Color): Color =
        if (isLight) lerp(color, primary, 0.30f) else color

    val sun = adapt(Color(0xFFFFE14D))
    val cyan = adapt(Color(0xFF38D9FF))
    val crimson = adapt(Color(0xFFE8232E))
    val pink = adapt(Color(0xFFFF52A8))
    val purple = adapt(Color(0xFF9C7AFF))
    val gold = adapt(Color(0xFFFFD447))
    val goldDark = adapt(Color(0xFFB8860B))
    val eyeWhite = if (isLight) Color(0xFFFFFDF2) else Color(0xFFFFFFFF)
    val pupil = if (isLight) Color(0xFF0E1410) else Color(0xFF101018)
    val mouthDark = if (isLight) lerp(crimson, primary, 0.55f) else Color(0xFF4A0A14)
    val tongue = if (isLight) lerp(pink, accent, 0.35f) else pink

    val cx = w * 0.5f

    // Cyan legs ending in splayed red three-toed chicken feet.
    val legTop = h * 0.800f
    val legBottom = h * 0.915f
    val legStroke = w * 0.034f
    val footStroke = w * 0.026f
    for (dir in listOf(-1f, 1f)) {
        val legX = cx + dir * w * 0.090f
        drawLine(
            color = ink,
            start = Offset(legX, legTop),
            end = Offset(legX, legBottom),
            strokeWidth = legStroke + outline,
            cap = StrokeCap.Round
        )
        drawLine(
            color = cyan,
            start = Offset(legX, legTop),
            end = Offset(legX, legBottom),
            strokeWidth = legStroke,
            cap = StrokeCap.Round
        )
        val toes = listOf(
            Offset(legX - w * 0.060f, legBottom + h * 0.045f),
            Offset(legX, legBottom + h * 0.060f),
            Offset(legX + w * 0.060f, legBottom + h * 0.045f)
        )
        for (toe in toes) {
            drawLine(
                color = ink,
                start = Offset(legX, legBottom),
                end = toe,
                strokeWidth = footStroke + outline,
                cap = StrokeCap.Round
            )
        }
        for (toe in toes) {
            drawLine(
                color = crimson,
                start = Offset(legX, legBottom),
                end = toe,
                strokeWidth = footStroke,
                cap = StrokeCap.Round
            )
        }
    }

    // Tall skinny rainbow-banded neck.
    val neckPath = Path().apply {
        moveTo(cx - w * 0.070f, h * 0.330f)
        lineTo(cx + w * 0.070f, h * 0.330f)
        lineTo(cx + w * 0.090f, h * 0.560f)
        lineTo(cx - w * 0.090f, h * 0.560f)
        close()
    }
    clipPath(neckPath) {
        drawRect(color = sun, topLeft = Offset(0f, h * 0.320f), size = Size(w, h * 0.070f))
        drawRect(color = cyan, topLeft = Offset(0f, h * 0.390f), size = Size(w, h * 0.060f))
        drawRect(color = crimson, topLeft = Offset(0f, h * 0.450f), size = Size(w, h * 0.060f))
        drawRect(color = pink, topLeft = Offset(0f, h * 0.510f), size = Size(w, h * 0.060f))
    }
    drawPath(
        path = neckPath,
        color = ink,
        style = Stroke(width = outline, join = StrokeJoin.Round)
    )

    // Plump lower body banded from sun yellow down to lavender purple.
    val bodyPath = Path().apply {
        moveTo(cx, h * 0.500f)
        cubicTo(cx + w * 0.130f, h * 0.500f, cx + w * 0.280f, h * 0.590f, cx + w * 0.280f, h * 0.685f)
        cubicTo(cx + w * 0.280f, h * 0.790f, cx + w * 0.160f, h * 0.860f, cx, h * 0.860f)
        cubicTo(cx - w * 0.160f, h * 0.860f, cx - w * 0.280f, h * 0.790f, cx - w * 0.280f, h * 0.685f)
        cubicTo(cx - w * 0.280f, h * 0.590f, cx - w * 0.130f, h * 0.500f, cx, h * 0.500f)
        close()
    }
    clipPath(bodyPath) {
        drawRect(color = sun, topLeft = Offset(0f, h * 0.490f), size = Size(w, h * 0.085f))
        drawRect(color = cyan, topLeft = Offset(0f, h * 0.575f), size = Size(w, h * 0.075f))
        drawRect(color = crimson, topLeft = Offset(0f, h * 0.650f), size = Size(w, h * 0.075f))
        drawRect(color = pink, topLeft = Offset(0f, h * 0.725f), size = Size(w, h * 0.075f))
        drawRect(color = purple, topLeft = Offset(0f, h * 0.800f), size = Size(w, h * 0.090f))
    }
    drawPath(
        path = bodyPath,
        color = ink,
        style = Stroke(width = outline, join = StrokeJoin.Round)
    )

    // Rubber-chicken head in sun yellow.
    val headTopLeft = Offset(cx - w * 0.140f, h * 0.160f)
    val headSize = Size(w * 0.280f, h * 0.200f)
    drawOval(color = sun, topLeft = headTopLeft, size = headSize)
    drawOval(
        color = ink,
        topLeft = headTopLeft,
        size = headSize,
        style = Stroke(width = outline)
    )

    // Red rooster comb on top.
    val combLobes = listOf(
        Triple(cx - w * 0.060f, h * 0.165f, w * 0.055f),
        Triple(cx, h * 0.125f, w * 0.070f),
        Triple(cx + w * 0.060f, h * 0.165f, w * 0.055f)
    )
    for ((lx, ly, radius) in combLobes) {
        drawCircle(
            color = ink,
            radius = radius + outline * 0.70f,
            center = Offset(lx, ly)
        )
    }
    for ((lx, ly, radius) in combLobes) {
        drawCircle(
            color = crimson,
            radius = radius,
            center = Offset(lx, ly)
        )
    }

    // Two goofy wide white bug-eyes with black pupils.
    val eyeRadius = w * 0.052f
    val leftEye = Offset(cx - w * 0.065f, h * 0.258f)
    val rightEye = Offset(cx + w * 0.065f, h * 0.258f)
    for (eye in listOf(leftEye, rightEye)) {
        drawCircle(color = ink, radius = eyeRadius + outline * 0.55f, center = eye)
        drawCircle(color = eyeWhite, radius = eyeRadius, center = eye)
    }
    drawCircle(
        color = pupil,
        radius = w * 0.022f,
        center = leftEye + Offset(w * 0.012f, h * 0.006f)
    )
    drawCircle(
        color = pupil,
        radius = w * 0.022f,
        center = rightEye + Offset(-w * 0.012f, h * 0.006f)
    )
    drawCircle(
        color = rimHighlight.copy(alpha = 0.90f),
        radius = w * 0.008f,
        center = leftEye + Offset(-w * 0.016f, -h * 0.010f)
    )
    drawCircle(
        color = rimHighlight.copy(alpha = 0.90f),
        radius = w * 0.008f,
        center = rightEye + Offset(-w * 0.016f, -h * 0.010f)
    )

    // Wide-open screaming oval red beak / mouth.
    val beakTopLeft = Offset(cx - w * 0.090f, h * 0.292f)
    val beakSize = Size(w * 0.180f, h * 0.112f)
    drawOval(color = ink, topLeft = beakTopLeft, size = beakSize)
    val beakInset = outline * 0.75f
    drawOval(
        color = crimson,
        topLeft = Offset(beakTopLeft.x + beakInset, beakTopLeft.y + beakInset),
        size = Size(beakSize.width - beakInset * 2f, beakSize.height - beakInset * 2f)
    )
    drawOval(
        color = mouthDark,
        topLeft = Offset(cx - w * 0.052f, h * 0.316f),
        size = Size(w * 0.104f, h * 0.072f)
    )
    drawOval(
        color = tongue,
        topLeft = Offset(cx - w * 0.026f, h * 0.362f),
        size = Size(w * 0.052f, h * 0.024f)
    )

    // Red hanging wattles flanking the beak.
    val wattleSize = Size(w * 0.052f, h * 0.078f)
    val wattleInset = outline * 0.75f
    val wattleTopLefts = listOf(
        Offset(cx - w * 0.105f, h * 0.375f),
        Offset(cx + w * 0.053f, h * 0.375f)
    )
    for (tl in wattleTopLefts) {
        drawOval(color = ink, topLeft = tl, size = wattleSize)
        drawOval(
            color = crimson,
            topLeft = Offset(tl.x + wattleInset, tl.y + wattleInset),
            size = Size(wattleSize.width - wattleInset * 2f, wattleSize.height - wattleInset * 2f)
        )
    }

    // Little gold medallion tag hanging on the chest.
    val medalCenter = Offset(cx, h * 0.670f)
    val medalRadius = w * 0.050f
    val chainTopLeft = Offset(cx - w * 0.050f, h * 0.555f)
    val chainTopRight = Offset(cx + w * 0.050f, h * 0.555f)
    val chainAnchor = Offset(medalCenter.x, medalCenter.y - medalRadius)
    for (chainStart in listOf(chainTopLeft, chainTopRight)) {
        drawLine(
            color = ink,
            start = chainStart,
            end = chainAnchor,
            strokeWidth = w * 0.016f + outline * 0.5f,
            cap = StrokeCap.Round
        )
    }
    for (chainStart in listOf(chainTopLeft, chainTopRight)) {
        drawLine(
            color = gold,
            start = chainStart,
            end = chainAnchor,
            strokeWidth = w * 0.016f,
            cap = StrokeCap.Round
        )
    }
    drawCircle(
        color = ink,
        radius = medalRadius + outline * 0.55f,
        center = medalCenter
    )
    drawCircle(color = gold, radius = medalRadius, center = medalCenter)
    drawCircle(
        color = goldDark,
        radius = medalRadius * 0.78f,
        center = medalCenter,
        style = Stroke(width = w * 0.010f)
    )
    drawCircle(color = coreGlow, radius = medalRadius * 0.30f, center = medalCenter)
    drawCircle(
        color = rimHighlight.copy(alpha = 0.90f),
        radius = medalRadius * 0.14f,
        center = medalCenter + Offset(-medalRadius * 0.35f, -medalRadius * 0.35f)
    )
}

private fun DrawScope.drawPixelGuardian(
    emblem: KaijuEmblem,
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
) {
    val sprite = pixelSpriteFor(emblem)

    // Crisp double-bezel DMG-01 LCD frame
    val outerStroke = w * 0.032f
    val innerInset = w * 0.058f
    val innerStroke = w * 0.016f
    drawRect(
        color = accent.copy(alpha = 0.10f),
        topLeft = Offset(innerInset, innerInset),
        size = Size(w - innerInset * 2f, h - innerInset * 2f)
    )
    drawRect(
        color = primary.copy(alpha = 0.75f),
        topLeft = Offset(outerStroke * 0.5f, outerStroke * 0.5f),
        size = Size(w - outerStroke, h - outerStroke),
        style = Stroke(width = outerStroke)
    )
    drawRect(
        color = accent.copy(alpha = 0.85f),
        topLeft = Offset(innerInset, innerInset),
        size = Size(w - innerInset * 2f, h - innerInset * 2f),
        style = Stroke(width = innerStroke)
    )

    // Corner pixel rivets
    val rivetSize = w * 0.048f
    val rivetHighlight = lerp(accent, bg, 0.55f)
    val rivetOffsets = listOf(
        Offset(w * 0.03f, h * 0.03f),
        Offset(w - w * 0.03f - rivetSize, h * 0.03f),
        Offset(w * 0.03f, h - h * 0.03f - rivetSize),
        Offset(w - w * 0.03f - rivetSize, h - h * 0.03f - rivetSize)
    )
    for (rivetPos in rivetOffsets) {
        drawRect(color = primary, topLeft = rivetPos, size = Size(rivetSize, rivetSize))
        drawRect(
            color = rivetHighlight,
            topLeft = Offset(rivetPos.x + rivetSize * 0.25f, rivetPos.y + rivetSize * 0.25f),
            size = Size(rivetSize * 0.4f, rivetSize * 0.4f)
        )
    }

    // Inset 10x10 pixel grid cleanly inside the double bezel
    val spritePad = w * 0.105f
    val cellW = (w - spritePad * 2f) / 10f
    val cellH = (h - spritePad * 2f) / 10f

    val primaryBevel = lerp(primary, accent, 0.50f)
    val accentGlow = lerp(accent, Color.White, 0.42f)

    // Pass 1: crisp pixel blocks
    for (row in sprite.indices) {
        val line = sprite[row]
        for (col in line.indices) {
            val ch = line[col]
            if (ch == '#' || ch == '*' || ch == '_') {
                val color = when (ch) {
                    '*' -> accent
                    '_' -> bg
                    else -> primary
                }
                drawRect(
                    color = color,
                    topLeft = Offset(spritePad + col * cellW, spritePad + row * cellH),
                    size = Size(cellW + 0.5f, cellH + 0.5f)
                )
            }
        }
    }

    // Pass 2: subtle glowing highlight pixel pass for razor-sharp 8-bit depth
    for (row in sprite.indices) {
        val line = sprite[row]
        for (col in line.indices) {
            val ch = line[col]
            val px = spritePad + col * cellW
            val py = spritePad + row * cellH
            if (ch == '*') {
                drawRect(
                    color = accentGlow,
                    topLeft = Offset(px + cellW * 0.16f, py + cellH * 0.16f),
                    size = Size(cellW * 0.46f, cellH * 0.46f)
                )
            } else if (ch == '#') {
                val topEmpty = row == 0 || sprite[row - 1][col] != '#'
                val leftEmpty = col == 0 || line[col - 1] != '#'
                if (topEmpty && leftEmpty) {
                    drawRect(
                        color = primaryBevel,
                        topLeft = Offset(px, py),
                        size = Size(cellW * 0.45f, cellH * 0.35f)
                    )
                }
            }
        }
    }
}

private fun pixelSpriteFor(emblem: KaijuEmblem): Array<String> = when (emblem) {
    KaijuEmblem.ALPHA_TITAN -> arrayOf(
        "...*......",
        "..*####...",
        "...#####..",
        "..*###*##.",
        ".*#####...",
        "..######..",
        ".*#####...",
        "..######..",
        "..##..##..",
        ".###..###."
    )
    KaijuEmblem.SOLAR_SERAPH -> arrayOf(
        "..*....*..",
        ".###..###.",
        "##*####*##",
        "##########",
        ".########.",
        ".###**###.",
        ".##.##.##.",
        ".#..##..#.",
        "....##....",
        ".........."
    )
    KaijuEmblem.TOXIC_SLUDGE -> arrayOf(
        "...####...",
        "..######..",
        ".########.",
        ".#**##**#.",
        ".#*_##_*#.",
        ".#**##**#.",
        "##########",
        "#.##..##.#",
        "*..#..#..*",
        "...*..#..."
    )
    KaijuEmblem.CYBER_TITAN -> arrayOf(
        "...****...",
        "..######..",
        "..##***#..",
        "..######..",
        "*########*",
        "*###**###*",
        ".########.",
        ".########.",
        "..##..##..",
        ".###..###."
    )
    KaijuEmblem.TRI_HYDRA -> arrayOf(
        ".*..**..*.",
        ".#..##..#.",
        ".##.##.##.",
        "##.####.##",
        "##########",
        ".########.",
        "..######..",
        "...####...",
        "..##..##..",
        ".##....##."
    )
    KaijuEmblem.MAGMA_RAPTOR -> arrayOf(
        "*.........",
        "##..**....",
        ".#####....",
        "#..#####.#",
        "##.#######",
        ".#########",
        "..######..",
        "...####...",
        "..#.##.#..",
        ".#......#."
    )
    KaijuEmblem.APEX_PRIMATE -> arrayOf(
        "...####...",
        "..######..",
        "..#*##*#..",
        "..######..",
        ".########.",
        "##########",
        "###*##*###",
        "##.####.##",
        "##.####.##",
        "##..##..##"
    )
    KaijuEmblem.CRYSTAL_TITAN -> arrayOf(
        "....*.....",
        "*..###...*",
        "**#####.**",
        "**#*#*#.**",
        "*###**###*",
        ".########.",
        "..######..",
        "..######..",
        "..##..##..",
        ".###..###."
    )
    KaijuEmblem.PRISM_CHICKEN -> arrayOf(
        "..*.*.*...",
        ".*******..",
        "..######..",
        ".#_*##*_#.",
        "..#____#..",
        "....##....",
        "..######..",
        ".########.",
        ".########.",
        ".*.*..*.*."
    )
}
