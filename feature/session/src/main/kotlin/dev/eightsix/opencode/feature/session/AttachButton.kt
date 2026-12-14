package dev.eightsix.opencode.feature.session

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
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

/** Thumbnails of the files waiting to be sent, each with a remove badge. Images are decoded small and off the main thread. */
@Composable
fun AttachmentStrip(
    items: List<PromptFileInput>,
    onRemove: (PromptFileInput) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    androidx.compose.foundation.lazy.LazyRow(
        modifier,
        contentPadding =
            androidx.compose.foundation.layout
                .PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement =
            androidx.compose.foundation.layout.Arrangement
                .spacedBy(8.dp),
    ) {
        items(items.size, key = { items[it].uri.hashCode() * 31 + it }) { i ->
            val item = items[i]
            Box(Modifier.size(THUMB)) {
                Surface(
                    Modifier.fillMaxSize(),
                    shape = androidx.compose.material3.MaterialTheme.shapes.large,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    val bitmap by produceState<android.graphics.Bitmap?>(null, item.uri) {
                        value = withContext(Dispatchers.Default) { thumb(item.uri) }
                    }
                    val shown = bitmap
                    if (shown != null) {
                        androidx.compose.foundation.Image(
                            shown.asImageBitmap(),
                            item.name,
                            Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.AttachFile, null) }
                    }
                }
                Surface(
                    onClick = { onRemove(item) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp),
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color =
                        androidx.compose.material3.MaterialTheme.colorScheme.scrim
                            .copy(alpha = 0.6f),
                    contentColor = androidx.compose.ui.graphics.Color.White,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        OcIcon(OcIcons.Close, stringResource(R.string.session_attachment_remove), Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

private val THUMB = 72.dp
private const val THUMB_PX = 256

private fun thumb(dataUrl: String): android.graphics.Bitmap? {
    val bytes = runCatching { Base64.decode(dataUrl.substringAfter("base64,"), Base64.DEFAULT) }.getOrNull() ?: return null
    val bounds =
        android.graphics.BitmapFactory
            .Options()
            .apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= THUMB_PX && bounds.outHeight / (sample * 2) >= THUMB_PX) sample *= 2
    val opts =
        android.graphics.BitmapFactory
            .Options()
            .apply { inSampleSize = sample }
    return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}
