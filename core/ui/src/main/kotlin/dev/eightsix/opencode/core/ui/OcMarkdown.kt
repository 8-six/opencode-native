package dev.eightsix.opencode.core.ui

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

/** CommonMark renderer for assistant text (10 §8). Headings, lists, quotes, fenced code, inline styles and links. */
@Composable
fun OcMarkdown(
    text: String,
    modifier: Modifier = Modifier,
) {
    val doc = remember(text) { parser.parse(text) }
    val scheme = MaterialTheme.colorScheme
    val typo = MaterialTheme.typography
    Column(
        modifier,
        verticalArrangement =
            androidx.compose.foundation.layout.Arrangement
                .spacedBy(8.dp),
    ) {
        Blocks(doc, 0, scheme.primary, typo)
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
            Text(inline(node, link, MaterialTheme.colorScheme.surfaceContainerHighest), style = typo.bodyLarge)
        }

        is Heading -> {
            Text(
                inline(node, link, MaterialTheme.colorScheme.surfaceContainerHighest),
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
            CodeBlock(node.literal.trimEnd('\n'))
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

private val CellWidth = 140.dp

@Composable
private fun MdTable(
    table: TableBlock,
    link: androidx.compose.ui.graphics.Color,
    typo: androidx.compose.material3.Typography,
) {
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.horizontalScroll(rememberScrollState()).padding(8.dp)) {
            var section = table.firstChild
            while (section != null) {
                val header = section is TableHead
                var row = section.firstChild
                while (row != null) {
                    Row {
                        var cell = row.firstChild
                        while (cell != null) {
                            Text(
                                inline(cell, link, codeBg),
                                Modifier.width(CellWidth).padding(horizontal = 6.dp, vertical = 4.dp),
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

@Composable
private fun CodeBlock(code: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            code,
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
): AnnotatedString = buildAnnotatedString { appendInline(parent, link, codeBg) }

private fun AnnotatedString.Builder.appendInline(
    parent: Node,
    linkColor: androidx.compose.ui.graphics.Color,
    codeBg: androidx.compose.ui.graphics.Color,
) {
    var n = parent.firstChild
    while (n != null) {
        when (n) {
            is MdText -> {
                append(n.literal)
            }

            is SoftLineBreak -> {
                append(' ')
            }

            is HardLineBreak -> {
                append('\n')
            }

            is Code -> {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.9.em, background = codeBg)) { append(n.literal) }
            }

            is StrongEmphasis -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(n, linkColor, codeBg) }
            }

            is Emphasis -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendInline(n, linkColor, codeBg) }
            }

            is Strikethrough -> {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { appendInline(n, linkColor, codeBg) }
            }

            is Link -> {
                withLink(
                    LinkAnnotation
                        .Url(n.destination, TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))),
                ) { appendInline(n, linkColor, codeBg) }
            }

            else -> {
                appendInline(n, linkColor, codeBg)
            }
        }
        n = n.next
    }
}

@Suppress("unused")
private val keep = Document::class
