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
 * Only fires when `ANSWER_PHONE_CALLS` and `READ_PHONE_STATE` are granted, blocking is active
 * for Both SIMs / masked fallback / in-game auto-block, and [HyperShieldCallScreeningService]
 * did not already reject the call within 150ms.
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

                val shouldBackupBlock = when {
                    state.callBlockTarget == CallBlockTarget.BOTH -> true
                    state.callBlockTarget != CallBlockTarget.OFF && state.fallbackBlockUnknownSim -> true
                    state.autoBlockCallsInGames &&
                        CallBlockerHelper.isSelectedGameInForeground(appCtx, state.autoFpsGamePackages) -> true
                    else -> false
                }
                if (!shouldBackupBlock) return@launch

                delay(150L)

                val lastScreenedReject = HyperShieldCallScreeningService.lastScreenedRejectElapsedMs
                if (lastScreenedReject > 0L &&
                    SystemClock.elapsedRealtime() - lastScreenedReject < 1_500L
                ) {
                    return@launch
                }

                val ended = endRingingCallSafely(appCtx)
                if (ended) {
                    runCatching {
                        prefs.recordCallBlockerDecision(
                            event = "Blocked • Backup Reject",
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
