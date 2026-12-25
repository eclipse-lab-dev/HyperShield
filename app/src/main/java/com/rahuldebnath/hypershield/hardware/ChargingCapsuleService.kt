package com.rahuldebnath.hypershield.hardware

import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.rahuldebnath.hypershield.data.CapsuleCompactMode
import com.rahuldebnath.hypershield.data.ChargingGlowMode
import com.rahuldebnath.hypershield.data.HyperShieldPreferences
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight charging-only foreground service that keeps the Live Charging Capsule
 * wattage & percentage updated every 3 seconds while the screen is ON and a charger
 * is physically connected, and immediately tears down on unplug.
 */
class ChargingCapsuleService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null
    private var receiverRegistered = false

    @Volatile
    private var capsuleEnabled: Boolean = true

    @Volatile
    private var compactMode: CapsuleCompactMode = CapsuleCompactMode.WATT_ONLY

    @Volatile
    private var glowMode: ChargingGlowMode = ChargingGlowMode.BURST

    @Volatile
    private var capsuleWidthDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_WIDTH_DP

    @Volatile
    private var capsuleHeightDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_HEIGHT_DP

    @Volatile
    private var capsuleTopOffsetDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_TOP_OFFSET_DP

    @Volatile
    private var smartChargeAlarmEnabled: Boolean = false

    @Volatile
    private var smartChargeTargetPercent: Int = HyperShieldSettingsState.DEFAULT_SMART_CHARGE_TARGET_PERCENT

    private val chargingEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_POWER_DISCONNECTED -> {
                    LiveChargingCapsuleManager.clearAllChargingUi(applicationContext)
                    SmartChargingMonitor.resetCycle()
                    stopPolling()
                    stopSelf()
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    if (!LiveChargingCapsuleManager.isActuallyCharging(applicationContext)) {
                        LiveChargingCapsuleManager.clearAllChargingUi(applicationContext)
                        SmartChargingMonitor.resetCycle()
                        stopPolling()
                        stopSelf()
                        return
                    }
                    if (!capsuleEnabled) {
                        LiveChargingCapsuleManager.clear(applicationContext)
                        ChargingGlowOverlay.clear(applicationContext)
                        if (!smartChargeAlarmEnabled) {
                            stopPolling()
                            stopSelf()
                        }
                        return
                    }
                    dispatchChargingSample(forceCapsule = false)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    stopPolling()
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (!LiveChargingCapsuleManager.isActuallyCharging(applicationContext)) {
                        LiveChargingCapsuleManager.clearAllChargingUi(applicationContext)
                        SmartChargingMonitor.resetCycle()
                        stopPolling()
                        stopSelf()
                        return
                    }
                    dispatchChargingSample(forceCapsule = true)
                    startPollingIfEligible()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning.set(true)
        ensureChannel()
        startForegroundSafe()
        registerChargingReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopPolling()
            stopSelf()
            return START_NOT_STICKY
        }

        isRunning.set(true)
        startForegroundSafe()

        if (intent != null) {
            applyExtras(intent)
            if (!LiveChargingCapsuleManager.isActuallyCharging(applicationContext)) {
                LiveChargingCapsuleManager.clearAllChargingUi(applicationContext)
                SmartChargingMonitor.resetCycle()
                stopPolling()
                stopSelf()
                return START_NOT_STICKY
            }
            if (!capsuleEnabled && !smartChargeAlarmEnabled) {
                LiveChargingCapsuleManager.clear(applicationContext)
                ChargingGlowOverlay.clear(applicationContext)
                stopPolling()
                stopSelf()
                return START_NOT_STICKY
            }
            dispatchChargingSample(forceCapsule = intent.getBooleanExtra(EXTRA_FORCE_UPDATE, false))
            startPollingIfEligible()
        } else {
            serviceScope.launch {
                val state = runCatching {
                    HyperShieldPreferences(applicationContext).readSnapshot()
                }.getOrNull()
                if (state != null) {
                    applySettingsState(state)
                }
                if (!LiveChargingCapsuleManager.isActuallyCharging(applicationContext)) {
                    LiveChargingCapsuleManager.clearAllChargingUi(applicationContext)
                    SmartChargingMonitor.resetCycle()
                    stopPolling()
                    stopSelf()
                    return@launch
                }
                if (!capsuleEnabled && !smartChargeAlarmEnabled) {
                    LiveChargingCapsuleManager.clear(applicationContext)
                    ChargingGlowOverlay.clear(applicationContext)
                    stopPolling()
                    stopSelf()
                    return@launch
                }
                dispatchChargingSample(forceCapsule = true)
                startPollingIfEligible()
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopPolling()
        unregisterChargingReceiver()
        isRunning.set(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun applyExtras(intent: Intent) {
        if (intent.hasExtra(EXTRA_CAPSULE_ENABLED)) {
            capsuleEnabled = intent.getBooleanExtra(EXTRA_CAPSULE_ENABLED, capsuleEnabled)
        }
        intent.getStringExtra(EXTRA_COMPACT_MODE)?.let {
            compactMode = CapsuleCompactMode.fromId(it)
        }
        intent.getStringExtra(EXTRA_GLOW_MODE)?.let {
            glowMode = ChargingGlowMode.fromId(it)
        }
        if (intent.hasExtra(EXTRA_WIDTH_DP)) {
            capsuleWidthDp = intent.getIntExtra(EXTRA_WIDTH_DP, capsuleWidthDp)
        }
        if (intent.hasExtra(EXTRA_HEIGHT_DP)) {
            capsuleHeightDp = intent.getIntExtra(EXTRA_HEIGHT_DP, capsuleHeightDp)
        }
        if (intent.hasExtra(EXTRA_TOP_OFFSET_DP)) {
            capsuleTopOffsetDp = intent.getIntExtra(EXTRA_TOP_OFFSET_DP, capsuleTopOffsetDp)
        }
        if (intent.hasExtra(EXTRA_SMART_CHARGE_ENABLED)) {
            smartChargeAlarmEnabled = intent.getBooleanExtra(EXTRA_SMART_CHARGE_ENABLED, smartChargeAlarmEnabled)
        }
        if (intent.hasExtra(EXTRA_SMART_CHARGE_TARGET)) {
            smartChargeTargetPercent = intent.getIntExtra(EXTRA_SMART_CHARGE_TARGET, smartChargeTargetPercent)
        }
    }

    private fun applySettingsState(state: HyperShieldSettingsState) {
        capsuleEnabled = state.liveChargingCapsuleEnabled
        compactMode = state.capsuleCompactMode
        glowMode = state.chargingGlowMode
        capsuleWidthDp = state.chargingCapsuleWidthDp
        capsuleHeightDp = state.chargingCapsuleHeightDp
        capsuleTopOffsetDp = state.chargingCapsuleTopOffsetDp
        smartChargeAlarmEnabled = state.smartChargeAlarmEnabled
        smartChargeTargetPercent = state.smartChargeTargetPercent
    }

    private fun startPollingIfEligible() {
        if (!isScreenInteractive(applicationContext)) {
            stopPolling()
            return
        }
        if (pollingJob?.isActive == true) return
        pollingJob = serviceScope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                if (!isScreenInteractive(applicationContext)) {
                    break
                }
                if (!LiveChargingCapsuleManager.isActuallyCharging(applicationContext)) {
                    LiveChargingCapsuleManager.clearAllChargingUi(applicationContext)
                    SmartChargingMonitor.resetCycle()
                    stopSelf()
                    break
                }
                if (!capsuleEnabled && !smartChargeAlarmEnabled) {
                    LiveChargingCapsuleManager.clear(applicationContext)
                    ChargingGlowOverlay.clear(applicationContext)
                    stopSelf()
                    break
                }
                dispatchChargingSample(forceCapsule = false)
            }
        }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun dispatchChargingSample(forceCapsule: Boolean) {
        if (!LiveChargingCapsuleManager.isActuallyCharging(applicationContext)) {
            LiveChargingCapsuleManager.clearAllChargingUi(applicationContext)
            SmartChargingMonitor.resetCycle()
            stopPolling()
            stopSelf()
            return
        }
        val battery = HardwareTelemetry.getBatteryTelemetry(applicationContext)
        if (capsuleEnabled && LiveCapsuleSupport.isSupported(applicationContext)) {
            LiveChargingCapsuleManager.onBatteryUpdate(
                context = applicationContext,
                battery = battery,
                enabled = true,
                compactMode = compactMode,
                forceUpdate = forceCapsule,
            )
        }
        SmartChargingMonitor.evaluate(
            context = applicationContext,
            battery = battery,
            enabled = smartChargeAlarmEnabled,
            targetPercent = smartChargeTargetPercent,
            liveChargingCapsuleEnabled = capsuleEnabled,
            capsuleCompactMode = compactMode,
            chargingGlowMode = glowMode,
            capsuleWidthDp = capsuleWidthDp,
            capsuleHeightDp = capsuleHeightDp,
            capsuleTopOffsetDp = capsuleTopOffsetDp,
        )
    }

    private fun registerChargingReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                chargingEventReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    private fun unregisterChargingReceiver() {
        if (!receiverRegistered) return
        receiverRegistered = false
        runCatching {
            unregisterReceiver(chargingEventReceiver)
        }
    }

    private fun ensureChannel() {
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(SERVICE_CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                SERVICE_CHANNEL_ID,
                getString(R.string.charging_service_channel_name),
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = getString(R.string.charging_service_channel_desc)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun startForegroundSafe() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPending = runCatching {
            PendingIntent.getActivity(
                this,
                2105,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }.getOrNull()

        val notification = NotificationCompat.Builder(this, SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(getString(R.string.charging_service_notification_title))
            .setContentText(getString(R.string.charging_service_notification_text))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .apply {
                if (contentPending != null) setContentIntent(contentPending)
            }
            .build()

        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, SERVICE_NOTIFICATION_ID, notification, fgsType)
        }
    }

    private fun isScreenInteractive(context: Context): Boolean {
        val pm = runCatching {
            context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        }.getOrNull() ?: return true
        return runCatching { pm.isInteractive }.getOrDefault(true)
    }

    companion object {
        private const val SERVICE_CHANNEL_ID = "hypershield_charging_capsule_service"
        private const val SERVICE_NOTIFICATION_ID = 2104
        private const val POLL_INTERVAL_MS = 3_000L

        const val ACTION_SYNC = "com.rahuldebnath.hypershield.action.CHARGING_CAPSULE_SYNC"
        const val ACTION_STOP = "com.rahuldebnath.hypershield.action.CHARGING_CAPSULE_STOP"

        private const val EXTRA_CAPSULE_ENABLED = "extra_capsule_enabled"
        private const val EXTRA_COMPACT_MODE = "extra_compact_mode"
        private const val EXTRA_GLOW_MODE = "extra_glow_mode"
        private const val EXTRA_WIDTH_DP = "extra_width_dp"
        private const val EXTRA_HEIGHT_DP = "extra_height_dp"
        private const val EXTRA_TOP_OFFSET_DP = "extra_top_offset_dp"
        private const val EXTRA_SMART_CHARGE_ENABLED = "extra_smart_charge_enabled"
        private const val EXTRA_SMART_CHARGE_TARGET = "extra_smart_charge_target"
        private const val EXTRA_FORCE_UPDATE = "extra_force_update"

        val isRunning = AtomicBoolean(false)
        private val companionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun sync(
            context: Context,
            state: HyperShieldSettingsState,
            forceUpdate: Boolean = false,
        ) {
            val appContext = context.applicationContext ?: context
            val actuallyCharging = LiveChargingCapsuleManager.isActuallyCharging(appContext)
            if (!actuallyCharging) {
                LiveChargingCapsuleManager.clearAllChargingUi(appContext)
                stop(appContext)
                return
            }

            val shouldKeepRunning = (state.liveChargingCapsuleEnabled && LiveCapsuleSupport.isSupported(appContext)) ||
                state.smartChargeAlarmEnabled
            if (!shouldKeepRunning) {
                LiveChargingCapsuleManager.clear(appContext)
                ChargingGlowOverlay.clear(appContext)
                stop(appContext)
                return
            }

            val intent = Intent(appContext, ChargingCapsuleService::class.java).apply {
                action = ACTION_SYNC
                putExtra(EXTRA_CAPSULE_ENABLED, state.liveChargingCapsuleEnabled)
                putExtra(EXTRA_COMPACT_MODE, state.capsuleCompactMode.id)
                putExtra(EXTRA_GLOW_MODE, state.chargingGlowMode.id)
                putExtra(EXTRA_WIDTH_DP, state.chargingCapsuleWidthDp)
                putExtra(EXTRA_HEIGHT_DP, state.chargingCapsuleHeightDp)
                putExtra(EXTRA_TOP_OFFSET_DP, state.chargingCapsuleTopOffsetDp)
                putExtra(EXTRA_SMART_CHARGE_ENABLED, state.smartChargeAlarmEnabled)
                putExtra(EXTRA_SMART_CHARGE_TARGET, state.smartChargeTargetPercent)
                putExtra(EXTRA_FORCE_UPDATE, forceUpdate)
            }

            try {
                if (isRunning.get()) {
                    try {
                        appContext.startService(intent)
                    } catch (_: IllegalStateException) {
                        ContextCompat.startForegroundService(appContext, intent)
                    }
                } else {
                    ContextCompat.startForegroundService(appContext, intent)
                }
            } catch (e: Exception) {
                val blocked = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    e is ForegroundServiceStartNotAllowedException) ||
                    e is IllegalStateException ||
                    e is SecurityException
                if (blocked) {
                    // Fall back to direct capsule notification update without crashing
                    LiveChargingCapsuleManager.onBatteryUpdate(
                        context = appContext,
                        enabled = state.liveChargingCapsuleEnabled,
                        compactMode = state.capsuleCompactMode,
                        forceUpdate = forceUpdate,
                    )
                }
            }
        }

        fun syncFromPreferences(context: Context, forceUpdate: Boolean = false) {
            val appContext = context.applicationContext ?: context
            if (!LiveChargingCapsuleManager.isActuallyCharging(appContext)) {
                LiveChargingCapsuleManager.clearAllChargingUi(appContext)
                stop(appContext)
                return
            }
            companionScope.launch {
                val state = runCatching {
                    HyperShieldPreferences(appContext).readSnapshot()
                }.getOrNull() ?: return@launch
                sync(appContext, state, forceUpdate = forceUpdate)
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext ?: context
            if (!isRunning.get()) return
            runCatching {
                appContext.stopService(Intent(appContext, ChargingCapsuleService::class.java))
            }
        }
    }
}
