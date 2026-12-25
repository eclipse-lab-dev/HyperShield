package com.rahuldebnath.hypershield.gameturbo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.UserManager
import android.provider.Settings
import com.rahuldebnath.hypershield.data.HyperShieldPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores the HyperShield Floating FPS HUD & Shield Orb after device reboot or app update
 * whenever overlays are enabled in DataStore and overlay permission is granted.
 *
 * On Android 15/16 where background FGS start from BOOT_COMPLETED may be blocked,
 * FloatingFpsService.startFromBootOrBackground posts a silent tap-to-resume notification instead of crashing.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val userManager = appContext.getSystemService(Context.USER_SERVICE) as? UserManager
            if (userManager != null && !userManager.isUserUnlocked) {
                // Wait for ACTION_BOOT_COMPLETED once credential-encrypted DataStore is unlocked
                return
            }
        }

        if (!Settings.canDrawOverlays(appContext)) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val state = HyperShieldPreferences(appContext).readSnapshot()
                if (state.hasAnyOverlayEnabled) {
                    FloatingFpsService.startFromBootOrBackground(appContext, state)
                }
            } catch (_: Exception) {
                // Safely ignore DataStore read errors during boot
            } finally {
                try {
                    pendingResult.finish()
                } catch (_: Exception) {
                    // Already finished
                }
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
