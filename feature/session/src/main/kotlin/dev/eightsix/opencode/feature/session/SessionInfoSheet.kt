package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.SessionInfo
import dev.eightsix.opencode.core.ui.OcIcon

/** The one drawer for a session: name (editable), facts, context usage and the timeline. Opens from the app bar title. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionInfoSheet(
    session: SessionInfo?,
    messageCount: Int,
    modelName: String,
    context: ContextState,
    turns: List<Turn>,
    onRename: (String) -> Unit,
    onPick: (Turn) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "title") { TitleEditor(session?.title.orEmpty(), onRename) }
            item(key = "facts") {
                Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Stat(stringResource(R.string.info_messages), messageCount.toString(), Modifier.weight(1f))
                        Stat(
                            stringResource(R.string.info_tokens),
                            compactTokens(session?.tokens?.total?.toLong() ?: 0L),
                            Modifier.weight(1f),
                        )
                        Stat(
                            stringResource(R.string.info_cost),
                            String.format(java.util.Locale.US, "$%.2f", session?.cost ?: 0.0),
                            Modifier.weight(1f),
                        )
                    }
                    Fact(OcIcons.FolderOpen, session?.location?.directory.orEmpty())
                    Fact(OcIcons.SmartToy, listOfNotNull(modelName, session?.agent).joinToString(" · "))
                }
            }
            item(key = "ctx-title") { Heading(stringResource(R.string.ctx_title)) }
            contextItems(context)
            item(key = "tl-title") { Heading(stringResource(R.string.timeline_title)) }
            timelineItems(turns, onPick)
            item(key = "end") { Column(Modifier.padding(bottom = 24.dp)) {} }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Stat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            maxLines = 2,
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
