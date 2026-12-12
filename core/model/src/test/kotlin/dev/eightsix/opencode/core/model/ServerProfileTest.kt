package dev.eightsix.opencode.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ServerProfileTest {
    @Test
    fun roundTripsThroughJson() {
        val profile = ServerProfile(id = "a", name = "Laptop", baseUrls = listOf("http://10.0.0.2:4096"))
        val decoded = OcJson.decodeFromString<ServerProfile>(OcJson.encodeToString(profile))
        assertEquals(profile, decoded)
        assertEquals(ServerProfile.DEFAULT_USERNAME, decoded.username)
        assertEquals(AuthKind.None, decoded.authKind)
    }
}
