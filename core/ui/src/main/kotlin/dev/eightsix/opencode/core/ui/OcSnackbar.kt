package dev.eightsix.opencode.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The app's snackbar host: every screen uses it so messages share the same shape and colours. */
@Composable
fun OcSnackbarHost(
    state: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(state, modifier) { data ->
        Snackbar(snackbarData = data, shape = MaterialTheme.shapes.medium)
    }
}
