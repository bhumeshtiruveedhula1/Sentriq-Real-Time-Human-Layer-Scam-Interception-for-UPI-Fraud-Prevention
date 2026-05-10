package com.upiscamshield.core.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * NotificationHelper
 *
 * Manages notification channels and builds the persistent foreground
 * service notification required by Android for ForegroundService.
 */
@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val FOREGROUND_SERVICE_ID = 1001
        const val CHANNEL_ID_SERVICE = "upi_shield_service"
        const val CHANNEL_ID_ALERTS = "upi_shield_alerts"
    }

    init {
        createChannels()
    }

    fun buildServiceNotification(): Notification {
        return NotificationCompat.Builder(context, CHANNEL_ID_SERVICE)
            .setContentTitle("UPI Scam Shield Active")
            .setContentText("Monitoring for social engineering scams")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun buildAlertNotification(title: String, body: String): Notification {
        return NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
    }

    private fun createChannels() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID_SERVICE,
                "Shield Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Background fraud detection service" }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID_ALERTS,
                "Scam Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Scam detection alerts" }
        )
    }
}
