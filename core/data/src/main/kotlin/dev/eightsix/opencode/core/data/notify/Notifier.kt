package dev.eightsix.opencode.core.data.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.eightsix.opencode.core.data.R
import javax.inject.Inject
import javax.inject.Singleton

/** Posts the app's notifications (08 §8). Posting needs POST_NOTIFICATIONS on API 33+; without it the calls are no-ops. */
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
            channel(SYNC, R.string.notify_channel_sync, NotificationManager.IMPORTANCE_LOW)
        }

        fun needsYou(
            server: String,
            session: String,
            sessionId: String,
        ) = post(
            NEEDS_YOU,
            sessionId.hashCode(),
            context.getString(R.string.notify_needs_you_title, session),
            context.getString(R.string.notify_needs_you_text, session, server),
        )

        fun finished(
            server: String,
            session: String,
            sessionId: String,
        ) = post(
            FINISHED,
            sessionId.hashCode() + 1,
            context.getString(R.string.notify_finished_title, session),
            context.getString(R.string.notify_finished_text, session, server),
        )

        /** The ongoing notification a foreground sync service must show. */
        fun syncNotification(): Notification =
            builder(SYNC, context.getString(R.string.notify_sync_title), context.getString(R.string.notify_sync_text))
                .setOngoing(true)
                .build()

        private fun post(
            channel: String,
            id: Int,
            title: String,
            text: String,
        ) {
            if (!manager.areNotificationsEnabled()) return
            runCatching { manager.notify(id, builder(channel, title, text).setAutoCancel(true).build()) }
        }

        private fun builder(
            channel: String,
            title: String,
            text: String,
        ): NotificationCompat.Builder {
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val tap =
                launch?.let {
                    PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                }
            return NotificationCompat
                .Builder(context, channel)
                .setSmallIcon(context.applicationInfo.icon)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(tap)
        }

        private fun channel(
            id: String,
            name: Int,
            importance: Int,
        ) {
            manager.createNotificationChannel(NotificationChannel(id, context.getString(name), importance))
        }

        companion object {
            const val SYNC_NOTIFICATION_ID = 1
            private const val NEEDS_YOU = "needs_you"
            private const val FINISHED = "finished"
            private const val SYNC = "sync"
        }
    }
