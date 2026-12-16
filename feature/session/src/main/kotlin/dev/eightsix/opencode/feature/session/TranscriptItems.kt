package dev.eightsix.opencode.feature.session

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.AgentSwitchedMessage
import dev.eightsix.opencode.core.model.AssistantContent
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.CompactionMessage
import dev.eightsix.opencode.core.model.IdleMessage
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.ReasoningPart
import dev.eightsix.opencode.core.model.ShellMessage
import dev.eightsix.opencode.core.model.ShellOutput
import dev.eightsix.opencode.core.model.SkillMessage
import dev.eightsix.opencode.core.model.SyntheticMessage
import dev.eightsix.opencode.core.model.SystemMessage
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.ThinkingMode
import dev.eightsix.opencode.core.model.ToolContent
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.model.ToolState
import dev.eightsix.opencode.core.model.UserMessage
import dev.eightsix.opencode.core.ui.OcCodeBlock
import dev.eightsix.opencode.core.ui.OcCollapsible
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcMarkdown
import dev.eightsix.opencode.core.ui.groupedShape
import dev.eightsix.opencode.core.ui.ocCodeStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Reads a shell output page from [cursor]; null when no fetcher is provided. */
val LocalShellOutputFetcher = androidx.compose.runtime.compositionLocalOf<(suspend (String, Long) -> ShellOutput?)?> { null }

@Composable
internal fun MessageItem(
    message: Message,
    modifier: Modifier = Modifier,
    nextId: String? = null,
    latest: Boolean = false,
) {
    when (message) {
        is UserMessage -> {
            UserBubble(message, modifier)
        }

        is AssistantMessage -> {
            AssistantBlock(message, modifier, nextId, latest)
        }

        is SyntheticMessage -> {
            Note(message.description ?: message.text, modifier)
        }

        is SystemMessage -> {
            if ((message.metadata?.get("notice") as? JsonPrimitive)?.contentOrNull == "instructions") {
                InstructionsNote(message, modifier)
            } else {
                Note(message.description ?: message.text, modifier)
            }
        }

        is SkillMessage -> {
            Note(message.name, modifier)
        }

        is ShellMessage -> {
            ShellRow(message, modifier)
        }

        is CompactionMessage -> {
            CompactionDivider(message, modifier)
        }

        is AgentSwitchedMessage -> {
            Note(stringResource(R.string.session_agent_switched, message.agent), modifier)
        }

        is IdleMessage -> {
            val error = message.error
            when {
                message.outcome == "interrupted" -> {
                    SessionInterruptedDivider(modifier)
                }

                message.outcome == "failed" && error != null && isInterrupted(error) -> {
                    SessionInterruptedDivider(modifier)
                }

                message.outcome == "failed" -> {
                    SessionErrorCard(error, stringResource(R.string.session_idle_failed), message.id, modifier)
                }

                else -> {
                    Unit
                }
            }
        }

        else -> {
            Unit
        }
    }
}

@Composable
private fun ShellRow(
    message: ShellMessage,
    modifier: Modifier = Modifier,
) {
    var output by remember(message.id) { mutableStateOf(message.output ?: ShellOutput()) }
    val fetcher = LocalShellOutputFetcher.current
    val currentFetcher by rememberUpdatedState(fetcher)
    LaunchedEffect(message.id, message.status, message.shellID) {
        if (message.status == "running" && message.shellID.isNotBlank() && currentFetcher != null) {
            val fetch = currentFetcher ?: return@LaunchedEffect
            followShellOutput(
                shellId = message.shellID,
                initial = output,
                pollMs = SHELL_POLL_MS,
                fetch = { id, cursor -> fetch(id, cursor) },
                onUpdate = { output = it },
            )
        }
    }
    val exitCode = (message.exit as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
    val statusLabel =
        when {
            message.status == "running" -> stringResource(R.string.session_tool_running)
            exitCode != null -> stringResource(R.string.shell_exit, exitCode)
            message.status == "failed" -> stringResource(R.string.session_tool_failed)
            else -> stringResource(R.string.session_tool_done)
        }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "$ " + message.command + if (message.status == "running") " …" else "",
                Modifier.weight(1f),
                style = ocCodeStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                color =
                    if (message.status == "running") {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else if (exitCode != null && exitCode != 0) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    statusLabel,
                    Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        val shown = output.output.trimEnd()
        if (shown.isNotEmpty()) {
            OcCodeBlock(shown, maxHeight = 220.dp, collapseAfter = SHELL_COLLAPSED_LINES, wrapToggle = true)
        }
        if (output.truncated) {
            Text(
                stringResource(R.string.shell_output_truncated),
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val SHELL_POLL_MS = 800L
private const val SHELL_COLLAPSED_LINES = 12

@Composable
private fun UserBubble(
    message: UserMessage,
    modifier: Modifier = Modifier,
) {
    val menu = rememberMessageMenu()
    val actions = LocalMessageActions.current
    val copy = rememberCopy()
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.large.copy(bottomEnd = CornerSize(4.dp)),
            modifier = Modifier.longPressAction(stringResource(R.string.message_actions), menu::show),
        ) {
            Text(message.text, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (menu.open) {
        MessageActionsSheet(
            preview = message.text,
            actions =
                listOf(
                    SheetAction(OcIcons.ContentCopy, R.string.message_copy) { copy(message.text) },
                    SheetAction(OcIcons.TextSelect, R.string.message_select_text) { menu.selecting = true },
                    SheetAction(OcIcons.Edit, R.string.message_edit, enabled = !actions.busy) { actions.onEdit(message) },
                    SheetAction(OcIcons.ForkRight, R.string.message_fork_here) { actions.onFork(message.id) },
                    SheetAction(OcIcons.Undo, R.string.message_revert, enabled = !actions.busy) { actions.onRevert(message.id) },
                ),
            onDismiss = { menu.open = false },
        )
    }
    if (menu.selecting) SelectTextDialog(message.text) { menu.selecting = false }
}

@Composable
private fun Note(
    text: String,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
    error: Boolean = false,
) {
    Text(
        text,
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        fontFamily =
            if (mono) {
                dev.eightsix.opencode.core.ui
                    .ocMonoFamily()
            } else {
                null
            },
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun AssistantBlock(
    message: AssistantMessage,
    modifier: Modifier = Modifier,
    nextId: String? = null,
    latest: Boolean = false,
) {
    val menu = rememberMessageMenu()
    val actions = LocalMessageActions.current
    val copy = rememberCopy()
    val text = remember(message) { assistantText(message) }
    if (menu.open) {
        MessageActionsSheet(
            preview = text.ifEmpty { toolSummaryText(message) },
            actions =
                buildList {
                    if (text.isNotEmpty()) {
                        add(SheetAction(OcIcons.ContentCopy, R.string.message_copy) { copy(text) })
                        add(SheetAction(OcIcons.TextSelect, R.string.message_select_text) { menu.selecting = true })
                    }
                    if (latest) {
                        add(
                            SheetAction(OcIcons.Replay, R.string.message_retry, enabled = !actions.busy) { actions.onRetry(message.id) },
                        )
                    }
                    add(SheetAction(OcIcons.ForkRight, R.string.message_fork_here) { actions.onFork(nextId) })
                },
            onDismiss = { menu.open = false },
        )
    }
    if (menu.selecting) SelectTextDialog(text) { menu.selecting = false }
    Column(
        modifier.fillMaxWidth().longPressAction(stringResource(R.string.message_actions), menu::show),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val display = LocalToolDisplay.current
        val visible =
            message.content.filter {
                when (it) {
                    is TextPart -> it.text.isNotBlank()
                    is ReasoningPart -> it.text.isNotBlank()
                    is ToolPart -> true
                    else -> false
                }
            }
        val interrupted = hasInterruptedAssistant(message)
        var index = 0
        while (index < visible.size) {
            val part = visible[index]
            when {
                part is TextPart -> {
                    OcMarkdown(part.text)
                    index++
                }

                else -> {
                    // Consecutive tool calls and reasoning form one scannable activity run.
                    val run = visible.drop(index).takeWhile { it is ToolPart || it is ReasoningPart }
                    ToolRun(run, message.id + ":" + index)
                    index += run.size
                }
            }
        }
        message.error?.let { error ->
            if (!isInterrupted(error)) SessionErrorCard(error, stringResource(R.string.session_error_title), message.id)
        }
        if (interrupted) SessionInterruptedDivider()
        if (latest && message.time.completed != null && !actions.busy) AssistantFooter(message, onCopy = { copy(text) })
    }
}

/** Sheet preview for a turn that only ran tools. */
private fun toolSummaryText(message: AssistantMessage): String = toolSummary(message.content.filterIsInstance<ToolPart>())

internal fun hasInterruptedAssistant(message: AssistantMessage): Boolean =
    message.error?.let(::isInterrupted) == true ||
        message.content.any { it is ToolPart && isInterrupted(it.state) }

/**
 * Drops redundant idle markers: "session interrupted" when the assistant turn just before it already shows the divider,
 * and a failed run whose error the assistant turn just before it already shows.
 */
internal fun withoutDuplicateInterruptedMarkers(messages: List<Message>): List<Message> {
    var previous: AssistantMessage? = null
    return messages.mapNotNull { message ->
        val last = previous
        previous = message as? AssistantMessage
        val duplicate =
            message is IdleMessage &&
                last != null &&
                when (message.outcome) {
                    "interrupted" -> {
                        hasInterruptedAssistant(last)
                    }

                    "failed" -> {
                        message.error != null && message.error?.type == last.error?.type &&
                            message.error?.message == last.error?.message
                    }

                    else -> {
                        false
                    }
                }
        if (duplicate) null else message
    }
}

/** "Thinking" while streaming, "Thought for 12s" when done. */
@Composable
private fun thoughtLabel(part: ReasoningPart): String {
    val done = part.time?.completed
    val created = part.time?.created ?: done
    return if (done == null || created == null) {
        stringResource(R.string.session_thinking)
    } else {
        stringResource(R.string.session_thought_for, messageDuration((done - created).coerceAtLeast(0)))
    }
}

/**
 * Reasoning as a dim header row in a quote block (left bar), like a Markdown ">". Open by default (Settings); inside a
 * slim activity card it is padded to line up with the tool rows.
 */
@Composable
private fun Thinking(
    part: ReasoningPart,
    open: Boolean,
    key: String,
    inCard: Boolean = false,
) {
    var shown by rememberSaveable(key) { mutableStateOf(open) }
    val stateText = stringResource(if (shown) R.string.session_tool_expanded else R.string.session_tool_collapsed)
    val actionLabel = stringResource(if (shown) R.string.session_collapse else R.string.session_expand)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DIM)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = actionLabel) { shown = !shown }
                .semantics(mergeDescendants = true) { stateDescription = stateText }
                .padding(horizontal = if (inCard) 16.dp else 0.dp, vertical = if (inCard) 8.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides dim) {
                OcIcon(OcIcons.Psychology, null, Modifier.size(18.dp))
            }
            Text(
                thoughtLabel(part),
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            OcIcon(if (shown) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(18.dp))
        }
        OcCollapsible(shown) {
            QuoteBlock(
                part.text,
                dim,
                if (inCard) Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp) else Modifier,
            )
        }
    }
}

private const val DIM = 0.7f

@Composable
private fun QuoteBlock(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
        // Reasoning is Markdown too: backticks become code spans instead of raw characters (some fonts draw them as accents).
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides color) {
            dev.eightsix.opencode.core.ui.OcMarkdown(
                text.trim(),
                Modifier.padding(start = 12.dp),
                body = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** A reasoning row inside a tool run (only when Settings groups thinking with the tools). */
@Composable
private fun ThinkingRow(
    part: ReasoningPart,
    key: String,
) {
    var shown by rememberSaveable(key) { mutableStateOf(false) }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DIM)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.clickable(role = Role.Button) { shown = !shown }.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(thoughtLabel(part), style = MaterialTheme.typography.bodyMedium, color = dim)
            Text(
                part.text
                    .trim()
                    .lineSequence()
                    .firstOrNull()
                    .orEmpty(),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (shown) QuoteBlock(part.text, dim, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
    }
}

/** "Compacted 172.9k → 2.8k" between two rules; tap to read the summary. */
@Composable
private fun CompactionDivider(
    message: CompactionMessage,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable(message.id) { mutableStateOf(false) }
    val usage = message.tokens
    val label =
        when {
            message.status == "running" -> {
                stringResource(R.string.session_compacting)
            }

            usage != null -> {
                val before = usage.input + usage.cache.read + usage.cache.write
                stringResource(R.string.session_compacted) + " · " + compact(before) + " → " + compact(usage.output)
            }

            else -> {
                stringResource(R.string.session_compacted)
            }
        }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HorizontalDivider(Modifier.weight(1f))
            Surface(
                onClick = { open = !open },
                enabled = message.summary.isNotBlank(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape,
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OcIcon(OcIcons.Compress, null, Modifier.size(16.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(Modifier.weight(1f))
        }
        OcCollapsible(open) {
            OcMarkdown(message.summary.trim(), Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        message.error?.let { SessionErrorCard(it, stringResource(R.string.session_error_title), message.id, Modifier.padding(top = 8.dp)) }
    }
}

private fun compact(n: Double): String = if (n >= 1000) String.format(java.util.Locale.US, "%.1fk", n / 1000) else n.toLong().toString()

/**
 * "Instructions updated" as a quiet divider like the model switch: icon, what changed, a chevron. Tap to read the new text.
 * A date-only update reads "Date is now …".
 */
@Composable
private fun InstructionsNote(
    message: SystemMessage,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable(message.id) { mutableStateOf(false) }
    val sources =
        (message.metadata?.get("instructionSources") as? kotlinx.serialization.json.JsonArray)
            .orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    val text = message.text.trim()
    val date = sources == listOf("core/date")
    val label =
        if (date) {
            stringResource(R.string.session_date_changed, text.substringAfter(": ").ifBlank { text })
        } else {
            (listOf(stringResource(R.string.session_instructions_updated)) + sources).joinToString(" · ")
        }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clickable(enabled = !date && text.isNotEmpty(), role = androidx.compose.ui.semantics.Role.Button) { open = !open },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HorizontalDivider(Modifier.weight(1f).widthIn(min = 16.dp))
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                OcIcon(if (date) OcIcons.Schedule else OcIcons.Description, null, Modifier.size(16.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!date && text.isNotEmpty()) {
                    OcIcon(if (open) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(16.dp))
                }
            }
            HorizontalDivider(Modifier.weight(1f).widthIn(min = 16.dp))
        }
        OcCollapsible(open) {
            val scroll = rememberScrollState()
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .containedScroll(scroll)
                        .verticalScroll(scroll)
                        .padding(12.dp),
                ) {
                    OcMarkdown(text)
                }
            }
        }
    }
}

/**
 * A run of consecutive tool calls and reasoning. Slim mode (default): one scannable container card for mixed or
 * repeated activity, folded behind a summary line when grouping is on; detailed mode: one card per call and a thought
 * row per reasoning part.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolRun(
    rawRun: List<AssistantContent>,
    key: String,
) {
    val display = LocalToolDisplay.current
    var open by rememberSaveable(key) { mutableStateOf(false) }
    val all = remember(rawRun) { rawRun.flatMap { if (it is ToolPart) splitExecute(it) else listOf(it) } }
    val run = remember(all) { all.filterNot { it is ToolPart && isInterrupted(it.state) } }
    if (run.isEmpty()) return
    val onlyThought = run.size == 1 && run.single() is ReasoningPart && display.thinking != ThinkingMode.Grouped
    if (onlyThought) {
        Thinking(
            run.single() as ReasoningPart,
            open = display.thinking == ThinkingMode.Expanded,
            key = key + ":0",
        )
        return
    }
    val tools = run.filterIsInstance<ToolPart>()
    val folded = display.group && tools.size >= 2
    val rows: @Composable () -> Unit = {
        run.forEachIndexed { i, item ->
            when (item) {
                is ToolPart -> {
                    ToolCard(item, shape = groupedShape(i, run.size))
                }

                is ReasoningPart -> {
                    if (display.thinking == ThinkingMode.Grouped) {
                        ThinkingRow(item, key + ":" + i)
                    } else {
                        Thinking(
                            item,
                            open = display.thinking == ThinkingMode.Expanded,
                            key = key + ":" + i,
                            inCard = display.slim,
                        )
                    }
                }

                else -> {
                    Unit
                }
            }
        }
    }
    val summary = remember(tools) { toolSummary(tools) }
    Column {
        if (folded) {
            val stateText = stringResource(if (open) R.string.session_tool_expanded else R.string.session_tool_collapsed)
            val actionLabel = stringResource(if (open) R.string.session_collapse else R.string.session_expand)
            val live = tools.any { it.state is ToolState.Streaming || it.state is ToolState.Running }
            val failed = tools.any { it.state is ToolState.Error }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = actionLabel) {
                        open = !open
                    }.semantics(mergeDescendants = true) { stateDescription = stateText }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                if (live) {
                    DotMatrixSpinner(Modifier.size(16.dp))
                } else {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides tint) {
                        OcIcon(OcIcons.Build, null, Modifier.size(16.dp))
                    }
                }
                Text(
                    summary.ifEmpty { pluralStringResource(R.plurals.tools_used, run.size, run.size) },
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val turn by androidx.compose.animation.core
                    .animateFloatAsState(if (open) 180f else 0f, label = "chevron")
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides tint) {
                    OcIcon(OcIcons.ExpandMore, null, Modifier.size(18.dp).rotate(turn))
                }
            }
        }
        val body: @Composable () -> Unit = {
            if (!display.slim) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { rows() }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().testTag("activity-run"),
                ) {
                    Column(Modifier.padding(vertical = 4.dp)) { rows() }
                }
            }
        }
        if (folded) {
            OcCollapsible(open) { body() }
        } else {
            body()
        }
    }
}
