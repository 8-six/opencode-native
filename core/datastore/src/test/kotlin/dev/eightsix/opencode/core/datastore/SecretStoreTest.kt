package dev.eightsix.opencode.core.datastore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SecretStoreTest {
    @Test
    fun storesAndRemovesSecrets() {
        val store = InMemorySecretStore()
        val key = SecretStore.serverKey("a")
        assertNull(store.get(key))
        store.put(key, "pw")
        assertEquals("pw", store.get(key))
        store.remove(key)
        assertNull(store.get(key))
    }

    @Test
    fun keysAreScopedPerServer() {
        assertEquals("server/a/secret", SecretStore.serverKey("a"))
    }
}
