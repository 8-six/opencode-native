package dev.eightsix.opencode.core.data.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SlashCommandsTest {
    @Test
    fun parsesNameAndArguments() {
        assertEquals("init" to "", SlashCommands.parse("/init"))
        assertEquals("review" to "the diff please", SlashCommands.parse("  /review   the diff please "))
        assertNull(SlashCommands.parse("hello /x"))
        assertNull(SlashCommands.parse("/ x"))
        assertNull(SlashCommands.parse("/"))
    }

    @Test
    fun queryIsOnlyTheTypedName() {
        assertEquals("re", SlashCommands.query("/re"))
        assertEquals("", SlashCommands.query("/"))
        assertNull(SlashCommands.query("/re x"))
        assertNull(SlashCommands.query("re"))
    }
}
