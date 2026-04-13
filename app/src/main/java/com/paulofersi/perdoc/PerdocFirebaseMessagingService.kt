package com.paulofersi.perdoc

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Push (FCM): mensagens com payload [notification] aparecem em segundo plano pelo sistema.
 * Com o app em primeiro plano, exibimos a notificação localmente no canal criado em [PerdocApplication].
 */
class PerdocFirebaseMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val n = message.notification
        if (n != null) {
            PerdocNotificationHelper.showPushNotification(
                this,
                n.title,
                n.body
            )
            return
        }
        val title = message.data["title"] ?: message.data["titulo"]
        val body = message.data["body"] ?: message.data["mensagem"]
        if (!title.isNullOrBlank() || !body.isNullOrBlank()) {
            PerdocNotificationHelper.showPushNotification(
                this,
                title,
                body
            )
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
    }
}
