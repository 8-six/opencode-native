package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import kotlinx.coroutines.launch

/** The one monospace family for code, terminal and paths outside core/ui. */
fun ocMonoFamily(): FontFamily = FontFamily.Monospace

/** The one monospace style every code surface uses (01 §9). */
@Composable
fun ocCodeStyle(): TextStyle =
    MaterialTheme.typography.bodySmall.copy(
        fontFamily = FontFamily.Monospace,
        lineHeight = MaterialTheme.typography.bodySmall.fontSize * 1.4f,
    )

/** The fixed terminal grid style: mono 12sp over a 16sp line box (01 §3). */
@Composable
fun ocTerminalStyle(): TextStyle = ocCodeStyle().copy(fontSize = 12.sp, lineHeight = 16.sp)

/** Soft diff tints, theme-aware (never the loud errorContainer on a tool card). */
@Composable
fun ocDiffAdded(): Color = if (isDarkSyntaxTheme()) Color(0xFF1E4D2B) else Color(0xFFC6EBCB)

@Composable
fun ocDiffRemoved(): Color = if (isDarkSyntaxTheme()) Color(0xFF5A2328) else Color(0xFFF9D6DA)

/**
 * Monospaced code with syntax highlight, optional line-number gutter, horizontal scroll (or wrap), an optional
 * header with the language and copy action, and optional collapse after [collapseAfter] lines with a "Show all"
 * button. Whole files use off-thread highlighting; short snippets highlight inline.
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
    collapseAfter: Int? = null,
    wrapToggle: Boolean = false,
    fillHeight: Boolean = false,
) {
    val normalized = code.removeSuffix("\n")
    val allLines = normalized.lines()
    val tooLong = collapseAfter != null && allLines.size > collapseAfter
    var expanded by rememberSaveable(normalized, collapseAfter) { mutableStateOf(false) }
    var wrapped by rememberSaveable(normalized) { mutableStateOf(false) }
    val shown = if (tooLong && !expanded) allLines.take(collapseAfter!!).joinToString("\n") else normalized
    val shownLines = shown.lines().size.coerceAtLeast(1)
    val highlighted: AnnotatedString =
        if (lineNumbers) {
            val state = rememberHighlightedAsync(shown, language)
            state.value
        } else {
            rememberHighlighted(shown, language)
        }
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboard.current
    val copyLabel = stringResource(R.string.action_copy)
    Surface(color = container, shape = MaterialTheme.shapes.medium, modifier = modifier) {
        Column(Modifier.fillMaxWidth()) {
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
                if (wrapToggle) {
                    IconButton(onClick = { wrapped = !wrapped }, Modifier.size(32.dp)) {
                        OcIcon(
                            OcIcons.WrapText,
                            stringResource(if (wrapped) R.string.action_no_wrap else R.string.action_wrap),
                            Modifier.size(16.dp),
                        )
                    }
                }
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
                    .then(
                        when {
                            maxHeight != null -> Modifier.heightIn(max = maxHeight).verticalScroll(vScroll)
                            fillHeight -> Modifier.weight(1f).verticalScroll(vScroll)
                            else -> Modifier
                        },
                    ).then(if (wrapped) Modifier else Modifier.horizontalScroll(hScroll))
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            ) {
                if (lineNumbers) {
                    Text(
                        (1..shownLines).joinToString("\n"),
                        Modifier.width(36.dp).padding(end = 12.dp),
                        style = ocCodeStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        softWrap = false,
                    )
                }
                SelectionContainer {
                    Text(highlighted, style = ocCodeStyle(), softWrap = wrapped)
                }
            }
            if (tooLong) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(stringResource(if (expanded) R.string.action_show_less else R.string.action_show_all))
                }
            }
        }
    }
}

/**
 * A unified patch: per-line added/removed tints, an optional old/new line-number gutter, an optional file header,
 * monospaced and highlighted, scrollable both ways. [lines] carry their leading +, -, space or @@ marker; other
 * lines (patch metadata) and @@ hunks render unchanged. Row tints fill at least the viewport width.
 */
@Composable
fun OcDiffView(
    lines: List<String>,
    modifier: Modifier = Modifier,
    language: Lang? = null,
    maxHeight: Dp = 320.dp,
    lineNumbers: List<Pair<Int?, Int?>>? = null,
    header: String? = null,
) {
    val colors = if (isDarkSyntaxTheme()) DarkSyntax else LightSyntax
    val shown =
        remember(lines, language, colors) {
            val parsed =
                lines.map { line ->
                    val kind =
                        when {
                            line.startsWith("@@") -> '@'
                            line.startsWith("+") -> '+'
                            line.startsWith("-") -> '-'
                            line.startsWith(" ") -> ' '
                            else -> 'm'
                        }
                    kind to line
                }
            val lit =
                highlightDiff(
                    parsed.map { (kind, line) ->
                        when (kind) {
                            '+', '-', ' ' -> kind to line.drop(1)
                            '@' -> '@' to line.drop(1)
                            else -> ' ' to line
                        }
                    },
                    language,
                    colors,
                )
            parsed.mapIndexed { i, (kind, line) ->
                val text =
                    buildAnnotatedString {
                        when (kind) {
                            '+', '-', ' ' -> {
                                append(kind)
                                append(' ')
                                lit.getOrNull(i)?.let { append(it) } ?: append(line.drop(1))
                            }

                            else -> {
                                append(line)
                            }
                        }
                    }
                Triple(line, kind, text)
            }
        }
    val add = ocDiffAdded()
    val del = ocDiffRemoved()
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    BoxWithConstraints(modifier) {
        val viewport = maxWidth
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                header?.let {
                    Text(
                        it,
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(
                    Modifier
                        .heightIn(max = maxHeight)
                        .verticalScroll(vScroll)
                        .horizontalScroll(hScroll),
                ) {
                    shown.forEachIndexed { i, (_, kind, text) ->
                        val bg =
                            when (kind) {
                                '+' -> add
                                '-' -> del
                                '@' -> MaterialTheme.colorScheme.surfaceContainerHigh
                                else -> Color.Transparent
                            }
                        Row(
                            Modifier.widthIn(min = viewport).background(bg).padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            lineNumbers?.getOrNull(i)?.let { (old, new) ->
                                Text(
                                    old?.toString().orEmpty(),
                                    Modifier.width(30.dp).padding(end = 6.dp),
                                    style = ocCodeStyle(),
                                    color = MaterialTheme.colorScheme.outline,
                                    textAlign = TextAlign.End,
                                    softWrap = false,
                                )
                                Text(
                                    new?.toString().orEmpty(),
                                    Modifier.width(30.dp).padding(end = 8.dp),
                                    style = ocCodeStyle(),
                                    color = MaterialTheme.colorScheme.outline,
                                    textAlign = TextAlign.End,
                                    softWrap = false,
                                )
                            }
                            Text(
                                text,
                                style = ocCodeStyle(),
                                color = if (kind == '@') MaterialTheme.colorScheme.primary else Color.Unspecified,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
