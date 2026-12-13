package dev.eightsix.opencode.core.data.session

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreshSessionsTest {
    @Test
    fun takeReturnsTrueOnlyOncePerAddedId() {
        FreshSessions.add("ses_a")
        assertTrue(FreshSessions.take("ses_a"))
        assertFalse(FreshSessions.take("ses_a"))
    }

    @Test
    fun takeReturnsFalseForUnknownId() {
        assertFalse(FreshSessions.take("ses_unknown"))
    }
}
