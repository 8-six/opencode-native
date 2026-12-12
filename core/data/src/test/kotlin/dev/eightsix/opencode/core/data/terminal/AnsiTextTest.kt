package dev.eightsix.opencode.core.data.terminal

import org.junit.Assert.assertEquals
import org.junit.Test

class AnsiTextTest {
    @Test
    fun stripsColorAndTitleSequences() {
        assertEquals("ok done", AnsiText.render("\u001B[32mok\u001B[0m \u001B]0;title\u0007done"))
    }

    @Test
    fun stripsDeviceControlStrings() {
        assertEquals("ok", AnsiText.render("\u001BP+q696e646e\u001B\\ok"))
    }

    @Test
    fun carriageReturnOverwritesTheLine() {
        assertEquals("100%\nnext", AnsiText.render("10%\r100%\nnext"))
    }

    @Test
    fun backspaceMovesBack() {
        assertEquals("aX", AnsiText.render("ab\bX"))
    }

    @Test
    fun crlfIsOneLineBreak() {
        assertEquals("a\nb", AnsiText.render("a\r\nb"))
    }
}
