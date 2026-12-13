package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object ElijahNotificationHelper {
    const val CHANNEL_ID = "elijah_alerts"
    const val MESSAGES_CHANNEL_ID = "vibereel_messages_wakeup"
    const val EXTRA_OPEN_CONVERSATION_ID = "extra_open_conversation_id"

    private const val CHANNEL_NAME = "Activity & Alerts"
    private const val CHANNEL_DESC = "Notifications for likes, comments, follows, and transfers"
    private const val MESSAGES_CHANNEL_NAME = "Messages (Wake-Up)"
    private const val MESSAGES_CHANNEL_DESC = "High-priority notifications that wake the app when a new message arrives"
    private val MESSAGE_VIBRATION_PATTERN = longArrayOf(0L, 260L, 120L, 260L)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return

            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val alertsChannel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = CHANNEL_DESC
                    enableVibration(true)
                }
                manager.createNotificationChannel(alertsChannel)
            }

            if (manager.getNotificationChannel(MESSAGES_CHANNEL_ID) == null) {
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttrs = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                    .build()
                val msgChannel = NotificationChannel(
                    MESSAGES_CHANNEL_ID,
                    MESSAGES_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = MESSAGES_CHANNEL_DESC
                    enableVibration(true)
                    vibrationPattern = MESSAGE_VIBRATION_PATTERN
                    enableLights(true)
                    setSound(soundUri, audioAttrs)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setShowBadge(true)
                }
                manager.createNotificationChannel(msgChannel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showNotification(
        context: Context,
        title: String,
        body: String,
        notificationKey: String,
        conversationId: String? = null,
        wakeUpApp: Boolean = !conversationId.isNullOrBlank(),
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        if (wakeUpApp) {
            wakeScreenBriefly(context)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK
            if (!conversationId.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_CONVERSATION_ID, conversationId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationKey.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = if (wakeUpApp) MESSAGES_CHANNEL_ID else CHANNEL_ID
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (wakeUpApp) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            builder
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setSound(soundUri)
                .setVibrate(MESSAGE_VIBRATION_PATTERN)
                .setDefaults(NotificationCompat.DEFAULT_LIGHTS)
        } else {
            builder.setPriority(NotificationCompat.PRIORITY_DEFAULT)
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationKey.hashCode(), builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between check and notify
        }
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBriefly(context: Context) {
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (!pm.isInteractive) {
                val wl = pm.newWakeLock(
                    PowerManager.SCREEN_DIM_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    "vibereel:message_wake_lock"
                )
                wl.setReferenceCounted(false)
                wl.acquire(3_000L)
            }
        }
    }
}
