package dev.eightsix.opencode.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.eightsix.opencode.core.model.AppPrefs
import dev.eightsix.opencode.core.model.OcJson
import dev.eightsix.opencode.core.model.ServerPrefs
import dev.eightsix.opencode.core.model.ServerProfile
import dev.eightsix.opencode.core.model.ServersState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import javax.inject.Inject
import javax.inject.Singleton

/** A JSON document persisted under one DataStore key; undecodable content falls back to defaults. */
private class JsonDocument<T>(
    private val store: DataStore<Preferences>,
    name: String,
    private val serializer: KSerializer<T>,
    private val default: T,
) {
    private val key = stringPreferencesKey(name)

    val flow: Flow<T> =
        store.data
            .map { prefs -> prefs[key]?.let { runCatching { OcJson.decodeFromString(serializer, it) }.getOrNull() } ?: default }
            .distinctUntilChanged()

    suspend fun update(transform: (T) -> T) {
        store.edit { prefs ->
            val current = prefs[key]?.let { runCatching { OcJson.decodeFromString(serializer, it) }.getOrNull() } ?: default
            prefs[key] = OcJson.encodeToString(serializer, transform(current))
        }
    }
}

/** App-wide preferences (08 §2, §16, §17). */
@Singleton
class AppPrefsStore
    @Inject
    constructor(
        store: DataStore<Preferences>,
    ) {
        private val doc = JsonDocument(store, "app_prefs", AppPrefs.serializer(), AppPrefs())

        val prefs: Flow<AppPrefs> = doc.flow

        suspend fun update(transform: (AppPrefs) -> AppPrefs) = doc.update(transform)
    }

/** Saved servers and per-server preferences (02 §7). */
@Singleton
class ServerStore
    @Inject
    constructor(
        store: DataStore<Preferences>,
    ) {
        private val doc = JsonDocument(store, "servers", ServersState.serializer(), ServersState())

        val state: Flow<ServersState> = doc.flow

        suspend fun update(transform: (ServersState) -> ServersState) = doc.update(transform)

        suspend fun upsert(profile: ServerProfile) =
            update { s ->
                val exists = s.profiles.any { it.id == profile.id }
                s.copy(
                    profiles = if (exists) s.profiles.map { if (it.id == profile.id) profile else it } else s.profiles + profile,
                    activeServerId = s.activeServerId ?: profile.id,
                )
            }

        suspend fun remove(id: String) =
            update { s ->
                val rest = s.profiles.filterNot { it.id == id }
                s.copy(
                    profiles = rest,
                    activeServerId = if (s.activeServerId == id) rest.firstOrNull()?.id else s.activeServerId,
                    prefs = s.prefs - id,
                )
            }

        suspend fun setActive(id: String) = update { it.copy(activeServerId = id) }

        suspend fun updatePrefs(
            serverId: String,
            transform: (ServerPrefs) -> ServerPrefs,
        ) = update { s -> s.copy(prefs = s.prefs + (serverId to transform(s.prefs[serverId] ?: ServerPrefs()))) }
    }
