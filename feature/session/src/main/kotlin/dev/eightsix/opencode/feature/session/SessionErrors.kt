package dev.eightsix.opencode.feature.session

import android.content.ClipData
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.model.StructuredError
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcErrorCard
import kotlinx.coroutines.launch

/** What the card offers for an error type, besides Copy. */
internal enum class ErrorFix { SwitchModel, Retry, Providers, None }

/** A readable title and the fix for a known provider error type; null for types we do not know. */
internal data class ErrorInfo(
    val title: Int,
    val fix: ErrorFix,
)

internal fun errorInfo(type: String?): ErrorInfo? =
    when (type?.lowercase()) {
        "provider.free-limit" -> {
            ErrorInfo(R.string.session_error_free_limit, ErrorFix.SwitchModel)
        }

        "provider.go-limit", "provider.chatgpt-limit", "provider.chatgpt-workspace-limit" -> {
            ErrorInfo(R.string.session_error_usage_limit, ErrorFix.SwitchModel)
        }

        "provider.budget-limit", "provider.model-budget-limit" -> {
            ErrorInfo(R.string.session_error_budget, ErrorFix.SwitchModel)
        }

        "provider.quota" -> {
            ErrorInfo(R.string.session_error_quota, ErrorFix.SwitchModel)
        }

        "provider.go-access" -> {
            ErrorInfo(R.string.session_error_no_access, ErrorFix.SwitchModel)
        }

        "provider.no-route" -> {
            ErrorInfo(R.string.session_error_no_route, ErrorFix.SwitchModel)
        }

        "provider.unsupported-operation" -> {
            ErrorInfo(R.string.session_error_unsupported, ErrorFix.SwitchModel)
        }

        "provider.rate-limit" -> {
            ErrorInfo(R.string.session_error_rate_limit, ErrorFix.Retry)
        }

        "provider.timeout" -> {
            ErrorInfo(R.string.session_error_timeout, ErrorFix.Retry)
        }

        "provider.connect" -> {
            ErrorInfo(R.string.session_error_connect, ErrorFix.Retry)
        }

        "provider.transport" -> {
            ErrorInfo(R.string.session_error_transport, ErrorFix.Retry)
        }

        "provider.internal", "provider.error" -> {
            ErrorInfo(R.string.session_error_provider, ErrorFix.Retry)
        }

        "provider.auth" -> {
            ErrorInfo(R.string.session_error_auth, ErrorFix.Providers)
        }

        "provider.content-filter" -> {
            ErrorInfo(R.string.session_error_content_filter, ErrorFix.None)
        }

        "provider.invalid-request" -> {
            ErrorInfo(R.string.session_error_invalid_request, ErrorFix.None)
        }

        "provider.invalid-output" -> {
            ErrorInfo(R.string.session_error_invalid_output, ErrorFix.None)
        }

        else -> {
            null
        }
    }

/**
 * An error in the transcript: a readable title for known types (unknown types show only the message), the fix that
 * fits the type and Copy. [retryId] is the message whose prompt Retry sends again.
 */
@Composable
internal fun SessionErrorCard(
    error: StructuredError?,
    fallback: String,
    retryId: String,
    modifier: Modifier = Modifier,
) {
    val actions = LocalMessageActions.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val info = errorInfo(error?.type)
    val message = error?.message?.takeIf { it.isNotBlank() } ?: fallback
    val copyLabel = stringResource(R.string.session_error_copy)
    val colors =
        ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.12f),
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    OcErrorCard(message, modifier, info?.let { stringResource(it.title) }) {
        val start = Modifier
        when (info?.fix) {
            ErrorFix.SwitchModel -> {
                OcButton(actions.onSwitchModel, start, colors = colors) { Text(stringResource(R.string.session_error_switch_model)) }
            }

            ErrorFix.Retry -> {
                OcButton({ actions.onRetry(retryId) }, start, enabled = !actions.busy, colors = colors) {
                    Text(stringResource(R.string.message_retry))
                }
            }

            ErrorFix.Providers -> {
                OcButton(actions.onOpenProviders, start, colors = colors) { Text(stringResource(R.string.session_error_providers)) }
            }

            else -> {
                Unit
            }
        }
        OcButton(
            {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(copyLabel, message)))
                }
            },
            start,
            colors = colors,
        ) { Text(stringResource(R.string.session_error_copy)) }
    }
}
