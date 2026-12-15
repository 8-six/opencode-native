package dev.eightsix.opencode

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.data.notify.Notifier
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import dev.eightsix.opencode.core.model.BackgroundSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Keeps the event streams open while the app is in the background (02 §6): always, or only while a session runs. */
@AndroidEntryPoint
class SyncService : Service() {
    @Inject lateinit var connections: ConnectionManager

    @Inject lateinit var notifier: Notifier

    @Inject lateinit var prefs: AppPrefsStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        ServiceCompat.startForeground(
            this,
            Notifier.SYNC_NOTIFICATION_ID,
            notifier.syncNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        connections.holdInBackground(true)
        scope.launch {
            connections.startAll()
            var ticks = 0
            while (true) {
                // The app came back: stop from inside, after startForeground ran. Stopping from outside before that
                // point crashes the app (ForegroundServiceDidNotStartInTimeException).
                if (connections.isForeground) {
                    stopSelf()
                    break
                }
                updateLiveNotification()
                if (ticks++ % MODE_EVERY_TICKS == 0) {
                    val mode = prefs.prefs.first().backgroundSync
                    if (mode == BackgroundSync.Off || (mode == BackgroundSync.WhileRunning && !connections.anyBusy())) {
                        stopSelf()
                        break
                    }
                }
                delay(UPDATE_MS)
            }
        }
        return START_NOT_STICKY
    }

    /** Feeds the Android 16 Live Updates notification with running session titles and pending requests. */
    private fun updateLiveNotification() {
        val conns = connections.connections.value.values
        val running =
            conns.flatMap { conn ->
                val sessions = conn.live.sessions.value
                conn.live.statuses.value
                    .filterValues { it.isBusy }
                    .keys
                    .map { id -> sessions[id]?.title?.takeIf { it.isNotBlank() } ?: id }
            }
        val waiting = conns.sumOf { it.live.permissions.value.size + it.live.forms.value.size }
        notifier.updateSyncNotification(running, waiting)
    }

    /** Android 15 caps data-sync services at six hours. */
    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) {
        stopSelf()
    }

    override fun onDestroy() {
        connections.holdInBackground(false)
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val UPDATE_MS = 1_000L
        const val MODE_EVERY_TICKS = 15
    }
}
