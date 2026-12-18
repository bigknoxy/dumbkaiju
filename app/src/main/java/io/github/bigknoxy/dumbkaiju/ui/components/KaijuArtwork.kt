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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
    CRYSTAL_TITAN("TITAN-08", "ASTRO CRYSTAL")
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
    // Subtle radar ring
    drawCircle(
        color = primary.copy(alpha = if (roarProgress > 0f) 0.45f else 0.25f),
        radius = w * 0.47f,
        style = Stroke(width = w * 0.025f)
    )

    when (emblem) {
        KaijuEmblem.ALPHA_TITAN -> drawAlphaTitan(w, h, primary, accent, bg, roarProgress)
        KaijuEmblem.SOLAR_SERAPH -> drawSolarSeraph(w, h, primary, accent, bg)
        KaijuEmblem.TOXIC_SLUDGE -> drawToxicSludge(w, h, primary, accent, bg)
        KaijuEmblem.CYBER_TITAN -> drawCyberTitan(w, h, primary, accent, bg)
        KaijuEmblem.TRI_HYDRA -> drawTriHydra(w, h, primary, accent, bg)
        KaijuEmblem.MAGMA_RAPTOR -> drawMagmaRaptor(w, h, primary, accent, bg)
        KaijuEmblem.APEX_PRIMATE -> drawApexPrimate(w, h, primary, accent, bg)
        KaijuEmblem.CRYSTAL_TITAN -> drawCrystalTitan(w, h, primary, accent, bg)
    }
}

private fun DrawScope.drawAlphaTitan(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color,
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
    drawPath(path = fins, color = accent)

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
    drawPath(path = body, color = primary)

    drawRect(
        color = bg,
        topLeft = Offset(w * 0.54f, h * 0.27f),
        size = Size(w * 0.09f, h * 0.06f)
    )
    drawRect(
        color = accent,
        topLeft = Offset(w * 0.56f, h * 0.285f),
        size = Size(w * 0.05f, h * 0.03f)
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
    }
}

private fun DrawScope.drawSolarSeraph(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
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
    drawPath(path = leftWing, color = primary)
    drawPath(path = rightWing, color = primary)

    // Feathery antennae
    drawLine(
        color = accent,
        start = Offset(w * 0.46f, h * 0.28f),
        end = Offset(w * 0.36f, h * 0.14f),
        strokeWidth = w * 0.03f
    )
    drawLine(
        color = accent,
        start = Offset(w * 0.54f, h * 0.28f),
        end = Offset(w * 0.64f, h * 0.14f),
        strokeWidth = w * 0.03f
    )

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
    drawPath(path = body, color = primary)

    // Glowing wing eye-spots
    drawCircle(color = bg, radius = w * 0.075f, center = Offset(w * 0.26f, h * 0.38f))
    drawCircle(color = accent, radius = w * 0.048f, center = Offset(w * 0.26f, h * 0.38f))
    drawCircle(color = bg, radius = w * 0.075f, center = Offset(w * 0.74f, h * 0.38f))
    drawCircle(color = accent, radius = w * 0.048f, center = Offset(w * 0.74f, h * 0.38f))

    // Glowing thorax core
    drawCircle(color = bg, radius = w * 0.045f, center = Offset(w * 0.50f, h * 0.44f))
    drawCircle(color = accent, radius = w * 0.028f, center = Offset(w * 0.50f, h * 0.44f))
}

private fun DrawScope.drawToxicSludge(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
) {
    // Dripping bulbous sludge silhouette
    val sludgeBody = Path().apply {
        moveTo(w * 0.16f, h * 0.68f)
        lineTo(w * 0.14f, h * 0.46f)
        lineTo(w * 0.24f, h * 0.28f)
        lineTo(w * 0.38f, h * 0.18f)
        lineTo(w * 0.56f, h * 0.16f)
        lineTo(w * 0.72f, h * 0.24f)
        lineTo(w * 0.84f, h * 0.42f)
        lineTo(w * 0.86f, h * 0.66f)
        // Dripping tendrils at base
        lineTo(w * 0.78f, h * 0.84f)
        lineTo(w * 0.70f, h * 0.70f)
        lineTo(w * 0.60f, h * 0.88f)
        lineTo(w * 0.52f, h * 0.72f)
        lineTo(w * 0.40f, h * 0.86f)
        lineTo(w * 0.32f, h * 0.70f)
        lineTo(w * 0.22f, h * 0.82f)
        close()
    }
    drawPath(path = sludgeBody, color = primary)

    // Slanted glowing eyes
    val leftEye = Path().apply {
        moveTo(w * 0.28f, h * 0.38f)
        lineTo(w * 0.44f, h * 0.45f)
        lineTo(w * 0.32f, h * 0.49f)
        close()
    }
    val rightEye = Path().apply {
        moveTo(w * 0.72f, h * 0.36f)
        lineTo(w * 0.54f, h * 0.45f)
        lineTo(w * 0.68f, h * 0.49f)
        close()
    }
    drawPath(path = leftEye, color = bg)
    drawPath(path = rightEye, color = bg)

    val leftPupil = Path().apply {
        moveTo(w * 0.31f, h * 0.40f)
        lineTo(w * 0.42f, h * 0.45f)
        lineTo(w * 0.33f, h * 0.47f)
        close()
    }
    val rightPupil = Path().apply {
        moveTo(w * 0.69f, h * 0.39f)
        lineTo(w * 0.56f, h * 0.45f)
        lineTo(w * 0.66f, h * 0.47f)
        close()
    }
    drawPath(path = leftPupil, color = accent)
    drawPath(path = rightPupil, color = accent)

    // Toxic bubble accents
    drawCircle(color = accent, radius = w * 0.032f, center = Offset(w * 0.46f, h * 0.62f))
    drawCircle(color = accent, radius = w * 0.024f, center = Offset(w * 0.60f, h * 0.58f))
}

private fun DrawScope.drawCyberTitan(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
) {
    // Angular shoulder missile pods
    drawRect(
        color = primary,
        topLeft = Offset(w * 0.14f, h * 0.42f),
        size = Size(w * 0.14f, h * 0.20f)
    )
    drawRect(
        color = primary,
        topLeft = Offset(w * 0.72f, h * 0.42f),
        size = Size(w * 0.14f, h * 0.20f)
    )
    drawRect(
        color = accent,
        topLeft = Offset(w * 0.17f, h * 0.45f),
        size = Size(w * 0.08f, h * 0.05f)
    )
    drawRect(
        color = accent,
        topLeft = Offset(w * 0.75f, h * 0.45f),
        size = Size(w * 0.08f, h * 0.05f)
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
    drawPath(path = mechaBody, color = primary)

    // Glowing optic visor
    drawRect(
        color = bg,
        topLeft = Offset(w * 0.37f, h * 0.23f),
        size = Size(w * 0.26f, h * 0.07f)
    )
    drawRect(
        color = accent,
        topLeft = Offset(w * 0.39f, h * 0.245f),
        size = Size(w * 0.22f, h * 0.04f)
    )

    // Chest reactor core vent
    drawRect(
        color = bg,
        topLeft = Offset(w * 0.42f, h * 0.50f),
        size = Size(w * 0.16f, h * 0.12f)
    )
    drawRect(
        color = accent,
        topLeft = Offset(w * 0.45f, h * 0.53f),
        size = Size(w * 0.10f, h * 0.06f)
    )
}

private fun DrawScope.drawTriHydra(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
) {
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
    drawPath(path = wings, color = primary)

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
    drawPath(path = hydraBody, color = primary)

    // Glowing eyes on all 3 heads + crown horns
    drawCircle(color = bg, radius = w * 0.03f, center = Offset(w * 0.26f, h * 0.25f))
    drawCircle(color = accent, radius = w * 0.02f, center = Offset(w * 0.26f, h * 0.25f))

    drawCircle(color = bg, radius = w * 0.032f, center = Offset(w * 0.50f, h * 0.21f))
    drawCircle(color = accent, radius = w * 0.022f, center = Offset(w * 0.50f, h * 0.21f))

    drawCircle(color = bg, radius = w * 0.03f, center = Offset(w * 0.74f, h * 0.25f))
    drawCircle(color = accent, radius = w * 0.02f, center = Offset(w * 0.74f, h * 0.25f))

    // Lightning crest on center head
    drawLine(
        color = accent,
        start = Offset(w * 0.50f, h * 0.12f),
        end = Offset(w * 0.50f, h * 0.06f),
        strokeWidth = w * 0.03f
    )
}

private fun DrawScope.drawMagmaRaptor(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
) {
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
    drawPath(path = wings, color = primary)

    // Volcanic wing ridge accents
    drawLine(
        color = accent,
        start = Offset(w * 0.13f, h * 0.25f),
        end = Offset(w * 0.38f, h * 0.48f),
        strokeWidth = w * 0.025f
    )
    drawLine(
        color = accent,
        start = Offset(w * 0.87f, h * 0.25f),
        end = Offset(w * 0.62f, h * 0.48f),
        strokeWidth = w * 0.025f
    )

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
    drawPath(path = torso, color = primary)

    // Fierce eye + chest magma core
    drawCircle(color = bg, radius = w * 0.04f, center = Offset(w * 0.55f, h * 0.32f))
    drawCircle(color = accent, radius = w * 0.025f, center = Offset(w * 0.55f, h * 0.32f))
    val ember = Path().apply {
        moveTo(w * 0.50f, h * 0.52f)
        lineTo(w * 0.56f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.68f)
        lineTo(w * 0.44f, h * 0.60f)
        close()
    }
    drawPath(path = ember, color = accent)
}

private fun DrawScope.drawApexPrimate(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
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
    drawPath(path = silhouette, color = primary)

    // Fierce brow cutout & glowing eyes
    drawRect(
        color = bg,
        topLeft = Offset(w * 0.38f, h * 0.26f),
        size = Size(w * 0.24f, h * 0.06f)
    )
    drawRect(
        color = accent,
        topLeft = Offset(w * 0.40f, h * 0.275f),
        size = Size(w * 0.07f, h * 0.03f)
    )
    drawRect(
        color = accent,
        topLeft = Offset(w * 0.53f, h * 0.275f),
        size = Size(w * 0.07f, h * 0.03f)
    )

    // Bared roar mouth + chest scar accent
    drawRect(
        color = bg,
        topLeft = Offset(w * 0.42f, h * 0.37f),
        size = Size(w * 0.16f, h * 0.05f)
    )
    drawLine(
        color = accent,
        start = Offset(w * 0.40f, h * 0.50f),
        end = Offset(w * 0.60f, h * 0.60f),
        strokeWidth = w * 0.03f
    )
}

private fun DrawScope.drawCrystalTitan(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
) {
    // Jagged crystalline shoulder spires (accent)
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
    drawPath(path = spires, color = accent)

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
    drawPath(path = body, color = primary)

    // Glowing eyes & crystal chest core
    drawRect(
        color = bg,
        topLeft = Offset(w * 0.41f, h * 0.28f),
        size = Size(w * 0.07f, h * 0.045f)
    )
    drawRect(
        color = accent,
        topLeft = Offset(w * 0.42f, h * 0.29f),
        size = Size(w * 0.05f, h * 0.025f)
    )
    drawRect(
        color = bg,
        topLeft = Offset(w * 0.52f, h * 0.28f),
        size = Size(w * 0.07f, h * 0.045f)
    )
    drawRect(
        color = accent,
        topLeft = Offset(w * 0.53f, h * 0.29f),
        size = Size(w * 0.05f, h * 0.025f)
    )

    val core = Path().apply {
        moveTo(w * 0.50f, h * 0.44f)
        lineTo(w * 0.58f, h * 0.56f)
        lineTo(w * 0.50f, h * 0.68f)
        lineTo(w * 0.42f, h * 0.56f)
        close()
    }
    drawPath(path = core, color = accent)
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
    val cellW = w / 10f
    val cellH = h / 10f

    // Crisp boxy frame
    drawRect(
        color = primary.copy(alpha = 0.35f),
        style = Stroke(width = w * 0.03f)
    )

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
                    topLeft = Offset(col * cellW, row * cellH),
                    size = Size(cellW + 0.5f, cellH + 0.5f)
                )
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
        ".#*####*#.",
        ".##*##*##.",
        "##########",
        "##########",
        ".##.##.##.",
        ".#..##...#",
        "....#....."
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
}
