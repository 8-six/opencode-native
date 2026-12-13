package dev.eightsix.opencode.core.datastore.cache

import android.content.Context
import androidx.room.Room
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.MessageSerializer
import dev.eightsix.opencode.core.model.OcJson
import dev.eightsix.opencode.core.model.SessionInfo
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline cache (02 §8): the session list per server and the newest messages per session, so screens
 * open instantly and still show something without a connection. The server stays authoritative.
 * A cache that can't be read or decoded is treated as empty.
 */
@Singleton
class JsonCache
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val dao by lazy {
            Room
                .databaseBuilder(context, CacheDb::class.java, "cache.db")
                .fallbackToDestructiveMigration(true)
                .build()
                .dao()
        }

        suspend fun sessions(serverId: String): List<SessionInfo> = read("sessions/$serverId", ListSerializer(SessionInfo.serializer()))

        suspend fun putSessions(
            serverId: String,
            items: Collection<SessionInfo>,
        ) = write("sessions/$serverId", ListSerializer(SessionInfo.serializer()), items.toList())

        suspend fun messages(
            serverId: String,
            sessionId: String,
        ): List<Message> = read("messages2/$serverId/$sessionId", ListSerializer(MessageSerializer))

        suspend fun putMessages(
            serverId: String,
            sessionId: String,
            items: List<Message>,
        ) = write("messages2/$serverId/$sessionId", ListSerializer(MessageSerializer), items)

        suspend fun clearServer(serverId: String) {
            runCatching {
                dao.deletePrefix("sessions/$serverId")
                dao.deletePrefix("messages2/$serverId/")
            }
        }

        private suspend fun <T> read(
            key: String,
            serializer: KSerializer<List<T>>,
        ): List<T> = runCatching { dao.get(key)?.let { OcJson.decodeFromString(serializer, it) } }.getOrNull().orEmpty()

        private suspend fun <T> write(
            key: String,
            serializer: KSerializer<List<T>>,
            items: List<T>,
        ) {
            runCatching { dao.put(CacheEntry(key, OcJson.encodeToString(serializer, items), System.currentTimeMillis())) }
        }
    }
