package io.github.bigknoxy.dumbkaiju.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import kotlinx.coroutines.delay

/**
 * Museum-grade multi-layer atomic Kaiju ASCII/Unicode art shrine.
 *
 * Every line is padded to [LINE_WIDTH] characters so the monospace block never
 * shifts or wraps, while the layer mask lets the dorsal plates and atomic
 * breath beam glow and pulse independently in [KaijuAsciiShrinePage].
 */
object KaijuAsciiArt {
    const val LINE_WIDTH = 42

    enum class Layer {
        PRIMARY,
        ACCENT,
        MUTED
    }

    data class Cell(
        val char: Char,
        val layer: Layer
    )

    val lines: List<String> = listOf(
        "                                          ",
        "            /▲\\      ██████               ",
        "         /▓▒▓\\     █████████              ",
        "        |▓▒▓▓|   ████▄▄▄▄████             ",
        "       |▓▒▓▓|   ▓▓▓▓▓▄●██████             ",
        "     /▲▲\\   ▓▓▓▓▓▓▓▓▓██████▄█  ░░▒▒▓▓████ ",
        "    /▓▒▓▓\\ ▓▓▓▓▓▓▓▓▓▓▓▓▄█▄█▄░▒▓█═══╬═══>>>",
        "   |▓▒▓▒▓|▓▓▓▓▓▓▓▀▀█████▀█▀█▀  ░░▒▒▓▓████ ",
        "  |▓▒▓▒▓▓|▓▓▓▓▓▓▓▓▓▓             ░░▒▒▓▓   ",
        " \\▓▒▓▒▓▓/▒▓▓▓▓▓▓▓▓▓▓██                    ",
        "  \\▲▲/  ▒▓▓▓▓▓▓▓▓▓▓▓███▒██                ",
        "/▲\\     ▒▓▓▓▓▓▓▓▓▓▓▓████▒▓██              ",
        "|▓▒▓\\   ▒▓▓▒▒▒▓▓▓▓▓▓████ ▒▓▓██            ",
        "|▓▒▓▓|  ▒▓▓▒▒▒▓▓░▓▓▓▓▓██  ▒▓▓██           ",
        "|▓▒▓▓|  ▒▓▓▓▓▓▓░▓▓▓▓▒▒▒    ▒▓▓██          ",
        " \\▓▒▓/  ▒▓▓▒▒▓░▓▓▓▓▓▒▒▒     ▒▄█▄█▄█▄█     ",
        "   \\▲/  ▒▓▓▒▒▓▓▓▓▓▓▒▒▒                    ",
        "       ▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓                    ",
        "     ▒▓▒▓▓▓▓██▓▒▓▓▓▓▓██                   ",
        "   ▒▓▓▓▒▓▓▓▓██  ▒▓▓▓▓▓██                  ",
        "▒▓▓▓▓█ ▒▓▓▓▓██  ▒▓▓▓▓▓██      ▂▂▂▂     ▂▂▂",
        "▒▓▓▓▓█ ▒▓▓▓▓██  ▒▓▓▓▓▓██    ▂▅█████▅▂  ▅██",
        "░░▓▓█  ▒▓▓▓▓▓██▒▓▓▓▓▓▓▓██ ▅███████████████",
        "░░▓█▔▄▄█▄██▄██▄▄█▄██▄██▄▄▒▓▓▓▒▒░░▔▔▔▔▔▔▔▔▔"
    )

    private val layerMask: List<String> = listOf(
        "                                          ",
        "            AAA      PPPPPP               ",
        "         AAAAA     PPPPPPPPP              ",
        "        AAAAAA   PPPPPPPPPPPP             ",
        "       AAAAAA   PPPPPPAPPPPPP             ",
        "     AAAA   PPPPPPPPPPPPPPPPP AAAAAAAAAAA ",
        "    AAAAAA PPPPPPPPPPPPPPPPPAAAAAAAAAAAAAA",
        "   AAAAAAAPPPPPPPPPPPPPPPPPPP AAAAAAAAAAA ",
        "  AAAAAAAAPPPPPPPPPP            AAAAAAA   ",
        " AAAAAAAAPPPPPPPPPPPPP                    ",
        " AAAAA  PPPPPPPPPPPPPPPPPP                ",
        "AAA     PPPPPPPPPPPPPPPPPPPP              ",
        "AAAAA   PPPPPPPPPPPPPPPP PPPPP            ",
        "AAAAAA  PPPPPPPPPPPPPPPP  PPPPP           ",
        "AAAAAA  PPPPPPPPPPPPPPP    PPPPP          ",
        " AAAAA  PPPPPPPPPPPPPPP     PPPPPPPPP     ",
        "  AAAA  PPPPPPPPPPPPPP                    ",
        "       PPPPPPPPPPPPPPP                    ",
        "     PPPPPPPPPPPPPPPPPP                   ",
        "   PPPPPPPPPPP  PPPPPPPP                  ",
        "PPPPPPMPPPPPPPMMPPPPPPPPMMMMMMMMMMMMMMMMMM",
        "PPPPPPMPPPPPPPMMPPPPPPPPMMMMMMMMMMMMMMMMMM",
        "PPPPPMMPPPPPPPPPPPPPPPPPPMMMMMMMMMMMMMMMMM",
        "PPPPMPPPPPPPPPPPPPPPPPPPPMMMMMMMMMMMMMMMMM"
    )

    val rows: List<List<Cell>> = lines.mapIndexed { rowIndex, line ->
        require(line.length == LINE_WIDTH) {
            "KaijuAsciiArt row $rowIndex width ${line.length} != $LINE_WIDTH"
        }
        val mask = layerMask[rowIndex]
        require(mask.length == LINE_WIDTH) {
            "KaijuAsciiArt layer mask $rowIndex width ${mask.length} != $LINE_WIDTH"
        }
        line.mapIndexed { col, char ->
            val layer = when (mask[col]) {
                'A' -> Layer.ACCENT
                'M' -> Layer.MUTED
                else -> Layer.PRIMARY
            }
            Cell(char = char, layer = layer)
        }
    }
}

private const val SHRINE_PULSE_MIN = 0.72f
private const val SHRINE_PULSE_MAX = 1.0f

@Composable
fun KaijuAsciiShrinePage(
    pageIndicator: String,
    onPageIndicatorClick: () -> Unit,
    onRoar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current

    val infiniteTransition = rememberInfiniteTransition(label = "kaijuShrinePulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = SHRINE_PULSE_MIN,
        targetValue = SHRINE_PULSE_MAX,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kaijuShrineGlow"
    )

    var chargeFlash by remember { mutableStateOf(false) }
    var roarNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(roarNonce) {
        if (roarNonce > 0) {
            chargeFlash = true
            delay(900L)
            chargeFlash = false
        }
    }

    val triggerRoar: () -> Unit = {
        onRoar()
        roarNonce += 1
    }

    val artText: AnnotatedString = remember(palette, pulse) {
        val accentColor = palette.accent.copy(alpha = pulse)
        val accentShadow = Shadow(
            color = palette.accent.copy(alpha = pulse * 0.85f),
            blurRadius = 10f
        )
        buildAnnotatedString {
            KaijuAsciiArt.rows.forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) append('\n')
                var col = 0
                while (col < row.size) {
                    val layer = row[col].layer
                    var end = col + 1
                    while (end < row.size && row[end].layer == layer) end++
                    val run = buildString(end - col) {
                        for (i in col until end) append(row[i].char)
                    }
                    val style = when (layer) {
                        KaijuAsciiArt.Layer.ACCENT -> SpanStyle(
                            color = accentColor,
                            shadow = accentShadow
                        )

                        KaijuAsciiArt.Layer.MUTED -> SpanStyle(
                            color = palette.muted.copy(alpha = 0.85f)
                        )

                        KaijuAsciiArt.Layer.PRIMARY -> SpanStyle(color = palette.primary)
                    }
                    withStyle(style) { append(run) }
                    col = end
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "KAIJU SHRINE // TITAN-01",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            KaijuButton(
                label = "[ROAR]",
                onClick = triggerRoar,
                accent = true,
                horizontalPadding = 6.dp
            )
            Text(
                text = pageIndicator,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = palette.accent,
                maxLines = 1,
                modifier = Modifier
                    .clickable(onClick = onPageIndicatorClick)
                    .padding(horizontal = 2.dp, vertical = 2.dp)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val fontSize = (maxWidth.value / (KaijuAsciiArt.LINE_WIDTH * 0.62f))
                .coerceIn(7f, 13f)
                .sp
            Box(
                modifier = Modifier.clickable(onClick = triggerRoar),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = artText,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = fontSize,
                        lineHeight = fontSize * 1.04f,
                        letterSpacing = 0.sp,
                        color = palette.primary
                    ),
                    softWrap = false,
                    maxLines = KaijuAsciiArt.lines.size,
                    overflow = TextOverflow.Visible
                )
                if (chargeFlash) {
                    Text(
                        text = "[ATOMIC CHARGE: 100%]",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .background(palette.background.copy(alpha = 0.88f))
                            .border(width = 1.dp, color = palette.accent)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Text(
            text = "MONARCH ARCHIVE // TAP TITAN TO ROAR",
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
