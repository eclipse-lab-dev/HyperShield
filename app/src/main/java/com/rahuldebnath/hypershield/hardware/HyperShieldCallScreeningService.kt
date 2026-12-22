package com.rahuldebnath.hypershield.hardware

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.HyperShieldPreferences
import com.rahuldebnath.hypershield.gameturbo.FloatingFpsService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Zero-root, Play-Protect-safe Dual-SIM Call Blocker powered by Android's official
 * [CallScreeningService] (`RoleManager.ROLE_CALL_SCREENING`).
 */
class HyperShieldCallScreeningService : CallScreeningService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            allowCall(callDetails)
            return
        }

        // Never interfere with outgoing calls
        val isIncoming = try {
            callDetails.callDirection == Call.Details.DIRECTION_INCOMING
        } catch (_: Throwable) {
            true
        }
        if (!isIncoming) {
            allowCall(callDetails)
            return
        }

        val appCtx = applicationContext
        val handleId = try {
            callDetails.accountHandle?.id
        } catch (_: Throwable) {
            null
        }

        serviceScope.launch {
            val prefs = HyperShieldPreferences(appCtx)
            val state = try {
                withTimeoutOrNull(1_200L) { prefs.readSnapshot() }
            } catch (_: Throwable) {
                null
            }

            if (state == null) {
                allowCall(callDetails)
                return@launch
            }

            val manualTarget = state.callBlockTarget
            val gameActive = if (manualTarget == CallBlockTarget.OFF && state.autoBlockCallsInGames) {
                isSelectedGameInForeground(appCtx, state.autoFpsGamePackages)
            } else {
                false
            }

            val effectiveTarget = when {
                manualTarget != CallBlockTarget.OFF -> manualTarget
                gameActive -> CallBlockTarget.BOTH
                else -> CallBlockTarget.OFF
            }

            if (effectiveTarget == CallBlockTarget.OFF) {
                allowCall(callDetails)
                return@launch
            }

            val simSlot = CallBlockerHelper.resolveSimSlotFromHandleId(appCtx, handleId)
            val shouldBlock = when (effectiveTarget) {
                CallBlockTarget.OFF -> false
                CallBlockTarget.BOTH -> true
                CallBlockTarget.SIM_1 -> simSlot == 0 || (simSlot == null && state.fallbackBlockUnknownSim)
                CallBlockTarget.SIM_2 -> simSlot == 1 || (simSlot == null && state.fallbackBlockUnknownSim)
            }

            if (shouldBlock) {
                val rejectResponse = CallResponse.Builder()
                    .setDisallowCall(true)
                    .setRejectCall(true)
                    .setSkipCallLog(false)
                    .setSkipNotification(false)
                    .build()
                try {
                    respondToCall(callDetails, rejectResponse)
                } catch (_: Throwable) {
                    // Safely ignore if telecom tore down the call early
                }
                try {
                    prefs.incrementBlockedCallCount()
                } catch (_: Throwable) {
                    // Non-fatal counter update failure
                }
            } else {
                allowCall(callDetails)
            }
        }
    }

    private fun allowCall(callDetails: Call.Details) {
        try {
            val response = CallResponse.Builder()
                .setDisallowCall(false)
                .build()
            respondToCall(callDetails, response)
        } catch (_: Throwable) {
            // Safely ignore if telecom tore down the call early
        }
    }

    private fun isSelectedGameInForeground(context: Context, selectedPackages: Set<String>): Boolean {
        if (selectedPackages.isEmpty()) return false

        // Fast path: live state maintained by FloatingFpsService while active
        val serviceActivePkg = FloatingFpsService.activeGamePackage
        if (serviceActivePkg != null && serviceActivePkg in selectedPackages) {
            return true
        }

        // Fallback: UsageStatsManager query when the overlay service is stopped
        if (!HardwareTelemetry.hasUsageStatsPermission(context)) return false
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return false
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(now - 60_000L, now)
            val event = UsageEvents.Event()
            var latestPkg: String? = null
            var latestTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForegroundEvent = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                if (isForegroundEvent && event.timeStamp >= latestTs) {
                    latestTs = event.timeStamp
                    latestPkg = event.packageName
                }
            }
            latestPkg != null && latestPkg in selectedPackages
        } catch (_: Throwable) {
            false
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
