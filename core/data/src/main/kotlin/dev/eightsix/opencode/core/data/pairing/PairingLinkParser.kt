package dev.eightsix.opencode.core.data.pairing

import dev.eightsix.opencode.core.model.OcJson
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Base64

/** Decoded pairing payload (04 §3.1). Never log [code]. */
data class PairingPayload(
    val code: String,
    val urls: List<String>,
    val name: String?,
) {
    override fun toString() = "PairingPayload(urls=$urls, name=$name)"
}

enum class AddressKind { Lan, Remote }

@Serializable
private data class PairJson(
    val code: String? = null,
    val urls: List<String> = emptyList(),
    val name: String? = null,
)

/** Parses every pairing format the server and desktop app produce, from QR content or pasted text. */
object PairingLinkParser {
    private val jsonRegex = Regex("""\{[^{}]*"code"[^{}]*\}""")
    private val webRegex = Regex("""https://opencode\.ai/pair#([A-Za-z0-9_\-=]+)""")
    private val schemeRegex = Regex("""opencode(?:-native)?://pair\?[^\s"'<>]+""")
    private val connectRegex = Regex("""https?://[^\s"'<>]+/auth/connect/([A-Za-z0-9_\-]+)""")
    private val urlSafe = Regex("""^[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+$""")

    fun parse(raw: String): PairingPayload? {
        val text = unwrap(raw.trim())
        webRegex.find(text)?.let { m -> fromBase64(m.groupValues[1])?.let { return it } }
        schemeRegex.find(text)?.let { m -> fromScheme(m.value)?.let { return it } }
        jsonRegex.find(text)?.let { m -> fromJson(m.value)?.let { return it } }
        connectRegex.find(text)?.let { m ->
            val origin = normalizeOrigin(m.value.substringBefore("/auth/connect/")) ?: return null
            return PairingPayload(m.groupValues[1], listOf(origin), null)
        }
        return null
    }

    /** Joins lines of a URL that a terminal wrapped (continuation lines start with indentation). */
    fun unwrap(text: String): String {
        val out = StringBuilder()
        var last = ""
        text.lines().forEachIndexed { i, line ->
            val trimmed = line.trim()
            val continues =
                i > 0 && line.firstOrNull()?.isWhitespace() == true && trimmed.isNotEmpty() && urlSafe.matches(trimmed) &&
                    last.contains("://") && last.substringAfterLast("://").none { it.isWhitespace() }
            if (continues) {
                out.append(trimmed)
                last += trimmed
            } else {
                if (i > 0) out.append('\n')
                out.append(line)
                last = line.trim()
            }
        }
        return out.toString()
    }

    private fun fromBase64(encoded: String): PairingPayload? =
        runCatching { String(Base64.getUrlDecoder().decode(encoded), Charsets.UTF_8) }.getOrNull()?.let(::fromJson)

    private fun fromJson(json: String): PairingPayload? {
        val parsed = runCatching { OcJson.decodeFromString<PairJson>(json) }.getOrNull() ?: return null
        return build(parsed.code, parsed.urls, parsed.name)
    }

    private fun fromScheme(link: String): PairingPayload? {
        val params =
            link.substringAfter('?').split('&').mapNotNull { pair ->
                val key = pair.substringBefore('=')
                val value = pair.substringAfter('=', "")
                if (key.isEmpty()) null else key to java.net.URLDecoder.decode(value, "UTF-8")
            }
        return build(
            params.firstOrNull { it.first == "code" }?.second,
            params.filter { it.first == "url" }.map { it.second },
            params.firstOrNull { it.first == "name" }?.second,
        )
    }

    private fun build(
        code: String?,
        urls: List<String>,
        name: String?,
    ): PairingPayload? {
        if (code.isNullOrBlank()) return null
        val origins = urls.mapNotNull(::normalizeOrigin).distinct()
        if (origins.isEmpty()) return null
        val nonLoopback = origins.filterNot(::isLoopback)
        return PairingPayload(code.trim(), nonLoopback.ifEmpty { origins }, name?.trim()?.takeIf { it.isNotEmpty() })
    }

    /** Reduces a URL to scheme + host + non-default port (no path, query or credentials). */
    fun normalizeOrigin(raw: String): String? {
        val url = raw.trim().toHttpUrlOrNull() ?: return null
        val host = if (':' in url.host) "[${url.host}]" else url.host
        val defaultPort = if (url.scheme == "https") 443 else 80
        return url.scheme + "://" + host + if (url.port != defaultPort) ":${url.port}" else ""
    }

    fun isLoopback(origin: String): Boolean {
        val host = origin.toHttpUrlOrNull()?.host ?: return false
        return host == "localhost" || host.startsWith("127.") || host == "::1"
    }

    fun kind(origin: String): AddressKind {
        val url = origin.toHttpUrlOrNull() ?: return AddressKind.Remote
        val host = url.host
        val lan =
            host.endsWith(".local") || host.endsWith(".ts.net") || isPrivateIpv4(host) || host == "localhost" ||
                (url.scheme == "http" && !host.contains('.'))
        return if (lan) AddressKind.Lan else AddressKind.Remote
    }

    fun isPrivateIpv4(host: String): Boolean {
        val p = host.split('.').mapNotNull { it.toIntOrNull() }
        if (p.size != 4) return false
        return p[0] == 10 || p[0] == 127 || (p[0] == 192 && p[1] == 168) || (p[0] == 172 && p[1] in 16..31) ||
            (p[0] == 169 && p[1] == 254) || (p[0] == 100 && p[1] in 64..127)
    }
}
