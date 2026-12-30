package io.github.bigknoxy.dumbkaiju.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuPalette
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * High-resolution, multi-layer atomic Kaiju ASCII/Unicode art shrine.
 *
 * Every line is padded to [LINE_WIDTH] characters so the monospace block never
 * shifts or wraps. Each glyph carries a semantic [Layer] so the dorsal plates
 * (`DORSAL_LOW` -> `DORSAL_MID` -> `DORSAL_HIGH`), the atomic breath `BEAM`
 * and the Tokyo/Monarch `SKYLINE` can be lit independently by a sequential
 * bottom-to-top charge wave in [KaijuAsciiShrinePage].
 */
object KaijuAsciiArt {
    const val LINE_WIDTH = 66

    enum class Layer {
        BODY,
        DORSAL_LOW,
        DORSAL_MID,
        DORSAL_HIGH,
        BEAM,
        SKYLINE
    }

    data class Cell(
        val char: Char,
        val layer: Layer
    )

    val lines: List<String> = listOf(
        "                                                         ✦    ✦   ",
        "                                 ▲                                ",
        "                                /▓\\   ◢▄▄▄▄▄▄▄▄◣                  ",
        "                             ▲ /▓▒▓\\ ◢▒▒▒▒▒▒▒▒▒▒▄▄▄▄▄◣            ",
        "                            /▓\\▓▒█▒▓\\▒▓▓▓▓▓▓✦▒▒▒▒▒▒▒▒▒▄▄◣         ",
        "                           /▓▒▓\\▓██▓▄▓████▓▒▒▀▀▀▀▀▀▀▀▀▀▀◤   ✦   ⚡ ",
        "                        ▲ /▓▒█▒▓\\▒▒▒▓████▓▒▀◤ ▼ ▼ ▼ ░▒▓╬═══════>  ",
        "                       /▓\\▄▓▓██▓▄▓▓▓████▓▒▌   ▲ ▲ ▲ ▒▓╬═════✦════▶",
        "                      /▓▒▓\\▄▒▓▓██████████▓▒▄▄▄▄▄▄▄◣  ░▒▓╬═══════> ",
        "                   ▲◢/▓▒█▒▓\\▓███████████▓▒▒▒▒▒▒▒▒▒▒▄▄▄      ✦   ⚡ ",
        "                  /▓\\▄▓▓██▓▄███████████▓▒▀▀▀▀▀▀▀▀▀▀◤              ",
        "                 /▓▒▓\\▓███████████████▓▒▌                         ",
        "              ▲ /▓▒█▒▓\\██████████══╬═══▓▒▄◣                       ",
        "             /▓\\▄▓▓██▓▄████████████████▓▓▒▒▄◣                     ",
        "          ▲ /▓▒▓\\███████████████═══╬════▒▒▓▒▒▄▄▄◣                 ",
        "         /▓\\▓▒█▒▓\\███████████████████▓▒▀▀▀▒▒▓▒▒▒▒▄▄▄▄▄>           ",
        "▲    ▲  /▓▒▓\\▓██▓▄█████████████═══╬═══▌   ◥▀▒▀▒▒▒▒▒▒▒▒▌>          ",
        "▓\\  /▓\\/▓▒█▒▓\\▒▓████████████████████▓▒▌     ▀ ◥▀▀▀▀▀▀▀>           ",
        "▒▓\\/▓▒▓\\▓▓██▓▄▓█▓████████████████████▓▒▄◣           ▲             ",
        "█▒▓\\▒█▒▓\\▒▒▒▓▓▓▓▒▓████████████████████▓▒▌           |             ",
        "██▓▄▓██▓▄▓▓▒▒▒▒▒▀▒▓████████████████████▓▒▄         _|_            ",
        "    ◥▀▀▀▒▒▒▀▀▀▀◤ ◥▒▓█████▓▓▓▓▓▓▓▓█████▓▒▌           |             ",
        "        ◥▀◤       ▐▒▓███▓▒▒▒▒▒▒▒▒▓████▓▒▌           |             ",
        "     ◢▄▄▄◣    ◢▄▄▄▒▓███▓▒▀▀▀▀▀▀▀▀▒▓████▓▒▄◣      ◢▄▄▄▄◣           ",
        "     █▒░▒█   ▄▒▒▒▒▓███▓▒◤  |     ▐▒▓███▓▒▒▒▄     █▒░░▒█     ◢▄▄▄◣ ",
        " ◢▄◣ █░▓░█    ◥▀▀▒▓██▓▒▌         ▐▒▓██▓▒▀▀◤◢▄▄▄◣ █░▓▓░█     █▒░▒█ ",
        " █▒█ █▓▒▓█ ◢▄◣   ◥▒▓▓▓▒◤       ◢▄◥▒▓▓▓▒◤   █▒░▒█ █▒▒░▒█ ◢▄◣ █░▓░█ ",
        " █░█ █░▒░█ █▒█    ◥▒▒▒◤▄◣ ◢▄▄◣ █▒░◥▒▒▒◤    █░▓░█ █░▓▒░█ █▒█ █▓▒▓█ ",
        " █▓█ █▒░▒█ █░█ ◢▄▄◣◥▀◤░▒█ █▒░█ █░▓▓◥▀◤◢▄▄◣ █▓▒▓█ █▒░░▒█ █░█ █░▒░█ ",
        "═════╬═════╬═════╬═════╬═════╬═════╬═════╬═════╬═════╬═════╬═════╬",
    )

    private val layerMask: List<String> = listOf(
        "                                                         E    E   ",
        "                                 H                                ",
        "                                HHH   BBBBBBBBBB                  ",
        "                             H HHHHH BBBBBBBBBBBBBBBBB            ",
        "                            HHHHHHHHHBBBBBBBEBBBBBBBBBBBB         ",
        "                           HHHHHHHHHHBBBBBBBBBBBBBBBBBBBB   E   E ",
        "                        M HHHHHHHBBBBBBBBBBBB B B B EEEEEEEEEEEE  ",
        "                       MMMHHHHHHHBBBBBBBBBB   B B B EEEEEEEEEEEEEE",
        "                      MMMMMBBBBBBBBBBBBBBBBBBBBBBBB  EEEEEEEEEEEE ",
        "                   MBMMMMMMMBBBBBBBBBBBBBBBBBBBBBBBBBB      E   E ",
        "                  MMMMMMMMMMBBBBBBBBBBBBBBBBBBBBBBBB              ",
        "                 MMMMMBBBBBBBBBBBBBBBBBBB                         ",
        "              L MMMMMMMBBBBBBBBBBBBBBBBBBBB                       ",
        "             LLLMMMMMMMBBBBBBBBBBBBBBBBBBBBBB                     ",
        "          L LLLLLBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB                 ",
        "         LLLLLLLLLBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB           ",
        "L    L  LLLLLLLLLLBBBBBBBBBBBBBBBBBBBBB   BBBBBBBBBBBBBB          ",
        "LL  LLLLLLLLLLBBBBBBBBBBBBBBBBBBBBBBBBB     B BBBBBBBBB           ",
        "LLLLLLLLLLLLLLBBBBBBBBBBBBBBBBBBBBBBBBBBB           S             ",
        "LLLLLLLLLBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB           S             ",
        "LLLLLLLLLBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB         SSS            ",
        "    BBBBBBBBBBBB BBBBBBBBBBBBBBBBBBBBBBBB           S             ",
        "        BBB       BBBBBBBBBBBBBBBBBBBBBBB           S             ",
        "     SSSSS    BBBBBBBBBBBBBBBBBBBBBBBBBBBBB      SSSSSS           ",
        "     SSSSS   BBBBBBBBBBBB  S     BBBBBBBBBBB     SSSSSS     SSSSS ",
        " SSS SSSSS    BBBBBBBBBB         BBBBBBBBBBSSSSS SSSSSS     SSSSS ",
        " SSS SSSSS SSS   BBBBBBB       SSBBBBBBB   SSSSS SSSSSS SSS SSSSS ",
        " SSS SSSSS SSS    BBBBBSS SSSS SSSBBBBB    SSSSS SSSSSS SSS SSSSS ",
        " SSS SSSSS SSS SSSSBBBSSS SSSS SSSSBBBSSSS SSSSS SSSSSS SSS SSSSS ",
        "SSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSS",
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
                'L' -> Layer.DORSAL_LOW
                'M' -> Layer.DORSAL_MID
                'H' -> Layer.DORSAL_HIGH
                'E' -> Layer.BEAM
                'S' -> Layer.SKYLINE
                else -> Layer.BODY
            }
            Cell(char = char, layer = layer)
        }
    }
}

private const val SHRINE_CYCLE_MILLIS = 3200
private const val SHRINE_PHASE_STEPS = 180f
private const val SHAKE_DURATION_MILLIS = 350f
private const val SHAKE_AMPLITUDE_PX = 5f
private const val EMBER_COUNT = 28

private fun chargePulse(phase: Float, peak: Float, width: Float = 0.16f): Float {
    val raw = abs(phase - peak)
    val distance = min(raw, 1f - raw)
    val t = (1f - distance / width).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun buildShrineArt(
    palette: KaijuPalette,
    phase: Float,
    chargeFlash: Boolean
): AnnotatedString {
    val lowPulse = if (chargeFlash) 1f else chargePulse(phase, 0.15f)
    val midPulse = if (chargeFlash) 1f else chargePulse(phase, 0.35f)
    val highPulse = if (chargeFlash) 1f else chargePulse(phase, 0.55f)
    val beamPulse = if (chargeFlash) 1f else chargePulse(phase, 0.75f, width = 0.22f)
    val breathe = 0.5f + 0.5f * sin(phase * 6.2831853f)

    val bodyColor = palette.primary.copy(alpha = 0.88f + 0.12f * breathe)
    val bodyShadow = Shadow(
        color = palette.primary.copy(alpha = 0.28f + 0.22f * breathe),
        blurRadius = 6f
    )
    val lowColor = lerp(palette.primary, palette.accent, 0.20f + 0.70f * lowPulse)
    val midColor = lerp(palette.primary, palette.accent, 0.20f + 0.70f * midPulse)
    val highColor = lerp(palette.primary, palette.accent, 0.20f + 0.70f * highPulse)
    val beamColor = lerp(palette.accent, Color.White, 0.15f + 0.65f * beamPulse)
    val skylineColor = palette.muted.copy(alpha = 0.88f)

    fun styleFor(layer: KaijuAsciiArt.Layer): SpanStyle = when (layer) {
        KaijuAsciiArt.Layer.BODY -> SpanStyle(color = bodyColor, shadow = bodyShadow)

        KaijuAsciiArt.Layer.DORSAL_LOW -> SpanStyle(
            color = lowColor,
            shadow = Shadow(
                color = palette.accent.copy(alpha = 0.12f + 0.82f * lowPulse),
                blurRadius = 6f + 10f * lowPulse
            )
        )

        KaijuAsciiArt.Layer.DORSAL_MID -> SpanStyle(
            color = midColor,
            shadow = Shadow(
                color = palette.accent.copy(alpha = 0.12f + 0.82f * midPulse),
                blurRadius = 6f + 10f * midPulse
            )
        )

        KaijuAsciiArt.Layer.DORSAL_HIGH -> SpanStyle(
            color = highColor,
            shadow = Shadow(
                color = palette.accent.copy(alpha = 0.12f + 0.82f * highPulse),
                blurRadius = 6f + 10f * highPulse
            )
        )

        KaijuAsciiArt.Layer.BEAM -> SpanStyle(
            color = beamColor,
            shadow = Shadow(
                color = palette.accent.copy(alpha = 0.25f + 0.75f * beamPulse),
                blurRadius = 8f + 16f * beamPulse
            )
        )

        KaijuAsciiArt.Layer.SKYLINE -> SpanStyle(color = skylineColor)
    }

    return buildAnnotatedString {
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
                withStyle(styleFor(layer)) { append(run) }
                col = end
            }
        }
    }
}

@Composable
fun KaijuAsciiShrinePage(
    pageIndicator: String,
    onPageIndicatorClick: () -> Unit,
    onRoar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current

    val infiniteTransition = rememberInfiniteTransition(label = "kaijuShrineCharge")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = SHRINE_CYCLE_MILLIS,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "kaijuShrinePhase"
    )

    var chargeFlash by remember { mutableStateOf(false) }
    var roarNonce by remember { mutableIntStateOf(0) }
    var shakeX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(roarNonce) {
        if (roarNonce > 0) {
            chargeFlash = true
            val startNanos = withFrameNanos { it }
            while (true) {
                val nowNanos = withFrameNanos { it }
                val elapsedMillis = (nowNanos - startNanos) / 1_000_000f
                if (elapsedMillis >= SHAKE_DURATION_MILLIS) break
                val decay = 1f - elapsedMillis / SHAKE_DURATION_MILLIS
                shakeX = sin(elapsedMillis * 0.11f) * SHAKE_AMPLITUDE_PX * decay
            }
            shakeX = 0f
            delay(700L)
            chargeFlash = false
        }
    }

    val triggerRoar: () -> Unit = {
        onRoar()
        roarNonce += 1
    }

    val quantizedPhase = (phase * SHRINE_PHASE_STEPS).roundToInt() / SHRINE_PHASE_STEPS
    val artText: AnnotatedString = remember(palette, quantizedPhase, chargeFlash) {
        buildShrineArt(palette, quantizedPhase, chargeFlash)
    }
    val beamPulse = if (chargeFlash) 1f else chargePulse(quantizedPhase, 0.75f, width = 0.22f)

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
            val fontSize = (maxWidth.value / (KaijuAsciiArt.LINE_WIDTH * 0.61f))
                .coerceIn(5.5f, 11.5f)
                .sp
            Box(
                modifier = Modifier
                    .graphicsLayer { translationX = shakeX }
                    .clickable(onClick = triggerRoar),
                contentAlignment = Alignment.Center
            ) {
                if (chargeFlash) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(palette.accent.copy(alpha = 0.10f))
                    )
                }
                AtomicEmberField(
                    phase = phase,
                    beamPulse = beamPulse,
                    modifier = Modifier.matchParentSize()
                )
                Text(
                    text = artText,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = fontSize,
                        lineHeight = fontSize * 1.08f,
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
                        style = MaterialTheme.typography.labelSmall.copy(
                            shadow = Shadow(
                                color = palette.accent,
                                blurRadius = 18f
                            )
                        ),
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

@Composable
private fun AtomicEmberField(
    phase: Float,
    beamPulse: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val beamColor = lerp(palette.accent, Color.White, 0.45f * beamPulse)
        for (i in 0 until EMBER_COUNT) {
            val seed = i * 0.6180339f
            val beamSide = i % 2 == 0
            val baseX = if (beamSide) {
                0.70f + ((i * 0.137f) % 1f) * 0.30f
            } else {
                0.04f + ((i * 0.173f) % 1f) * 0.44f
            }
            val baseY = if (beamSide) {
                0.16f + ((i * 0.191f) % 1f) * 0.36f
            } else {
                0.04f + ((i * 0.271f) % 1f) * 0.62f
            }
            val speed = 0.5f + (i % 5) * 0.16f
            val travel = (phase * speed + seed) % 1f
            val drift = sin(phase * 6.2831853f + seed * 9f) * 0.018f
            val x = ((baseX + drift + 1f) % 1f) * width
            val y = ((baseY - travel * 0.14f + 1f) % 1f) * height
            val twinkleWave = sin(phase * 12.566f + seed * 25f)
            val twinkle = 0.35f + 0.65f * twinkleWave * twinkleWave
            val alpha = if (beamSide) {
                (0.14f + 0.62f * beamPulse) * twinkle
            } else {
                0.20f * twinkle
            }
            val radius = (0.8f + (i % 4) * 0.5f) * density
            drawCircle(
                color = (if (beamSide) beamColor else palette.accent)
                    .copy(alpha = alpha.coerceIn(0f, 1f)),
                radius = radius,
                center = Offset(x, y)
            )
        }
    }
}
