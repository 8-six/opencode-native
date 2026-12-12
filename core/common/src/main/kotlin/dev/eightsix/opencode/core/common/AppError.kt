package dev.eightsix.opencode.core.common

/** Typed failures surfaced to ViewModels (02 §5). Never carries message text or secrets. */
sealed class AppError(
    message: String? = null,
    cause: Throwable? = null,
) : Exception(message, cause) {
    class Network(
        cause: Throwable? = null,
    ) : AppError("network", cause)

    data object Unauthorized : AppError("unauthorized") {
        private fun readResolve(): Any = Unauthorized
    }

    class Forbidden(
        message: String? = null,
    ) : AppError(message)

    class NotFound(
        val kind: String? = null,
    ) : AppError("not found: $kind")

    /** 409, for example `SessionBusy`. */
    class Conflict(
        val tag: String? = null,
        message: String? = null,
    ) : AppError(message)

    data object Unavailable : AppError("unavailable") {
        private fun readResolve(): Any = Unavailable
    }

    class InvalidRequest(
        val field: String? = null,
        message: String? = null,
    ) : AppError(message)

    /** `ProviderRequestError.reason`: authentication | rate_limit | content_filter | invalid_request | overloaded | provider. */
    class Provider(
        val reason: String,
        message: String? = null,
    ) : AppError(message)

    class Server(
        val tag: String?,
        message: String? = null,
        val status: Int? = null,
    ) : AppError(message)

    /** 404/501 on an experimental route: the feature is hidden, not shown as an error. */
    data object Unsupported : AppError("unsupported") {
        private fun readResolve(): Any = Unsupported
    }

    val isSessionBusy: Boolean get() = this is Conflict && tag == "SessionBusyError"
}

sealed interface OcResult<out T> {
    data class Success<T>(
        val value: T,
    ) : OcResult<T>

    data class Failure(
        val error: AppError,
    ) : OcResult<Nothing>
}

inline fun <T, R> OcResult<T>.map(transform: (T) -> R): OcResult<R> =
    when (this) {
        is OcResult.Success -> OcResult.Success(transform(value))
        is OcResult.Failure -> this
    }

inline fun <T> OcResult<T>.onSuccess(block: (T) -> Unit): OcResult<T> {
    if (this is OcResult.Success) block(value)
    return this
}

inline fun <T> OcResult<T>.onFailure(block: (AppError) -> Unit): OcResult<T> {
    if (this is OcResult.Failure) block(error)
    return this
}

fun <T> OcResult<T>.getOrNull(): T? = (this as? OcResult.Success)?.value

/** Runs [block], mapping thrown exceptions to [OcResult.Failure] (cancellation is rethrown). */
suspend inline fun <T> ocResult(crossinline block: suspend () -> T): OcResult<T> =
    try {
        OcResult.Success(block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: AppError) {
        OcResult.Failure(e)
    } catch (e: java.io.IOException) {
        OcResult.Failure(AppError.Network(e))
    }
