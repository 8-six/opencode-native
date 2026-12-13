package dev.eightsix.opencode.feature.session

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.ui.OcIcon

/** Pinned above the composer while sub-agents or background commands run. Tap to list them. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActivityDock(
    jobs: List<JobRow>,
    onCancel: (JobRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (jobs.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val agents = jobs.count { it.kind == "subagent" }
    val commands = jobs.count { it.kind == "shell" }
    Surface(
        modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().animateContentSize(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column {
            Row(
                Modifier.clickable(role = Role.Button) { open = !open }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LoadingIndicator(Modifier.size(24.dp))
                val parts =
                    listOfNotNull(
                        agents.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.dock_agents, it, it) },
                        commands.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.dock_commands, it, it) },
                        (jobs.size - agents - commands).takeIf { it > 0 }?.let { pluralStringResource(R.plurals.dock_other, it, it) },
                    )
                Text(parts.joinToString(" · "), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                OcIcon(if (open) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(24.dp))
            }
            if (open) {
                jobs.forEach { job ->
                    Row(
                        Modifier.padding(start = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OcIcon(if (job.kind == "subagent") OcIcons.AccountTree else OcIcons.Terminal, null, Modifier.size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(job.title.ifBlank { job.kind }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(job.kind, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onCancel(job) }) {
                            OcIcon(OcIcons.Close, stringResource(R.string.job_cancel_named, job.title.ifBlank { job.kind }))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
