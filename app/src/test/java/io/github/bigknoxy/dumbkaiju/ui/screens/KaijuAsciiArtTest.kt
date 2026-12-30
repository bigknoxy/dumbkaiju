package io.github.bigknoxy.dumbkaiju.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KaijuAsciiArtTest {

    @Test
    fun artIsHighResolutionWithExactUniformWidth() {
        val lines = KaijuAsciiArt.lines
        assertTrue(
            "Expected LINE_WIDTH >= 60, got ${KaijuAsciiArt.LINE_WIDTH}",
            KaijuAsciiArt.LINE_WIDTH >= 60
        )
        assertTrue(
            "Expected at least 26 lines, got ${lines.size}",
            lines.size >= 26
        )
        assertTrue(
            "Expected 28..34 lines, got ${lines.size}",
            lines.size in 28..34
        )
        lines.forEachIndexed { index, line ->
            assertEquals(
                "Line $index must be padded to exact LINE_WIDTH",
                KaijuAsciiArt.LINE_WIDTH,
                line.length
            )
        }
        assertEquals("Row count must match line count", lines.size, KaijuAsciiArt.rows.size)
        KaijuAsciiArt.rows.forEachIndexed { index, row ->
            assertEquals("Row $index must have LINE_WIDTH cells", KaijuAsciiArt.LINE_WIDTH, row.size)
        }
    }

    @Test
    fun artContainsBodyDorsalBeamAndSkylineLayers() {
        val allCells = KaijuAsciiArt.rows.flatten()

        KaijuAsciiArt.Layer.entries.forEach { layer ->
            assertTrue(
                "Expected layer $layer to be present in art",
                allCells.any { it.layer == layer }
            )
        }

        val dorsalCells = allCells.filter {
            it.layer == KaijuAsciiArt.Layer.DORSAL_LOW ||
                it.layer == KaijuAsciiArt.Layer.DORSAL_MID ||
                it.layer == KaijuAsciiArt.Layer.DORSAL_HIGH
        }
        assertTrue(
            "Expected jagged crystal dorsal glyphs",
            dorsalCells.any { it.char == '▲' || it.char == '/' || it.char == '▓' }
        )

        val beamCells = allCells.filter { it.layer == KaijuAsciiArt.Layer.BEAM }
        assertTrue(
            "Expected atomic beam core glyphs",
            beamCells.any { it.char == '╬' || it.char == '═' }
        )
        assertTrue(
            "Expected atomic beam plasma/ember glyphs",
            beamCells.any { it.char == '✦' || it.char == '⚡' || it.char == '>' }
        )
        val beamRightSide = KaijuAsciiArt.rows.flatMapIndexed { _, row ->
            row.mapIndexedNotNull { col, cell ->
                if (cell.layer == KaijuAsciiArt.Layer.BEAM) col else null
            }
        }
        assertTrue(
            "Expected beam to shoot right from the jaws",
            beamRightSide.any { it >= KaijuAsciiArt.LINE_WIDTH - 10 }
        )

        val skylineCells = allCells.filter { it.layer == KaijuAsciiArt.Layer.SKYLINE }
        assertTrue(
            "Expected detailed skyline glyphs",
            skylineCells.any { it.char == '█' || it.char == '░' || it.char == '▒' }
        )
        val skylineRows = KaijuAsciiArt.rows.mapIndexedNotNull { rowIndex, row ->
            if (row.any { it.layer == KaijuAsciiArt.Layer.SKYLINE }) rowIndex else null
        }
        assertTrue(
            "Expected skyline to sit at the base of the art",
            (skylineRows.maxOrNull() ?: -1) >= KaijuAsciiArt.lines.size - 6
        )

        val bodyCells = allCells.filter { it.layer == KaijuAsciiArt.Layer.BODY }
        assertTrue(
            "Expected primary silhouette glyphs",
            bodyCells.any { it.char == '█' || it.char == '▓' || it.char == '▒' }
        )
    }

    @Test
    fun dorsalPlateLayersProgressFromTailToNeck() {
        fun meanColumn(layer: KaijuAsciiArt.Layer): Float {
            val columns = KaijuAsciiArt.rows.flatMapIndexed { _, row ->
                row.mapIndexedNotNull { col, cell -> if (cell.layer == layer) col else null }
            }
            assertTrue("Expected $layer cells", columns.isNotEmpty())
            return columns.average().toFloat()
        }

        val low = meanColumn(KaijuAsciiArt.Layer.DORSAL_LOW)
        val mid = meanColumn(KaijuAsciiArt.Layer.DORSAL_MID)
        val high = meanColumn(KaijuAsciiArt.Layer.DORSAL_HIGH)
        assertTrue("Dorsal low should sit left of mid ($low vs $mid)", low < mid)
        assertTrue("Dorsal mid should sit left of high ($mid vs $high)", mid < high)

        fun minRow(layer: KaijuAsciiArt.Layer): Int {
            val rows = KaijuAsciiArt.rows.mapIndexedNotNull { rowIndex, row ->
                if (row.any { it.layer == layer }) rowIndex else null
            }
            return rows.minOrNull() ?: Int.MAX_VALUE
        }
        assertTrue("High dorsal fins should reach above mid dorsal fins", minRow(KaijuAsciiArt.Layer.DORSAL_HIGH) < minRow(KaijuAsciiArt.Layer.DORSAL_MID))
        assertTrue("Mid dorsal fins should reach above low dorsal fins", minRow(KaijuAsciiArt.Layer.DORSAL_MID) < minRow(KaijuAsciiArt.Layer.DORSAL_LOW))
    }
}
