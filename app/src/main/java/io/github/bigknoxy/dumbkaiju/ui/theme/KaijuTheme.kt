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
    PIXEL_8BIT,
    AMBER_RADAR,
    PACIFIC_BACKLIGHT,
    GLACIER_ICE,
    EINK_PAPER,
    BSOD_CRASH,
    PRISM_SHRIEK;

    companion object {
        fun fromName(raw: String?): KaijuThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SHOWA_CRT
    }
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
    val isLight: Boolean
)

val ShowaCrtPalette = KaijuPalette(
    background = Color(0xFF06120B),
    surface = Color(0xFF0B1C12),
    surfaceElevated = Color(0xFF102519),
    primary = Color(0xFF4CE88A),
    onPrimary = Color(0xFF06120B),
    accent = Color(0xFFE5A93B),
    muted = Color(0xFF2D7A4E),
    border = Color(0xFF1F5E39),
    gridLine = Color(0x1F4CE88A),
    danger = Color(0xFFFF5A5A),
    headerBadge = "[MONARCH-TERM]",
    statusLabel = "CRT PHOSPHOR // ONLINE",
    displayName = "SHOWA CRT",
    borderWidthDp = 1f,
    isLight = false
)

val HeiseiShinPalette = KaijuPalette(
    background = Color(0xFF0A0A0C),
    surface = Color(0xFF131317),
    surfaceElevated = Color(0xFF1B1B21),
    primary = Color(0xFFF2F2F4),
    onPrimary = Color(0xFF0A0A0C),
    accent = Color(0xFFE6192E),
    muted = Color(0xFF8E8E98),
    border = Color(0xFF383842),
    gridLine = Color(0x24F2F2F4),
    danger = Color(0xFFE6192E),
    headerBadge = "THREAT LEVEL // NOMINAL",
    statusLabel = "STATUS: ACTIVE",
    displayName = "HEISEI SHIN",
    borderWidthDp = 1f,
    isLight = false
)

val Pixel8BitPalette = KaijuPalette(
    background = Color(0xFFC2C89E),
    surface = Color(0xFFB2BA8B),
    surfaceElevated = Color(0xFFA6AE80),
    primary = Color(0xFF182B18),
    onPrimary = Color(0xFFC2C89E),
    accent = Color(0xFF2D4A28),
    muted = Color(0xFF4D6344),
    border = Color(0xFF334B2D),
    gridLine = Color(0x33182B18),
    danger = Color(0xFF6B1F1F),
    headerBadge = "[DMG-01 // KAIJU-OS]",
    statusLabel = "DOT MATRIX: READY",
    displayName = "8-BIT PIXEL",
    borderWidthDp = 2f,
    isLight = true
)

val AmberRadarPalette = KaijuPalette(
    background = Color(0xFF161008),
    surface = Color(0xFF21180C),
    surfaceElevated = Color(0xFF2C2010),
    primary = Color(0xFFE0A44A),
    onPrimary = Color(0xFF161008),
    accent = Color(0xFFF5C978),
    muted = Color(0xFF8C6630),
    border = Color(0xFF59401E),
    gridLine = Color(0x26E0A44A),
    danger = Color(0xFFE05A3A),
    headerBadge = "[AMBER SCAN // RADAR]",
    statusLabel = "AMBER RADAR // TRACKING",
    displayName = "AMBER RADAR",
    borderWidthDp = 1f,
    isLight = false
)

val PacificBacklightPalette = KaijuPalette(
    background = Color(0xFF7AB8A8),
    surface = Color(0xFF6CA999),
    surfaceElevated = Color(0xFF5F998A),
    primary = Color(0xFF0E2826),
    onPrimary = Color(0xFF7AB8A8),
    accent = Color(0xFF071A19),
    muted = Color(0xFF2B5752),
    border = Color(0xFF1C423E),
    gridLine = Color(0x260E2826),
    danger = Color(0xFF8B1E1E),
    headerBadge = "[PACIFIC // BACKLIGHT]",
    statusLabel = "PACIFIC BACKLIGHT // ONLINE",
    displayName = "PACIFIC BACKLIGHT",
    borderWidthDp = 1f,
    isLight = true
)

val GlacierIcePalette = KaijuPalette(
    background = Color(0xFF9FB5C9),
    surface = Color(0xFF8FA6BC),
    surfaceElevated = Color(0xFF829AB2),
    primary = Color(0xFF122030),
    onPrimary = Color(0xFF9FB5C9),
    accent = Color(0xFF0A1420),
    muted = Color(0xFF3D546B),
    border = Color(0xFF2B4055),
    gridLine = Color(0x26122030),
    danger = Color(0xFF7A1F2B),
    headerBadge = "[GLACIER // ICE]",
    statusLabel = "GLACIER ICE // NOMINAL",
    displayName = "GLACIER ICE",
    borderWidthDp = 1f,
    isLight = true
)

val EInkPaperPalette = KaijuPalette(
    background = Color(0xFFD8D6CE),
    surface = Color(0xFFCBC9C0),
    surfaceElevated = Color(0xFFBEBBB1),
    primary = Color(0xFF1A1A18),
    onPrimary = Color(0xFFD8D6CE),
    accent = Color(0xFF000000),
    muted = Color(0xFF5C5B55),
    border = Color(0xFF3D3C38),
    gridLine = Color(0x261A1A18),
    danger = Color(0xFF7A1A1A),
    headerBadge = "[E-INK // PAPER]",
    statusLabel = "E-INK PAPER // READY",
    displayName = "E-INK PAPER",
    borderWidthDp = 1f,
    isLight = true
)

val BsodCrashPalette = KaijuPalette(
    background = Color(0xFF0B1FB8),
    surface = Color(0xFF081794),
    surfaceElevated = Color(0xFF061273),
    primary = Color(0xFFF2F5FF),
    onPrimary = Color(0xFF0B1FB8),
    accent = Color(0xFF8CE8FF),
    muted = Color(0xFF9BB0F5),
    border = Color(0xFF5C78E8),
    gridLine = Color(0x268CE8FF),
    danger = Color(0xFFFF5A8A),
    headerBadge = "[FATAL // KAIJU_CRASH]",
    statusLabel = "BSOD // RECOVERY CONSOLE",
    displayName = "BSOD CRASH",
    borderWidthDp = 1f,
    isLight = false
)

val PrismShriekPalette = KaijuPalette(
    background = Color(0xFF0C154A),
    surface = Color(0xFF142066),
    surfaceElevated = Color(0xFF1B2A7D),
    primary = Color(0xFF4CE4FF),
    onPrimary = Color(0xFF0C154A),
    accent = Color(0xFFFF4D8D),
    muted = Color(0xFF8A9BE8),
    border = Color(0xFF394FB8),
    gridLine = Color(0x264CE4FF),
    danger = Color(0xFFFF4D8D),
    headerBadge = "[PRISM-SHRIEK]",
    statusLabel = "PRISM SHRIEK // SPECTRUM LOCK",
    displayName = "PRISM SHRIEK",
    borderWidthDp = 1f,
    isLight = false
)

fun paletteForMode(mode: KaijuThemeMode): KaijuPalette = when (mode) {
    KaijuThemeMode.SHOWA_CRT -> ShowaCrtPalette
    KaijuThemeMode.HEISEI_SHIN -> HeiseiShinPalette
    KaijuThemeMode.PIXEL_8BIT -> Pixel8BitPalette
    KaijuThemeMode.AMBER_RADAR -> AmberRadarPalette
    KaijuThemeMode.PACIFIC_BACKLIGHT -> PacificBacklightPalette
    KaijuThemeMode.GLACIER_ICE -> GlacierIcePalette
    KaijuThemeMode.EINK_PAPER -> EInkPaperPalette
    KaijuThemeMode.BSOD_CRASH -> BsodCrashPalette
    KaijuThemeMode.PRISM_SHRIEK -> PrismShriekPalette
}

fun versionedHeaderBadge(mode: KaijuThemeMode, version: String): String = when (mode) {
    KaijuThemeMode.SHOWA_CRT -> "[MONARCH-TERM v$version]"
    KaijuThemeMode.HEISEI_SHIN -> "THREAT // NOMINAL v$version"
    KaijuThemeMode.PIXEL_8BIT -> "[DMG-01 // OS v$version]"
    KaijuThemeMode.AMBER_RADAR -> "[AMBER RADAR v$version]"
    KaijuThemeMode.PACIFIC_BACKLIGHT -> "[PACIFIC BACKLIGHT v$version]"
    KaijuThemeMode.GLACIER_ICE -> "[GLACIER ICE v$version]"
    KaijuThemeMode.EINK_PAPER -> "[E-INK PAPER v$version]"
    KaijuThemeMode.BSOD_CRASH -> "[BSOD CRASH v$version]"
    KaijuThemeMode.PRISM_SHRIEK -> "[PRISM SHRIEK v$version]"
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
    val colorScheme = if (palette.isLight) {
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
