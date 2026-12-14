package dev.eightsix.opencode.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderMarksTest {
    @Test
    fun resolvesRuneMarksAndAliases() {
        assertEquals(R.drawable.provider_openai, providerMark("openai"))
        assertEquals(R.drawable.provider_claude_agent, providerMark("claude-agent"))
        assertEquals(R.drawable.provider_openrouter, providerMark("console-openrouter"))
        assertEquals(R.drawable.provider_google_vertex, providerMark("GOOGLE-VERTEX"))
        assertEquals(R.drawable.provider_openai, providerMark("openai-custom"))
        assertNull(providerMark("synthetic"))
        assertNull(providerMark("unknown"))
        assertNull(providerMark(""))
    }
}
