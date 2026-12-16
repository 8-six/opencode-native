package dev.eightsix.opencode.feature.session

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.AgentInfo
import dev.eightsix.opencode.core.model.ModelInfo
import dev.eightsix.opencode.core.model.ModelRef
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcChoice
import dev.eightsix.opencode.core.ui.OcChoiceCards
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcMenu
import dev.eightsix.opencode.core.ui.OcMenuGroup
import dev.eightsix.opencode.core.ui.OcMenuItem
import dev.eightsix.opencode.core.ui.OcModalSheet
import dev.eightsix.opencode.core.ui.OcSearchField
import dev.eightsix.opencode.core.ui.ProviderBadge
import dev.eightsix.opencode.core.ui.choiceCardBackground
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
    val variants: Map<String, String>,
    val onFavorite: (String) -> Unit,
    val onHidden: (String, Boolean) -> Unit,
) {
    fun modelKey(m: ModelInfo) = "$serverId/${m.providerID}/${m.id}"

    fun providerKey(providerID: String) = "$serverId/$providerID/*"

    fun providerHidden(providerID: String) = providerKey(providerID) in hidden

    fun isHidden(m: ModelInfo) = providerHidden(m.providerID) || modelKey(m) in hidden
}

/** Model chooser grouped by provider, with per-model actions. */
@Composable
fun ModelSheet(
    data: ModelSheetData,
    current: ModelRef?,
    onModel: (ModelRef) -> Unit,
    onEffort: (ModelRef, Boolean) -> Unit,
    onDismiss: () -> Unit,
    visibility: ModelVisibility,
    modifier: Modifier = Modifier,
) {
    OcModalSheet(onDismissRequest = onDismiss, modifier = modifier) {
        ModelSheetContent(data, current, onModel, onEffort, onDismiss, visibility)
    }
}

/** Whether a provider section starts expanded: all when there are few providers, else only the current model's one. */
internal fun providerStartsExpanded(
    providerID: String,
    providerCount: Int,
    currentProviderID: String?,
): Boolean = providerCount <= FEW_PROVIDERS || providerID == currentProviderID

/** Body of [ModelSheet]: current model card, favourites, collapsible provider sections and search. */
@Composable
internal fun ModelSheetContent(
    data: ModelSheetData,
    current: ModelRef?,
    onModel: (ModelRef) -> Unit,
    onEffort: (ModelRef, Boolean) -> Unit,
    onDismiss: () -> Unit,
    visibility: ModelVisibility,
    modifier: Modifier = Modifier,
) {
    var showHidden by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    // Providers the user toggled away from their default expansion.
    val toggled =
        rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
            mutableStateListOf<String>()
        }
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
    val favoritesMixProviders = remember(favorites) { favorites.map { it.providerID }.distinct().size > 1 }
    val groups =
        remember(listed, favorites) {
            listed
                .filter { it !in favorites }
                .groupBy { it.providerID }
                .toSortedMap()
                .toList()
        }
    val providerCount =
        remember(data.models) {
            data.models
                .map { it.providerID }
                .distinct()
                .size
        }
    Column(modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp)) {
        SheetBar(R.string.sheet_model, close = true) { onDismiss() }
        LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(bottom = 8.dp)) {
            if (selected != null && selected in matches) {
                item(key = "cur") {
                    ModelRow(
                        selected,
                        visibility,
                        true,
                        current?.variant,
                        onEffort,
                        RowContext.Standalone,
                        onClick = {
                            onModel(selected.ref.copy(variant = current?.variant))
                        },
                        shape = groupedShape(0, 1),
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                }
            }
            if (favorites.isNotEmpty()) {
                item(key = "h-fav") { HeaderText(stringResource(R.string.sheet_favorites)) }
                itemsIndexed(favorites, key = { _, m -> "f-" + m.providerID + "/" + m.id }) { i, model ->
                    ModelRow(
                        model,
                        visibility,
                        false,
                        visibility.variants[visibility.modelKey(model)],
                        onEffort,
                        if (favoritesMixProviders) RowContext.Standalone else RowContext.Badge,
                        onClick = { onModel(model.ref) },
                        shape = groupedShape(i, favorites.size),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            groups.forEach { (provider, models) ->
                val expanded =
                    q.isNotEmpty() ||
                        (providerStartsExpanded(provider, providerCount, current?.providerID) xor (provider in toggled))
                val total = if (expanded) models.size + 1 else 1
                item(key = "h-$provider") {
                    ProviderHeader(
                        provider = provider,
                        count = models.size,
                        expanded = expanded,
                        searching = q.isNotEmpty(),
                        visibility = visibility,
                        onToggle = { if (provider in toggled) toggled.remove(provider) else toggled.add(provider) },
                        shape = groupedShape(0, total),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (expanded) {
                    itemsIndexed(models, key = { _, m -> "m-" + m.providerID + "/" + m.id }) { i, model ->
                        ModelRow(
                            model,
                            visibility,
                            false,
                            visibility.variants[visibility.modelKey(model)],
                            onEffort,
                            RowContext.InSection,
                            onClick = { onModel(model.ref) },
                            shape = groupedShape(i + 1, total),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
            if (hiddenCount > 0) {
                item(key = "hidden-toggle") {
                    OcButton(
                        onClick = { showHidden = !showHidden },
                        Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp).animateItem(),
                    ) {
                        Text(
                            if (showHidden) {
                                stringResource(R.string.sheet_hide_hidden)
                            } else {
                                stringResource(R.string.sheet_show_hidden, hiddenCount)
                            },
                        )
                    }
                }
            }
            if (listed.isEmpty() && (selected == null || selected !in matches)) {
                item(key = "none") {
                    Text(
                        stringResource(R.string.sheet_no_match),
                        Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        OcSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.sheet_search),
            modifier = Modifier.padding(vertical = 12.dp),
        )
    }
}

/** How much provider context a row must show itself. */
private enum class RowContext {
    /** Badge and provider name: the row stands alone (current card, mixed favourites). */
    Standalone,

    /** Badge only: the section has one provider, but no provider header. */
    Badge,

    /** Nothing: the provider header above already says it. */
    InSection,
}

/** Collapsible provider section header: tap toggles; the menu hides or shows the provider. */
@Composable
private fun LazyItemScope.ProviderHeader(
    provider: String,
    count: Int,
    expanded: Boolean,
    searching: Boolean,
    visibility: ModelVisibility,
    onToggle: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val off = visibility.providerHidden(provider)
    val rotation by animateFloatAsState(if (expanded) 0f else -90f, label = "chevron")
    val state = stringResource(if (expanded) R.string.sheet_expanded else R.string.sheet_collapsed)
    var menu by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = shape,
        modifier = modifier.fillMaxWidth().animateItem().alpha(if (off) DIM_ALPHA else 1f),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(enabled = !searching, role = Role.Button, onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    heading()
                    stateDescription = state
                }.padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProviderBadge(provider, size = BADGE)
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    providerName(provider),
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!searching) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                    OcIcon(OcIcons.ExpandMore, null, Modifier.size(20.dp).rotate(rotation))
                }
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) {
                    OcIcon(OcIcons.MoreVert, stringResource(R.string.sheet_provider_more, providerName(provider)))
                }
                OcMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    OcMenuGroup {
                        OcMenuItem(
                            stringResource(if (off) R.string.sheet_show_provider else R.string.sheet_hide_provider),
                            onClick = {
                                menu = false
                                visibility.onHidden(visibility.providerKey(provider), !off)
                            },
                            icon = if (off) OcIcons.Visibility else OcIcons.VisibilityOff,
                        )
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
    selected: Boolean,
    variant: String?,
    onEffort: (ModelRef, Boolean) -> Unit,
    context: RowContext,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val key = visibility.modelKey(model)
    val favorite = key in visibility.favorites
    val hidden = visibility.isHidden(model)
    var menu by remember { mutableStateOf(false) }
    var choosingEffort by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val bg = choiceCardBackground(scheme.secondaryContainer, scheme, selected)
    val contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface
    Box(modifier.animateItem()) {
        Surface(
            color = bg,
            contentColor = contentColor,
            shape = shape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ChoiceRow(
                model,
                selected,
                onClick,
                context = context,
                contentColor = contentColor,
                dim = hidden && !selected,
                favorite = favorite,
                variant = variant,
                trailing = {
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) {
                            OcIcon(OcIcons.MoreVert, stringResource(R.string.sheet_model_more, model.name))
                        }
                        val providerOff = visibility.providerHidden(model.providerID)
                        OcMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            OcMenuGroup {
                                if (model.variants.isNotEmpty()) {
                                    OcMenuItem(
                                        stringResource(R.string.sheet_effort) + ": " + effortLabel(variant),
                                        onClick = {
                                            menu = false
                                            choosingEffort = true
                                        },
                                        icon = OcIcons.Tune,
                                    )
                                }
                                OcMenuItem(
                                    stringResource(if (favorite) R.string.sheet_unfavorite else R.string.sheet_favorite),
                                    onClick = {
                                        menu = false
                                        visibility.onFavorite(key)
                                    },
                                    icon = if (favorite) OcIcons.StarFilled else OcIcons.Star,
                                )
                            }
                            OcMenuGroup {
                                OcMenuItem(
                                    stringResource(if (hidden) R.string.sheet_show_model else R.string.sheet_hide_model),
                                    onClick = {
                                        menu = false
                                        if (providerOff) {
                                            visibility.onHidden(visibility.providerKey(model.providerID), false)
                                        } else {
                                            visibility.onHidden(key, !hidden)
                                        }
                                    },
                                    icon = if (hidden) OcIcons.Visibility else OcIcons.VisibilityOff,
                                )
                                if (!providerOff) {
                                    OcMenuItem(
                                        stringResource(R.string.sheet_hide_provider),
                                        onClick = {
                                            menu = false
                                            visibility.onHidden(visibility.providerKey(model.providerID), true)
                                        },
                                        icon = OcIcons.VisibilityOff,
                                    )
                                }
                            }
                        }
                        OcMenu(expanded = choosingEffort, onDismissRequest = { choosingEffort = false }) {
                            OcMenuGroup {
                                (listOf<String?>(null) + model.variants.map { it.id }).forEach { option ->
                                    OcMenuItem(
                                        text = effortLabel(option),
                                        onClick = {
                                            choosingEffort = false
                                            onEffort(model.ref.copy(variant = option), selected)
                                        },
                                        selected = option == variant,
                                    )
                                }
                            }
                        }
                    }
                },
            )
        }
    }
}

/** Choose a primary agent from a list. */
@Composable
fun AgentSheet(
    agents: List<AgentInfo>,
    current: String?,
    onAgent: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val usable = agents.filter { !it.hidden && !it.isSubagent }.ifEmpty { agents }
    OcModalSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            SheetBar(R.string.sheet_agent, close = true) { onDismiss() }
            val selected = usable.firstOrNull { it.id == current || it.name == current }?.id
            OcChoiceCards(
                usable.map {
                    OcChoice<String?>(
                        it.id,
                        it.name.replaceFirstChar { c -> c.uppercase() },
                        it.description?.takeIf { d -> d.isNotBlank() },
                    )
                },
                selected,
                { id -> id?.let(onAgent) },
                Modifier.verticalScroll(rememberScrollState()),
            )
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
    context: RowContext,
    contentColor: Color,
    dim: Boolean = false,
    favorite: Boolean = false,
    variant: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .alpha(if (dim) DIM_ALPHA else 1f)
            .padding(
                start = if (context == RowContext.InSection) 20.dp else 16.dp,
                end = if (trailing != null) 0.dp else 16.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors =
                    RadioButtonDefaults.colors(
                        selectedColor = contentColor,
                        unselectedColor = contentColor.copy(alpha = 0.6f),
                    ),
            )
        }
        if (context != RowContext.InSection) ProviderBadge(model.providerID, size = BADGE)
        Column(Modifier.weight(1f)) {
            Text(
                model.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else null,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (context == RowContext.Standalone) {
                Text(
                    providerName(model.providerID),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (variant != null && model.variants.isNotEmpty()) {
            val scheme = MaterialTheme.colorScheme
            Surface(
                color = if (selected) scheme.surfaceContainerHighest else scheme.secondaryContainer,
                contentColor = if (selected) scheme.onSurface else scheme.onSecondaryContainer,
                shape = CircleShape,
            ) {
                Text(
                    effortLabel(variant),
                    Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
        }
        if (favorite) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                OcIcon(OcIcons.StarFilled, stringResource(R.string.sheet_favorite_mark), Modifier.size(16.dp))
            }
        }
        trailing?.invoke()
    }
}

private const val DIM_ALPHA = 0.5f
private const val FEW_PROVIDERS = 2
private val BADGE = 24.dp
