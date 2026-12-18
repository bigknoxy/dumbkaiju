package io.github.bigknoxy.dumbkaiju.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class KaijuThemeMode {
    SHOWA_CRT,
    HEISEI_SHIN,
    PIXEL_8BIT
}

@Immutable
data class KaijuPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val onPrimary: Color,
    val accent: Color,
    val muted: Color,
    val border: Color,
    val gridLine: Color,
    val danger: Color,
    val headerBadge: String,
    val statusLabel: String,
    val displayName: String,
    val borderWidthDp: Float,
    val isLightBackground: Boolean
)

val ShowaCrtPalette = KaijuPalette(
    background = Color(0xFF000000),
    surface = Color(0xFF050E05),
    surfaceElevated = Color(0xFF0B1C0B),
    primary = Color(0xFF33FF33),
    onPrimary = Color(0xFF000000),
    accent = Color(0xFFFFB000),
    muted = Color(0xFF209920),
    border = Color(0xFF33FF33),
    gridLine = Color.Transparent,
    danger = Color(0xFFFF4D4D),
    headerBadge = "[MONARCH-TERM]",
    statusLabel = "CRT PHOSPHOR // ONLINE",
    displayName = "SHOWA CRT",
    borderWidthDp = 1f,
    isLightBackground = false
)

val HeiseiShinPalette = KaijuPalette(
    background = Color(0xFF0A0A0A),
    surface = Color(0xFF121212),
    surfaceElevated = Color(0xFF1B1B1B),
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF0A0A0A),
    accent = Color(0xFFE60012),
    muted = Color(0xFF9E9E9E),
    border = Color(0xFF3A3A3A),
    gridLine = Color(0x1EFFFFFF),
    danger = Color(0xFFE60012),
    headerBadge = "THREAT LEVEL // NOMINAL",
    statusLabel = "STATUS: ACTIVE",
    displayName = "HEISEI SHIN",
    borderWidthDp = 1f,
    isLightBackground = false
)

val Pixel8BitPalette = KaijuPalette(
    background = Color(0xFF9BBC0F),
    surface = Color(0xFF8BAC0F),
    surfaceElevated = Color(0xFF8BAC0F),
    primary = Color(0xFF0F380F),
    onPrimary = Color(0xFF9BBC0F),
    accent = Color(0xFF306230),
    muted = Color(0xFF306230),
    border = Color(0xFF0F380F),
    gridLine = Color.Transparent,
    danger = Color(0xFF0F380F),
    headerBadge = "[DMG-01 // KAIJU-OS]",
    statusLabel = "DOT MATRIX: READY",
    displayName = "8-BIT PIXEL",
    borderWidthDp = 2f,
    isLightBackground = true
)

fun paletteForMode(mode: KaijuThemeMode): KaijuPalette = when (mode) {
    KaijuThemeMode.SHOWA_CRT -> ShowaCrtPalette
    KaijuThemeMode.HEISEI_SHIN -> HeiseiShinPalette
    KaijuThemeMode.PIXEL_8BIT -> Pixel8BitPalette
}

fun versionedHeaderBadge(mode: KaijuThemeMode, version: String): String = when (mode) {
    KaijuThemeMode.SHOWA_CRT -> "[MONARCH-TERM v$version]"
    KaijuThemeMode.HEISEI_SHIN -> "THREAT // NOMINAL v$version"
    KaijuThemeMode.PIXEL_8BIT -> "[DMG-01 // OS v$version]"
}

val LocalKaijuPalette = staticCompositionLocalOf { ShowaCrtPalette }
val LocalKaijuThemeMode = staticCompositionLocalOf { KaijuThemeMode.SHOWA_CRT }
val LocalScanlinesEnabled = staticCompositionLocalOf { true }

private val KaijuTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = 2.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 1.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.8.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp
    )
)

private val KaijuShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

@Composable
fun KaijuTheme(
    mode: KaijuThemeMode = KaijuThemeMode.SHOWA_CRT,
    scanlinesEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = paletteForMode(mode)
    val colorScheme = if (palette.isLightBackground) {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.accent,
            onSecondary = palette.onPrimary,
            background = palette.background,
            onBackground = palette.primary,
            surface = palette.surface,
            onSurface = palette.primary,
            error = palette.danger
        )
    } else {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.accent,
            onSecondary = palette.onPrimary,
            background = palette.background,
            onBackground = palette.primary,
            surface = palette.surface,
            onSurface = palette.primary,
            error = palette.danger
        )
    }

    CompositionLocalProvider(
        LocalKaijuPalette provides palette,
        LocalKaijuThemeMode provides mode,
        LocalScanlinesEnabled provides scanlinesEnabled
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KaijuTypography,
            shapes = KaijuShapes,
            content = content
        )
    }
}

fun Modifier.crtScanlines(
    enabled: Boolean,
    lineColor: Color = Color(0x40000000)
): Modifier = if (!enabled) {
    this
} else {
    drawWithContent {
        drawContent()
        val stepPx = 4.dp.toPx().coerceAtLeast(3f)
        val strokePx = 1.dp.toPx().coerceAtLeast(1f)
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokePx
            )
            y += stepPx
        }
    }
}

fun Modifier.heiseiGridOverlay(
    enabled: Boolean,
    gridColor: Color = Color(0x1EFFFFFF)
): Modifier = if (!enabled) {
    this
} else {
    drawBehind {
        val spacing = 28.dp.toPx().coerceAtLeast(16f)
        val stroke = 1f
        var x = 0f
        while (x <= size.width) {
            drawLine(
                color = gridColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = stroke
            )
            x += spacing
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = stroke
            )
            y += spacing
        }
    }
}

fun kaijuBorder(palette: KaijuPalette, accent: Boolean = false): BorderStroke {
    return BorderStroke(
        width = palette.borderWidthDp.dp,
        color = if (accent) palette.accent else palette.border
    )
}
