package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.model.FileDiff

private val Added = Color(0xFF2E7D32)
private val Removed = Color(0xFFC62828)

/** Files this session changed, each expandable to its unified patch (06 §9). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangesSheet(
    diffs: List<FileDiff>,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.changes_title),
            Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        if (diffs.isEmpty()) Text(stringResource(R.string.changes_empty), Modifier.padding(24.dp))
        LazyColumn {
            items(diffs, key = { it.file }) { d -> DiffRow(d) }
        }
    }
}

@Composable
private fun DiffRow(diff: FileDiff) {
    var open by rememberSaveable(diff.file) { mutableStateOf(false) }
    Column {
        ListItem(
            headlineContent = { Text(diff.file, maxLines = 1) },
            supportingContent = { Text("+" + diff.additions + " −" + diff.deletions + " · " + diff.status) },
            modifier = Modifier.clickable { open = !open },
        )
        if (open) {
            Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                diff.patch.lines().forEach { line ->
                    val color =
                        when {
                            line.startsWith("+") && !line.startsWith("+++") -> Added
                            line.startsWith("-") && !line.startsWith("---") -> Removed
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    Text(
                        line,
                        color = color,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
