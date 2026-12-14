package dev.eightsix.opencode.core.data.terminal

/** A run of cells with the same colours and attributes. Colours are ARGB ints; 0 means the terminal default. */
data class TermRun(
    val text: String,
    val fg: Int,
    val bg: Int,
    val attr: Int,
)

data class TermLine(
    val runs: List<TermRun>,
)

/** What to draw: scrollback plus the live screen. [version] changes on every frame. */
data class TermSnapshot(
    val lines: List<TermLine> = emptyList(),
    val appCursor: Boolean = false,
    val version: Long = 0,
)

object TermAttr {
    const val BOLD = 1
    const val DIM = 2
    const val ITALIC = 4
    const val UNDERLINE = 8
    const val INVERSE = 16
    const val STRIKE = 32
}

/**
 * A VT100/xterm style terminal screen: cell grid, cursor addressing, scroll regions, SGR colours (16, 256 and
 * true colour), the alternate screen and the device reports that shells ask for. Not thread safe: callers lock.
 */
class VtScreen(
    cols: Int,
    rows: Int,
    private val reply: (String) -> Unit,
) {
    var cols = cols
        private set
    var rows = rows
        private set

    private class Line(
        n: Int,
    ) {
        val cp = IntArray(n) { SPACE }
        val fg = IntArray(n)
        val bg = IntArray(n)
        val at = IntArray(n)

        fun clear(
            from: Int,
            to: Int,
            bgColor: Int,
        ) {
            for (i in from until minOf(to, cp.size)) {
                cp[i] = SPACE
                fg[i] = 0
                bg[i] = bgColor
                at[i] = 0
            }
        }
    }

    private var main = MutableList(rows) { Line(cols) }
    private var alt: MutableList<Line>? = null
    private var screen = main
    private val scrollback = ArrayDeque<TermLine>()

    private var cx = 0
    private var cy = 0
    private var pendingWrap = false
    private var fg = 0
    private var bg = 0
    private var at = 0
    private var top = 0
    private var bottom = rows - 1
    private var autowrap = true
    private var cursorVisible = true
    private var appCursor = false
    private var saved = intArrayOf(0, 0, 0, 0, 0)
    private var mainSaved = intArrayOf(0, 0, 0, 0, 0)
    private var version = 0L

    private enum class Mode { GROUND, ESC, ESC_INT, CSI, OSC, STRING }

    private var mode = Mode.GROUND
    private val csi = StringBuilder()

    fun feed(text: String) {
        var i = 0
        while (i < text.length) {
            val c = text.codePointAt(i)
            i += Character.charCount(c)
            step(c)
        }
    }

    fun resize(
        newCols: Int,
        newRows: Int,
    ) {
        if (newCols < 2 || newRows < 1 || (newCols == cols && newRows == rows)) return

        fun fit(list: MutableList<Line>): MutableList<Line> {
            val out = ArrayList<Line>(newRows)
            for (l in list) {
                val n = Line(newCols)
                val k = minOf(newCols, cols)
                System.arraycopy(l.cp, 0, n.cp, 0, k)
                System.arraycopy(l.fg, 0, n.fg, 0, k)
                System.arraycopy(l.bg, 0, n.bg, 0, k)
                System.arraycopy(l.at, 0, n.at, 0, k)
                out += n
            }
            return out
        }
        val wasAlt = screen !== main
        main = fit(main)
        alt = alt?.let { fit(it) }
        while (main.size > newRows) {
            if (cy >= newRows) {
                scrollback.addLast(toLine(main.removeAt(0), -1))
                cy = maxOf(0, cy - 1)
            } else {
                main.removeAt(main.size - 1)
            }
        }
        while (main.size < newRows) main.add(Line(newCols))
        alt?.let {
            while (it.size > newRows) it.removeAt(it.size - 1)
            while (it.size < newRows) it.add(Line(newCols))
        }
        screen = if (wasAlt) alt ?: main else main
        cols = newCols
        rows = newRows
        top = 0
        bottom = rows - 1
        cx = minOf(cx, cols - 1)
        cy = minOf(cy, rows - 1)
        pendingWrap = false
    }

    fun snapshot(): TermSnapshot {
        val out = ArrayList<TermLine>(scrollback.size + rows)
        if (screen === main) out.addAll(scrollback)
        for ((y, l) in screen.withIndex()) out += toLine(l, if (y == cy && cursorVisible) cx else -1)
        return TermSnapshot(out, appCursor, ++version)
    }

    private fun toLine(
        l: Line,
        cursorCol: Int,
    ): TermLine {
        var end = l.cp.size
        while (end > 0 && l.cp[end - 1] == SPACE && l.bg[end - 1] == 0 && l.at[end - 1] == 0 && end - 1 != cursorCol) end--
        if (cursorCol >= end) end = minOf(l.cp.size, cursorCol + 1)
        val runs = ArrayList<TermRun>()
        val sb = StringBuilder()
        var rf = 0
        var rb = 0
        var ra = 0
        for (x in 0 until end) {
            if (l.cp[x] == 0) continue
            var f = l.fg[x]
            var b = l.bg[x]
            var a = l.at[x]
            if (x == cursorCol) a = a xor TermAttr.INVERSE
            if (sb.isNotEmpty() && (f != rf || b != rb || a != ra)) {
                runs += TermRun(sb.toString(), rf, rb, ra)
                sb.setLength(0)
            }
            rf = f
            rb = b
            ra = a
            sb.appendCodePoint(l.cp[x])
        }
        if (sb.isNotEmpty()) runs += TermRun(sb.toString(), rf, rb, ra)
        return TermLine(runs)
    }

    private fun step(c: Int) {
        when (mode) {
            Mode.GROUND -> {
                ground(c)
            }

            Mode.ESC -> {
                escape(c)
            }

            Mode.ESC_INT -> {
                mode = Mode.GROUND
            }

            Mode.CSI -> {
                if (c in 0x40..0x7E) {
                    mode = Mode.GROUND
                    runCsi(c.toChar())
                } else if (c < 0x20) {
                    ground(c)
                } else {
                    csi.appendCodePoint(c)
                }
            }

            Mode.OSC, Mode.STRING -> {
                when (c) {
                    0x07 -> mode = Mode.GROUND
                    0x1B -> mode = Mode.ESC
                }
            }
        }
    }

    private fun ground(c: Int) {
        when (c) {
            0x1B -> {
                mode = Mode.ESC
            }

            0x0A, 0x0B, 0x0C -> {
                lineFeed()
            }

            0x0D -> {
                cx = 0
                pendingWrap = false
            }

            0x08 -> {
                if (cx > 0) cx--
                pendingWrap = false
            }

            0x09 -> {
                cx = minOf(cols - 1, (cx / 8 + 1) * 8)
                pendingWrap = false
            }

            in 0..0x1F, 0x7F -> {
                Unit
            }

            else -> {
                print(c)
            }
        }
    }

    private fun escape(c: Int) {
        mode = Mode.GROUND
        when (c.toChar()) {
            '[' -> {
                csi.setLength(0)
                mode = Mode.CSI
            }

            ']' -> {
                mode = Mode.OSC
            }

            'P', 'X', '^', '_' -> {
                mode = Mode.STRING
            }

            '(', ')', '*', '+', '#', '%' -> {
                mode = Mode.ESC_INT
            }

            '7' -> {
                saved = intArrayOf(cx, cy, fg, bg, at)
            }

            '8' -> {
                cx = minOf(saved[0], cols - 1)
                cy = minOf(saved[1], rows - 1)
                fg = saved[2]
                bg = saved[3]
                at = saved[4]
                pendingWrap = false
            }

            'D' -> {
                lineFeed()
            }

            'E' -> {
                cx = 0
                lineFeed()
            }

            'M' -> {
                if (cy == top) {
                    scrollDown(1)
                } else if (cy > 0) {
                    cy--
                }
            }

            'c' -> {
                reset()
            }

            else -> {
                Unit
            }
        }
    }

    private fun reset() {
        main = MutableList(rows) { Line(cols) }
        alt = null
        screen = main
        scrollback.clear()
        cx = 0
        cy = 0
        fg = 0
        bg = 0
        at = 0
        top = 0
        bottom = rows - 1
        autowrap = true
        cursorVisible = true
        appCursor = false
        pendingWrap = false
    }

    private fun print(c: Int) {
        when (Character.getType(c).toByte()) {
            Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.FORMAT -> return
        }
        val wide = isWide(c)
        if (pendingWrap && autowrap) {
            cx = 0
            lineFeed()
        }
        pendingWrap = false
        if (wide && cx == cols - 1) {
            if (!autowrap) return
            cx = 0
            lineFeed()
        }
        val l = screen[cy]
        l.cp[cx] = c
        l.fg[cx] = fg
        l.bg[cx] = bg
        l.at[cx] = at
        if (wide && cx + 1 < cols) {
            l.cp[cx + 1] = 0
            l.bg[cx + 1] = bg
            cx++
        }
        if (cx == cols - 1) pendingWrap = true else cx++
    }

    private fun lineFeed() {
        if (cy == bottom) {
            scrollUp(1)
        } else if (cy < rows - 1) {
            cy++
        }
    }

    private fun scrollUp(n: Int) {
        repeat(n) {
            val gone = screen.removeAt(top)
            if (screen === main && top == 0) {
                scrollback.addLast(toLine(gone, -1))
                if (scrollback.size > MAX_SCROLLBACK) scrollback.removeFirst()
            }
            screen.add(bottom, Line(cols).also { it.clear(0, cols, bg) })
        }
    }

    private fun scrollDown(n: Int) {
        repeat(n) {
            screen.removeAt(bottom)
            screen.add(top, Line(cols).also { it.clear(0, cols, bg) })
        }
    }

    private fun runCsi(final: Char) {
        var s = csi.toString()
        val prefix = if (s.isNotEmpty() && s[0] in "?>=<") s[0].also { s = s.substring(1) } else ' '
        val params = if (s.isEmpty()) emptyList() else s.split(';', ':').map { it.filter(Char::isDigit).toIntOrNull() ?: -1 }

        fun p(
            i: Int,
            def: Int,
        ): Int = params.getOrNull(i)?.takeIf { it > 0 } ?: def

        if (prefix == '?' && (final == 'h' || final == 'l')) {
            for (m in params) privateMode(m, final == 'h')
            return
        }
        if (prefix == '>' && final == 'c') {
            reply("\u001B[>0;0;0c")
            return
        }
        if (prefix != ' ') return
        when (final) {
            'A' -> {
                cy = maxOf(top.takeIf { cy >= top } ?: 0, cy - p(0, 1))
                pendingWrap = false
            }

            'B', 'e' -> {
                cy = minOf(bottom.takeIf { cy <= bottom } ?: (rows - 1), cy + p(0, 1))
                pendingWrap = false
            }

            'C', 'a' -> {
                cx = minOf(cols - 1, cx + p(0, 1))
                pendingWrap = false
            }

            'D' -> {
                cx = maxOf(0, cx - p(0, 1))
                pendingWrap = false
            }

            'E' -> {
                cx = 0
                cy = minOf(rows - 1, cy + p(0, 1))
                pendingWrap = false
            }

            'F' -> {
                cx = 0
                cy = maxOf(0, cy - p(0, 1))
                pendingWrap = false
            }

            'G', '`' -> {
                cx = (p(0, 1) - 1).coerceIn(0, cols - 1)
                pendingWrap = false
            }

            'd' -> {
                cy = (p(0, 1) - 1).coerceIn(0, rows - 1)
                pendingWrap = false
            }

            'H', 'f' -> {
                cy = (p(0, 1) - 1).coerceIn(0, rows - 1)
                cx = (p(1, 1) - 1).coerceIn(0, cols - 1)
                pendingWrap = false
            }

            'J' -> {
                when (params.firstOrNull() ?: 0) {
                    0, -1 -> {
                        screen[cy].clear(cx, cols, bg)
                        for (y in cy + 1 until rows) screen[y].clear(0, cols, bg)
                    }

                    1 -> {
                        for (y in 0 until cy) screen[y].clear(0, cols, bg)
                        screen[cy].clear(0, cx + 1, bg)
                    }

                    2 -> {
                        for (y in 0 until rows) screen[y].clear(0, cols, bg)
                    }

                    3 -> {
                        scrollback.clear()
                    }
                }
            }

            'K' -> {
                when (params.firstOrNull() ?: 0) {
                    0, -1 -> screen[cy].clear(cx, cols, bg)
                    1 -> screen[cy].clear(0, cx + 1, bg)
                    2 -> screen[cy].clear(0, cols, bg)
                }
            }

            'L' -> {
                if (cy in top..bottom) {
                    repeat(minOf(p(0, 1), bottom - cy + 1)) {
                        screen.removeAt(bottom)
                        screen.add(cy, Line(cols).also { it.clear(0, cols, bg) })
                    }
                }
            }

            'M' -> {
                if (cy in top..bottom) {
                    repeat(minOf(p(0, 1), bottom - cy + 1)) {
                        screen.removeAt(cy)
                        screen.add(bottom, Line(cols).also { it.clear(0, cols, bg) })
                    }
                }
            }

            'P' -> {
                val l = screen[cy]
                val n = minOf(p(0, 1), cols - cx)
                for (x in cx until cols - n) copyCell(l, x + n, x)
                l.clear(cols - n, cols, bg)
            }

            '@' -> {
                val l = screen[cy]
                val n = minOf(p(0, 1), cols - cx)
                for (x in cols - 1 downTo cx + n) copyCell(l, x - n, x)
                l.clear(cx, cx + n, bg)
            }

            'X' -> {
                screen[cy].clear(cx, cx + p(0, 1), bg)
            }

            'S' -> {
                scrollUp(p(0, 1))
            }

            'T' -> {
                scrollDown(p(0, 1))
            }

            'm' -> {
                sgr(params)
            }

            'r' -> {
                val t = p(0, 1) - 1
                val b = p(1, rows) - 1
                if (t in 0 until b && b < rows) {
                    top = t
                    bottom = b
                } else {
                    top = 0
                    bottom = rows - 1
                }
                cx = 0
                cy = 0
                pendingWrap = false
            }

            's' -> {
                saved = intArrayOf(cx, cy, fg, bg, at)
            }

            'u' -> {
                cx = minOf(saved[0], cols - 1)
                cy = minOf(saved[1], rows - 1)
            }

            'n' -> {
                when (params.firstOrNull()) {
                    5 -> reply("\u001B[0n")
                    6 -> reply("\u001B[${cy + 1};${cx + 1}R")
                }
            }

            'c' -> {
                reply("\u001B[?62;c")
            }
        }
    }

    private fun copyCell(
        l: Line,
        from: Int,
        to: Int,
    ) {
        l.cp[to] = l.cp[from]
        l.fg[to] = l.fg[from]
        l.bg[to] = l.bg[from]
        l.at[to] = l.at[from]
    }

    private fun privateMode(
        mode: Int,
        on: Boolean,
    ) {
        when (mode) {
            1 -> appCursor = on
            7 -> autowrap = on
            25 -> cursorVisible = on
            47, 1047, 1049 -> switchScreen(on, mode == 1049)
        }
    }

    private fun switchScreen(
        toAlt: Boolean,
        saveCursor: Boolean,
    ) {
        if (toAlt && screen === main) {
            if (saveCursor) mainSaved = intArrayOf(cx, cy, fg, bg, at)
            val a = MutableList(rows) { Line(cols) }
            alt = a
            screen = a
            top = 0
            bottom = rows - 1
        } else if (!toAlt && screen !== main) {
            screen = main
            alt = null
            top = 0
            bottom = rows - 1
            if (saveCursor) {
                cx = minOf(mainSaved[0], cols - 1)
                cy = minOf(mainSaved[1], rows - 1)
            }
        }
        pendingWrap = false
    }

    private fun sgr(params: List<Int>) {
        val list = if (params.isEmpty()) listOf(0) else params
        var i = 0
        while (i < list.size) {
            val n = list[i].coerceAtLeast(0)
            when (n) {
                0 -> {
                    fg = 0
                    bg = 0
                    at = 0
                }

                1 -> {
                    at = at or TermAttr.BOLD
                }

                2 -> {
                    at = at or TermAttr.DIM
                }

                3 -> {
                    at = at or TermAttr.ITALIC
                }

                4 -> {
                    at = at or TermAttr.UNDERLINE
                }

                7 -> {
                    at = at or TermAttr.INVERSE
                }

                9 -> {
                    at = at or TermAttr.STRIKE
                }

                22 -> {
                    at = at and (TermAttr.BOLD or TermAttr.DIM).inv()
                }

                23 -> {
                    at = at and TermAttr.ITALIC.inv()
                }

                24 -> {
                    at = at and TermAttr.UNDERLINE.inv()
                }

                27 -> {
                    at = at and TermAttr.INVERSE.inv()
                }

                29 -> {
                    at = at and TermAttr.STRIKE.inv()
                }

                in 30..37 -> {
                    fg = PALETTE[n - 30]
                }

                39 -> {
                    fg = 0
                }

                in 40..47 -> {
                    bg = PALETTE[n - 40]
                }

                49 -> {
                    bg = 0
                }

                in 90..97 -> {
                    fg = PALETTE[n - 90 + 8]
                }

                in 100..107 -> {
                    bg = PALETTE[n - 100 + 8]
                }

                38, 48 -> {
                    val kind = list.getOrNull(i + 1)
                    val color: Int?
                    if (kind == 5) {
                        color = list.getOrNull(i + 2)?.let { color256(it) }
                        i += 2
                    } else if (kind == 2) {
                        val r = list.getOrNull(i + 2) ?: 0
                        val g = list.getOrNull(i + 3) ?: 0
                        val b = list.getOrNull(i + 4) ?: 0
                        color = rgb(r, g, b)
                        i += 4
                    } else {
                        color = null
                    }
                    if (color != null) {
                        if (n == 38) fg = color else bg = color
                    }
                }
            }
            i++
        }
    }

    private fun isWide(c: Int): Boolean =
        c in 0x1100..0x115F || c in 0x2E80..0xA4CF || c in 0xAC00..0xD7A3 || c in 0xF900..0xFAFF ||
            c in 0xFE30..0xFE6F || c in 0xFF00..0xFF60 || c in 0xFFE0..0xFFE6 || c in 0x1F300..0x1F64F ||
            c in 0x1F900..0x1F9FF || c in 0x20000..0x3FFFD

    private companion object {
        const val SPACE = 32
        const val MAX_SCROLLBACK = 3000

        fun rgb(
            r: Int,
            g: Int,
            b: Int,
        ): Int = (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

        val PALETTE =
            intArrayOf(
                0xFF000000.toInt(),
                0xFFCD3131.toInt(),
                0xFF0DBC79.toInt(),
                0xFFE5E510.toInt(),
                0xFF2472C8.toInt(),
                0xFFBC3FBC.toInt(),
                0xFF11A8CD.toInt(),
                0xFFE5E5E5.toInt(),
                0xFF666666.toInt(),
                0xFFF14C4C.toInt(),
                0xFF23D18B.toInt(),
                0xFFF5F543.toInt(),
                0xFF3B8EEA.toInt(),
                0xFFD670D6.toInt(),
                0xFF29B8DB.toInt(),
                0xFFFFFFFF.toInt(),
            )

        fun color256(n: Int): Int =
            when {
                n < 16 -> {
                    PALETTE[n.coerceAtLeast(0)]
                }

                n < 232 -> {
                    val k = n - 16
                    val levels = intArrayOf(0, 95, 135, 175, 215, 255)
                    rgb(levels[k / 36], levels[k / 6 % 6], levels[k % 6])
                }

                else -> {
                    val v = 8 + (minOf(n, 255) - 232) * 10
                    rgb(v, v, v)
                }
            }
    }
}
