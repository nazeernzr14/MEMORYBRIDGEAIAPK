package com.example.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R

/**
 * Privacy-safe Android local notifications for Stage 7 Emergency SOS alerts,
 * SOS acknowledgements, and Patient-Caregiver chat messages.
 * Never leaks private diary or medical details in notification banners.
 */
object Stage7AlertNotifications {

    private val notifiedKeys = LinkedHashSet<String>()

    @Synchronized
    private fun markIfNew(key: String): Boolean {
        if (notifiedKeys.contains(key)) return false
        if (notifiedKeys.size > 200) {
            val iterator = notifiedKeys.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
        notifiedKeys.add(key)
        return true
    }

    fun showSosAlertForCaregiver(
        context: Context,
        sosId: String,
        patientName: String
    ) {
        if (!NotificationChannels.isNotificationPermissionGranted(context)) return
        if (!markIfNew("sos_active_$sosId")) return

        NotificationChannels.ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ("sos_$sosId").hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Emergency SOS Alert")
            .setContentText("$patientName activated an Emergency SOS alert. Open MemoryBridge AI to review and acknowledge.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "$patientName activated an Emergency SOS alert. Open MemoryBridge AI to review details and contact them."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(("sos_$sosId").hashCode(), notification)
        }
    }

    fun showSosAcknowledgedForPatient(
        context: Context,
        sosId: String,
        caregiverName: String
    ) {
        if (!NotificationChannels.isNotificationPermissionGranted(context)) return
        if (!markIfNew("sos_ack_$sosId")) return

        NotificationChannels.ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ("sos_ack_$sosId").hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Caregiver Acknowledged SOS")
            .setContentText("$caregiverName has seen your alert and is checking in.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(("sos_ack_$sosId").hashCode(), notification)
        }
    }

    fun showNewMessageNotification(
        context: Context,
        messageId: String,
        senderName: String
    ) {
        if (!NotificationChannels.isNotificationPermissionGranted(context)) return
        if (!markIfNew("msg_$messageId")) return

        NotificationChannels.ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ("msg_$messageId").hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Privacy-safe notification: does NOT display message contents on the lock screen
        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("New Care Message")
            .setContentText("You have a new message from $senderName in MemoryBridge AI.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(("msg_$messageId").hashCode(), notification)
        }
    }
}
