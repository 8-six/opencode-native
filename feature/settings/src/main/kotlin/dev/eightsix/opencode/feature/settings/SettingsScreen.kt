package dev.eightsix.opencode.feature.settings

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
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
import dev.eightsix.opencode.core.designsystem.theme.AccentBlue
import dev.eightsix.opencode.core.designsystem.theme.AccentGreen
import dev.eightsix.opencode.core.designsystem.theme.AccentIndigo
import dev.eightsix.opencode.core.designsystem.theme.AccentOrange
import dev.eightsix.opencode.core.designsystem.theme.AccentPink
import dev.eightsix.opencode.core.designsystem.theme.AccentPurple
import dev.eightsix.opencode.core.designsystem.theme.AccentRed
import dev.eightsix.opencode.core.designsystem.theme.AccentTeal
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
import dev.eightsix.opencode.core.designsystem.theme.ThemeTileDark
import dev.eightsix.opencode.core.designsystem.theme.ThemeTileLight
import dev.eightsix.opencode.core.designsystem.theme.palettePreview
import dev.eightsix.opencode.core.model.BackgroundSync
import dev.eightsix.opencode.core.model.ColorSourceKind
import dev.eightsix.opencode.core.model.Delivery
import dev.eightsix.opencode.core.model.MotionPreference
import dev.eightsix.opencode.core.model.ThemeMode
import dev.eightsix.opencode.core.model.ThemePalette
import dev.eightsix.opencode.core.model.ThinkingMode
import dev.eightsix.opencode.core.model.ToolDetail
import dev.eightsix.opencode.core.model.ToolRowMode
import dev.eightsix.opencode.core.model.UiDensity
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcChoice
import dev.eightsix.opencode.core.ui.OcChoiceDropdown
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcIconBadge
import dev.eightsix.opencode.core.ui.OcSettingRow
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.groupedShape
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    versionName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canGoBack: Boolean = true,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsState()
    val update by viewModel.updateState.collectAsState()
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.settings_share_logs)
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    androidx.activity.compose.BackHandler(enabled = page != null) { page = null }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val updateStatus =
        when {
            !viewModel.updatesEnabled -> R.string.settings_update_disabled
            update is UpdateState.Checking -> R.string.settings_update_checking
            update is UpdateState.UpToDate -> R.string.settings_update_current
            update is UpdateState.Failed -> R.string.settings_update_failed
            else -> null
        }
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            OcTopBar(
                scrollBehavior = scroll,
                title = { Text(stringResource(page?.title ?: R.string.settings_title)) },
                navigationIcon = {
                    val drawer = if (page == null) dev.eightsix.opencode.core.ui.LocalDrawerController.current else null
                    if (drawer != null) {
                        IconButton(onClick = drawer) {
                            OcIcon(OcIcons.Menu, stringResource(dev.eightsix.opencode.core.ui.R.string.action_open_navigation))
                        }
                    } else if (page != null || canGoBack) {
                        IconButton(onClick = { if (page != null) page = null else onBack() }) {
                            OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                        }
                    }
                },
            )
        },
    ) { padding ->
        dev.eightsix.opencode.core.ui.OcPageHost(page, depth = {
            if (it ==
                null
            ) {
                0
            } else {
                1
            }
        }, modifier = Modifier.padding(padding)) { shownPage ->
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = OcDimens.l, end = OcDimens.l, top = OcDimens.s, bottom = OcDimens.xxl),
                verticalArrangement = Arrangement.spacedBy(OcDimens.xl),
            ) {
                when (shownPage) {
                    null -> {
                        Group(null) {
                            SettingsPage.entries.forEach { p ->
                                item {
                                    OcSettingRow(
                                        p.icon,
                                        stringResource(p.title),
                                        stringResource(p.summary),
                                        Modifier.clickable(role = Role.Button) { page = p },
                                    )
                                }
                            }
                        }
                        Group(null) {
                            item {
                                OcSettingRow(
                                    OcIcons.Terminal,
                                    stringResource(R.string.settings_app_name) + " " + versionName,
                                    updateStatus?.let { stringResource(it) },
                                    Modifier
                                        .clickable(
                                            enabled = viewModel.updatesEnabled,
                                            role = Role.Button,
                                            onClick = viewModel::checkForUpdates,
                                        ),
                                ) {
                                    if (viewModel.updatesEnabled) {
                                        dev.eightsix.opencode.core.ui.RefreshButton(
                                            onClick = viewModel::checkForUpdates,
                                            description = stringResource(R.string.settings_check_updates),
                                            loading = update is UpdateState.Checking,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SettingsPage.Appearance -> {
                        Group(R.string.settings_theme) {
                            item { ThemeTiles(prefs.themeMode) { v -> viewModel.update { it.copy(themeMode = v) } } }
                            item { PaletteRow(prefs.palette) { v -> viewModel.update { it.copy(palette = v) } } }
                            if (prefs.palette == ThemePalette.Material) {
                                item {
                                    ChoiceRow(
                                        OcIcons.AutoAwesome,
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
                                SwitchRow(
                                    OcIcons.Contrast,
                                    R.string.settings_pure_black,
                                    R.string.settings_pure_black_desc,
                                    prefs.pureBlack,
                                ) { v ->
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
                            item {
                                ChoiceRow(
                                    OcIcons.Compress,
                                    R.string.settings_density,
                                    listOf(
                                        UiDensity.Compact to R.string.settings_density_compact,
                                        UiDensity.Comfortable to R.string.settings_density_comfortable,
                                        UiDensity.Spacious to R.string.settings_density_spacious,
                                    ),
                                    prefs.density,
                                ) { v -> viewModel.update { it.copy(density = v) } }
                            }
                        }
                    }

                    SettingsPage.Conversation -> {
                        Group(R.string.settings_chat_display) {
                            item {
                                TextSizeRow(prefs.transcriptTextPercent) { v -> viewModel.update { it.copy(transcriptTextPercent = v) } }
                            }
                            item {
                                ChoiceRow(
                                    OcIcons.Build,
                                    R.string.settings_tool_rows,
                                    listOf(
                                        ToolRowMode.Compact to R.string.settings_tool_slim,
                                        ToolRowMode.Detailed to R.string.settings_tool_detailed,
                                    ),
                                    prefs.toolRows,
                                ) { v -> viewModel.update { it.copy(toolRows = v) } }
                            }
                            item {
                                ChoiceRow(
                                    OcIcons.OpenInNew,
                                    R.string.settings_tool_detail,
                                    listOf(
                                        ToolDetail.Inline to R.string.settings_tool_detail_inline,
                                        ToolDetail.Sheet to R.string.settings_tool_detail_sheet,
                                    ),
                                    prefs.toolDetail,
                                ) { v -> viewModel.update { it.copy(toolDetail = v) } }
                            }
                            item {
                                SwitchRow(
                                    OcIcons.Psychology,
                                    R.string.settings_default_effort,
                                    R.string.settings_default_effort_desc,
                                    prefs.showDefaultEffort,
                                ) { v -> viewModel.update { it.copy(showDefaultEffort = v) } }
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
                                ) { v ->
                                    viewModel.update { it.copy(groupTools = v) }
                                }
                            }
                            item {
                                SwitchRow(
                                    OcIcons.WrapText,
                                    R.string.settings_wide_tables,
                                    R.string.settings_wide_tables_desc,
                                    prefs.scrollWideTables,
                                ) { v ->
                                    viewModel.update { it.copy(scrollWideTables = v) }
                                }
                            }
                        }
                        Group(R.string.settings_composer_section) {
                            item {
                                SwitchRow(
                                    OcIcons.Keyboard,
                                    R.string.settings_enter_to_send,
                                    R.string.settings_enter_to_send_desc,
                                    prefs.enterToSend,
                                ) { v ->
                                    viewModel.update { it.copy(enterToSend = v) }
                                }
                            }
                            item {
                                ChoiceRow(
                                    OcIcons.Send,
                                    R.string.settings_busy_delivery,
                                    listOf(
                                        Delivery.Steer to R.string.settings_delivery_steer,
                                        Delivery.Queue to R.string.settings_delivery_queue,
                                    ),
                                    prefs.busyDelivery,
                                ) { v -> viewModel.update { it.copy(busyDelivery = v) } }
                            }
                        }
                    }

                    SettingsPage.Notifications -> {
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
                        }
                        Group(R.string.settings_sync_section) {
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
                    }

                    SettingsPage.Privacy -> {
                        Group(R.string.settings_security_section) {
                            item {
                                SwitchRow(OcIcons.Lock, R.string.settings_app_lock, R.string.settings_app_lock_desc, prefs.appLock) { v ->
                                    viewModel.update { it.copy(appLock = v) }
                                }
                            }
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
                                    OcIcons.Visibility,
                                    R.string.settings_keep_screen_on,
                                    R.string.settings_keep_screen_on_desc,
                                    prefs.keepScreenOn,
                                ) { v ->
                                    viewModel.update { it.copy(keepScreenOn = v) }
                                }
                            }
                        }
                    }

                    SettingsPage.About -> {
                        Group(R.string.settings_updates_section) {
                            item {
                                SwitchRow(OcIcons.Download, R.string.settings_auto_update, null, prefs.autoUpdateCheck) { v ->
                                    viewModel.update { it.copy(autoUpdateCheck = v) }
                                }
                            }
                            item {
                                OcSettingRow(
                                    OcIcons.Sync,
                                    stringResource(R.string.settings_check_updates),
                                    updateStatus?.let { stringResource(it) } ?: stringResource(R.string.settings_version, versionName),
                                    Modifier
                                        .clickable(
                                            enabled = viewModel.updatesEnabled,
                                            role = Role.Button,
                                            onClick = viewModel::checkForUpdates,
                                        ),
                                )
                            }
                        }
                        Group(R.string.settings_support_section) {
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
        }
    }
}

/** Settings index entries (Mihon-style: one row per category, each opens its own page). */
private enum class SettingsPage(
    val icon: Int,
    val title: Int,
    val summary: Int,
) {
    Appearance(OcIcons.Palette, R.string.settings_appearance, R.string.settings_appearance_summary),
    Conversation(OcIcons.Chat, R.string.settings_conversation, R.string.settings_conversation_summary),
    Notifications(OcIcons.Notifications, R.string.settings_notify_section, R.string.settings_notify_summary),
    Privacy(OcIcons.Lock, R.string.settings_security_section, R.string.settings_privacy_summary),
    About(OcIcons.Info, R.string.settings_about, R.string.settings_about_summary),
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
        AccentIndigo to R.string.settings_accent_indigo,
        AccentBlue to R.string.settings_accent_blue,
        AccentTeal to R.string.settings_accent_teal,
        AccentGreen to R.string.settings_accent_green,
        AccentOrange to R.string.settings_accent_orange,
        AccentRed to R.string.settings_accent_red,
        AccentPink to R.string.settings_accent_pink,
        AccentPurple to R.string.settings_accent_purple,
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentRow(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = OcDimens.sizes.rowPadH, vertical = OcDimens.sizes.rowPadV),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcDimens.sizes.iconGap)) {
            OcIconBadge(OcIcons.Palette)
            Text(stringResource(R.string.settings_accent), style = MaterialTheme.typography.bodyLarge)
        }
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ACCENTS.forEach { (color, name) ->
                val argb = color.toArgb()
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

/** Three small previews instead of a three-way switch, so the choice shows what it does. */
@Composable
private fun ThemeTiles(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val options =
        listOf(
            Triple(ThemeMode.System, R.string.settings_theme_system, null),
            Triple(ThemeMode.Light, R.string.settings_theme_light, ThemeTileLight),
            Triple(ThemeMode.Dark, R.string.settings_theme_dark, ThemeTileDark),
        )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OcDimens.sizes.rowPadH, vertical = OcDimens.sizes.rowPadV).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        options.forEach { (mode, label, tone) ->
            val on = mode == selected
            val tileBorder by animateColorAsState(
                if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                animationSpec = if (LocalReduceMotion.current) snap() else spring(),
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
                        .background(tone ?: ThemeTileLight)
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
                                .background(ThemeTileDark),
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
                    style = MaterialTheme.typography.labelMedium,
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
    Column(Modifier.fillMaxWidth().padding(vertical = OcDimens.sizes.rowPadV), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.padding(horizontal = OcDimens.sizes.rowPadH),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcDimens.sizes.iconGap),
        ) {
            OcIconBadge(OcIcons.Palette)
            Text(stringResource(R.string.settings_palette), style = MaterialTheme.typography.bodyLarge)
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = OcDimens.sizes.rowPadH).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThemePalette.entries.forEach { p ->
                val on = p == selected
                val colors = palettePreview(p, dark)
                val name = if (p == ThemePalette.Material) stringResource(R.string.settings_palette_material) else paletteName(p)
                val border by animateColorAsState(
                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    animationSpec = if (LocalReduceMotion.current) snap() else spring(),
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
                        overflow = TextOverflow.Ellipsis,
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
    Column(
        Modifier.fillMaxWidth().padding(horizontal = OcDimens.sizes.rowPadH, vertical = OcDimens.sizes.rowPadV),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcDimens.sizes.iconGap)) {
            OcIconBadge(OcIcons.WrapText)
            Text(stringResource(R.string.settings_text_size), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                "${drag.roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                fontFamily =
                    dev.eightsix.opencode.core.ui
                        .ocMonoFamily(),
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
    title: Int?,
    build: GroupScope.() -> Unit,
) {
    val rows = GroupScope().apply(build).rows
    Column(verticalArrangement = Arrangement.spacedBy(OcDimens.seam)) {
        if (title != null) {
            dev.eightsix.opencode.core.ui
                .OcGroupTitle(title)
        }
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

/** A row showing the current choice; tapping folds the option cards open below it. */
@Composable
private fun <T> ChoiceRow(
    icon: Int,
    title: Int,
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    OcChoiceDropdown(
        icon,
        stringResource(title),
        options.map { (value, label) -> OcChoice(value, stringResource(label)) },
        selected,
        onSelect,
    )
}
