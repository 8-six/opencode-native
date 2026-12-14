package dev.eightsix.opencode.feature.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryPluginTest {
    @Test
    fun `detects the optional opencode-mem plugin`() {
        assertTrue(isMemoryPlugin("opencode-mem"))
        assertTrue(isMemoryPlugin("opencode-mem@3.1.0"))
        assertFalse(isMemoryPlugin("opencode.goal"))
        assertFalse(isMemoryPlugin("other"))
    }
}
