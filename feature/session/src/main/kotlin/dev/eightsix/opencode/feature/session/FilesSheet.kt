package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.FsEntry
import dev.eightsix.opencode.core.ui.OcIcon

/** Project file browser with a text preview (06 §10). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesSheet(
    state: BrowserState,
    onOpen: (FsEntry) -> Unit,
    onUp: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onUp) { OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back)) }
            Text(
                state.previewName ?: state.path ?: stringResource(R.string.files_root),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
            )
        }
        if (state.preview != null) {
            Text(
                state.preview,
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(16.dp),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                softWrap = false,
            )
        } else {
            LazyColumn {
                items(state.entries, key = { it.path }) { e ->
                    ListItem(
                        headlineContent = { Text(e.name) },
                        leadingContent = { OcIcon(if (e.isDirectory) OcIcons.Folder else OcIcons.Description, null) },
                        modifier = Modifier.clickable { onOpen(e) },
                    )
                }
            }
        }
    }
}
