package dev.eightsix.opencode.feature.session

import dev.eightsix.opencode.core.model.ToolContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ToolMediaTest {
    @Test
    fun `parses media descriptor json`() {
        val media = parseMediaDescriptor("""{"type":"media","mime":"image/png","name":"syntax-diff.png","uri":"media:abc"}""")
        assertEquals("media:abc", media?.uri)
        assertEquals("image/png", media?.mime)
        assertEquals("syntax-diff.png", media?.name)
        assertNull(parseMediaDescriptor("plain output"))
        assertNull(parseMediaDescriptor("""{"type":"media","mime":"application/pdf","uri":"media:doc"}"""))
    }

    @Test
    fun `splits text and image content`() {
        val parts =
            splitToolContent(
                listOf(
                    ToolContent.Text("note"),
                    ToolContent.File("media:hash", "image/png", "shot.png"),
                    ToolContent.Media("media:two", "image/jpeg", "photo.jpg"),
                    ToolContent.File("media:doc", "application/pdf", "doc.pdf"),
                ),
            )
        assertEquals("note", parts.text)
        assertEquals(listOf("shot.png", "photo.jpg"), parts.media.map { it.name })
    }
}
