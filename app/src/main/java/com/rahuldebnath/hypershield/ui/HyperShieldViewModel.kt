package com.rahuldebnath.hypershield.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.CapsuleCompactMode
import com.rahuldebnath.hypershield.data.ChargingGlowMode
import com.rahuldebnath.hypershield.data.CrosshairStyle
import com.rahuldebnath.hypershield.data.FpsOverlayPreset
import com.rahuldebnath.hypershield.data.HyperShieldPreferences
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.data.ShieldOrbAccent
import com.rahuldebnath.hypershield.data.ShieldOrbGesture
import com.rahuldebnath.hypershield.data.ShieldOrbMode
import com.rahuldebnath.hypershield.data.ShieldOrbSlot
import com.rahuldebnath.hypershield.gameturbo.FloatingFpsService
import com.rahuldebnath.hypershield.hardware.AuditedAppEntry
import com.rahuldebnath.hypershield.hardware.BatteryTelemetry
import com.rahuldebnath.hypershield.hardware.ChargingCapsuleService
import com.rahuldebnath.hypershield.hardware.ChargingGlowOverlay
import com.rahuldebnath.hypershield.hardware.CleanableFileItem
import com.rahuldebnath.hypershield.hardware.DeviceHardwareInfo
import com.rahuldebnath.hypershield.hardware.HardwareTelemetry
import com.rahuldebnath.hypershield.hardware.InstalledAppEntry
import com.rahuldebnath.hypershield.hardware.LiveChargingCapsuleManager
import com.rahuldebnath.hypershield.hardware.MediaCleanerRepository
import com.rahuldebnath.hypershield.hardware.PackageInspector
import com.rahuldebnath.hypershield.hardware.RamTelemetry
import com.rahuldebnath.hypershield.hardware.SecurityDiagnosticReport
import com.rahuldebnath.hypershield.hardware.SmartChargingMonitor
import com.rahuldebnath.hypershield.hardware.StorageTelemetry
import com.rahuldebnath.hypershield.updater.ApkInstallResult
import com.rahuldebnath.hypershield.updater.UpdateCheckResult
import com.rahuldebnath.hypershield.updater.UpdateChecker
import com.rahuldebnath.hypershield.updater.UpdateInfo
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val progressPercent: Int) : UpdateDownloadState
    data class ReadyToInstall(val apkFile: File, val needsInstallPermission: Boolean) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

data class PermissionSnapshot(
    val hasOverlay: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val hasDndAccess: Boolean = false,
    val isDndActive: Boolean = false,
    val isBatteryUnrestricted: Boolean = false,
)

data class BatteryCurvePoint(
    val timestampMs: Long,
    val powerWatts: Float,
    val tempC: Float,
    val isCharging: Boolean,
)

data class ChargerSpeedTestSummary(
    val peakWatts: Float,
    val avgWatts: Float,
    val peakCurrentMa: Float,
    val peakTempC: Float,
    val durationSec: Int,
    val sampleCount: Int,
    val wasCharging: Boolean,
)

data class ChargerSpeedTestState(
    val isRunning: Boolean = false,
    val remainingSec: Int = CHARGER_TEST_DURATION_SEC,
    val livePeakWatts: Float = 0f,
    val liveAvgWatts: Float = 0f,
    val livePeakCurrentMa: Float = 0f,
    val livePeakTempC: Float = 0f,
    val lastSummary: ChargerSpeedTestSummary? = null,
) {
    companion object {
        const val CHARGER_TEST_DURATION_SEC = 30
        const val MAX_CURVE_POINTS = 40
    }
}

class HyperShieldViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val preferences = HyperShieldPreferences(appContext)

    val settings: StateFlow<HyperShieldSettingsState> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HyperShieldSettingsState(),
    )

    val isFpsServiceRunning: StateFlow<Boolean> = FloatingFpsService.isServiceRunningFlow
    val fpsOverlayNotice: StateFlow<String?> = FloatingFpsService.lastOverlayError

    fun clearFpsOverlayNotice() {
        FloatingFpsService.clearOverlayError()
    }

    private val _deviceInfo = MutableStateFlow(HardwareTelemetry.getDeviceInfo(appContext))
    val deviceInfo: StateFlow<DeviceHardwareInfo> = _deviceInfo.asStateFlow()

    private val _storageTelemetry = MutableStateFlow(HardwareTelemetry.getStorageTelemetry())
    val storageTelemetry: StateFlow<StorageTelemetry> = _storageTelemetry.asStateFlow()

    private val _ramTelemetry = MutableStateFlow(HardwareTelemetry.getRamTelemetry(appContext))
    val ramTelemetry: StateFlow<RamTelemetry> = _ramTelemetry.asStateFlow()

    private val _batteryTelemetry = MutableStateFlow(HardwareTelemetry.getBatteryTelemetry(appContext))
    val batteryTelemetry: StateFlow<BatteryTelemetry> = _batteryTelemetry.asStateFlow()

    private val _batteryCurvePoints = MutableStateFlow(
        listOf(
            _batteryTelemetry.value.let { b ->
                BatteryCurvePoint(
                    timestampMs = System.currentTimeMillis(),
                    powerWatts = b.livePowerWatts.coerceAtLeast(0f),
                    tempC = b.temperatureC,
                    isCharging = b.isCharging,
                )
            },
        ),
    )
    val batteryCurvePoints: StateFlow<List<BatteryCurvePoint>> = _batteryCurvePoints.asStateFlow()

    private val _chargerSpeedTestState = MutableStateFlow(ChargerSpeedTestState())
    val chargerSpeedTestState: StateFlow<ChargerSpeedTestState> = _chargerSpeedTestState.asStateFlow()

    private var chargerTestJob: Job? = null
    private var lastCurveSampleMs: Long = System.currentTimeMillis()

    private val _isPowerSaveMode = MutableStateFlow(HardwareTelemetry.isPowerSaveMode(appContext))
    val isPowerSaveMode: StateFlow<Boolean> = _isPowerSaveMode.asStateFlow()

    private val _diagnosticReport = MutableStateFlow(HardwareTelemetry.runDiagnosticScan(appContext))
    val diagnosticReport: StateFlow<SecurityDiagnosticReport> = _diagnosticReport.asStateFlow()

    private val _isScanningHome = MutableStateFlow(false)
    val isScanningHome: StateFlow<Boolean> = _isScanningHome.asStateFlow()

    private val _scanStatusText = MutableStateFlow("Ready for deep hardware check")
    val scanStatusText: StateFlow<String> = _scanStatusText.asStateFlow()

    // Cleaner State
    private val _cleanableFiles = MutableStateFlow<List<CleanableFileItem>>(emptyList())
    val cleanableFiles: StateFlow<List<CleanableFileItem>> = _cleanableFiles.asStateFlow()

    private val _isScanningFiles = MutableStateFlow(false)
    val isScanningFiles: StateFlow<Boolean> = _isScanningFiles.asStateFlow()

    private val _cleanerMessage = MutableStateFlow<String?>(null)
    val cleanerMessage: StateFlow<String?> = _cleanerMessage.asStateFlow()

    // Tools: Permissions & Apps State
    private val _permissionsSnapshot = MutableStateFlow(readPermissionSnapshot())
    val permissionsSnapshot: StateFlow<PermissionSnapshot> = _permissionsSnapshot.asStateFlow()

    private val _launcherApps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
    val launcherApps: StateFlow<List<InstalledAppEntry>> = _launcherApps.asStateFlow()

    private val _allInstalledApps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
    val allInstalledApps: StateFlow<List<InstalledAppEntry>> = _allInstalledApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _showSystemApps = MutableStateFlow(false)
    val showSystemApps: StateFlow<Boolean> = _showSystemApps.asStateFlow()

    private val _auditedApps = MutableStateFlow<List<AuditedAppEntry>>(emptyList())
    val auditedApps: StateFlow<List<AuditedAppEntry>> = _auditedApps.asStateFlow()

    private val _isAuditingPermissions = MutableStateFlow(false)
    val isAuditingPermissions: StateFlow<Boolean> = _isAuditingPermissions.asStateFlow()

    // Updater State
    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateStatusMessage = MutableStateFlow<String?>(null)
    val updateStatusMessage: StateFlow<String?> = _updateStatusMessage.asStateFlow()

    private val _updateDownloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val updateDownloadState: StateFlow<UpdateDownloadState> = _updateDownloadState.asStateFlow()

    private val systemPowerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == Intent.ACTION_POWER_DISCONNECTED) {
                HardwareTelemetry.resetChargingSessionPeak()
                LiveChargingCapsuleManager.clearAllChargingUi(appContext)
                SmartChargingMonitor.resetCycle()
                ChargingCapsuleService.stop(appContext)
            } else if (action == Intent.ACTION_POWER_CONNECTED) {
                HardwareTelemetry.resetChargingSessionPeak()
            }
            val battery = HardwareTelemetry.getBatteryTelemetry(appContext)
            _batteryTelemetry.value = battery
            _isPowerSaveMode.value = HardwareTelemetry.isPowerSaveMode(appContext)
            val currentSettings = settings.value
            if (!LiveChargingCapsuleManager.isActuallyCharging(appContext)) {
                LiveChargingCapsuleManager.clearAllChargingUi(appContext)
                ChargingCapsuleService.stop(appContext)
                return
            }
            if (action == Intent.ACTION_POWER_CONNECTED) {
                LiveChargingCapsuleManager.onBatteryUpdate(
                    context = appContext,
                    battery = battery,
                    enabled = currentSettings.liveChargingCapsuleEnabled,
                    compactMode = currentSettings.capsuleCompactMode,
                    forceUpdate = true,
                )
                ChargingGlowOverlay.onPowerConnected(
                    context = appContext,
                    battery = battery,
                    capsuleEnabled = currentSettings.liveChargingCapsuleEnabled,
                    mode = currentSettings.chargingGlowMode,
                    widthDp = currentSettings.chargingCapsuleWidthDp,
                    heightDp = currentSettings.chargingCapsuleHeightDp,
                    topOffsetDp = currentSettings.chargingCapsuleTopOffsetDp,
                )
                ChargingCapsuleService.sync(appContext, currentSettings, forceUpdate = true)
            }
            SmartChargingMonitor.evaluate(
                context = appContext,
                battery = battery,
                enabled = currentSettings.smartChargeAlarmEnabled,
                targetPercent = currentSettings.smartChargeTargetPercent,
                liveChargingCapsuleEnabled = currentSettings.liveChargingCapsuleEnabled,
                capsuleCompactMode = currentSettings.capsuleCompactMode,
                chargingGlowMode = currentSettings.chargingGlowMode,
                capsuleWidthDp = currentSettings.chargingCapsuleWidthDp,
                capsuleHeightDp = currentSettings.chargingCapsuleHeightDp,
                capsuleTopOffsetDp = currentSettings.chargingCapsuleTopOffsetDp,
            )
        }
    }

    init {
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            }
            appContext.registerReceiver(systemPowerReceiver, filter)
        } catch (_: Exception) {
            // Safe fallback to ticker polling
        }
        startLiveTelemetryTicker()
        checkForUpdates(userInitiated = false)
        scanCleanableFiles()
        loadLauncherApps()
        loadInstalledApps(includeSystem = false)
        runPermissionAudit()
    }

    override fun onCleared() {
        try {
            appContext.unregisterReceiver(systemPowerReceiver)
        } catch (_: Exception) {
            // Already unregistered
        }
        super.onCleared()
    }

    private fun startLiveTelemetryTicker() {
        viewModelScope.launch {
            while (isActive) {
                refreshLiveHardware()
                delay(2_000L)
            }
        }
    }

    fun refreshLiveHardware() {
        val battery = HardwareTelemetry.getBatteryTelemetry(appContext)
        _batteryTelemetry.value = battery
        recordBatteryCurvePointIfDue(battery)
        _isPowerSaveMode.value = HardwareTelemetry.isPowerSaveMode(appContext)
        _ramTelemetry.value = HardwareTelemetry.getRamTelemetry(appContext)
        _storageTelemetry.value = HardwareTelemetry.getStorageTelemetry()
        _deviceInfo.value = HardwareTelemetry.getDeviceInfo(appContext)
        _permissionsSnapshot.value = readPermissionSnapshot()
        val currentSettings = settings.value
        SmartChargingMonitor.evaluate(
            context = appContext,
            battery = battery,
            enabled = currentSettings.smartChargeAlarmEnabled,
            targetPercent = currentSettings.smartChargeTargetPercent,
            liveChargingCapsuleEnabled = currentSettings.liveChargingCapsuleEnabled,
            capsuleCompactMode = currentSettings.capsuleCompactMode,
            chargingGlowMode = currentSettings.chargingGlowMode,
            capsuleWidthDp = currentSettings.chargingCapsuleWidthDp,
            capsuleHeightDp = currentSettings.chargingCapsuleHeightDp,
            capsuleTopOffsetDp = currentSettings.chargingCapsuleTopOffsetDp,
        )
    }

    private fun recordBatteryCurvePointIfDue(battery: BatteryTelemetry) {
        val now = System.currentTimeMillis()
        if (now - lastCurveSampleMs < 1_800L && _batteryCurvePoints.value.isNotEmpty()) return
        lastCurveSampleMs = now
        val nextPoint = BatteryCurvePoint(
            timestampMs = now,
            powerWatts = battery.livePowerWatts.coerceAtLeast(0f),
            tempC = battery.temperatureC,
            isCharging = battery.isCharging,
        )
        val current = _batteryCurvePoints.value
        val updated = if (current.size >= ChargerSpeedTestState.MAX_CURVE_POINTS) {
            current.drop(current.size - ChargerSpeedTestState.MAX_CURVE_POINTS + 1) + nextPoint
        } else {
            current + nextPoint
        }
        _batteryCurvePoints.value = updated
    }

    fun startChargerSpeedTest() {
        if (_chargerSpeedTestState.value.isRunning) return
        chargerTestJob?.cancel()
        val previousSummary = _chargerSpeedTestState.value.lastSummary
        chargerTestJob = viewModelScope.launch {
            val totalSec = ChargerSpeedTestState.CHARGER_TEST_DURATION_SEC
            var peakWatts = 0f
            var sumWatts = 0.0
            var peakCurrentMa = 0f
            var peakTempC = 0f
            var sampleCount = 0
            var sawCharging = false

            _chargerSpeedTestState.value = ChargerSpeedTestState(
                isRunning = true,
                remainingSec = totalSec,
                lastSummary = previousSummary,
            )

            for (elapsed in 0 until totalSec) {
                val sample = HardwareTelemetry.getBatteryTelemetry(appContext)
                _batteryTelemetry.value = sample
                recordBatteryCurvePointIfDue(sample)

                val watts = sample.livePowerWatts.coerceAtLeast(0f)
                val absCurrent = abs(sample.currentMa)
                if (sample.isCharging) sawCharging = true

                sampleCount++
                sumWatts += watts.toDouble()
                peakWatts = max(peakWatts, watts)
                peakCurrentMa = max(peakCurrentMa, absCurrent)
                peakTempC = max(peakTempC, sample.temperatureC)

                val avgWatts = (sumWatts / sampleCount.toDouble()).toFloat()
                val remaining = (totalSec - elapsed).coerceAtLeast(1)

                _chargerSpeedTestState.value = ChargerSpeedTestState(
                    isRunning = true,
                    remainingSec = remaining,
                    livePeakWatts = peakWatts,
                    liveAvgWatts = avgWatts,
                    livePeakCurrentMa = peakCurrentMa,
                    livePeakTempC = peakTempC,
                    lastSummary = previousSummary,
                )

                delay(1_000L)
            }

            val finalAvg = if (sampleCount > 0) (sumWatts / sampleCount.toDouble()).toFloat() else 0f
            val summary = ChargerSpeedTestSummary(
                peakWatts = peakWatts,
                avgWatts = finalAvg,
                peakCurrentMa = peakCurrentMa,
                peakTempC = peakTempC,
                durationSec = totalSec,
                sampleCount = sampleCount,
                wasCharging = sawCharging,
            )
            _chargerSpeedTestState.value = ChargerSpeedTestState(
                isRunning = false,
                remainingSec = totalSec,
                livePeakWatts = peakWatts,
                liveAvgWatts = finalAvg,
                livePeakCurrentMa = peakCurrentMa,
                livePeakTempC = peakTempC,
                lastSummary = summary,
            )
        }
    }

    fun stopChargerSpeedTest() {
        val current = _chargerSpeedTestState.value
        if (!current.isRunning) return
        chargerTestJob?.cancel()
        chargerTestJob = null

        val elapsedSec = (ChargerSpeedTestState.CHARGER_TEST_DURATION_SEC - current.remainingSec + 1)
            .coerceIn(1, ChargerSpeedTestState.CHARGER_TEST_DURATION_SEC)
        val summary = if (current.livePeakTempC > 0f || current.livePeakWatts > 0f) {
            ChargerSpeedTestSummary(
                peakWatts = current.livePeakWatts,
                avgWatts = current.liveAvgWatts,
                peakCurrentMa = current.livePeakCurrentMa,
                peakTempC = current.livePeakTempC,
                durationSec = elapsedSec,
                sampleCount = elapsedSec,
                wasCharging = _batteryTelemetry.value.isCharging,
            )
        } else {
            current.lastSummary
        }

        _chargerSpeedTestState.value = current.copy(
            isRunning = false,
            remainingSec = ChargerSpeedTestState.CHARGER_TEST_DURATION_SEC,
            lastSummary = summary,
        )
    }

    fun runOptimizeScan() {
        if (_isScanningHome.value) return
        viewModelScope.launch {
            _isScanningHome.value = true
            _scanStatusText.value = "Inspecting internal storage partitions..."
            delay(320L)
            _scanStatusText.value = "Checking BatteryManager health & thermals..."
            delay(320L)
            _scanStatusText.value = "Evaluating ActivityManager memory pressure..."
            delay(320L)

            val report = withContext(Dispatchers.Default) {
                HardwareTelemetry.runDiagnosticScan(appContext)
            }
            _diagnosticReport.value = report
            _storageTelemetry.value = report.storage
            _ramTelemetry.value = report.ram
            _batteryTelemetry.value = report.battery
            preferences.saveScanResult(report.score, System.currentTimeMillis())

            _scanStatusText.value = when {
                report.score >= 85 -> "Device hardware & thermals verified optimal"
                report.score >= 60 -> "Scan complete — minor recommendations below"
                else -> "Attention needed — review findings below"
            }
            _isScanningHome.value = false
        }
    }

    // Cleaner actions
    fun scanCleanableFiles() {
        if (_isScanningFiles.value) return
        viewModelScope.launch {
            _isScanningFiles.value = true
            _storageTelemetry.value = HardwareTelemetry.getStorageTelemetry()
            val files = MediaCleanerRepository.scanCleanableFiles(appContext)
            _cleanableFiles.value = files
            _isScanningFiles.value = false
        }
    }

    fun deleteLegacyFiles(uris: List<Uri>) {
        viewModelScope.launch {
            val count = MediaCleanerRepository.deleteLegacyFiles(appContext, uris)
            _cleanerMessage.value = if (count > 0) {
                "Removed $count file(s) successfully."
            } else {
                "No files were removed."
            }
            scanCleanableFiles()
        }
    }

    fun onModernDeleteCompleted(deletedCount: Int) {
        _cleanerMessage.value = if (deletedCount > 0) {
            "Removed $deletedCount selected file(s)."
        } else {
            "Deletion cancelled."
        }
        scanCleanableFiles()
    }

    fun clearCleanerMessage() {
        _cleanerMessage.value = null
    }

    // FPS Turbo Dual-Mode & Customization actions
    fun setFpsAlwaysShow(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFpsAlwaysShow(enabled)
            val updated = settings.value.copy(fpsAlwaysShow = enabled)
            FloatingFpsService.syncWithSettings(appContext, updated)
        }
    }

    fun setFpsAutoGamesOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFpsAutoGamesOnly(enabled)
            val updated = settings.value.copy(fpsAutoGamesOnly = enabled)
            FloatingFpsService.syncWithSettings(appContext, updated)
        }
    }

    fun setSidebarAlwaysShow(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setSidebarAlwaysShow(enabled)
            val updated = settings.value.copy(sidebarAlwaysShow = enabled)
            FloatingFpsService.syncWithSettings(appContext, updated)
        }
    }

    fun setSidebarAutoGamesOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setSidebarAutoGamesOnly(enabled)
            val updated = settings.value.copy(sidebarAutoGamesOnly = enabled)
            FloatingFpsService.syncWithSettings(appContext, updated)
        }
    }

    fun setFpsOverlayPreset(preset: FpsOverlayPreset) {
        viewModelScope.launch {
            preferences.setFpsOverlayPreset(preset)
            val updated = settings.value.copy(
                fpsOverlayPreset = preset,
                fpsOverlayWidthDp = preset.defaultWidthDp,
                fpsOverlayHeightDp = preset.defaultHeightDp,
            )
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun previewFpsOverlayAppearance(
        widthDp: Int,
        heightDp: Int,
        scale: Float,
        opacity: Float,
    ) {
        val current = settings.value
        if (!current.hasAnyOverlayEnabled) return
        val preview = current.copy(
            fpsOverlayWidthDp = widthDp.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
                HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP,
            ),
            fpsOverlayHeightDp = heightDp.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
                HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP,
            ),
            fpsOverlayScale = scale.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_SCALE,
                HyperShieldSettingsState.MAX_OVERLAY_SCALE,
            ),
            fpsOverlayOpacity = opacity.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_OPACITY,
                HyperShieldSettingsState.MAX_OVERLAY_OPACITY,
            ),
        )
        FloatingFpsService.syncWithSettings(appContext, preview)
    }

    fun setFpsOverlayWidthDp(widthDp: Int) {
        val clamped = widthDp.coerceIn(
            HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
            HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP,
        )
        viewModelScope.launch {
            preferences.setFpsOverlayWidthDp(clamped)
            val updated = settings.value.copy(fpsOverlayWidthDp = clamped)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setFpsOverlayHeightDp(heightDp: Int) {
        val clamped = heightDp.coerceIn(
            HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
            HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP,
        )
        viewModelScope.launch {
            preferences.setFpsOverlayHeightDp(clamped)
            val updated = settings.value.copy(fpsOverlayHeightDp = clamped)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setFpsOverlayScale(scale: Float) {
        val clamped = scale.coerceIn(
            HyperShieldSettingsState.MIN_OVERLAY_SCALE,
            HyperShieldSettingsState.MAX_OVERLAY_SCALE,
        )
        viewModelScope.launch {
            preferences.setFpsOverlayScale(clamped)
            val updated = settings.value.copy(fpsOverlayScale = clamped)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setFpsOverlayOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(
            HyperShieldSettingsState.MIN_OVERLAY_OPACITY,
            HyperShieldSettingsState.MAX_OVERLAY_OPACITY,
        )
        viewModelScope.launch {
            preferences.setFpsOverlayOpacity(clamped)
            val updated = settings.value.copy(fpsOverlayOpacity = clamped)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShieldOrbMode(mode: ShieldOrbMode) {
        viewModelScope.launch {
            preferences.setShieldOrbMode(mode)
            val updated = settings.value.copy(shieldOrbMode = mode)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun previewShieldOrbAppearance(
        sizeDp: Int,
        idleOpacity: Float,
        accent: ShieldOrbAccent,
    ) {
        val current = settings.value
        if (!current.hasAnyOverlayEnabled) return
        val preview = current.copy(
            shieldOrbSizeDp = sizeDp.coerceIn(
                HyperShieldSettingsState.MIN_SHIELD_ORB_SIZE_DP,
                HyperShieldSettingsState.MAX_SHIELD_ORB_SIZE_DP,
            ),
            shieldOrbIdleOpacity = idleOpacity.coerceIn(
                HyperShieldSettingsState.MIN_SHIELD_ORB_IDLE_OPACITY,
                HyperShieldSettingsState.MAX_SHIELD_ORB_IDLE_OPACITY,
            ),
            shieldOrbAccent = accent,
        )
        FloatingFpsService.syncWithSettings(appContext, preview)
    }

    fun setShieldOrbSizeDp(sizeDp: Int) {
        val clamped = sizeDp.coerceIn(
            HyperShieldSettingsState.MIN_SHIELD_ORB_SIZE_DP,
            HyperShieldSettingsState.MAX_SHIELD_ORB_SIZE_DP,
        )
        viewModelScope.launch {
            preferences.setShieldOrbSizeDp(clamped)
            val updated = settings.value.copy(shieldOrbSizeDp = clamped)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShieldOrbIdleOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(
            HyperShieldSettingsState.MIN_SHIELD_ORB_IDLE_OPACITY,
            HyperShieldSettingsState.MAX_SHIELD_ORB_IDLE_OPACITY,
        )
        viewModelScope.launch {
            preferences.setShieldOrbIdleOpacity(clamped)
            val updated = settings.value.copy(shieldOrbIdleOpacity = clamped)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShieldOrbAutoTuck(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShieldOrbAutoTuck(enabled)
            val updated = settings.value.copy(shieldOrbAutoTuck = enabled)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShieldOrbAccent(accent: ShieldOrbAccent) {
        viewModelScope.launch {
            preferences.setShieldOrbAccent(accent)
            val updated = settings.value.copy(shieldOrbAccent = accent)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShieldOrbSlots(slots: List<ShieldOrbSlot>) {
        val normalized = HyperShieldPreferences.normalizeShieldOrbSlots(slots)
        viewModelScope.launch {
            preferences.setShieldOrbSlots(normalized)
            val updated = settings.value.copy(shieldOrbSlots = normalized)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShieldOrbGesture(gesture: ShieldOrbGesture) {
        viewModelScope.launch {
            preferences.setShieldOrbGesture(gesture)
            val updated = settings.value.copy(shieldOrbGesture = gesture)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShieldOrbMoveAsideFullscreen(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShieldOrbMoveAsideFullscreen(enabled)
            val updated = settings.value.copy(shieldOrbMoveAsideFullscreen = enabled)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShieldOrbHideOnLandscape(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShieldOrbHideOnLandscape(enabled)
            val updated = settings.value.copy(shieldOrbHideOnLandscape = enabled)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShieldOrbHiddenApps(packages: Set<String>) {
        viewModelScope.launch {
            preferences.setShieldOrbHiddenApps(packages)
            val updated = settings.value.copy(shieldOrbHiddenApps = packages)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setCloseOrbOnOutsideTap(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setCloseOrbOnOutsideTap(enabled)
            val updated = settings.value.copy(closeOrbOnOutsideTap = enabled)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun resetShieldOrbDefaults() {
        viewModelScope.launch {
            preferences.resetShieldOrbDefaults()
            val updated = settings.value.copy(
                shieldOrbMode = ShieldOrbMode.QUICK,
                shieldOrbGesture = ShieldOrbGesture.TAP,
                shieldOrbSizeDp = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SIZE_DP,
                shieldOrbIdleOpacity = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_IDLE_OPACITY,
                shieldOrbAutoTuck = true,
                shieldOrbMoveAsideFullscreen = true,
                shieldOrbHideOnLandscape = false,
                shieldOrbHiddenApps = emptySet(),
                closeOrbOnOutsideTap = false,
                shieldOrbAccent = ShieldOrbAccent.PURE_WHITE,
                shieldOrbSlots = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS,
            )
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setLockHudPosition(locked: Boolean) {
        viewModelScope.launch {
            preferences.setLockHudPosition(locked)
            val updated = settings.value.copy(lockHudPosition = locked)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setTelemetryRefreshIntervalMs(intervalMs: Long) {
        val valid = if (intervalMs in HyperShieldSettingsState.TELEMETRY_REFRESH_OPTIONS_MS) {
            intervalMs
        } else {
            HyperShieldSettingsState.DEFAULT_TELEMETRY_REFRESH_MS
        }
        viewModelScope.launch {
            preferences.setTelemetryRefreshIntervalMs(valid)
            val updated = settings.value.copy(telemetryRefreshIntervalMs = valid)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setThermalAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setThermalAlertEnabled(enabled)
            val updated = settings.value.copy(thermalAlertEnabled = enabled)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setThermalAlertThresholdC(thresholdC: Int) {
        val valid = if (thresholdC in HyperShieldSettingsState.THERMAL_THRESHOLD_OPTIONS_C) {
            thresholdC
        } else {
            HyperShieldSettingsState.DEFAULT_THERMAL_THRESHOLD_C
        }
        viewModelScope.launch {
            preferences.setThermalAlertThresholdC(valid)
            val updated = settings.value.copy(thermalAlertThresholdC = valid)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShowLiveNetSpeed(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowLiveNetSpeed(enabled)
            val updated = settings.value.copy(showLiveNetSpeed = enabled)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShowLivePing(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowLivePing(enabled)
            val updated = settings.value.copy(showLivePing = enabled)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setCrosshairEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setCrosshairEnabled(enabled)
            val updated = settings.value.copy(crosshairEnabled = enabled)
            FloatingFpsService.syncWithSettings(appContext, updated)
        }
    }

    fun setCrosshairStyle(style: CrosshairStyle) {
        viewModelScope.launch {
            preferences.setCrosshairStyle(style)
            val updated = settings.value.copy(crosshairStyle = style)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setCrosshairColor(colorInt: Int) {
        viewModelScope.launch {
            preferences.setCrosshairColor(colorInt)
            val updated = settings.value.copy(crosshairColor = colorInt)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setCrosshairSizeDp(sizeDp: Int) {
        val clamped = sizeDp.coerceIn(
            HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
            HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP,
        )
        viewModelScope.launch {
            preferences.setCrosshairSizeDp(clamped)
            val updated = settings.value.copy(crosshairSizeDp = clamped)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setCrosshairOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(
            HyperShieldSettingsState.MIN_CROSSHAIR_OPACITY,
            HyperShieldSettingsState.MAX_CROSSHAIR_OPACITY,
        )
        viewModelScope.launch {
            preferences.setCrosshairOpacity(clamped)
            val updated = settings.value.copy(crosshairOpacity = clamped)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun previewCrosshairAppearance(
        sizeDp: Int,
        opacity: Float,
    ) {
        val current = settings.value
        if (!current.hasAnyOverlayEnabled) return
        val preview = current.copy(
            crosshairSizeDp = sizeDp.coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
                HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP,
            ),
            crosshairOpacity = opacity.coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_OPACITY,
                HyperShieldSettingsState.MAX_CROSSHAIR_OPACITY,
            ),
        )
        FloatingFpsService.syncWithSettings(appContext, preview)
    }

    fun nudgeCrosshairOffset(deltaX: Int, deltaY: Int) {
        viewModelScope.launch {
            val current = settings.value
            val nextX = (current.crosshairOffsetX + deltaX).coerceIn(
                -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            )
            val nextY = (current.crosshairOffsetY + deltaY).coerceIn(
                -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            )
            preferences.setCrosshairOffset(nextX, nextY)
            val updated = current.copy(crosshairOffsetX = nextX, crosshairOffsetY = nextY)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun resetCrosshairOffset() {
        viewModelScope.launch {
            preferences.setCrosshairOffset(0, 0)
            val updated = settings.value.copy(crosshairOffsetX = 0, crosshairOffsetY = 0)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setShizukuProMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShizukuProMode(enabled)
            val updated = settings.value.copy(shizukuProMode = enabled)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun clearGameSessions() {
        viewModelScope.launch {
            preferences.clearGameSessions()
        }
    }

    fun setCustomPrivateDns(hostname: String) {
        val normalized = hostname.trim()
        viewModelScope.launch {
            preferences.setCustomPrivateDns(normalized)
            val updated = settings.value.copy(customPrivateDns = normalized)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setCallBlockTarget(target: CallBlockTarget) {
        viewModelScope.launch {
            preferences.setCallBlockTarget(target)
            val updated = settings.value.copy(callBlockTarget = target)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setAutoBlockCallsInGames(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoBlockCallsInGames(enabled)
        }
    }

    fun setFallbackBlockUnknownSim(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFallbackBlockUnknownSim(enabled)
        }
    }

    fun resetBlockedCallCount() {
        viewModelScope.launch {
            preferences.resetBlockedCallCount()
        }
    }

    fun setSmartChargeAlarmEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setSmartChargeAlarmEnabled(enabled)
            val updated = settings.value.copy(smartChargeAlarmEnabled = enabled)
            SmartChargingMonitor.evaluate(
                context = appContext,
                battery = _batteryTelemetry.value,
                enabled = enabled,
                targetPercent = updated.smartChargeTargetPercent,
                liveChargingCapsuleEnabled = updated.liveChargingCapsuleEnabled,
                capsuleCompactMode = updated.capsuleCompactMode,
                chargingGlowMode = updated.chargingGlowMode,
                capsuleWidthDp = updated.chargingCapsuleWidthDp,
                capsuleHeightDp = updated.chargingCapsuleHeightDp,
                capsuleTopOffsetDp = updated.chargingCapsuleTopOffsetDp,
            )
            ChargingCapsuleService.sync(appContext, updated)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setSmartChargeTargetPercent(targetPercent: Int) {
        val valid = if (targetPercent in HyperShieldSettingsState.SMART_CHARGE_TARGET_OPTIONS) {
            targetPercent
        } else {
            HyperShieldSettingsState.DEFAULT_SMART_CHARGE_TARGET_PERCENT
        }
        viewModelScope.launch {
            preferences.setSmartChargeTargetPercent(valid)
            val updated = settings.value.copy(smartChargeTargetPercent = valid)
            SmartChargingMonitor.evaluate(
                context = appContext,
                battery = _batteryTelemetry.value,
                enabled = updated.smartChargeAlarmEnabled,
                targetPercent = valid,
                liveChargingCapsuleEnabled = updated.liveChargingCapsuleEnabled,
                capsuleCompactMode = updated.capsuleCompactMode,
                chargingGlowMode = updated.chargingGlowMode,
                capsuleWidthDp = updated.chargingCapsuleWidthDp,
                capsuleHeightDp = updated.chargingCapsuleHeightDp,
                capsuleTopOffsetDp = updated.chargingCapsuleTopOffsetDp,
            )
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setLiveChargingCapsuleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLiveChargingCapsuleEnabled(enabled)
            val updated = settings.value.copy(liveChargingCapsuleEnabled = enabled)
            if (enabled) {
                LiveChargingCapsuleManager.onBatteryUpdate(
                    context = appContext,
                    battery = _batteryTelemetry.value,
                    enabled = true,
                    compactMode = updated.capsuleCompactMode,
                    forceUpdate = true,
                )
            } else {
                LiveChargingCapsuleManager.clearAllChargingUi(appContext)
            }
            ChargingGlowOverlay.onModeChanged(
                context = appContext,
                battery = _batteryTelemetry.value,
                capsuleEnabled = enabled,
                mode = updated.chargingGlowMode,
                widthDp = updated.chargingCapsuleWidthDp,
                heightDp = updated.chargingCapsuleHeightDp,
                topOffsetDp = updated.chargingCapsuleTopOffsetDp,
            )
            ChargingCapsuleService.sync(appContext, updated, forceUpdate = enabled)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setCapsuleCompactMode(mode: CapsuleCompactMode) {
        viewModelScope.launch {
            preferences.setCapsuleCompactMode(mode)
            val updated = settings.value.copy(capsuleCompactMode = mode)
            if (updated.liveChargingCapsuleEnabled) {
                LiveChargingCapsuleManager.onBatteryUpdate(
                    context = appContext,
                    battery = _batteryTelemetry.value,
                    enabled = true,
                    compactMode = mode,
                    forceUpdate = true,
                )
            }
            ChargingCapsuleService.sync(appContext, updated, forceUpdate = true)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setChargingGlowMode(mode: ChargingGlowMode) {
        viewModelScope.launch {
            preferences.setChargingGlowMode(mode)
            val updated = settings.value.copy(chargingGlowMode = mode)
            ChargingGlowOverlay.onModeChanged(
                context = appContext,
                battery = _batteryTelemetry.value,
                capsuleEnabled = updated.liveChargingCapsuleEnabled,
                mode = mode,
                widthDp = updated.chargingCapsuleWidthDp,
                heightDp = updated.chargingCapsuleHeightDp,
                topOffsetDp = updated.chargingCapsuleTopOffsetDp,
            )
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun previewChargingCapsuleAppearance(
        widthDp: Int,
        heightDp: Int,
        topOffsetDp: Int,
    ) {
        val w = widthDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_WIDTH_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_WIDTH_DP,
        )
        val h = heightDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_HEIGHT_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_HEIGHT_DP,
        )
        val top = topOffsetDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_TOP_OFFSET_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_TOP_OFFSET_DP,
        )
        ChargingGlowOverlay.updateLayoutDimensions(appContext, w, h, top)
    }

    fun setChargingCapsuleWidthDp(widthDp: Int) {
        val clamped = widthDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_WIDTH_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_WIDTH_DP,
        )
        viewModelScope.launch {
            preferences.setChargingCapsuleWidthDp(clamped)
            val updated = settings.value.copy(chargingCapsuleWidthDp = clamped)
            ChargingGlowOverlay.updateLayoutDimensions(
                appContext,
                updated.chargingCapsuleWidthDp,
                updated.chargingCapsuleHeightDp,
                updated.chargingCapsuleTopOffsetDp,
            )
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setChargingCapsuleHeightDp(heightDp: Int) {
        val clamped = heightDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_HEIGHT_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_HEIGHT_DP,
        )
        viewModelScope.launch {
            preferences.setChargingCapsuleHeightDp(clamped)
            val updated = settings.value.copy(chargingCapsuleHeightDp = clamped)
            ChargingGlowOverlay.updateLayoutDimensions(
                appContext,
                updated.chargingCapsuleWidthDp,
                updated.chargingCapsuleHeightDp,
                updated.chargingCapsuleTopOffsetDp,
            )
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun setChargingCapsuleTopOffsetDp(topOffsetDp: Int) {
        val clamped = topOffsetDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_TOP_OFFSET_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_TOP_OFFSET_DP,
        )
        viewModelScope.launch {
            preferences.setChargingCapsuleTopOffsetDp(clamped)
            val updated = settings.value.copy(chargingCapsuleTopOffsetDp = clamped)
            ChargingGlowOverlay.updateLayoutDimensions(
                appContext,
                updated.chargingCapsuleWidthDp,
                updated.chargingCapsuleHeightDp,
                updated.chargingCapsuleTopOffsetDp,
            )
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun previewLiveChargingCapsule(): Boolean =
        LiveChargingCapsuleManager.showPreview(
            context = appContext,
            battery = _batteryTelemetry.value,
            compactMode = settings.value.capsuleCompactMode,
        )

    fun testChargingGlow(): Boolean {
        val current = settings.value
        return ChargingGlowOverlay.showTestGlow(
            context = appContext,
            battery = _batteryTelemetry.value,
            widthDp = current.chargingCapsuleWidthDp,
            heightDp = current.chargingCapsuleHeightDp,
            topOffsetDp = current.chargingCapsuleTopOffsetDp,
        )
    }

    fun addSelectedGame(packageName: String) {
        viewModelScope.launch {
            preferences.addSelectedGame(packageName)
            val updated = settings.value.copy(
                selectedGamePackages = settings.value.selectedGamePackages + packageName,
                autoFpsGamePackages = settings.value.autoFpsGamePackages + packageName,
            )
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun removeSelectedGame(packageName: String) {
        viewModelScope.launch {
            preferences.removeSelectedGame(packageName)
            val updated = settings.value.copy(
                selectedGamePackages = settings.value.selectedGamePackages - packageName,
                autoFpsGamePackages = settings.value.autoFpsGamePackages - packageName,
            )
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    fun toggleAutoFpsForGame(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            preferences.toggleAutoFpsForGame(packageName, enabled)
            val nextSet = if (enabled) {
                settings.value.autoFpsGamePackages + packageName
            } else {
                settings.value.autoFpsGamePackages - packageName
            }
            val updated = settings.value.copy(autoFpsGamePackages = nextSet)
            if (updated.hasAnyOverlayEnabled) {
                FloatingFpsService.syncWithSettings(appContext, updated)
            }
        }
    }

    // App inspection actions
    fun loadLauncherApps() {
        viewModelScope.launch {
            _launcherApps.value = PackageInspector.getLauncherUserApps(appContext)
        }
    }

    fun setShowSystemApps(show: Boolean) {
        _showSystemApps.value = show
        loadInstalledApps(includeSystem = show)
    }

    fun loadInstalledApps(includeSystem: Boolean = _showSystemApps.value) {
        viewModelScope.launch {
            _isLoadingApps.value = true
            _allInstalledApps.value = PackageInspector.getInstalledApps(appContext, includeSystem)
            _isLoadingApps.value = false
        }
    }

    fun runPermissionAudit() {
        viewModelScope.launch {
            _isAuditingPermissions.value = true
            _auditedApps.value = PackageInspector.auditUserAppPermissions(appContext)
            _isAuditingPermissions.value = false
        }
    }

    // Updater actions
    fun checkForUpdates(userInitiated: Boolean) {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            if (userInitiated) {
                _updateStatusMessage.value = "Checking GitHub releases..."
            }
            when (val result = UpdateChecker.checkForUpdates()) {
                is UpdateCheckResult.Success -> {
                    _updateInfo.value = result.info
                    if (result.info.isUpdateAvailable) {
                        _showUpdateDialog.value = true
                        _updateStatusMessage.value = "New version v${result.info.latestVersion} available."
                    } else if (userInitiated) {
                        _updateStatusMessage.value = "You are on the latest version (v${result.info.latestVersion})."
                    }
                }
                is UpdateCheckResult.Error -> {
                    if (userInitiated) {
                        _updateStatusMessage.value = result.message
                    }
                }
            }
            _isCheckingUpdate.value = false
        }
    }

    fun startUpdateDownloadAndInstall() {
        val info = _updateInfo.value ?: return
        if (_updateDownloadState.value is UpdateDownloadState.Downloading) return

        viewModelScope.launch {
            _updateDownloadState.value = UpdateDownloadState.Downloading(0)
            val result = UpdateChecker.downloadApk(
                context = appContext,
                apkUrl = info.downloadUrl,
                expectedSha256 = info.sha256,
                onProgress = { percent ->
                    _updateDownloadState.value = UpdateDownloadState.Downloading(percent)
                },
            )
            result.fold(
                onSuccess = { apkFile ->
                    triggerApkInstall(apkFile)
                },
                onFailure = { err ->
                    _updateDownloadState.value = UpdateDownloadState.Error(
                        err.message ?: "Download failed. Try again or use Open on GitHub."
                    )
                },
            )
        }
    }

    fun retryInstallDownloadedApk() {
        val current = _updateDownloadState.value
        if (current is UpdateDownloadState.ReadyToInstall) {
            triggerApkInstall(current.apkFile)
        }
    }

    private fun triggerApkInstall(apkFile: File) {
        val expectedSha256 = _updateInfo.value?.sha256
        when (val installResult = UpdateChecker.installDownloadedApk(appContext, apkFile, expectedSha256)) {
            is ApkInstallResult.Launched -> {
                _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(
                    apkFile = apkFile,
                    needsInstallPermission = false,
                )
            }
            is ApkInstallResult.NeedsInstallPermission -> {
                _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(
                    apkFile = apkFile,
                    needsInstallPermission = true,
                )
            }
            is ApkInstallResult.Error -> {
                _updateDownloadState.value = UpdateDownloadState.Error(installResult.message)
            }
        }
    }

    fun openUpdateDialogIfAvailable() {
        if (_updateInfo.value?.isUpdateAvailable == true) {
            _showUpdateDialog.value = true
        }
    }

    fun dismissUpdateDialog() {
        if (_updateDownloadState.value is UpdateDownloadState.Downloading) return
        _showUpdateDialog.value = false
        _updateDownloadState.value = UpdateDownloadState.Idle
    }

    private fun readPermissionSnapshot(): PermissionSnapshot = PermissionSnapshot(
        hasOverlay = HardwareTelemetry.hasOverlayPermission(appContext),
        hasUsageAccess = HardwareTelemetry.hasUsageStatsPermission(appContext),
        hasDndAccess = HardwareTelemetry.isDndAccessGranted(appContext),
        isDndActive = HardwareTelemetry.isDndEnabled(appContext),
        isBatteryUnrestricted = HardwareTelemetry.isIgnoringBatteryOptimizations(appContext),
    )
}
