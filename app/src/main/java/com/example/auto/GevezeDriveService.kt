package com.example.auto

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.YolMedyaApp
import com.example.data.LocationTracker

/**
 * Keeps high-accuracy GPS alive while Android Auto or turn-by-turn navigation is active,
 * including when the phone screen is off.
 */
class GevezeDriveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopDriveInternal()
            return START_NOT_STICKY
        }
        val started = runCatching { startAsForeground() }.isSuccess
        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }
        val app = application as? YolMedyaApp
        app?.container?.locationTracker?.startTracking(LocationTracker.HOLDER_DRIVE)
        return START_STICKY
    }

    override fun onDestroy() {
        val app = application as? YolMedyaApp
        app?.container?.locationTracker?.stopTracking(LocationTracker.HOLDER_DRIVE)
        super.onDestroy()
    }

    private fun startAsForeground() {
        ensureChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopDriveInternal() {
        val app = application as? YolMedyaApp
        app?.container?.locationTracker?.stopTracking(LocationTracker.HOLDER_DRIVE)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.drive_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.drive_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val launch = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_car_recenter)
            .setContentTitle(getString(R.string.drive_notification_title))
            .setContentText(getString(R.string.drive_notification_text))
            .setContentIntent(launch)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.example.auto.STOP_DRIVE"
        private const val CHANNEL_ID = "geveze_drive_location"
        private const val NOTIFICATION_ID = 4108

        fun start(context: Context) {
            val intent = Intent(context, GevezeDriveService::class.java)
            // startForegroundService can be rejected while the phone UI is in the background.
            // Callers still keep GPS through LocationTracker holders if this start fails.
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            // stopService works from the background; startService(ACTION_STOP) does not.
            runCatching { context.stopService(Intent(context, GevezeDriveService::class.java)) }
        }
    }
}
