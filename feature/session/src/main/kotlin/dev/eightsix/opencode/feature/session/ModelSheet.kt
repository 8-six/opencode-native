package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.AgentInfo
import dev.eightsix.opencode.core.model.ModelInfo
import dev.eightsix.opencode.core.model.ModelRef
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.groupedShape

/** Models, agents and the models list the sheet shows. */
data class ModelSheetData(
    val models: List<ModelInfo>,
    val agents: List<AgentInfo>,
)

/** Model chooser built for servers with hundreds of models: effort and agent chips on top, search, then models grouped by provider. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSheet(
    data: ModelSheetData,
    current: ModelRef?,
    currentAgent: String?,
    onModel: (ModelRef) -> Unit,
    onAgent: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val selected = data.models.firstOrNull { it.id == current?.id && it.providerID == current.providerID }
    val q = query.trim()
    val matches =
        remember(data.models, q) {
            data.models.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.providerID.contains(q, ignoreCase = true) }
        }
    val groups =
        remember(matches, selected) {
            matches
                .filter { it !== selected }
                .groupBy { it.providerID }
                .toSortedMap()
                .toList()
        }
    val showHeaders =
        data.models
            .map { it.providerID }
            .distinct()
            .size > 1
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.heightIn(max = SHEET_MAX_HEIGHT).navigationBarsPadding().padding(horizontal = 16.dp)) {
            SheetBar(R.string.sheet_model, close = true) { onDismiss() }
            if (q.isEmpty()) {
                if (selected != null && selected.variants.isNotEmpty()) {
                    val options = listOf<String?>(null) + selected.variants.map { it.id }
                    ChipRow(R.string.sheet_effort, options.map { effortLabel(it) }, options.indexOf(current?.variant)) {
                        onModel(selected.ref.copy(variant = options[it]))
                    }
                }
                if (data.agents.size > 1) {
                    ChipRow(R.string.sheet_agent, data.agents.map { it.name }, data.agents.indexOfFirst { it.id == currentAgent }) {
                        onAgent(data.agents[it].id)
                    }
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
                placeholder = { Text(stringResource(R.string.sheet_search)) },
                leadingIcon = { OcIcon(OcIcons.Search, null) },
                singleLine = true,
                shape = CircleShape,
            )
            LazyColumn(Modifier.weight(1f, fill = false)) {
                if (selected != null && selected in matches) {
                    item(key = "cur") {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.large) {
                            ChoiceRow(selected.name, selected.providerID.takeIf { showHeaders }, true) {
                                onModel(selected.ref.copy(variant = current?.variant))
                            }
                        }
                    }
                }
                groups.forEach { (provider, models) ->
                    if (showHeaders) item(key = "h-$provider") { HeaderText(provider.replaceFirstChar { it.uppercase() }) }
                    items(models.size, key = { "m-" + models[it].providerID + "/" + models[it].id }) { i ->
                        Surface(
                            Modifier.padding(top = if (i == 0) 0.dp else 2.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = groupedShape(i, models.size),
                        ) { ChoiceRow(models[i].name, null, false) { onModel(models[i].ref) } }
                    }
                }
                if (matches.isEmpty()) {
                    item(key = "none") {
                        Text(
                            stringResource(R.string.sheet_no_match),
                            Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Box(Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun HeaderText(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

private val SHEET_MAX_HEIGHT = 640.dp

/** A label and a scrolling row of single-choice chips. */
@Composable
private fun ChipRow(
    title: Int,
    labels: List<String>,
    selected: Int,
    onPick: (Int) -> Unit,
) {
    Column {
        Text(
            stringResource(title),
            Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            labels.forEachIndexed { i, label ->
                FilterChip(
                    selected = i == selected,
                    onClick = { onPick(i) },
                    label = { Text(label, maxLines = 1) },
                    shape = CircleShape,
                )
            }
        }
    }
}

@Composable
private fun effortLabel(variant: String?): String = variant?.replaceFirstChar { it.uppercase() } ?: stringResource(R.string.sheet_default)

@Composable
private fun SheetBar(
    title: Int,
    close: Boolean,
    onClick: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
        IconButton(onClick = onClick, Modifier.align(Alignment.CenterStart)) {
            OcIcon(
                if (close) OcIcons.Close else OcIcons.ArrowBack,
                stringResource(if (close) R.string.sheet_close else dev.eightsix.opencode.core.ui.R.string.action_back),
            )
        }
        Text(
            stringResource(title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    supporting: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.SemiBold else null)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (selected) OcIcon(OcIcons.Check, null)
    }
}
