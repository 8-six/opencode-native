package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.StructuredError
import dev.eightsix.opencode.core.model.ToolState
import dev.eightsix.opencode.core.ui.OcIcon
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** True when a tool or message was interrupted/aborted by the user or shutdown rather than failing on its own. */
internal fun isInterrupted(
    message: String?,
    type: String? = null,
    metadata: JsonObject? = null,
): Boolean {
    (metadata?.get("interrupted") as? JsonPrimitive)?.booleanOrNull?.let { if (it) return true }
    val text = message.orEmpty().lowercase()
    if (text.contains("interrupt") || text.contains("abort")) return true
    val kind = type.orEmpty().lowercase()
    return kind.contains("interrupt") || kind.contains("abort")
}

internal fun isInterrupted(state: ToolState): Boolean =
    state is ToolState.Error &&
        isInterrupted(
            message = state.error.message,
            type = state.error.type,
            metadata = state.metadata,
        )

internal fun isInterrupted(error: StructuredError): Boolean = isInterrupted(message = error.message, type = error.type)

/** "Session interrupted" between two rules, matching the compacted-context divider. */
@Composable
fun SessionInterruptedDivider(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(Modifier.weight(1f))
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = CircleShape,
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OcIcon(OcIcons.Pause, null, Modifier.size(16.dp))
                Text(
                    stringResource(R.string.session_interrupted),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(Modifier.weight(1f))
    }
}
