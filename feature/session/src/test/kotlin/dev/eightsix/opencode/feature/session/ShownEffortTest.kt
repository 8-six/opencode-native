package dev.eightsix.opencode.feature.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShownEffortTest {
    @Test
    fun `default effort is hidden unless the setting asks for it`() {
        assertNull(shownEffort(null, showDefault = false))
        assertNull(shownEffort("default", showDefault = false))
        assertEquals("Default", shownEffort("default", showDefault = true))
        assertEquals("Default", shownEffort(null, showDefault = true))
    }

    @Test
    fun `a chosen effort always shows`() {
        assertEquals("High", shownEffort("high", showDefault = false))
    }
}
