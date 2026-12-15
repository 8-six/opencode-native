package dev.eightsix.opencode.feature.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchParseTest {
    @Test
    fun `metadata and hunk headers are preserved while context loses only its prefix`() {
        val patch =
            """
            diff --git a/a.kt b/a.kt
            new file mode 100644
            --- /dev/null
            +++ b/a.kt
            @@ -0,0 +1,3 @@
            +one
             two
            """.trimIndent()
        val lines = parsePatch(patch)
        assertTrue(lines.any { it.kind == 'm' && it.text == "new file mode 100644" })
        assertEquals("@@ -0,0 +1,3 @@", lines.first { it.kind == '@' }.text)
        assertEquals("two", lines.last().text)
        assertEquals(' ', lines.last().kind)
    }
}
