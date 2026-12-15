package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Document
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.parser.Parser
import org.commonmark.node.Text as MdText

private val parser: Parser =
    Parser
        .builder()
        .extensions(listOf(StrikethroughExtension.create(), TablesExtension.create(), TaskListItemsExtension.create()))
        .build()

/** Tables scroll sideways when true (Settings > Conversation). */
val LocalScrollWideTables = androidx.compose.runtime.compositionLocalOf { true }

/** Called with a file path found in the text (plain or in backticks); null leaves paths as plain text. */
val LocalPathOpener = androidx.compose.runtime.compositionLocalOf<((String) -> Unit)?> { null }

private val pathRegex =
    Regex(
        "(?<![\\w/.~@:-])(?:~|\\.{1,2})?(?:/[\\w.@+-]+)+\\.\\w{1,8}(?::\\d+)?(?![\\w/])" +
            "|(?<![\\w/.@-])[\\w.@+-]+(?:/[\\w.@+-]+)+\\.\\w{1,8}(?::\\d+)?(?![\\w/])" +
            "|(?<![\\w/.@-])[\\w-]+\\.(?:kt|kts|java|xml|json|md|toml|yml|yaml|rs|ts|tsx|js|py|sh|gradle|txt|sql|html|css|lock|properties)(?::\\d+)?(?![\\w/])",
    )

private fun isPath(s: String): Boolean = pathRegex.matchEntire(s) != null

/** The path without a trailing :line. */
private fun stripLine(raw: String): String =
    if (raw.substringAfterLast(':', "").let { it.isNotEmpty() && it.all(Char::isDigit) }) raw.substringBeforeLast(':') else raw

/** CommonMark renderer for assistant text (10 §8). Headings, lists, quotes, fenced code, inline styles and links. */
@Composable
fun OcMarkdown(
    text: String,
    modifier: Modifier = Modifier,
) {
    val doc = remember(text) { parser.parse(text) }
    val scheme = MaterialTheme.colorScheme
    val typo = MaterialTheme.typography
    val system = androidx.compose.ui.platform.LocalUriHandler.current
    val pending = remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val handler =
        remember(system) {
            object : androidx.compose.ui.platform.UriHandler {
                override fun openUri(uri: String) {
                    if (uri.startsWith("https://", ignoreCase = true)) system.openUri(uri) else pending.value = uri
                }
            }
        }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides handler) {
        Column(
            modifier,
            verticalArrangement =
                androidx.compose.foundation.layout.Arrangement
                    .spacedBy(8.dp),
        ) {
            Blocks(doc, 0, scheme.primary, typo)
        }
    }
    pending.value?.let { url ->
        OcConfirmDialog(
            stringResource(R.string.link_open_title),
            url,
            stringResource(R.string.link_open_confirm),
            onConfirm = {
                pending.value = null
                runCatching { system.openUri(url) }
            },
            onDismiss = { pending.value = null },
        )
    }
}

@Composable
private fun Blocks(
    parent: Node,
    depth: Int,
    link: androidx.compose.ui.graphics.Color,
    typo: androidx.compose.material3.Typography,
) {
    var child = parent.firstChild
    while (child != null) {
        Block(child, depth, link, typo)
        child = child.next
    }
}

@Composable
private fun Block(
    node: Node,
    depth: Int,
    link: androidx.compose.ui.graphics.Color,
    typo: androidx.compose.material3.Typography,
) {
    when (node) {
        is Paragraph -> {
            Text(inline(node, link, MaterialTheme.colorScheme.surfaceContainerHighest, LocalPathOpener.current), style = typo.bodyLarge)
        }

        is Heading -> {
            Text(
                inline(node, link, MaterialTheme.colorScheme.surfaceContainerHighest, LocalPathOpener.current),
                style =
                    when (node.level) {
                        1 -> typo.headlineSmall;
                        2 -> typo.titleLarge;
                        else -> typo.titleMedium
                    },
                fontWeight = FontWeight.SemiBold,
            )
        }

        is FencedCodeBlock -> {
            CodeBlock(node.literal.trimEnd('\n'), node.info)
        }

        is IndentedCodeBlock -> {
            CodeBlock(node.literal.trimEnd('\n'))
        }

        is BlockQuote -> {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement =
                        androidx.compose.foundation.layout.Arrangement
                            .spacedBy(6.dp),
                ) {
                    Blocks(node, depth + 1, link, typo)
                }
            }
        }

        is BulletList, is OrderedList -> {
            Column(
                verticalArrangement =
                    androidx.compose.foundation.layout.Arrangement
                        .spacedBy(4.dp),
            ) {
                var index = (node as? OrderedList)?.markerStartNumber ?: 1
                var item = node.firstChild
                while (item != null) {
                    if (item is ListItem) {
                        val task = item.firstChild as? TaskListItemMarker
                        val marker =
                            when {
                                task != null -> if (task.isChecked) "☑" else "☐"
                                node is OrderedList -> "$index."
                                else -> "•"
                            }
                        index++
                        Row(Modifier.padding(start = (depth * 12).dp)) {
                            Text(marker, style = typo.bodyLarge, modifier = Modifier.padding(end = 8.dp))
                            Column(
                                verticalArrangement =
                                    androidx.compose.foundation.layout.Arrangement
                                        .spacedBy(4.dp),
                            ) {
                                Blocks(item, depth + 1, link, typo)
                            }
                        }
                    }
                    item = item.next
                }
            }
        }

        is TableBlock -> {
            MdTable(node, link, typo)
        }

        else -> {
            Blocks(node, depth, link, typo)
        }
    }
}

/** The narrowest a table column may get before the table scrolls sideways instead. */
private val CellMinWidth = 96.dp

@Composable
private fun MdTable(
    table: TableBlock,
    link: androidx.compose.ui.graphics.Color,
    typo: androidx.compose.material3.Typography,
) {
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val scrolls = LocalScrollWideTables.current
    val opener = LocalPathOpener.current
    val columns = remember(table) { generateSequence(table.firstChild?.firstChild?.firstChild) { it.next }.count().coerceAtLeast(1) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val needed = CellMinWidth * columns
        val scroll = scrolls && needed > maxWidth
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            modifier = if (scroll) Modifier.horizontalScroll(rememberScrollState()).width(needed) else Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth()) {
                var index = 0
                val stripe = MaterialTheme.colorScheme.surfaceContainerHigh
                var section = table.firstChild
                while (section != null) {
                    val header = section is TableHead
                    var row = section.firstChild
                    while (row != null) {
                        val bg =
                            if (header) {
                                stripe
                            } else if (index % 2 == 1) {
                                stripe
                            } else {
                                androidx.compose.ui.graphics.Color.Transparent
                            }
                        if (!header) index++
                        Row(Modifier.background(bg)) {
                            var cell = row.firstChild
                            while (cell != null) {
                                Text(
                                    inline(cell, link, codeBg, opener),
                                    Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    style = typo.bodyMedium,
                                    fontWeight = if (header) FontWeight.SemiBold else null,
                                )
                                cell = cell.next
                            }
                        }
                        row = row.next
                    }
                    section = section.next
                }
            }
        }
    }
}

@Composable
private fun CodeBlock(
    code: String,
    info: String? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            rememberHighlighted(code, Syntax.language(info?.trim()?.substringBefore(' '))),
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(12.dp),
        )
    }
}

private fun inline(
    parent: Node,
    link: androidx.compose.ui.graphics.Color,
    codeBg: androidx.compose.ui.graphics.Color,
    opener: ((String) -> Unit)? = null,
): AnnotatedString = buildAnnotatedString { appendInline(parent, link, codeBg, opener) }

private fun AnnotatedString.Builder.appendInline(
    parent: Node,
    linkColor: androidx.compose.ui.graphics.Color,
    codeBg: androidx.compose.ui.graphics.Color,
    opener: ((String) -> Unit)?,
) {
    var n = parent.firstChild
    while (n != null) {
        when (n) {
            is MdText -> {
                appendWithPaths(n.literal, linkColor, opener)
            }

            is SoftLineBreak -> {
                append(' ')
            }

            is HardLineBreak -> {
                append('\n')
            }

            is Code -> {
                val style = SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.9.em, background = codeBg)
                if (opener != null && isPath(n.literal)) {
                    withLink(pathLink(n.literal, linkColor, opener)) { withStyle(style) { append(n.literal) } }
                } else {
                    withStyle(style) { append(n.literal) }
                }
            }

            is StrongEmphasis -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(n, linkColor, codeBg, opener) }
            }

            is Emphasis -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendInline(n, linkColor, codeBg, opener) }
            }

            is Strikethrough -> {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { appendInline(n, linkColor, codeBg, opener) }
            }

            is Link -> {
                withLink(
                    LinkAnnotation
                        .Url(n.destination, TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))),
                ) { appendInline(n, linkColor, codeBg, opener) }
            }

            else -> {
                appendInline(n, linkColor, codeBg, opener)
            }
        }
        n = n.next
    }
}

private fun pathLink(
    raw: String,
    color: androidx.compose.ui.graphics.Color,
    opener: (String) -> Unit,
): LinkAnnotation =
    LinkAnnotation.Clickable(
        tag = raw,
        styles = TextLinkStyles(SpanStyle(color = color, textDecoration = TextDecoration.Underline)),
        linkInteractionListener = { opener(stripLine(raw)) },
    )

private fun AnnotatedString.Builder.appendWithPaths(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    opener: ((String) -> Unit)?,
) {
    if (opener == null) {
        append(text)
        return
    }
    var last = 0
    for (m in pathRegex.findAll(text)) {
        append(text.substring(last, m.range.first))
        withLink(pathLink(m.value, color, opener)) { append(m.value) }
        last = m.range.last + 1
    }
    append(text.substring(last))
}

@Suppress("unused")
private val keep = Document::class
