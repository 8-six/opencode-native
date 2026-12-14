@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package dev.eightsix.opencode.feature.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.MemoryItem
import dev.eightsix.opencode.core.model.MemorySkill
import dev.eightsix.opencode.core.model.MemoryTag
import dev.eightsix.opencode.core.ui.OcErrorCard
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.RefreshButton
import dev.eightsix.opencode.core.ui.groupedShape
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import dev.eightsix.opencode.core.ui.R as UiR

@Composable
fun MemoryScreen(
    serverId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MemoryViewModel = hiltViewModel<MemoryViewModel, MemoryViewModel.Factory>(creationCallback = { it.create(serverId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MemoryContent(
        state = state,
        onBack = onBack,
        onTab = viewModel::selectTab,
        onRefresh = viewModel::refresh,
        onQuery = viewModel::setQuery,
        onSearch = viewModel::submitSearch,
        onTag = viewModel::selectTag,
        onLoadMore = viewModel::loadMore,
        onAddMemory = viewModel::addMemory,
        onUpdateMemory = viewModel::updateMemory,
        onDeleteMemory = viewModel::deleteMemory,
        onPin = viewModel::setPinned,
        onSaveSkill = viewModel::saveSkill,
        onDeleteSkill = viewModel::deleteSkill,
        onSaveConnection = viewModel::saveConnection,
        onForgetSecret = viewModel::forgetSecret,
        modifier = modifier,
    )
}

@Composable
internal fun MemoryContent(
    state: MemoryState,
    onBack: () -> Unit,
    onTab: (MemoryTab) -> Unit,
    onRefresh: () -> Unit,
    onQuery: (String) -> Unit,
    onSearch: () -> Unit,
    onTag: (String?) -> Unit,
    onLoadMore: () -> Unit,
    onAddMemory: (String, String, String?, List<String>, String?) -> Unit,
    onUpdateMemory: (String, String, String?, List<String>) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onPin: (MemoryItem, Boolean) -> Unit,
    onSaveSkill: (MemorySkill?, String, String, String?, String, Boolean, Boolean, String?) -> Unit,
    onDeleteSkill: (String) -> Unit,
    onSaveConnection: (String, String, String?) -> Unit,
    onForgetSecret: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingMemory by remember { mutableStateOf<MemoryItem?>(null) }
    var addingMemory by remember { mutableStateOf(false) }
    var editingSkill by remember { mutableStateOf<MemorySkill?>(null) }
    var addingSkill by remember { mutableStateOf(false) }
    var deletingMemory by remember { mutableStateOf<MemoryItem?>(null) }
    var deletingSkill by remember { mutableStateOf<MemorySkill?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.memory_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { OcIcon(OcIcons.ArrowBack, stringResource(UiR.string.action_back)) }
                },
                actions = {
                    RefreshButton(
                        onClick = onRefresh,
                        description = stringResource(R.string.memory_refresh),
                        loading = state.loading,
                    )
                },
            )
        },
        floatingActionButton = {
            when (state.tab) {
                MemoryTab.Memories -> {
                    if (state.connected) {
                        ExtendedFloatingActionButton(
                            onClick = { addingMemory = true },
                            icon = { OcIcon(OcIcons.Add, null) },
                            text = { Text(stringResource(R.string.memory_add)) },
                        )
                    }
                }

                MemoryTab.Skills -> {
                    if (state.connected) {
                        ExtendedFloatingActionButton(
                            onClick = { addingSkill = true },
                            icon = { OcIcon(OcIcons.Add, null) },
                            text = { Text(stringResource(R.string.memory_skill_add)) },
                        )
                    }
                }

                else -> {
                    Unit
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SecondaryTabRow(selectedTabIndex = state.tab.ordinal) {
                MemoryTab.entries.forEach { tab ->
                    Tab(
                        selected = state.tab == tab,
                        onClick = { onTab(tab) },
                        text = {
                            Text(
                                stringResource(tab.label()),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        },
                    )
                }
            }
            if (state.loading && state.connected) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                    state.error?.takeIf { state.connected && !state.loading }?.let { message ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        ) {
                            OcErrorCard(message)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (!state.connected && state.tab != MemoryTab.Settings) {
                            Disconnected(state, onOpenSettings = { onTab(MemoryTab.Settings) })
                        } else {
                            when (state.tab) {
                                MemoryTab.Memories -> {
                                    MemoriesTab(
                                        state = state,
                                        onQuery = onQuery,
                                        onSearch = onSearch,
                                        onTag = onTag,
                                        onClearFilters = {
                                            onQuery("")
                                            onTag(null)
                                        },
                                        onLoadMore = onLoadMore,
                                        onAdd = { addingMemory = true },
                                        onEdit = { editingMemory = it },
                                        onPin = onPin,
                                        onDelete = { deletingMemory = it },
                                    )
                                }

                                MemoryTab.Profile -> {
                                    ProfileTab(state)
                                }

                                MemoryTab.Skills -> {
                                    SkillsTab(
                                        state = state,
                                        onAdd = { addingSkill = true },
                                        onEdit = { editingSkill = it },
                                        onDelete = { deletingSkill = it },
                                    )
                                }

                                MemoryTab.Stats -> {
                                    StatsTab(state)
                                }

                                MemoryTab.Settings -> {
                                    SetupTab(
                                        state = state,
                                        onSave = onSaveConnection,
                                        onForget = onForgetSecret,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val tags = state.tags
    if (addingMemory || editingMemory != null) {
        val editing = editingMemory
        MemoryDialog(
            editing = editing,
            tags = tags,
            defaultTag = state.selectedTag,
            onSave = { content, tag, type, memoryTags, displayName ->
                if (editing != null) {
                    onUpdateMemory(editing.id, content, type, memoryTags)
                } else {
                    onAddMemory(content, tag, type, memoryTags, displayName)
                }
                addingMemory = false
                editingMemory = null
            },
            onDismiss = {
                addingMemory = false
                editingMemory = null
            },
        )
    }
    if (addingSkill || editingSkill != null) {
        val editing = editingSkill
        SkillDialog(
            editing = editing,
            defaultTag = state.selectedTag,
            onSave = { id, name, description, content, autoinvoke, enabled, tag ->
                onSaveSkill(editing, id, name, description, content, autoinvoke, enabled, tag)
                addingSkill = false
                editingSkill = null
            },
            onDismiss = {
                addingSkill = false
                editingSkill = null
            },
        )
    }
    deletingMemory?.let { item ->
        ConfirmDeleteDialog(
            message = stringResource(R.string.memory_delete_confirm),
            onConfirm = {
                onDeleteMemory(item.id)
                deletingMemory = null
            },
            onDismiss = { deletingMemory = null },
        )
    }
    deletingSkill?.let { skill ->
        ConfirmDeleteDialog(
            message = stringResource(R.string.memory_skill_delete_confirm, skill.name),
            onConfirm = {
                onDeleteSkill(skill.id)
                deletingSkill = null
            },
            onDismiss = { deletingSkill = null },
        )
    }
}

private fun MemoryTab.label(): Int =
    when (this) {
        MemoryTab.Memories -> R.string.memory_tab_memories
        MemoryTab.Profile -> R.string.memory_tab_profile
        MemoryTab.Skills -> R.string.memory_tab_skills
        MemoryTab.Stats -> R.string.memory_tab_stats
        MemoryTab.Settings -> R.string.memory_tab_setup
    }

@Composable
private fun ConfirmDeleteDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { TintedIcon(OcIcons.Delete, null, Modifier.size(24.dp), MaterialTheme.colorScheme.error) },
        title = { Text(stringResource(R.string.memory_delete)) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.memory_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.memory_cancel)) }
        },
    )
}

@Composable
private fun MemoryEmptyState(
    icon: Int,
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            color = containerColor,
            contentColor = contentColor,
            shape = MaterialShapes.Cookie9Sided.toShape(),
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) { OcIcon(icon, null, Modifier.size(40.dp)) }
        }
        Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        supporting?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.size(4.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun MemoryLoading(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.memory_loading)
    Box(
        modifier.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        LoadingIndicator()
    }
}

@Composable
private fun Disconnected(
    state: MemoryState,
    onOpenSettings: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (state.loading) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MemoryLoading(Modifier.padding(16.dp))
                Text(
                    stringResource(R.string.memory_connecting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            MemoryEmptyState(
                icon = OcIcons.CloudOff,
                title = stringResource(R.string.memory_unreachable),
                supporting = state.error,
                actionLabel = stringResource(R.string.memory_tab_setup),
                onAction = onOpenSettings,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun MemoriesTab(
    state: MemoryState,
    onQuery: (String) -> Unit,
    onSearch: () -> Unit,
    onTag: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onLoadMore: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (MemoryItem) -> Unit,
    onPin: (MemoryItem, Boolean) -> Unit,
    onDelete: (MemoryItem) -> Unit,
) {
    val expanded = remember { mutableStateOf(setOf<String>()) }
    Column(Modifier.fillMaxSize()) {
        TextField(
            value = state.query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            placeholder = { Text(stringResource(R.string.memory_search_hint)) },
            leadingIcon = { OcIcon(OcIcons.Search, null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.query.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onQuery("")
                                onSearch()
                            },
                        ) { OcIcon(OcIcons.Close, stringResource(R.string.memory_search_clear)) }
                    }
                    IconButton(onClick = onSearch) {
                        OcIcon(OcIcons.ManageSearch, stringResource(R.string.memory_search))
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
        )
        if (state.tags.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "all") {
                    TagChip(
                        label = stringResource(R.string.memory_all_tags),
                        selected = state.selectedTag == null,
                        onClick = { onTag(null) },
                    )
                }
                items(state.tags, key = { it.tag }) { tag ->
                    TagChip(
                        label = tag.displayName ?: tag.projectName ?: tag.userName ?: tag.tag,
                        selected = state.selectedTag == tag.tag,
                        onClick = { onTag(tag.tag) },
                    )
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                state.loading && state.memories.isEmpty() -> {
                    item(key = "loading") {
                        MemoryLoading(Modifier.fillMaxWidth().padding(32.dp))
                    }
                }

                state.memories.isEmpty() -> {
                    item(key = "empty") {
                        val filtered = state.query.isNotBlank() || state.selectedTag != null
                        if (filtered) {
                            MemoryEmptyState(
                                icon = OcIcons.Search,
                                title = stringResource(R.string.memory_no_match),
                                actionLabel = stringResource(R.string.memory_clear_filters),
                                onAction = onClearFilters,
                            )
                        } else {
                            MemoryEmptyState(
                                icon = OcIcons.Memory,
                                title = stringResource(R.string.memory_empty),
                                actionLabel = stringResource(R.string.memory_add),
                                onAction = onAdd,
                            )
                        }
                    }
                }

                else -> {
                    item(key = "count") {
                        Text(
                            stringResource(R.string.memory_count, state.total),
                            Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(state.memories, key = { it.id }) { item ->
                        val isExpanded = item.id in expanded.value
                        MemoryCard(
                            item = item,
                            expanded = isExpanded,
                            onToggleExpand = {
                                expanded.value =
                                    if (isExpanded) expanded.value - item.id else expanded.value + item.id
                            },
                            onEdit = { onEdit(item) },
                            onPin = { onPin(item, !item.isPinned) },
                            onDelete = { onDelete(item) },
                        )
                    }
                    if (state.page < state.totalPages) {
                        item(key = "more") {
                            Box(Modifier.fillMaxWidth().padding(top = 2.dp), contentAlignment = Alignment.Center) {
                                OutlinedButton(onClick = onLoadMore, enabled = !state.busy) {
                                    if (state.busy) {
                                        LoadingIndicator(Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text(stringResource(R.string.memory_load_more))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = if (selected) ({ OcIcon(OcIcons.Check, null, Modifier.size(18.dp)) }) else null,
    )
}

@Composable
private fun Pill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
) {
    Surface(modifier, color = containerColor, contentColor = contentColor, shape = MaterialTheme.shapes.small) {
        Text(
            text,
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = if (monospace) FontFamily.Monospace else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TintedIcon(
    id: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Icon(painterResource(id), contentDescription, modifier, tint = tint)
}

@Composable
private fun MemoryCard(
    item: MemoryItem,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val title =
        item.displayName?.takeIf { it.isNotBlank() }
            ?: item.memoryType?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.memory_tab_memories)
    val typeBadge = item.memoryType?.takeIf { it.isNotBlank() && !item.displayName.isNullOrBlank() }
    val date = item.createdAt?.take(10)?.takeIf { it.isNotBlank() }
    val similarity = item.similarity?.let { "${(it * 100).toInt()}%" }
    val expandLabel = stringResource(if (expanded) R.string.memory_collapse else R.string.memory_expand)
    val projectName = item.projectName?.takeIf { it.isNotBlank() }
    val projectPath = item.projectPath?.takeIf { it.isNotBlank() && it != item.projectName }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(top = 2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (item.isPinned) {
                            TintedIcon(
                                OcIcons.StarFilled,
                                stringResource(R.string.memory_pinned),
                                Modifier.size(16.dp),
                                MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            title,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (typeBadge != null) {
                            Pill(
                                text = typeBadge,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.widthIn(max = 120.dp),
                            )
                        }
                    }
                    if (date != null || similarity != null) {
                        Row(
                            Modifier.padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            date?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            similarity?.let {
                                Pill(
                                    text = it,
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        OcIcon(OcIcons.MoreVert, stringResource(R.string.memory_actions))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.memory_edit)) },
                            leadingIcon = { OcIcon(OcIcons.Edit, null) },
                            onClick = {
                                menu = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (item.isPinned) R.string.memory_unpin else R.string.memory_pin)) },
                            leadingIcon = { OcIcon(if (item.isPinned) OcIcons.Star else OcIcons.StarFilled, null) },
                            onClick = {
                                menu = false
                                onPin()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.memory_delete), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { TintedIcon(OcIcons.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menu = false
                                onDelete()
                            },
                        )
                    }
                }
            }
            Text(
                item.content,
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, end = 12.dp)
                    .animateContentSize()
                    .clickable(role = Role.Button, onClickLabel = expandLabel, onClick = onToggleExpand),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (projectName != null || projectPath != null) {
                Row(
                    Modifier.padding(top = 10.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TintedIcon(OcIcons.Folder, null, Modifier.size(14.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        projectName?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        projectPath?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                            )
                        }
                    }
                }
            }
            if (item.tags.isNotEmpty()) {
                FlowRow(
                    Modifier.padding(top = 10.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item.tags.forEach { tag ->
                        Pill(
                            text = "#$tag",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTab(state: MemoryState) {
    val profile = state.profile
    val profileData = profile?.get("profileData") as? JsonObject
    val exists = profile != null && (profile["exists"] as? JsonPrimitive)?.booleanOrNull != false
    if (profile == null || !exists || profileData == null) {
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MemoryLoading(Modifier.padding(24.dp))
            }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MemoryEmptyState(OcIcons.Person, stringResource(R.string.memory_profile_empty))
            }
        }
    } else {
        ProfileContent(profile, profileData)
    }
}

@Composable
private fun ProfileContent(
    profile: JsonObject,
    profileData: JsonObject,
) {
    val userName =
        (profile["displayName"] as? JsonPrimitive)?.contentOrNull
            ?: (profile["userName"] as? JsonPrimitive)?.contentOrNull
    val version = (profile["version"] as? JsonPrimitive)?.intOrNull
    val analyzed = (profile["totalPromptsAnalyzed"] as? JsonPrimitive)?.intOrNull
    val sections =
        remember(profileData) {
            listOf(
                R.string.memory_preferences to profileEntries(profileData["preferences"] as? JsonArray),
                R.string.memory_patterns to profileEntries(profileData["patterns"] as? JsonArray),
                R.string.memory_workflows to profileEntries(profileData["workflows"] as? JsonArray),
            ).filter { it.second.isNotEmpty() }
        }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "head") {
            val facts =
                buildList {
                    version?.let { add(stringResource(R.string.memory_profile_version, it)) }
                    analyzed?.let { add(stringResource(R.string.memory_profile_analyzed, it)) }
                }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.AccountCircle, null, Modifier.size(28.dp)) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            userName ?: stringResource(R.string.memory_tab_profile),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (facts.isNotEmpty()) {
                            Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        items(sections.size, key = { "section-${sections[it].first}" }) { index ->
            ProfileSectionBlock(sections[index].first, sections[index].second)
        }
    }
}

private data class ProfileEntry(
    val text: String,
    val confidence: String?,
    val frequency: String?,
)

private fun profileEntries(items: JsonArray?): List<ProfileEntry> {
    if (items.isNullOrEmpty()) return emptyList()
    return items.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val text =
            (obj["description"] as? JsonPrimitive)?.contentOrNull
                ?: (obj["name"] as? JsonPrimitive)?.contentOrNull
                ?: obj.values.firstOrNull { it is JsonPrimitive }?.let { (it as JsonPrimitive).contentOrNull }
        if (text == null) {
            null
        } else {
            ProfileEntry(
                text = text,
                confidence = (obj["confidence"] as? JsonPrimitive)?.contentOrNull,
                frequency = (obj["frequency"] as? JsonPrimitive)?.contentOrNull,
            )
        }
    }
}

@Composable
private fun ProfileSectionBlock(
    titleRes: Int,
    entries: List<ProfileEntry>,
    modifier: Modifier = Modifier,
) {
    val confidenceLabel = stringResource(R.string.memory_profile_confidence)
    val frequencyLabel = stringResource(R.string.memory_profile_frequency)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(titleRes))
        entries.forEachIndexed { index, entry ->
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = if (index == 0) 0.dp else 2.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = groupedShape(index, entries.size),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(entry.text, style = MaterialTheme.typography.bodyMedium)
                    val extra =
                        buildList {
                            entry.confidence?.let { add("$confidenceLabel $it") }
                            entry.frequency?.let { add("$frequencyLabel $it") }
                        }
                    if (extra.isNotEmpty()) {
                        Text(
                            extra.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillsTab(
    state: MemoryState,
    onAdd: () -> Unit,
    onEdit: (MemorySkill) -> Unit,
    onDelete: (MemorySkill) -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.loading && state.skills.isEmpty()) {
            item(key = "loading") {
                MemoryLoading(Modifier.fillMaxWidth().padding(32.dp))
            }
        } else if (state.skills.isEmpty()) {
            item(key = "empty") {
                MemoryEmptyState(
                    icon = OcIcons.AutoAwesome,
                    title = stringResource(R.string.memory_skills_empty),
                    actionLabel = stringResource(R.string.memory_skill_add),
                    onAction = onAdd,
                )
            }
        }
        items(state.skills, key = { it.id }) { skill ->
            SkillCard(
                skill = skill,
                onEdit = { onEdit(skill) },
                onDelete = { onDelete(skill) },
            )
        }
    }
}

@Composable
private fun SkillCard(
    skill: MemorySkill,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val expandLabel = stringResource(if (expanded) R.string.memory_collapse else R.string.memory_expand)
    val hasFacts = !skill.enabled || skill.autoinvoke || !skill.containerTag.isNullOrBlank()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(
                    color =
                        if (skill.enabled) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    contentColor =
                        if (skill.enabled) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.AutoAwesome, null, Modifier.size(18.dp)) }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(top = 1.dp)) {
                    Text(skill.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    skill.description?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            Modifier.padding(top = 2.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        OcIcon(OcIcons.MoreVert, stringResource(R.string.memory_actions))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.memory_edit)) },
                            leadingIcon = { OcIcon(OcIcons.Edit, null) },
                            onClick = {
                                menu = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.memory_delete), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { TintedIcon(OcIcons.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menu = false
                                onDelete()
                            },
                        )
                    }
                }
            }
            if (hasFacts) {
                FlowRow(
                    Modifier.padding(top = 10.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!skill.enabled) {
                        Pill(
                            text = stringResource(R.string.memory_skill_disabled),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (skill.autoinvoke) {
                        Pill(
                            text = stringResource(R.string.memory_skill_auto),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    skill.containerTag?.takeIf { it.isNotBlank() }?.let { tag ->
                        Pill(
                            text = tag,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 200.dp),
                            monospace = true,
                        )
                    }
                }
            }
            if (skill.content.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, end = 12.dp),
                ) {
                    Text(
                        skill.content,
                        Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                            .clickable(role = Role.Button, onClickLabel = expandLabel) { expanded = !expanded }
                            .padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = if (expanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun JsonObject.int(name: String): Int? = (this[name] as? JsonPrimitive)?.intOrNull

private fun JsonObject.str(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

@Composable
private fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun StatsTab(state: MemoryState) {
    val stats = state.stats
    if (stats == null) {
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MemoryLoading(Modifier.padding(24.dp))
            }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MemoryEmptyState(OcIcons.DataUsage, stringResource(R.string.memory_stats_empty))
            }
        }
    } else {
        StatsContent(stats, state.markdown)
    }
}

@Composable
private fun StatsContent(
    stats: JsonObject,
    markdown: JsonObject?,
) {
    val total = stats.int("total") ?: 0
    val scope = stats["byScope"] as? JsonObject
    val projectCount = scope?.int("project") ?: 0
    val userCount = scope?.int("user") ?: 0
    val byType = stats["byType"] as? JsonObject
    val shards = stats["shards"] as? JsonArray
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "cards") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatHeroCard(
                    label = stringResource(R.string.memory_stat_total),
                    value = total.toString(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(
                        icon = OcIcons.Folder,
                        label = stringResource(R.string.memory_stat_project),
                        value = projectCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        icon = OcIcons.Person,
                        label = stringResource(R.string.memory_stat_user),
                        value = userCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (byType != null && byType.isNotEmpty()) {
            item(key = "types-title") {
                SectionTitle(stringResource(R.string.memory_by_type), Modifier.padding(top = 4.dp))
            }
            item(key = "types") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                        byType.forEach { (key, value) ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    key,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    (value as? JsonPrimitive)?.contentOrNull.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (!shards.isNullOrEmpty()) {
            item(key = "shards-title") {
                SectionTitle(stringResource(R.string.memory_shards), Modifier.padding(top = 4.dp))
            }
            items(shards.size, key = { "shard-$it" }) { index ->
                val shard = shards[index] as? JsonObject ?: return@items
                val name = shard.str("id") ?: shard.str("name") ?: shard.str("path") ?: "Shard ${index + 1}"
                val count = shard.int("count") ?: shard.int("memoryCount") ?: shard.int("memories")
                val scopeLabel = shard.str("scope")
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = if (index == 0) 0.dp else 2.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = groupedShape(index, shards.size),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.Database, null, Modifier.size(18.dp)) }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            scopeLabel?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        count?.let {
                            Text(
                                it.toString(),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
        markdown?.let { md ->
            val enabled = (md["enabled"] as? JsonPrimitive)?.booleanOrNull
            if (enabled != null) {
                item(key = "md") {
                    val on = enabled
                    Surface(
                        color =
                            if (on) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                        contentColor =
                            if (on) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OcIcon(OcIcons.Markdown, null, Modifier.size(20.dp))
                            Text(
                                stringResource(R.string.memory_markdown),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Pill(
                                text =
                                    stringResource(
                                        if (on) R.string.memory_markdown_on else R.string.memory_markdown_off,
                                    ),
                                containerColor =
                                    if (on) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                contentColor =
                                    if (on) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatHeroCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Text(
                    value,
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                )
            }
            OcIcon(OcIcons.Memory, null, Modifier.size(32.dp))
        }
    }
}

@Composable
private fun StatCard(
    icon: Int,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TintedIcon(icon, null, Modifier.size(16.dp), MaterialTheme.colorScheme.primary)
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
private fun SetupTab(
    state: MemoryState,
    onSave: (String, String, String?) -> Unit,
    onForget: () -> Unit,
) {
    var url by rememberSaveable(state.baseUrl) { mutableStateOf(state.baseUrl) }
    var username by rememberSaveable(state.username) { mutableStateOf(state.username) }
    var secret by rememberSaveable { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    val connected = state.connected
    val connecting = state.loading && !connected
    val statusTitle =
        when {
            connected -> stringResource(R.string.memory_connected)
            connecting -> stringResource(R.string.memory_connecting)
            else -> stringResource(R.string.memory_unreachable)
        }
    val statusContainer =
        when {
            connected -> MaterialTheme.colorScheme.secondaryContainer
            connecting -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.errorContainer
        }
    val statusContent =
        when {
            connected -> MaterialTheme.colorScheme.onSecondaryContainer
            connecting -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onErrorContainer
        }
    val statusIcon =
        when {
            connected -> OcIcons.Check
            connecting -> OcIcons.Sync
            else -> OcIcons.Warning
        }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            color = statusContainer,
            contentColor = statusContent,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                OcIcon(statusIcon, null, Modifier.size(22.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(statusTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.memory_setup_help),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.memory_setup_url)) },
            placeholder = { Text("http://192.168.1.10:4747") },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.memory_setup_user)) },
            supportingText = { Text(stringResource(R.string.memory_setup_user_hint)) },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            value = secret,
            onValueChange = { secret = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.memory_setup_secret)) },
            placeholder = {
                if (state.hasSecret && secret.isEmpty()) Text(stringResource(R.string.memory_setup_saved_secret))
            },
            supportingText = { Text(stringResource(R.string.memory_setup_secret_hint)) },
            singleLine = true,
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showSecret = !showSecret }) {
                    OcIcon(
                        if (showSecret) OcIcons.VisibilityOff else OcIcons.Visibility,
                        stringResource(if (showSecret) R.string.memory_setup_hide else R.string.memory_setup_show),
                    )
                }
            },
            shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions =
                KeyboardActions(
                    onDone = {
                        if (url.isNotBlank() && !state.loading) {
                            onSave(url, username, secret.ifEmpty { null })
                        }
                    },
                ),
        )
        Button(
            onClick = { onSave(url, username, secret.ifEmpty { null }) },
            enabled = url.isNotBlank() && !state.loading,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.memory_setup_save)) }
        if (state.hasSecret) {
            TextButton(
                onClick = onForget,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.memory_setup_forget)) }
        }
    }
}

@Composable
private fun MemoryDialog(
    editing: MemoryItem?,
    tags: List<MemoryTag>,
    defaultTag: String?,
    onSave: (String, String, String?, List<String>, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var content by remember(editing) { mutableStateOf(editing?.content.orEmpty()) }
    var type by remember(editing) { mutableStateOf(editing?.memoryType.orEmpty()) }
    var tagList by remember(editing) { mutableStateOf(editing?.tags.orEmpty().joinToString(", ")) }
    var displayName by remember(editing) { mutableStateOf(editing?.displayName.orEmpty()) }
    var containerTag by remember(editing, tags, defaultTag) {
        mutableStateOf(defaultTag ?: tags.firstOrNull { it.tag.contains("_project_") }?.tag ?: tags.firstOrNull()?.tag.orEmpty())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (editing == null) R.string.memory_add else R.string.memory_edit)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.memory_content)) },
                    minLines = 3,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.memory_display_name)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = type,
                    onValueChange = { type = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.memory_type)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = tagList,
                    onValueChange = { tagList = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.memory_tags)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (editing == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            stringResource(R.string.memory_container_tag),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (tags.isNotEmpty()) {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                tags.forEach { tag ->
                                    val selected = containerTag == tag.tag
                                    TagChip(
                                        label = tag.displayName ?: tag.projectName ?: tag.userName ?: tag.tag,
                                        selected = selected,
                                        onClick = { containerTag = tag.tag },
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = containerTag,
                            onValueChange = { containerTag = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.memory_container_tag)) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        content.trim(),
                        containerTag.trim(),
                        type.trim().ifEmpty { null },
                        tagList.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() },
                        displayName.trim().ifEmpty { null },
                    )
                },
                enabled = content.isNotBlank() && (editing != null || containerTag.isNotBlank()),
            ) { Text(stringResource(R.string.memory_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.memory_cancel)) }
        },
    )
}

@Composable
private fun ToggleRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SkillDialog(
    editing: MemorySkill?,
    defaultTag: String?,
    onSave: (String, String, String?, String, Boolean, Boolean, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var id by remember(editing) { mutableStateOf(editing?.id.orEmpty()) }
    var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
    var description by remember(editing) { mutableStateOf(editing?.description.orEmpty()) }
    var content by remember(editing) { mutableStateOf(editing?.content.orEmpty()) }
    var autoinvoke by remember(editing) { mutableStateOf(editing?.autoinvoke ?: false) }
    var enabled by remember(editing) { mutableStateOf(editing?.enabled ?: true) }
    var containerTag by remember(editing, defaultTag) { mutableStateOf(editing?.containerTag ?: defaultTag.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (editing == null) R.string.memory_skill_add else R.string.memory_skill_edit)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (editing == null) {
                    OutlinedTextField(
                        value = id,
                        onValueChange = { id = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.memory_skill_id)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.memory_skill_name)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.memory_skill_description)) },
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.memory_skill_content)) },
                    minLines = 4,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = containerTag,
                    onValueChange = { containerTag = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.memory_container_tag)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                ToggleRow(
                    text = stringResource(R.string.memory_skill_enabled),
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                )
                ToggleRow(
                    text = stringResource(R.string.memory_skill_auto),
                    checked = autoinvoke,
                    onCheckedChange = { autoinvoke = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        id.trim(),
                        name.trim(),
                        description.trim().ifEmpty { null },
                        content,
                        autoinvoke,
                        enabled,
                        containerTag.trim().ifEmpty { null },
                    )
                },
                enabled = name.isNotBlank() && content.isNotBlank() && (editing != null || id.isNotBlank()),
            ) { Text(stringResource(R.string.memory_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.memory_cancel)) }
        },
    )
}
