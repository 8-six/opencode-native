package dev.eightsix.opencode.feature.session

import dev.eightsix.opencode.core.model.MessageTime
import dev.eightsix.opencode.core.model.UserMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimelineSheetTest {
    @Test
    fun `turns keep the send time and the timeline keeps the last three`() {
        val messages =
            (1..5).map { i ->
                UserMessage(id = "m$i", text = "Question $i", time = MessageTime(created = i * 1_000L))
            }
        val turns = turnsOf(messages)
        assertEquals(5, turns.size)
        assertEquals(3_000L, turns[2].time)
        assertEquals(listOf("Question 3", "Question 4", "Question 5"), recentTurns(turns).map { it.question })
        assertNull(turnsOf(listOf(UserMessage(id = "x", text = "No time"))).single().time)
    }
}
