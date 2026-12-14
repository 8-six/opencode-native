package dev.eightsix.opencode.core.data.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.eightsix.opencode.core.data.R
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts the app's notifications (08 §8). Posting needs POST_NOTIFICATIONS on API 33+; without it the calls are no-ops.
 * Running sessions also publish a promoted ongoing notification (Android 16 Live Updates / status chip).
 */
@Singleton
class Notifier
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val manager = NotificationManagerCompat.from(context)

        init {
            channel(NEEDS_YOU, R.string.notify_channel_needs_you, NotificationManager.IMPORTANCE_HIGH)
            channel(FINISHED, R.string.notify_channel_finished, NotificationManager.IMPORTANCE_DEFAULT)
            channel(FAILED, R.string.notify_channel_failed, NotificationManager.IMPORTANCE_HIGH)
            channel(SYNC, R.string.notify_channel_sync, NotificationManager.IMPORTANCE_LOW)
        }

        fun needsYou(
            serverId: String,
            server: String,
            session: String,
            sessionId: String,
        ) = post(
            NEEDS_YOU,
            sessionId.hashCode(),
            context.getString(R.string.notify_needs_you_title, session),
            context.getString(R.string.notify_needs_you_text, session, server),
            serverId to sessionId,
            critical = context.getString(R.string.notify_needs_you_short),
        )

        fun finished(
            serverId: String,
            server: String,
            session: String,
            sessionId: String,
        ) = post(
            FINISHED,
            sessionId.hashCode() + 1,
            context.getString(R.string.notify_finished_title, session),
            context.getString(R.string.notify_finished_text, session, server),
            serverId to sessionId,
            critical = context.getString(R.string.notify_finished_short),
        )

        fun failed(
            serverId: String,
            server: String,
            session: String,
            sessionId: String,
            message: String,
        ) = post(
            FAILED,
            sessionId.hashCode() + 2,
            context.getString(R.string.notify_failed_title, session),
            context.getString(R.string.notify_failed_text, server, message),
            serverId to sessionId,
            critical = context.getString(R.string.notify_finished_short),
        )

        /** The ongoing notification a foreground sync service must show (Live Updates when sessions run). */
        fun syncNotification(
            running: List<String> = emptyList(),
            needsYou: Int = 0,
        ): Notification {
            val title =
                if (running.isEmpty()) {
                    context.getString(R.string.notify_sync_title)
                } else {
                    context.resources.getQuantityString(R.plurals.notify_sync_running_title, running.size, running.size)
                }
            val builder =
                builder(
                    SYNC,
                    title,
                    if (running.isEmpty()) context.getString(R.string.notify_sync_text) else running.first(),
                ).setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                    .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            if (needsYou > 0) {
                builder.setShortCriticalText(context.getString(R.string.notify_sync_waiting, needsYou))
            } else if (running.isNotEmpty()) {
                builder.setShortCriticalText(context.getString(R.string.notify_sync_running_short, running.size))
            }
            if (running.isNotEmpty()) {
                val segments =
                    running.mapIndexed { index, _ ->
                        NotificationCompat.ProgressStyle
                            .Segment(SEGMENT_LENGTH)
                            .setId(index)
                            .setColor(COLOR_RUNNING)
                    }
                val style =
                    NotificationCompat
                        .ProgressStyle()
                        .setProgressSegments(segments)
                        .setProgressIndeterminate(true)
                        .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.ic_stat_opencode))
                builder
                    .setStyle(style)
                    .setRequestPromotedOngoing(true)
                    .setProgress(SEGMENT_LENGTH * running.size, SEGMENT_LENGTH, true)
            }
            return builder.build()
        }

        /** Refreshes the ongoing service notification without recreating the foreground service. */
        fun updateSyncNotification(
            running: List<String>,
            needsYou: Int,
        ) {
            if (!manager.areNotificationsEnabled()) return
            runCatching { manager.notify(SYNC_NOTIFICATION_ID, syncNotification(running, needsYou)) }
        }

        private fun post(
            channel: String,
            id: Int,
            title: String,
            text: String,
            target: Pair<String, String>,
            critical: String? = null,
        ) {
            if (!manager.areNotificationsEnabled()) return
            val built =
                builder(channel, title, text, target, id)
                    .setAutoCancel(true)
                    .apply {
                        critical?.let { setShortCriticalText(it) }
                    }.build()
            runCatching { manager.notify(id, built) }
        }

        private fun builder(
            channel: String,
            title: String,
            text: String,
            target: Pair<String, String>? = null,
            requestCode: Int = 0,
        ): NotificationCompat.Builder {
            val launch =
                context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                    target?.let {
                        putExtra(EXTRA_SERVER, it.first)
                        putExtra(EXTRA_SESSION, it.second)
                    }
                }
            val tap =
                launch?.let {
                    PendingIntent.getActivity(context, requestCode, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                }
            return NotificationCompat
                .Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_opencode)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(tap)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        }

        private fun channel(
            id: String,
            name: Int,
            importance: Int,
        ) {
            val channel =
                NotificationChannel(id, context.getString(name), importance).apply {
                    if (id == SYNC) {
                        setShowBadge(false)
                        lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                    }
                }
            manager.createNotificationChannel(channel)
        }

        companion object {
            const val SYNC_NOTIFICATION_ID = 1
            const val EXTRA_SERVER = "opencode.serverId"
            const val EXTRA_SESSION = "opencode.sessionId"
            private const val NEEDS_YOU = "needs_you"
            private const val FINISHED = "finished"
            private const val FAILED = "failed"
            private const val SYNC = "sync"
            private const val SEGMENT_LENGTH = 100
            private const val COLOR_RUNNING = 0xFF4F46E5.toInt()
        }
    }
