package dev.eightsix.opencode.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.data.update.UpdateState
import dev.eightsix.opencode.core.ui.OcButton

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
    dev.eightsix.opencode.core.ui.OcConfirmDialog(
        title = stringResource(R.string.update_title),
        body = "",
        confirmLabel =
            when (state) {
                is UpdateState.Available -> stringResource(R.string.update_download)
                is UpdateState.Ready -> stringResource(R.string.update_install)
                else -> null
            },
        onConfirm = {
            when (state) {
                is UpdateState.Available -> onDownload()
                is UpdateState.Ready -> onInstall()
                else -> Unit
            }
        },
        onDismiss = onDismiss,
        dismissLabel = stringResource(R.string.update_later),
    ) {
        Column {
            Text(stringResource(R.string.update_body, info.versionName))
            if (state is UpdateState.Downloading) {
                LinearProgressIndicator(
                    progress = { if (state.total > 0) state.bytes.toFloat() / state.total else 0f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
