package com.rahuldebnath.hypershield.hardware

import android.os.Build
import android.os.SystemClock
import android.telecom.Call
import android.telecom.CallScreeningService
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.HyperShieldPreferences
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
        val accountHandle = try {
            callDetails.accountHandle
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
                CallBlockerHelper.isSelectedGameInForeground(appCtx, state.autoFpsGamePackages)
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
                recordEvent(prefs, "Allowed • Mode OFF", incrementBlocked = false)
                return@launch
            }

            val slot = CallBlockerHelper.detectRingingSimSlot(
                context = appCtx,
                accountHandle = accountHandle,
            )
            val shouldBlock = when (effectiveTarget) {
                CallBlockTarget.OFF -> false
                CallBlockTarget.BOTH -> true
                CallBlockTarget.SIM_1 -> slot == 0 || (slot == -1 && state.fallbackBlockUnknownSim)
                CallBlockTarget.SIM_2 -> slot == 1 || (slot == -1 && state.fallbackBlockUnknownSim)
            }

            val simLabel = when (slot) {
                0 -> "SIM 1"
                1 -> "SIM 2"
                else -> "Unknown SIM"
            }

            if (shouldBlock) {
                lastScreenedRejectElapsedMs = SystemClock.elapsedRealtime()
                val rejectResponse = CallResponse.Builder()
                    .setDisallowCall(true)
                    .setRejectCall(true)
                    .setSilenceCall(true)
                    .setSkipCallLog(false)
                    .setSkipNotification(true)
                    .build()
                try {
                    respondToCall(callDetails, rejectResponse)
                } catch (_: Throwable) {
                    // Safely ignore if telecom tore down the call early
                }
                val reason = when {
                    gameActive && manualTarget == CallBlockTarget.OFF -> "Blocked • Game Mode ($simLabel, slot=$slot)"
                    effectiveTarget == CallBlockTarget.BOTH && slot == -1 -> "Blocked • Both SIMs (slot=$slot)"
                    else -> "Blocked • $simLabel (slot=$slot)"
                }
                recordEvent(prefs, reason, incrementBlocked = true)
            } else {
                allowCall(callDetails)
                recordEvent(prefs, "Allowed • $simLabel (Target: ${effectiveTarget.label})", incrementBlocked = false)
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

    private suspend fun recordEvent(
        prefs: HyperShieldPreferences,
        event: String,
        incrementBlocked: Boolean,
    ) {
        try {
            prefs.recordCallBlockerDecision(event = event, incrementBlocked = incrementBlocked)
        } catch (_: Throwable) {
            // Non-fatal event logging failure
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile
        var lastScreenedRejectElapsedMs: Long = 0L
    }
}
