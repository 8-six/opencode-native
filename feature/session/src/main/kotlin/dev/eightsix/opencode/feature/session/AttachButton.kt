package dev.eightsix.opencode.feature.session

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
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
                    val input =
                        withContext(Dispatchers.IO) {
                            try {
                                read(resolver, uri)
                            } catch (_: java.io.IOException) {
                                null
                            } catch (_: SecurityException) {
                                null
                            }
                        }
                    if (input == null) currentTooLarge() else currentPick(input)
                }
            }
        }
    FilledTonalIconButton(
        onClick = { launcher.launch("image/*") },
        modifier = modifier.size(COMPOSER_BUTTON),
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

/** Pending attachments inside the composer, with thumbnail, filename and an accessible remove action. */
@Composable
fun AttachmentStrip(
    items: List<PromptFileInput>,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    androidx.compose.foundation.lazy.LazyRow(
        modifier,
        contentPadding =
            androidx.compose.foundation.layout
                .PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items.size) { i ->
            val item = items[i]
            val name = item.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.session_attachment)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Row(
                    Modifier.widthIn(max = 224.dp).padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        Modifier.size(THUMB),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        val bitmap by produceState<android.graphics.Bitmap?>(null, item.uri) {
                            value = withContext(Dispatchers.Default) { thumb(item.uri) }
                        }
                        val shown = bitmap
                        if (shown != null) {
                            androidx.compose.foundation.Image(
                                shown.asImageBitmap(),
                                null,
                                Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.AttachFile, null) }
                        }
                    }
                    Text(
                        name,
                        Modifier.widthIn(max = 96.dp),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { onRemove(i) }) {
                        OcIcon(OcIcons.Close, stringResource(R.string.session_attachment_remove_named, name), Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

private val THUMB = 48.dp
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
