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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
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
import androidx.compose.ui.draw.alpha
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
import dev.eightsix.opencode.core.ui.OcModalSheet
import dev.eightsix.opencode.core.ui.ProviderBadge
import dev.eightsix.opencode.core.ui.StepSlider
import dev.eightsix.opencode.core.ui.groupedShape
import dev.eightsix.opencode.core.ui.providerName

/** Models, agents and the models list the sheet shows. */
data class ModelSheetData(
    val models: List<ModelInfo>,
    val agents: List<AgentInfo>,
)

/** What the user marked on this server: favourites float to the top, hidden models and providers stay out of the list. */
data class ModelVisibility(
    val serverId: String,
    val favorites: Set<String>,
    val hidden: Set<String>,
    val onFavorite: (String) -> Unit,
    val onHidden: (String, Boolean) -> Unit,
) {
    fun modelKey(m: ModelInfo) = "$serverId/${m.providerID}/${m.id}"

    fun providerKey(providerID: String) = "$serverId/$providerID/*"

    fun providerHidden(providerID: String) = providerKey(providerID) in hidden

    fun isHidden(m: ModelInfo) = providerHidden(m.providerID) || modelKey(m) in hidden
}

/** Model chooser built for servers with hundreds of models: an effort slider, then a raised panel with search and models grouped by provider. */
@Composable
fun ModelSheet(
    data: ModelSheetData,
    current: ModelRef?,
    onModel: (ModelRef) -> Unit,
    onEffort: (ModelRef) -> Unit,
    onDismiss: () -> Unit,
    visibility: ModelVisibility,
    modifier: Modifier = Modifier,
) {
    var showHidden by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val selected = data.models.firstOrNull { it.id == current?.id && it.providerID == current.providerID }
    val q = query.trim()
    val matches =
        remember(data.models, q) {
            data.models.filter {
                q.isEmpty() || it.name.contains(q, ignoreCase = true) || providerName(it.providerID).contains(q, ignoreCase = true)
            }
        }
    val hiddenCount = remember(data.models, visibility.hidden) { data.models.count { visibility.isHidden(it) } }
    val listed =
        remember(matches, selected, showHidden, visibility.hidden) {
            matches.filter { it !== selected && (showHidden || !visibility.isHidden(it)) }
        }
    val favorites = remember(listed, visibility.favorites) { listed.filter { visibility.modelKey(it) in visibility.favorites } }
    val groups =
        remember(listed, favorites) {
            listed
                .filter { it !in favorites }
                .groupBy { it.providerID }
                .toSortedMap()
                .toList()
        }
    OcModalSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp)) {
            SheetBar(R.string.sheet_model, close = true) { onDismiss() }
            if (selected != null && selected.variants.isNotEmpty()) {
                val options = listOf<String?>(null) + selected.variants.map { it.id }
                Text(
                    stringResource(R.string.sheet_effort),
                    Modifier.padding(start = 12.dp, top = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val labels = options.map { effortLabel(it) }
                StepSlider(
                    labels,
                    options.indexOf(current?.variant).coerceAtLeast(0),
                    { onEffort(selected.ref.copy(variant = options[it])) },
                )
            }
            Surface(
                Modifier.weight(1f, fill = false).padding(top = 8.dp, bottom = 12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                        placeholder = { Text(stringResource(R.string.sheet_search)) },
                        leadingIcon = { OcIcon(OcIcons.Search, null) },
                        singleLine = true,
                        shape = CircleShape,
                    )
                    LazyColumn(
                        Modifier.weight(1f, fill = false),
                        contentPadding =
                            androidx.compose.foundation.layout
                                .PaddingValues(bottom = 8.dp),
                    ) {
                        if (selected != null && selected in matches) {
                            item(key = "cur") {
                                Surface(
                                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape,
                                ) { ChoiceRow(selected, true, onClick = { onModel(selected.ref.copy(variant = current?.variant)) }) }
                            }
                        }
                        if (favorites.isNotEmpty()) {
                            item(key = "h-fav") { HeaderText(stringResource(R.string.sheet_favorites)) }
                            items(favorites.size, key = { "f-" + favorites[it].providerID + "/" + favorites[it].id }) { i ->
                                ModelRow(favorites[i], visibility) { onModel(favorites[i].ref) }
                            }
                        }
                        groups.forEach { (provider, models) ->
                            item(key = "h-$provider") {
                                val off = visibility.providerHidden(provider)
                                Row(Modifier.fillMaxWidth().animateItem(), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) { HeaderText(providerName(provider)) }
                                    IconButton(onClick = { visibility.onHidden(visibility.providerKey(provider), !off) }) {
                                        OcIcon(
                                            if (off) OcIcons.VisibilityOff else OcIcons.Visibility,
                                            stringResource(if (off) R.string.sheet_show_provider else R.string.sheet_hide_provider),
                                        )
                                    }
                                }
                            }
                            items(models.size, key = { "m-" + models[it].providerID + "/" + models[it].id }) { i ->
                                ModelRow(models[i], visibility) { onModel(models[i].ref) }
                            }
                        }
                        if (hiddenCount > 0 && q.isEmpty()) {
                            item(key = "hidden-toggle") {
                                androidx.compose.material3.TextButton(
                                    onClick = { showHidden = !showHidden },
                                    Modifier.padding(horizontal = 8.dp),
                                ) {
                                    Text(
                                        if (showHidden) {
                                            stringResource(R.string.sheet_hide_hidden)
                                        } else {
                                            stringResource(
                                                R.string.sheet_show_hidden,
                                                hiddenCount,
                                            )
                                        },
                                    )
                                }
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
            }
        }
    }
}

/** A model row with a menu to favourite or hide it; hidden rows stay visible, dimmed, only while "show hidden" is on. */
@Composable
private fun LazyItemScope.ModelRow(
    model: ModelInfo,
    visibility: ModelVisibility,
    onClick: () -> Unit,
) {
    val key = visibility.modelKey(model)
    val favorite = key in visibility.favorites
    val hidden = visibility.isHidden(model)
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.animateItem()) {
        ChoiceRow(
            model,
            false,
            onClick,
            dim = hidden,
            favorite = favorite,
            trailing = {
                Box {
                    IconButton(onClick = { menu = true }) { OcIcon(OcIcons.MoreVert, stringResource(R.string.sheet_more)) }
                    androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(if (favorite) R.string.sheet_unfavorite else R.string.sheet_favorite)) },
                            leadingIcon = { OcIcon(if (favorite) OcIcons.StarFilled else OcIcons.Star, null) },
                            onClick = {
                                menu = false
                                visibility.onFavorite(key)
                            },
                        )
                        val providerOff = visibility.providerHidden(model.providerID)
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(if (hidden) R.string.sheet_show_model else R.string.sheet_hide_model)) },
                            leadingIcon = { OcIcon(if (hidden) OcIcons.Visibility else OcIcons.VisibilityOff, null) },
                            onClick = {
                                menu = false
                                if (providerOff) {
                                    visibility.onHidden(visibility.providerKey(model.providerID), false)
                                } else {
                                    visibility
                                        .onHidden(key, !hidden)
                                }
                            },
                        )
                        if (!providerOff) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.sheet_hide_provider)) },
                                leadingIcon = { OcIcon(OcIcons.VisibilityOff, null) },
                                onClick = {
                                    menu = false
                                    visibility.onHidden(visibility.providerKey(model.providerID), true)
                                },
                            )
                        }
                    }
                }
            },
        )
    }
}

/** Agent chooser: its own drawer, same slider style as the effort. */
@Composable
fun AgentSheet(
    agents: List<AgentInfo>,
    current: String?,
    onAgent: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val usable = agents.filter { !it.hidden && !it.isSubagent }.ifEmpty { agents }
    val index = usable.indexOfFirst { it.id == current || it.name == current }.coerceAtLeast(0)
    OcModalSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            SheetBar(R.string.sheet_agent, close = true) { onDismiss() }
            StepSlider(usable.map { it.name.replaceFirstChar { c -> c.uppercase() } }, index, { onAgent(usable[it].id) })
            usable.getOrNull(index)?.description?.let {
                Text(
                    it,
                    Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
    model: ModelInfo,
    selected: Boolean,
    onClick: () -> Unit,
    dim: Boolean = false,
    favorite: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .alpha(if (dim) DIM_ALPHA else 1f)
            .padding(
                start = 16.dp,
                end = if (trailing != null) 4.dp else 16.dp,
                top = if (selected) 8.dp else 2.dp,
                bottom = if (selected) 8.dp else 2.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProviderBadge(model.providerID, size = if (selected) 24.dp else 28.dp)
        Text(
            model.name,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (favorite) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.primary,
            ) { OcIcon(OcIcons.StarFilled, null, Modifier.size(16.dp)) }
        }
        if (selected) OcIcon(OcIcons.Check, null, Modifier.size(20.dp))
        trailing?.invoke()
    }
}

private const val DIM_ALPHA = 0.5f
