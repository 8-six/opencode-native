package dev.eightsix.opencode.core.data.session

/** Parsing of `/command args` composer input (06 §4). */
object SlashCommands {
    /** `/name rest` → (name, rest); null when [text] isn't a slash command. */
    fun parse(text: String): Pair<String, String>? {
        val t = text.trimStart()
        if (!t.startsWith("/") || t.length < 2 || t[1].isWhitespace()) return null
        val name = t.drop(1).takeWhile { !it.isWhitespace() }
        return name to t.drop(1 + name.length).trim()
    }

    /** The partial command name being typed (`/re` → `re`), or null once arguments start or it isn't a command. */
    fun query(text: String): String? = if (text.startsWith("/") && text.none { it.isWhitespace() }) text.drop(1) else null
}

/** `@path` file mentions in composer input (06 §4). */
object Mentions {
    private val tail = Regex("(?:^|\\s)@(\\S*)$")

    /** The partial path after the trailing `@`, or null when the cursor isn't on a mention. */
    fun query(text: String): String? = tail.find(text)?.groupValues?.get(1)

    /** Replaces the trailing mention with `@path `. */
    fun insert(
        text: String,
        path: String,
    ): String = tail.find(text)?.let { text.substring(0, it.range.last + 1 - (it.groupValues[1].length + 1)) + "@" + path + " " } ?: text
}
