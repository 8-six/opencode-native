package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
import dev.eightsix.opencode.core.model.SessionInfo
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcStatCard

/** The one drawer for a session: name (editable), facts, context usage and the timeline. Opens from the app bar title. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionInfoSheet(
    session: SessionInfo?,
    messageCount: Int,
    modelName: String,
    effort: String?,
    context: ContextState,
    turns: List<Turn>,
    onRename: (String) -> Unit,
    onPick: (Turn) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var contextOpen by rememberSaveable(session?.id) { mutableStateOf(false) }
    var toolsOpen by rememberSaveable(session?.id) { mutableStateOf(false) }
    var mcpOpen by rememberSaveable(session?.id) { mutableStateOf(false) }
    var timelineOpen by rememberSaveable(session?.id) { mutableStateOf(false) }
    dev.eightsix.opencode.core.ui.OcModalSheet(onDismissRequest = onDismiss, modifier = modifier) {
        LazyColumn(
            Modifier
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = OcDimens.sizes.rowPadH)
                .testTag("session-info-list"),
            verticalArrangement = Arrangement.spacedBy(OcDimens.seam),
        ) {
            item(key = "title") { TitleEditor(session?.title.orEmpty(), onRename) }
            item(key = "facts") {
                Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OcStatCard(stringResource(R.string.info_messages), messageCount.toString(), Modifier.weight(1f))
                        OcStatCard(
                            stringResource(R.string.info_tokens),
                            compactTokens(session?.tokens?.total?.toLong() ?: 0L),
                            Modifier.weight(1f),
                        )
                        OcStatCard(
                            stringResource(R.string.info_cost),
                            String.format(java.util.Locale.US, "$%.2f", session?.cost ?: 0.0),
                            Modifier.weight(1f),
                        )
                    }
                    Fact(OcIcons.SmartToy, listOfNotNull(modelName, effort, session?.agent).joinToString(" · "))
                    Fact(OcIcons.FolderOpen, session?.location?.directory.orEmpty())
                }
            }
            contextSummary(context)
            item(key = "ctx") {
                AccordionSection(
                    title = stringResource(R.string.info_context_setup),
                    expanded = contextOpen,
                    onToggle = { contextOpen = !contextOpen },
                ) { ContextDetail(context) }
            }
            item(key = "tools") {
                AccordionSection(
                    title = stringResource(R.string.info_tools),
                    expanded = toolsOpen,
                    onToggle = { toolsOpen = !toolsOpen },
                ) { SessionTools(context) }
            }
            item(key = "mcp") {
                AccordionSection(
                    title = stringResource(R.string.info_mcp),
                    expanded = mcpOpen,
                    onToggle = { mcpOpen = !mcpOpen },
                ) { LocationMcpServers(context) }
            }
            item(key = "tl") {
                AccordionSection(
                    title = stringResource(R.string.timeline_title),
                    expanded = timelineOpen,
                    onToggle = { timelineOpen = !timelineOpen },
                ) { TimelineContent(turns, onPick) }
            }
            item(key = "end") { Column(Modifier.padding(bottom = 24.dp)) {} }
        }
    }
}

/** A collapsible section rendered as a tonal [OcGroup] card: header row plus the content row when expanded. */
@Composable
private fun AccordionSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val state = stringResource(if (expanded) R.string.info_expanded else R.string.info_collapsed)
    val rows = mutableListOf<@Composable () -> Unit>()
    rows += {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = OcDimens.sizes.rowMin)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics {
                    heading()
                    stateDescription = state
                }.padding(horizontal = OcDimens.sizes.rowPadH),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            OcIcon(if (expanded) OcIcons.ExpandLess else OcIcons.ExpandMore, null)
        }
    }
    if (expanded) rows += content
    dev.eightsix.opencode.core.ui
        .OcGroup(title = null, rows = rows)
}

@Composable
private fun SessionTools(context: ContextState) {
    val usage = context.usage
    val tools = usage?.tools
    Column(
        Modifier.fillMaxWidth().padding(horizontal = OcDimens.sizes.rowPadH, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            context.failed -> {
                Text(stringResource(R.string.info_tools_unavailable))
            }

            usage == null -> {
                Text(stringResource(R.string.info_loading))
            }

            tools == null -> {
                Text(stringResource(R.string.info_tools_unavailable))
            }

            else -> {
                val description =
                    when (usage.toolsSource) {
                        "live" -> R.string.info_tools_live
                        "estimated" -> R.string.info_tools_estimated
                        else -> R.string.info_tools_unknown_source
                    }
                Text(
                    stringResource(description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (tools.isEmpty()) {
                    Text(stringResource(R.string.info_tools_empty))
                } else {
                    tools.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

@Composable
private fun LocationMcpServers(context: ContextState) {
    val servers = context.mcpServers
    Column(
        Modifier.fillMaxWidth().padding(horizontal = OcDimens.sizes.rowPadH, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.info_mcp_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when {
            context.mcpFailed -> {
                Text(stringResource(R.string.info_mcp_unavailable))
            }

            servers == null -> {
                Text(stringResource(R.string.info_loading))
            }

            servers.isEmpty() -> {
                Text(stringResource(R.string.info_mcp_empty))
            }

            else -> {
                servers.sortedBy { it.name.lowercase() }.forEach { server ->
                    Column {
                        Text(server.title?.takeIf { it.isNotBlank() } ?: server.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            server.status.type,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Fact(
    icon: Int,
    text: String,
) {
    if (text.isBlank()) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OcIcon(icon, null, Modifier.size(18.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
    }
}

@Composable
private fun TitleEditor(
    title: String,
    onRename: (String) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable(title) { mutableStateOf(title) }
    if (editing) {
        val save = {
            editing = false
            if (draft.isNotBlank() && draft != title) onRename(draft.trim())
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                draft,
                { draft = it },
                Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
            IconButton(onClick = save) { OcIcon(OcIcons.Check, stringResource(R.string.info_save)) }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title.ifBlank { stringResource(R.string.session_untitled) },
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = { editing = true }) { OcIcon(OcIcons.Edit, stringResource(R.string.session_rename)) }
        }
    }
}
