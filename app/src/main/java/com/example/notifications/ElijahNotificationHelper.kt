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
    private const val MESSAGES_CHANNEL_DESC = "High-priority notifications that alert once when a new message arrives"
    private val MESSAGE_VIBRATION_PATTERN = longArrayOf(0L, 260L, 120L, 260L)

    private const val PREFS_NAME = "elijah_notification_state"
    private const val KEY_SEEN_ALERTS = "seen_alert_keys_csv"
    private const val MAX_SEEN_KEYS = 250

    private val seenMemoryCache = LinkedHashSet<String>()
    private var cacheLoaded = false

    @Synchronized
    private fun ensureCacheLoaded(context: Context) {
        if (cacheLoaded) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SEEN_ALERTS, "").orEmpty()
        if (raw.isNotBlank()) {
            raw.split('\n').filter { it.isNotBlank() }.forEach { seenMemoryCache.add(it) }
        }
        cacheLoaded = true
    }

    @Synchronized
    private fun persistCache(context: Context) {
        while (seenMemoryCache.size > MAX_SEEN_KEYS) {
            val first = seenMemoryCache.iterator().next()
            seenMemoryCache.remove(first)
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SEEN_ALERTS, seenMemoryCache.joinToString("\n")).apply()
    }

    @Synchronized
    fun hasBeenSeen(context: Context, key: String): Boolean {
        if (key.isBlank()) return false
        ensureCacheLoaded(context)
        return seenMemoryCache.contains(key)
    }

    @Synchronized
    fun markSeen(context: Context, key: String) {
        if (key.isBlank()) return
        ensureCacheLoaded(context)
        if (seenMemoryCache.add(key)) {
            persistCache(context)
        } else {
            // Keep recently seen keys fresh in LRU order
            seenMemoryCache.remove(key)
            seenMemoryCache.add(key)
        }
    }

    @Synchronized
    fun markAllSeen(context: Context, keys: Collection<String>) {
        if (keys.isEmpty()) return
        ensureCacheLoaded(context)
        var changed = false
        keys.forEach { k ->
            if (k.isNotBlank() && seenMemoryCache.add(k)) {
                changed = true
            }
        }
        if (changed) {
            persistCache(context)
        }
    }

    fun cancelNotification(context: Context, notificationKey: String) {
        if (notificationKey.isBlank()) return
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationKey.hashCode())
        }
    }

    fun cancelConversationNotification(context: Context, conversationId: String) {
        if (conversationId.isBlank()) return
        cancelNotification(context, "conv_msg_$conversationId")
    }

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

    /**
     * Posts a notification at most once per unique [alertKey]. Once seen or dispatched,
     * repeated emissions or updates will never re-chime, re-vibrate, or re-wake the device.
     */
    fun showNotification(
        context: Context,
        title: String,
        body: String,
        notificationKey: String,
        conversationId: String? = null,
        wakeUpApp: Boolean = !conversationId.isNullOrBlank(),
        alertKey: String = notificationKey,
    ) {
        if (hasBeenSeen(context, alertKey)) return
        // Mark seen immediately before notifying so duplicate listeners cannot fire twice.
        markSeen(context, alertKey)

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
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)

        if (wakeUpApp) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            builder
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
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
