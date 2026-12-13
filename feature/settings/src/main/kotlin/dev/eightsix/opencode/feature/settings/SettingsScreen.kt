package dev.eightsix.opencode.feature.settings

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.common.OcLog
import dev.eightsix.opencode.core.data.update.UpdateState
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.BackgroundSync
import dev.eightsix.opencode.core.model.ColorSourceKind
import dev.eightsix.opencode.core.model.Delivery
import dev.eightsix.opencode.core.model.MotionPreference
import dev.eightsix.opencode.core.model.ThemeMode
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.groupedShape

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
            Group(R.string.settings_appearance) {
                item {
                    ChoiceRow(
                        OcIcons.DarkMode,
                        R.string.settings_theme,
                        listOf(
                            ThemeMode.System to R.string.settings_theme_system,
                            ThemeMode.Light to R.string.settings_theme_light,
                            ThemeMode.Dark to R.string.settings_theme_dark,
                        ),
                        prefs.themeMode,
                    ) { v -> viewModel.update { it.copy(themeMode = v) } }
                }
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
                item {
                    SwitchRow(OcIcons.Contrast, R.string.settings_pure_black, R.string.settings_pure_black_desc, prefs.pureBlack) { v ->
                        viewModel.update { it.copy(pureBlack = v) }
                    }
                }
                item {
                    SwitchRow(
                        OcIcons.Speed,
                        R.string.settings_reduce_motion,
                        R.string.settings_reduce_motion_desc,
                        prefs.motion == MotionPreference.Reduced,
                    ) { v -> viewModel.update { it.copy(motion = if (v) MotionPreference.Reduced else MotionPreference.Expressive) } }
                }
            }
            Group(R.string.settings_behavior) {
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
                item { SettingRow(OcIcons.Info, stringResource(R.string.settings_version, versionName), null) }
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
                    SettingRow(
                        OcIcons.Sync,
                        stringResource(R.string.settings_check_updates),
                        status?.let { stringResource(it) },
                        Modifier.clickable(enabled = viewModel.updatesEnabled, role = Role.Button, onClick = viewModel::checkForUpdates),
                    )
                }
                item {
                    SettingRow(
                        OcIcons.BugReport,
                        shareTitle,
                        null,
                        Modifier.clickable(role = Role.Button) {
                            val send =
                                Intent(Intent.ACTION_SEND)
                                    .setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, OcLog.snapshot().takeLast(LOG_LINES).joinToString("\n"))
                            context.startActivity(Intent.createChooser(send, shareTitle))
                        },
                    )
                }
            }
        }
    }
}

private const val LOG_LINES = 500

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
private fun IconBadge(icon: Int) {
    Box(
        Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) { OcIcon(icon, null) }
    }
}

@Composable
private fun SettingRow(
    icon: Int,
    title: String,
    supporting: String?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IconBadge(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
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
    SettingRow(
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
            IconBadge(icon)
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        }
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
