package dev.eightsix.opencode.feature.settings

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    versionName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsState()
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Section(R.string.settings_appearance, OcIcons.Palette)
            Label(R.string.settings_theme)
            Chips(
                listOf(
                    ThemeMode.System to R.string.settings_theme_system,
                    ThemeMode.Light to R.string.settings_theme_light,
                    ThemeMode.Dark to R.string.settings_theme_dark,
                ),
                prefs.themeMode,
            ) { v -> viewModel.update { it.copy(themeMode = v) } }
            Label(R.string.settings_color)
            Chips(
                listOf(
                    ColorSourceKind.Dynamic to R.string.settings_color_dynamic,
                    ColorSourceKind.Brand to R.string.settings_color_brand,
                    ColorSourceKind.Seed to R.string.settings_color_seed,
                ),
                prefs.colorSource,
            ) { v -> viewModel.update { it.copy(colorSource = v) } }
            Toggle(R.string.settings_pure_black, OcIcons.Contrast, prefs.pureBlack) { v -> viewModel.update { it.copy(pureBlack = v) } }
            Toggle(R.string.settings_reduce_motion, OcIcons.Speed, prefs.motion == MotionPreference.Reduced) { v ->
                viewModel.update { it.copy(motion = if (v) MotionPreference.Reduced else MotionPreference.Expressive) }
            }
            Section(R.string.settings_behavior, OcIcons.Tune)
            Toggle(R.string.settings_enter_to_send, OcIcons.Keyboard, prefs.enterToSend) { v ->
                viewModel.update { it.copy(enterToSend = v) }
            }
            Toggle(R.string.settings_keep_screen_on, OcIcons.Visibility, prefs.keepScreenOn) { v ->
                viewModel.update { it.copy(keepScreenOn = v) }
            }
            Label(R.string.settings_busy_delivery)
            Chips(
                listOf(Delivery.Steer to R.string.settings_delivery_steer, Delivery.Queue to R.string.settings_delivery_queue),
                prefs.busyDelivery,
            ) { v -> viewModel.update { it.copy(busyDelivery = v) } }
            Section(R.string.settings_notify_section, OcIcons.Notifications)
            Toggle(R.string.settings_notify_needs_you, OcIcons.Bolt, prefs.notifyNeedsYou) { v ->
                viewModel.update { it.copy(notifyNeedsYou = v) }
            }
            Toggle(R.string.settings_notify_finished, OcIcons.TaskAlt, prefs.notifyFinished) { v ->
                viewModel.update { it.copy(notifyFinished = v) }
            }
            Toggle(R.string.settings_notify_errors, OcIcons.Warning, prefs.notifyErrors) { v ->
                viewModel.update { it.copy(notifyErrors = v) }
            }
            Label(R.string.settings_sync_label)
            Chips(
                listOf(
                    BackgroundSync.Off to R.string.settings_sync_off,
                    BackgroundSync.WhileRunning to R.string.settings_sync_while_running,
                    BackgroundSync.Always to R.string.settings_sync_always,
                ),
                prefs.backgroundSync,
            ) { v -> viewModel.update { it.copy(backgroundSync = v) } }
            Section(R.string.settings_about, OcIcons.Info)
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_version, versionName)) },
                leadingContent = { OcIcon(OcIcons.Apps, null) },
            )
            Toggle(R.string.settings_auto_update, OcIcons.Download, prefs.autoUpdateCheck) { v ->
                viewModel.update { it.copy(autoUpdateCheck = v) }
            }
            val update by viewModel.updateState.collectAsState()
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_check_updates)) },
                leadingContent = { OcIcon(OcIcons.Sync, null) },
                supportingContent = {
                    Text(
                        stringResource(
                            when {
                                !viewModel.updatesEnabled -> R.string.settings_update_disabled
                                update is UpdateState.Checking -> R.string.settings_update_checking
                                update is UpdateState.UpToDate -> R.string.settings_update_current
                                update is UpdateState.Failed -> R.string.settings_update_failed
                                else -> R.string.settings_check_updates
                            },
                        ),
                    )
                },
                modifier = Modifier.clickable(enabled = viewModel.updatesEnabled, onClick = viewModel::checkForUpdates),
            )
            val context = LocalContext.current
            val shareTitle = stringResource(R.string.settings_share_logs)
            ListItem(
                headlineContent = { Text(shareTitle) },
                leadingContent = { OcIcon(OcIcons.BugReport, null) },
                modifier =
                    Modifier.clickable {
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

private const val LOG_LINES = 500

@Composable
private fun Section(
    title: Int,
    icon: Int,
) {
    Row(
        Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OcIcon(icon, null)
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Label(text: Int) {
    Text(stringResource(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun <T> Chips(
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(label)) })
        }
    }
}

@Composable
private fun Toggle(
    label: Int,
    icon: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(label)) },
        leadingContent = { OcIcon(icon, null) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        modifier = Modifier.clickable { onChange(!checked) },
    )
}
