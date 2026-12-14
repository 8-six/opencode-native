package dev.eightsix.opencode.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a language needs for the one-pass lexer: comment markers, string quotes, keywords. */
class Lang(
    val line: List<String>,
    val block: Pair<String, String>? = null,
    val quotes: String = "\"'",
    val multiline: String = "",
    val keywords: Set<String> = emptySet(),
    val tags: Boolean = false,
    val caseInsensitive: Boolean = false,
)

private fun words(s: String) = s.split(' ').filter { it.isNotEmpty() }.toSet()

private val C_KEYWORDS =
    words(
        "abstract as async await break case catch class const constructor continue data default " +
            "defer delete do else enum export extends  " +
            "extern false final finally for fn fun func function get if impl implements import in " +
            "inline interface internal is lateinit let  " +
            "match mod module mut namespace new null nil object of open operator override package private protected pub public readonly " +
            "return sealed self set static struct super suspend switch this throw throws trait true try " +
            "type typealias typeof union unsafe  " +
            "use val var void volatile when where while with yield undefined None",
    )
private val PY_KEYWORDS =
    words(
        "and as assert async await break class continue def del elif else except False finally for from global if import in is lambda " +
            "None nonlocal not or pass raise return True try while with yield self cls end do then fi " +
            "done esac elsif unless begin rescue  " +
            "module require local export function echo exit set unset",
    )
private val SQL_KEYWORDS =
    words(
        "select from where insert into values update set delete create table alter drop index join left right inner outer on group by " +
            "order having limit offset and or not null is in as distinct union all primary key foreign references default unique",
    )

private val C_LIKE = Lang(listOf("//"), "/*" to "*/", "\"'", "`", C_KEYWORDS)
private val HASH = Lang(listOf("#"), null, "\"'", "", PY_KEYWORDS)
private val PYTHON = Lang(listOf("#"), null, "\"'", "\"\"\"'''", PY_KEYWORDS)
private val JSON = Lang(emptyList(), null, "\"", "", words("true false null"))
private val CSS = Lang(emptyList(), "/*" to "*/", "\"'", "", emptySet())
private val MARKUP = Lang(emptyList(), "<!--" to "-->", "\"'", "", emptySet(), tags = true)
private val SQL = Lang(listOf("--"), "/*" to "*/", "'\"", "", SQL_KEYWORDS, caseInsensitive = true)
private val LUA =
    Lang(
        listOf("--"),
        "--[[" to "]]",
        "\"'",
        keywords = words("and break do else elseif end false for function goto if in local nil not or repeat return then true until while"),
    )

private val BY_EXT =
    mapOf(
        "kt" to C_LIKE,
        "kts" to C_LIKE,
        "java" to C_LIKE,
        "js" to C_LIKE,
        "jsx" to C_LIKE,
        "mjs" to C_LIKE,
        "cjs" to C_LIKE,
        "ts" to C_LIKE,
        "tsx" to C_LIKE,
        "c" to C_LIKE,
        "h" to C_LIKE,
        "cc" to C_LIKE,
        "cpp" to C_LIKE,
        "hpp" to C_LIKE,
        "rs" to C_LIKE,
        "go" to C_LIKE,
        "swift" to C_LIKE,
        "cs" to C_LIKE,
        "dart" to C_LIKE,
        "php" to C_LIKE,
        "scala" to C_LIKE,
        "gradle" to C_LIKE,
        "py" to PYTHON,
        "rb" to HASH,
        "sh" to HASH,
        "bash" to HASH,
        "zsh" to HASH,
        "fish" to HASH,
        "yml" to HASH,
        "yaml" to HASH,
        "toml" to HASH,
        "conf" to HASH,
        "ini" to HASH,
        "env" to HASH,
        "mk" to HASH,
        "dockerfile" to HASH,
        "properties" to HASH,
        "gitignore" to HASH,
        "dockerignore" to HASH,
        "lua" to LUA,
        "json" to JSON,
        "jsonc" to C_LIKE,
        "css" to CSS,
        "scss" to C_LIKE,
        "html" to MARKUP,
        "xml" to MARKUP,
        "svg" to MARKUP,
        "sql" to SQL,
    )

private val ALIASES =
    mapOf(
        "javascript" to "js",
        "typescript" to "ts",
        "python" to "py",
        "kotlin" to "kt",
        "shell" to "sh",
        "console" to "sh",
        "ruby" to "rb",
        "rust" to "rs",
        "golang" to "go",
        "yaml" to "yml",
        "csharp" to "cs",
        "c++" to "cpp",
        "objc" to "c",
        "zig" to "c",
    )

object Syntax {
    /** A language for a code fence name (kotlin, ts) or a file name or path (Main.kt); null when there is none worth colouring. */
    fun language(nameOrPath: String?): Lang? {
        val raw = nameOrPath?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        val file = raw.substringAfterLast('/')
        val key = if (file.startsWith(".") && file.count { it == '.' } == 1) file.drop(1) else file.substringAfterLast('.')
        return BY_EXT[ALIASES[key] ?: key]
    }
}

class SyntaxColors(
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val function: Color,
    val type: Color,
    val tag: Color,
)

val DarkSyntax =
    SyntaxColors(
        Color(0xFFC792EA),
        Color(0xFFA5D6A7),
        Color(0xFF7F8C8D),
        Color(0xFFF2A65A),
        Color(0xFF82AAFF),
        Color(0xFFFFCB6B),
        Color(0xFFF07178),
    )
val LightSyntax =
    SyntaxColors(
        Color(0xFF7B3FA0),
        Color(0xFF2E7D32),
        Color(0xFF7A8689),
        Color(0xFFB45309),
        Color(0xFF1D4ED8),
        Color(0xFF8A5A00),
        Color(0xFFC0392B),
    )

private const val MAX_CHARS = 60_000

/** One pass over [text]; only coloured tokens get a span, so plain code costs almost nothing. */
fun highlight(
    text: String,
    lang: Lang?,
    colors: SyntaxColors,
): AnnotatedString {
    if (lang == null) return AnnotatedString(text)
    val keyword = SpanStyle(color = colors.keyword)
    val string = SpanStyle(color = colors.string)
    val comment = SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic)
    val number = SpanStyle(color = colors.number)
    val function = SpanStyle(color = colors.function)
    val type = SpanStyle(color = colors.type)
    val tag = SpanStyle(color = colors.tag)
    return buildAnnotatedString {
        append(text)
        // shortcut: colour the first 60k characters to bound work; raise the limit when highlighting becomes incremental.
        val n = minOf(text.length, MAX_CHARS)
        var i = 0
        while (i < n) {
            val c = text[i]
            when {
                lang.block != null && text.startsWith(lang.block.first, i) -> {
                    val end =
                        text.indexOf(lang.block.second, i + lang.block.first.length).let {
                            if (it < 0) n else minOf(n, it + lang.block.second.length)
                        }
                    addStyle(comment, i, end)
                    i = end
                }

                lang.line.any { text.startsWith(it, i) } -> {
                    val end = text.indexOf('\n', i).let { if (it < 0) n else minOf(n, it) }
                    addStyle(comment, i, end)
                    i = end
                }

                c in lang.quotes || c in lang.multiline -> {
                    val triple = c in lang.multiline && text.startsWith("" + c + c + c, i)
                    val open = if (triple) 3 else 1
                    var j = i + open
                    val spans = c in lang.multiline && (triple || c == '`')
                    while (j < n) {
                        val d = text[j]
                        if (d == '\\') {
                            j += 2
                            continue
                        }
                        if (triple && text.startsWith("" + c + c + c, j)) {
                            j += 3
                            break
                        }
                        if (!triple && d == c) {
                            j++
                            break
                        }
                        if (d == '\n' && !spans) break
                        j++
                    }
                    val end = minOf(j, n)
                    addStyle(string, i, end)
                    i = end
                }

                lang.tags && c == '<' -> {
                    var j = i + 1
                    if (j < n && (text[j] == '/' || text[j].isLetter())) {
                        if (text[j] == '/') j++
                        val start = j
                        while (j < n && (text[j].isLetterOrDigit() || text[j] == '-' || text[j] == ':')) j++
                        addStyle(tag, start, j)
                    }
                    i = maxOf(j, i + 1)
                }

                c.isDigit() -> {
                    var j = i + 1
                    while (j < n && (text[j].isLetterOrDigit() || text[j] == '.' || text[j] == '_')) j++
                    addStyle(number, i, j)
                    i = j
                }

                c.isLetter() || c == '_' || c == '$' -> {
                    var j = i + 1
                    while (j < n && (text[j].isLetterOrDigit() || text[j] == '_' || text[j] == '$')) j++
                    val word = text.substring(i, j)
                    when {
                        (if (lang.caseInsensitive) word.lowercase() else word) in lang.keywords -> addStyle(keyword, i, j)
                        j < n && text[j] == '(' -> addStyle(function, i, j)
                        c.isUpperCase() && word.length > 1 -> addStyle(type, i, j)
                    }
                    i = j
                }

                else -> {
                    i++
                }
            }
        }
    }
}

/** Highlight old and new sides separately, preserving multiline context within each diff hunk. */
fun highlightDiff(
    lines: List<Pair<Char, String>>,
    lang: Lang?,
    colors: SyntaxColors,
): List<AnnotatedString> {
    val result = lines.map { AnnotatedString(it.second) }.toMutableList()
    var start = 0
    while (start < lines.size) {
        if (lines[start].first == '@') {
            start++
            continue
        }
        val end = (start until lines.size).firstOrNull { lines[it].first == '@' } ?: lines.size
        for (old in listOf(true, false)) {
            val source = StringBuilder()
            val positions = mutableListOf<Triple<Int, Int, Int>>()
            for (index in start until end) {
                val (kind, text) = lines[index]
                if ((old && kind == '+') || (!old && kind == '-')) continue
                val offset = source.length
                source.append(text).append('\n')
                if ((old && kind == '-') || (!old && kind != '-')) positions.add(Triple(index, offset, offset + text.length))
            }
            val highlighted = highlight(source.toString(), lang, colors)
            for ((index, from, to) in positions) result[index] = highlighted.subSequence(from, to)
        }
        start = end
    }
    return result
}

/** The active app theme, which can differ from the Android system theme. */
@Composable
fun isDarkSyntaxTheme(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/** Highlights on the composition thread; use for short snippets (tool output, diff lines, code fences). */
@Composable
fun rememberHighlighted(
    text: String,
    lang: Lang?,
): AnnotatedString {
    val colors = if (isDarkSyntaxTheme()) DarkSyntax else LightSyntax
    return remember(text, lang, colors) { highlight(text, lang, colors) }
}

/** Highlights off the main thread for whole files; shows plain text until it is ready. */
@Composable
fun rememberHighlightedAsync(
    text: String,
    lang: Lang?,
): State<AnnotatedString> {
    val colors = if (isDarkSyntaxTheme()) DarkSyntax else LightSyntax
    return produceState(AnnotatedString(text), text, lang, colors) {
        value = AnnotatedString(text)
        value = if (lang == null) AnnotatedString(text) else withContext(Dispatchers.Default) { highlight(text, lang, colors) }
    }
}
