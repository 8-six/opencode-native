package dev.eightsix.opencode.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
data class MessageTime(
    val created: Long = 0,
    val completed: Long? = null,
    val firstToken: Long? = null,
    val streamed: Long? = null,
)

@Serializable
data class PromptMention(
    val start: Int,
    val end: Int,
    val text: String,
)

@Serializable
data class PromptFileSource(
    val type: String = "inline",
    val uri: String? = null,
)

@Serializable
data class PromptFile(
    val data: String? = null,
    val mime: String = "",
    val source: PromptFileSource? = null,
    val name: String? = null,
    val description: String? = null,
    val mention: PromptMention? = null,
)

@Serializable
data class PromptAgent(
    val name: String,
    val mention: PromptMention? = null,
)

@Serializable
data class PromptSkill(
    val id: String,
    val name: String = id,
    val text: String? = null,
    val mention: PromptMention? = null,
)

/** Union over `Session.Message.Info`. Unknown `type` values decode to [UnknownMessage]. */
@Serializable(with = MessageSerializer::class)
sealed interface Message {
    val id: String
    val time: MessageTime
}

object MessageSerializer : DiscriminatedSerializer<Message>(
    Message::class,
    "type",
    listOf(
        "user",
        "assistant",
        "synthetic",
        "system",
        "skill",
        "shell",
        "compaction",
        "idle",
        "agent-switched",
        "model-switched",
        "location-switched",
    ),
    { tag, _ ->
        when (tag) {
            "user" -> UserMessage.serializer()
            "assistant" -> AssistantMessage.serializer()
            "synthetic" -> SyntheticMessage.serializer()
            "system" -> SystemMessage.serializer()
            "skill" -> SkillMessage.serializer()
            "shell" -> ShellMessage.serializer()
            "compaction" -> CompactionMessage.serializer()
            "idle" -> IdleMessage.serializer()
            "agent-switched" -> AgentSwitchedMessage.serializer()
            "model-switched" -> ModelSwitchedMessage.serializer()
            "location-switched" -> LocationSwitchedMessage.serializer()
            else -> UnknownMessage.serializer()
        }
    },
)

@Serializable
data class UserMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val text: String = "",
    val files: List<PromptFile> = emptyList(),
    val agents: List<PromptAgent> = emptyList(),
    val skills: List<PromptSkill> = emptyList(),
    val metadata: JsonObject? = null,
) : Message

@Serializable
data class AssistantMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val agent: String = "",
    val model: ModelRef? = null,
    val content: List<AssistantContent> = emptyList(),
    val finish: String? = null,
    val cost: Double? = null,
    val tokens: TokenUsage? = null,
    val error: StructuredError? = null,
    val retry: AssistantRetry? = null,
) : Message

@Serializable
data class AssistantRetry(
    val attempt: Int = 0,
    val at: Long = 0,
    val error: StructuredError = StructuredError(),
)

@Serializable
data class SyntheticMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val text: String = "",
    val description: String? = null,
) : Message

@Serializable
data class SystemMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val text: String = "",
    val description: String? = null,
    val metadata: JsonObject? = null,
) : Message

@Serializable
data class SkillMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val name: String = "",
    val text: String = "",
) : Message

@Serializable
data class ShellOutput(
    val output: String = "",
    val cursor: Long = 0,
    val size: Long = 0,
    val truncated: Boolean = false,
)

@Serializable
data class ShellMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val shellID: String = "",
    val command: String = "",
    val status: String = "running",
    val exit: JsonElement? = null,
    val output: ShellOutput? = null,
) : Message

@Serializable
data class CompactionMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val status: String = "running",
    val reason: String = "auto",
    val summary: String = "",
    val tokens: TokenUsage? = null,
    val error: StructuredError? = null,
) : Message

@Serializable
data class IdleMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val outcome: String = "succeeded",
    val error: StructuredError? = null,
) : Message

@Serializable
data class AgentSwitchedMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val agent: String = "",
    val previous: String? = null,
) : Message

@Serializable
data class ModelSwitchedMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val model: ModelRef? = null,
    val previous: ModelRef? = null,
) : Message

@Serializable
data class LocationSwitchedMessage(
    override val id: String,
    override val time: MessageTime = MessageTime(),
    val location: Location? = null,
) : Message

@Serializable
data class UnknownMessage(
    override val id: String = "",
    override val time: MessageTime = MessageTime(),
    val type: String = "",
) : Message

/** Union over assistant content parts (`text`, `reasoning`, `tool`). */
@Serializable(with = AssistantContentSerializer::class)
sealed interface AssistantContent

object AssistantContentSerializer : DiscriminatedSerializer<AssistantContent>(
    AssistantContent::class,
    "type",
    listOf("text", "reasoning", "tool"),
    { tag, _ ->
        when (tag) {
            "text" -> TextPart.serializer()
            "reasoning" -> ReasoningPart.serializer()
            "tool" -> ToolPart.serializer()
            else -> UnknownPart.serializer()
        }
    },
)

@Serializable
data class TextPart(
    val text: String = "",
) : AssistantContent

@Serializable
data class ReasoningPart(
    val text: String = "",
    val time: ReasoningTime? = null,
) : AssistantContent

@Serializable
data class ReasoningTime(
    val created: Long = 0,
    val completed: Long? = null,
)

@Serializable
data class ToolTime(
    val created: Long = 0,
    val ran: Long? = null,
    val completed: Long? = null,
)

@Serializable
data class ToolPart(
    val id: String,
    val name: String = "",
    val executed: Boolean? = null,
    val state: ToolState = ToolState.Unknown(),
    val time: ToolTime = ToolTime(),
) : AssistantContent

@Serializable
data class UnknownPart(
    val type: String = "",
) : AssistantContent

@Serializable(with = ToolStateSerializer::class)
sealed interface ToolState {
    @Serializable
    data class Streaming(
        val input: String = "",
    ) : ToolState

    @Serializable
    data class Running(
        val input: JsonObject = JsonObject(emptyMap()),
        val metadata: JsonObject = JsonObject(emptyMap()),
    ) : ToolState

    @Serializable
    data class Completed(
        val input: JsonObject = JsonObject(emptyMap()),
        val content: List<ToolContent> = emptyList(),
        val metadata: JsonObject? = null,
    ) : ToolState

    @Serializable
    data class Error(
        val input: JsonObject = JsonObject(emptyMap()),
        val error: StructuredError = StructuredError(),
        val content: List<ToolContent> = emptyList(),
        val metadata: JsonObject? = null,
    ) : ToolState

    @Serializable
    data class Unknown(
        val status: String = "",
    ) : ToolState
}

object ToolStateSerializer : DiscriminatedSerializer<ToolState>(
    ToolState::class,
    "status",
    listOf("streaming", "running", "completed", "error"),
    { tag, _ ->
        when (tag) {
            "streaming" -> ToolState.Streaming.serializer()
            "running" -> ToolState.Running.serializer()
            "completed" -> ToolState.Completed.serializer()
            "error" -> ToolState.Error.serializer()
            else -> ToolState.Unknown.serializer()
        }
    },
)

@Serializable(with = ToolContentSerializer::class)
sealed interface ToolContent {
    @Serializable
    data class Text(
        val text: String = "",
    ) : ToolContent

    @Serializable
    data class File(
        val uri: String = "",
        val mime: String = "",
        val name: String? = null,
    ) : ToolContent

    @Serializable
    data class Media(
        val uri: String = "",
        val mime: String = "",
        val name: String? = null,
    ) : ToolContent

    @Serializable
    data class Unknown(
        val type: String = "",
    ) : ToolContent
}

object ToolContentSerializer : DiscriminatedSerializer<ToolContent>(
    ToolContent::class,
    "type",
    listOf("text", "file", "media"),
    { tag, _ ->
        when (tag) {
            "text" -> ToolContent.Text.serializer()
            "file" -> ToolContent.File.serializer()
            "media" -> ToolContent.Media.serializer()
            else -> ToolContent.Unknown.serializer()
        }
    },
)

@Suppress("unused")
private val keepSerializer: KSerializer<Message> = MessageSerializer

// --- Inbox ---

@Serializable
data class InboxPayload(
    val text: String = "",
    val files: List<PromptFile> = emptyList(),
)

@Serializable
data class InboxItem(
    val id: String = "",
    val sessionID: String = "",
    val type: String = "user",
    val delivery: String = "steer",
    val time: MessageTime = MessageTime(),
    val payload: InboxPayload = InboxPayload(),
)
