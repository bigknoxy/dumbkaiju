package io.github.bigknoxy.dumbkaiju.terminal

/**
 * Special keys that can be sent to the remote PTY.
 */
enum class TerminalKey(
    val bytes: ByteArray,
    val label: String
) {
    CTRL_C(byteArrayOf(0x03), "CTRL+C"),
    ESC(byteArrayOf(0x1B), "ESC"),
    TAB(byteArrayOf(0x09), "TAB"),
    UP(byteArrayOf(0x1B, 0x5B, 0x41), "\u2191"),
    DOWN(byteArrayOf(0x1B, 0x5B, 0x42), "\u2193"),
    LEFT(byteArrayOf(0x1B, 0x5B, 0x44), "\u2190"),
    RIGHT(byteArrayOf(0x1B, 0x5B, 0x43), "\u2192"),
    CTRL_BACKSLASH(byteArrayOf(0x1C), "CTRL+\\"),
    ENTER(byteArrayOf(0x0D), "ENTER")
}
