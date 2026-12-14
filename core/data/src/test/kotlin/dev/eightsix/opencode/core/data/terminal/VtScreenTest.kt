package dev.eightsix.opencode.core.data.terminal

import org.junit.Assert.assertEquals
import org.junit.Test

class VtScreenTest {
    private fun VtScreen.text(): List<String> = snapshot().lines.map { l -> l.runs.joinToString("") { it.text } }

    @Test
    fun cursorAddressingOverwrites() {
        val s = VtScreen(10, 3) {}
        s.feed("hello\u001B[1;1HJ\u001B[2;3Hx")
        assertEquals(listOf("Jello", "  x"), s.text().take(2).map { it.trimEnd() })
    }

    @Test
    fun scrollsIntoScrollback() {
        val s = VtScreen(5, 2) {}
        s.feed("a\r\nb\r\nc")
        assertEquals(listOf("a", "b", "c"), s.text().map { it.trim() }.filter { it.isNotEmpty() })
    }

    @Test
    fun colourAndErase() {
        val s = VtScreen(10, 2) {}
        s.feed("\u001B[31mred\u001B[0m\u001B[2J\u001B[Hok")
        assertEquals("ok", s.text().first().trim())
    }

    @Test
    fun answersCursorReport() {
        var got = ""
        val s = VtScreen(10, 3) { got = it }
        s.feed("ab\u001B[6n")
        assertEquals("\u001B[1;3R", got)
    }

    @Test
    fun alternateScreenRestoresMain() {
        val s = VtScreen(10, 2) {}
        s.feed("main\u001B[?1049hvim\u001B[?1049l")
        assertEquals("main", s.text().first().trim())
    }
}
