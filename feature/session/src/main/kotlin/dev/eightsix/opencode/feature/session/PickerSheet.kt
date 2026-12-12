package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Agent or model chooser (06 §7). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerSheet(
    picker: Picker,
    onChoose: (PickerItem) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(if (picker.isModels) R.string.picker_models else R.string.picker_agents),
            Modifier.padding16(),
        )
        LazyColumn {
            items(picker.items, key = { it.id }) { item ->
                ListItem(
                    headlineContent = { Text(item.title) },
                    supportingContent = item.subtitle?.let { s -> { Text(s, maxLines = 2) } },
                    modifier = Modifier.clickable { onChoose(item) },
                )
            }
        }
    }
}

private fun Modifier.padding16(): Modifier = this.then(Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
