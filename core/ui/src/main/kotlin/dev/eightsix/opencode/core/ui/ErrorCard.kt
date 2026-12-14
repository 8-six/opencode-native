package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons

/** A danger card for an error: icon, optional title and the message. */
@Composable
fun OcErrorCard(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.large) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onErrorContainer,
            ) {
                OcIcon(OcIcons.Error, null, Modifier.size(20.dp).padding(top = 2.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (title != null) Text(title, style = MaterialTheme.typography.labelLarge)
                    Text(message, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
