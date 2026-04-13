package com.paulofersi.perdoc

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object PerdocNotificationHelper {
    const val CHANNEL_ID_PUSH = "perdoc_push_v1"

    fun createDefaultChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID_PUSH,
            context.getString(R.string.notification_channel_push_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_push_description)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun showPushNotification(
        context: Context,
        title: String?,
        body: String?,
        notificationId: Int = System.currentTimeMillis().toInt() and 0x7fffffff
    ) {
        val t = title?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.notification_default_title)
        val b = body?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.notification_default_body)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_PUSH)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(t)
            .setContentText(b)
            .setStyle(NotificationCompat.BigTextStyle().bigText(b))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
