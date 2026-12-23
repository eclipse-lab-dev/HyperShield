package com.rahuldebnath.hypershield.hardware

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.HyperShieldPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Backup incoming call rejector using official [TelecomManager.endCall] on Android 9+.
 * Strictly respects the selected SIM target (`SIM_1` / `SIM_2` / `BOTH`) via
 * [CallBlockerHelper.detectRingingSimSlot] and never blindly rejects calls on the unblocked SIM.
 */
class PhoneStateCallBlockerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val stateExtra = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        if (stateExtra != TelephonyManager.EXTRA_STATE_RINGING) return

        if (!CallBlockerHelper.hasAnswerPhoneCallsPermission(context) ||
            !CallBlockerHelper.hasReadPhoneStatePermission(context)
        ) {
            return
        }

        val appCtx = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = HyperShieldPreferences(appCtx)
                val state = withTimeoutOrNull(1_000L) { prefs.readSnapshot() } ?: return@launch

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
                if (effectiveTarget == CallBlockTarget.OFF) return@launch

                delay(150L)

                val lastScreenedReject = HyperShieldCallScreeningService.lastScreenedRejectElapsedMs
                if (lastScreenedReject > 0L &&
                    SystemClock.elapsedRealtime() - lastScreenedReject < 1_500L
                ) {
                    return@launch
                }

                // Strictly verify ringing SIM slot before ever invoking TelecomManager.endCall()
                val slot = CallBlockerHelper.detectRingingSimSlot(
                    context = appCtx,
                    intent = intent,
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

                if (!shouldBlock) {
                    runCatching {
                        prefs.recordCallBlockerDecision(
                            event = "Allowed • $simLabel (Target: ${effectiveTarget.label})",
                            incrementBlocked = false,
                        )
                    }
                    return@launch
                }

                val ended = endRingingCallSafely(appCtx)
                if (ended) {
                    val event = when {
                        gameActive && manualTarget == CallBlockTarget.OFF ->
                            "Blocked • Backup Game Mode ($simLabel, slot=$slot)"
                        effectiveTarget == CallBlockTarget.BOTH && slot == -1 ->
                            "Blocked • Backup Both SIMs (slot=$slot)"
                        else ->
                            "Blocked • Backup $simLabel (slot=$slot)"
                    }
                    runCatching {
                        prefs.recordCallBlockerDecision(
                            event = event,
                            incrementBlocked = true,
                        )
                    }
                }
            } catch (_: Throwable) {
                // Safe non-fatal fallback failure
            } finally {
                pendingResult.finish()
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun endRingingCallSafely(context: Context): Boolean {
        return runCatching {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                ?: return@runCatching false
            telecomManager.endCall()
        }.getOrDefault(false)
    }
}
