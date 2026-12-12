package dev.eightsix.opencode.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.eightsix.opencode.core.common.AppError

/** Short relative time such as `now`, `5m`, `3h`, `2d`. */
@Composable
fun relativeTime(
    epochMs: Long,
    now: Long = System.currentTimeMillis(),
): String {
    val minutes = ((now - epochMs) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> stringResource(R.string.time_now)
        minutes < 60 -> stringResource(R.string.time_minutes, minutes.toInt())
        minutes < 60 * 24 -> stringResource(R.string.time_hours, (minutes / 60).toInt())
        else -> stringResource(R.string.time_days, (minutes / (60 * 24)).toInt())
    }
}

/** User-facing text for an [AppError] (02 §5). Never shows raw server text for transport failures. */
@Composable
fun AppError.userMessage(): String =
    when (this) {
        is AppError.Network -> stringResource(R.string.error_network)
        AppError.Unauthorized -> stringResource(R.string.error_unauthorized)
        is AppError.Forbidden -> stringResource(R.string.error_forbidden)
        is AppError.NotFound -> stringResource(R.string.error_not_found)
        is AppError.Conflict -> stringResource(R.string.error_conflict)
        AppError.Unavailable -> stringResource(R.string.error_unavailable)
        is AppError.InvalidRequest -> message ?: stringResource(R.string.error_invalid)
        is AppError.Provider -> message ?: stringResource(R.string.error_provider)
        is AppError.Server -> message ?: stringResource(R.string.error_generic)
        AppError.Unsupported -> stringResource(R.string.error_generic)
    }
