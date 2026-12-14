package dev.eightsix.opencode.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntaxHighlightTest {
    @Test
    fun longFileKeepsTextAndHighlightsBeginning() {
        val text = "val answer = 42\n" + "x".repeat(65_000)
        val result = highlight(text, Syntax.language("Example.kt"), DarkSyntax)
        assertEquals(text, result.text)
        assertTrue(result.spanStyles.any { it.start == 0 && it.end == 3 && it.item.color == DarkSyntax.keyword })
    }

    @Test
    fun diffTracksMultilineCommentsOnBothSides() {
        val lines =
            listOf(
                '@' to "@@ -1,3 +1,3 @@",
                ' ' to "/* comment",
                '-' to "old comment",
                '+' to "new comment",
                ' ' to "end */",
                ' ' to "val answer = 42",
            )
        val result = highlightDiff(lines, Syntax.language("example.kt"), DarkSyntax)
        assertEquals(
            DarkSyntax.comment,
            result[2]
                .spanStyles
                .single()
                .item.color,
        )
        assertEquals(
            DarkSyntax.comment,
            result[3]
                .spanStyles
                .single()
                .item.color,
        )
        assertEquals(
            DarkSyntax.keyword,
            result[5]
                .spanStyles
                .first()
                .item.color,
        )
    }

    @Test
    fun recognizesDotfilesAndLua() {
        assertNotNull(Syntax.language(".gitignore"))
        assertNotNull(Syntax.language(".env"))
        assertNotNull(Syntax.language("plugin.lua"))
        val lua = highlight("-- note\nlocal x = 1", Syntax.language("plugin.lua"), DarkSyntax)
        assertEquals(
            DarkSyntax.comment,
            lua.spanStyles
                .first()
                .item.color,
        )
        assertTrue(lua.spanStyles.any { it.item.color == DarkSyntax.keyword })
    }
}
