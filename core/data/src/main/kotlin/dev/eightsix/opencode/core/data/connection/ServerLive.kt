package dev.eightsix.opencode.core.data.connection

import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.model.Location
import dev.eightsix.opencode.core.model.ModelRef
import dev.eightsix.opencode.core.model.OcJson
import dev.eightsix.opencode.core.model.PermissionRequest
import dev.eightsix.opencode.core.model.Project
import dev.eightsix.opencode.core.model.ServerEvent
import dev.eightsix.opencode.core.model.SessionInfo
import dev.eightsix.opencode.core.model.SessionStatus
import dev.eightsix.opencode.core.model.SessionTime
import dev.eightsix.opencode.core.model.TokenUsage
import dev.eightsix.opencode.core.model.long
import dev.eightsix.opencode.core.model.obj
import dev.eightsix.opencode.core.model.str
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject

/**
 * Server-wide projection kept live by the SSE stream (10 §5.2): session list, run status,
 * pending permissions and forms, projects. Pure state + reducers; fetching is done by the owner.
 */
class ServerLive {
    private val _sessions = MutableStateFlow<Map<String, SessionInfo>>(emptyMap())
    private val _statuses = MutableStateFlow<Map<String, SessionStatus>>(emptyMap())
    private val _permissions = MutableStateFlow<List<PermissionRequest>>(emptyList())
    private val _forms = MutableStateFlow<List<FormInfo>>(emptyList())
    private val _projects = MutableStateFlow<List<Project>>(emptyList())

    val sessions: StateFlow<Map<String, SessionInfo>> = _sessions.asStateFlow()
    val statuses: StateFlow<Map<String, SessionStatus>> = _statuses.asStateFlow()
    val permissions: StateFlow<List<PermissionRequest>> = _permissions.asStateFlow()
    val forms: StateFlow<List<FormInfo>> = _forms.asStateFlow()
    val projects: StateFlow<List<Project>> = _projects.asStateFlow()

    fun putSessions(items: Collection<SessionInfo>) = _sessions.update { it + items.associateBy(SessionInfo::id) }

    fun removeSession(id: String) = _sessions.update { it - id }

    fun putSession(item: SessionInfo) = putSessions(listOf(item))

    fun setActive(ids: Set<String>) =
        _statuses.update { current ->
            val kept = current.filter { (id, s) -> id in ids || !s.isBusy }
            kept + ids.filter { it !in kept }.associateWith { SessionStatus("busy") }
        }

    fun setPermissions(items: List<PermissionRequest>) {
        _permissions.value = items
    }

    fun setForms(items: List<FormInfo>) {
        _forms.value = items
    }

    fun setProjects(items: List<Project>) {
        _projects.value = items
    }

    /** Session ids that must be refetched because the event doesn't carry enough to patch locally. */
    fun apply(event: ServerEvent): String? {
        val data = event.data
        val sid = event.sessionId
        when (event.type) {
            "session.created" -> {
                val info = createdFrom(event) ?: return null
                putSession(info)
            }

            "session.renamed" -> {
                patch(sid) { it.copy(title = data.str("title") ?: it.title) }
            }

            "session.archived" -> {
                patch(sid) { it.copy(time = it.time.copy(archived = event.created)) }
            }

            "session.unarchived" -> {
                patch(sid) { it.copy(time = it.time.copy(archived = null)) }
            }

            "session.deleted" -> {
                sid?.let { id ->
                    _sessions.update { it - id }
                    _statuses.update { it - id }
                    _permissions.update { list -> list.filterNot { it.sessionID == id } }
                    _forms.update { list -> list.filterNot { it.sessionID == id } }
                }
            }

            "session.usage.updated" -> {
                patch(sid) { s ->
                    s.copy(
                        cost = (data["cost"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull() ?: s.cost,
                        tokens =
                            data.obj("tokens")?.let {
                                runCatching { OcJson.decodeFromJsonElement(TokenUsage.serializer(), it) }.getOrNull()
                            }
                                ?: s.tokens,
                    )
                }
            }

            "session.viewed" -> {
                patch(sid) { it.copy(time = it.time.copy(viewed = data.long("idle") ?: event.created)) }
            }

            "session.status" -> {
                sid?.let { id ->
                    val status =
                        data.obj("status")?.let {
                            runCatching { OcJson.decodeFromJsonElement(SessionStatus.serializer(), it) }.getOrNull()
                        }
                    if (status != null) _statuses.update { it + (id to status) }
                }
            }

            "session.execution.started" -> {
                sid?.let { id ->
                    _statuses.update { it + (id to SessionStatus("busy")) }
                    patch(id) { it.copy(time = it.time.copy(busy = event.created)) }
                }
            }

            "session.execution.succeeded", "session.execution.failed", "session.execution.interrupted" -> {
                sid?.let { id ->
                    val outcome =
                        event.type.substringAfterLast('.').let {
                            if (it == "succeeded") {
                                "succeeded"
                            } else if (it == "failed") {
                                "failed"
                            } else {
                                "interrupted"
                            }
                        }
                    _statuses.update { it + (id to SessionStatus.Idle) }
                    patch(id) { it.copy(outcome = outcome, time = it.time.copy(idle = event.created, updated = event.created)) }
                }
            }

            "session.idle" -> {
                sid?.let { id -> _statuses.update { it + (id to SessionStatus.Idle) } }
            }

            "session.moved", "session.forked", "session.permissions", "session.metadata.updated",
            "session.agent.selected", "session.model.selected",
            "session.revert.staged", "session.revert.cleared", "session.revert.committed",
            -> {
                return sid
            }

            "permission.asked" -> {
                val req = runCatching { OcJson.decodeFromJsonElement(PermissionRequest.serializer(), data) }.getOrNull() ?: return null
                _permissions.update { list -> list.filterNot { it.id == req.id } + req }
            }

            "permission.replied" -> {
                data.str("requestID")?.let { rid -> _permissions.update { list -> list.filterNot { it.id == rid } } }
            }

            "form.created" -> {
                val form =
                    data.obj("form")?.let { runCatching { OcJson.decodeFromJsonElement(FormInfo.serializer(), it) }.getOrNull() }
                        ?: return null
                _forms.update { list -> list.filterNot { it.id == form.id } + form }
            }

            "form.replied", "form.cancelled" -> {
                data.str("id")?.let { fid -> _forms.update { list -> list.filterNot { it.id == fid } } }
            }

            "project.updated" -> {
                Unit
            }
        }
        return null
    }

    private fun patch(
        id: String?,
        transform: (SessionInfo) -> SessionInfo,
    ) {
        if (id == null) return
        _sessions.update { map -> map[id]?.let { map + (id to transform(it)) } ?: map }
    }

    private fun createdFrom(event: ServerEvent): SessionInfo? {
        val d = event.data
        val id = d.str("sessionID") ?: return null
        val dir = d.obj("location")?.str("directory") ?: event.directory ?: ""
        return SessionInfo(
            id = id,
            parentID = d.str("parentID"),
            projectID = d.str("projectID") ?: "",
            agent = d.str("agent"),
            model = d.obj("model")?.let { runCatching { OcJson.decodeFromJsonElement(ModelRef.serializer(), it) }.getOrNull() },
            title = d.str("title"),
            time = SessionTime(created = event.created, updated = event.created),
            location = Location(dir),
            subpath = d.str("subpath"),
        )
    }

    @Suppress("unused")
    private fun unusedJson(o: JsonObject) = o
}
