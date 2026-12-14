package dev.eightsix.opencode.core.network

import dev.eightsix.opencode.core.common.AppError
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class OpenCodeApiTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun api(secret: String? = "secret"): OpenCodeApi {
        val http =
            OkHttpClient
                .Builder()
                .addInterceptor(AuthInterceptor({ "opencode" }, { secret }))
                .build()
        return OpenCodeApi(http, { server.url("/").toString() })
    }

    private fun json(
        body: String,
        code: Int = 200,
    ) = MockResponse
        .Builder()
        .code(code)
        .body(body)
        .build()

    @Test
    fun infoSendsBasicAuthAndDecodes() =
        runTest {
            server.enqueue(json("""{"version":"2.0.0","pid":1,"extra":true}"""))
            assertEquals("2.0.0", api().serverInfo().version)
            val recorded = server.takeRequest()
            assertEquals("/api/info", recorded.url.encodedPath)
            assertTrue(recorded.headers["Authorization"]!!.startsWith("Basic "))
        }

    @Test
    fun noSecretMeansNoAuthHeader() =
        runTest {
            server.enqueue(json("""{"version":"2.0.0"}"""))
            api(secret = null).serverInfo()
            assertEquals(null, server.takeRequest().headers["Authorization"])
        }

    @Test
    fun goalCommandAcceptsNonEmptySuccessResponse() =
        runTest {
            server.enqueue(json("""{"data":{"ok":true}}"""))
            api().sessionCommand("ses_1", "goal", "pause")
            val request = server.takeRequest()
            assertEquals("/api/session/ses_1/command", request.url.encodedPath)
            assertTrue(request.body!!.utf8().contains("pause"))
        }

    @Test
    fun sessionListEncodesFiltersAndDecodesPage() =
        runTest {
            server.enqueue(
                json(
                    """{"data":[{"id":"ses_1","projectID":"p","time":{"created":1,"updated":2},"location":{"directory":"/w"}}],"cursor":{"next":"abc"}}""",
                ),
            )
            val page = api().sessionList(limit = 10, search = "a%b")
            assertEquals("abc", page.cursor.next)
            assertEquals("ses_1", page.data.single().id)
            val url = server.takeRequest().url
            assertEquals("10", url.queryParameter("limit"))
            assertEquals("null", url.queryParameter("parentID"))
            assertEquals("a%b", url.queryParameter("search"))
        }

    @Test
    fun locationScopedCallsSendBracketParameter() =
        runTest {
            server.enqueue(json("""{"location":{"directory":"/w"},"data":[{"id":"build","mode":"primary"}]}"""))
            val agents = api().agentList("/w")
            assertEquals("build", agents.single().id)
            assertEquals("/w", server.takeRequest().url.queryParameter("location[directory]"))
        }

    @Test
    fun mapsErrorTags() =
        runTest {
            server.enqueue(json("""{"_tag":"SessionBusyError","message":"busy"}""", 409))
            try {
                api().sessionCompact("ses_1")
                fail()
            } catch (e: AppError) {
                assertTrue(e is AppError.Conflict && e.isSessionBusy)
            }
            server.enqueue(json("{}", 401))
            try {
                api().serverInfo()
                fail()
            } catch (e: AppError) {
                assertEquals(AppError.Unauthorized, e)
            }
            server.enqueue(json("""{"_tag":"SessionNotFoundError"}""", 404))
            try {
                api().sessionGet("ses_x")
                fail()
            } catch (e: AppError) {
                assertTrue(e is AppError.NotFound)
            }
        }

    @Test
    fun promptPostsJsonBody() =
        runTest {
            server.enqueue(json("""{"data":{"id":"msg_1","type":"user","delivery":"steer","payload":{"text":"hi"}}}"""))
            val item = api().sessionPrompt("ses_1", PromptBody(text = "hi", delivery = "steer"))
            assertEquals("hi", item.payload.text)
            val req = server.takeRequest()
            assertEquals("POST", req.method)
            assertTrue(req.body!!.utf8().contains("\"delivery\":\"steer\""))
        }

    @Test
    fun pairingConnectAsksForJson() =
        runTest {
            server.enqueue(json("""{"token":"tok"}"""))
            assertEquals("tok", api(null).serverConnect("abc").token)
            assertEquals("application/json", server.takeRequest().headers["Accept"])
        }

    @Test
    fun generatedWildcardPathEncodesEachSegment() =
        runTest {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .body("bytes")
                    .build(),
            )
            val bytes = api().experimentalSkillFile("my skill", "dir/a b.md")
            assertEquals("bytes", String(bytes))
            assertEquals("/api/experimental/skill/my%20skill/file/dir/a%20b.md", server.takeRequest().url.encodedPath)
        }

    @Test
    fun generatedCallsSendQueryHeaderAndBody() =
        runTest {
            server.enqueue(json("""{"data":{"token":"t"}}"""))
            server.enqueue(MockResponse.Builder().code(204).build())
            val a = api()
            val token = a.experimentalPersistentPtyConnectToken("p1", ticketHeader = "tk")
            assertTrue(token.toString().contains("token"))
            val first = server.takeRequest()
            assertEquals("tk", first.headers["x-opencode-ticket"])
            a.experimentalFsWrite("/tmp/x", "hi".toByteArray())
            val second = server.takeRequest()
            assertEquals("/tmp/x", second.url.queryParameter("path"))
            assertEquals("hi", second.body?.utf8())
        }
}
