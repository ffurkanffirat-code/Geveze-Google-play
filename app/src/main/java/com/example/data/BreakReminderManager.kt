package com.example.data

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
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Tracks continuous active driving duration (via real GPS movement or manual trip timer),
 * real accumulated GPS distance, and triggers timely rest/break reminders + notifications.
 */
class BreakReminderManager(private val context: Context) {

    companion object {
        private const val CHANNEL_ID = "yolmedya_break_reminders"
        private const val NOTIFICATION_ID = 4102
        const val MOVING_THRESHOLD_KMH = 5.0f
        const val SNOOZE_MINUTES = 15
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(BreakReminderState())
    val state: StateFlow<BreakReminderState> = _state.asStateFlow()

    @Volatile
    private var currentSpeedKmh = 0f
    @Volatile
    private var lastNotificationShownForSeconds = -1L

    init {
        createNotificationChannel()
        startTicker()
    }

    fun applyPreferences(enabled: Boolean, intervalMinutes: Int, completedBreaks: Int) {
        _state.update { current ->
            val safeInterval = intervalMinutes.coerceIn(15, 180)
            val targetSec = safeInterval * 60L + current.snoozeExtraSeconds
            val due = enabled && current.continuousDriveSeconds >= targetSec
            current.copy(
                enabled = enabled,
                intervalMinutes = safeInterval,
                completedBreaks = completedBreaks,
                isBreakDue = due,
            )
        }
    }

    fun onGpsTelemetry(telemetry: GpsTelemetry) {
        currentSpeedKmh = if (telemetry.hasFix) telemetry.speedKmh else 0f
        _state.update { current ->
            current.copy(
                tripDistanceKm = telemetry.tripDistanceKm,
            )
        }
    }

    fun toggleManualTimer() {
        _state.update { current ->
            current.copy(isTimerManuallyRunning = !current.isTimerManuallyRunning)
        }
    }

    fun snoozeBreak() {
        _state.update { current ->
            current.copy(
                snoozeExtraSeconds = current.snoozeExtraSeconds + SNOOZE_MINUTES * 60L,
                isBreakDue = false,
                bannerDismissed = false,
            )
        }
        dismissNotification()
    }

    fun dismissBannerTemporarily() {
        _state.update { it.copy(bannerDismissed = true) }
    }

    fun markBreakTaken() {
        lastNotificationShownForSeconds = -1L
        _state.update { current ->
            current.copy(
                continuousDriveSeconds = 0L,
                snoozeExtraSeconds = 0L,
                isBreakDue = false,
                bannerDismissed = false,
                completedBreaks = current.completedBreaks + 1,
            )
        }
        dismissNotification()
    }

    private fun startTicker() {
        scope.launch {
            while (true) {
                delay(1000L)
                var shouldNotify = false
                var minutesElapsed = 0
                var distanceKm = 0f

                _state.update { current ->
                    val isDriving = current.isTimerManuallyRunning || currentSpeedKmh >= MOVING_THRESHOLD_KMH
                    if (!isDriving) return@update current

                    val nextSeconds = current.continuousDriveSeconds + 1L
                    val targetSeconds = current.intervalMinutes * 60L + current.snoozeExtraSeconds
                    val isDue = current.enabled && nextSeconds >= targetSeconds
                    val becameDue = isDue && (!current.isBreakDue || (nextSeconds - lastNotificationShownForSeconds) >= 600L)

                    if (becameDue) {
                        shouldNotify = true
                        minutesElapsed = (nextSeconds / 60L).toInt()
                        distanceKm = current.tripDistanceKm
                        lastNotificationShownForSeconds = nextSeconds
                    }

                    current.copy(
                        continuousDriveSeconds = nextSeconds,
                        isAutoDrivingDetected = currentSpeedKmh >= MOVING_THRESHOLD_KMH,
                        isBreakDue = isDue,
                        bannerDismissed = if (becameDue) false else current.bannerDismissed,
                    )
                }

                if (shouldNotify) {
                    sendBreakNotification(minutesElapsed, distanceKm)
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.break_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.break_channel_desc)
                enableVibration(true)
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    private fun sendBreakNotification(minutesElapsed: Int, distanceKm: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val body = if (distanceKm >= 0.5f) {
            "$minutesElapsed dakikadır (${"%.1f".format(distanceKm)} km) kesintisiz sürüyorsunuz. Güvenliğiniz için kısa bir mola verin."
        } else {
            "$minutesElapsed dakikadır yoldasınız. Güvenliğiniz için 10-15 dakika mola vermeniz önerilir."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Mola Zamanı • YolMedya")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun dismissNotification() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }
}
