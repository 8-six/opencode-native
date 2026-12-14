package dev.eightsix.opencode.core.data.session

import dev.eightsix.opencode.core.model.ServerEvent
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionGoalTest {
    private val json = Json

    @Test
    fun snapshotSupportsBothEnvelopesAndNull() {
        val goal = SessionGoal("Ship it", "active", null)
        assertEquals(goal, goalSnapshot(json.parseToJsonElement("""{"output":{"objective":"Ship it","status":"active"}}""")))
        assertEquals(goal, goalSnapshot(json.parseToJsonElement("""{"data":{"output":{"objective":"Ship it","status":"active"}}}""")))
        assertNull(goalSnapshot(json.parseToJsonElement("""{"output":null}""")))
        assertNull(goalSnapshot(json.parseToJsonElement("""{"output":{"objective":"x","status":"invalid"}}""")))
    }

    @Test
    fun eventMatchesOnlyTargetSessionAndAllowsClearing() {
        fun event(data: String) = requireNotNull(ServerEvent.parse(json, """{"type":"rpc.opencode.goal.changed","data":$data}"""))

        val active = event("""{"data":{"sessionID":"s1","goal":{"objective":"Ship it","status":"paused","reason":"Waiting"}}}""")
        assertEquals(true to SessionGoal("Ship it", "paused", "Waiting"), goalEvent(active, "s1"))
        assertEquals(false to null, goalEvent(active, "s2"))
        assertEquals(true to null, goalEvent(event("""{"sessionID":"s1","goal":null}"""), "s1"))
    }
}
