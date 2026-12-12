package dev.eightsix.opencode.core.network

import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.model.AgentInfo
import dev.eightsix.opencode.core.model.CommandInfo
import dev.eightsix.opencode.core.model.DataEnvelope
import dev.eightsix.opencode.core.model.FileDiff
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.model.FsEntry
import dev.eightsix.opencode.core.model.InboxItem
import dev.eightsix.opencode.core.model.IntegrationInfo
import dev.eightsix.opencode.core.model.LocationInfo
import dev.eightsix.opencode.core.model.McpServer
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.MessageSerializer
import dev.eightsix.opencode.core.model.ModelInfo
import dev.eightsix.opencode.core.model.OcJson
import dev.eightsix.opencode.core.model.Page
import dev.eightsix.opencode.core.model.PairingCode
import dev.eightsix.opencode.core.model.PairingSession
import dev.eightsix.opencode.core.model.PermissionRequest
import dev.eightsix.opencode.core.model.PermissionRule
import dev.eightsix.opencode.core.model.PluginInfo
import dev.eightsix.opencode.core.model.Project
import dev.eightsix.opencode.core.model.PromptAgent
import dev.eightsix.opencode.core.model.PromptFileSource
import dev.eightsix.opencode.core.model.PromptMention
import dev.eightsix.opencode.core.model.ProviderInfo
import dev.eightsix.opencode.core.model.PtyInfo
import dev.eightsix.opencode.core.model.SavedPermission
import dev.eightsix.opencode.core.model.ServerInfo
import dev.eightsix.opencode.core.model.SessionGenerateResponse
import dev.eightsix.opencode.core.model.SessionInfo
import dev.eightsix.opencode.core.model.SessionInterruptResponse
import dev.eightsix.opencode.core.model.SessionRevert
import dev.eightsix.opencode.core.model.ShellInfo
import dev.eightsix.opencode.core.model.ShellOutput
import dev.eightsix.opencode.core.model.SkillInfo
import dev.eightsix.opencode.core.model.VcsBase
import dev.eightsix.opencode.core.model.VcsFileStatus
import dev.eightsix.opencode.core.model.VcsInfo
import dev.eightsix.opencode.core.model.WorktreeInfo
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.serializer
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Hand-written opencode HTTP API (10 §2): one member per `operationId`, tagged with [Operation].
 * Location-scoped calls take a `directory` and send `location[directory]=<dir>` (10 §1).
 * Non-2xx responses become [AppError]; transport failures surface as [IOException].
 */
class OpenCodeApi(
    private val http: OkHttpClient,
    private val baseUrl: () -> String,
    val json: Json = OcJson,
) {
    // region transport

    private val jsonType = "application/json".toMediaType()

    private fun encodePathSegment(segment: String): String = URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    private fun url(
        path: String,
        directory: String? = null,
        query: List<Pair<String, String?>> = emptyList(),
    ): HttpUrl {
        val builder = (baseUrl().trimEnd('/') + path).toHttpUrl().newBuilder()
        if (directory != null) builder.addQueryParameter("location[directory]", directory)
        for ((k, v) in query) if (v != null) builder.addQueryParameter(k, v)
        return builder.build()
    }

    private suspend fun Call.await(): Response =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { cancel() }
            enqueue(
                object : Callback {
                    override fun onFailure(
                        call: Call,
                        e: IOException,
                    ) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response,
                    ) {
                        cont.resume(response)
                    }
                },
            )
        }

    private fun bodyOf(element: JsonElement?): RequestBody? =
        element?.let { json.encodeToString(JsonElement.serializer(), it).toRequestBody(jsonType) }

    private suspend fun execute(
        method: String,
        url: HttpUrl,
        body: RequestBody? = null,
        headers: Map<String, String> = emptyMap(),
        experimental: Boolean = false,
    ): Response {
        val request =
            Request
                .Builder()
                .url(url)
                .method(method, body ?: if (method == "GET" || method == "HEAD") null else ByteArray(0).toRequestBody(null))
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .build()
        val response = http.newCall(request).await()
        if (!response.isSuccessful) {
            val text = response.use { it.body.string() }
            throw ErrorMapper.map(json, response.code, text, experimental)
        }
        return response
    }

    /** Raw JSON call for the long tail of endpoints without a typed member yet. */
    suspend fun raw(
        method: String,
        path: String,
        directory: String? = null,
        query: List<Pair<String, String?>> = emptyList(),
        body: JsonElement? = null,
        experimental: Boolean = false,
    ): JsonElement {
        val text = execute(method, url(path, directory, query), bodyOf(body), experimental = experimental).use { it.body.string() }
        return if (text.isBlank()) JsonNull else json.parseToJsonElement(text)
    }

    private suspend fun <T> fetch(
        strategy: DeserializationStrategy<T>,
        method: String,
        path: String,
        directory: String? = null,
        query: List<Pair<String, String?>> = emptyList(),
        body: JsonElement? = null,
        experimental: Boolean = false,
        headers: Map<String, String> = emptyMap(),
    ): T {
        val text = execute(method, url(path, directory, query), bodyOf(body), headers, experimental).use { it.body.string() }
        return json.decodeFromString(strategy, text)
    }

    private suspend fun noContent(
        method: String,
        path: String,
        directory: String? = null,
        query: List<Pair<String, String?>> = emptyList(),
        body: JsonElement? = null,
        experimental: Boolean = false,
    ) {
        execute(method, url(path, directory, query), bodyOf(body), experimental = experimental).close()
    }

    private suspend inline fun <reified T> data(
        method: String,
        path: String,
        directory: String? = null,
        query: List<Pair<String, String?>> = emptyList(),
        body: JsonElement? = null,
        experimental: Boolean = false,
    ): T = fetch(DataEnvelope.serializer(serializer<T>()), method, path, directory, query, body, experimental).data

    // endregion

    // region server

    @Operation("server.info")
    suspend fun serverInfo(): ServerInfo = fetch(ServerInfo.serializer(), "GET", "/api/info")

    @Operation("server.connect")
    suspend fun serverConnect(code: String): PairingSession =
        fetch(PairingSession.serializer(), "GET", "/auth/connect/$code", headers = mapOf("Accept" to "application/json"))

    @Operation("server.pair")
    suspend fun serverPair(): PairingCode = fetch(PairingCode.serializer(), "POST", "/api/pair")

    @Operation("experimental.flag.get")
    suspend fun experimentalFlags(directory: String? = null): Map<String, Boolean> =
        data("GET", "/api/experimental/flag", directory, experimental = true)

    @Operation("location.get")
    suspend fun locationGet(directory: String? = null): LocationInfo = fetch(LocationInfo.serializer(), "GET", "/api/location", directory)

    // endregion

    // region projects, catalogs

    @Operation("project.list")
    suspend fun projectList(archived: Boolean? = null): List<Project> =
        fetch(ListSerializer(Project.serializer()), "GET", "/api/project", query = listOf("archived" to archived?.toString()))

    @Operation("project.update")
    suspend fun projectUpdate(
        projectId: String,
        name: String? = null,
    ): Project = fetch(Project.serializer(), "PATCH", "/api/project/$projectId", body = buildJsonObject { name?.let { put("name", it) } })

    @Operation("agent.list")
    suspend fun agentList(directory: String? = null): List<AgentInfo> = data("GET", "/api/agent", directory)

    @Operation("command.list")
    suspend fun commandList(directory: String? = null): List<CommandInfo> = data("GET", "/api/command", directory)

    @Operation("skill.list")
    suspend fun skillList(directory: String? = null): List<SkillInfo> = data("GET", "/api/skill", directory)

    @Operation("model.list")
    suspend fun modelList(
        directory: String? = null,
        types: List<String> = listOf("chat"),
    ): List<ModelInfo> = data("GET", "/api/model", directory, types.map { "types" to it })

    @Operation("model.default")
    suspend fun modelDefault(directory: String? = null): ModelInfo? = data("GET", "/api/model/default", directory)

    @Operation("mcp.list")
    suspend fun mcpList(directory: String? = null): List<McpServer> = data("GET", "/api/mcp", directory)

    @Operation("experimental.mcp.connect")
    suspend fun mcpConnect(
        server: String,
        directory: String? = null,
    ) = noContent("POST", "/api/experimental/mcp/${encodePathSegment(server)}/connect", directory, experimental = true)

    @Operation("experimental.mcp.disconnect")
    suspend fun mcpDisconnect(
        server: String,
        directory: String? = null,
    ) = noContent("POST", "/api/experimental/mcp/${encodePathSegment(server)}/disconnect", directory, experimental = true)

    @Operation("provider.list")
    suspend fun providerList(directory: String? = null): List<ProviderInfo> = data("GET", "/api/provider", directory)

    @Operation("integration.list")
    suspend fun integrationList(directory: String? = null): List<IntegrationInfo> = data("GET", "/api/integration", directory)

    @Operation("plugin.list")
    suspend fun pluginList(directory: String? = null): List<PluginInfo> = data("GET", "/api/plugin", directory)

    @Operation("permission.saved.list")
    suspend fun savedPermissionList(): List<SavedPermission> = data("GET", "/api/permission/saved")

    @Operation("permission.saved.remove")
    suspend fun savedPermissionRemove(id: String) = noContent("DELETE", "/api/permission/saved/${encodePathSegment(id)}")

    @Operation("config.get")
    suspend fun configGet(directory: String? = null): JsonElement = data("GET", "/api/config", directory)

    @Operation("config.shells")
    suspend fun configShells(): JsonElement = data("GET", "/api/config/shell")

    @Operation("reference.list")
    suspend fun referenceList(directory: String? = null): JsonElement = data("GET", "/api/reference", directory)

    @Operation("agent.get")
    suspend fun agentGet(
        id: String,
        directory: String? = null,
    ): JsonElement = data("GET", "/api/agent/${encodePathSegment(id)}", directory)

    // endregion

    // region sessions

    @Operation("session.list")
    suspend fun sessionList(
        limit: Int = 50,
        order: String = "desc",
        search: String? = null,
        parentId: String? = "null",
        archived: Boolean? = false,
        directory: String? = null,
        projectId: String? = null,
        cursor: String? = null,
    ): Page<SessionInfo> =
        fetch(
            Page.serializer(SessionInfo.serializer()),
            "GET",
            "/api/session",
            query =
                listOf(
                    "limit" to limit.toString(),
                    "order" to if (cursor == null) order else null,
                    "search" to search,
                    "parentID" to parentId,
                    "archived" to archived?.toString(),
                    "directory" to directory,
                    "project" to projectId,
                    "cursor" to cursor,
                ),
        )

    @Operation("session.active")
    suspend fun sessionActive(): Set<String> = data<JsonObject>("GET", "/api/session/active").keys

    @Operation("session.get")
    suspend fun sessionGet(id: String): SessionInfo = data("GET", "/api/session/$id")

    @Operation("session.create")
    suspend fun sessionCreate(
        directory: String?,
        agent: String? = null,
        model: dev.eightsix.opencode.core.model.ModelRef? = null,
        title: String? = null,
        parentId: String? = null,
    ): SessionInfo =
        data(
            "POST",
            "/api/session",
            body =
                buildJsonObject {
                    directory?.let { put("location", buildJsonObject { put("directory", it) }) }
                    agent?.let { put("agent", it) }
                    model?.let { m ->
                        put(
                            "model",
                            buildJsonObject {
                                put("id", m.id)
                                put("providerID", m.providerID)
                                m.variant?.let { put("variant", it) }
                            },
                        )
                    }
                    title?.let { put("title", it) }
                    parentId?.let { put("parentID", it) }
                },
        )

    @Operation("session.update")
    suspend fun sessionUpdate(
        id: String,
        title: String? = null,
        archived: Boolean? = null,
        permissions: List<PermissionRule>? = null,
    ) {
        noContent(
            "PATCH",
            "/api/session/$id",
            body =
                buildJsonObject {
                    title?.let { put("title", it) }
                    archived?.let { put("archived", it) }
                    permissions?.let { put("permissions", json.encodeToJsonElement(ListSerializer(PermissionRule.serializer()), it)) }
                },
        )
    }

    @Operation("session.remove")
    suspend fun sessionRemove(id: String) = noContent("DELETE", "/api/session/$id")

    @Operation("session.fork")
    suspend fun sessionFork(
        id: String,
        before: String? = null,
    ): SessionInfo = data("POST", "/api/session/$id/fork", body = buildJsonObject { before?.let { put("before", it) } })

    @Operation("session.switchAgent")
    suspend fun sessionSwitchAgent(
        id: String,
        agent: String,
    ) = noContent("POST", "/api/session/$id/agent", body = buildJsonObject { put("agent", agent) })

    @Operation("session.switchModel")
    suspend fun sessionSwitchModel(
        id: String,
        model: dev.eightsix.opencode.core.model.ModelRef,
    ) = noContent(
        "POST",
        "/api/session/$id/model",
        body =
            buildJsonObject {
                put(
                    "model",
                    buildJsonObject {
                        put("id", model.id)
                        put("providerID", model.providerID)
                        model.variant?.let { put("variant", it) }
                    },
                )
            },
    )

    @Operation("session.move")
    suspend fun sessionMove(
        id: String,
        directory: String,
    ) = noContent("POST", "/api/session/$id/move", body = buildJsonObject { put("directory", directory) })

    @Operation("session.prompt")
    suspend fun sessionPrompt(
        id: String,
        prompt: PromptBody,
    ): InboxItem = data("POST", "/api/session/$id/prompt", body = json.encodeToJsonElement(PromptBody.serializer(), prompt))

    @Operation("session.command")
    suspend fun sessionCommand(
        id: String,
        name: String,
        text: String,
        delivery: String? = null,
    ) = noContent(
        "POST",
        "/api/session/$id/command",
        body =
            buildJsonObject {
                put("name", name)
                put("text", text)
                delivery?.let { put("delivery", it) }
            },
    )

    @Operation("session.shell")
    suspend fun sessionShell(
        id: String,
        command: String,
    ) = noContent("POST", "/api/session/$id/shell", body = buildJsonObject { put("command", command) })

    @Operation("session.compact")
    suspend fun sessionCompact(
        id: String,
        delivery: String? = null,
    ) {
        noContent("POST", "/api/session/$id/compact", body = buildJsonObject { delivery?.let { put("delivery", it) } })
    }

    @Operation("session.interrupt")
    suspend fun sessionInterrupt(
        id: String,
        resume: Boolean = false,
    ): SessionInterruptResponse =
        fetch(SessionInterruptResponse.serializer(), "POST", "/api/session/$id/interrupt", query = listOf("resume" to resume.toString()))

    @Operation("session.background")
    suspend fun sessionBackground(id: String) = noContent("POST", "/api/session/$id/background")

    @Operation("session.view")
    suspend fun sessionView(
        id: String,
        idle: Long,
    ) = noContent("POST", "/api/session/$id/view", body = buildJsonObject { put("idle", idle) })

    @Operation("session.generate")
    suspend fun sessionGenerate(
        id: String,
        prompt: String,
    ): String =
        fetch(
            SessionGenerateResponse.serializer(),
            "POST",
            "/api/session/$id/generate",
            body = buildJsonObject { put("prompt", prompt) },
        ).data.text

    @Operation("session.environment")
    suspend fun sessionEnvironment(
        id: String,
        variables: Map<String, String>,
    ) = noContent(
        "PUT",
        "/api/session/$id/environment",
        body = buildJsonObject { put("variables", buildJsonObject { variables.forEach { (k, v) -> put(k, v) } }) },
    )

    @Operation("session.message.list")
    suspend fun sessionMessageList(
        id: String,
        limit: Int = 50,
        order: String = "desc",
        cursor: String? = null,
    ): Page<Message> =
        fetch(
            Page.serializer(MessageSerializer),
            "GET",
            "/api/session/$id/message",
            query = listOf("limit" to limit.toString(), "order" to if (cursor == null) order else null, "cursor" to cursor),
        )

    @Operation("session.message.get")
    suspend fun sessionMessageGet(
        id: String,
        messageId: String,
    ): Message = fetch(DataEnvelope.serializer(MessageSerializer), "GET", "/api/session/$id/message/$messageId").data

    @Operation("session.context")
    suspend fun sessionContext(id: String): List<Message> =
        fetch(DataEnvelope.serializer(ListSerializer(MessageSerializer)), "GET", "/api/session/$id/context").data

    @Operation("session.diff")
    suspend fun sessionDiff(
        id: String,
        from: String? = null,
        to: String? = null,
        context: Int = 3,
    ): List<FileDiff> = data("GET", "/api/session/$id/diff", query = listOf("from" to from, "to" to to, "context" to context.toString()))

    // revert

    @Operation("session.revert.stage")
    suspend fun sessionRevertStage(
        id: String,
        messageId: String,
        files: Boolean = true,
    ): SessionRevert =
        data(
            "POST",
            "/api/session/$id/revert/stage",
            body =
                buildJsonObject {
                    put("messageID", messageId)
                    put("files", files)
                },
        )

    @Operation("session.revert.clear")
    suspend fun sessionRevertClear(id: String) = noContent("DELETE", "/api/session/$id/revert")

    @Operation("session.revert.commit")
    suspend fun sessionRevertCommit(id: String) = noContent("POST", "/api/session/$id/revert/commit")

    // inbox

    @Operation("session.inbox.list")
    suspend fun sessionInboxList(id: String): List<InboxItem> = data("GET", "/api/session/$id/inbox")

    @Operation("session.inbox.cancel")
    suspend fun sessionInboxCancel(
        id: String,
        inboxId: String,
    ) = noContent("DELETE", "/api/session/$id/inbox/$inboxId")

    @Operation("session.inbox.update")
    suspend fun sessionInboxUpdate(
        id: String,
        inboxId: String,
        delivery: String,
    ) = noContent("PATCH", "/api/session/$id/inbox/$inboxId", body = buildJsonObject { put("delivery", delivery) })

    // endregion

    // region permissions & forms

    @Operation("session.permission.list")
    suspend fun sessionPermissionList(id: String): List<PermissionRequest> = data("GET", "/api/session/$id/permission")

    @Operation("session.permission.reply")
    suspend fun sessionPermissionReply(
        id: String,
        requestId: String,
        decision: String,
        message: String? = null,
    ) = noContent(
        "POST",
        "/api/session/$id/permission/$requestId/reply",
        body =
            buildJsonObject {
                put("decision", decision)
                message?.let { put("message", it) }
            },
    )

    @Operation("permission.request.list")
    suspend fun permissionRequestList(directory: String? = null): List<PermissionRequest> =
        data("GET", "/api/permission/request", directory)

    @Operation("session.form.list")
    suspend fun sessionFormList(id: String): List<FormInfo> = data("GET", "/api/session/$id/form")

    @Operation("form.list")
    suspend fun formList(directory: String? = null): List<FormInfo> = data("GET", "/api/form", directory)

    @Operation("session.form.reply")
    suspend fun sessionFormReply(
        id: String,
        formId: String,
        answer: JsonObject,
    ) = noContent("POST", "/api/session/$id/form/$formId/reply", body = buildJsonObject { put("answer", answer) })

    @Operation("session.form.cancel")
    suspend fun sessionFormCancel(
        id: String,
        formId: String,
        message: String? = null,
    ) = noContent("DELETE", "/api/session/$id/form/$formId", query = listOf("message" to message))

    // endregion

    // region vcs, files, worktrees

    @Operation("vcs.get")
    suspend fun vcsGet(directory: String): VcsInfo = data("GET", "/api/vcs", directory)

    @Operation("vcs.status")
    suspend fun vcsStatus(directory: String): List<VcsFileStatus> = data("GET", "/api/vcs/status", directory)

    @Operation("vcs.base")
    suspend fun vcsBase(directory: String): VcsBase? = data("GET", "/api/vcs/base", directory)

    @Operation("vcs.branch.list")
    suspend fun vcsBranchList(
        directory: String,
        search: String? = null,
        limit: Int = 50,
    ): List<String> = data("GET", "/api/vcs/branch", directory, listOf("search" to search, "limit" to limit.toString()))

    @Operation("vcs.diff")
    suspend fun vcsDiff(
        directory: String,
        mode: String,
        base: String? = null,
        context: Int = 3,
        untracked: String? = null,
    ): List<FileDiff> =
        data(
            "GET",
            "/api/vcs/diff",
            directory,
            listOf("mode" to mode, "base" to base, "context" to context.toString(), "untracked" to untracked),
        )

    @Operation("vcs.init")
    suspend fun vcsInit(directory: String) = noContent("POST", "/api/vcs/init", directory)

    @Operation("fs.list")
    suspend fun fsList(
        directory: String,
        path: String? = null,
    ): List<FsEntry> = data("GET", "/api/fs/list", directory, listOf("path" to path))

    @Operation("fs.find")
    suspend fun fsFind(
        directory: String,
        query: String,
        type: String? = null,
        limit: Int = 50,
    ): List<FsEntry> = data("GET", "/api/fs/find", directory, listOf("query" to query, "type" to type, "limit" to limit.toString()))

    /** Reads file bytes (`GET /api/fs/read/<path>`). [range] is an HTTP `Range` value such as `bytes=0-262143`. */
    @Operation("fs.read")
    suspend fun fsRead(
        directory: String,
        path: String,
        range: String? = null,
    ): ByteArray {
        val encoded = path.split('/').joinToString("/", transform = ::encodePathSegment)
        val response =
            execute(
                "GET",
                url("/api/fs/read/" + encoded.trimStart('/'), directory),
                headers = listOfNotNull(range?.let { "Range" to it }).toMap(),
            )
        return response.use { it.body.bytes() }
    }

    @Operation("worktree.list")
    suspend fun worktreeList(projectId: String): List<String> =
        fetch(ListSerializer(String.serializer()), "GET", "/api/worktree", query = listOf("projectID" to projectId))

    @Operation("worktree.create")
    suspend fun worktreeCreate(
        projectId: String,
        from: String?,
        branch: String?,
        name: String?,
    ): WorktreeInfo =
        fetch(
            WorktreeInfo.serializer(),
            "POST",
            "/api/worktree",
            body =
                buildJsonObject {
                    put("projectID", projectId)
                    from?.let { put("from", it) }
                    branch?.let { put("branch", it) }
                    name?.let { put("name", it) }
                },
        )

    // endregion

    // region shells & ptys

    @Operation("shell.list")
    suspend fun shellList(directory: String): List<ShellInfo> = data("GET", "/api/shell", directory)

    @Operation("shell.create")
    suspend fun shellCreate(
        directory: String,
        command: String,
        cwd: String? = null,
        timeoutSeconds: Int? = null,
    ): ShellInfo =
        data(
            "POST",
            "/api/shell",
            directory,
            body =
                buildJsonObject {
                    put("command", command)
                    cwd?.let { put("cwd", it) }
                    timeoutSeconds?.let { put("timeout", it) }
                },
        )

    @Operation("shell.remove")
    suspend fun shellRemove(
        directory: String,
        id: String,
    ) = noContent("DELETE", "/api/shell/$id", directory)

    @Operation("shell.output")
    suspend fun shellOutput(
        directory: String,
        id: String,
        cursor: Long = 0,
        limit: Long = 65_536,
    ): ShellOutput = data("GET", "/api/shell/$id/output", directory, listOf("cursor" to cursor.toString(), "limit" to limit.toString()))

    @Operation("pty.list")
    suspend fun ptyList(directory: String): List<PtyInfo> = data("GET", "/api/pty", directory)

    @Operation("pty.create")
    suspend fun ptyCreate(
        directory: String,
        cwd: String?,
        title: String?,
    ): PtyInfo =
        data(
            "POST",
            "/api/pty",
            directory,
            body =
                buildJsonObject {
                    cwd?.let { put("cwd", it) }
                    title?.let { put("title", it) }
                },
        )

    @Operation("pty.update")
    suspend fun ptyUpdate(
        directory: String,
        id: String,
        title: String? = null,
        rows: Int? = null,
        cols: Int? = null,
    ): PtyInfo =
        data(
            "PUT",
            "/api/pty/$id",
            directory,
            body =
                buildJsonObject {
                    title?.let { put("title", it) }
                    if (rows != null && cols != null) {
                        put(
                            "size",
                            buildJsonObject {
                                put("rows", rows)
                                put("cols", cols)
                            },
                        )
                    }
                },
        )

    @Operation("pty.remove")
    suspend fun ptyRemove(
        directory: String,
        id: String,
    ) = noContent("DELETE", "/api/pty/$id", directory)

    @Operation("pty.connect.token")
    suspend fun ptyConnectToken(
        directory: String,
        id: String,
    ): String {
        val obj =
            execute("POST", url("/api/pty/$id/connect-token", directory), headers = mapOf("x-opencode-ticket" to "1")).use {
                it.body.string()
            }
        val data = (json.parseToJsonElement(obj) as JsonObject)["data"] as? JsonObject
        return (data?.get("ticket") as? JsonPrimitive)?.content ?: throw AppError.Server("ticket", "missing ticket")
    }

    // endregion

    // region misc

    @Operation("rpc.call")
    suspend fun rpcCall(
        rpcId: String,
        method: String,
        directory: String?,
        input: JsonElement?,
    ): JsonElement = raw("POST", "/api/rpc/$rpcId/$method", directory, body = buildJsonObject { input?.let { put("input", it) } })

    /** Builds a WebSocket URL (ws/wss) for `path` on the active base URL. */
    fun webSocketUrl(
        path: String,
        directory: String?,
        query: List<Pair<String, String?>>,
    ): HttpUrl = url(path, directory, query)

    // endregion
}

/** `session.prompt` body. */
@Serializable
data class PromptBody(
    val text: String,
    val files: List<PromptFileInput>? = null,
    val agents: List<PromptAgent>? = null,
    val skills: List<PromptSkillInput>? = null,
    val delivery: String? = null,
    val resume: Boolean? = null,
)

@Serializable
data class PromptFileInput(
    val uri: String,
    val source: PromptFileSource? = null,
    val name: String? = null,
    val description: String? = null,
    val mention: PromptMention? = null,
)

@Serializable
data class PromptSkillInput(
    val id: String,
    val mention: PromptMention? = null,
)
