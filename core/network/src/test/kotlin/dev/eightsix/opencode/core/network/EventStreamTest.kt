package dev.eightsix.opencode.core.network

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class EventStreamTest {
    @Test
    fun `parses tool progress event from an SSE fixture`() =
        runTest {
            val server = MockWebServer()
            server.start()
            try {
                val payload =
                    """{"id":"evt_1","created":100,"type":"session.tool.progress","data":{"sessionID":"ses_1","assistantMessageID":"msg_a","id":"t1","metadata":{"output":"live line"}}}"""
                server.enqueue(
                    MockResponse
                        .Builder()
                        .code(200)
                        .addHeader("Content-Type", "text/event-stream")
                        .body("event: message\ndata: $payload\n\n")
                        .build(),
                )
                val http = OkHttpClient.Builder().readTimeout(2, TimeUnit.SECONDS).build()
                val stream = EventStream(http, { server.url("/").toString() })
                val items = stream.connect().take(2).toList()
                val event = items.filterIsInstance<StreamItem.Event>().single().event
                assertEquals("session.tool.progress", event.type)
                val metadata = event.data["metadata"] as kotlinx.serialization.json.JsonObject
                assertEquals("live line", (metadata["output"] as kotlinx.serialization.json.JsonPrimitive).content)
            } finally {
                server.close()
            }
        }
}
