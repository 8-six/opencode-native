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
