package dev.eightsix.opencode.feature.session

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.network.PromptFileInput
import dev.eightsix.opencode.core.ui.OcIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024

/** Picks one image and hands it over as a `data:` URL attachment (06 §4). Files over 10 MB are ignored. */
@Composable
fun AttachButton(
    onPick: (PromptFileInput) -> Unit,
    onTooLarge: () -> Unit,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.foundation.shape.CircleShape,
) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val currentPick by rememberUpdatedState(onPick)
    val currentTooLarge by rememberUpdatedState(onTooLarge)
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch {
                    val input = withContext(Dispatchers.IO) { read(resolver, uri) }
                    if (input == null) currentTooLarge() else currentPick(input)
                }
            }
        }
    FilledTonalIconButton(
        onClick = { launcher.launch("image/*") },
        modifier = modifier.size(44.dp),
        shape = shape,
        colors =
            androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
            ),
    ) {
        OcIcon(OcIcons.Add, stringResource(R.string.session_attach))
    }
}

private fun read(
    resolver: ContentResolver,
    uri: Uri,
): PromptFileInput? {
    val bytes = resolver.openInputStream(uri)?.use { it.readUpTo(MAX_ATTACHMENT_BYTES + 1) } ?: return null
    if (bytes.size > MAX_ATTACHMENT_BYTES) return null
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    val name =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    return PromptFileInput(uri = "data:" + mime + ";base64," + Base64.encodeToString(bytes, Base64.NO_WRAP), name = name)
}

private fun java.io.InputStream.readUpTo(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(BUFFER_BYTES)
    while (out.size() < limit) {
        val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}

private const val BUFFER_BYTES = 64 * 1024
