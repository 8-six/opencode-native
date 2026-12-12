package dev.eightsix.opencode.core.network

import dev.eightsix.opencode.core.common.AppError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Maps an HTTP status and an error body's `_tag` to an [AppError] (02 §5). Unknown tags become [AppError.Server]. */
object ErrorMapper {
    fun map(
        json: Json,
        status: Int,
        body: String,
        experimental: Boolean = false,
    ): AppError {
        val obj = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
        val tag = obj?.str("_tag")
        val message = obj?.str("message")
        if (experimental && (status == 404 || status == 501) && tag?.contains("NotFound") != true) return AppError.Unsupported
        if (tag != null) {
            when {
                tag.startsWith("Unauthorized") -> {
                    return AppError.Unauthorized
                }

                tag.startsWith("Forbidden") -> {
                    return AppError.Forbidden(message)
                }

                tag.startsWith("ProviderRequest") -> {
                    return AppError.Provider(obj.str("reason") ?: "provider", message)
                }

                tag.startsWith("ServiceUnavailable") -> {
                    return AppError.Unavailable
                }

                tag.startsWith("InvalidRequest") || tag.startsWith("FormInvalidAnswer") || tag.startsWith("InvalidCursor") -> {
                    return AppError.InvalidRequest(obj.str("field"), message)
                }

                tag.endsWith("NotFoundError") -> {
                    return AppError.NotFound(tag.removeSuffix("NotFoundError"))
                }

                tag.startsWith("SessionBusy") || tag.startsWith("Conflict") || tag.startsWith("FormAlreadySettled") -> {
                    return AppError.Conflict(tag, message)
                }
            }
        }
        return when (status) {
            401 -> AppError.Unauthorized
            403 -> AppError.Forbidden(message)
            404 -> if (experimental) AppError.Unsupported else AppError.NotFound(tag)
            409 -> AppError.Conflict(tag, message)
            501 -> AppError.Unsupported
            503 -> AppError.Unavailable
            400 -> AppError.InvalidRequest(null, message)
            else -> AppError.Server(tag, message, status)
        }
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
