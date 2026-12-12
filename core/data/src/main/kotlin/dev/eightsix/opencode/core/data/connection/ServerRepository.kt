package dev.eightsix.opencode.core.data.connection

import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.common.OcResult
import dev.eightsix.opencode.core.common.ocResult
import dev.eightsix.opencode.core.data.pairing.PairingLinkParser
import dev.eightsix.opencode.core.data.pairing.PairingPayload
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import dev.eightsix.opencode.core.datastore.SecretStore
import dev.eightsix.opencode.core.datastore.ServerStore
import dev.eightsix.opencode.core.model.AuthKind
import dev.eightsix.opencode.core.model.ServerProfile
import dev.eightsix.opencode.core.model.ServersState
import dev.eightsix.opencode.core.network.OpenCodeApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okhttp3.OkHttpClient
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Saved servers: add via manual entry or pairing, test, remove (04). */
@Singleton
class ServerRepository
    @Inject
    constructor(
        private val store: ServerStore,
        private val secrets: SecretStore,
        private val manager: ConnectionManager,
        private val client: OkHttpClient,
        private val cache: dev.eightsix.opencode.core.datastore.cache.JsonCache,
        val appPrefs: AppPrefsStore,
    ) {
        val state: Flow<ServersState> = store.state

        /** Adds a server by URL and optional password after a successful `GET /api/info`. */
        suspend fun addManual(
            name: String,
            url: String,
            username: String,
            password: String,
        ): OcResult<ServerProfile> =
            ocResult {
                val origin =
                    PairingLinkParser.normalizeOrigin(url.trim().let { if ("://" in it) it else "http://$it" })
                        ?: throw AppError.InvalidRequest("url", "invalid url")
                val http =
                    client
                        .newBuilder()
                        .addInterceptor(
                            dev.eightsix.opencode.core.network
                                .AuthInterceptor({ username }, { password.ifEmpty { null } }),
                        ).build()
                val info = OpenCodeApi(http, { origin }).serverInfo()
                val profile =
                    ServerProfile(
                        id = UUID.randomUUID().toString(),
                        name = name.ifBlank { origin.substringAfter("://") },
                        baseUrls = listOf(origin),
                        username = username.ifBlank { ServerProfile.DEFAULT_USERNAME },
                        authKind = if (password.isEmpty()) AuthKind.None else AuthKind.Password,
                        lastVersion = info.version,
                    )
                if (password.isNotEmpty()) secrets.put(SecretStore.serverKey(profile.id), password)
                store.upsert(profile)
                profile
            }

        /** Redeems a pairing code against the first reachable URL and saves the token as the server secret. */
        suspend fun pair(payload: PairingPayload): OcResult<ServerProfile> =
            ocResult {
                var failure: Throwable? = null
                for (origin in payload.urls) {
                    try {
                        val session = OpenCodeApi(client, { origin }).serverConnect(payload.code)
                        val id = UUID.randomUUID().toString()
                        secrets.put(SecretStore.serverKey(id), session.token)
                        val profile =
                            ServerProfile(
                                id = id,
                                name = payload.name ?: origin.substringAfter("://"),
                                baseUrls = payload.urls,
                                authKind = AuthKind.PairingToken,
                            )
                        store.upsert(profile)
                        return@ocResult profile
                    } catch (e: java.io.IOException) {
                        failure = e
                    }
                }
                throw failure ?: AppError.InvalidRequest("code", "no url")
            }

        /** Tries each URL in order with the given credentials; returns the server version of the first that answers. */
        suspend fun test(
            urls: List<String>,
            username: String,
            password: String?,
        ): OcResult<String> =
            ocResult {
                val origins = urls.mapNotNull(PairingLinkParser::normalizeOrigin)
                if (origins.isEmpty()) throw AppError.InvalidRequest("url", "invalid url")
                val http =
                    client
                        .newBuilder()
                        .addInterceptor(
                            dev.eightsix.opencode.core.network
                                .AuthInterceptor({ username }, { password?.ifEmpty { null } }),
                        ).build()
                var failure: Throwable? = null
                for (origin in origins) {
                    try {
                        return@ocResult OpenCodeApi(http, { origin }).serverInfo().version
                    } catch (e: java.io.IOException) {
                        failure = e
                    }
                }
                throw failure ?: AppError.InvalidRequest("url", "unreachable")
            }

        /** The saved secret for [id], used to test an edited server without retyping the password. */
        fun secretOf(id: String): String? = secrets.get(SecretStore.serverKey(id))

        /** Saves edits to [id]. A blank [newPassword] keeps the stored secret. */
        suspend fun update(
            id: String,
            name: String,
            urls: List<String>,
            username: String,
            newPassword: String,
        ): OcResult<ServerProfile> =
            ocResult {
                val current =
                    store.state
                        .first()
                        .profiles
                        .firstOrNull { it.id == id } ?: throw AppError.NotFound()
                val origins = urls.mapNotNull(PairingLinkParser::normalizeOrigin).distinct()
                if (origins.isEmpty()) throw AppError.InvalidRequest("url", "invalid url")
                if (newPassword.isNotEmpty()) secrets.put(SecretStore.serverKey(id), newPassword)
                val updated =
                    current.copy(
                        name = name.ifBlank { origins.first().substringAfter("://") },
                        baseUrls = origins,
                        username = username.ifBlank { ServerProfile.DEFAULT_USERNAME },
                        authKind =
                            if (newPassword.isNotEmpty() &&
                                current.authKind == AuthKind.None
                            ) {
                                AuthKind.Password
                            } else {
                                current.authKind
                            },
                    )
                store.upsert(updated)
                manager.invalidate(id)
                updated
            }

        suspend fun remove(id: String) {
            manager.invalidate(id)
            cache.clearServer(id)
            secrets.remove(SecretStore.serverKey(id))
            store.remove(id)
        }

        suspend fun setActive(id: String) = store.setActive(id)

        fun pinnedSessions(serverId: String): Flow<List<String>> =
            store.state.map { it.prefs[serverId]?.pinnedSessionIds.orEmpty() }.distinctUntilChanged()

        suspend fun togglePin(
            serverId: String,
            sessionId: String,
        ) = store.updatePrefs(serverId) { p ->
            p
                .copy(
                    pinnedSessionIds =
                        if (sessionId in
                            p.pinnedSessionIds
                        ) {
                            p.pinnedSessionIds - sessionId
                        } else {
                            listOf(sessionId) + p.pinnedSessionIds
                        },
                )
        }
    }
