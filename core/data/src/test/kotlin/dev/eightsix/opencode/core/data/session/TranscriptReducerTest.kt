package dev.eightsix.opencode.core.data.session

import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.OcJson
import dev.eightsix.opencode.core.model.ServerEvent
import dev.eightsix.opencode.core.model.SessionInfo
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.model.ToolState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptReducerTest {
    private val sid = "ses_1"
    private var state = TranscriptState(loaded = true, session = SessionInfo(id = sid))

    private fun send(
        type: String,
        data: String,
        seq: Long? = null,
    ): Followup {
        val durable = seq?.let { ""","durable":{"aggregateID":"$sid","seq":$it,"version":1}""" }.orEmpty()
        val e = ServerEvent.parse(OcJson, """{"id":"e","created":100,"type":"$type"$durable,"data":{"sessionID":"$sid",$data}}""")!!
        val r = TranscriptReducer.reduce(state, e)
        state = r.state
        return r.followup
    }

    private val msg = "\"assistantMessageID\":\"msg_a\""

    @Test
    fun streamsTextIntoAnAssistantMessage() {
        send("session.execution.started", "\"x\":1")
        assertTrue(state.isBusy)
        send("session.step.started", """$msg,"agent":"build","model":{"id":"m","providerID":"p"},"started":50""")
        send("session.text.started", """$msg,"ordinal":0""")
        send("session.text.delta", """$msg,"ordinal":0,"delta":"Hel" """)
        send("session.text.delta", """$msg,"ordinal":0,"delta":"lo" """)
        val m = state.messages.single() as AssistantMessage
        assertEquals("build", m.agent)
        assertEquals("Hello", (m.content[0] as TextPart).text)
        assertEquals(50L, m.time.created)
    }

    @Test
    fun toolLifecycle() {
        send("session.tool.input.started", """$msg,"id":"t1","name":"bash"""")
        send("session.tool.input.delta", """$msg,"id":"t1","delta":"{\"command\":" """)
        var tool = (state.messages.single() as AssistantMessage).content.single() as ToolPart
        assertTrue(tool.state is ToolState.Streaming)
        send("session.tool.called", """$msg,"id":"t1","input":{"command":"ls"},"executed":true""")
        tool = (state.messages.single() as AssistantMessage).content.single() as ToolPart
        assertTrue(tool.state is ToolState.Running)
        send("session.tool.success", """$msg,"id":"t1","content":[{"type":"text","text":"ok"}],"executed":true""")
        tool = (state.messages.single() as AssistantMessage).content.single() as ToolPart
        val done = tool.state as ToolState.Completed
        assertEquals("ls", (done.input["command"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals(1, done.content.size)
    }

    @Test
    fun toolProgressUpdatesRunningOutputMetadata() {
        send("session.tool.called", """$msg,"id":"t1","name":"bash","input":{"command":"echo hi"},"executed":true""")
        send("session.tool.progress", """$msg,"id":"t1","metadata":{"output":"first line"}""")
        var tool = (state.messages.single() as AssistantMessage).content.single() as ToolPart
        var running = tool.state as ToolState.Running
        assertEquals("echo hi", (running.input["command"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals("first line", (running.metadata["output"] as kotlinx.serialization.json.JsonPrimitive).content)
        send("session.tool.progress", """$msg,"id":"t1","metadata":{"output":"first line\nsecond"}""")
        tool = (state.messages.single() as AssistantMessage).content.single() as ToolPart
        running = tool.state as ToolState.Running
        assertEquals("first line\nsecond", (running.metadata["output"] as kotlinx.serialization.json.JsonPrimitive).content)
    }

    @Test
    fun ignoresDurableEventsAlreadySeen() {
        send("session.text.started", """$msg,"ordinal":0""", seq = 5)
        send("session.text.delta", """$msg,"ordinal":0,"delta":"a" """)
        send("session.text.started", """$msg,"ordinal":0""", seq = 5)
        assertEquals("a", ((state.messages.single() as AssistantMessage).content[0] as TextPart).text)
    }

    @Test
    fun terminalEventsRequestRefetch() {
        assertEquals(Followup.RefetchMessages, send("session.execution.succeeded", "\"x\":1"))
        assertEquals(Followup.RefetchSession, send("session.revert.staged", "\"x\":1"))
        assertEquals(Followup.SessionDeleted, send("session.deleted", "\"x\":1"))
    }

    @Test
    fun tracksPermissionsAndInbox() {
        send("permission.asked", """"id":"per_1","action":"bash","resources":["ls"]""")
        assertEquals(1, state.permissions.size)
        send("permission.replied", """"requestID":"per_1","reply":"once"""")
        assertEquals(0, state.permissions.size)
        send("session.inbox.enqueued", """"inboxID":"msg_q","item":{"type":"user","delivery":"queue","payload":{"text":"later"}}""")
        assertEquals(
            "later",
            state.inbox
                .single()
                .payload.text,
        )
        send("session.inbox.cancelled", """"inboxID":"msg_q"""")
        assertTrue(state.inbox.isEmpty())
    }
}
