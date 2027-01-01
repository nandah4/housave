package neyustira.housave.core.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import neyustira.housave.MainActivity
import neyustira.housave.R
import neyustira.housave.core.common.DeepLinkConstants
import neyustira.housave.core.logging.AppLogger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the expiry reminder notification channel, Android 13+ runtime permission
 * checks, and deep-link notifications that open directly to `ItemDetailScreen`.
 */
@Singleton
class NotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val logger: AppLogger
) {

    fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_expiry_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_expiry_desc)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostNotifications(): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showExpiryReminderNotification(
        itemId: String,
        itemName: String,
        daysBefore: Int,
        expiryDateLabel: String,
        notificationId: Int
    ): Boolean {
        ensureChannel()
        if (!canPostNotifications()) {
            logger.w(TAG, "POST_NOTIFICATIONS denied; skipping notification for item=$itemId")
            return false
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DeepLinkConstants.EXTRA_OPEN_ITEM_ID, itemId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(R.string.notif_expiry_title, itemName)
        val body = when {
            daysBefore <= 0 -> context.getString(R.string.notif_expiry_body_today, expiryDateLabel)
            daysBefore == 1 -> context.getString(R.string.notif_expiry_body_tomorrow, expiryDateLabel)
            else -> context.getString(R.string.notif_expiry_body_days, daysBefore, expiryDateLabel)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_housave)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            logger.i(TAG, "Posted expiry notification item=$itemId daysBefore=$daysBefore")
            true
        } catch (securityException: SecurityException) {
            logger.w(TAG, "SecurityException posting notification item=$itemId", securityException)
            false
        }
    }

    companion object {
        const val CHANNEL_ID = "housave_expiry_reminders"
        private const val TAG = "[ExpiryWorker]"
    }
}
