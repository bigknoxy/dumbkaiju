package io.github.bigknoxy.dumbkaiju.terminal

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class TerminalKeyTest {

    @Test
    fun controlKeys_haveExpectedByteSequences() {
        assertArrayEquals(byteArrayOf(0x03), TerminalKey.CTRL_C.bytes)
        assertArrayEquals(byteArrayOf(0x1B), TerminalKey.ESC.bytes)
        assertArrayEquals(byteArrayOf(0x09), TerminalKey.TAB.bytes)
        assertArrayEquals(byteArrayOf(0x1C), TerminalKey.CTRL_BACKSLASH.bytes)
        assertArrayEquals(byteArrayOf(0x0D), TerminalKey.ENTER.bytes)
    }

    @Test
    fun enterKey_usesCarriageReturn() {
        assertArrayEquals(byteArrayOf(0x0D), TerminalKey.ENTER.bytes)
    }

    @Test
    fun arrowKeys_useAnsiCsiSequences() {
        assertArrayEquals(byteArrayOf(0x1B, '['.code.toByte(), 'A'.code.toByte()), TerminalKey.UP.bytes)
        assertArrayEquals(byteArrayOf(0x1B, '['.code.toByte(), 'B'.code.toByte()), TerminalKey.DOWN.bytes)
        assertArrayEquals(byteArrayOf(0x1B, '['.code.toByte(), 'C'.code.toByte()), TerminalKey.RIGHT.bytes)
        assertArrayEquals(byteArrayOf(0x1B, '['.code.toByte(), 'D'.code.toByte()), TerminalKey.LEFT.bytes)
    }

    @Test
    fun labels_areNonBlank() {
        TerminalKey.entries.forEach { key ->
            org.junit.Assert.assertTrue(key.label.isNotBlank())
        }
    }
}
