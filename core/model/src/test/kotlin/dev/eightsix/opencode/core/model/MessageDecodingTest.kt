package dev.eightsix.opencode.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun assertIs(
    expected: Class<*>,
    actual: Any?,
) = assertTrue("expected $expected but was $actual", expected.isInstance(actual))

class MessageDecodingTest {
    private fun decode(json: String): Message = OcJson.decodeFromString(MessageSerializer, json)

    @Test
    fun decodesUserMessage() {
        val m = decode("""{"id":"msg_1","type":"user","time":{"created":5},"text":"hi","extra":1}""")
        assertIs(UserMessage::class.java, m)
        assertEquals("hi", (m as UserMessage).text)
    }

    @Test
    fun decodesAssistantWithToolStates() {
        val m =
            decode(
                """{"id":"msg_2","type":"assistant","agent":"build","model":{"id":"m","providerID":"p"},
                "time":{"created":1,"completed":9},"content":[
                {"type":"text","text":"done"},
                {"type":"reasoning","text":"hm"},
                {"type":"tool","id":"t1","name":"bash","state":{"status":"completed","input":{"command":"ls"},
                  "content":[{"type":"text","text":"a"},{"type":"file","uri":"file:///x.png","mime":"image/png"}]},"time":{"created":1}},
                {"type":"tool","id":"t2","name":"read","state":{"status":"streaming","input":"{\"pa"},"time":{"created":2}},
                {"type":"future","x":1}]}""",
            )
        m as AssistantMessage
        assertEquals(5, m.content.size)
        assertIs(TextPart::class.java, m.content[0])
        val tool = m.content[2] as ToolPart
        val state = tool.state as ToolState.Completed
        assertEquals(2, state.content.size)
        assertIs(ToolContent.File::class.java, state.content[1])
        assertIs(ToolState.Streaming::class.java, (m.content[3] as ToolPart).state)
        assertIs(UnknownPart::class.java, m.content[4])
    }

    @Test
    fun unknownTypeFallsBack() {
        val m = decode("""{"id":"msg_9","type":"brand-new","time":{"created":1}}""")
        assertIs(UnknownMessage::class.java, m)
        assertEquals("msg_9", m.id)
    }

    @Test
    fun decodesCompactionAndIdle() {
        assertIs(
            CompactionMessage::class.java,
            decode("""{"id":"c","type":"compaction","status":"running","reason":"auto","summary":"","time":{"created":1}}"""),
        )
        val idle = decode("""{"id":"i","type":"idle","outcome":"failed","error":{"type":"x","message":"boom"},"time":{"created":1}}""")
        assertEquals("boom", (idle as IdleMessage).error?.message)
    }

    @Test
    fun parsesServerEvent() {
        val e =
            ServerEvent.parse(
                OcJson,
                """{"id":"e1","created":7,"type":"session.text.delta","durable":{"aggregateID":"ses_1","seq":3,"version":1},
                "location":{"directory":"/w"},"data":{"sessionID":"ses_1","delta":"x"}}""",
            )!!
        assertEquals("session.text.delta", e.type)
        assertEquals(3L, e.seq)
        assertEquals("ses_1", e.sessionId)
        assertEquals("/w", e.directory)
        assertNull(ServerEvent.parse(OcJson, "not json"))
    }

    @Test
    fun decodesSessionInfoWithMissingOptionalFields() {
        val s =
            OcJson
                .decodeFromString<SessionInfo>(
                    """{"id":"ses_1","projectID":"p","time":{"created":1,"updated":2,"idle":5},"location":{"directory":"/w"},"cost":0.5,"tokens":{"input":1,"output":2,"reasoning":0,"cache":{"read":0,"write":0}}}""",
                )
        assertEquals(true, s.isUnread)
        assertEquals("/w", s.location.directory)
    }

    @Test
    fun encodedMessagesDecodeBackToTheSameTypes() {
        val src =
            """[{"id":"msg_1","type":"user","text":"hi"},{"id":"msg_2","type":"assistant","agent":"build","content":[
            {"type":"text","text":"done"},{"type":"reasoning","text":"hm"},
            {"type":"tool","id":"t1","name":"bash","state":{"status":"completed","input":{"command":"ls"},
              "content":[{"type":"text","text":"a"}]}}]}]"""
        val ser = kotlinx.serialization.builtins.ListSerializer(MessageSerializer)
        val back = OcJson.decodeFromString(ser, OcJson.encodeToString(ser, OcJson.decodeFromString(ser, src)))
        assertIs(UserMessage::class.java, back[0])
        val a = back[1] as AssistantMessage
        assertIs(TextPart::class.java, a.content[0])
        assertIs(ReasoningPart::class.java, a.content[1])
        val state = (a.content[2] as ToolPart).state
        assertIs(ToolState.Completed::class.java, state)
        assertIs(ToolContent.Text::class.java, (state as ToolState.Completed).content[0])
    }
}
