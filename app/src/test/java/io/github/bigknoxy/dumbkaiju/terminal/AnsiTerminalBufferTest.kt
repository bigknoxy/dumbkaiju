package io.github.bigknoxy.dumbkaiju.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnsiTerminalBufferTest {

    @Test
    fun plainLines_arePreserved() {
        val buffer = AnsiTerminalBuffer()
        buffer.append("alpha\nbeta\ngamma")
        assertEquals(listOf("alpha", "beta", "gamma"), buffer.lines())
        assertEquals("alpha\nbeta\ngamma", buffer.snapshotText())
    }

    @Test
    fun crlf_startsNewLineWithoutExtraCarriageGlyph() {
        val buffer = AnsiTerminalBuffer()
        buffer.append("first\r\nsecond\r\nthird")
        assertEquals(listOf("first", "second", "third"), buffer.lines())
    }

    @Test
    fun carriageReturn_overwritesCurrentLineFromStart() {
        val buffer = AnsiTerminalBuffer()
        buffer.append("hello\rworld")
        assertEquals(listOf("world"), buffer.lines())

        buffer.clear()
        buffer.append("abcdef\rXY")
        assertEquals(listOf("XYcdef"), buffer.lines())
    }

    @Test
    fun backspace_movesBackAndErasesPreviousCharacter() {
        val buffer = AnsiTerminalBuffer()
        buffer.append("abc\bX")
        assertEquals(listOf("abX"), buffer.lines())

        buffer.clear()
        buffer.append("abc\b\bZ")
        assertEquals(listOf("aZ"), buffer.lines())
    }

    @Test
    fun sgrSequences_areStrippedWhileTextRemains() {
        val buffer = AnsiTerminalBuffer()
        buffer.append("\u001B[32mgreen\u001B[0m \u001B[1;38;5;208morange\u001B[0m")
        assertEquals(listOf("green orange"), buffer.lines())
    }

    @Test
    fun clearScreenSequence_clearsBuffer() {
        val buffer = AnsiTerminalBuffer()
        buffer.append("line1\nline2")
        buffer.append("\u001B[2J")
        assertTrue(buffer.lines().isEmpty())
        assertEquals("", buffer.snapshotText())

        buffer.append("fresh")
        assertEquals(listOf("fresh"), buffer.lines())
    }

    @Test
    fun osc7501StatusSequence_isStripped() {
        val buffer = AnsiTerminalBuffer()
        buffer.append("before\u001B]7501;state=idle;msg=ok\u0007after")
        assertEquals(listOf("beforeafter"), buffer.lines())

        buffer.clear()
        buffer.append("\u001B]7501;state=busy\u001B\\prompt$ ")
        assertEquals(listOf("prompt$ "), buffer.lines())
    }

    @Test
    fun maxLines_keepsMostRecentLines() {
        val buffer = AnsiTerminalBuffer(maxLines = 3)
        buffer.append("1\n2\n3\n4\n5")
        assertEquals(listOf("3", "4", "5"), buffer.lines())

        buffer.clear()
        for (i in 1..10) {
            buffer.append("line$i\n")
        }
        assertEquals(listOf("line8", "line9", "line10"), buffer.lines())
    }

    @Test
    fun eraseInLineAndCursorPosition_areHandled() {
        val buffer = AnsiTerminalBuffer()
        buffer.append("hello world\u001B[6G\u001B[K")
        assertEquals(listOf("hello"), buffer.lines())

        buffer.clear()
        buffer.append("first\nsecond\u001B[1;1HP")
        assertEquals(listOf("Pirst", "second"), buffer.lines())
    }

    @Test
    fun tab_expandsToFourSpaces() {
        val buffer = AnsiTerminalBuffer()
        buffer.append("a\tb")
        assertEquals(listOf("a    b"), buffer.lines())
    }
}
