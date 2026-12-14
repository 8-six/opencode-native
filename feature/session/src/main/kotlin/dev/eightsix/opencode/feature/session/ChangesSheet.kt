package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.FileDiff
import dev.eightsix.opencode.core.ui.OcEmptyState
import dev.eightsix.opencode.core.ui.OcIcon

/** The status colors of a changed file, as in a code editor's Git panel. */
internal data class ChangeStyle(
    val letter: String,
    val color: Color,
)

@Composable
internal fun changeStyle(status: String): ChangeStyle {
    val dark = isSystemInDarkTheme()
    return when (status.lowercase()) {
        "added", "new", "untracked" -> ChangeStyle("A", if (dark) Color(0xFF7FD48B) else Color(0xFF1B7F3A))
        "deleted", "removed" -> ChangeStyle("D", if (dark) Color(0xFFFF8A80) else Color(0xFFC62828))
        "renamed" -> ChangeStyle("R", if (dark) Color(0xFF8AB4F8) else Color(0xFF1A5FB4))
        else -> ChangeStyle("M", if (dark) Color(0xFFE5C07B) else Color(0xFF9A6700))
    }
}

/** Full-screen list of the files the session changed, like the Git panel of a code editor: a summary, grouped files, inline patches. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangesSheet(
    diffs: List<FileDiff>,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(stringResource(R.string.changes_title))
                            if (diffs.isNotEmpty()) {
                                Text(
                                    pluralStr(diffs.size) + "  +" + diffs.sumOf { it.additions } + "  −" + diffs.sumOf { it.deletions },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            OcIcon(OcIcons.Close, stringResource(dev.eightsix.opencode.core.ui.R.string.action_dismiss))
                        }
                    },
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { padding ->
            if (diffs.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    OcEmptyState(OcIcons.Difference, stringResource(R.string.changes_empty))
                }
            } else {
                val groups = diffs.groupBy { changeStyle(it.status).letter }.toSortedMap(compareBy { "MADR".indexOf(it) })
                LazyColumn(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    groups.forEach { (letter, files) ->
                        item(key = "g$letter") {
                            val style = changeStyle(files.first().status)
                            Text(
                                groupTitle(letter) + " · " + files.size,
                                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = style.color,
                            )
                        }
                        items(files, key = { it.file }) { DiffRow(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun pluralStr(n: Int) = pluralStringResource(R.plurals.changes_files, n, n)

@Composable
private fun groupTitle(letter: String) =
    stringResource(
        when (letter) {
            "A" -> R.string.changes_added
            "D" -> R.string.changes_deleted
            "R" -> R.string.changes_renamed
            else -> R.string.changes_modified
        },
    )

@Composable
private fun DiffRow(diff: FileDiff) {
    var open by rememberSaveable(diff.file) { mutableStateOf(false) }
    val style = changeStyle(diff.status)
    val name = diff.file.substringAfterLast('/')
    val dir = diff.file.substringBeforeLast('/', "")
    Column {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                style.letter,
                Modifier.width(16.dp),
                style = MaterialTheme.typography.labelLarge,
                color = style.color,
                fontWeight = FontWeight.Bold,
            )
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, color = style.color)
                if (dir.isNotEmpty()) {
                    Text(
                        dir,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
            }
            if (diff.additions >
                0
            ) {
                Text("+" + diff.additions, style = MaterialTheme.typography.labelMedium, color = changeStyle("added").color)
            }
            if (diff.deletions >
                0
            ) {
                Text("−" + diff.deletions, style = MaterialTheme.typography.labelMedium, color = changeStyle("deleted").color)
            }
            OcIcon(if (open) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(18.dp))
        }
        if (open) Patch(diff.patch)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
}

private data class PatchLine(
    val old: Int?,
    val new: Int?,
    val text: String,
    val kind: Char,
)

private fun parsePatch(patch: String): List<PatchLine> {
    var o = 0
    var n = 0
    val out = mutableListOf<PatchLine>()
    for (line in patch.lines()) {
        when {
            line.startsWith("@@") -> {
                val m = Regex("""@@ -(\d+)(?:,\d+)? \+(\d+)""").find(line)
                o = m?.groupValues?.get(1)?.toIntOrNull() ?: 0
                n = m?.groupValues?.get(2)?.toIntOrNull() ?: 0
                out += PatchLine(null, null, line, '@')
            }

            line.startsWith("+++") || line.startsWith("---") || line.startsWith("diff ") || line.startsWith("index ") -> {
                Unit
            }

            line.startsWith("+") -> {
                out += PatchLine(null, n++, line.drop(1), '+')
            }

            line.startsWith("-") -> {
                out += PatchLine(o++, null, line.drop(1), '-')
            }

            else -> {
                out += PatchLine(o++, n++, line.drop(1.coerceAtMost(line.length)), ' ')
            }
        }
    }
    return out
}

@Composable
private fun Patch(patch: String) {
    val lines = androidx.compose.runtime.remember(patch) { parsePatch(patch) }
    val dark = isSystemInDarkTheme()
    val addBg = if (dark) Color(0x332E7D32) else Color(0x332E7D32)
    val delBg = if (dark) Color(0x33C62828) else Color(0x22C62828)
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.horizontalScroll(rememberScrollState()).width(IntrinsicSize.Max)) {
            lines.forEach { l ->
                val bg =
                    when (l.kind) {
                        '+' -> addBg
                        '-' -> delBg
                        '@' -> MaterialTheme.colorScheme.surfaceContainerHigh
                        else -> Color.Transparent
                    }
                Row(Modifier.fillMaxWidth().background(bg)) {
                    Gutter(l.old)
                    Gutter(l.new)
                    Text(
                        (if (l.kind == '+' || l.kind == '-') l.kind.toString() else " ") + if (l.kind == '@') l.text else " " + l.text,
                        Modifier.padding(end = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        softWrap = false,
                        color =
                            when (l.kind) {
                                '+' -> changeStyle("added").color
                                '-' -> changeStyle("deleted").color
                                '@' -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun Gutter(n: Int?) {
    Text(
        n?.toString().orEmpty(),
        Modifier.width(36.dp).padding(end = 6.dp),
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.outline,
        textAlign = androidx.compose.ui.text.style.TextAlign.End,
    )
}

@Suppress("unused")
private val keepShape = RoundedCornerShape(0.dp)
