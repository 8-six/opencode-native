package dev.eightsix.opencode.feature.session

import dev.eightsix.opencode.core.model.ShellOutput
import dev.eightsix.opencode.core.network.OpenCodeApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test

class ShellPollingTest {
    @Test
    fun `polls shell output using the previous cursor`() =
        runBlocking {
            val server = MockWebServer()
            server.start()
            try {
                fun page(
                    output: String,
                    cursor: Int,
                    size: Int,
                ) = MockResponse
                    .Builder()
                    .code(200)
                    .body("""{"data":{"output":"$output","cursor":$cursor,"size":$size}}""")
                    .build()
                server.enqueue(page("a", 1, 2))
                server.enqueue(page("b", 2, 2))
                val api = OpenCodeApi(OkHttpClient(), { server.url("/").toString() })
                val updates = mutableListOf<ShellOutput>()
                val job =
                    launch(Dispatchers.Default) {
                        followShellOutput("sh1", ShellOutput(), 200L, { id, cursor -> api.shellOutput("/work", id, cursor) }) {
                            updates += it
                        }
                    }
                withTimeout(5_000) {
                    while (updates.size < 2) delay(10)
                }
                job.cancel()
                assertEquals("ab", updates.last().output)
                assertEquals(2L, updates.last().cursor)
                val first = server.takeRequest()
                val second = server.takeRequest()
                assertEquals("/api/shell/sh1/output", first.url.encodedPath)
                assertEquals("0", first.url.queryParameter("cursor"))
                assertEquals("1", second.url.queryParameter("cursor"))
            } finally {
                server.close()
            }
        }
}
