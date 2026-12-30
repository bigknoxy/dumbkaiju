package io.github.bigknoxy.dumbkaiju.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KaijuAsciiArtTest {

    @Test
    fun artHasEnoughLinesAndEveryLineMatchesExactWidth() {
        val lines = KaijuAsciiArt.lines
        assertTrue("Expected ASCII shrine art to be non-empty", lines.isNotEmpty())
        assertTrue("Expected at least 18 lines, got ${lines.size}", lines.size >= 18)
        lines.forEachIndexed { index, line ->
            assertEquals(
                "Line $index must be padded to exact LINE_WIDTH",
                KaijuAsciiArt.LINE_WIDTH,
                line.length
            )
        }
    }

    @Test
    fun artContainsAccentDorsalPlatesAndAtomicBreathCharacters() {
        val allArt = KaijuAsciiArt.lines.joinToString("\n")
        val accentChars = KaijuAsciiArt.rows
            .flatten()
            .filter { it.layer == KaijuAsciiArt.Layer.ACCENT }
            .map { it.char }
            .toSet()

        assertTrue("Expected jagged dorsal plate glyphs", accentChars.any { it == '▲' || it == '/' || it == '▓' })
        assertTrue("Expected atomic breath beam glyphs", accentChars.any { it == '╬' || it == '═' || it == '░' })
        assertTrue("Expected atomic breath core in art text", allArt.contains("═══╬═══>>>"))
        assertTrue("Expected dorsal plate glyphs in art text", allArt.contains('▲'))
        assertTrue("Expected primary silhouette glyphs", allArt.contains('█') && allArt.contains('▓'))
        assertTrue("Expected muted skyline/horizon glyphs", allArt.contains('▂') || allArt.contains('▔'))
    }
}
