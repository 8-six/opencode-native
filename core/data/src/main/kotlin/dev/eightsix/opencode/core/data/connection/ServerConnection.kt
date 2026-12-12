package dev.eightsix.opencode.core.data.connection

import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.common.OcLog
import dev.eightsix.opencode.core.model.ServerEvent
import dev.eightsix.opencode.core.model.ServerInfo
import dev.eightsix.opencode.core.model.ServerProfile
import dev.eightsix.opencode.core.network.EventStream
import dev.eightsix.opencode.core.network.OpenCodeApi
import dev.eightsix.opencode.core.network.StreamItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import kotlin.random.Random

/**
 * A live connection to one server (02 §3): an [OpenCodeApi] bound to the resolved active URL,
 * the SSE stream with reconnect backoff, the [ServerLive] projection and a [ConnectionState].
 */
class ServerConnection(
    val profile: ServerProfile,
    http: OkHttpClient,
    private val scope: CoroutineScope,
) {
    @Volatile
    var activeUrl: String = profile.baseUrls.first()
        private set

    val api = OpenCodeApi(http, { activeUrl })
    private val stream = EventStream(http, { activeUrl })

    val live = ServerLive()

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Connecting)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ServerEvent>(extraBufferCapacity = 1024)
    val events: SharedFlow<ServerEvent> = _events.asSharedFlow()

    /** Emits each time a (re)connect completed, so observers can resync (10 §5.3). */
    private val _resyncs = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val resyncs: SharedFlow<Unit> = _resyncs.asSharedFlow()

    private var job: Job? = null
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val refetchChannel = Channel<String>(Channel.UNLIMITED)

    @Volatile
    var info: ServerInfo? = null
        private set

    /** Starts the stream loop if it isn't running. */
    @Synchronized
    fun start() {
        if (job?.isActive == true) return
        job = scope.launch { runLoop() }
        scope.launch { for (id in refetchChannel) runCatching { live.putSession(api.sessionGet(id)) } }
    }

    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
    }

    /** Skips the current backoff and reconnects now (network available, app foregrounded, Retry button). */
    fun retryNow() {
        wake.trySend(Unit)
    }

    private suspend fun runLoop() {
        var attempt = 0
        while (true) {
            val started = System.nanoTime()
            val resolved = resolveActiveUrl()
            if (resolved == null) {
                attempt++
                backoff(attempt, "unreachable")
                continue
            }
            activeUrl = resolved.first
            info = resolved.second
            val latency = (System.nanoTime() - started) / 1_000_000
            var unauthorized = false
            var opened = false
            coroutineScope {
                stream.connect().collect { item ->
                    when (item) {
                        StreamItem.Opened -> {
                            opened = true
                            attempt = 0
                            _state.value = ConnectionState.Connected(resolved.second.version, latency)
                            resync()
                            _resyncs.tryEmit(Unit)
                        }

                        is StreamItem.Event -> {
                            live.apply(item.event)?.let { refetchChannel.trySend(it) }
                            _events.emit(item.event)
                        }

                        is StreamItem.Closed -> {
                            unauthorized = item.unauthorized
                            OcLog.w(TAG, "stream closed opened=$opened", item.error)
                        }
                    }
                }
            }
            if (unauthorized) {
                _state.value = ConnectionState.Unauthorized
                return
            }
            attempt++
            backoff(attempt, "stream closed")
        }
    }

    private suspend fun backoff(
        attempt: Int,
        reason: String,
    ) {
        val base = BACKOFF_MS[(attempt - 1).coerceIn(0, BACKOFF_MS.lastIndex)]
        val delayMs = (base * (0.8 + Random.nextDouble() * 0.4)).toLong()
        _state.value = if (attempt >= 3) ConnectionState.Offline(reason) else ConnectionState.Reconnecting(attempt, delayMs)
        if (attempt >= 3) _state.value = ConnectionState.Offline(reason)
        withTimeoutOrNull(delayMs) { wake.receive() }
    }

    /** Resync (10 §5.3): active sessions, pending requests, projects, first page of sessions. */
    private suspend fun resync() {
        coroutineScope {
            launch { runCatching { live.setActive(api.sessionActive()) } }
            launch { runCatching { live.setPermissions(api.permissionRequestList()) } }
            launch { runCatching { live.setForms(api.formList()) } }
            launch { runCatching { live.setProjects(api.projectList()) } }
            launch { runCatching { live.putSessions(api.sessionList().data) } }
        }
    }

    suspend fun loadMoreSessions(cursor: String?): String? {
        val page = api.sessionList(cursor = cursor)
        live.putSessions(page.data)
        return page.cursor.next
    }

    /** Races [ServerProfile.baseUrls] with a 250 ms stagger; first `GET /api/info` success wins (04 §1). */
    private suspend fun resolveActiveUrl(): Pair<String, ServerInfo>? {
        val urls = profile.baseUrls
        val results = Channel<Pair<String, ServerInfo>?>(urls.size)
        val racers = mutableListOf<Job>()
        val winner =
            coroutineScope {
                urls.forEachIndexed { index, url ->
                    racers +=
                        launch {
                            delay(index * STAGGER_MS)
                            val probe = OpenCodeApi(httpFor(), { url })
                            val info =
                                withTimeoutOrNull(PROBE_TIMEOUT_MS) {
                                    try {
                                        probe.serverInfo()
                                    } catch (e: AppError.Unauthorized) {
                                        _state.value = ConnectionState.Unauthorized
                                        null
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                            results.send(info?.let { url to it })
                        }
                }
                var found: Pair<String, ServerInfo>? = null
                repeat(urls.size) {
                    if (found == null) found = results.receive()
                }
                racers.forEach { it.cancel() }
                found
            }
        return winner
    }

    private val httpHolder = http

    /** Opens an authenticated WebSocket (the shared client adds the credentials). */
    fun openWebSocket(
        url: okhttp3.HttpUrl,
        listener: okhttp3.WebSocketListener,
    ): okhttp3.WebSocket =
        httpHolder.newWebSocket(
            okhttp3.Request
                .Builder()
                .url(url)
                .build(),
            listener,
        )

    private fun httpFor(): OkHttpClient = httpHolder

    companion object {
        private const val TAG = "ServerConnection"
        private const val STAGGER_MS = 250L
        private const val PROBE_TIMEOUT_MS = 4_000L
        private val BACKOFF_MS = longArrayOf(500, 1_000, 2_000, 4_000, 8_000, 15_000, 30_000)
    }
}
