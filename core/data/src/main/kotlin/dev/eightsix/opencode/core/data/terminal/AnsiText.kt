package dev.eightsix.opencode.core.data.terminal

/**
 * Turns raw terminal output into plain text: strips escape sequences and applies carriage returns and
 * backspaces, so progress lines overwrite themselves. This is not a full VT emulator (no cursor addressing).
 */
object AnsiText {
    private val escapes =
        Regex(
            "\u001B\\[[0-?]*[ -/]*[@-~]|\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)|\u001B[PX^_][^\u001B]*\u001B\\\\|\u001B[@-Z\\\\-_]",
        )

    fun render(raw: String): String {
        val text = escapes.replace(raw, "")
        val lines = ArrayList<StringBuilder>()
        var line = StringBuilder()
        var col = 0
        for (ch in text) {
            when (ch) {
                '\n' -> {
                    lines += line
                    line = StringBuilder()
                    col = 0
                }

                '\r' -> {
                    col = 0
                }

                '\b' -> {
                    if (col > 0) col--
                }

                '\u0007' -> {
                    Unit
                }

                else -> {
                    if (ch < ' ' && ch != '\t') continue
                    if (col < line.length) line.setCharAt(col, ch) else line.append(ch)
                    col++
                }
            }
        }
        lines += line
        return lines.joinToString("\n")
    }
}
