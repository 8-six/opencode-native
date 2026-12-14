package dev.eightsix.opencode.feature.settings

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.common.OcLog
import dev.eightsix.opencode.core.data.update.UpdateState
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.palettePreview
import dev.eightsix.opencode.core.model.BackgroundSync
import dev.eightsix.opencode.core.model.ColorSourceKind
import dev.eightsix.opencode.core.model.Delivery
import dev.eightsix.opencode.core.model.MotionPreference
import dev.eightsix.opencode.core.model.ThemeMode
import dev.eightsix.opencode.core.model.ThemePalette
import dev.eightsix.opencode.core.model.ThinkingMode
import dev.eightsix.opencode.core.model.ToolRowMode
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcIconBadge
import dev.eightsix.opencode.core.ui.OcSettingRow
import dev.eightsix.opencode.core.ui.groupedShape
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    versionName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsState()
    val update by viewModel.updateState.collectAsState()
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.settings_share_logs)
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                scrollBehavior = scroll,
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Hero(versionName, update, viewModel.updatesEnabled, viewModel::checkForUpdates)
            Group(R.string.settings_appearance) {
                item { ThemeTiles(prefs.themeMode) { v -> viewModel.update { it.copy(themeMode = v) } } }
                item { PaletteRow(prefs.palette) { v -> viewModel.update { it.copy(palette = v) } } }
                if (prefs.palette == ThemePalette.Material) {
                    item {
                        ChoiceRow(
                            OcIcons.Palette,
                            R.string.settings_color,
                            listOf(
                                ColorSourceKind.Dynamic to R.string.settings_color_dynamic,
                                ColorSourceKind.Brand to R.string.settings_color_brand,
                                ColorSourceKind.Seed to R.string.settings_color_seed,
                            ),
                            prefs.colorSource,
                        ) { v -> viewModel.update { it.copy(colorSource = v) } }
                    }
                }
                if (prefs.palette == ThemePalette.Material && prefs.colorSource == ColorSourceKind.Seed) {
                    item { AccentRow(prefs.seedColor) { v -> viewModel.update { it.copy(seedColor = v) } } }
                }
                item {
                    SwitchRow(OcIcons.Contrast, R.string.settings_pure_black, R.string.settings_pure_black_desc, prefs.pureBlack) { v ->
                        viewModel.update { it.copy(pureBlack = v) }
                    }
                }
                item {
                    ChoiceRow(
                        OcIcons.Speed,
                        R.string.settings_motion,
                        listOf(
                            MotionPreference.Expressive to R.string.settings_motion_expressive,
                            MotionPreference.Standard to R.string.settings_motion_standard,
                            MotionPreference.Reduced to R.string.settings_motion_reduced,
                        ),
                        prefs.motion,
                    ) { v -> viewModel.update { it.copy(motion = v) } }
                }
            }
            Group(R.string.settings_conversation) {
                item { TextSizeRow(prefs.transcriptTextPercent) { v -> viewModel.update { it.copy(transcriptTextPercent = v) } } }
                item {
                    ChoiceRow(
                        OcIcons.Build,
                        R.string.settings_tool_rows,
                        listOf(ToolRowMode.Compact to R.string.settings_tool_slim, ToolRowMode.Detailed to R.string.settings_tool_detailed),
                        prefs.toolRows,
                    ) { v -> viewModel.update { it.copy(toolRows = v) } }
                }
                item {
                    ChoiceRow(
                        OcIcons.Psychology,
                        R.string.settings_thinking,
                        listOf(
                            ThinkingMode.Expanded to R.string.settings_thinking_expanded,
                            ThinkingMode.Collapsed to R.string.settings_thinking_collapsed,
                            ThinkingMode.Grouped to R.string.settings_thinking_grouped,
                        ),
                        prefs.thinking,
                    ) { v -> viewModel.update { it.copy(thinking = v) } }
                }
                item {
                    SwitchRow(
                        OcIcons.Compress,
                        R.string.settings_group_tools,
                        R.string.settings_group_tools_desc,
                        prefs.groupTools,
                    ) { v -> viewModel.update { it.copy(groupTools = v) } }
                }
                item {
                    SwitchRow(
                        OcIcons.WrapText,
                        R.string.settings_wide_tables,
                        R.string.settings_wide_tables_desc,
                        prefs.scrollWideTables,
                    ) { v -> viewModel.update { it.copy(scrollWideTables = v) } }
                }
            }
            Group(R.string.settings_behavior) {
                item {
                    SwitchRow(
                        OcIcons.VisibilityOff,
                        R.string.settings_hide_recents,
                        R.string.settings_hide_recents_desc,
                        prefs.hideInRecents,
                    ) { v ->
                        viewModel.update { it.copy(hideInRecents = v) }
                    }
                }
                item {
                    SwitchRow(
                        OcIcons.Keyboard,
                        R.string.settings_enter_to_send,
                        R.string.settings_enter_to_send_desc,
                        prefs.enterToSend,
                    ) { v -> viewModel.update { it.copy(enterToSend = v) } }
                }
                item {
                    SwitchRow(
                        OcIcons.Visibility,
                        R.string.settings_keep_screen_on,
                        R.string.settings_keep_screen_on_desc,
                        prefs.keepScreenOn,
                    ) { v ->
                        viewModel.update { it.copy(keepScreenOn = v) }
                    }
                }
                item {
                    ChoiceRow(
                        OcIcons.Send,
                        R.string.settings_busy_delivery,
                        listOf(Delivery.Steer to R.string.settings_delivery_steer, Delivery.Queue to R.string.settings_delivery_queue),
                        prefs.busyDelivery,
                    ) { v -> viewModel.update { it.copy(busyDelivery = v) } }
                }
            }
            Group(R.string.settings_security_section) {
                item {
                    SwitchRow(
                        OcIcons.Lock,
                        R.string.settings_app_lock,
                        R.string.settings_app_lock_desc,
                        prefs.appLock,
                    ) { v -> viewModel.update { it.copy(appLock = v) } }
                }
            }
            Group(R.string.settings_notify_section) {
                item {
                    SwitchRow(OcIcons.Notifications, R.string.settings_notify_needs_you, null, prefs.notifyNeedsYou) { v ->
                        viewModel.update { it.copy(notifyNeedsYou = v) }
                    }
                }
                item {
                    SwitchRow(OcIcons.TaskAlt, R.string.settings_notify_finished, null, prefs.notifyFinished) { v ->
                        viewModel.update { it.copy(notifyFinished = v) }
                    }
                }
                item {
                    SwitchRow(OcIcons.Warning, R.string.settings_notify_errors, null, prefs.notifyErrors) { v ->
                        viewModel.update { it.copy(notifyErrors = v) }
                    }
                }
                item {
                    ChoiceRow(
                        OcIcons.Cloud,
                        R.string.settings_sync_label,
                        listOf(
                            BackgroundSync.Off to R.string.settings_sync_off,
                            BackgroundSync.WhileRunning to R.string.settings_sync_while_running,
                            BackgroundSync.Always to R.string.settings_sync_always,
                        ),
                        prefs.backgroundSync,
                    ) { v -> viewModel.update { it.copy(backgroundSync = v) } }
                }
            }
            Group(R.string.settings_about) {
                item {
                    SwitchRow(OcIcons.Download, R.string.settings_auto_update, null, prefs.autoUpdateCheck) { v ->
                        viewModel.update { it.copy(autoUpdateCheck = v) }
                    }
                }
                item {
                    val status =
                        when {
                            !viewModel.updatesEnabled -> R.string.settings_update_disabled
                            update is UpdateState.Checking -> R.string.settings_update_checking
                            update is UpdateState.UpToDate -> R.string.settings_update_current
                            update is UpdateState.Failed -> R.string.settings_update_failed
                            else -> null
                        }
                    OcSettingRow(
                        OcIcons.Sync,
                        stringResource(R.string.settings_check_updates),
                        status?.let { stringResource(it) },
                        Modifier.clickable(enabled = viewModel.updatesEnabled, role = Role.Button, onClick = viewModel::checkForUpdates),
                    )
                }
                item {
                    OcSettingRow(
                        OcIcons.BugReport,
                        shareTitle,
                        null,
                        Modifier.clickable(role = Role.Button) {
                            val send =
                                Intent(Intent.ACTION_SEND)
                                    .setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, logText())
                            context.startActivity(Intent.createChooser(send, shareTitle))
                        },
                    )
                }
            }
        }
    }
}

private const val LOG_LINES = 500

private fun logText(): String {
    val os = "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"
    val header = "opencode-native, " + os + ", " + java.time.Instant.now()
    val lines = OcLog.snapshot().takeLast(LOG_LINES)
    return header + "\n" + (if (lines.isEmpty()) "No log entries since the app started." else lines.joinToString("\n"))
}

private const val NARROW_DP = 400
private const val LARGE_FONT_SCALE = 1.15f

private val ACCENTS =
    listOf(
        0xFF4F46E5.toInt() to R.string.settings_accent_indigo,
        0xFF1E6FD9.toInt() to R.string.settings_accent_blue,
        0xFF00796B.toInt() to R.string.settings_accent_teal,
        0xFF2E7D32.toInt() to R.string.settings_accent_green,
        0xFFEF6C00.toInt() to R.string.settings_accent_orange,
        0xFFC62828.toInt() to R.string.settings_accent_red,
        0xFFC2185B.toInt() to R.string.settings_accent_pink,
        0xFF7B1FA2.toInt() to R.string.settings_accent_purple,
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentRow(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OcIconBadge(OcIcons.Palette)
            Text(stringResource(R.string.settings_accent), style = MaterialTheme.typography.bodyLarge)
        }
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ACCENTS.forEach { (argb, name) ->
                val color = Color(argb)
                val label = stringResource(name)
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(color)
                        .selectable(selected = argb == selected, role = Role.RadioButton, onClick = { onSelect(argb) })
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    if (argb == selected) {
                        CompositionLocalProvider(LocalContentColor provides Color.White) { OcIcon(OcIcons.Check, null) }
                    }
                }
            }
        }
    }
}

/** The app at a glance: identity, version and whether it is up to date. */
@Composable
private fun Hero(
    version: String,
    update: UpdateState,
    enabled: Boolean,
    onCheck: () -> Unit,
) {
    val status =
        when {
            !enabled -> R.string.settings_update_disabled
            update is UpdateState.Checking -> R.string.settings_update_checking
            update is UpdateState.UpToDate -> R.string.settings_update_current
            update is UpdateState.Failed -> R.string.settings_update_failed
            else -> null
        }
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.Terminal, null, Modifier.size(28.dp)) }
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_app_name), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.settings_version, version), style = MaterialTheme.typography.bodyMedium)
                status?.let { Text(stringResource(it), style = MaterialTheme.typography.labelMedium) }
            }
            if (enabled) {
                dev.eightsix.opencode.core.ui.RefreshButton(
                    onClick = onCheck,
                    description = stringResource(R.string.settings_check_updates),
                    loading = update is UpdateState.Checking,
                    tonal = true,
                )
            }
        }
    }
}

/** Three small previews instead of a three-way switch, so the choice shows what it does. */
@Composable
private fun ThemeTiles(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val options =
        listOf(
            Triple(ThemeMode.System, R.string.settings_theme_system, null),
            Triple(ThemeMode.Light, R.string.settings_theme_light, Color(0xFFF6F2FA)),
            Triple(ThemeMode.Dark, R.string.settings_theme_dark, Color(0xFF141218)),
        )
    Row(Modifier.fillMaxWidth().padding(16.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        options.forEach { (mode, label, tone) ->
            val on = mode == selected
            val tileBorder by animateColorAsState(
                if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                label = "tile",
            )
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.large)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(mode) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(tone ?: Color(0xFFF6F2FA))
                        .border(if (on) 3.dp else 1.dp, tileBorder, MaterialTheme.shapes.large),
                ) {
                    if (tone ==
                        null
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.5f)
                                .align(Alignment.CenterEnd)
                                .background(Color(0xFF141218)),
                        )
                    }
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .size(width = 28.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (on) FontWeight.SemiBold else null,
                )
            }
        }
    }
}

/** One card per palette: its background with its three accents, so the choice shows what it does. */
@Composable
private fun PaletteRow(
    selected: ThemePalette,
    onSelect: (ThemePalette) -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < HALF
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OcIconBadge(OcIcons.Palette)
            Text(stringResource(R.string.settings_palette), style = MaterialTheme.typography.bodyLarge)
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThemePalette.entries.forEach { p ->
                val on = p == selected
                val colors = palettePreview(p, dark)
                val name = if (p == ThemePalette.Material) stringResource(R.string.settings_palette_material) else paletteName(p)
                val border by animateColorAsState(
                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    label = "border",
                )
                Column(
                    Modifier
                        .width(96.dp)
                        .clip(MaterialTheme.shapes.large)
                        .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(p) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(MaterialTheme.shapes.large)
                            .background(colors?.first() ?: MaterialTheme.colorScheme.surfaceContainerHighest)
                            .border(if (on) 3.dp else 1.dp, border, MaterialTheme.shapes.large)
                            .padding(10.dp),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            (
                                colors?.drop(1)
                                    ?: listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.tertiary,
                                    )
                            ).forEach { Box(Modifier.size(14.dp).clip(CircleShape).background(it)) }
                        }
                    }
                    Text(
                        name,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (on) FontWeight.SemiBold else null,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun paletteName(p: ThemePalette): String =
    when (p) {
        ThemePalette.TokyoNight -> "Tokyo Night"
        ThemePalette.OneDark -> "One Dark"
        ThemePalette.RosePine -> "Rosé Pine"
        else -> p.name
    }

private const val HALF = 0.5f

@Composable
private fun TextSizeRow(
    percent: Int,
    onChange: (Int) -> Unit,
) {
    var drag by remember(percent) { mutableFloatStateOf(percent.toFloat()) }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OcIconBadge(OcIcons.WrapText)
            Text(stringResource(R.string.settings_text_size), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                "${drag.roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        androidx.compose.material3.Slider(
            value = drag,
            onValueChange = { drag = it },
            onValueChangeFinished = { onChange(drag.roundToInt()) },
            valueRange = TEXT_MIN..TEXT_MAX,
            steps = (TEXT_MAX - TEXT_MIN).toInt() / TEXT_STEP - 1,
        )
    }
}

private const val TEXT_MIN = 85f
private const val TEXT_MAX = 130f
private const val TEXT_STEP = 5

private class GroupScope {
    val rows = mutableListOf<@Composable () -> Unit>()

    fun item(content: @Composable () -> Unit) {
        rows += content
    }
}

/** A titled stack of cards; the first and last cards get the large outer corners (m3-shape). */
@Composable
private fun Group(
    title: Int,
    build: GroupScope.() -> Unit,
) {
    val rows = GroupScope().apply(build).rows
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(title),
            Modifier.padding(start = 16.dp, bottom = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        rows.forEachIndexed { i, row ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = groupedShape(i, rows.size)) { row() }
        }
    }
}

@Composable
private fun SwitchRow(
    icon: Int,
    title: Int,
    supporting: Int?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    OcSettingRow(
        icon,
        stringResource(title),
        supporting?.let { stringResource(it) },
        Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    ) { Switch(checked = checked, onCheckedChange = null) }
}

@Composable
private fun <T> ChoiceRow(
    icon: Int,
    title: Int,
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OcIconBadge(icon)
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        }
        val config = LocalConfiguration.current
        if (config.screenWidthDp < NARROW_DP || config.fontScale > LARGE_FONT_SCALE) {
            Column(Modifier.selectableGroup()) {
                options.forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = value == selected, role = Role.RadioButton, onClick = { onSelect(value) }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RadioButton(selected = value == selected, onClick = null)
                        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        } else {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = value == selected,
                        onClick = { onSelect(value) },
                        shape = SegmentedButtonDefaults.itemShape(i, options.size),
                        label = { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }
    }
}
