package dev.eightsix.opencode.feature.session

import dev.eightsix.opencode.core.model.ServerEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FilesRefreshEventsTest {
    private fun event(
        type: String,
        directory: String? = null,
    ) = ServerEvent(
        type = type,
        id = null,
        created = 0,
        data = JsonObject(emptyMap()),
        seq = null,
        aggregateId = null,
        directory = directory,
    )

    @Test
    fun `filesystem step and branch events trigger one debounced refresh for this directory`() =
        runTest {
            val events = MutableSharedFlow<ServerEvent>(extraBufferCapacity = 16)
            var refreshes = 0
            val job = launch { filesRefreshEvents(events, "/work").collect { refreshes++ } }
            runCurrent()
            events.emit(event("filesystem.changed", "/work"))
            events.emit(event("session.step.ended", "/work"))
            events.emit(event("vcs.branch.updated", "/work"))
            events.emit(event("session.step.ended", "/elsewhere"))
            events.emit(event("session.updated", "/work"))
            advanceTimeBy(799)
            runCurrent()
            assertEquals(0, refreshes)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(1, refreshes)
            job.cancel()
        }
}
