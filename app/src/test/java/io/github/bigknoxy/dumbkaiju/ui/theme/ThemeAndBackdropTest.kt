package io.github.bigknoxy.dumbkaiju.ui.theme

import io.github.bigknoxy.dumbkaiju.data.KaijuBackdropStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndBackdropTest {

    @Test
    fun themeModes_includeAllNineDesignerThemes() {
        val expected = listOf(
            KaijuThemeMode.SHOWA_CRT,
            KaijuThemeMode.HEISEI_SHIN,
            KaijuThemeMode.PIXEL_8BIT,
            KaijuThemeMode.AMBER_RADAR,
            KaijuThemeMode.PACIFIC_BACKLIGHT,
            KaijuThemeMode.GLACIER_ICE,
            KaijuThemeMode.EINK_PAPER,
            KaijuThemeMode.BSOD_CRASH,
            KaijuThemeMode.PRISM_SHRIEK
        )
        assertEquals(9, KaijuThemeMode.entries.size)
        assertEquals(expected, KaijuThemeMode.entries.toList())
    }

    @Test
    fun themePalettes_haveUniqueDisplayNamesAndBadges() {
        val palettes = KaijuThemeMode.entries.map { paletteForMode(it) }
        assertEquals(
            KaijuThemeMode.entries.size,
            palettes.map { it.displayName }.toSet().size
        )
        assertEquals(
            KaijuThemeMode.entries.size,
            palettes.map { it.headerBadge }.toSet().size
        )
        palettes.forEach { palette ->
            assertTrue(palette.displayName.isNotBlank())
            assertTrue(palette.headerBadge.isNotBlank())
            assertTrue(palette.statusLabel.isNotBlank())
            assertTrue(palette.borderWidthDp > 0f)
        }
        assertNotSame(paletteForMode(KaijuThemeMode.SHOWA_CRT), paletteForMode(KaijuThemeMode.AMBER_RADAR))
    }

    @Test
    fun themePalettes_isLightFlagsMatchLightSurfaceThemes() {
        val expectedLight = setOf(
            KaijuThemeMode.PIXEL_8BIT,
            KaijuThemeMode.PACIFIC_BACKLIGHT,
            KaijuThemeMode.GLACIER_ICE,
            KaijuThemeMode.EINK_PAPER
        )
        KaijuThemeMode.entries.forEach { mode ->
            val palette = paletteForMode(mode)
            if (mode in expectedLight) {
                assertTrue("${mode.name} should be light", palette.isLight)
            } else {
                assertFalse("${mode.name} should be dark", palette.isLight)
            }
        }
        assertEquals(4, KaijuThemeMode.entries.count { paletteForMode(it).isLight })
        assertEquals(5, KaijuThemeMode.entries.count { !paletteForMode(it).isLight })
    }

    @Test
    fun themePalettes_coreTokensAreNonTransparent() {
        KaijuThemeMode.entries.forEach { mode ->
            val palette = paletteForMode(mode)
            val coreTokens = mapOf(
                "background" to palette.background,
                "surface" to palette.surface,
                "surfaceElevated" to palette.surfaceElevated,
                "primary" to palette.primary,
                "onPrimary" to palette.onPrimary,
                "accent" to palette.accent,
                "muted" to palette.muted,
                "border" to palette.border,
                "gridLine" to palette.gridLine,
                "danger" to palette.danger
            )
            coreTokens.forEach { (name, color) ->
                assertTrue(
                    "${mode.name}.$name must be non-transparent",
                    color.alpha > 0f
                )
            }
            assertEquals("${mode.name}.background must be opaque", 1f, palette.background.alpha, 0.0001f)
            assertEquals("${mode.name}.primary must be opaque", 1f, palette.primary.alpha, 0.0001f)
            assertEquals("${mode.name}.accent must be opaque", 1f, palette.accent.alpha, 0.0001f)
        }
    }

    @Test
    fun themeMode_roundTripsByNameWithFallback() {
        KaijuThemeMode.entries.forEach { mode ->
            assertEquals(mode, KaijuThemeMode.fromName(mode.name))
            assertEquals(mode, KaijuThemeMode.fromName(mode.name.lowercase()))
        }
        assertEquals(KaijuThemeMode.SHOWA_CRT, KaijuThemeMode.fromName(null))
        assertEquals(KaijuThemeMode.SHOWA_CRT, KaijuThemeMode.fromName(""))
        assertEquals(KaijuThemeMode.SHOWA_CRT, KaijuThemeMode.fromName("UNKNOWN_THEME"))
    }

    @Test
    fun versionedHeaderBadge_nonBlankForAllThemes() {
        KaijuThemeMode.entries.forEach { mode ->
            val badge = versionedHeaderBadge(mode, "1.2.3")
            assertTrue(badge.isNotBlank())
            assertTrue(badge.contains("1.2.3"))
        }
    }

    @Test
    fun backdropStyles_includeAllSixPureCanvasBackdrops() {
        val expected = listOf(
            KaijuBackdropStyle.RADAR,
            KaijuBackdropStyle.HORIZON_GRID,
            KaijuBackdropStyle.TOKYO_SKYLINE,
            KaijuBackdropStyle.DITHER_MOON,
            KaijuBackdropStyle.CRT_MONITOR,
            KaijuBackdropStyle.WIREFRAME_GLOBE
        )
        assertEquals(6, KaijuBackdropStyle.entries.size)
        assertEquals(expected, KaijuBackdropStyle.entries.toList())
    }

    @Test
    fun backdropStyle_roundTripsByNameWithFallback() {
        KaijuBackdropStyle.entries.forEach { style ->
            assertEquals(style, KaijuBackdropStyle.fromName(style.name))
            assertEquals(style, KaijuBackdropStyle.fromName(style.name.lowercase()))
        }
        assertEquals(KaijuBackdropStyle.HORIZON_GRID, KaijuBackdropStyle.fromName("horizon_grid"))
        assertEquals(KaijuBackdropStyle.RADAR, KaijuBackdropStyle.fromName(null))
        assertEquals(KaijuBackdropStyle.RADAR, KaijuBackdropStyle.fromName(""))
        assertEquals(KaijuBackdropStyle.RADAR, KaijuBackdropStyle.fromName("UNKNOWN_BACKDROP"))
    }
}
