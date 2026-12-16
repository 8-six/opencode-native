package dev.eightsix.opencode.feature.session

import android.content.ClipData
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.UserMessage
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcModalSheet
import dev.eightsix.opencode.core.ui.OcTopBar
import kotlinx.coroutines.launch
import dev.eightsix.opencode.core.ui.R as UiR

/** What a long-press or the last turn's action row can do. Defaults do nothing, for previews and tests. */
@Immutable
internal class MessageActions(
    val busy: Boolean = false,
    val onRevert: (String) -> Unit = {},
    val onEdit: (UserMessage) -> Unit = {},
    /** Forks the session keeping every message before [String]; null keeps them all. */
    val onFork: (String?) -> Unit = {},
    /** Sends again the prompt that led to the answer with this id. */
    val onRetry: (String) -> Unit = {},
    /** Opens the model picker. */
    val onSwitchModel: () -> Unit = {},
    /** Opens the server's providers (Integrations). */
    val onOpenProviders: () -> Unit = {},
)

internal val LocalMessageActions = androidx.compose.runtime.compositionLocalOf { MessageActions() }

/** The assistant turn's readable text: its text parts, without tools or reasoning. */
internal fun assistantText(message: AssistantMessage): String =
    message.content
        .filterIsInstance<TextPart>()
        .map { it.text.trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n\n")

/** Long-press with a haptic tick, and the same action for accessibility services. No tap ripple, no click role. */
internal fun Modifier.longPressAction(
    label: String,
    onLongPress: () -> Unit,
): Modifier =
    this
        .semantics {
            onLongClick(label) {
                onLongPress()
                true
            }
        }.pointerInput(onLongPress) { detectTapGestures(onLongPress = { onLongPress() }) }

/** Tracks the open sheet for one message and gives a long-press modifier that opens it. */
@Composable
internal fun rememberMessageMenu(): MessageMenuState {
    val haptics = LocalHapticFeedback.current
    return remember(haptics) { MessageMenuState { haptics.performHapticFeedback(HapticFeedbackType.LongPress) } }
}

internal class MessageMenuState(
    private val tick: () -> Unit,
) {
    var open by mutableStateOf(false)
    var selecting by mutableStateOf(false)

    fun show() {
        tick()
        open = true
    }
}

internal data class SheetAction(
    val icon: Int,
    val label: Int,
    val enabled: Boolean = true,
    val run: () -> Unit,
)

@Composable
internal fun MessageActionsSheet(
    preview: String,
    actions: List<SheetAction>,
    onDismiss: () -> Unit,
) {
    OcModalSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 8.dp)) {
            Text(
                remember(preview) { preview.replace(MARKDOWN_MARKS, "") },
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            actions.forEach { action ->
                val color =
                    if (action.enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface
                            .copy(alpha = DISABLED)
                    }
                dev.eightsix.opencode.core.ui.OcRow(
                    stringResource(action.label),
                    Modifier
                        .padding(horizontal = 8.dp)
                        .clip(MaterialTheme.shapes.large)
                        .clickable(enabled = action.enabled) {
                            onDismiss()
                            action.run()
                        },
                    leading = {
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.material3.LocalContentColor provides
                                if (action.enabled) MaterialTheme.colorScheme.onSurfaceVariant else color,
                        ) { OcIcon(action.icon, null) }
                    },
                    titleColor = color,
                )
            }
        }
    }
}

/** Full text in a selectable view, so the transcript keeps long-press for the action sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectTextDialog(
    text: String,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                OcTopBar(
                    title = { Text(stringResource(R.string.message_select_text)) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { OcIcon(OcIcons.ArrowBack, stringResource(UiR.string.action_back)) }
                    },
                )
            },
        ) { padding ->
            SelectionContainer(Modifier.fillMaxSize().padding(padding)) {
                Text(
                    text,
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

/** Copies plain text; Android 13+ shows its own confirmation. */
@Composable
internal fun rememberCopy(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.message_copy)
    return remember(clipboard, scope, label) {
        { text -> scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text))) } }
    }
}

/** Borderless, content-colored icon button for the assistant footer actions (32dp visual, 48dp touch). */
@Composable
internal fun assistantFooterButtonColors(): IconButtonColors =
    IconButtonDefaults.iconButtonColors(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

/** Below the newest finished answer only: copy, retry, fork, then model · duration · cost. */
@Composable
internal fun AssistantFooter(
    message: AssistantMessage,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions = LocalMessageActions.current
    val names = LocalModelNames.current
    val buttonColors = assistantFooterButtonColors()
    val meta =
        buildList {
            message.cost?.takeIf { it > 0 }?.let { add(String.format(java.util.Locale.US, "$%.4f", it).trimEnd('0').trimEnd('.')) }
            message.time.completed?.let { done -> if (done > message.time.created) add(messageDuration(done - message.time.created)) }
            message.model?.let { add(names[it.id] ?: modelLabel(it.id)) }
        }.joinToString(" · ")
    Row(modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onCopy, modifier = Modifier.size(32.dp), colors = buttonColors) {
            OcIcon(OcIcons.ContentCopy, stringResource(R.string.message_copy), Modifier.size(18.dp))
        }
        IconButton(
            onClick = { actions.onRetry(message.id) },
            modifier = Modifier.size(32.dp),
            enabled = !actions.busy,
            colors = buttonColors,
        ) {
            OcIcon(OcIcons.Replay, stringResource(R.string.message_retry), Modifier.size(18.dp))
        }
        IconButton(onClick = { actions.onFork(null) }, modifier = Modifier.size(32.dp), colors = buttonColors) {
            OcIcon(OcIcons.ForkRight, stringResource(R.string.message_fork), Modifier.size(18.dp))
        }
        Text(
            meta,
            Modifier.weight(1f).padding(start = 4.dp, end = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}

internal fun messageDuration(ms: Long): String {
    val s = ms / 1000.0
    return if (s < 60) String.format(java.util.Locale.US, "%.1fs", s) else "%dm %ds".format((s / 60).toInt(), (s % 60).toInt())
}

/** Ids from the staged revert point on; they stay visible, dimmed, until the revert is kept or undone. */
internal fun revertedIds(
    messages: List<dev.eightsix.opencode.core.model.Message>,
    from: String?,
): Set<String> {
    val start = messages.indexOfFirst { it.id == from }
    return if (from == null || start < 0) emptySet() else messages.drop(start).mapTo(HashSet()) { it.id }
}

private val MARKDOWN_MARKS = Regex("`+|\\*\\*|^#{1,6}\\s+|^>\\s?", RegexOption.MULTILINE)

internal const val REVERTED_ALPHA = 0.4f
private const val DISABLED = 0.38f
