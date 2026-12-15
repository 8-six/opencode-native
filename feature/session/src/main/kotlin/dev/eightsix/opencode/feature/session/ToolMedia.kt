package dev.eightsix.opencode.feature.session

import dev.eightsix.opencode.core.model.ToolContent
import dev.eightsix.opencode.core.network.OpenCodeApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** An image returned by a tool call. */
data class ToolMedia(
    val uri: String,
    val mime: String,
    val name: String? = null,
)

internal data class ToolContentParts(
    val text: String,
    val media: List<ToolMedia>,
)

val LocalToolMediaLoader = androidx.compose.runtime.compositionLocalOf<(suspend (ToolMedia) -> ByteArray?)?> { null }

/** Reads a text file for a Read tool call when the tool result itself carries no output (lazy, on expand). */
val LocalToolFileReader = androidx.compose.runtime.compositionLocalOf<(suspend (String) -> String?)?> { null }

/** Splits text output from image content, including media descriptors the server sends as JSON text. */
internal fun splitToolContent(content: List<ToolContent>): ToolContentParts {
    val media = mutableListOf<ToolMedia>()
    val texts = mutableListOf<String>()
    for (item in content) {
        when (item) {
            is ToolContent.Text -> {
                val descriptor = parseMediaDescriptor(item.text)
                if (descriptor != null) {
                    media += descriptor
                } else if (item.text.isNotBlank()) {
                    texts += item.text
                }
            }

            is ToolContent.File -> {
                if (item.mime.startsWith("image/")) media += ToolMedia(item.uri, item.mime, item.name)
            }

            is ToolContent.Media -> {
                if (item.mime.startsWith("image/")) media += ToolMedia(item.uri, item.mime, item.name)
            }

            else -> {
                Unit
            }
        }
    }
    return ToolContentParts(texts.joinToString("\n"), media)
}

internal fun parseMediaDescriptor(text: String): ToolMedia? {
    val trimmed = text.trim()
    if (!trimmed.startsWith("{")) return null
    val obj = runCatching { Json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull() ?: return null
    val type = obj.stringField("type") ?: return null
    if (type != "media" && type != "file") return null
    val mime = obj.stringField("mime") ?: return null
    if (!mime.startsWith("image/")) return null
    val uri = obj.stringField("uri") ?: return null
    return ToolMedia(uri, mime, obj.stringField("name"))
}

private fun JsonObject.stringField(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

/** Reads the bytes of an image referenced by a tool result: a data URL, a media hash or a server file path. */
internal suspend fun fetchToolMedia(
    api: OpenCodeApi,
    directory: String?,
    media: ToolMedia,
): ByteArray {
    val uri = media.uri
    return when {
        uri.startsWith("data:") -> {
            val marker = uri.indexOf(";base64,")
            require(marker >= 0) { "Unsupported data URI" }
            java.util.Base64
                .getDecoder()
                .decode(uri.substring(marker + 8))
        }

        uri.startsWith("media:") -> {
            api.experimentalMediaGet(uri.removePrefix("media:").trimStart('/'), directory)
        }

        else -> {
            val path = filePathOf(uri)
            val base = directory?.trimEnd('/').orEmpty()
            val relative =
                when {
                    base.isNotEmpty() && path.startsWith("$base/") -> path.removePrefix("$base/")
                    base.isNotEmpty() && path == base -> ""
                    else -> path.trimStart('/')
                }
            api.fsRead(directory ?: "/", relative)
        }
    }
}

private fun filePathOf(uri: String): String =
    runCatching { java.net.URI(uri).path }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: uri.removePrefix("file://")
