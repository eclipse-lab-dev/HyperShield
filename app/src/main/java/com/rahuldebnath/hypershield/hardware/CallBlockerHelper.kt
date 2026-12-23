package com.rahuldebnath.hypershield.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.rahuldebnath.hypershield.gameturbo.FloatingFpsService

data class ActiveSimLabel(
    val slotIndex: Int,
    val subscriptionId: Int,
    val carrierName: String,
    val displayLabel: String,
)

object CallBlockerHelper {

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun isCallScreeningRoleHeld(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
            roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        } catch (_: Throwable) {
            false
        }
    }

    fun isCallScreeningRoleAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
            roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
        } catch (_: Throwable) {
            false
        }
    }

    fun createRequestRoleIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val roleManager = context.getSystemService(RoleManager::class.java) ?: return null
            if (!roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) return null
            roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
        } catch (_: Throwable) {
            null
        }
    }

    fun hasReadPhoneStatePermission(context: Context): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE,
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun hasReadContactsPermission(context: Context): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS,
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun hasAnswerPhoneCallsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ANSWER_PHONE_CALLS,
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun getActiveSimLabels(context: Context): List<ActiveSimLabel> {
        if (!hasReadPhoneStatePermission(context)) return emptyList()
        return try {
            val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE)
                as? SubscriptionManager ?: return emptyList()
            val infos = sm.activeSubscriptionInfoList.orEmpty()
            infos.map { info ->
                val slotNum = info.simSlotIndex + 1
                val rawCarrier = info.carrierName?.toString()?.trim().orEmpty()
                val rawDisplay = info.displayName?.toString()?.trim().orEmpty()
                val carrier = when {
                    rawCarrier.isNotBlank() && !rawCarrier.equals("no service", ignoreCase = true) -> rawCarrier
                    rawDisplay.isNotBlank() -> rawDisplay
                    else -> ""
                }
                val label = if (carrier.isNotBlank()) "SIM $slotNum • $carrier" else "SIM $slotNum"
                ActiveSimLabel(
                    slotIndex = info.simSlotIndex,
                    subscriptionId = info.subscriptionId,
                    carrierName = carrier,
                    displayLabel = label,
                )
            }.sortedBy { it.slotIndex }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Detects which SIM slot is currently ringing for an incoming call:
     * returns `0` (SIM 1), `1` (SIM 2), or `-1` (unknown).
     *
     * Evaluation order:
     * - Method A: Per-SIM [TelephonyManager.createForSubscriptionId] call state (most reliable on Xiaomi HyperOS).
     * - Method B: Broadcast [Intent] extras for `ACTION_PHONE_STATE_CHANGED`.
     * - Method C: [PhoneAccountHandle] matching against active subscriptions and call-capable phone accounts.
     */
    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun detectRingingSimSlot(
        context: Context,
        accountHandle: PhoneAccountHandle? = null,
        intent: Intent? = null,
    ): Int {
        val hasPhonePerm = hasReadPhoneStatePermission(context)
        val infos = if (hasPhonePerm) {
            try {
                val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE)
                    as? SubscriptionManager
                sm?.activeSubscriptionInfoList.orEmpty()
            } catch (_: SecurityException) {
                emptyList()
            } catch (_: Throwable) {
                emptyList()
            }
        } else {
            emptyList()
        }

        // Method A: Per-SIM TelephonyManager state (most reliable when accountHandle is masked)
        if (hasPhonePerm && infos.isNotEmpty()) {
            try {
                val baseTm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                if (baseTm != null) {
                    val ringingSlots = mutableSetOf<Int>()
                    for (info in infos) {
                        val slot = info.simSlotIndex
                        if (slot !in 0..1) continue
                        val state = try {
                            val subTm = baseTm.createForSubscriptionId(info.subscriptionId)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                subTm.callStateForSubscription
                            } else {
                                subTm.callState
                            }
                        } catch (_: Throwable) {
                            TelephonyManager.CALL_STATE_IDLE
                        }
                        if (state == TelephonyManager.CALL_STATE_RINGING) {
                            ringingSlots.add(slot)
                        }
                    }
                    if (ringingSlots.size == 1) {
                        return ringingSlots.first()
                    }
                }
            } catch (_: SecurityException) {
                // Continue to fallback methods
            } catch (_: Throwable) {
                // Continue to fallback methods
            }
        }

        // Method B: Broadcast Intent extras (ACTION_PHONE_STATE_CHANGED)
        if (intent != null) {
            val subIdKeys = listOf(
                "subscription",
                "android.telephony.extra.SUBSCRIPTION_INDEX",
            )
            for (key in subIdKeys) {
                val subId = readIntExtraSafely(intent, key) ?: continue
                if (subId < 0) continue
                val matched = infos.firstOrNull { it.subscriptionId == subId }
                if (matched != null && matched.simSlotIndex in 0..1) {
                    return matched.simSlotIndex
                }
            }

            val slotKeys = listOf(
                "android.telephony.extra.SLOT_INDEX",
                "phone",
                "slot",
            )
            for (key in slotKeys) {
                val value = readIntExtraSafely(intent, key) ?: continue
                if (value in 0..1) {
                    return value
                }
                if (value > 1) {
                    val matched = infos.firstOrNull { it.subscriptionId == value }
                    if (matched != null && matched.simSlotIndex in 0..1) {
                        return matched.simSlotIndex
                    }
                }
            }
        }

        // Method C: PhoneAccountHandle matching (CallScreeningService)
        if (accountHandle != null) {
            val slotFromHandle = resolveSimSlotFromHandle(context, accountHandle, infos, hasPhonePerm)
            if (slotFromHandle != null && slotFromHandle in 0..1) {
                return slotFromHandle
            }
        }

        return -1
    }

    /**
     * Resolves the incoming call's SIM slot index (0 = SIM 1, 1 = SIM 2) from
     * `Call.Details.accountHandle?.id`, matching safely against active subscriptions
     * and falling back to `TelecomManager.callCapablePhoneAccounts` index order.
     * Returns null when the OEM masks `accountHandle` or READ_PHONE_STATE is missing.
     */
    @SuppressLint("MissingPermission")
    fun resolveSimSlotFromHandleId(context: Context, handleId: String?): Int? {
        val cleaned = handleId?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        if (!hasReadPhoneStatePermission(context)) return null
        val infos = try {
            val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE)
                as? SubscriptionManager
            sm?.activeSubscriptionInfoList.orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }
        return resolveSimSlotByIdString(context, cleaned, null, infos)
    }

    @SuppressLint("MissingPermission")
    private fun resolveSimSlotFromHandle(
        context: Context,
        accountHandle: PhoneAccountHandle,
        infos: List<android.telephony.SubscriptionInfo>,
        hasPhonePerm: Boolean,
    ): Int? {
        if (!hasPhonePerm) return null
        val cleaned = try {
            accountHandle.id?.trim().orEmpty()
        } catch (_: Throwable) {
            ""
        }
        return resolveSimSlotByIdString(context, cleaned, accountHandle, infos)
    }

    @SuppressLint("MissingPermission")
    private fun resolveSimSlotByIdString(
        context: Context,
        cleanedId: String,
        accountHandle: PhoneAccountHandle?,
        infos: List<android.telephony.SubscriptionInfo>,
    ): Int? {
        return try {
            if (cleanedId.isNotEmpty()) {
                for (info in infos) {
                    val subIdStr = info.subscriptionId.toString()
                    val iccId = info.iccId?.trim().orEmpty()
                    if (cleanedId == subIdStr ||
                        (iccId.isNotEmpty() && cleanedId.equals(iccId, ignoreCase = true)) ||
                        (iccId.isNotEmpty() && cleanedId.contains(iccId, ignoreCase = true))
                    ) {
                        return info.simSlotIndex
                    }
                }
            }

            // Fallback: match TelecomManager.callCapablePhoneAccounts index (0 = SIM 1, 1 = SIM 2)
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            val accounts = telecomManager?.callCapablePhoneAccounts.orEmpty()
            val matchedIndex = accounts.indexOfFirst { account ->
                if (accountHandle != null && account == accountHandle) {
                    true
                } else {
                    val accountId = account?.id?.trim().orEmpty()
                    cleanedId.isNotEmpty() && accountId.isNotEmpty() && accountId.equals(cleanedId, ignoreCase = true)
                }
            }
            if (matchedIndex in 0..1) matchedIndex else null
        } catch (_: SecurityException) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun readIntExtraSafely(intent: Intent, key: String): Int? {
        return try {
            val raw = intent.extras?.get(key) ?: return null
            when (raw) {
                is Int -> raw
                is Long -> raw.toInt()
                is Short -> raw.toInt()
                is Byte -> raw.toInt()
                is String -> raw.trim().toIntOrNull()
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }

    @Suppress("DEPRECATION")
    fun isSelectedGameInForeground(context: Context, selectedPackages: Set<String>): Boolean {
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

    fun openSimSettings(context: Context) {
        val candidates = listOf(
            Settings.ACTION_DATA_ROAMING_SETTINGS,
            Settings.ACTION_NETWORK_OPERATOR_SETTINGS,
            Settings.ACTION_WIRELESS_SETTINGS,
            Settings.ACTION_SETTINGS,
        )
        for (action in candidates) {
            try {
                val intent = Intent(action).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Try next settings fallback
            }
        }
        try {
            Toast.makeText(
                context,
                "Unable to open SIM settings on this device",
                Toast.LENGTH_SHORT,
            ).show()
        } catch (_: Throwable) {
            // Safe ignore
        }
    }
}
