package dev.eightsix.opencode.core.data.session

import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.model.AssistantContent
import dev.eightsix.opencode.core.model.AssistantContentSerializer
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.AssistantRetry
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.model.InboxItem
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.MessageTime
import dev.eightsix.opencode.core.model.ModelRef
import dev.eightsix.opencode.core.model.OcJson
import dev.eightsix.opencode.core.model.PermissionRequest
import dev.eightsix.opencode.core.model.ReasoningPart
import dev.eightsix.opencode.core.model.ReasoningTime
import dev.eightsix.opencode.core.model.ServerEvent
import dev.eightsix.opencode.core.model.SessionInfo
import dev.eightsix.opencode.core.model.SessionStatus
import dev.eightsix.opencode.core.model.StructuredError
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.TokenUsage
import dev.eightsix.opencode.core.model.ToolContent
import dev.eightsix.opencode.core.model.ToolContentSerializer
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.model.ToolState
import dev.eightsix.opencode.core.model.ToolTime
import dev.eightsix.opencode.core.model.UnknownPart
import dev.eightsix.opencode.core.model.long
import dev.eightsix.opencode.core.model.obj
import dev.eightsix.opencode.core.model.str
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/** UI-facing state of one open session (06 §3). */
data class TranscriptState(
    val loaded: Boolean = false,
    val session: SessionInfo? = null,
    val messages: List<Message> = emptyList(),
    val inbox: List<InboxItem> = emptyList(),
    val permissions: List<PermissionRequest> = emptyList(),
    val forms: List<FormInfo> = emptyList(),
    val status: SessionStatus = SessionStatus.Idle,
    val olderCursor: String? = null,
    val loadingOlder: Boolean = false,
    val error: AppError? = null,
    val lastSeq: Long = -1,
) {
    val isBusy: Boolean get() = status.isBusy
}

/** What [TranscriptReducer.reduce] asks the caller to do besides updating state. */
enum class Followup { None, RefetchMessages, RefetchSession, SessionDeleted }

data class Reduced(
    val state: TranscriptState,
    val followup: Followup = Followup.None,
)

/**
 * Applies SSE events for one session to a [TranscriptState] (10 §5.2). Deltas and tool states are
 * patched in place; events whose projection is rare or complex (shell, compaction, synthetic,
 * revert, inbox delivery, terminal execution events) request an authoritative refetch instead.
 */
object TranscriptReducer {
    fun reduce(
        state: TranscriptState,
        event: ServerEvent,
    ): Reduced {
        val data = event.data
        val seq = event.seq
        val forThisSession = seq != null && event.aggregateId != null && event.aggregateId == state.session?.id
        if (forThisSession && seq != null && seq <= state.lastSeq) return Reduced(state)
        val seqState = if (forThisSession && seq != null) state.copy(lastSeq = seq) else state
        val s = seqState
        return when (event.type) {
            "session.status" -> {
                val status =
                    data.obj("status")?.let {
                        runCatching { OcJson.decodeFromJsonElement(SessionStatus.serializer(), it) }.getOrNull()
                    }
                Reduced(if (status != null) s.copy(status = status) else s)
            }

            "session.execution.started" -> {
                Reduced(s.copy(status = SessionStatus("busy")))
            }

            "session.execution.succeeded", "session.execution.failed", "session.execution.interrupted" -> {
                Reduced(s.copy(status = SessionStatus.Idle), Followup.RefetchMessages)
            }

            "session.idle" -> {
                Reduced(s.copy(status = SessionStatus.Idle))
            }

            "session.deleted" -> {
                Reduced(s, Followup.SessionDeleted)
            }

            "session.renamed" -> {
                Reduced(s.copy(session = s.session?.copy(title = data.str("title") ?: s.session.title)))
            }

            "session.step.started" -> {
                val id = data.str("assistantMessageID") ?: return Reduced(s)
                Reduced(
                    s.upsertAssistant(id, event.created) {
                        it.copy(
                            agent = data.str("agent") ?: it.agent,
                            model =
                                data.obj("model")?.let { m ->
                                    runCatching { OcJson.decodeFromJsonElement(ModelRef.serializer(), m) }.getOrNull()
                                }
                                    ?: it.model,
                            time = it.time.copy(created = data.long("started") ?: it.time.created),
                        )
                    },
                )
            }

            "session.text.started" -> {
                content(s, event) { parts, ordinal -> parts.put(ordinal, TextPart("")) }
            }

            "session.text.delta" -> {
                content(s, event) { parts, ordinal ->
                    val delta = data.str("delta").orEmpty()
                    val current = parts.getOrNull(ordinal) as? TextPart
                    parts.put(ordinal, TextPart((current?.text.orEmpty()) + delta))
                }
            }

            "session.text.ended" -> {
                content(s, event) { parts, ordinal ->
                    val text = data.str("text")
                    val current = parts.getOrNull(ordinal) as? TextPart
                    parts.put(ordinal, TextPart(text ?: current?.text.orEmpty()))
                }
            }

            "session.reasoning.started" -> {
                content(s, event) { parts, ordinal -> parts.put(ordinal, ReasoningPart("", ReasoningTime(event.created))) }
            }

            "session.reasoning.delta" -> {
                content(s, event) { parts, ordinal ->
                    val current = parts.getOrNull(ordinal) as? ReasoningPart
                    parts
                        .put(
                            ordinal,
                            ReasoningPart(
                                (current?.text.orEmpty()) + data.str("delta").orEmpty(),
                                current?.time ?: ReasoningTime(event.created),
                            ),
                        )
                }
            }

            "session.reasoning.ended" -> {
                content(s, event) { parts, ordinal ->
                    val current = parts.getOrNull(ordinal) as? ReasoningPart
                    parts
                        .put(
                            ordinal,
                            ReasoningPart(
                                data.str("text") ?: current?.text.orEmpty(),
                                ReasoningTime(current?.time?.created ?: event.created, event.created),
                            ),
                        )
                }
            }

            "session.tool.input.started" -> {
                tool(s, event, create = true) { _ ->
                    ToolPart(
                        id = data.str("id").orEmpty(),
                        name = data.str("name").orEmpty(),
                        state = ToolState.Streaming(""),
                        time = ToolTime(event.created),
                    )
                }
            }

            "session.tool.input.delta" -> {
                tool(s, event) { t ->
                    val st = t.state as? ToolState.Streaming
                    t.copy(state = ToolState.Streaming((st?.input.orEmpty()) + data.str("delta").orEmpty()))
                }
            }

            "session.tool.called" -> {
                tool(s, event, create = true) { t ->
                    val input = data.obj("input") ?: JsonObject(emptyMap())
                    (t ?: ToolPart(id = data.str("id").orEmpty(), time = ToolTime(event.created)))
                        .copy(
                            state = ToolState.Running(input),
                            executed = (data["executed"] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull(),
                            time = (t?.time ?: ToolTime(event.created)).copy(ran = event.created),
                        )
                }
            }

            "session.tool.progress" -> {
                tool(s, event) { t ->
                    val running = t.state as? ToolState.Running
                    t
                        .copy(
                            state =
                                ToolState
                                    .Running(running?.input ?: JsonObject(emptyMap()), data.obj("metadata") ?: JsonObject(emptyMap())),
                        )
                }
            }

            "session.tool.success" -> {
                tool(s, event) { t ->
                    t.copy(
                        state = ToolState.Completed(inputOf(t), toolContent(data), data.obj("metadata")),
                        time = t.time.copy(completed = event.created),
                    )
                }
            }

            "session.tool.failed" -> {
                tool(s, event) { t ->
                    val err =
                        data.obj("error")?.let {
                            runCatching { OcJson.decodeFromJsonElement(StructuredError.serializer(), it) }.getOrNull()
                        }
                            ?: StructuredError()
                    t
                        .copy(
                            state = ToolState.Error(inputOf(t), err, toolContent(data), data.obj("metadata")),
                            time = t.time.copy(completed = event.created),
                        )
                }
            }

            "session.step.ended" -> {
                val id = data.str("assistantMessageID") ?: return Reduced(s)
                Reduced(
                    s.upsertAssistant(id, event.created) {
                        it.copy(
                            finish = data.str("finish"),
                            cost = (data["cost"] as? JsonPrimitive)?.doubleOrNull ?: it.cost,
                            tokens =
                                data.obj("tokens")?.let { t ->
                                    runCatching { OcJson.decodeFromJsonElement(TokenUsage.serializer(), t) }.getOrNull()
                                }
                                    ?: it.tokens,
                            time = it.time.copy(completed = event.created),
                        )
                    },
                )
            }

            "session.step.failed" -> {
                val id = data.str("assistantMessageID") ?: return Reduced(s)
                val err =
                    data.obj("error")?.let {
                        runCatching { OcJson.decodeFromJsonElement(StructuredError.serializer(), it) }.getOrNull()
                    }
                Reduced(
                    s.upsertAssistant(id, event.created) {
                        it.copy(error = err, time = it.time.copy(completed = event.created))
                    },
                )
            }

            "session.retry.scheduled" -> {
                val id = data.str("assistantMessageID") ?: return Reduced(s)
                val err =
                    data.obj("error")?.let {
                        runCatching { OcJson.decodeFromJsonElement(StructuredError.serializer(), it) }.getOrNull()
                    } ?: StructuredError()
                Reduced(
                    s.upsertAssistant(id, event.created) {
                        it
                            .copy(
                                retry =
                                    AssistantRetry(
                                        (data["attempt"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0,
                                        data.long("at") ?: 0,
                                        err,
                                    ),
                            )
                    },
                )
            }

            "session.message.content.updated" -> {
                val id = data.str("messageID") ?: return Reduced(s)
                val parts =
                    (data["content"] as? JsonArray)?.let {
                        runCatching { OcJson.decodeFromJsonElement(ListSerializer(AssistantContentSerializer), it) }.getOrNull()
                    }
                if (parts == null) Reduced(s) else Reduced(s.upsertAssistant(id, event.created) { it.copy(content = parts) })
            }

            "session.inbox.enqueued" -> {
                val item = data.obj("item")?.let { runCatching { OcJson.decodeFromJsonElement(InboxItem.serializer(), it) }.getOrNull() }
                val id = data.str("inboxID")
                if (item == null || id == null) {
                    Reduced(s)
                } else {
                    Reduced(s.copy(inbox = s.inbox.filterNot { it.id == id } + item.copy(id = id, sessionID = s.session?.id.orEmpty())))
                }
            }

            "session.inbox.delivered" -> {
                Reduced(s.copy(inbox = s.inbox.filterNot { it.id == data.str("inboxID") }), Followup.RefetchMessages)
            }

            "session.inbox.cancelled" -> {
                Reduced(s.copy(inbox = s.inbox.filterNot { it.id == data.str("inboxID") }))
            }

            "session.inbox.delivery.changed" -> {
                Reduced(
                    s
                        .copy(
                            inbox =
                                s.inbox.map {
                                    if (it.id == data.str("inboxID")) it.copy(delivery = data.str("delivery") ?: it.delivery) else it
                                },
                        ),
                )
            }

            "permission.asked" -> {
                val req =
                    runCatching { OcJson.decodeFromJsonElement(PermissionRequest.serializer(), data) }.getOrNull() ?: return Reduced(s)
                Reduced(s.copy(permissions = s.permissions.filterNot { it.id == req.id } + req))
            }

            "permission.replied" -> {
                Reduced(s.copy(permissions = s.permissions.filterNot { it.id == data.str("requestID") }))
            }

            "form.created" -> {
                val form =
                    data.obj("form")?.let { runCatching { OcJson.decodeFromJsonElement(FormInfo.serializer(), it) }.getOrNull() }
                        ?: return Reduced(s)
                Reduced(s.copy(forms = s.forms.filterNot { it.id == form.id } + form))
            }

            "form.replied", "form.cancelled" -> {
                Reduced(s.copy(forms = s.forms.filterNot { it.id == data.str("id") }))
            }

            "session.synthetic", "session.skill.activated", "session.shell.started", "session.shell.ended",
            "session.compaction.started", "session.compaction.delta", "session.compaction.ended", "session.compaction.failed",
            "session.agent.selected", "session.model.selected", "session.moved",
            -> {
                Reduced(s, Followup.RefetchMessages)
            }

            "session.revert.staged", "session.revert.cleared", "session.revert.committed", "session.permissions",
            "session.metadata.updated", "session.forked", "session.archived", "session.unarchived",
            "session.viewed", "session.usage.updated",
            -> {
                Reduced(s, Followup.RefetchSession)
            }

            else -> {
                Reduced(s)
            }
        }
    }

    // --- helpers ---

    private fun inputOf(tool: ToolPart): JsonObject =
        when (val st = tool.state) {
            is ToolState.Running -> st.input
            is ToolState.Completed -> st.input
            is ToolState.Error -> st.input
            else -> JsonObject(emptyMap())
        }

    private fun toolContent(data: JsonObject): List<ToolContent> =
        (data["content"] as? JsonArray)
            ?.let { runCatching { OcJson.decodeFromJsonElement(ListSerializer(ToolContentSerializer), it) }.getOrNull() }
            .orEmpty()

    private fun TranscriptState.upsertAssistant(
        id: String,
        created: Long,
        transform: (AssistantMessage) -> AssistantMessage,
    ): TranscriptState {
        val index = messages.indexOfFirst { it.id == id }
        val current = (messages.getOrNull(index) as? AssistantMessage) ?: AssistantMessage(id = id, time = MessageTime(created = created))
        val updated = transform(current)
        val list = if (index >= 0) messages.toMutableList().also { it[index] = updated } else messages + updated
        return copy(messages = list)
    }

    private fun content(
        state: TranscriptState,
        event: ServerEvent,
        edit: (MutableList<AssistantContent>, Int) -> Unit,
    ): Reduced {
        val id = event.data.str("assistantMessageID") ?: return Reduced(state)
        val ordinal = (event.data["ordinal"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: return Reduced(state)
        return Reduced(
            state.upsertAssistant(id, event.created) { msg ->
                val parts = msg.content.toMutableList()
                edit(parts, ordinal)
                msg.copy(content = parts)
            },
        )
    }

    private fun MutableList<AssistantContent>.put(
        ordinal: Int,
        part: AssistantContent,
    ) {
        while (size <= ordinal) add(UnknownPart())
        this[ordinal] = part
    }

    private fun tool(
        state: TranscriptState,
        event: ServerEvent,
        create: Boolean = false,
        edit: (ToolPart) -> ToolPart,
    ): Reduced =
        toolOrNull(state, event, create) { edit(it ?: ToolPart(id = event.data.str("id").orEmpty(), time = ToolTime(event.created))) }

    private fun toolOrNull(
        state: TranscriptState,
        event: ServerEvent,
        create: Boolean,
        edit: (ToolPart?) -> ToolPart,
    ): Reduced {
        val msgId = event.data.str("assistantMessageID") ?: return Reduced(state)
        val toolId = event.data.str("id") ?: return Reduced(state)
        return Reduced(
            state.upsertAssistant(msgId, event.created) { msg ->
                val i = msg.content.indexOfFirst { it is ToolPart && it.id == toolId }
                val existing = msg.content.getOrNull(i) as? ToolPart
                if (existing == null && !create) {
                    msg
                } else {
                    val next = edit(existing)
                    val list = msg.content.toMutableList()
                    if (i >= 0) list[i] = next else list.add(next)
                    msg.copy(content = list)
                }
            },
        )
    }
}

/** Merges a freshly fetched page into [TranscriptState.messages]; the server wins by id, order is by creation time. */
fun List<Message>.mergeAuthoritative(fetched: List<Message>): List<Message> {
    val byId = LinkedHashMap<String, Message>()
    forEach { byId[it.id] = it }
    fetched.forEach { byId[it.id] = it }
    return byId.values.sortedBy { it.time.created }
}
