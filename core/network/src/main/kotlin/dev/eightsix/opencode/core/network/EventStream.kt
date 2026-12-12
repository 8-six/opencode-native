package dev.eightsix.opencode.core.network

import dev.eightsix.opencode.core.model.OcJson
import dev.eightsix.opencode.core.model.ServerEvent
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.util.concurrent.TimeUnit

/** What the SSE connection reports (10 §3). */
sealed interface StreamItem {
    data object Opened : StreamItem

    data class Event(
        val event: ServerEvent,
    ) : StreamItem

    /** The connection ended. [error] is null for a clean close; [unauthorized] stops reconnecting. */
    data class Closed(
        val error: Throwable?,
        val unauthorized: Boolean,
    ) : StreamItem
}

/**
 * `GET /api/event` over OkHttp SSE. The server heartbeats every 15 s, so a 45 s read timeout is the
 * watchdog (10 §3). One collection = one connection; reconnect policy lives in the caller.
 */
class EventStream(
    http: OkHttpClient,
    private val baseUrl: () -> String,
    private val json: Json = OcJson,
) {
    private val client =
        http
            .newBuilder()
            .readTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

    @Operation("event.subscribe")
    fun connect(): Flow<StreamItem> =
        callbackFlow {
            val request =
                Request
                    .Builder()
                    .url(baseUrl().trimEnd('/') + "/api/event")
                    .header("Accept", "text/event-stream")
                    .build()
            val source =
                EventSources.createFactory(client).newEventSource(
                    request,
                    object : EventSourceListener() {
                        override fun onOpen(
                            eventSource: EventSource,
                            response: Response,
                        ) {
                            trySend(StreamItem.Opened)
                        }

                        override fun onEvent(
                            eventSource: EventSource,
                            id: String?,
                            type: String?,
                            data: String,
                        ) {
                            ServerEvent.parse(json, data)?.let { trySend(StreamItem.Event(it)) }
                        }

                        override fun onClosed(eventSource: EventSource) {
                            trySend(StreamItem.Closed(null, false))
                            close()
                        }

                        override fun onFailure(
                            eventSource: EventSource,
                            t: Throwable?,
                            response: Response?,
                        ) {
                            trySend(StreamItem.Closed(t, response?.code == 401))
                            close()
                        }
                    },
                )
            awaitClose { source.cancel() }
        }
}
