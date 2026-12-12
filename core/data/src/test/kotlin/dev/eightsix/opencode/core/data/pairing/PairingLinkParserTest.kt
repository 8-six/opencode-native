package dev.eightsix.opencode.core.data.pairing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class PairingLinkParserTest {
    @Test
    fun parsesJsonPayload() {
        val p =
            PairingLinkParser
                .parse("""{"code":"abc123","urls":["http://192.168.1.5:4096/x?y=1","https://t.example.com"],"name":" Laptop "}""")!!
        assertEquals("abc123", p.code)
        assertEquals(listOf("http://192.168.1.5:4096", "https://t.example.com"), p.urls)
        assertEquals("Laptop", p.name)
    }

    @Test
    fun parsesWebLinkWithBase64Fragment() {
        val json = """{"code":"zzz","urls":["http://10.0.0.2:4096"]}"""
        val fragment = Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray())
        val p = PairingLinkParser.parse("https://opencode.ai/pair#$fragment")!!
        assertEquals("zzz", p.code)
        assertEquals(listOf("http://10.0.0.2:4096"), p.urls)
    }

    @Test
    fun parsesAppSchemes() {
        val a =
            PairingLinkParser
                .parse("opencode-native://pair?code=c1&url=http%3A%2F%2F10.0.0.2%3A4096&url=https%3A%2F%2Fr.example.com&name=Dev%20Box")!!
        assertEquals("c1", a.code)
        assertEquals(2, a.urls.size)
        assertEquals("Dev Box", a.name)
        assertEquals("c2", PairingLinkParser.parse("opencode://pair?code=c2&url=http://h:1")!!.code)
    }

    @Test
    fun parsesBareConnectLink() {
        val p = PairingLinkParser.parse("see http://192.168.0.9:4096/auth/connect/AbC-9_ ok")!!
        assertEquals("AbC-9_", p.code)
        assertEquals(listOf("http://192.168.0.9:4096"), p.urls)
    }

    @Test
    fun joinsTerminalWrappedLinks() {
        val wrapped = "Pair with:\n  https://opencode.ai/pair#eyJjb2RlIjoiYWJjIiwidXJscyI6WyJodHRwOi8vMTAuMC4wLjI6NDA5NiJd\n  fQ"
        val joined = PairingLinkParser.unwrap(wrapped)
        assertEquals(1, joined.lines().count { it.contains("opencode.ai") })
        val full =
            Base64.getUrlEncoder().withoutPadding().encodeToString("""{"code":"abc","urls":["http://10.0.0.2:4096"]}""".toByteArray())
        val cut = full.length / 2
        val text = "Scan or open:\n  https://opencode.ai/pair#" + full.substring(0, cut) + "\n  " + full.substring(cut) + "\n"
        assertEquals("abc", PairingLinkParser.parse(text)!!.code)
    }

    @Test
    fun dropsLoopbackWhenOthersExist() {
        val p =
            PairingLinkParser
                .parse("""{"code":"c","urls":["http://127.0.0.1:4096","http://localhost:4096","http://192.168.1.2:4096"]}""")!!
        assertEquals(listOf("http://192.168.1.2:4096"), p.urls)
        val only = PairingLinkParser.parse("""{"code":"c","urls":["http://localhost:4096"]}""")!!
        assertEquals(listOf("http://localhost:4096"), only.urls)
    }

    @Test
    fun rejectsGarbage() {
        assertNull(PairingLinkParser.parse("hello world"))
        assertNull(PairingLinkParser.parse("""{"code":"","urls":["http://a"]}"""))
        assertNull(PairingLinkParser.parse("""{"code":"x","urls":[]}"""))
    }

    @Test
    fun classifiesAddresses() {
        assertEquals(AddressKind.Lan, PairingLinkParser.kind("http://192.168.1.2:4096"))
        assertEquals(AddressKind.Lan, PairingLinkParser.kind("http://100.100.1.1:4096"))
        assertEquals(AddressKind.Lan, PairingLinkParser.kind("https://box.tail1234.ts.net"))
        assertEquals(AddressKind.Remote, PairingLinkParser.kind("https://abc.tunnel.example.com"))
    }

    @Test
    fun omitsDefaultPorts() {
        assertEquals("https://a.example.com", PairingLinkParser.normalizeOrigin("https://a.example.com:443/path"))
        assertEquals("http://a.example.com:8080", PairingLinkParser.normalizeOrigin("http://user:pw@a.example.com:8080/x"))
    }
}
