package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

/** Floating menu for work that runs beside the chat: sub-agents, background commands and the agent's todos. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WorkMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    jobs: List<JobRow>,
    todos: List<TodoRow>,
    onOpen: (WorkKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val agents = jobs.count { it.kind == "subagent" }
    val commands = jobs.count { it.kind != "subagent" }
    val openTodos = todos.count { it.open }
    if (agents + commands + openTodos == 0) return
    FloatingActionButtonMenu(
        expanded = expanded,
        modifier = modifier,
        button = {
            ToggleFloatingActionButton(checked = expanded, onCheckedChange = onExpandedChange) {
                OcIcon(if (expanded) OcIcons.Close else OcIcons.Pending, stringResource(R.string.work_menu))
            }
        },
    ) {
        if (agents > 0) {
            FloatingActionButtonMenuItem(
                onClick = { onOpen(WorkKind.Agents) },
                text = { Text(pluralStringResource(R.plurals.dock_agents, agents, agents)) },
                icon = { OcIcon(OcIcons.AccountTree, null) },
            )
        }
        if (commands > 0) {
            FloatingActionButtonMenuItem(
                onClick = { onOpen(WorkKind.Commands) },
                text = { Text(pluralStringResource(R.plurals.dock_commands, commands, commands)) },
                icon = { OcIcon(OcIcons.Terminal, null) },
            )
        }
        if (openTodos > 0) {
            FloatingActionButtonMenuItem(
                onClick = { onOpen(WorkKind.Todos) },
                text = { Text(pluralStringResource(R.plurals.dock_todos, openTodos, openTodos)) },
                icon = { OcIcon(OcIcons.TaskAlt, null) },
            )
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
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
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
