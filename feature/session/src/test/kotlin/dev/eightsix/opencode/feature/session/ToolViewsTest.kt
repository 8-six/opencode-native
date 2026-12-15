package dev.eightsix.opencode.feature.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolViewsTest {
    @Test
    fun `opencode tool names normalise from code mode and direct calls`() {
        assertEquals("session.create", opencodeTool("opencode.session.create"))
        assertEquals("models", opencodeTool("opencode_models"))
        assertNull(opencodeTool("read"))
    }

    @Test
    fun `glob output becomes one hit per path`() {
        val hits = parseHits("/srv/proj/a.kt\n/srv/proj/sub/b.md\n")
        assertEquals(listOf("/srv/proj/a.kt", "/srv/proj/sub/b.md"), hits.map { it.path })
    }

    @Test
    fun `grep output groups matching lines under their file`() {
        val hits = parseHits("Found 2 matches\n/srv/a.kt:\n  Line 3: val x = 1\n  Line 9: val y = 2\n")
        assertEquals(1, hits.size)
        assertEquals(listOf("3" to "val x = 1", "9" to "val y = 2"), hits[0].lines)
    }

    @Test
    fun `prose is not mistaken for search hits`() {
        assertTrue(parseHits("No files found matching the pattern").isEmpty())
    }

    @Test
    fun `read output splits into gutter and code`() {
        val (numbers, code) = numberedLines("Read file a.txt, lines 1-2\n1: first\n2: second")!!
        assertEquals("1\n2", numbers)
        assertEquals("first\nsecond", code)
        assertNull(numberedLines("Binary file"))
    }

    @Test
    fun `paths show relative to the session folder or the home folder`() {
        assertEquals("src/main.kt", displayPath("/srv/proj/src/main.kt", "/srv/proj"))
        assertEquals("~/notes/a.md", displayPath("/home/ana/notes/a.md", "/srv/proj"))
        assertEquals("/etc/hosts", displayPath("/etc/hosts", "/srv/proj"))
        assertEquals("a.txt", displayPath("./a.txt", null))
    }

    @Test
    fun `trivial code lines are skipped for the execute subtitle`() {
        assert(isTrivialCodeLine("try {"))
        assert(isTrivialCodeLine("{"))
        assert(isTrivialCodeLine("// find the models"))
        assert(!isTrivialCodeLine("const r = await tools.opencode.session.search({ query })"))
    }
}
