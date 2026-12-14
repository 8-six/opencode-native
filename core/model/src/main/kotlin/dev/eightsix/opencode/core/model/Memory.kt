package dev.eightsix.opencode.core.model

/** opencode-mem plugin data (optional integration). Parsed leniently because the plugin is external. */
data class MemoryItem(
    val id: String,
    val content: String,
    val memoryType: String? = null,
    val tags: List<String> = emptyList(),
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val displayName: String? = null,
    val projectName: String? = null,
    val projectPath: String? = null,
    val isPinned: Boolean = false,
    val similarity: Double? = null,
)

data class MemoryPage(
    val items: List<MemoryItem>,
    val total: Int,
    val page: Int,
    val pageSize: Int,
    val totalPages: Int,
)

data class MemoryTag(
    val tag: String,
    val displayName: String? = null,
    val projectName: String? = null,
    val projectPath: String? = null,
    val userName: String? = null,
)

data class MemorySkill(
    val id: String,
    val name: String,
    val description: String? = null,
    val content: String = "",
    val autoinvoke: Boolean = false,
    val enabled: Boolean = true,
    val containerTag: String? = null,
)
