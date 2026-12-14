package dev.eightsix.opencode.core.data.terminal

import dev.eightsix.opencode.core.common.OcLog
import dev.eightsix.opencode.core.data.connection.ServerConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * One terminal connection (07 §5.2): fetches a ticket, opens the WebSocket, and reconnects with backoff from the
 * last received byte offset so output is never replayed twice. Cancel [scope] or call [close] to stop.
 */
class PtyStream(
    private val connection: ServerConnection,
    private val directory: String,
    private val ptyId: String,
    private val scope: CoroutineScope,
) {
    private val vt = VtScreen(DEFAULT_COLS, DEFAULT_ROWS) { send(it) }
    private val _screen = MutableStateFlow(TermSnapshot())
    val screen: StateFlow<TermSnapshot> = _screen.asStateFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val decoder =
        Charsets.UTF_8
            .newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
    private var pending = ByteArray(0)

    @Volatile private var received = 0L

    @Volatile private var socket: WebSocket? = null
    private var job: Job? = null

    fun start() {
        if (job != null) return
        job = scope.launch { run() }
    }

    fun send(text: String): Boolean = socket?.send(text) ?: false

    fun close() {
        job?.cancel()
        job = null
        socket?.close(NORMAL_CLOSE, null)
        socket = null
        _connected.value = false
    }

    private suspend fun run() {
        var attempt = 0
        while (scope.isActive) {
            val closed = kotlinx.coroutines.CompletableDeferred<Unit>()
            try {
                val ticket = connection.api.ptyConnectToken(directory, ptyId)
                val url =
                    connection.api.ptyConnect(
                        ptyId,
                        cursor = if (received > 0) received.toString() else null,
                        ticket = ticket,
                        directory = directory,
                    )
                socket =
                    connection.openWebSocket(
                        url,
                        object : WebSocketListener() {
                            override fun onOpen(
                                webSocket: WebSocket,
                                response: Response,
                            ) {
                                _connected.value = true
                            }

                            override fun onMessage(
                                webSocket: WebSocket,
                                text: String,
                            ) = append(text.toByteArray(Charsets.UTF_8))

                            override fun onMessage(
                                webSocket: WebSocket,
                                bytes: ByteString,
                            ) {
                                val data = bytes.toByteArray()
                                if (!control(data)) append(data)
                            }

                            override fun onClosed(
                                webSocket: WebSocket,
                                code: Int,
                                reason: String,
                            ) {
                                closed.complete(Unit)
                            }

                            override fun onFailure(
                                webSocket: WebSocket,
                                t: Throwable,
                                response: Response?,
                            ) {
                                OcLog.w(TAG, "pty socket failed", t)
                                closed.complete(Unit)
                            }
                        },
                    )
                closed.await()
                if (received > 0 || _connected.value) attempt = 0
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                OcLog.w(TAG, "pty connect failed", error)
            }
            _connected.value = false
            socket = null
            delay(BACKOFF_MS[minOf(attempt, BACKOFF_MS.size - 1)])
            attempt++
        }
    }

    /** A frame that starts with a NUL byte carries JSON metadata (`{"cursor":N}`), not terminal output. */
    private fun control(data: ByteArray): Boolean {
        if (data.isEmpty() || data[0] != 0.toByte()) return false
        val cursor =
            Regex("\"cursor\"\\s*:\\s*(\\d+)")
                .find(String(data, 1, data.size - 1, Charsets.UTF_8))
                ?.groupValues
                ?.get(1)
                ?.toLongOrNull()
        if (cursor != null) synchronized(this) { received = cursor }
        return true
    }

    @Synchronized
    private fun append(bytes: ByteArray) {
        received += bytes.size
        val data = pending + bytes
        val input = ByteBuffer.wrap(data)
        val out = java.nio.CharBuffer.allocate(data.size + 1)
        decoder.reset()
        decoder.decode(input, out, false)
        out.flip()
        vt.feed(out.toString())
        pending = ByteArray(input.remaining()).also { input.get(it) }
        _screen.value = vt.snapshot()
    }

    /** Resizes the emulated screen to what the view can show; the caller tells the server the same size. */
    @Synchronized
    fun resize(
        cols: Int,
        rows: Int,
    ) {
        vt.resize(cols, rows)
        _screen.value = vt.snapshot()
    }

    private companion object {
        const val TAG = "PtyStream"
        const val NORMAL_CLOSE = 1000
        const val DEFAULT_COLS = 80
        const val DEFAULT_ROWS = 24
        val BACKOFF_MS = longArrayOf(500, 1_000, 2_000, 4_000, 8_000)
    }
}
