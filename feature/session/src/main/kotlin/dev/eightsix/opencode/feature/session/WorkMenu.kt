package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.groupedShape
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

enum class WorkKind { Agents, Commands, Todos }

data class TodoRow(
    val text: String,
    val status: String,
) {
    val open: Boolean get() = status != "completed" && status != "cancelled"
}

/** The agent's latest todo list, read from its last todowrite call. */
internal fun todosOf(messages: List<Message>): List<TodoRow> {
    val tool =
        messages
            .asReversed()
            .filterIsInstance<AssistantMessage>()
            .firstNotNullOfOrNull { m ->
                m.content.filterIsInstance<ToolPart>().lastOrNull { it.name.equals("todowrite", ignoreCase = true) }
            }
            ?: return emptyList()
    val list = inputOf(tool.state)["todos"] as? JsonArray ?: return emptyList()
    return list.mapNotNull { item ->
        val o = item as? JsonObject ?: return@mapNotNull null
        TodoRow(
            (o["content"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null,
            (o["status"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
        )
    }
}

/** Chips above the composer for work that runs beside the chat: sub-agents, background commands and the agent's todos. */
@Composable
fun WorkChips(
    jobs: List<JobRow>,
    todos: List<TodoRow>,
    onOpen: (WorkKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val agents = jobs.count { it.kind == "subagent" }
    val commands = jobs.count { it.kind != "subagent" }
    val openTodos = todos.count { it.open }
    if (agents + commands + openTodos == 0) return
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (agents >
            0
        ) {
            WorkChip(OcIcons.AccountTree, pluralStringResource(R.plurals.dock_agents, agents, agents)) { onOpen(WorkKind.Agents) }
        }
        if (commands >
            0
        ) {
            WorkChip(OcIcons.Terminal, pluralStringResource(R.plurals.dock_commands, commands, commands)) { onOpen(WorkKind.Commands) }
        }
        if (openTodos >
            0
        ) {
            WorkChip(OcIcons.TaskAlt, pluralStringResource(R.plurals.dock_todos, openTodos, openTodos)) { onOpen(WorkKind.Todos) }
        }
    }
}

@Composable
private fun WorkChip(
    icon: Int,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OcIcon(icon, null, Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkSheet(
    kind: WorkKind,
    jobs: List<JobRow>,
    todos: List<TodoRow>,
    onCancel: (JobRow) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    dev.eightsix.opencode.core.ui.OcModalSheet(onDismissRequest = onDismiss, modifier = modifier) {
        val shown =
            when (kind) {
                WorkKind.Agents -> jobs.filter { it.kind == "subagent" }
                WorkKind.Commands -> jobs.filter { it.kind != "subagent" }
                WorkKind.Todos -> emptyList()
            }
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp)) {
            Text(
                stringResource(
                    when (kind) {
                        WorkKind.Agents -> R.string.work_agents
                        WorkKind.Commands -> R.string.work_commands
                        WorkKind.Todos -> R.string.work_todos
                    },
                ),
                Modifier.padding(bottom = 12.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (kind == WorkKind.Todos) {
                    items(todos.size) { i ->
                        val t = todos[i]
                        Surface(
                            Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = groupedShape(i, todos.size),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OcIcon(if (t.open) OcIcons.Pending else OcIcons.TaskAlt, null, Modifier.size(20.dp))
                                Text(t.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                } else {
                    items(shown.size, key = { shown[it].id }) { i ->
                        val job = shown[i]
                        Surface(
                            Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = groupedShape(i, shown.size),
                        ) {
                            Row(
                                Modifier.padding(start = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OcIcon(if (kind == WorkKind.Agents) OcIcons.AccountTree else OcIcons.Terminal, null, Modifier.size(20.dp))
                                Text(
                                    job.title.ifBlank { job.kind },
                                    Modifier.weight(1f).padding(vertical = 12.dp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                IconButton(onClick = { onCancel(job) }) {
                                    OcIcon(OcIcons.Close, stringResource(R.string.job_cancel_named, job.title.ifBlank { job.kind }))
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.padding(bottom = 16.dp)) }
            }
        }
    }
}
