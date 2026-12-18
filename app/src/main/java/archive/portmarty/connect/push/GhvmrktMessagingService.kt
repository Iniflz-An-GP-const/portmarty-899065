package archive.portmarty.connect.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import archive.portmarty.connect.MainActivity
import archive.portmarty.connect.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives pushes and only shows a local notification.
 * No network requests: neither token refresh nor push handling talks to any backend.
 */
class GhvmrktMessagingService : FirebaseMessagingService() {

    // Token refresh: intentionally no refresh/registration request.
    override fun onNewToken(token: String) {
        super.onNewToken(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: getString(R.string.app_name)
        val body = remoteMessage.notification?.body ?: remoteMessage.data["body"] ?: ""

        val urlString = remoteMessage.data["target_url"] ?: remoteMessage.data["linkUrl"]
        val pushId = remoteMessage.data["recordId"] ?: "unknown_id"

        // Notification is the only reaction to the push.
        sendNotification(title, body, urlString, pushId)
    }

    private fun sendNotification(title: String, body: String, urlString: String?, pushId: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = if (!urlString.isNullOrEmpty()) Uri.parse(urlString) else null
            putExtra("KEY_PUSH_ID", pushId)
            putExtra("KEY_LINK_URL", urlString)
            putExtra("ARG_FROM_NOTIFICATION", true)
        }

        val notificationId = ((urlString ?: "") + pushId).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            this, notificationId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(
            NotificationChannel(FCM_DEFAULT_CHANNEL, "Important notification", NotificationManager.IMPORTANCE_HIGH)
        )

        val notification = NotificationCompat.Builder(this, FCM_DEFAULT_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        notificationManager.notify(notificationId, notification)
    }

    companion object {
        private const val FCM_DEFAULT_CHANNEL = "fcm_default_channel"
    }
}
