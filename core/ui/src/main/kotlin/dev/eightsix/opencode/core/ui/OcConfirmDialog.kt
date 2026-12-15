package dev.eightsix.opencode.core.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

@Composable
internal fun confirmButtonColors(
    destructive: Boolean,
    scheme: androidx.compose.material3.ColorScheme,
): ButtonColors =
    if (destructive) {
        ButtonDefaults.filledTonalButtonColors(
            containerColor = scheme.errorContainer,
            contentColor = scheme.onErrorContainer,
        )
    } else {
        ButtonDefaults.filledTonalButtonColors()
    }

/** A confirmation: [title], [body], a filled confirm button (error-coloured when [destructive]) and Cancel. */
@Composable
fun OcConfirmDialog(
    title: String?,
    body: String,
    confirmLabel: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissLabel: String? = null,
    content: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it) } },
        text = { if (content != null) content() else Text(body) },
        confirmButton = {
            confirmLabel?.let { label ->
                OcButton(
                    enabled = confirmEnabled,
                    onClick = onConfirm,
                    colors = confirmButtonColors(destructive, MaterialTheme.colorScheme),
                ) { Text(label) }
            }
        },
        dismissButton = { OcButton(onClick = onDismiss) { Text(dismissLabel ?: stringResource(R.string.action_cancel)) } },
    )
}
