package com.example.worker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import com.example.R

class NotificationHelper(
    private val context: Context
) {
    companion object {
        const val CHANNEL_ID = "apk_decompile_channel"
        const val CHANNEL_NAME = "APK Operations"
        const val DECOMPILE_NOTIFICATION_ID = 1001
        const val RESULT_NOTIFICATION_ID = 1002
        const val BUILD_NOTIFICATION_ID = 1003
        const val BUILD_RESULT_NOTIFICATION_ID = 1004
    }

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureChannelExists()
    }

    private fun ensureChannelExists() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows progress for on-device APK decompilation and building"
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun createForegroundInfo(
        progress: Int,
        detail: String,
        title: String = "Decompiling...",
        notificationId: Int = DECOMPILE_NOTIFICATION_ID
    ): ForegroundInfo {
        val notification = buildProgressNotification(title, progress, detail)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    fun updateProgressNotification(
        progress: Int,
        detail: String,
        title: String = "Decompiling...",
        notificationId: Int = DECOMPILE_NOTIFICATION_ID
    ) {
        try {
            notificationManager.notify(
                notificationId,
                buildProgressNotification(title, progress, detail)
            )
        } catch (_: SecurityException) {
            // Notification permission not granted on Android 13+
        }
    }

    fun showResultNotification(
        success: Boolean,
        message: String,
        successTitle: String = "Decompilation Complete",
        failureTitle: String = "Decompilation Failed",
        notificationId: Int = RESULT_NOTIFICATION_ID
    ) {
        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(if (success) successTitle else failureTitle)
                .setContentText(message)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            notificationManager.notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Notification permission not granted on Android 13+
        }
    }

    fun cancelNotification(notificationId: Int) {
        notificationManager.cancel(notificationId)
    }

    private fun buildProgressNotification(title: String, progress: Int, detail: String): Notification {
        val clamped = progress.coerceIn(0, 100)
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(detail.ifBlank { "Processing APK on-device…" })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, clamped, clamped == 0)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
