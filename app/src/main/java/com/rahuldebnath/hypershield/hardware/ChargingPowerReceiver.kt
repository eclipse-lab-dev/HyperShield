package com.rahuldebnath.hypershield.hardware

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rahuldebnath.hypershield.data.HyperShieldPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles charger connect/disconnect broadcasts even when the app UI is closed.
 * Immediately clears the capsule & glow overlay on unplug, and starts
 * [ChargingCapsuleService] on plug-in when enabled.
 */
class ChargingPowerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext ?: context

        when (action) {
            Intent.ACTION_POWER_DISCONNECTED -> {
                LiveChargingCapsuleManager.clearAllChargingUi(appContext)
                SmartChargingMonitor.resetCycle()
                ChargingCapsuleService.stop(appContext)
            }
            Intent.ACTION_POWER_CONNECTED -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        if (!LiveChargingCapsuleManager.isActuallyCharging(appContext)) {
                            LiveChargingCapsuleManager.clearAllChargingUi(appContext)
                            ChargingCapsuleService.stop(appContext)
                            return@launch
                        }
                        HardwareTelemetry.resetChargingSessionPeak()
                        val state = HyperShieldPreferences(appContext).readSnapshot()
                        if (!state.liveChargingCapsuleEnabled && !state.smartChargeAlarmEnabled) {
                            return@launch
                        }
                        val battery = HardwareTelemetry.getBatteryTelemetry(appContext)
                        if (state.liveChargingCapsuleEnabled && LiveCapsuleSupport.isSupported(appContext)) {
                            LiveChargingCapsuleManager.onBatteryUpdate(
                                context = appContext,
                                battery = battery,
                                enabled = true,
                                compactMode = state.capsuleCompactMode,
                                forceUpdate = true,
                            )
                            ChargingGlowOverlay.onPowerConnected(
                                context = appContext,
                                battery = battery,
                                capsuleEnabled = true,
                                mode = state.chargingGlowMode,
                                widthDp = state.chargingCapsuleWidthDp,
                                heightDp = state.chargingCapsuleHeightDp,
                                topOffsetDp = state.chargingCapsuleTopOffsetDp,
                            )
                        }
                        ChargingCapsuleService.sync(appContext, state, forceUpdate = true)
                    } catch (_: Exception) {
                        // Safe no-op on transient DataStore errors
                    } finally {
                        runCatching { pendingResult.finish() }
                    }
                }
            }
        }
    }
}
