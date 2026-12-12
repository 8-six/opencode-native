package dev.eightsix.opencode.core.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.JsonObject

@Serializable
data class SessionTime(
    val created: Long = 0,
    val updated: Long = 0,
    val busy: Long? = null,
    val idle: Long? = null,
    val viewed: Long? = null,
    val archived: Long? = null,
)

@Serializable
data class SessionRevert(
    val messageID: String,
    val partID: String? = null,
    val snapshot: String? = null,
    val files: List<FileDiff> = emptyList(),
)

@Serializable
data class SessionInfo(
    val id: String,
    val parentID: String? = null,
    val fork: JsonObject? = null,
    val projectID: String = "",
    val agent: String? = null,
    val model: ModelRef? = null,
    val cost: Double = 0.0,
    val tokens: TokenUsage = TokenUsage(),
    val outcome: String? = null,
    val time: SessionTime = SessionTime(),
    val title: String? = null,
    val subpath: String? = null,
    val metadata: JsonObject? = null,
    val permissions: List<PermissionRule>? = null,
    val revert: SessionRevert? = null,
    val location: Location = Location(""),
) {
    val isArchived: Boolean get() = time.archived != null

    /** Unread = the agent went idle after the user last viewed the session. */
    val isUnread: Boolean get() = (time.idle ?: 0L) > (time.viewed ?: 0L)
}

/** `session.status` / `SessionStatus`. */
@Serializable
data class SessionStatus(
    val type: String = "idle",
    val attempt: Int? = null,
    val message: String? = null,
    val next: Long? = null,
    val action: RetryAction? = null,
) {
    val isBusy: Boolean get() = type == "busy" || type == "retry"

    companion object {
        val Idle = SessionStatus("idle")
    }
}

@Serializable
data class RetryAction(
    val reason: String = "",
    val provider: String = "",
    val title: String = "",
    val message: String = "",
    val label: String = "",
    val link: String? = null,
)

@Serializable
data class FileDiff(
    val file: String,
    val patch: String = "",
    val additions: Int = 0,
    val deletions: Int = 0,
    val status: String = "modified",
    val more: Boolean? = null,
)

@Serializable
data class Project(
    val id: String,
    val canonical: String = "",
    val vcs: String? = null,
    val name: String? = null,
    val icon: ProjectIcon? = null,
    val commands: ProjectCommands? = null,
    val time: ProjectTime = ProjectTime(),
    val sandboxes: List<String> = emptyList(),
) {
    val displayName: String get() = name?.takeIf { it.isNotBlank() } ?: canonical.trimEnd('/').substringAfterLast('/').ifBlank { canonical }
}

@Serializable
data class ProjectIcon(
    val url: String? = null,
    val override: String? = null,
    val color: String? = null,
)

@Serializable
data class ProjectCommands(
    val start: String? = null,
)

@Serializable
data class ProjectTime(
    val created: Long = 0,
    val updated: Long = 0,
    val active: Long = 0,
    val archived: Long? = null,
)

@Serializable
data class AgentInfo(
    val id: String,
    val name: String = id,
    val model: ModelRef? = null,
    val description: String? = null,
    val mode: String = "primary",
    val hidden: Boolean = false,
    val color: String? = null,
    val steps: Int? = null,
    val permissions: List<PermissionRule> = emptyList(),
    val system: String? = null,
) {
    val isPrimary: Boolean get() = mode == "primary" || mode == "all"
    val isSubagent: Boolean get() = mode == "subagent" || mode == "all"
}

@Serializable
data class ModelCost(
    val input: Double = 0.0,
    val output: Double = 0.0,
    val cache: CacheUsage = CacheUsage(),
)

@Serializable
data class ModelCapabilities(
    val tools: Boolean = false,
    val input: List<String> = emptyList(),
    val output: List<String> = emptyList(),
)

@Serializable
data class ModelVariant(
    val id: String,
)

@Serializable
data class ModelLimit(
    val context: Long = 0,
    val input: Long? = null,
    val output: Long = 0,
)

@Serializable
data class ModelInfo(
    val id: String,
    val modelID: String = id,
    val providerID: String,
    val type: String? = null,
    val name: String = modelID,
    val capabilities: ModelCapabilities = ModelCapabilities(),
    val variants: List<ModelVariant> = emptyList(),
    val cost: List<ModelCost> = emptyList(),
    val status: String = "active",
    val enabled: Boolean = true,
    val limit: ModelLimit = ModelLimit(),
) {
    val ref: ModelRef get() = ModelRef(id = id, providerID = providerID)
    val supportsImages: Boolean get() = "image" in capabilities.input
}

@Serializable
data class PermissionSource(
    val type: String = "tool",
    val messageID: String? = null,
    val id: String? = null,
)

@Serializable
data class PermissionRequest(
    val id: String,
    val sessionID: String,
    val action: String,
    val resources: List<String> = emptyList(),
    val save: List<String>? = null,
    val metadata: JsonObject? = null,
    val source: PermissionSource? = null,
    val message: String? = null,
)

@Serializable
data class CommandInfo(
    val name: String,
    val description: String? = null,
)

@Serializable
data class SkillInfo(
    val id: String,
    val name: String = id,
    val description: String? = null,
    val autoinvoke: Boolean? = null,
    val path: String = "",
    val content: String = "",
)

@Serializable
data class VcsBranch(
    val current: String? = null,
    val default: String? = null,
)

@Serializable
data class VcsInfo(
    val provider: String? = null,
    val branch: VcsBranch = VcsBranch(),
)

@Serializable
data class VcsFileStatus(
    val file: String,
    val additions: Int = 0,
    val deletions: Int = 0,
    val status: String = "modified",
)

@Serializable
data class VcsBase(
    val name: String,
    val ref: String,
    val source: String = "default",
)

@Serializable
data class FsEntry(
    val path: String,
    val type: String = "file",
) {
    val isDirectory: Boolean get() = type == "directory"
    val name: String get() = path.trimEnd('/').substringAfterLast('/')
}

@Serializable
data class WorktreeInfo(
    val directory: String,
)

@Serializable
data class LocationInfo(
    val directory: String,
    val project: LocationProject? = null,
)

@Serializable
data class LocationProject(
    val id: String,
    val directory: String = "",
    val canonical: String = "",
)

@Serializable
data class ShellInfo(
    val id: String,
    val status: String = "running",
    val command: String = "",
    val cwd: String = "",
    val exit: Double? = null,
    val time: ShellTime = ShellTime(),
)

@Serializable
data class ShellTime(
    val started: Long = 0,
    val completed: Long? = null,
)

@Serializable
data class PtyInfo(
    val id: String,
    val title: String = "",
    val command: String = "",
    val cwd: String = "",
    val status: String = "running",
    val exitCode: Int? = null,
)

@Serializable
data class McpServer(
    val name: String,
    val title: String? = null,
    val integrationID: String? = null,
    val status: McpStatus = McpStatus(),
)

@Serializable
@OptIn(ExperimentalSerializationApi::class)
data class McpStatus(
    @SerialName("status")
    @JsonNames("type")
    val type: String = "pending",
    val error: String? = null,
    val tools: Int? = null,
)

@Serializable
data class SessionGenerateResponse(
    val data: GeneratedText,
)

@Serializable
data class GeneratedText(
    val text: String = "",
    val cost: Double = 0.0,
)

@Serializable
data class SessionInterruptResponse(
    val interrupted: Boolean = false,
)

/** Raw JSON catch-all for the long tail of endpoints that don't have a typed model yet. */
typealias AnyJson = JsonElement

@Serializable
data class ProviderInfo(
    val id: String,
    val name: String = id,
    val integrationID: String? = null,
    val activation: String = "auto",
)

@Serializable
data class IntegrationInfo(
    val id: String,
    val name: String = id,
    val methods: List<IntegrationMethod> = emptyList(),
    val connections: List<JsonElement> = emptyList(),
)

/** A way to connect an integration: `key`, `oauth`, `command`, `external` or `env` (read-only). */
@Serializable
data class IntegrationMethod(
    val type: String,
    val id: String? = null,
    val label: String? = null,
    val names: List<String> = emptyList(),
)

@Serializable
data class PluginInfo(
    val id: String,
    val state: JsonElement? = null,
)

@Serializable
data class SavedPermission(
    val id: String,
    val projectID: String? = null,
    val action: String = "",
    val resource: String = "",
)
