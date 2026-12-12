package dev.eightsix.opencode.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.data.update.UpdateState

/**
 * Start-up update prompt (mount once at the app root). Checks silently when [autoCheck] is on, then
 * walks the user through download and install. Same flow serves stable and nightly builds.
 */
@Composable
fun UpdatePrompt(
    autoCheck: Boolean,
    modifier: Modifier = Modifier,
    viewModel: UpdatePromptViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(autoCheck) { if (autoCheck) viewModel.checkSilently() }
    val shown = state
    if (shown is UpdateState.Available || shown is UpdateState.Downloading || shown is UpdateState.Ready) {
        UpdateDialog(shown, viewModel::download, viewModel::install, viewModel::dismiss, modifier)
    }
}

@Composable
internal fun UpdateDialog(
    state: UpdateState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val info =
        when (state) {
            is UpdateState.Available -> state.info
            is UpdateState.Downloading -> state.info
            is UpdateState.Ready -> state.info
            else -> return
        }
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_title)) },
        text = {
            Column {
                Text(stringResource(R.string.update_body, info.versionName))
                if (state is UpdateState.Downloading) {
                    LinearProgressIndicator(
                        progress = { if (state.total > 0) state.bytes.toFloat() / state.total else 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            when (state) {
                is UpdateState.Available -> TextButton(onClick = onDownload) { Text(stringResource(R.string.update_download)) }
                is UpdateState.Ready -> TextButton(onClick = onInstall) { Text(stringResource(R.string.update_install)) }
                else -> Unit
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) } },
    )
}
