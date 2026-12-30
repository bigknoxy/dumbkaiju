package io.github.bigknoxy.dumbkaiju.terminal

/**
 * Pure-Kotlin deterministic VT100/ANSI stream parser and bounded scrollback buffer.
 *
 * The parser is intentionally UI-free so it can be fed arbitrary SSH byte streams and
 * unit tested on the JVM. Escape sequences that are not explicitly interpreted are
 * stripped so terminal control garbage never leaks into rendered output.
 */
class AnsiTerminalBuffer(
    maxLines: Int = 500
) {
    private val maxLines: Int = maxLines.coerceAtLeast(1)

    private val rows = mutableListOf(StringBuilder().append(""))
    private var cursorRow: Int = 0
    private var cursorCol: Int = 0

    private var parserState: ParserState = ParserState.NORMAL
    private val csiBuffer = StringBuilder()

    private enum class ParserState {
        NORMAL,
        ESCAPE,
        CSI,
        OSC,
        OSC_ESCAPE,
        CHARSET
    }

    fun append(text: String) {
        for (ch in text) {
            consume(ch)
        }
        trimToMaxLines()
    }

    fun clear() {
        rows.clear()
        rows.add(StringBuilder())
        cursorRow = 0
        cursorCol = 0
    }

    fun lines(): List<String> {
        if (rows.size == 1 && rows[0].isEmpty()) return emptyList()
        if (rows.isNotEmpty() && rows.last().isEmpty()) {
            return rows.dropLast(1).map { it.toString() }
        }
        return rows.map { it.toString() }
    }

    fun snapshotText(): String = lines().joinToString("\n")

    private fun consume(ch: Char) {
        when (parserState) {
            ParserState.NORMAL -> consumeNormal(ch)
            ParserState.ESCAPE -> consumeEscape(ch)
            ParserState.CSI -> consumeCsi(ch)
            ParserState.OSC -> consumeOsc(ch)
            ParserState.OSC_ESCAPE -> consumeOscEscape(ch)
            ParserState.CHARSET -> parserState = ParserState.NORMAL
        }
    }

    private fun consumeNormal(ch: Char) {
        when (ch) {
            '\u001B' -> parserState = ParserState.ESCAPE
            '\r' -> cursorCol = 0
            '\n' -> newLine()
            '\b' -> backspace()
            '\t' -> repeat(TAB_WIDTH) { writeChar(' ') }
            '\u0000', '\u0007', '\u007F' -> Unit
            else -> {
                if (ch.code >= 0x20) {
                    writeChar(ch)
                }
            }
        }
    }

    private fun consumeEscape(ch: Char) {
        when (ch) {
            '[' -> {
                csiBuffer.setLength(0)
                parserState = ParserState.CSI
            }

            ']' -> parserState = ParserState.OSC
            '(', ')', '*', '+' -> parserState = ParserState.CHARSET
            else -> parserState = ParserState.NORMAL
        }
    }

    private fun consumeCsi(ch: Char) {
        if (ch in '@'..'~') {
            handleCsi(csiBuffer.toString(), ch)
            csiBuffer.setLength(0)
            parserState = ParserState.NORMAL
            return
        }
        if (csiBuffer.length < MAX_CSI_LENGTH) {
            csiBuffer.append(ch)
        } else {
            csiBuffer.setLength(0)
            parserState = ParserState.NORMAL
        }
    }

    private fun consumeOsc(ch: Char) {
        when (ch) {
            '\u0007' -> parserState = ParserState.NORMAL
            '\u001B' -> parserState = ParserState.OSC_ESCAPE
            else -> Unit
        }
    }

    private fun consumeOscEscape(ch: Char) {
        if (ch == '\\') {
            parserState = ParserState.NORMAL
        } else if (ch == ']') {
            parserState = ParserState.OSC
        } else {
            parserState = ParserState.OSC
        }
    }

    private fun handleCsi(params: String, finalChar: Char) {
        when (finalChar) {
            'm' -> Unit // SGR styling is stripped; text remains readable.
            'J' -> {
                val mode = params.substringBefore(';').toIntOrNull() ?: 0
                if (mode == 2 || mode == 3) {
                    clear()
                } else if (mode == 0) {
                    eraseBelow()
                }
            }

            'H', 'f' -> {
                val parts = params.split(';')
                val row = parts.getOrNull(0)?.toIntOrNull() ?: 1
                val col = parts.getOrNull(1)?.toIntOrNull() ?: 1
                moveCursor(row.coerceAtLeast(1), col.coerceAtLeast(1))
            }

            'K' -> {
                val mode = params.substringBefore(';').toIntOrNull() ?: 0
                eraseInLine(mode)
            }

            'A' -> moveCursorUp(parseCount(params, 1))
            'B' -> moveCursorDown(parseCount(params, 1))
            'C' -> cursorCol += parseCount(params, 1)
            'D' -> cursorCol = (cursorCol - parseCount(params, 1)).coerceAtLeast(0)
            'G' -> cursorCol = (parseCount(params, 1) - 1).coerceAtLeast(0)
            'd' -> moveCursor(parseCount(params, 1), cursorCol + 1)
            else -> Unit
        }
    }

    private fun parseCount(raw: String, fallback: Int): Int {
        val value = raw.substringBefore(';').filter { it.isDigit() }.toIntOrNull() ?: return fallback
        return if (value <= 0) fallback else value
    }

    private fun writeChar(ch: Char) {
        val row = rows[cursorRow]
        if (cursorCol < row.length) {
            row.setCharAt(cursorCol, ch)
        } else {
            while (row.length < cursorCol) {
                row.append(' ')
            }
            row.append(ch)
        }
        cursorCol++
    }

    private fun newLine() {
        if (cursorRow < rows.lastIndex) {
            cursorRow++
        } else {
            rows.add(StringBuilder())
            cursorRow = rows.lastIndex
        }
        cursorCol = 0
        trimToMaxLines()
    }

    private fun backspace() {
        if (cursorCol <= 0) return
        cursorCol--
        val row = rows[cursorRow]
        if (cursorCol < row.length) {
            row.deleteCharAt(cursorCol)
        }
    }

    private fun moveCursor(rowOneBased: Int, colOneBased: Int) {
        val targetRow = rowOneBased - 1
        while (rows.size <= targetRow) {
            rows.add(StringBuilder())
        }
        cursorRow = targetRow.coerceIn(0, rows.lastIndex)
        val row = rows[cursorRow]
        cursorCol = (colOneBased - 1).coerceAtLeast(0)
        if (cursorCol > row.length) {
            while (row.length < cursorCol) {
                row.append(' ')
            }
        }
        trimToMaxLines()
    }

    private fun moveCursorUp(count: Int) {
        cursorRow = (cursorRow - count).coerceAtLeast(0)
    }

    private fun moveCursorDown(count: Int) {
        val target = cursorRow + count
        while (rows.size <= target) {
            rows.add(StringBuilder())
        }
        cursorRow = target.coerceAtMost(rows.lastIndex)
        trimToMaxLines()
    }

    private fun eraseInLine(mode: Int) {
        val row = rows[cursorRow]
        when (mode) {
            0 -> if (cursorCol < row.length) row.setLength(cursorCol)
            1 -> {
                for (i in 0 until cursorCol.coerceAtMost(row.length)) {
                    row.setCharAt(i, ' ')
                }
            }

            2 -> row.setLength(0)
        }
    }

    private fun eraseBelow() {
        val row = rows[cursorRow]
        if (cursorCol < row.length) {
            row.setLength(cursorCol)
        }
        while (rows.size > cursorRow + 1) {
            rows.removeAt(rows.lastIndex)
        }
    }

    private fun trimToMaxLines() {
        val trailingEmpty = rows.size > 1 && rows.last().isEmpty()
        val limit = if (trailingEmpty) maxLines + 1 else maxLines
        while (rows.size > limit) {
            rows.removeAt(0)
            if (cursorRow > 0) cursorRow--
        }
        if (cursorRow > rows.lastIndex) {
            cursorRow = rows.lastIndex
        }
    }

    private companion object {
        const val TAB_WIDTH = 4
        const val MAX_CSI_LENGTH = 64
    }
}
