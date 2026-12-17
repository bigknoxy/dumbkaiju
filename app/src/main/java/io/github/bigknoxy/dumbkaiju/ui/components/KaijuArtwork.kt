package io.github.bigknoxy.dumbkaiju.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette

/**
 * Lightweight, zero-bitmap vector Kaiju emblem that adapts to the active KaijuThemeMode:
 * - SHOWA_CRT / HEISEI_SHIN: Sharp tactical Kaiju silhouette with glowing dorsal plates.
 * - PIXEL_8BIT: Chunky 10x10 retro pixel-art Kaiju sprite.
 */
@Composable
fun KaijuCrestEmblem(
    themeMode: KaijuThemeMode,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val palette = LocalKaijuPalette.current
    val primary = palette.primary
    val accent = palette.accent
    val bg = palette.background

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        if (themeMode == KaijuThemeMode.PIXEL_8BIT) {
            drawPixelKaiju(w, h, primary, accent, bg)
        } else {
            drawTacticalKaiju(w, h, primary, accent, bg)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTacticalKaiju(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
) {
    // Subtle radar ring
    drawCircle(
        color = primary.copy(alpha = 0.25f),
        radius = w * 0.47f,
        style = Stroke(width = w * 0.025f)
    )

    // Glowing dorsal plates (accent)
    val fins = Path().apply {
        // Upper dorsal fin
        moveTo(w * 0.34f, h * 0.28f)
        lineTo(w * 0.22f, h * 0.14f)
        lineTo(w * 0.42f, h * 0.22f)
        close()
        // Mid dorsal fin
        moveTo(w * 0.28f, h * 0.46f)
        lineTo(w * 0.13f, h * 0.36f)
        lineTo(w * 0.33f, h * 0.37f)
        close()
        // Lower dorsal fin
        moveTo(w * 0.24f, h * 0.64f)
        lineTo(w * 0.10f, h * 0.58f)
        lineTo(w * 0.29f, h * 0.54f)
        close()
    }
    drawPath(path = fins, color = accent)

    // Kaiju head + neck + roaring jaw silhouette (primary)
    val body = Path().apply {
        moveTo(w * 0.26f, h * 0.86f)
        lineTo(w * 0.30f, h * 0.48f)
        lineTo(w * 0.36f, h * 0.26f)
        // Brow ridge & snout
        lineTo(w * 0.52f, h * 0.20f)
        lineTo(w * 0.78f, h * 0.26f)
        lineTo(w * 0.84f, h * 0.36f)
        // Upper teeth / mouth opening
        lineTo(w * 0.60f, h * 0.40f)
        lineTo(w * 0.78f, h * 0.48f)
        // Lower jaw
        lineTo(w * 0.74f, h * 0.56f)
        lineTo(w * 0.54f, h * 0.54f)
        // Chest & shoulder
        lineTo(w * 0.62f, h * 0.86f)
        close()
    }
    drawPath(path = body, color = primary)

    // Glowing eye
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
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPixelKaiju(
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    bg: Color
) {
    // 10x10 retro pixel Kaiju grid ('.' = empty, '#' = primary, '*' = dorsal/eye accent)
    val sprite = arrayOf(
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
            if (ch == '#' || ch == '*') {
                val color = if (ch == '*') accent else primary
                drawRect(
                    color = color,
                    topLeft = Offset(col * cellW, row * cellH),
                    size = Size(cellW + 0.5f, cellH + 0.5f)
                )
            }
        }
    }
    // Tiny eye cutout contrast
    drawRect(
        color = bg,
        topLeft = Offset(6f * cellW, 3f * cellH),
        size = Size(cellW * 0.5f, cellH * 0.5f)
    )
}
