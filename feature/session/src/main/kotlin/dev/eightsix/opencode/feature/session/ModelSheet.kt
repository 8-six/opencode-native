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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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

private enum class Page { Main, Effort, More, Agent }

private const val TOP_MODELS = 4

/** Model chooser in the style of the Claude app: models, then Effort and Agent rows, then the rest of the models. */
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
    val selected = data.models.firstOrNull { it.id == current?.id && it.providerID == current.providerID }
    val top = (listOfNotNull(selected) + data.models.filter { it != selected }).take(TOP_MODELS)
    val rest = data.models - top.toSet()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        val showProvider =
            data.models
                .map { it.providerID }
                .distinct()
                .size > 1
        Column(
            Modifier
                .heightIn(max = SHEET_MAX_HEIGHT)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            when (page) {
                Page.Main -> {
                    SheetBar(R.string.sheet_model, close = true) { onDismiss() }
                    Card(top.size) { i ->
                        val m = top[i]
                        ChoiceRow(m.name, m.providerID.takeIf { showProvider }, m === selected) {
                            onModel(m.ref.copy(variant = current?.variant.takeIf { m === selected }))
                        }
                    }
                    if (selected != null && selected.variants.isNotEmpty()) {
                        Spacer()
                        Card(1) {
                            NavRow(stringResource(R.string.sheet_effort), effortLabel(current?.variant)) { page = Page.Effort }
                        }
                    }
                    if (data.agents.size > 1) {
                        Spacer()
                        Card(1) {
                            val name = data.agents.firstOrNull { it.id == currentAgent }?.name ?: currentAgent.orEmpty()
                            NavRow(stringResource(R.string.sheet_agent), name) { page = Page.Agent }
                        }
                    }
                    if (rest.isNotEmpty()) {
                        Spacer()
                        Card(1) { NavRow(stringResource(R.string.sheet_more), null) { page = Page.More } }
                    }
                }

                Page.Effort -> {
                    SheetBar(R.string.sheet_effort, close = false) { page = Page.Main }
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

                Page.More -> {
                    SheetBar(R.string.sheet_more, close = false) { page = Page.Main }
                    Card(rest.size) { i ->
                        val m = rest[i]
                        ChoiceRow(m.name, m.providerID.takeIf { showProvider }, false) { onModel(m.ref) }
                    }
                }

                Page.Agent -> {
                    SheetBar(R.string.sheet_agent, close = false) { page = Page.Main }
                    Card(data.agents.size) { i ->
                        val a = data.agents[i]
                        ChoiceRow(a.name, a.description, a.id == currentAgent) { onAgent(a.id) }
                    }
                }
            }
            Spacer()
        }
    }
}

private val SHEET_MAX_HEIGHT = 640.dp

@Composable
private fun effortLabel(variant: String?): String = variant?.replaceFirstChar { it.uppercase() } ?: stringResource(R.string.sheet_default)

@Composable
private fun Spacer() {
    Box(Modifier.padding(top = 12.dp))
}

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
    row: @Composable (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
