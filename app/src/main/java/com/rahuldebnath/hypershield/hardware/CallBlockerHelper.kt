package com.rahuldebnath.hypershield.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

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
     * Resolves the incoming call's SIM slot index (0 = SIM 1, 1 = SIM 2) from
     * `Call.Details.accountHandle?.id`, matching safely against active subscriptions.
     * Returns null when the OEM masks `accountHandle` or READ_PHONE_STATE is missing.
     */
    @SuppressLint("MissingPermission")
    fun resolveSimSlotFromHandleId(context: Context, handleId: String?): Int? {
        val cleaned = handleId?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        if (!hasReadPhoneStatePermission(context)) return null
        return try {
            val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE)
                as? SubscriptionManager ?: return null
            val infos = sm.activeSubscriptionInfoList.orEmpty()
            for (info in infos) {
                val subIdStr = info.subscriptionId.toString()
                val iccId = info.iccId?.trim().orEmpty()
                if (cleaned == subIdStr ||
                    (iccId.isNotEmpty() && cleaned.equals(iccId, ignoreCase = true)) ||
                    (iccId.isNotEmpty() && cleaned.contains(iccId, ignoreCase = true))
                ) {
                    return info.simSlotIndex
                }
            }
            null
        } catch (_: SecurityException) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun openSimSettings(context: Context) {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Settings.ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS)
            }
            add(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
            add(Settings.ACTION_WIRELESS_SETTINGS)
            add(Settings.ACTION_SETTINGS)
        }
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
    }
}
