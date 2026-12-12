package dev.eightsix.opencode.core.network

import dev.eightsix.opencode.core.model.ServerProfile
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OpenCodeClientTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    @Test
    fun infoSendsBasicAuthAndDecodes() =
        runTest {
            server.enqueue(MockResponse.Builder().body("""{"version":"2.0.0","pid":1,"extra":true}""").build())
            val profile = ServerProfile(id = "x", name = "Test", baseUrl = server.url("/").toString())
            val info = OpenCodeClient(OkHttpClient(), profile, password = "secret").info()

            assertEquals("2.0.0", info.version)
            val recorded = server.takeRequest()
            assertEquals("/api/info", recorded.url.encodedPath)
            assertTrue(recorded.headers["Authorization"]!!.startsWith("Basic "))
        }
}
