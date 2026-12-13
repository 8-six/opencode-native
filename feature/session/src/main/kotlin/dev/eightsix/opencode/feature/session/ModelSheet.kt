package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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

private enum class Page { Main, Effort, Agent }

/** Model chooser built for servers with hundreds of models: search, current model first, then models grouped by provider. */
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
    var page by rememberSaveable { mutableStateOf(Page.Main) }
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
            when (page) {
                Page.Main -> {
                    SheetBar(R.string.sheet_model, close = true) { onDismiss() }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        placeholder = { Text(stringResource(R.string.sheet_search)) },
                        leadingIcon = { OcIcon(OcIcons.Search, null) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                    )
                    LazyColumn(Modifier.weight(1f, fill = false)) {
                        if (q.isEmpty()) {
                            if (selected != null && selected.variants.isNotEmpty()) {
                                item(key = "effort") {
                                    val options = listOf<String?>(null) + selected.variants.map { it.id }
                                    if (options.size <= INLINE_MAX) {
                                        HeaderText(stringResource(R.string.sheet_effort))
                                        ConnectedChoices(options.map { effortLabel(it) }, options.indexOf(current?.variant)) {
                                            onModel(selected.ref.copy(variant = options[it]))
                                        }
                                    } else {
                                        Card(1) {
                                            NavRow(stringResource(R.string.sheet_effort), effortLabel(current?.variant)) {
                                                page = Page.Effort
                                            }
                                        }
                                    }
                                }
                            }
                            if (data.agents.size > 1) {
                                item(key = "agent") {
                                    val name = data.agents.firstOrNull { it.id == currentAgent }?.name ?: currentAgent.orEmpty()
                                    if (data.agents.size <= INLINE_MAX) {
                                        HeaderText(stringResource(R.string.sheet_agent))
                                        ConnectedChoices(data.agents.map { it.name }, data.agents.indexOfFirst { it.id == currentAgent }) {
                                            onAgent(data.agents[it].id)
                                        }
                                    } else {
                                        Card(1, Modifier.padding(top = 8.dp)) {
                                            NavRow(stringResource(R.string.sheet_agent), name) { page = Page.Agent }
                                        }
                                    }
                                }
                            }
                        }
                        if (selected != null && selected in matches) {
                            item(key = "cur") {
                                Header(R.string.sheet_current)
                                Card(1) { ChoiceRow(selected.name, null, true) { onModel(selected.ref.copy(variant = current?.variant)) } }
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
                }

                Page.Effort -> {
                    SheetBar(R.string.sheet_effort, close = false) { page = Page.Main }
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        val options = listOf<String?>(null) + selected?.variants?.map { it.id }.orEmpty()
                        Card(options.size) { i ->
                            ChoiceRow(effortLabel(options[i]), null, options[i] == current?.variant) {
                                if (selected != null) onModel(selected.ref.copy(variant = options[i]))
                            }
                        }
                        Text(
                            stringResource(R.string.sheet_effort_hint),
                            Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Page.Agent -> {
                    SheetBar(R.string.sheet_agent, close = false) { page = Page.Main }
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Card(data.agents.size) { i ->
                            val a = data.agents[i]
                            ChoiceRow(a.name, a.description, a.id == currentAgent) { onAgent(a.id) }
                        }
                    }
                }
            }
            Box(Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun Header(title: Int) = HeaderText(stringResource(title))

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
private const val INLINE_MAX = 4

/** Mutually exclusive choices joined like a connected button group; the selected one is fully rounded and filled. */
@Composable
private fun ConnectedChoices(
    labels: List<String>,
    selected: Int,
    onPick: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val outer = 24.dp
            val inner = 8.dp
            val shape =
                if (on) {
                    RoundedCornerShape(24.dp)
                } else {
                    RoundedCornerShape(
                        topStart = if (i == 0) outer else inner,
                        bottomStart = if (i == 0) outer else inner,
                        topEnd = if (i == labels.lastIndex) outer else inner,
                        bottomEnd = if (i == labels.lastIndex) outer else inner,
                    )
                }
            Surface(
                Modifier.weight(1f).heightIn(min = 48.dp).selectable(selected = on, role = Role.RadioButton, onClick = { onPick(i) }),
                shape = shape,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            ) {
                Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                }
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
    Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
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

/** A stack of [count] grouped rows; [row] draws row i. */
@Composable
private fun Card(
    count: Int,
    modifier: Modifier = Modifier,
    row: @Composable (Int) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 0 until count) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = groupedShape(i, count)) { row(i) }
        }
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    supporting: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = color)
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (selected) CompositionLocalProvider(LocalContentColor provides color) { OcIcon(OcIcons.Check, null) }
    }
}

@Composable
private fun NavRow(
    title: String,
    value: String?,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (value != null) Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        OcIcon(OcIcons.ChevronRight, null)
    }
}
