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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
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
            val text = response.use { r -> withContext(Dispatchers.IO) { r.body.string() } }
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
        val text =
            execute(method, url(path, directory, query), bodyOf(body), experimental = experimental).use { r ->
                withContext(Dispatchers.IO) { r.body.string() }
            }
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
        val text =
            execute(method, url(path, directory, query), bodyOf(body), headers, experimental).use { r ->
                withContext(Dispatchers.IO) { r.body.string() }
            }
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
        val response = execute(method, url(path, directory, query), bodyOf(body), experimental = experimental)
        withContext(Dispatchers.IO) { response.close() }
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
    suspend fun configGet(directory: String? = null): JsonElement = fetch(JsonElement.serializer(), "GET", "/api/config", directory)

    @Operation("config.shells")
    suspend fun configShells(): JsonElement = fetch(JsonElement.serializer(), "GET", "/api/config/shell")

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
        return response.use { r -> withContext(Dispatchers.IO) { r.body.bytes() } }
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
                withContext(Dispatchers.IO) { it.body.string() }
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

    private suspend fun call(
        method: String,
        path: String,
        directory: String?,
        query: List<Pair<String, String?>>,
        body: RequestBody?,
        headers: Map<String, String>,
        experimental: Boolean,
    ): Response = execute(method, url(path, directory, query), body, headers, experimental)

    private suspend fun callJson(
        method: String,
        path: String,
        directory: String?,
        query: List<Pair<String, String?>>,
        body: RequestBody?,
        headers: Map<String, String>,
        experimental: Boolean,
    ): JsonElement {
        val text =
            call(method, path, directory, query, body, headers, experimental).use { r -> withContext(Dispatchers.IO) { r.body.string() } }
        return if (text.isBlank()) JsonNull else json.parseToJsonElement(text)
    }

    private fun mapOfNotNull(vararg pairs: Pair<String, String?>): Map<String, String> =
        pairs.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()

    // region generated from openapi.json (raw JSON in and out; typed wrappers are added where a screen needs them)

    @Operation("location.reload")
    suspend fun locationReload(directory: String? = null): Unit =
        call("POST", "/api/location/reload", directory, listOf(), null, emptyMap(), false).close()

    @Operation("plugin.check")
    suspend fun pluginCheck(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/plugin/check", directory, listOf(), bodyOf(body), emptyMap(), false)

    @Operation("plugin.update")
    suspend fun pluginUpdate(
        body: JsonElement,
        directory: String? = null,
    ): Unit = call("POST", "/api/plugin/update", directory, listOf(), bodyOf(body), emptyMap(), false).close()

    @Operation("experimental.session.stats")
    suspend fun experimentalSessionStats(
        from: String? = null,
        to: String? = null,
        project: String? = null,
        timezone: String? = null,
        tools: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/session/stats",
            directory,
            listOf("from" to from, "to" to to, "project" to project, "timezone" to timezone, "tools" to tools),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.session.import")
    suspend fun experimentalSessionImport(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/session/import", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.session.export")
    suspend fun experimentalSessionExport(
        sessionID: String,
        sanitize: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/session/${encodePathSegment(sessionID)}/export",
            directory,
            listOf("sanitize" to sanitize),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.session.skill")
    suspend fun experimentalSessionSkill(
        sessionID: String,
        body: JsonElement,
        directory: String? = null,
    ): Unit =
        call("POST", "/api/experimental/session/${encodePathSegment(sessionID)}/skill", directory, listOf(), bodyOf(body), emptyMap(), true)
            .close()

    @Operation("session.synthetic")
    suspend fun sessionSynthetic(
        sessionID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson("POST", "/api/session/${encodePathSegment(sessionID)}/synthetic", directory, listOf(), bodyOf(body), emptyMap(), false)

    @Operation("experimental.session.wait")
    suspend fun experimentalSessionWait(
        sessionID: String,
        directory: String? = null,
    ): Unit =
        call("POST", "/api/experimental/session/${encodePathSegment(sessionID)}/wait", directory, listOf(), null, emptyMap(), true).close()

    @Operation("experimental.session.contextUsage")
    suspend fun experimentalSessionContextUsage(
        sessionID: String,
        topItems: String? = null,
        includeText: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/session/${encodePathSegment(sessionID)}/context/usage",
            directory,
            listOf("topItems" to topItems, "includeText" to includeText),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.session.contextRaw")
    suspend fun experimentalSessionContextRaw(
        sessionID: String,
        includePrompt: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/session/${encodePathSegment(sessionID)}/context/raw",
            directory,
            listOf("includePrompt" to includePrompt),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.session.instructions.entry.list")
    suspend fun experimentalSessionInstructionsEntryList(
        sessionID: String,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/session/${encodePathSegment(sessionID)}/instructions/entries",
            directory,
            listOf(),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.session.instructions.entry.put")
    suspend fun experimentalSessionInstructionsEntryPut(
        sessionID: String,
        key: String,
        body: JsonElement,
        directory: String? = null,
    ): Unit =
        call(
            "PUT",
            "/api/experimental/session/${encodePathSegment(sessionID)}/instructions/entries/${encodePathSegment(key)}",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            true,
        ).close()

    @Operation("experimental.session.instructions.entry.remove")
    suspend fun experimentalSessionInstructionsEntryRemove(
        sessionID: String,
        key: String,
        directory: String? = null,
    ): Unit =
        call(
            "DELETE",
            "/api/experimental/session/${encodePathSegment(sessionID)}/instructions/entries/${encodePathSegment(key)}",
            directory,
            listOf(),
            null,
            emptyMap(),
            true,
        ).close()

    @Operation("experimental.session.log")
    suspend fun experimentalSessionLog(
        sessionID: String,
        after: String? = null,
        follow: String? = null,
        directory: String? = null,
    ): String =
        call(
            "GET",
            "/api/experimental/session/${encodePathSegment(sessionID)}/log",
            directory,
            listOf("after" to after, "follow" to follow),
            null,
            emptyMap(),
            true,
        ).use { r -> withContext(Dispatchers.IO) { r.body.string() } }

    @Operation("session.form.create")
    suspend fun sessionFormCreate(
        sessionID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson("POST", "/api/session/${encodePathSegment(sessionID)}/form", directory, listOf(), bodyOf(body), emptyMap(), false)

    @Operation("session.form.get")
    suspend fun sessionFormGet(
        sessionID: String,
        formID: String,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/session/${encodePathSegment(sessionID)}/form/${encodePathSegment(formID)}",
            directory,
            listOf(),
            null,
            emptyMap(),
            false,
        )

    @Operation("experimental.generate.text")
    suspend fun experimentalGenerateText(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/generate/text", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.generate.image")
    suspend fun experimentalGenerateImage(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/generate/image", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.generate.speech")
    suspend fun experimentalGenerateSpeech(
        body: JsonElement,
        directory: String? = null,
    ): ByteArray =
        call("POST", "/api/experimental/generate/speech", directory, listOf(), bodyOf(body), emptyMap(), true).use { r ->
            withContext(Dispatchers.IO) { r.body.bytes() }
        }

    @Operation("experimental.generate.transcription")
    suspend fun experimentalGenerateTranscription(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/generate/transcription", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.generate.video.create")
    suspend fun experimentalGenerateVideoCreate(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/generate/video", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.generate.video.get")
    suspend fun experimentalGenerateVideoGet(
        id: String,
        directory: String? = null,
    ): JsonElement =
        callJson("GET", "/api/experimental/generate/video/${encodePathSegment(id)}", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.generate.decisions")
    suspend fun experimentalGenerateDecisions(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/generate/decisions", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.voice.models")
    suspend fun experimentalVoiceModels(directory: String? = null): JsonElement =
        callJson("GET", "/api/experimental/voice/models", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.voice.session")
    suspend fun experimentalVoiceSession(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/voice/session", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("provider.get")
    suspend fun providerGet(
        providerID: String,
        directory: String? = null,
    ): JsonElement = callJson("GET", "/api/provider/${encodePathSegment(providerID)}", directory, listOf(), null, emptyMap(), false)

    @Operation("integration.get")
    suspend fun integrationGet(
        integrationID: String,
        directory: String? = null,
    ): JsonElement = callJson("GET", "/api/integration/${encodePathSegment(integrationID)}", directory, listOf(), null, emptyMap(), false)

    @Operation("integration.connect.key")
    suspend fun integrationConnectKey(
        integrationID: String,
        body: JsonElement,
        directory: String? = null,
    ): Unit =
        call(
            "POST",
            "/api/integration/${encodePathSegment(integrationID)}/connect/key",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            false,
        ).close()

    @Operation("integration.connect.external")
    suspend fun integrationConnectExternal(
        integrationID: String,
        body: JsonElement,
        directory: String? = null,
    ): Unit =
        call(
            "POST",
            "/api/integration/${encodePathSegment(integrationID)}/connect/external",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            false,
        ).close()

    @Operation("integration.oauth.connect")
    suspend fun integrationOauthConnect(
        integrationID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "POST",
            "/api/integration/${encodePathSegment(integrationID)}/connect/oauth",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            false,
        )

    @Operation("integration.oauth.status")
    suspend fun integrationOauthStatus(
        integrationID: String,
        attemptID: String,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/integration/${encodePathSegment(integrationID)}/connect/oauth/${encodePathSegment(attemptID)}",
            directory,
            listOf(),
            null,
            emptyMap(),
            false,
        )

    @Operation("integration.oauth.cancel")
    suspend fun integrationOauthCancel(
        integrationID: String,
        attemptID: String,
        directory: String? = null,
    ): Unit =
        call(
            "DELETE",
            "/api/integration/${encodePathSegment(integrationID)}/connect/oauth/${encodePathSegment(attemptID)}",
            directory,
            listOf(),
            null,
            emptyMap(),
            false,
        ).close()

    @Operation("integration.oauth.complete")
    suspend fun integrationOauthComplete(
        integrationID: String,
        attemptID: String,
        body: JsonElement,
        directory: String? = null,
    ): Unit =
        call(
            "POST",
            "/api/integration/${encodePathSegment(integrationID)}/connect/oauth/${encodePathSegment(attemptID)}/complete",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            false,
        ).close()

    @Operation("integration.command.connect")
    suspend fun integrationCommandConnect(
        integrationID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "POST",
            "/api/integration/${encodePathSegment(integrationID)}/connect/command",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            false,
        )

    @Operation("integration.command.status")
    suspend fun integrationCommandStatus(
        integrationID: String,
        attemptID: String,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/integration/${encodePathSegment(integrationID)}/connect/command/${encodePathSegment(attemptID)}",
            directory,
            listOf(),
            null,
            emptyMap(),
            false,
        )

    @Operation("integration.command.cancel")
    suspend fun integrationCommandCancel(
        integrationID: String,
        attemptID: String,
        directory: String? = null,
    ): Unit =
        call(
            "DELETE",
            "/api/integration/${encodePathSegment(integrationID)}/connect/command/${encodePathSegment(attemptID)}",
            directory,
            listOf(),
            null,
            emptyMap(),
            false,
        ).close()

    @Operation("experimental.mcp.add")
    suspend fun experimentalMcpAdd(
        server: String,
        body: JsonElement,
        directory: String? = null,
    ): Unit = call("PUT", "/api/experimental/mcp/${encodePathSegment(server)}", directory, listOf(), bodyOf(body), emptyMap(), true).close()

    @Operation("experimental.mcp.remove")
    suspend fun experimentalMcpRemove(
        server: String,
        directory: String? = null,
    ): Unit = call("DELETE", "/api/experimental/mcp/${encodePathSegment(server)}", directory, listOf(), null, emptyMap(), true).close()

    @Operation("mcp.resource.catalog")
    suspend fun mcpResourceCatalog(directory: String? = null): JsonElement =
        callJson("GET", "/api/mcp/resource", directory, listOf(), null, emptyMap(), false)

    @Operation("experimental.mcp.app.resource")
    suspend fun experimentalMcpAppResource(
        server: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "POST",
            "/api/experimental/mcp/${encodePathSegment(server)}/app/resource",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            true,
        )

    @Operation("experimental.mcp.app.call")
    suspend fun experimentalMcpAppCall(
        server: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson("POST", "/api/experimental/mcp/${encodePathSegment(server)}/app/call", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("credential.list")
    suspend fun credentialList(directory: String? = null): JsonElement =
        callJson("GET", "/api/credential", directory, listOf(), null, emptyMap(), false)

    @Operation("credential.create")
    suspend fun credentialCreate(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/credential", directory, listOf(), bodyOf(body), emptyMap(), false)

    @Operation("credential.update")
    suspend fun credentialUpdate(
        credentialID: String,
        body: JsonElement,
        directory: String? = null,
    ): Unit =
        call("PATCH", "/api/credential/${encodePathSegment(credentialID)}", directory, listOf(), bodyOf(body), emptyMap(), false).close()

    @Operation("credential.remove")
    suspend fun credentialRemove(
        credentialID: String,
        directory: String? = null,
    ): Unit = call("DELETE", "/api/credential/${encodePathSegment(credentialID)}", directory, listOf(), null, emptyMap(), false).close()

    @Operation("credential.activate")
    suspend fun credentialActivate(
        credentialID: String,
        directory: String? = null,
    ): Unit =
        call("POST", "/api/credential/${encodePathSegment(credentialID)}/activate", directory, listOf(), null, emptyMap(), false).close()

    @Operation("permission.saved.update")
    suspend fun permissionSavedUpdate(
        id: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson("PATCH", "/api/permission/saved/${encodePathSegment(id)}", directory, listOf(), bodyOf(body), emptyMap(), false)

    @Operation("session.permission.create")
    suspend fun sessionPermissionCreate(
        sessionID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson("POST", "/api/session/${encodePathSegment(sessionID)}/permission", directory, listOf(), bodyOf(body), emptyMap(), false)

    @Operation("session.permission.get")
    suspend fun sessionPermissionGet(
        sessionID: String,
        requestID: String,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/session/${encodePathSegment(sessionID)}/permission/${encodePathSegment(requestID)}",
            directory,
            listOf(),
            null,
            emptyMap(),
            false,
        )

    @Operation("experimental.fs.write")
    suspend fun experimentalFsWrite(
        path: String,
        content: ByteArray,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "POST",
            "/api/experimental/fs/write",
            directory,
            listOf("path" to path),
            content.toRequestBody("application/octet-stream".toMediaType()),
            emptyMap(),
            true,
        )

    @Operation("experimental.fs.watch")
    suspend fun experimentalFsWatch(
        body: JsonElement,
        directory: String? = null,
    ): Unit = call("POST", "/api/experimental/fs/watch", directory, listOf(), bodyOf(body), emptyMap(), true).close()

    @Operation("experimental.fs.unwatch")
    suspend fun experimentalFsUnwatch(
        body: JsonElement,
        directory: String? = null,
    ): Unit = call("DELETE", "/api/experimental/fs/watch", directory, listOf(), bodyOf(body), emptyMap(), true).close()

    @Operation("experimental.skill.file")
    suspend fun experimentalSkillFile(
        skillID: String,
        wildcard: String,
        directory: String? = null,
    ): ByteArray =
        call(
            "GET",
            "/api/experimental/skill/${encodePathSegment(skillID)}/file/".let {
                it + wildcard.split('/').joinToString("/") { s -> encodePathSegment(s) }
            },
            directory,
            listOf(),
            null,
            emptyMap(),
            true,
        ).use { r -> withContext(Dispatchers.IO) { r.body.bytes() } }

    @Operation("pty.get")
    suspend fun ptyGet(
        ptyID: String,
        directory: String? = null,
    ): JsonElement = callJson("GET", "/api/pty/${encodePathSegment(ptyID)}", directory, listOf(), null, emptyMap(), false)

    @Operation("pty.connect")
    suspend fun ptyConnect(
        ptyID: String,
        cursor: String? = null,
        ticket: String? = null,
        directory: String? = null,
    ): HttpUrl = webSocketUrl("/api/pty/${encodePathSegment(ptyID)}/connect", directory, listOf("cursor" to cursor, "ticket" to ticket))

    @Operation("experimental.persistentPty.read")
    suspend fun experimentalPersistentPtyRead(
        sessionID: String,
        lines: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/session/${encodePathSegment(sessionID)}/terminal/read",
            directory,
            listOf("lines" to lines),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.persistentPty.list")
    suspend fun experimentalPersistentPtyList(
        sessionID: String,
        directory: String? = null,
    ): JsonElement =
        callJson("GET", "/api/experimental/session/${encodePathSegment(sessionID)}/terminal", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.persistentPty.create")
    suspend fun experimentalPersistentPtyCreate(
        sessionID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "POST",
            "/api/experimental/session/${encodePathSegment(sessionID)}/terminal",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            true,
        )

    @Operation("experimental.persistentPty.get")
    suspend fun experimentalPersistentPtyGet(
        ptyID: String,
        directory: String? = null,
    ): JsonElement =
        callJson("GET", "/api/experimental/persistent-pty/${encodePathSegment(ptyID)}", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.persistentPty.update")
    suspend fun experimentalPersistentPtyUpdate(
        ptyID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson("PUT", "/api/experimental/persistent-pty/${encodePathSegment(ptyID)}", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.persistentPty.remove")
    suspend fun experimentalPersistentPtyRemove(
        ptyID: String,
        directory: String? = null,
    ): Unit =
        call("DELETE", "/api/experimental/persistent-pty/${encodePathSegment(ptyID)}", directory, listOf(), null, emptyMap(), true).close()

    @Operation("experimental.persistentPty.snapshot")
    suspend fun experimentalPersistentPtySnapshot(
        ptyID: String,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/persistent-pty/${encodePathSegment(ptyID)}/snapshot",
            directory,
            listOf(),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.persistentPty.connectToken")
    suspend fun experimentalPersistentPtyConnectToken(
        ptyID: String,
        ticketHeader: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "POST",
            "/api/experimental/persistent-pty/${encodePathSegment(ptyID)}/connect-token",
            directory,
            listOf(),
            null,
            mapOfNotNull("x-opencode-ticket" to ticketHeader),
            true,
        )

    @Operation("experimental.persistentPty.connect")
    suspend fun experimentalPersistentPtyConnect(
        ptyID: String,
        attachmentId: String? = null,
        cursor: String? = null,
        role: String? = null,
        takeover: String? = null,
        inputProtocol: String? = null,
        ticket: String? = null,
        directory: String? = null,
    ): HttpUrl =
        webSocketUrl(
            "/api/experimental/persistent-pty/${encodePathSegment(ptyID)}/connect",
            directory,
            listOf(
                "attachment_id" to attachmentId,
                "cursor" to cursor,
                "role" to role,
                "takeover" to takeover,
                "input_protocol" to inputProtocol,
                "ticket" to ticket,
            ),
        )

    @Operation("experimental.media.get")
    suspend fun experimentalMediaGet(
        hash: String,
        directory: String? = null,
    ): ByteArray =
        call("GET", "/api/experimental/media/${encodePathSegment(hash)}", directory, listOf(), null, emptyMap(), true).use {
            withContext(Dispatchers.IO) { it.body.bytes() }
        }

    @Operation("experimental.blob.list")
    suspend fun experimentalBlobList(
        sessionID: String? = null,
        mime: String? = null,
        limit: String? = null,
        cursor: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/blob",
            directory,
            listOf("sessionID" to sessionID, "mime" to mime, "limit" to limit, "cursor" to cursor),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.blob.create")
    suspend fun experimentalBlobCreate(
        content: ByteArray,
        name: String? = null,
        sessionID: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "POST",
            "/api/experimental/blob",
            directory,
            listOf("name" to name, "sessionID" to sessionID),
            content.toRequestBody("application/octet-stream".toMediaType()),
            emptyMap(),
            true,
        )

    @Operation("experimental.blob.get")
    suspend fun experimentalBlobGet(
        blobID: String,
        directory: String? = null,
    ): JsonElement = callJson("GET", "/api/experimental/blob/${encodePathSegment(blobID)}", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.blob.update")
    suspend fun experimentalBlobUpdate(
        blobID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson("PATCH", "/api/experimental/blob/${encodePathSegment(blobID)}", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.blob.remove")
    suspend fun experimentalBlobRemove(
        blobID: String,
        directory: String? = null,
    ): Unit = call("DELETE", "/api/experimental/blob/${encodePathSegment(blobID)}", directory, listOf(), null, emptyMap(), true).close()

    @Operation("experimental.blob.content")
    suspend fun experimentalBlobContent(
        blobID: String,
        directory: String? = null,
    ): ByteArray =
        call("GET", "/api/experimental/blob/${encodePathSegment(blobID)}/content", directory, listOf(), null, emptyMap(), true).use {
            withContext(Dispatchers.IO) { it.body.bytes() }
        }

    @Operation("experimental.automation.create")
    suspend fun experimentalAutomationCreate(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/automation", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.automation.list")
    suspend fun experimentalAutomationList(
        sessionID: String? = null,
        directoryQuery: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/automation",
            directory,
            listOf("sessionID" to sessionID, "directory" to directoryQuery),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.automation.get")
    suspend fun experimentalAutomationGet(
        automationID: String,
        directory: String? = null,
    ): JsonElement =
        callJson("GET", "/api/experimental/automation/${encodePathSegment(automationID)}", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.automation.update")
    suspend fun experimentalAutomationUpdate(
        automationID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "PATCH",
            "/api/experimental/automation/${encodePathSegment(automationID)}",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            true,
        )

    @Operation("experimental.automation.delete")
    suspend fun experimentalAutomationDelete(
        automationID: String,
        directory: String? = null,
    ): Unit =
        call("DELETE", "/api/experimental/automation/${encodePathSegment(automationID)}", directory, listOf(), null, emptyMap(), true)
            .close()

    @Operation("experimental.automation.pause")
    suspend fun experimentalAutomationPause(
        automationID: String,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "POST",
            "/api/experimental/automation/${encodePathSegment(automationID)}/pause",
            directory,
            listOf(),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.automation.resume")
    suspend fun experimentalAutomationResume(
        automationID: String,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "POST",
            "/api/experimental/automation/${encodePathSegment(automationID)}/resume",
            directory,
            listOf(),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.automation.run")
    suspend fun experimentalAutomationRun(
        automationID: String,
        directory: String? = null,
    ): JsonElement =
        callJson("POST", "/api/experimental/automation/${encodePathSegment(automationID)}/run", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.artifacts.providers")
    suspend fun experimentalArtifactsProviders(directory: String? = null): JsonElement =
        callJson("GET", "/api/experimental/artifacts/providers", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.artifacts.list")
    suspend fun experimentalArtifactsList(
        sessionID: String? = null,
        provider: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/artifacts",
            directory,
            listOf("sessionID" to sessionID, "provider" to provider),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.artifacts.create")
    suspend fun experimentalArtifactsCreate(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/artifacts", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.artifacts.get")
    suspend fun experimentalArtifactsGet(
        artifactID: String,
        directory: String? = null,
    ): JsonElement =
        callJson("GET", "/api/experimental/artifacts/${encodePathSegment(artifactID)}", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.artifacts.update")
    suspend fun experimentalArtifactsUpdate(
        artifactID: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "PATCH",
            "/api/experimental/artifacts/${encodePathSegment(artifactID)}",
            directory,
            listOf(),
            bodyOf(body),
            emptyMap(),
            true,
        )

    @Operation("experimental.artifacts.delete")
    suspend fun experimentalArtifactsDelete(
        artifactID: String,
        directory: String? = null,
    ): Unit =
        call("DELETE", "/api/experimental/artifacts/${encodePathSegment(artifactID)}", directory, listOf(), null, emptyMap(), true).close()

    @Operation("experimental.artifacts.view")
    suspend fun experimentalArtifactsView(
        artifactID: String,
        wildcard: String,
        directory: String? = null,
    ): ByteArray =
        call(
            "GET",
            "/api/experimental/artifacts/${encodePathSegment(artifactID)}/view/".let {
                it + wildcard.split('/').joinToString("/") { s -> encodePathSegment(s) }
            },
            directory,
            listOf(),
            null,
            emptyMap(),
            true,
        ).use { r -> withContext(Dispatchers.IO) { r.body.bytes() } }

    @Operation("experimental.secret.list")
    suspend fun experimentalSecretList(
        projectID: String? = null,
        scope: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson("GET", "/api/experimental/secret", directory, listOf("projectID" to projectID, "scope" to scope), null, emptyMap(), true)

    @Operation("experimental.secret.set")
    suspend fun experimentalSecretSet(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("PUT", "/api/experimental/secret", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.secret.remove")
    suspend fun experimentalSecretRemove(
        name: String,
        scope: String,
        projectID: String? = null,
        directory: String? = null,
    ): Unit =
        call(
            "DELETE",
            "/api/experimental/secret",
            directory,
            listOf("name" to name, "scope" to scope, "projectID" to projectID),
            null,
            emptyMap(),
            true,
        ).close()

    @Operation("experimental.job.list")
    suspend fun experimentalJobList(
        sessionID: String? = null,
        kind: String? = null,
        status: String? = null,
        descendants: String? = null,
        directory: String? = null,
    ): JsonElement =
        callJson(
            "GET",
            "/api/experimental/job",
            directory,
            listOf("sessionID" to sessionID, "kind" to kind, "status" to status, "descendants" to descendants),
            null,
            emptyMap(),
            true,
        )

    @Operation("experimental.job.cancel")
    suspend fun experimentalJobCancel(
        id: String,
        directory: String? = null,
    ): Unit = call("POST", "/api/experimental/job/${encodePathSegment(id)}/cancel", directory, listOf(), null, emptyMap(), true).close()

    @Operation("experimental.machine.list")
    suspend fun experimentalMachineList(directory: String? = null): JsonElement =
        callJson("GET", "/api/experimental/machine", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.machine.add")
    suspend fun experimentalMachineAdd(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/machine", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.machine.remove")
    suspend fun experimentalMachineRemove(
        name: String,
        directory: String? = null,
    ): Unit = call("DELETE", "/api/experimental/machine/${encodePathSegment(name)}", directory, listOf(), null, emptyMap(), true).close()

    @Operation("experimental.machine.update")
    suspend fun experimentalMachineUpdate(
        name: String,
        body: JsonElement,
        directory: String? = null,
    ): JsonElement =
        callJson("POST", "/api/experimental/machine/${encodePathSegment(name)}/update", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.machine.file.ticket")
    suspend fun experimentalMachineFileTicket(
        path: String,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/machine/file/ticket", directory, listOf("path" to path), null, emptyMap(), true)

    @Operation("experimental.machine.file.read")
    suspend fun experimentalMachineFileRead(
        path: String,
        ticket: String? = null,
        directory: String? = null,
    ): ByteArray =
        call("GET", "/api/experimental/machine/file/read", directory, listOf("path" to path, "ticket" to ticket), null, emptyMap(), true)
            .use { r -> withContext(Dispatchers.IO) { r.body.bytes() } }

    @Operation("experimental.machine.file.list")
    suspend fun experimentalMachineFileList(
        path: String,
        directory: String? = null,
    ): JsonElement = callJson("GET", "/api/experimental/machine/file/list", directory, listOf("path" to path), null, emptyMap(), true)

    @Operation("experimental.push.get")
    suspend fun experimentalPushGet(directory: String? = null): JsonElement =
        callJson("GET", "/api/experimental/push", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.push.device.remove")
    suspend fun experimentalPushDeviceRemove(
        deviceID: String,
        directory: String? = null,
    ): Unit =
        call("DELETE", "/api/experimental/push/device/${encodePathSegment(deviceID)}", directory, listOf(), null, emptyMap(), true).close()

    @Operation("experimental.space.write")
    suspend fun experimentalSpaceWrite(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/space/write", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.space.sync")
    suspend fun experimentalSpaceSync(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/experimental/space/sync", directory, listOf(), bodyOf(body), emptyMap(), true)

    @Operation("experimental.space.subscribe")
    suspend fun experimentalSpaceSubscribe(
        body: JsonElement,
        directory: String? = null,
    ): Unit = call("POST", "/api/experimental/space/subscribe", directory, listOf(), bodyOf(body), emptyMap(), true).close()

    @Operation("experimental.space.unsubscribe")
    suspend fun experimentalSpaceUnsubscribe(
        body: JsonElement,
        directory: String? = null,
    ): Unit = call("POST", "/api/experimental/space/unsubscribe", directory, listOf(), bodyOf(body), emptyMap(), true).close()

    @Operation("experimental.space.reset")
    suspend fun experimentalSpaceReset(directory: String? = null): Unit =
        call("POST", "/api/experimental/space/reset", directory, listOf(), null, emptyMap(), true).close()

    @Operation("shell.get")
    suspend fun shellGet(
        id: String,
        directory: String? = null,
    ): JsonElement = callJson("GET", "/api/shell/${encodePathSegment(id)}", directory, listOf(), null, emptyMap(), false)

    @Operation("worktree.remove")
    suspend fun worktreeRemove(
        body: JsonElement,
        directory: String? = null,
    ): Unit = call("DELETE", "/api/worktree", directory, listOf(), bodyOf(body), emptyMap(), false).close()

    @Operation("worktree.refresh")
    suspend fun worktreeRefresh(
        body: JsonElement,
        directory: String? = null,
    ): Unit = call("POST", "/api/worktree/refresh", directory, listOf(), bodyOf(body), emptyMap(), false).close()

    @Operation("debug.heapDump")
    suspend fun debugHeapDump(
        directoryQuery: String? = null,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/debug/heap-dump", directory, listOf("directory" to directoryQuery), null, emptyMap(), false)

    @Operation("debug.location.list")
    suspend fun debugLocationList(directory: String? = null): JsonElement =
        callJson("GET", "/api/debug/location", directory, listOf(), null, emptyMap(), false)

    @Operation("debug.location.evict")
    suspend fun debugLocationEvict(directory: String? = null): Unit =
        call("DELETE", "/api/debug/location", directory, listOf(), null, emptyMap(), false).close()

    @Operation("experimental.migration.v1.status")
    suspend fun experimentalMigrationV1Status(directory: String? = null): JsonElement =
        callJson("GET", "/api/experimental/migration/v1", directory, listOf(), null, emptyMap(), true)

    @Operation("websearch.providers")
    suspend fun websearchProviders(directory: String? = null): JsonElement =
        callJson("GET", "/api/websearch/provider", directory, listOf(), null, emptyMap(), false)

    @Operation("websearch.query")
    suspend fun websearchQuery(
        body: JsonElement,
        directory: String? = null,
    ): JsonElement = callJson("POST", "/api/websearch", directory, listOf(), bodyOf(body), emptyMap(), false)

    @Operation("experimental.usage.limits")
    suspend fun experimentalUsageLimits(directory: String? = null): JsonElement =
        callJson("GET", "/api/experimental/usage/limits", directory, listOf(), null, emptyMap(), true)

    @Operation("experimental.config.update")
    suspend fun experimentalConfigUpdate(
        body: JsonElement,
        directory: String? = null,
    ): Unit = call("PATCH", "/api/experimental/config", directory, listOf(), bodyOf(body), emptyMap(), true).close()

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
