package dev.eightsix.opencode.feature.session

import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.CacheUsage
import dev.eightsix.opencode.core.model.ModelRef
import dev.eightsix.opencode.core.model.StructuredError
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.TokenUsage
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.model.ToolState
import dev.eightsix.opencode.core.model.UserMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionActivityTest {
    private val sonnet = ModelRef(id = "sonnet", providerID = "claude")
    private val opus = ModelRef(id = "opus", providerID = "claude")

    private fun tool(
        id: String,
        name: String,
    ) = ToolPart(id = id, name = name, state = ToolState.Unknown())

    private fun step(
        id: String,
        model: ModelRef? = sonnet,
        vararg tools: String,
        error: StructuredError? = null,
        tokens: TokenUsage? = null,
    ) = AssistantMessage(
        id = id,
        model = model,
        content = tools.mapIndexed { i, n -> tool("$id-$i", n) },
        error = error,
        tokens = tokens,
    )

    @Test
    fun consecutiveStepsWithTheSameModelJoinIntoOneBlock() {
        val merged =
            mergeAssistantSteps(
                listOf(
                    UserMessage(id = "u1", text = "hi"),
                    step("a1", sonnet, "read", "read", "bash"),
                    step("a2", sonnet, "edit"),
                    step("a3", opus, "read"),
                ),
            )
        assertEquals(listOf("u1", "a1", "a3"), merged.map { it.id })
        assertEquals(4, (merged[1] as AssistantMessage).content.size)
    }

    @Test
    fun aStepAfterAnErrorStaysSeparate() {
        val merged = mergeAssistantSteps(listOf(step("a1", error = StructuredError(message = "x")), step("a2", sonnet, "read")))
        assertEquals(listOf("a1", "a2"), merged.map { it.id })
    }

    @Test
    fun switchesMarkTheFirstMessageOnANewModelOrEffort() {
        val switches =
            modelSwitches(
                listOf(
                    step("a1", sonnet),
                    UserMessage(id = "u1", text = "next"),
                    step("a2", sonnet),
                    step("a3", opus),
                    step("a4", opus.copy(variant = "high")),
                ),
            )
        assertEquals(setOf("a3", "a4"), switches.keys)
        assertEquals("high", switches["a4"]?.variant)
    }

    @Test
    fun summaryCountsEachToolInFirstUseOrder() {
        val parts = listOf(tool("1", "read"), tool("2", "bash"), tool("3", "read"), tool("4", "read"))
        assertEquals("Read ×3, Bash", toolSummary(parts))
    }

    @Test
    fun contextFillUsesTheLastStepWithTokens() {
        val messages =
            listOf(
                step("a1", tokens = TokenUsage(input = 10_000.0)),
                step("a2", tokens = TokenUsage(input = 40_000.0, output = 5_000.0, cache = CacheUsage(read = 5_000.0))),
                AssistantMessage(id = "a3", content = listOf(TextPart(text = "streaming"))),
            )
        assertEquals(0.25f, contextFill(messages, 200_000)!!, 0.0001f)
        assertNull(contextFill(messages, 0))
    }
}
