package dev.eightsix.opencode.core.network

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MemoryApiTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun api(
        username: String = "",
        secret: String? = null,
    ) = MemoryApi(
        OkHttpClient(),
        { server.url("/").toString() },
        { username },
        { secret },
    )

    private fun json(body: String) =
        MockResponse
            .Builder()
            .code(200)
            .body(body)
            .build()

    @Test
    fun memoriesDecodePinnedTagsAndPagination() =
        runTest {
            server.enqueue(
                json(
                    """{"success":true,"data":{"items":[{"id":"m1","content":"Remember Kotlin","memoryType":"preference","tags":["android","compose"],"createdAt":"2026-12-14T10:00:00.000Z","projectName":"app","isPinned":true,"similarity":0.91}],"total":12,"page":1,"pageSize":30,"totalPages":1}}""",
                ),
            )
            val page = api().memories()
            assertEquals(1, page.items.size)
            val item = page.items.single()
            assertEquals("m1", item.id)
            assertEquals("Remember Kotlin", item.content)
            assertEquals(listOf("android", "compose"), item.tags)
            assertTrue(item.isPinned)
            assertEquals(0.91, item.similarity!!, 0.0001)
            assertEquals(12, page.total)
            val request = server.takeRequest()
            assertEquals("/api/v2/memories", request.url.encodedPath)
            assertEquals("false", request.url.queryParameter("includePrompts"))
            assertEquals("30", request.url.queryParameter("pageSize"))
        }

    @Test
    fun basicAndBearerAuthHeaders() =
        runTest {
            server.enqueue(json("""{"success":true,"status":"ok"}"""))
            api(username = "admin", secret = "pw").health()
            assertTrue(server.takeRequest().headers["Authorization"]!!.startsWith("Basic "))
            server.enqueue(json("""{"success":true,"status":"ok"}"""))
            api(secret = "token-123").health()
            assertEquals("Bearer token-123", server.takeRequest().headers["Authorization"])
        }

    @Test
    fun searchEncodesQueryAndTag() =
        runTest {
            server.enqueue(
                json("""{"success":true,"data":{"items":[],"total":0,"page":1,"pageSize":30,"totalPages":0}}"""),
            )
            api().search("swipe gesture", tag = "repo_project_0123456789abcdef")
            val request = server.takeRequest()
            assertEquals("/api/v2/search", request.url.encodedPath)
            assertEquals("swipe gesture", request.url.queryParameter("q"))
            assertEquals("repo_project_0123456789abcdef", request.url.queryParameter("tag"))
        }

    @Test
    fun tagsSkillsAndWrites() =
        runTest {
            server.enqueue(
                json(
                    """{"success":true,"data":{"project":[{"tag":"repo_project_0123456789abcdef","projectName":"repo"}],"user":[{"tag":"_user_x","userName":"me"}]}}""",
                ),
            )
            val tags = api().tags()
            assertEquals(2, tags.size)
            assertEquals("repo", tags.first().projectName)
            server.takeRequest()

            // skills endpoint returns { items } directly inside data
            server.enqueue(
                json(
                    """{"success":true,"data":{"items":[{"id":"s1","name":"Skill","description":"d","content":"body","enabled":true,"autoinvoke":false}]}}""",
                ),
            )
            val skills = api().skills()
            assertEquals("Skill", skills.single().name)
            assertEquals("body", skills.single().content)
            server.takeRequest()

            server.enqueue(json("""{"success":true,"data":{"id":"m2"}}"""))
            api().addMemory("new fact", containerTag = "repo_project_0123456789abcdef", type = "fact", tags = listOf("x"))
            val add = server.takeRequest()
            assertEquals("POST", add.method)
            assertEquals("/api/v2/memories", add.url.encodedPath)
            val addBody = add.body!!.utf8()
            assertTrue(addBody.contains("new fact"))
            assertTrue(addBody.contains("repo_project_0123456789abcdef"))

            server.enqueue(json("""{"success":true}"""))
            api().deleteMemory("m2")
            val delete = server.takeRequest()
            assertEquals("DELETE", delete.method)
            assertEquals("/api/v2/memories/m2", delete.url.encodedPath)
        }

    @Test
    fun errorEnvelopeBecomesIOExceptionMessage() =
        runTest {
            server.enqueue(json("""{"success":false,"error":"query parameter required"}"""))
            val error = runCatching { api().search("") }.exceptionOrNull()
            assertNotNull(error)
            assertTrue(error!!.message!!.contains("query parameter required"))
        }
}
