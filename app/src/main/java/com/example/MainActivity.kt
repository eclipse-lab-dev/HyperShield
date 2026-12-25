package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rahuldebnath.hypershield.gameturbo.FloatingFpsService
import com.rahuldebnath.hypershield.hardware.ChargingCapsuleService
import com.rahuldebnath.hypershield.hardware.LiveChargingCapsuleManager
import com.rahuldebnath.hypershield.hardware.ShortcutHelper
import com.rahuldebnath.hypershield.remote.EclipseRemoteManager
import com.rahuldebnath.hypershield.ui.HyperShieldApp
import com.rahuldebnath.hypershield.ui.theme.HyperShieldTheme

class MainActivity : ComponentActivity() {

    private var requestedRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EclipseRemoteManager.init(applicationContext)
        EclipseRemoteManager.refresh(applicationContext)
        FloatingFpsService.ensureSyncedWithPreferences(applicationContext)
        requestedRoute = intent?.getStringExtra(ShortcutHelper.EXTRA_OPEN_ROUTE)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            HyperShieldTheme {
                HyperShieldApp(
                    requestedRoute = requestedRoute,
                    onRouteHandled = { requestedRoute = null },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        EclipseRemoteManager.refresh(applicationContext)
        FloatingFpsService.ensureSyncedWithPreferences(applicationContext)
        if (!LiveChargingCapsuleManager.isActuallyCharging(applicationContext)) {
            LiveChargingCapsuleManager.clearAllChargingUi(applicationContext)
            ChargingCapsuleService.stop(applicationContext)
        } else {
            ChargingCapsuleService.syncFromPreferences(applicationContext, forceUpdate = false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val routeExtra = intent.getStringExtra(ShortcutHelper.EXTRA_OPEN_ROUTE)
        if (!routeExtra.isNullOrBlank()) {
            requestedRoute = routeExtra
        }
    }
}
