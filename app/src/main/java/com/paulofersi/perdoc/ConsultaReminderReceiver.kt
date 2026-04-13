package com.paulofersi.perdoc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ConsultaReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(EXTRA_BODY) ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        PerdocNotificationHelper.createDefaultChannel(context.applicationContext)
        PerdocNotificationHelper.showPushNotification(
            context.applicationContext,
            title,
            body,
            notificationId
        )
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
