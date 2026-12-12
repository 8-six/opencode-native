package dev.eightsix.opencode.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerProfileTest {
    @Test
    fun roundTripsThroughJson() {
        val profile = ServerProfile(id = "a", name = "Laptop", baseUrl = "http://10.0.0.2:4096")
        val decoded = Json.decodeFromString<ServerProfile>(Json.encodeToString(profile))
        assertEquals(profile, decoded)
        assertEquals(ServerProfile.DEFAULT_USERNAME, decoded.username)
    }
}
