package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import kotlinx.coroutines.launch

/** The one monospace style every code surface uses (01 §9). */
@Composable
fun ocCodeStyle(): TextStyle =
    MaterialTheme.typography.bodySmall.copy(
        fontFamily = FontFamily.Monospace,
        lineHeight = MaterialTheme.typography.bodySmall.fontSize * 1.4f,
    )

/** Soft diff tints, theme-aware (never the loud errorContainer on a tool card). */
@Composable
fun ocDiffAdded(): Color = if (isDarkSyntaxTheme()) Color(0xFF1E4D2B) else Color(0xFFC6EBCB)

@Composable
fun ocDiffRemoved(): Color = if (isDarkSyntaxTheme()) Color(0xFF5A2328) else Color(0xFFF9D6DA)

/**
 * Monospaced code with syntax highlight, optional line-number gutter, horizontal scroll and an optional header with
 * the language and a copy action. Whole files use off-thread highlighting; short snippets highlight inline.
 */
@Composable
fun OcCodeBlock(
    code: String,
    modifier: Modifier = Modifier,
    language: Lang? = null,
    languageLabel: String? = null,
    lineNumbers: Boolean = false,
    maxHeight: Dp? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
) {
    val highlighted: AnnotatedString =
        if (lineNumbers) {
            val state = rememberHighlightedAsync(code.removeSuffix("\n"), language)
            state.value
        } else {
            rememberHighlighted(code, language)
        }
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboard.current
    val copyLabel = stringResource(R.string.action_copy)
    Surface(color = container, shape = MaterialTheme.shapes.medium, modifier = modifier) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, top = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    languageLabel.orEmpty(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = {
                        scope.launch {
                            clipboard
                                .setClipEntry(
                                    android.content.ClipData
                                        .newPlainText(languageLabel ?: "code", code)
                                        .let {
                                            androidx.compose.ui.platform
                                                .ClipEntry(it)
                                        },
                                )
                        }
                    },
                    Modifier.size(32.dp),
                ) {
                    OcIcon(OcIcons.ContentCopy, copyLabel, Modifier.size(16.dp))
                }
            }
            val vScroll = rememberScrollState()
            val hScroll = rememberScrollState()
            Row(
                Modifier
                    .then(if (maxHeight != null) Modifier.heightIn(max = maxHeight) else Modifier.fillMaxSize())
                    .verticalScroll(vScroll)
                    .horizontalScroll(hScroll)
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            ) {
                if (lineNumbers) {
                    Text(
                        (1..code.lines().size.coerceAtLeast(1)).joinToString("\n"),
                        Modifier.width(36.dp).padding(end = 12.dp),
                        style = ocCodeStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        softWrap = false,
                    )
                }
                SelectionContainer {
                    Text(highlighted, style = ocCodeStyle(), softWrap = false)
                }
            }
        }
    }
}

/**
 * A unified patch: per-line added/removed tints and a symbol gutter, monospaced, highlighted, scrollable both ways.
 * [lines] are the patch lines including their leading +, - or space.
 */
@Composable
fun OcDiffView(
    lines: List<String>,
    modifier: Modifier = Modifier,
    language: Lang? = null,
    maxHeight: Dp = 320.dp,
) {
    val colors = if (isDarkSyntaxTheme()) DarkSyntax else LightSyntax
    val shown =
        remember(lines, language, colors) {
            val lit = highlightDiff(lines.map { (it.firstOrNull() ?: ' ') to it.drop(1) }, language, colors)
            lines.mapIndexed { i, line ->
                Triple(
                    line,
                    line.firstOrNull() ?: ' ',
                    androidx.compose.ui.text.buildAnnotatedString {
                        append(line.take(1))
                        append(' ')
                        lit.getOrNull(i)?.let { append(it) } ?: append(line.drop(1))
                    },
                )
            }
        }
    val add = ocDiffAdded()
    val del = ocDiffRemoved()
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.small, modifier = modifier) {
        Column(
            Modifier
                .heightIn(max = maxHeight)
                .verticalScroll(vScroll)
                .horizontalScroll(hScroll),
        ) {
            shown.forEach { (_, kind, text) ->
                val bg =
                    when (kind) {
                        '+' -> add
                        '-' -> del
                        '@' -> MaterialTheme.colorScheme.surfaceContainerHigh
                        else -> Color.Transparent
                    }
                Text(
                    text,
                    Modifier.fillMaxWidth().background(bg).padding(horizontal = 12.dp, vertical = 2.dp),
                    style = ocCodeStyle(),
                    softWrap = false,
                )
            }
        }
    }
}
