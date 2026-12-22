package com.meshlink.app.mesh.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.meshlink.app.MainActivity
import com.meshlink.app.domain.model.SosMessage
import java.util.Locale

/**
 * Posts lock-screen-visible notifications for every incoming SOS signal and chat message.
 *
 * Uses two separate Android Notification Channels:
 * - SOS Alerts (IMPORTANCE_HIGH + vibration + alarm/ringtone sound)
 * - Regular SOS Channel Messages (IMPORTANCE_HIGH heads-up + default notification sound)
 */
class MeshNotificationManager(private val context: Context) {

    init {
        ensureChannels()
    }

    fun notifyIncomingMessage(message: SosMessage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val coordsLine = if (message.senderLat != null && message.senderLon != null) {
            String.format(Locale.US, "\nLocation: %.5f, %.5f", message.senderLat, message.senderLon)
        } else {
            ""
        }
        val hopSuffix = if (message.hops > 0) " • ${message.hops} hop(s)" else ""

        val channelId = if (message.isSosAlert) CHANNEL_SOS_ALERTS else CHANNEL_SOS_MESSAGES
        val title = if (message.isSosAlert) {
            "SOS ALERT — ${message.senderName}$hopSuffix"
        } else {
            "${message.senderName} (SOS Channel)$hopSuffix"
        }
        val fullText = "${message.body}$coordsLine"

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(
                if (message.isSosAlert) android.R.drawable.ic_dialog_alert
                else android.R.drawable.stat_notify_chat
            )
            .setContentTitle(title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullText))
            .setPriority(
                if (message.isSosAlert) NotificationCompat.PRIORITY_MAX
                else NotificationCompat.PRIORITY_HIGH
            )
            .setCategory(
                if (message.isSosAlert) NotificationCompat.CATEGORY_ALARM
                else NotificationCompat.CATEGORY_MESSAGE
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (message.isSosAlert) {
            builder.setVibrate(longArrayOf(0, 400, 200, 400, 200, 600))
        }

        // Offset hash so it never collides with BleMeshService's foreground ID (1001)
        val notificationId = 2000 + (message.packetId.hashCode() and 0x7FFFFFFF) % 100_000
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val alertSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alertAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val sosChannel = NotificationChannel(
            CHANNEL_SOS_ALERTS,
            "SOS Emergency Signals",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "High-priority alerts for incoming SOS emergency beacons"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 600)
            setSound(alertSound, alertAudioAttrs)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val messageChannel = NotificationChannel(
            CHANNEL_SOS_MESSAGES,
            "SOS Channel Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifications for incoming messages on the SOS mesh channel"
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(sosChannel)
        manager.createNotificationChannel(messageChannel)
    }

    companion object {
        const val CHANNEL_SOS_ALERTS = "meshlink_sos_alerts"
        const val CHANNEL_SOS_MESSAGES = "meshlink_sos_messages"
    }
}
