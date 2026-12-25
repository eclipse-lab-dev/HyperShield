package com.rahuldebnath.hypershield.hardware

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.rahuldebnath.hypershield.data.CapsuleCompactMode
import com.rahuldebnath.hypershield.data.ChargingGlowMode

/**
 * Monitors battery charging progress against the user's Smart Charging Alarm target
 * and fires a single high-priority notification with sound & vibration per charge cycle.
 */
object SmartChargingMonitor {

    private const val CHANNEL_ID = "hypershield_smart_charging_alarm_channel"
    private const val NOTIFICATION_ID = 2048

    @Volatile
    private var notifiedForCurrentCycle: Boolean = false

    @Volatile
    private var lastNotifiedTargetPercent: Int = -1

    fun evaluate(
        context: Context,
        battery: BatteryTelemetry,
        enabled: Boolean,
        targetPercent: Int,
        liveChargingCapsuleEnabled: Boolean = true,
        capsuleCompactMode: CapsuleCompactMode = CapsuleCompactMode.WATT_ONLY,
        chargingGlowMode: ChargingGlowMode = ChargingGlowMode.BURST,
        capsuleWidthDp: Int = com.rahuldebnath.hypershield.data.HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_WIDTH_DP,
        capsuleHeightDp: Int = com.rahuldebnath.hypershield.data.HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_HEIGHT_DP,
        capsuleTopOffsetDp: Int = com.rahuldebnath.hypershield.data.HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_TOP_OFFSET_DP,
    ) {
        runCatching {
            val appContext = context.applicationContext ?: context
            val isActuallyCharging = LiveChargingCapsuleManager.isActuallyCharging(appContext)
            if (!isActuallyCharging) {
                LiveChargingCapsuleManager.clearAllChargingUi(appContext)
                notifiedForCurrentCycle = false
                lastNotifiedTargetPercent = -1
                return
            }

            LiveChargingCapsuleManager.onBatteryUpdate(
                context = appContext,
                battery = battery,
                enabled = liveChargingCapsuleEnabled,
                compactMode = capsuleCompactMode,
            )
            ChargingGlowOverlay.onBatteryUpdate(
                context = appContext,
                battery = battery,
                capsuleEnabled = liveChargingCapsuleEnabled,
                mode = chargingGlowMode,
                widthDp = capsuleWidthDp,
                heightDp = capsuleHeightDp,
                topOffsetDp = capsuleTopOffsetDp,
            )

            if (!enabled || !battery.isCharging) {
                // Reset cleanly when unplugged or alarm disabled so the next charge cycle alerts once
                notifiedForCurrentCycle = false
                lastNotifiedTargetPercent = -1
                return
            }

            // If user raised the target above the current level during the same session, re-arm it
            if (battery.levelPercent < targetPercent) {
                notifiedForCurrentCycle = false
                return
            }

            if (notifiedForCurrentCycle && lastNotifiedTargetPercent == targetPercent) {
                return
            }

            notifiedForCurrentCycle = true
            lastNotifiedTargetPercent = targetPercent
            fireTargetReachedNotification(appContext, battery.levelPercent, targetPercent)
        }
    }

    fun resetCycle() {
        notifiedForCurrentCycle = false
        lastNotifiedTargetPercent = -1
    }

    private fun fireTargetReachedNotification(
        context: Context,
        currentPercent: Int,
        targetPercent: Int,
    ) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return

            ensureHighPriorityChannel(context, nm)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                108,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_shield)
                .setContentTitle("Battery reached $currentPercent% (Target $targetPercent%)")
                .setContentText(context.getString(R.string.smart_charge_notification_text))
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        context.getString(R.string.smart_charge_notification_text),
                    ),
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setSound(defaultSound)
                .setVibrate(longArrayOf(0L, 220L, 120L, 220L))
                .setDefaults(NotificationCompat.DEFAULT_LIGHTS)
                .setAutoCancel(true)
                .setContentIntent(contentPendingIntent)
                .build()

            nm.notify(NOTIFICATION_ID, notification)
            triggerSubtleChargeVibration(context)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS denied on Android 13+; fall back to gentle vibration only
            triggerSubtleChargeVibration(context)
        } catch (_: Exception) {
            // Safe fallback
        }
    }

    private fun ensureHighPriorityChannel(context: Context, nm: NotificationManager) {
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.smart_charge_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.smart_charge_channel_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 220L, 120L, 220L)
            setSound(soundUri, audioAttributes)
        }
        nm.createNotificationChannel(channel)
    }

    private fun triggerSubtleChargeVibration(context: Context) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                    ?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 180L, 100L, 180L), -1),
            )
        } catch (_: Exception) {
            // Device may not have a vibrator or permission blocked
        }
    }
}
