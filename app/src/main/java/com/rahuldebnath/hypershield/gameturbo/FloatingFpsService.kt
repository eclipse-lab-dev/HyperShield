package com.rahuldebnath.hypershield.gameturbo

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Choreographer
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.CapsuleCompactMode
import com.rahuldebnath.hypershield.data.ChargingGlowMode
import com.rahuldebnath.hypershield.data.CrosshairStyle
import com.rahuldebnath.hypershield.data.FpsOverlayPreset
import com.rahuldebnath.hypershield.data.GameSessionRecord
import com.rahuldebnath.hypershield.data.HyperShieldPreferences
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.data.ShieldOrbAccent
import com.rahuldebnath.hypershield.data.ShieldOrbGesture
import com.rahuldebnath.hypershield.data.ShieldOrbMode
import com.rahuldebnath.hypershield.data.ShieldOrbSlot
import com.rahuldebnath.hypershield.hardware.ChargingGlowOverlay
import com.rahuldebnath.hypershield.hardware.HardwareTelemetry
import com.rahuldebnath.hypershield.hardware.LiveCapsuleSupport
import com.rahuldebnath.hypershield.hardware.LiveChargingCapsuleManager
import com.rahuldebnath.hypershield.hardware.SmartChargingMonitor
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

class FloatingFpsService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var preferences: HyperShieldPreferences
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sessionSaveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var reloadJob: Job? = null
    private var deferredSidebarRefreshJob: Job? = null

    private var overlayRoot: LinearLayout? = null
    private var overlayBackground: GradientDrawable? = null
    private var fpsNumberView: TextView? = null
    private var fpsUnitView: TextView? = null
    private var frameTimeView: TextView? = null
    private var thermalBadgeView: TextView? = null
    private var tempView: TextView? = null
    private var sparklineView: FpsSparklineView? = null
    private var largeMetricsRow: LinearLayout? = null
    private var largeOnePercentView: TextView? = null
    private var largeStabilityView: TextView? = null
    private var largePeakSpikeView: TextView? = null
    private var footerRow: LinearLayout? = null
    private var footerLeftView: TextView? = null
    private var footerRightView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var hudSidebarController: HudSidebarController? = null
    private var crosshairView: CrosshairOverlayView? = null
    private var crosshairLayoutParams: WindowManager.LayoutParams? = null
    private var isCrosshairAdded = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private val choreographer: Choreographer by lazy { Choreographer.getInstance() }

    private var alwaysShowNormalUse: Boolean = false
    private var autoSelectedGamesOnly: Boolean = false
    private var sidebarAlwaysShow: Boolean = false
    private var sidebarAutoGamesOnly: Boolean = false
    private var activePreset: FpsOverlayPreset = FpsOverlayPreset.MINI
    private var activeWidthDp: Int = HyperShieldSettingsState.DEFAULT_OVERLAY_WIDTH_DP
    private var activeHeightDp: Int = HyperShieldSettingsState.DEFAULT_OVERLAY_HEIGHT_DP
    private var activeScale: Float = 1.0f
    private var activeOpacity: Float = 0.88f
    private var shieldOrbMode: ShieldOrbMode = ShieldOrbMode.QUICK
    private var shieldOrbGesture: ShieldOrbGesture = ShieldOrbGesture.TAP
    private var shieldOrbSizeDp: Int = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SIZE_DP
    private var shieldOrbIdleOpacity: Float = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_IDLE_OPACITY
    private var shieldOrbAutoTuck: Boolean = true
    private var shieldOrbMoveAsideFullscreen: Boolean = true
    private var shieldOrbHideOnLandscape: Boolean = false
    private var shieldOrbHiddenApps: Set<String> = emptySet()
    private var closeOrbOnOutsideTap: Boolean = false
    private var shieldOrbAccent: ShieldOrbAccent = ShieldOrbAccent.PURE_WHITE
    private var shieldOrbSlots: List<ShieldOrbSlot> = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS
    private var lockHudPosition: Boolean = false
    private var telemetryRefreshIntervalMs: Long = HyperShieldSettingsState.DEFAULT_TELEMETRY_REFRESH_MS
    private var thermalAlertEnabled: Boolean = false
    private var thermalAlertThresholdC: Int = HyperShieldSettingsState.DEFAULT_THERMAL_THRESHOLD_C
    private var showLiveNetSpeed: Boolean = false
    private var showLivePing: Boolean = false
    private var crosshairEnabled: Boolean = false
    private var crosshairStyle: CrosshairStyle = CrosshairStyle.DOT
    private var crosshairColor: Int = HyperShieldSettingsState.DEFAULT_CROSSHAIR_COLOR
    private var crosshairSizeDp: Int = HyperShieldSettingsState.DEFAULT_CROSSHAIR_SIZE_DP
    private var crosshairOpacity: Float = HyperShieldSettingsState.DEFAULT_CROSSHAIR_OPACITY
    private var crosshairOffsetX: Int = 0
    private var crosshairOffsetY: Int = 0
    private var shizukuProMode: Boolean = false
    private var smartChargeAlarmEnabled: Boolean = false
    private var smartChargeTargetPercent: Int = HyperShieldSettingsState.DEFAULT_SMART_CHARGE_TARGET_PERCENT
    private var liveChargingCapsuleEnabled: Boolean = true
    private var capsuleCompactMode: CapsuleCompactMode = CapsuleCompactMode.WATT_ONLY
    private var chargingGlowMode: ChargingGlowMode = ChargingGlowMode.BURST
    private var chargingCapsuleWidthDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_WIDTH_DP
    private var chargingCapsuleHeightDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_HEIGHT_DP
    private var chargingCapsuleTopOffsetDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_TOP_OFFSET_DP
    private var autoGamePackages: Set<String> = emptySet()
    private var customPrivateDns: String = ""
    private var callBlockTarget: CallBlockTarget = CallBlockTarget.OFF

    private var hasLoadedInitialState: Boolean = false
    private var activeSelectedGamePkg: String? = null
    private var currentForegroundPkg: String? = null
    private var isLandscapeOrientation: Boolean = false
    private var activeGameSession: ActiveGameSession? = null
    private var lastProcessedUsageEventTs: Long = 0L
    private var isChoreographerActive = false
    private var isDisplayListenerRegistered = false
    private var isOverlayAdded = false
    private var isPillVisibleTarget = false
    private var isThermalAlertActive = false
    private var prevDisplayedFps = 0
    private var pillVisibilityAnimator: ValueAnimator? = null
    private var pillSizeAnimator: ValueAnimator? = null
    private var pillSnapAnimator: ValueAnimator? = null
    private var rimGlowAnimator: ValueAnimator? = null
    private var lastThermalVibrationElapsedMs: Long = 0L
    private var lastTrafficRxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastTrafficTxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastTrafficSampleElapsedMs: Long = 0L
    private var smoothedNetBytesPerSec: Double = 0.0
    private var lastNetArrow: String = "↓"
    private var consecutiveZeroTrafficTicks: Int = 0
    private var latestNetSpeedText: String = "↓ 0 B/s"

    // Real Live TCP Network Ping (ms) Engine
    private var pingPollJob: Job? = null
    private var chargingCapsulePollJob: Job? = null
    @Volatile
    private var latestPingMs: Int = PING_UNMEASURED

    // Dynamic Display Refresh Rate Sync (updated live via DisplayManager.DisplayListener)
    @Volatile
    private var currentDisplayRefreshHz: Int = 60

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) refreshActiveDisplayHz()
        }

        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) refreshActiveDisplayHz()
        }
    }

    // Optional Shizuku Pro Mode (True Per-Game GPU FPS)
    private val shizukuFpsProvider = ShizukuFpsProvider()
    private var shizukuPollJob: Job? = null
    @Volatile
    private var latestShizukuSample: ShizukuFpsSample? = null
    @Volatile
    private var latestShizukuSampleElapsedMs: Long = 0L

    private class ActiveGameSession(
        val packageName: String,
        val appLabel: String,
        val startTimeMs: Long,
        val startElapsedMs: Long,
        val fpsSamples: MutableList<Int> = mutableListOf(),
        var lastSampleElapsedMs: Long = 0L,
        var sumFps: Long = 0L,
        var sampleCount: Int = 0,
        var minFps: Int = Int.MAX_VALUE,
        var maxFps: Int = 0,
        var peakTempC: Float = 0f,
    )

    private fun buildShieldOrbConfig(): ShieldOrbConfig = ShieldOrbConfig(
        mode = shieldOrbMode,
        gesture = shieldOrbGesture,
        sizeDp = shieldOrbSizeDp,
        idleOpacity = shieldOrbIdleOpacity,
        autoTuck = shieldOrbAutoTuck,
        moveAsideFullscreen = shieldOrbMoveAsideFullscreen,
        hideOnLandscape = shieldOrbHideOnLandscape,
        closeOrbOnOutsideTap = closeOrbOnOutsideTap,
        accent = shieldOrbAccent,
        slots = shieldOrbSlots,
    )

    private val applyStylingRunnable = Runnable {
        hudSidebarController?.updateOrbConfig(buildShieldOrbConfig())
        if (isOverlayAdded) {
            applyOverlayStyling()
            updateOverlayMetrics()
        }
        updateCrosshairWindow()
        evaluateOverlayVisibility()
        hudSidebarController?.syncControlState(buildHudControlState())
    }

    // High-Precision Nanosecond Frame-Interval, 1% Low FPS, Frame Stability % & 1s Peak Spike Engine
    private data class FrameDeltaSample(val timestampNs: Long, val deltaNs: Long)

    private val windowFrameDeltas = ArrayDeque<FrameDeltaSample>()
    private val oneSecondFrameDeltas = ArrayDeque<FrameDeltaSample>()
    private val rollingFrameDeltasNs = ArrayDeque<Long>(ROLLING_FRAME_BUFFER_SIZE)
    private var lastFrameTimeNs: Long = 0L
    private var lastUiUpdateNs: Long = 0L
    private var latestFps: Int = 0
    private var latestFrameMs: Float = 0f
    private var latestOnePercentLowFps: Int = 0
    private var latestFrameStabilityPct: Int = 0
    private var latestPeakSpikeMs: Float = 0f
    private var latestJankCount: Int = 0

    // Real Offline Hardware Telemetry (polled every 2 seconds while HUD is visible)
    private var lastSlowTelemetryElapsedMs: Long = 0L
    private var latestThermalLevel: HudThermalLevel? = null
    private var latestThermalHeadroom: Float = Float.NaN
    private var latestPowerWatts: Float = Float.NaN
    private var latestBatteryTempC: Float = 0f

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isChoreographerActive) return

            if (lastFrameTimeNs > 0L) {
                val frameDeltaNs = (frameTimeNanos - lastFrameTimeNs).coerceAtLeast(1L)
                if (frameDeltaNs <= MAX_VALID_FRAME_DELTA_NS) {
                    val sample = FrameDeltaSample(frameTimeNanos, frameDeltaNs)
                    windowFrameDeltas.addLast(sample)
                    oneSecondFrameDeltas.addLast(sample)
                    if (rollingFrameDeltasNs.size >= ROLLING_FRAME_BUFFER_SIZE) {
                        rollingFrameDeltasNs.removeFirst()
                    }
                    rollingFrameDeltasNs.addLast(frameDeltaNs)
                }
            }
            lastFrameTimeNs = frameTimeNanos

            // Keep a tight 400ms sliding window of recent frame deltas for immediate stall detection
            val windowSpanNs = computeResponsiveUpdateIntervalMs() * 1_000_000L
            val windowCutoffNs = frameTimeNanos - windowSpanNs
            while (windowFrameDeltas.isNotEmpty() && windowFrameDeltas.first().timestampNs < windowCutoffNs) {
                windowFrameDeltas.removeFirst()
            }

            // Keep an exact 1-second sliding window for Peak Frame Spike (maxMs) detection
            val oneSecCutoffNs = frameTimeNanos - ONE_SECOND_NS
            while (oneSecondFrameDeltas.isNotEmpty() && oneSecondFrameDeltas.first().timestampNs < oneSecCutoffNs) {
                oneSecondFrameDeltas.removeFirst()
            }

            if (lastUiUpdateNs == 0L || (frameTimeNanos - lastUiUpdateNs) >= windowSpanNs) {
                val refreshHz = currentDisplayRefreshHz.coerceAtLeast(30)
                if (windowFrameDeltas.isNotEmpty()) {
                    var sumDeltaNs = 0L
                    var maxWindowDeltaNs = 0L
                    for (sample in windowFrameDeltas) {
                        sumDeltaNs += sample.deltaNs
                        if (sample.deltaNs > maxWindowDeltaNs) {
                            maxWindowDeltaNs = sample.deltaNs
                        }
                    }
                    val avgDeltaNs = (sumDeltaNs.toDouble() / windowFrameDeltas.size.toDouble()).coerceAtLeast(1.0)
                    val expectedBudgetNs = ONE_SECOND_NS.toDouble() / refreshHz.toDouble()
                    // Reflect severe single-frame stalls immediately rather than smoothing them away
                    val effectiveDeltaNs = if (maxWindowDeltaNs.toDouble() > expectedBudgetNs * 2.5) {
                        (avgDeltaNs * 0.55) + (maxWindowDeltaNs.toDouble() * 0.45)
                    } else {
                        avgDeltaNs
                    }
                    latestFps = (ONE_SECOND_NS.toDouble() / effectiveDeltaNs)
                        .roundToInt()
                        .coerceIn(0, refreshHz)
                    latestFrameMs = (effectiveDeltaNs / 1_000_000.0).toFloat().coerceIn(0f, 999.9f)
                } else {
                    latestFps = 0
                    latestFrameMs = 0f
                }

                computeRollingStutterStats(refreshHz)
                lastUiUpdateNs = frameTimeNanos
                updateOverlayMetrics(refreshHz)
            }

            choreographer.postFrameCallback(this)
        }
    }

    private fun computeResponsiveUpdateIntervalMs(): Long = when (telemetryRefreshIntervalMs) {
        500L -> RESPONSIVE_HUD_UPDATE_MS // 400ms sweet spot (300ms-500ms) for micro-stutter visibility
        1_000L -> 1_000L
        2_000L -> 2_000L
        else -> RESPONSIVE_HUD_UPDATE_MS
    }

    private fun computeRollingStutterStats(refreshHz: Int) {
        if (rollingFrameDeltasNs.isEmpty()) {
            latestOnePercentLowFps = 0
            latestFrameStabilityPct = 0
            latestPeakSpikeMs = 0f
            latestJankCount = 0
            return
        }
        val safeRefreshHz = refreshHz.coerceAtLeast(30)
        // Active refresh rate frame budget (1000f / displayHz in ms -> nanoseconds)
        val expectedBudgetNs = ONE_SECOND_NS.toDouble() / safeRefreshHz.toDouble()
        val stabilityThresholdNs = expectedBudgetNs * 1.25
        val jankThresholdNs = expectedBudgetNs * 1.5

        var stableCount = 0
        var jank = 0
        for (delta in rollingFrameDeltasNs) {
            val deltaD = delta.toDouble()
            if (deltaD <= stabilityThresholdNs) stableCount++
            if (deltaD > jankThresholdNs) jank++
        }
        latestJankCount = jank
        latestFrameStabilityPct = ((stableCount.toDouble() * 100.0) / rollingFrameDeltasNs.size.toDouble())
            .roundToInt()
            .coerceIn(0, 100)

        // Peak Frame Spike (maxMs): slowest frame time in the last 1 second
        var maxOneSecDeltaNs = 0L
        for (sample in oneSecondFrameDeltas) {
            if (sample.deltaNs > maxOneSecDeltaNs) {
                maxOneSecDeltaNs = sample.deltaNs
            }
        }
        latestPeakSpikeMs = if (maxOneSecDeltaNs > 0L) {
            (maxOneSecDeltaNs / 1_000_000.0).toFloat().coerceIn(0f, 999.9f)
        } else {
            0f
        }

        val sortedDesc = rollingFrameDeltasNs.sortedDescending()
        val slowestSliceCount = max(1, ceil(sortedDesc.size * 0.01).toInt())
        var sumSlowestNs = 0L
        for (i in 0 until slowestSliceCount) {
            sumSlowestNs += sortedDesc[i]
        }
        val avgSlowestNs = (sumSlowestNs.toDouble() / slowestSliceCount.toDouble()).coerceAtLeast(1.0)
        val rawOnePercentLow = (ONE_SECOND_NS.toDouble() / avgSlowestNs).roundToInt()
        latestOnePercentLowFps = rawOnePercentLow.coerceIn(0, safeRefreshHz)
    }

    private fun hasAnyOverlayEnabled(): Boolean =
        alwaysShowNormalUse || autoSelectedGamesOnly || sidebarAlwaysShow || sidebarAutoGamesOnly || crosshairEnabled

    private fun needsUsagePolling(): Boolean =
        autoSelectedGamesOnly ||
            sidebarAutoGamesOnly ||
            (autoGamePackages.isNotEmpty() && HardwareTelemetry.hasUsageStatsPermission(this)) ||
            (shieldOrbHiddenApps.isNotEmpty() && HardwareTelemetry.hasUsageStatsPermission(this))

    private fun isFpsPillCurrentlyVisible(): Boolean =
        alwaysShowNormalUse || (autoSelectedGamesOnly && activeSelectedGamePkg != null)

    private fun buildHudControlState(): HudControlState = HudControlState(
        isFpsPillVisible = isFpsPillCurrentlyVisible(),
        lockHudPosition = lockHudPosition,
        closeOrbOnOutsideTap = closeOrbOnOutsideTap,
        preset = activePreset,
        widthDp = activeWidthDp,
        heightDp = activeHeightDp,
        scale = activeScale,
        opacity = activeOpacity,
        showLiveNetSpeed = showLiveNetSpeed,
        showLivePing = showLivePing,
        telemetryRefreshIntervalMs = telemetryRefreshIntervalMs,
        thermalAlertEnabled = thermalAlertEnabled,
        thermalAlertThresholdC = thermalAlertThresholdC,
        crosshairEnabled = crosshairEnabled,
        crosshairStyle = crosshairStyle,
        crosshairColor = crosshairColor,
        crosshairSizeDp = crosshairSizeDp,
        crosshairOpacity = crosshairOpacity,
        crosshairOffsetX = crosshairOffsetX,
        crosshairOffsetY = crosshairOffsetY,
        customPrivateDns = customPrivateDns,
        callBlockTarget = callBlockTarget,
    )

    private val sidebarCallbacks = object : HudControlCallbacks {
        override fun onToggleFpsPillMidGame(enable: Boolean) {
            if (enable) {
                if (activeSelectedGamePkg != null && !alwaysShowNormalUse) {
                    autoSelectedGamesOnly = true
                    persistAsync { preferences.setFpsAutoGamesOnly(true) }
                } else {
                    alwaysShowNormalUse = true
                    persistAsync { preferences.setFpsAlwaysShow(true) }
                }
            } else {
                val disableAlways = alwaysShowNormalUse
                val disableAuto = autoSelectedGamesOnly && activeSelectedGamePkg != null
                if (disableAlways) {
                    alwaysShowNormalUse = false
                }
                if (disableAuto) {
                    autoSelectedGamesOnly = false
                }
                persistAsync {
                    if (disableAlways) preferences.setFpsAlwaysShow(false)
                    if (disableAuto) preferences.setFpsAutoGamesOnly(false)
                }
            }
            evaluateOverlayVisibility()
            hudSidebarController?.syncControlState(buildHudControlState())
        }

        override fun onToggleLockHudPosition(locked: Boolean) {
            lockHudPosition = locked
            if (isOverlayAdded) applyOverlayStyling()
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setLockHudPosition(locked) }
        }

        override fun onToggleCloseOrbOnOutsideTap(closeOnOutside: Boolean) {
            closeOrbOnOutsideTap = closeOnOutside
            hudSidebarController?.updateOrbConfig(buildShieldOrbConfig())
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setCloseOrbOnOutsideTap(closeOnOutside) }
        }

        override fun onCycleCallBlockTarget() {
            val next = callBlockTarget.next()
            callBlockTarget = next
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setCallBlockTarget(next) }
        }

        override fun onSelectPreset(preset: FpsOverlayPreset) {
            activePreset = preset
            activeWidthDp = preset.defaultWidthDp
            activeHeightDp = preset.defaultHeightDp
            if (isOverlayAdded) {
                applyOverlayStyling()
                updateOverlayMetrics()
            }
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setFpsOverlayPreset(preset) }
        }

        override fun onPreviewSizeAppearance(widthDp: Int, heightDp: Int, scale: Float, opacity: Float) {
            activeWidthDp = widthDp.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
                HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP,
            )
            activeHeightDp = heightDp.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
                HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP,
            )
            activeScale = scale.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_SCALE,
                HyperShieldSettingsState.MAX_OVERLAY_SCALE,
            )
            activeOpacity = opacity.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_OPACITY,
                HyperShieldSettingsState.MAX_OVERLAY_OPACITY,
            )
            if (isOverlayAdded) {
                applyOverlayStyling()
            }
        }

        override fun onCommitWidthDp(widthDp: Int) {
            activeWidthDp = widthDp.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
                HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP,
            )
            if (isOverlayAdded) applyOverlayStyling()
            persistAsync { preferences.setFpsOverlayWidthDp(activeWidthDp) }
        }

        override fun onCommitHeightDp(heightDp: Int) {
            activeHeightDp = heightDp.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
                HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP,
            )
            if (isOverlayAdded) applyOverlayStyling()
            persistAsync { preferences.setFpsOverlayHeightDp(activeHeightDp) }
        }

        override fun onCommitScale(scale: Float) {
            activeScale = scale.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_SCALE,
                HyperShieldSettingsState.MAX_OVERLAY_SCALE,
            )
            if (isOverlayAdded) applyOverlayStyling()
            persistAsync { preferences.setFpsOverlayScale(activeScale) }
        }

        override fun onCommitOpacity(opacity: Float) {
            activeOpacity = opacity.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_OPACITY,
                HyperShieldSettingsState.MAX_OVERLAY_OPACITY,
            )
            if (isOverlayAdded) applyOverlayStyling()
            persistAsync { preferences.setFpsOverlayOpacity(activeOpacity) }
        }

        override fun onToggleShowLiveNetSpeed(enabled: Boolean) {
            if (!enabled && showLiveNetSpeed && hudSidebarController?.isPanelOpen != true) {
                resetTrafficCounters()
            }
            showLiveNetSpeed = enabled
            if (isOverlayAdded) {
                applyOverlayStyling()
                updateOverlayMetrics()
            }
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setShowLiveNetSpeed(enabled) }
        }

        override fun onToggleShowLivePing(enabled: Boolean) {
            showLivePing = enabled
            if (!enabled) {
                stopPingPolling()
            } else {
                syncPingPollingState()
            }
            if (isOverlayAdded) {
                applyOverlayStyling()
                updateOverlayMetrics()
            }
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setShowLivePing(enabled) }
        }

        override fun onSelectTelemetryRefreshMs(intervalMs: Long) {
            telemetryRefreshIntervalMs = if (intervalMs in HyperShieldSettingsState.TELEMETRY_REFRESH_OPTIONS_MS) {
                intervalMs
            } else {
                HyperShieldSettingsState.DEFAULT_TELEMETRY_REFRESH_MS
            }
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setTelemetryRefreshIntervalMs(telemetryRefreshIntervalMs) }
        }

        override fun onToggleThermalAlert(enabled: Boolean) {
            thermalAlertEnabled = enabled
            if (!enabled) {
                isThermalAlertActive = false
                overlayBackground?.setStroke(dpToPx(1.4f), COLOR_BORDER_NORMAL)
            }
            updateOverlayMetrics()
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setThermalAlertEnabled(enabled) }
        }

        override fun onSelectThermalThresholdC(thresholdC: Int) {
            thermalAlertThresholdC = if (thresholdC in HyperShieldSettingsState.THERMAL_THRESHOLD_OPTIONS_C) {
                thresholdC
            } else {
                HyperShieldSettingsState.DEFAULT_THERMAL_THRESHOLD_C
            }
            updateOverlayMetrics()
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setThermalAlertThresholdC(thermalAlertThresholdC) }
        }

        override fun onToggleCrosshair(enabled: Boolean) {
            crosshairEnabled = enabled
            updateCrosshairWindow()
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setCrosshairEnabled(enabled) }
        }

        override fun onSelectCrosshairStyle(style: CrosshairStyle) {
            crosshairStyle = style
            updateCrosshairWindow()
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setCrosshairStyle(style) }
        }

        override fun onSelectCrosshairColor(colorInt: Int) {
            crosshairColor = colorInt
            updateCrosshairWindow()
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setCrosshairColor(colorInt) }
        }

        override fun onPreviewCrosshairAppearance(sizeDp: Int, opacity: Float) {
            crosshairSizeDp = sizeDp.coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
                HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP,
            )
            crosshairOpacity = opacity.coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_OPACITY,
                HyperShieldSettingsState.MAX_CROSSHAIR_OPACITY,
            )
            updateCrosshairWindow()
        }

        override fun onCommitCrosshairSizeDp(sizeDp: Int) {
            crosshairSizeDp = sizeDp.coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
                HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP,
            )
            updateCrosshairWindow()
            persistAsync { preferences.setCrosshairSizeDp(crosshairSizeDp) }
        }

        override fun onCommitCrosshairOpacity(opacity: Float) {
            crosshairOpacity = opacity.coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_OPACITY,
                HyperShieldSettingsState.MAX_CROSSHAIR_OPACITY,
            )
            updateCrosshairWindow()
            persistAsync { preferences.setCrosshairOpacity(crosshairOpacity) }
        }

        override fun onNudgeCrosshairOffset(dx: Int, dy: Int) {
            crosshairOffsetX = (crosshairOffsetX + dx).coerceIn(
                -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            )
            crosshairOffsetY = (crosshairOffsetY + dy).coerceIn(
                -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            )
            updateCrosshairWindow()
            hudSidebarController?.syncControlState(buildHudControlState())
            val savedX = crosshairOffsetX
            val savedY = crosshairOffsetY
            persistAsync { preferences.setCrosshairOffset(savedX, savedY) }
        }

        override fun onResetCrosshairOffset() {
            crosshairOffsetX = 0
            crosshairOffsetY = 0
            updateCrosshairWindow()
            hudSidebarController?.syncControlState(buildHudControlState())
            persistAsync { preferences.setCrosshairOffset(0, 0) }
        }
    }

    private fun persistAsync(block: suspend () -> Unit) {
        serviceScope.launch(Dispatchers.IO) {
            try {
                block()
            } catch (_: Exception) {
                // Ignore transient DataStore write errors
            }
        }
    }

    private val usagePollRunnable = object : Runnable {
        override fun run() {
            evaluateOverlayVisibility()
            if (needsUsagePolling()) {
                mainHandler.postDelayed(this, USAGE_POLL_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isLandscapeOrientation = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        preferences = HyperShieldPreferences(applicationContext)
        hudSidebarController = HudSidebarController(
            context = this,
            windowManager = windowManager,
            activeGamePackageProvider = { activeSelectedGamePkg },
            controlStateProvider = { buildHudControlState() },
            callbacks = sidebarCallbacks,
            onPanelOpenChanged = { isOpen ->
                deferredSidebarRefreshJob?.cancel()
                deferredSidebarRefreshJob = null
                if (isOpen) {
                    // Render cached state immediately; defer heavy IPC telemetry reads until after the 190ms slide-in
                    hudSidebarController?.syncControlState(buildHudControlState())
                    deferredSidebarRefreshJob = serviceScope.launch {
                        delay(220L)
                        if (hudSidebarController?.isPanelOpen != true) return@launch
                        val refreshedNet = withContext(Dispatchers.Default) {
                            sampleOfflineThermalAndPowerIfDue(force = false)
                            sampleLiveNetSpeed()
                        }
                        if (hudSidebarController?.isPanelOpen != true) return@launch
                        latestNetSpeedText = refreshedNet
                        evaluateOverlayVisibility()
                        updateOverlayMetrics()
                    }
                } else {
                    evaluateOverlayVisibility()
                }
            },
            onChangeShieldOrbMode = { mode ->
                shieldOrbMode = mode
                persistAsync { preferences.setShieldOrbMode(mode) }
            },
        )
        cancelTapToResumeNotification(this)
        ensureNotificationChannel()
        val foregroundStarted = startForegroundNotif()
        setServiceRunning(foregroundStarted)

        // Preload persisted settings immediately from DataStore so OS restarts never lose state
        reloadJob = serviceScope.launch {
            val stored = readPersistedSettings() ?: return@launch
            applySettingsState(stored)
            hasLoadedInitialState = true
            startChargingCapsulePolling()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            setServiceRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }

        setServiceRunning(true)

        // Fast path for live UI slider / toggle updates once initial DataStore state is already loaded
        if (intent != null && intent.action == ACTION_UPDATE && hasLoadedInitialState) {
            applyIntentExtras(intent)
            if (!hasAnyOverlayEnabled()) {
                stopSelf()
                return START_NOT_STICKY
            }
            if (!isOverlayAdded || overlayRoot == null) {
                activateOrStopOverlay()
            } else {
                mainHandler.removeCallbacks(applyStylingRunnable)
                mainHandler.post(applyStylingRunnable)
                mainHandler.removeCallbacks(usagePollRunnable)
                if (needsUsagePolling()) {
                    mainHandler.post(usagePollRunnable)
                }
            }
            return START_STICKY
        }

        reloadJob?.cancel()
        reloadJob = serviceScope.launch {
            // Always load persisted DataStore state first (handles intent == null START_STICKY restarts)
            readPersistedSettings()?.let { stored ->
                applySettingsState(stored)
                hasLoadedInitialState = true
            }

            if (intent != null) {
                applyIntentExtras(intent)
            }

            activateOrStopOverlay()
        }

        return START_STICKY
    }

    private fun applyIntentExtras(intent: Intent) {
        if (intent.hasExtra(EXTRA_ALWAYS_SHOW)) {
            alwaysShowNormalUse = intent.getBooleanExtra(EXTRA_ALWAYS_SHOW, alwaysShowNormalUse)
        }
        if (intent.hasExtra(EXTRA_AUTO_GAMES_ONLY)) {
            autoSelectedGamesOnly = intent.getBooleanExtra(EXTRA_AUTO_GAMES_ONLY, autoSelectedGamesOnly)
        }
        if (intent.hasExtra(EXTRA_SIDEBAR_ALWAYS_SHOW)) {
            sidebarAlwaysShow = intent.getBooleanExtra(EXTRA_SIDEBAR_ALWAYS_SHOW, sidebarAlwaysShow)
        }
        if (intent.hasExtra(EXTRA_SIDEBAR_AUTO_GAMES_ONLY)) {
            sidebarAutoGamesOnly = intent.getBooleanExtra(EXTRA_SIDEBAR_AUTO_GAMES_ONLY, sidebarAutoGamesOnly)
        }
        intent.getStringExtra(EXTRA_PRESET)?.let {
            activePreset = FpsOverlayPreset.fromId(it)
        }
        if (intent.hasExtra(EXTRA_WIDTH_DP)) {
            activeWidthDp = intent.getIntExtra(EXTRA_WIDTH_DP, activeWidthDp).coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
                HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP,
            )
        }
        if (intent.hasExtra(EXTRA_HEIGHT_DP)) {
            activeHeightDp = intent.getIntExtra(EXTRA_HEIGHT_DP, activeHeightDp).coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
                HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP,
            )
        }
        if (intent.hasExtra(EXTRA_SCALE)) {
            activeScale = intent.getFloatExtra(EXTRA_SCALE, activeScale).coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_SCALE,
                HyperShieldSettingsState.MAX_OVERLAY_SCALE,
            )
        }
        if (intent.hasExtra(EXTRA_OPACITY)) {
            activeOpacity = intent.getFloatExtra(EXTRA_OPACITY, activeOpacity).coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_OPACITY,
                HyperShieldSettingsState.MAX_OVERLAY_OPACITY,
            )
        }
        intent.getStringExtra(EXTRA_SHIELD_ORB_MODE)?.let {
            shieldOrbMode = ShieldOrbMode.fromId(it)
        }
        intent.getStringExtra(EXTRA_SHIELD_ORB_GESTURE)?.let {
            shieldOrbGesture = ShieldOrbGesture.fromId(it)
        }
        if (intent.hasExtra(EXTRA_SHIELD_ORB_SIZE_DP)) {
            shieldOrbSizeDp = intent.getIntExtra(EXTRA_SHIELD_ORB_SIZE_DP, shieldOrbSizeDp).coerceIn(
                HyperShieldSettingsState.MIN_SHIELD_ORB_SIZE_DP,
                HyperShieldSettingsState.MAX_SHIELD_ORB_SIZE_DP,
            )
        }
        if (intent.hasExtra(EXTRA_SHIELD_ORB_IDLE_OPACITY)) {
            shieldOrbIdleOpacity = intent.getFloatExtra(EXTRA_SHIELD_ORB_IDLE_OPACITY, shieldOrbIdleOpacity).coerceIn(
                HyperShieldSettingsState.MIN_SHIELD_ORB_IDLE_OPACITY,
                HyperShieldSettingsState.MAX_SHIELD_ORB_IDLE_OPACITY,
            )
        }
        if (intent.hasExtra(EXTRA_SHIELD_ORB_AUTO_TUCK)) {
            shieldOrbAutoTuck = intent.getBooleanExtra(EXTRA_SHIELD_ORB_AUTO_TUCK, shieldOrbAutoTuck)
        }
        if (intent.hasExtra(EXTRA_SHIELD_ORB_MOVE_ASIDE_FULLSCREEN)) {
            shieldOrbMoveAsideFullscreen = intent.getBooleanExtra(
                EXTRA_SHIELD_ORB_MOVE_ASIDE_FULLSCREEN,
                shieldOrbMoveAsideFullscreen,
            )
        }
        if (intent.hasExtra(EXTRA_SHIELD_ORB_HIDE_ON_LANDSCAPE)) {
            shieldOrbHideOnLandscape = intent.getBooleanExtra(
                EXTRA_SHIELD_ORB_HIDE_ON_LANDSCAPE,
                shieldOrbHideOnLandscape,
            )
        }
        if (intent.hasExtra(EXTRA_SHIELD_ORB_HIDDEN_APPS)) {
            shieldOrbHiddenApps = intent.getStringArrayListExtra(EXTRA_SHIELD_ORB_HIDDEN_APPS)?.toSet() ?: emptySet()
        }
        if (intent.hasExtra(EXTRA_CLOSE_ORB_ON_OUTSIDE_TAP)) {
            closeOrbOnOutsideTap = intent.getBooleanExtra(
                EXTRA_CLOSE_ORB_ON_OUTSIDE_TAP,
                closeOrbOnOutsideTap,
            )
        }
        intent.getStringExtra(EXTRA_SHIELD_ORB_ACCENT)?.let {
            shieldOrbAccent = ShieldOrbAccent.fromId(it)
        }
        intent.getStringExtra(EXTRA_SHIELD_ORB_SLOTS_JSON)?.let { rawJson ->
            shieldOrbSlots = HyperShieldPreferences.parseShieldOrbSlotsJson(rawJson)
        }
        if (intent.hasExtra(EXTRA_LOCK_HUD_POSITION)) {
            lockHudPosition = intent.getBooleanExtra(EXTRA_LOCK_HUD_POSITION, lockHudPosition)
        }
        if (intent.hasExtra(EXTRA_TELEMETRY_REFRESH_MS)) {
            val rawRefresh = intent.getLongExtra(EXTRA_TELEMETRY_REFRESH_MS, telemetryRefreshIntervalMs)
            telemetryRefreshIntervalMs = if (rawRefresh in HyperShieldSettingsState.TELEMETRY_REFRESH_OPTIONS_MS) {
                rawRefresh
            } else {
                HyperShieldSettingsState.DEFAULT_TELEMETRY_REFRESH_MS
            }
        }
        if (intent.hasExtra(EXTRA_THERMAL_ALERT_ENABLED)) {
            thermalAlertEnabled = intent.getBooleanExtra(EXTRA_THERMAL_ALERT_ENABLED, thermalAlertEnabled)
            if (!thermalAlertEnabled) {
                isThermalAlertActive = false
            }
        }
        if (intent.hasExtra(EXTRA_THERMAL_THRESHOLD_C)) {
            val rawThresh = intent.getIntExtra(EXTRA_THERMAL_THRESHOLD_C, thermalAlertThresholdC)
            thermalAlertThresholdC = if (rawThresh in HyperShieldSettingsState.THERMAL_THRESHOLD_OPTIONS_C) {
                rawThresh
            } else {
                HyperShieldSettingsState.DEFAULT_THERMAL_THRESHOLD_C
            }
        }
        if (intent.hasExtra(EXTRA_SHOW_LIVE_NET_SPEED)) {
            val nextNet = intent.getBooleanExtra(EXTRA_SHOW_LIVE_NET_SPEED, showLiveNetSpeed)
            if (!nextNet && showLiveNetSpeed && hudSidebarController?.isPanelOpen != true) {
                resetTrafficCounters()
            }
            showLiveNetSpeed = nextNet
        }
        if (intent.hasExtra(EXTRA_SHOW_LIVE_PING)) {
            val nextPing = intent.getBooleanExtra(EXTRA_SHOW_LIVE_PING, showLivePing)
            if (!nextPing && showLivePing) {
                stopPingPolling()
            }
            showLivePing = nextPing
        }
        if (intent.hasExtra(EXTRA_CROSSHAIR_ENABLED)) {
            crosshairEnabled = intent.getBooleanExtra(EXTRA_CROSSHAIR_ENABLED, crosshairEnabled)
        }
        intent.getStringExtra(EXTRA_CROSSHAIR_STYLE)?.let {
            crosshairStyle = CrosshairStyle.fromId(it)
        }
        if (intent.hasExtra(EXTRA_CROSSHAIR_COLOR)) {
            crosshairColor = intent.getIntExtra(EXTRA_CROSSHAIR_COLOR, crosshairColor)
        }
        if (intent.hasExtra(EXTRA_CROSSHAIR_SIZE_DP)) {
            crosshairSizeDp = intent.getIntExtra(EXTRA_CROSSHAIR_SIZE_DP, crosshairSizeDp).coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
                HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP,
            )
        }
        if (intent.hasExtra(EXTRA_CROSSHAIR_OPACITY)) {
            crosshairOpacity = intent.getFloatExtra(EXTRA_CROSSHAIR_OPACITY, crosshairOpacity).coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_OPACITY,
                HyperShieldSettingsState.MAX_CROSSHAIR_OPACITY,
            )
        }
        if (intent.hasExtra(EXTRA_CROSSHAIR_OFFSET_X)) {
            crosshairOffsetX = intent.getIntExtra(EXTRA_CROSSHAIR_OFFSET_X, crosshairOffsetX).coerceIn(
                -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            )
        }
        if (intent.hasExtra(EXTRA_CROSSHAIR_OFFSET_Y)) {
            crosshairOffsetY = intent.getIntExtra(EXTRA_CROSSHAIR_OFFSET_Y, crosshairOffsetY).coerceIn(
                -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            )
        }
        if (intent.hasExtra(EXTRA_SHIZUKU_PRO_MODE)) {
            val nextShizuku = intent.getBooleanExtra(EXTRA_SHIZUKU_PRO_MODE, shizukuProMode)
            if (nextShizuku != shizukuProMode) {
                shizukuProMode = nextShizuku
                if (!nextShizuku) {
                    stopShizukuPolling()
                }
            }
        }
        if (intent.hasExtra(EXTRA_SMART_CHARGE_ENABLED)) {
            smartChargeAlarmEnabled = intent.getBooleanExtra(EXTRA_SMART_CHARGE_ENABLED, smartChargeAlarmEnabled)
        }
        if (intent.hasExtra(EXTRA_SMART_CHARGE_TARGET)) {
            val rawTarget = intent.getIntExtra(EXTRA_SMART_CHARGE_TARGET, smartChargeTargetPercent)
            smartChargeTargetPercent = if (rawTarget in HyperShieldSettingsState.SMART_CHARGE_TARGET_OPTIONS) {
                rawTarget
            } else {
                HyperShieldSettingsState.DEFAULT_SMART_CHARGE_TARGET_PERCENT
            }
        }
        if (intent.hasExtra(EXTRA_LIVE_CAPSULE_ENABLED)) {
            val nextCapsuleEnabled = intent.getBooleanExtra(EXTRA_LIVE_CAPSULE_ENABLED, liveChargingCapsuleEnabled)
            if (liveChargingCapsuleEnabled && !nextCapsuleEnabled) {
                LiveChargingCapsuleManager.clearAllChargingUi(this)
            }
            liveChargingCapsuleEnabled = nextCapsuleEnabled
        }
        intent.getStringExtra(EXTRA_CAPSULE_COMPACT_MODE)?.let {
            capsuleCompactMode = CapsuleCompactMode.fromId(it)
        }
        intent.getStringExtra(EXTRA_CHARGING_GLOW_MODE)?.let {
            chargingGlowMode = ChargingGlowMode.fromId(it)
        }
        var capsuleDimensionsUpdated = false
        if (intent.hasExtra(EXTRA_CHARGING_CAPSULE_WIDTH_DP)) {
            chargingCapsuleWidthDp = intent.getIntExtra(
                EXTRA_CHARGING_CAPSULE_WIDTH_DP,
                chargingCapsuleWidthDp,
            ).coerceIn(
                HyperShieldSettingsState.MIN_CHARGING_CAPSULE_WIDTH_DP,
                HyperShieldSettingsState.MAX_CHARGING_CAPSULE_WIDTH_DP,
            )
            capsuleDimensionsUpdated = true
        }
        if (intent.hasExtra(EXTRA_CHARGING_CAPSULE_HEIGHT_DP)) {
            chargingCapsuleHeightDp = intent.getIntExtra(
                EXTRA_CHARGING_CAPSULE_HEIGHT_DP,
                chargingCapsuleHeightDp,
            ).coerceIn(
                HyperShieldSettingsState.MIN_CHARGING_CAPSULE_HEIGHT_DP,
                HyperShieldSettingsState.MAX_CHARGING_CAPSULE_HEIGHT_DP,
            )
            capsuleDimensionsUpdated = true
        }
        if (intent.hasExtra(EXTRA_CHARGING_CAPSULE_TOP_OFFSET_DP)) {
            chargingCapsuleTopOffsetDp = intent.getIntExtra(
                EXTRA_CHARGING_CAPSULE_TOP_OFFSET_DP,
                chargingCapsuleTopOffsetDp,
            ).coerceIn(
                HyperShieldSettingsState.MIN_CHARGING_CAPSULE_TOP_OFFSET_DP,
                HyperShieldSettingsState.MAX_CHARGING_CAPSULE_TOP_OFFSET_DP,
            )
            capsuleDimensionsUpdated = true
        }
        if (capsuleDimensionsUpdated) {
            ChargingGlowOverlay.updateLayoutDimensions(
                this,
                chargingCapsuleWidthDp,
                chargingCapsuleHeightDp,
                chargingCapsuleTopOffsetDp,
            )
        }
        if (intent.hasExtra(EXTRA_CUSTOM_PRIVATE_DNS)) {
            customPrivateDns = intent.getStringExtra(EXTRA_CUSTOM_PRIVATE_DNS)?.trim().orEmpty()
        }
        intent.getStringExtra(EXTRA_CALL_BLOCK_TARGET)?.let {
            callBlockTarget = CallBlockTarget.fromId(it)
        }
        intent.getStringArrayListExtra(EXTRA_AUTO_GAME_PACKAGES)?.let { list ->
            autoGamePackages = list.toSet()
            if (activeSelectedGamePkg != null && activeSelectedGamePkg !in autoGamePackages) {
                updateActiveSelectedGame(null)
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!hasLoadedInitialState || hasAnyOverlayEnabled()) {
            scheduleRestartBroadcast()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isLandscapeOrientation = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        hudSidebarController?.onConfigurationChanged()
        evaluateOverlayVisibility()
        clampFpsPillToScreenBounds()
        updateCrosshairWindow()
    }

    private fun startChargingCapsulePolling() {
        if (chargingCapsulePollJob?.isActive == true) return
        chargingCapsulePollJob = serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                val screenOn = runCatching { pm?.isInteractive ?: true }.getOrDefault(true)
                val actuallyCharging = LiveChargingCapsuleManager.isActuallyCharging(this@FloatingFpsService)
                if (!actuallyCharging) {
                    LiveChargingCapsuleManager.clearAllChargingUi(this@FloatingFpsService)
                } else if (screenOn && (liveChargingCapsuleEnabled || smartChargeAlarmEnabled)) {
                    val battery = HardwareTelemetry.getBatteryTelemetry(this@FloatingFpsService)
                    SmartChargingMonitor.evaluate(
                        context = this@FloatingFpsService,
                        battery = battery,
                        enabled = smartChargeAlarmEnabled,
                        targetPercent = smartChargeTargetPercent,
                        liveChargingCapsuleEnabled = liveChargingCapsuleEnabled,
                        capsuleCompactMode = capsuleCompactMode,
                        chargingGlowMode = chargingGlowMode,
                        capsuleWidthDp = chargingCapsuleWidthDp,
                        capsuleHeightDp = chargingCapsuleHeightDp,
                        capsuleTopOffsetDp = chargingCapsuleTopOffsetDp,
                    )
                }
                delay(3_000L)
            }
        }
    }

    override fun onDestroy() {
        finishActiveGameSession()
        stopPingPolling()
        stopShizukuPolling()
        chargingCapsulePollJob?.cancel()
        chargingCapsulePollJob = null
        detachCrosshairOverlay()
        cancelOverlayAnimators()
        reloadJob?.cancel()
        deferredSidebarRefreshJob?.cancel()
        deferredSidebarRefreshJob = null
        activeGamePackage = null
        serviceScope.cancel()
        stopFrameTracking()
        mainHandler.removeCallbacks(applyStylingRunnable)
        mainHandler.removeCallbacks(usagePollRunnable)
        hudSidebarController?.destroy()
        hudSidebarController = null
        if (isOverlayAdded) {
            overlayRoot?.let { view ->
                try {
                    windowManager.removeView(view)
                } catch (_: Exception) {
                    // View already detached
                }
            }
            isOverlayAdded = false
        }
        clearOverlayViews()
        setServiceRunning(false)
        super.onDestroy()
    }

    private suspend fun readPersistedSettings(): HyperShieldSettingsState? {
        return try {
            withContext(Dispatchers.IO) {
                preferences.readSnapshot()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun applySettingsState(state: HyperShieldSettingsState) {
        alwaysShowNormalUse = state.fpsAlwaysShow
        autoSelectedGamesOnly = state.fpsAutoGamesOnly
        sidebarAlwaysShow = state.sidebarAlwaysShow
        sidebarAutoGamesOnly = state.sidebarAutoGamesOnly
        activePreset = state.fpsOverlayPreset
        activeWidthDp = state.fpsOverlayWidthDp.coerceIn(
            HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
            HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP,
        )
        activeHeightDp = state.fpsOverlayHeightDp.coerceIn(
            HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
            HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP,
        )
        activeScale = state.fpsOverlayScale.coerceIn(
            HyperShieldSettingsState.MIN_OVERLAY_SCALE,
            HyperShieldSettingsState.MAX_OVERLAY_SCALE,
        )
        activeOpacity = state.fpsOverlayOpacity.coerceIn(
            HyperShieldSettingsState.MIN_OVERLAY_OPACITY,
            HyperShieldSettingsState.MAX_OVERLAY_OPACITY,
        )
        shieldOrbMode = state.shieldOrbMode
        shieldOrbGesture = state.shieldOrbGesture
        shieldOrbSizeDp = state.shieldOrbSizeDp.coerceIn(
            HyperShieldSettingsState.MIN_SHIELD_ORB_SIZE_DP,
            HyperShieldSettingsState.MAX_SHIELD_ORB_SIZE_DP,
        )
        shieldOrbIdleOpacity = state.shieldOrbIdleOpacity.coerceIn(
            HyperShieldSettingsState.MIN_SHIELD_ORB_IDLE_OPACITY,
            HyperShieldSettingsState.MAX_SHIELD_ORB_IDLE_OPACITY,
        )
        shieldOrbAutoTuck = state.shieldOrbAutoTuck
        shieldOrbMoveAsideFullscreen = state.shieldOrbMoveAsideFullscreen
        shieldOrbHideOnLandscape = state.shieldOrbHideOnLandscape
        shieldOrbHiddenApps = state.shieldOrbHiddenApps
        closeOrbOnOutsideTap = state.closeOrbOnOutsideTap
        shieldOrbAccent = state.shieldOrbAccent
        shieldOrbSlots = HyperShieldPreferences.normalizeShieldOrbSlots(state.shieldOrbSlots)
        lockHudPosition = state.lockHudPosition
        telemetryRefreshIntervalMs = state.telemetryRefreshIntervalMs
        thermalAlertEnabled = state.thermalAlertEnabled
        thermalAlertThresholdC = state.thermalAlertThresholdC
        if (!state.showLiveNetSpeed && showLiveNetSpeed && hudSidebarController?.isPanelOpen != true) {
            resetTrafficCounters()
        }
        showLiveNetSpeed = state.showLiveNetSpeed
        if (showLivePing && !state.showLivePing) {
            stopPingPolling()
        }
        showLivePing = state.showLivePing
        crosshairEnabled = state.crosshairEnabled
        crosshairStyle = state.crosshairStyle
        crosshairColor = state.crosshairColor
        crosshairSizeDp = state.crosshairSizeDp.coerceIn(
            HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
            HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP,
        )
        crosshairOpacity = state.crosshairOpacity.coerceIn(
            HyperShieldSettingsState.MIN_CROSSHAIR_OPACITY,
            HyperShieldSettingsState.MAX_CROSSHAIR_OPACITY,
        )
        crosshairOffsetX = state.crosshairOffsetX.coerceIn(
            -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
        )
        crosshairOffsetY = state.crosshairOffsetY.coerceIn(
            -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
        )
        if (shizukuProMode && !state.shizukuProMode) {
            stopShizukuPolling()
        }
        shizukuProMode = state.shizukuProMode
        smartChargeAlarmEnabled = state.smartChargeAlarmEnabled
        smartChargeTargetPercent = state.smartChargeTargetPercent
        liveChargingCapsuleEnabled = state.liveChargingCapsuleEnabled
        capsuleCompactMode = state.capsuleCompactMode
        chargingGlowMode = state.chargingGlowMode
        chargingCapsuleWidthDp = state.chargingCapsuleWidthDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_WIDTH_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_WIDTH_DP,
        )
        chargingCapsuleHeightDp = state.chargingCapsuleHeightDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_HEIGHT_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_HEIGHT_DP,
        )
        chargingCapsuleTopOffsetDp = state.chargingCapsuleTopOffsetDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_TOP_OFFSET_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_TOP_OFFSET_DP,
        )
        autoGamePackages = state.autoFpsGamePackages
        customPrivateDns = state.customPrivateDns
        callBlockTarget = state.callBlockTarget
        if (activeSelectedGamePkg != null && activeSelectedGamePkg !in autoGamePackages) {
            updateActiveSelectedGame(null)
        }
    }

    private fun activateOrStopOverlay() {
        if (!hasAnyOverlayEnabled()) {
            stopSelf()
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        if (!isOverlayAdded || overlayRoot == null) {
            createOverlayView()
        }

        hudSidebarController?.updateOrbConfig(buildShieldOrbConfig())

        if (isOverlayAdded) {
            applyOverlayStyling()
            updateOverlayMetrics()
        }
        updateCrosshairWindow()
        evaluateOverlayVisibility()
        hudSidebarController?.syncControlState(buildHudControlState())

        mainHandler.removeCallbacks(usagePollRunnable)
        if (needsUsagePolling()) {
            mainHandler.post(usagePollRunnable)
        }
    }

    private fun scheduleRestartBroadcast() {
        val restartIntent = Intent(applicationContext, FpsServiceRestartReceiver::class.java)
        try {
            val pendingIntent = PendingIntent.getBroadcast(
                applicationContext,
                105,
                restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            if (alarmManager != null) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + 1_200L,
                    pendingIntent,
                )
                return
            }
        } catch (_: Exception) {
            // Fall back to direct broadcast below
        }
        try {
            sendBroadcast(restartIntent)
        } catch (_: Exception) {
            // Ignore if broadcast cannot be sent
        }
    }

    private fun getScreenBounds(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val bounds = windowManager.currentWindowMetrics.bounds
                bounds.width() to bounds.height()
            } catch (_: Exception) {
                resources.displayMetrics.widthPixels to resources.displayMetrics.heightPixels
            }
        } else {
            resources.displayMetrics.widthPixels to resources.displayMetrics.heightPixels
        }
    }

    private fun clampFpsPillToScreenBounds() {
        val root = overlayRoot ?: return
        val lp = layoutParams ?: return
        if (!isOverlayAdded) return

        val (screenW, screenH) = getScreenBounds()
        val pillW = lp.width.takeIf { it > 0 } ?: root.width.takeIf { it > 0 } ?: dpToPx(activeWidthDp.toFloat())
        val pillH = lp.height.takeIf { it > 0 } ?: root.height.takeIf { it > 0 } ?: dpToPx(activeHeightDp.toFloat())
        val maxX = (screenW - pillW).coerceAtLeast(0)
        val maxY = (screenH - pillH).coerceAtLeast(0)

        lp.x = lp.x.coerceIn(0, maxX)
        lp.y = lp.y.coerceIn(0, maxY)
        try {
            windowManager.updateViewLayout(root, lp)
        } catch (_: Exception) {
            // Ignore if detached during rotation
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundNotif(): Boolean {
        return try {
            val notif = buildNotification()
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notif, serviceType)
            _lastOverlayError.value = null
            true
        } catch (_: SecurityException) {
            setServiceRunning(false)
            _lastOverlayError.value = "Notification or foreground permission missing — enable notifications for HyperShield."
            stopSelf()
            false
        } catch (e: Exception) {
            setServiceRunning(false)
            val isFgsBlocked = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) ||
                e is IllegalStateException
            if (isFgsBlocked) {
                postTapToResumeNotification(applicationContext)
                _lastOverlayError.value = "Android blocked starting the floating HUD in the background. Open HyperShield to start it."
            } else {
                _lastOverlayError.value = "Unable to start Floating FPS HUD service right now."
            }
            stopSelf()
            false
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.fps_service_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.fps_service_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)

        val sessionChannel = NotificationChannel(
            SESSION_CHANNEL_ID,
            getString(R.string.game_session_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = getString(R.string.game_session_channel_desc)
            setShowBadge(true)
        }
        manager.createNotificationChannel(sessionChannel)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, FloatingFpsService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(getString(R.string.fps_notification_title))
            .setContentText(getString(R.string.fps_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "Stop HUD", stopPending)
            .build()
    }

    /**
     * Builds the sleek dark-obsidian FPS meter matching the target design:
     * - Top row: Big bold Emerald FPS number + muted "FPS" unit on left;
     *            stacked Cyan frame-time ("8.3 ms") + Gold/Red temp ("34.2°C") on right.
     * - Middle:  Live FpsSparklineView graph (Medium & Large).
     * - Footer:  "Display • 120Hz" on left + live Net Speed ("↓ 142 KB/s") on right.
     */
    private fun createGlassPillBackground(borderColor: Int = COLOR_BORDER_NORMAL): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(COLOR_OVERLAY_BG_TOP, COLOR_OVERLAY_BG_BOTTOM),
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(20f).toFloat()
            setStroke(dpToPx(1.2f), borderColor)
        }

    private fun createOverlayView() {
        val bg = createGlassPillBackground(COLOR_BORDER_NORMAL)
        overlayBackground = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            clipChildren = true
            clipToPadding = true
            isClickable = true
            background = bg
            alpha = 0f
            scaleX = 0.90f
            scaleY = 0.90f
            visibility = View.GONE
            elevation = dpToPx(6f).toFloat()
        }

        // Top Row: [ Big FPS + "FPS" ]  <--->  [ 8.3 ms / 34.2°C ]
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        val leftFpsGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM or Gravity.START
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val fpsNumTv = TextView(this).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(COLOR_EMERALD)
            includeFontPadding = false
            maxLines = 1
            isSingleLine = true
            text = "0"
        }

        val fpsUnitTv = TextView(this).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(COLOR_TEXT_MUTED)
            includeFontPadding = false
            maxLines = 1
            isSingleLine = true
            text = " FPS"
            setPadding(dpToPx(2f), 0, 0, dpToPx(3f))
        }

        leftFpsGroup.addView(fpsNumTv)
        leftFpsGroup.addView(fpsUnitTv)

        val rightStatsGroup = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        val rightTopRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        val frameMsTv = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            setTextColor(COLOR_FRAME_CYAN)
            includeFontPadding = false
            gravity = Gravity.END
            maxLines = 1
            isSingleLine = true
            text = "0.0 ms"
        }

        val thermalBadgeTv = TextView(this).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(COLOR_EMERALD)
            includeFontPadding = false
            gravity = Gravity.CENTER
            maxLines = 1
            isSingleLine = true
            text = HudThermalLevel.COOL.label
            setPadding(dpToPx(4f), dpToPx(1.5f), dpToPx(4f), dpToPx(1.5f))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginStart = dpToPx(4f)
            }
        }

        rightTopRow.addView(frameMsTv)
        rightTopRow.addView(thermalBadgeTv)

        val tempTv = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            setTextColor(COLOR_TEMP_GOLD)
            includeFontPadding = false
            gravity = Gravity.END
            maxLines = 1
            isSingleLine = true
            text = "--°C"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dpToPx(2f)
            }
        }

        rightStatsGroup.addView(rightTopRow)
        rightStatsGroup.addView(tempTv)

        topRow.addView(leftFpsGroup)
        topRow.addView(rightStatsGroup)

        // Middle Sparkline Graph
        val sparkline = FpsSparklineView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ).apply {
                topMargin = dpToPx(5f)
            }
        }

        // Large HUD Frame Pacing Row: [ 1% Low 112 ]  [ Stab 98% ]  [ Peak 12.4ms ]
        val largeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dpToPx(4f)
            }
        }

        val largeOnePctTv = TextView(this).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(COLOR_EMERALD)
            includeFontPadding = false
            gravity = Gravity.START
            maxLines = 1
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            text = "1% Low 0"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f)
        }

        val largeStabTv = TextView(this).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(COLOR_EMERALD)
            includeFontPadding = false
            gravity = Gravity.CENTER
            maxLines = 1
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            text = "Stab 0%"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.95f)
        }

        val largePeakTv = TextView(this).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(COLOR_FRAME_CYAN)
            includeFontPadding = false
            gravity = Gravity.END
            maxLines = 1
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            text = "Peak --ms"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f)
        }

        largeRow.addView(largeOnePctTv)
        largeRow.addView(largeStabTv)
        largeRow.addView(largePeakTv)

        // Bottom Footer Row: [ Display • 120Hz ]  <--->  [ ↓ 142 KB/s ]
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dpToPx(4f)
            }
        }

        val footerLeft = TextView(this).apply {
            typeface = Typeface.SANS_SERIF
            setTextColor(COLOR_TEXT_MUTED)
            includeFontPadding = false
            maxLines = 1
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            text = "Display • 60Hz"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val footerRight = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            setTextColor(COLOR_TEXT_MUTED)
            includeFontPadding = false
            gravity = Gravity.END
            maxLines = 1
            isSingleLine = true
            text = ""
            setPadding(dpToPx(6f), 0, 0, 0)
        }

        footer.addView(footerLeft)
        footer.addView(footerRight)

        root.addView(topRow)
        root.addView(sparkline)
        root.addView(largeRow)
        root.addView(footer)

        val initialWidthPx = dpToPx(activeWidthDp.toFloat())
        val initialHeightPx = dpToPx(activeHeightDp.toFloat())
        val (screenW, _) = getScreenBounds()
        val topRightX = (screenW - initialWidthPx - dpToPx(16f)).coerceAtLeast(dpToPx(16f))

        val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            if (lockHudPosition) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0

        val params = WindowManager.LayoutParams(
            initialWidthPx,
            initialHeightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            baseFlags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = topRightX
            y = dpToPx(88f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        root.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f
            private var moved = false
            private val touchSlopPx = dpToPx(6f)

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                if (lockHudPosition) return false
                val lp = layoutParams ?: return false
                return when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        pillSnapAnimator?.cancel()
                        initialX = lp.x
                        initialY = lp.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        moved = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - initialTouchX
                        val dy = event.rawY - initialTouchY
                        if (abs(dx) > touchSlopPx || abs(dy) > touchSlopPx) {
                            moved = true
                        }
                        val (curScreenW, curScreenH) = getScreenBounds()
                        val boxW = lp.width.takeIf { it > 0 } ?: root.width
                        val boxH = lp.height.takeIf { it > 0 } ?: root.height
                        val maxX = (curScreenW - boxW).coerceAtLeast(0)
                        val maxY = (curScreenH - boxH).coerceAtLeast(0)
                        lp.x = (initialX + dx.roundToInt()).coerceIn(0, maxX)
                        lp.y = (initialY + dy.roundToInt()).coerceIn(0, maxY)
                        if (isOverlayAdded) {
                            try {
                                windowManager.updateViewLayout(root, lp)
                            } catch (_: Exception) {
                                // Ignore if detached during drag
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (moved) {
                            snapPillToNearestHorizontalEdge(root, lp)
                        } else {
                            v.performClick()
                        }
                        true
                    }
                    else -> false
                }
            }
        })

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        overlayRoot = root
        fpsNumberView = fpsNumTv
        fpsUnitView = fpsUnitTv
        frameTimeView = frameMsTv
        thermalBadgeView = thermalBadgeTv
        tempView = tempTv
        sparklineView = sparkline
        largeMetricsRow = largeRow
        largeOnePercentView = largeOnePctTv
        largeStabilityView = largeStabTv
        largePeakSpikeView = largePeakTv
        footerRow = footer
        footerLeftView = footerLeft
        footerRightView = footerRight
        layoutParams = params

        try {
            windowManager.addView(root, params)
            isOverlayAdded = true
            _lastOverlayError.value = null
        } catch (_: SecurityException) {
            isOverlayAdded = false
            clearOverlayViews()
            _lastOverlayError.value = "Display over other apps permission is required to show the Floating FPS HUD."
            stopSelf()
        } catch (_: IllegalStateException) {
            isOverlayAdded = false
            clearOverlayViews()
            _lastOverlayError.value = "Overlay window could not be attached right now. Please try toggling again."
            stopSelf()
        } catch (_: Exception) {
            isOverlayAdded = false
            clearOverlayViews()
            _lastOverlayError.value = "Unable to display the Floating FPS overlay on this screen."
            stopSelf()
        }
    }

    private fun clearOverlayViews() {
        overlayRoot = null
        overlayBackground = null
        fpsNumberView = null
        fpsUnitView = null
        frameTimeView = null
        thermalBadgeView = null
        tempView = null
        sparklineView = null
        largeMetricsRow = null
        largeOnePercentView = null
        largeStabilityView = null
        largePeakSpikeView = null
        footerRow = null
        footerLeftView = null
        footerRightView = null
    }

    private fun applyOverlayStyling() {
        val root = overlayRoot ?: return
        val fpsNum = fpsNumberView ?: return
        val fpsUnit = fpsUnitView ?: return
        val frameMs = frameTimeView ?: return
        val tempTv = tempView ?: return
        val footer = footerRow ?: return
        val footerL = footerLeftView ?: return
        val footerR = footerRightView ?: return

        val bg = overlayBackground ?: createGlassPillBackground(COLOR_BORDER_NORMAL)
            .also { overlayBackground = it }

        if (rimGlowAnimator?.isRunning != true) {
            bg.setStroke(dpToPx(1.2f), if (isThermalAlertActive) COLOR_RED else COLOR_BORDER_NORMAL)
        }
        if (root.background !== bg) {
            root.background = bg
        }
        if (isPillVisibleTarget && pillVisibilityAnimator?.isRunning != true) {
            root.alpha = activeOpacity
        }
        root.isClickable = !lockHudPosition

        val padH = dpToPx(12f)
        val padV = dpToPx(if (activeHeightDp <= 68) 6f else 8f)
        root.setPadding(padH, padV, padH, padV)

        val targetWidthPx = dpToPx(activeWidthDp.toFloat())
        val requestedHeightPx = dpToPx(activeHeightDp.toFloat())

        val fpsNumSp: Float
        val unitSp: Float
        val rightStatSp: Float
        val thermalBadgeSp: Float
        val largeMetricsSp: Float
        val footerSp: Float
        val showLargeMetrics: Boolean
        val showFooter: Boolean

        when (activePreset) {
            FpsOverlayPreset.MINI -> {
                fpsNumSp = 20f * activeScale
                unitSp = 10f * activeScale
                rightStatSp = 10f * activeScale
                thermalBadgeSp = 7.5f * activeScale
                largeMetricsSp = 9f * activeScale
                footerSp = 9.5f * activeScale
                showLargeMetrics = false
                showFooter = showLivePing || showLiveNetSpeed
            }
            FpsOverlayPreset.MEDIUM -> {
                fpsNumSp = 24f * activeScale
                unitSp = 11f * activeScale
                rightStatSp = 10.5f * activeScale
                thermalBadgeSp = 8f * activeScale
                largeMetricsSp = 9.5f * activeScale
                footerSp = 9.5f * activeScale
                showLargeMetrics = false
                showFooter = true
            }
            FpsOverlayPreset.LARGE -> {
                fpsNumSp = 27f * activeScale
                unitSp = 12f * activeScale
                rightStatSp = 11f * activeScale
                thermalBadgeSp = 8.5f * activeScale
                largeMetricsSp = 9.5f * activeScale
                footerSp = 10f * activeScale
                showLargeMetrics = true
                showFooter = true
            }
        }

        fpsNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, fpsNumSp)
        fpsUnit.setTextSize(TypedValue.COMPLEX_UNIT_SP, unitSp)
        frameMs.setTextSize(TypedValue.COMPLEX_UNIT_SP, rightStatSp)
        thermalBadgeView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, thermalBadgeSp)
        tempTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, rightStatSp)
        largeOnePercentView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, largeMetricsSp)
        largeStabilityView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, largeMetricsSp)
        largePeakSpikeView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, largeMetricsSp)
        largeMetricsRow?.visibility = if (showLargeMetrics) View.VISIBLE else View.GONE
        footerL.setTextSize(TypedValue.COMPLEX_UNIT_SP, footerSp)
        footerR.setTextSize(TypedValue.COMPLEX_UNIT_SP, footerSp)
        footer.visibility = if (showFooter) View.VISIBLE else View.GONE

        // Compute exact minimum content height so top row, large pacing row & footer never clip
        val topRowHeightPx = maxOf(
            spToPx(fpsNumSp * 1.15f),
            spToPx(rightStatSp * 2.5f) + dpToPx(4f),
        )
        val largeMetricsHeightPx = if (showLargeMetrics) spToPx(largeMetricsSp * 1.35f) + dpToPx(4f) else 0
        val footerHeightPx = if (showFooter) spToPx(footerSp * 1.3f) + dpToPx(4f) else 0
        val minTextContainerHeightPx = topRowHeightPx + largeMetricsHeightPx + footerHeightPx + (padV * 2)
        val finalHeightPx = maxOf(requestedHeightPx, minTextContainerHeightPx)

        // Expand/shrink sparkline dynamically to fill remaining space in Medium & Large modes
        val remainingForSparklinePx = finalHeightPx - minTextContainerHeightPx - dpToPx(5f)
        sparklineView?.let { graph ->
            val showSparkline = activePreset != FpsOverlayPreset.MINI && remainingForSparklinePx >= dpToPx(16f)
            graph.visibility = if (showSparkline) View.VISIBLE else View.GONE
        }

        root.gravity = if (sparklineView?.visibility == View.VISIBLE) {
            Gravity.TOP or Gravity.START
        } else {
            Gravity.CENTER_VERTICAL or Gravity.START
        }

        if (isOverlayAdded) {
            layoutParams?.let { lp ->
                val (screenW, screenH) = getScreenBounds()
                lp.flags = if (lockHudPosition) {
                    lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                } else {
                    lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                }
                val startW = lp.width.takeIf { it > 0 } ?: targetWidthPx
                val startH = lp.height.takeIf { it > 0 } ?: finalHeightPx
                val bigResizeDelta = abs(startW - targetWidthPx) > dpToPx(8f) ||
                    abs(startH - finalHeightPx) > dpToPx(8f)

                if (bigResizeDelta && root.visibility == View.VISIBLE) {
                    animatePillResize(root, lp, startW, targetWidthPx, startH, finalHeightPx)
                } else {
                    pillSizeAnimator?.cancel()
                    lp.width = targetWidthPx
                    lp.height = finalHeightPx
                    val maxX = (screenW - lp.width).coerceAtLeast(0)
                    val maxY = (screenH - lp.height).coerceAtLeast(0)
                    lp.x = lp.x.coerceIn(0, maxX)
                    lp.y = lp.y.coerceIn(0, maxY)
                    try {
                        windowManager.updateViewLayout(root, lp)
                    } catch (_: Exception) {
                        // View not attached yet
                    }
                }
            }
        }
    }

    private fun animatePillResize(
        root: LinearLayout,
        lp: WindowManager.LayoutParams,
        fromW: Int,
        toW: Int,
        fromH: Int,
        toH: Int,
    ) {
        pillSizeAnimator?.cancel()
        pillSizeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260L
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { anim ->
                if (!isOverlayAdded) return@addUpdateListener
                val f = anim.animatedValue as Float
                val (screenW, screenH) = getScreenBounds()
                lp.width = (fromW + ((toW - fromW) * f)).roundToInt().coerceAtLeast(dpToPx(96f))
                lp.height = (fromH + ((toH - fromH) * f)).roundToInt().coerceAtLeast(dpToPx(44f))
                val maxX = (screenW - lp.width).coerceAtLeast(0)
                val maxY = (screenH - lp.height).coerceAtLeast(0)
                lp.x = lp.x.coerceIn(0, maxX)
                lp.y = lp.y.coerceIn(0, maxY)
                try {
                    windowManager.updateViewLayout(root, lp)
                } catch (_: Exception) {
                    // View detached
                }
            }
            start()
        }
    }

    private fun snapPillToNearestHorizontalEdge(root: LinearLayout, lp: WindowManager.LayoutParams) {
        if (!isOverlayAdded) return
        val (screenW, _) = getScreenBounds()
        val boxW = lp.width.takeIf { it > 0 } ?: root.width.takeIf { it > 0 } ?: dpToPx(activeWidthDp.toFloat())
        val marginPx = dpToPx(12f)
        val maxX = (screenW - boxW).coerceAtLeast(0)
        val leftX = marginPx.coerceIn(0, maxX)
        val rightX = (screenW - boxW - marginPx).coerceIn(0, maxX)
        val pillCenterX = lp.x + (boxW / 2f)
        val targetX = if (pillCenterX <= screenW * 0.5f) leftX else rightX

        if (abs(lp.x - targetX) <= dpToPx(4f)) return

        pillSnapAnimator?.cancel()
        val startX = lp.x
        pillSnapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280L
            interpolator = OvershootInterpolator(1.12f)
            addUpdateListener { anim ->
                if (!isOverlayAdded) return@addUpdateListener
                val f = anim.animatedValue as Float
                lp.x = (startX + ((targetX - startX) * f)).roundToInt().coerceIn(0, maxX)
                try {
                    windowManager.updateViewLayout(root, lp)
                } catch (_: Exception) {
                    // Detached
                }
            }
            start()
        }
    }

    private fun setPillAnimatedVisible(show: Boolean) {
        val root = overlayRoot ?: return
        if (isPillVisibleTarget == show) return
        isPillVisibleTarget = show
        pillVisibilityAnimator?.cancel()

        if (show) {
            if (root.visibility != View.VISIBLE) {
                root.alpha = 0f
                root.scaleX = 0.90f
                root.scaleY = 0.90f
                root.visibility = View.VISIBLE
            }
            val startAlpha = root.alpha
            val startScale = root.scaleX
            pillVisibilityAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 250L
                interpolator = OvershootInterpolator(1.08f)
                addUpdateListener { anim ->
                    val f = anim.animatedValue as Float
                    root.alpha = (startAlpha + ((activeOpacity - startAlpha) * f)).coerceIn(0f, 1f)
                    val s = startScale + ((1f - startScale) * f)
                    root.scaleX = s
                    root.scaleY = s
                }
                start()
            }
        } else {
            if (root.visibility != View.VISIBLE) {
                root.visibility = View.GONE
                sparklineView?.clearSamples()
                return
            }
            val startAlpha = root.alpha
            val startScale = root.scaleX
            pillVisibilityAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 180L
                interpolator = AccelerateInterpolator()
                addUpdateListener { anim ->
                    val f = anim.animatedValue as Float
                    root.alpha = (startAlpha * (1f - f)).coerceIn(0f, 1f)
                    val s = startScale + ((0.90f - startScale) * f)
                    root.scaleX = s
                    root.scaleY = s
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (!isPillVisibleTarget) {
                            root.visibility = View.GONE
                            sparklineView?.clearSamples()
                        }
                    }
                })
                start()
            }
        }
    }

    private fun triggerRimGlowPulse(targetGlowColor: Int) {
        val bg = overlayBackground ?: return
        if (!isPillVisibleTarget) return
        rimGlowAnimator?.cancel()
        val baseColor = if (isThermalAlertActive) COLOR_RED else COLOR_BORDER_NORMAL
        rimGlowAnimator = ValueAnimator.ofObject(ArgbEvaluator(), targetGlowColor, baseColor).apply {
            duration = 650L
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { anim ->
                bg.setStroke(dpToPx(1.3f), anim.animatedValue as Int)
            }
            start()
        }
    }

    private fun cancelOverlayAnimators() {
        pillVisibilityAnimator?.cancel()
        pillVisibilityAnimator = null
        pillSizeAnimator?.cancel()
        pillSizeAnimator = null
        pillSnapAnimator?.cancel()
        pillSnapAnimator = null
        rimGlowAnimator?.cancel()
        rimGlowAnimator = null
    }

    private fun evaluateOverlayVisibility() {
        if (needsUsagePolling()) {
            pollSelectedGameLifecycle()
        }

        val showFpsPill = isFpsPillCurrentlyVisible()
        val hiddenByLandscape = shieldOrbHideOnLandscape && isLandscapeOrientation
        val hiddenByApp = currentForegroundPkg != null && currentForegroundPkg in shieldOrbHiddenApps
        val showEdgeHandle =
            (sidebarAlwaysShow || (sidebarAutoGamesOnly && activeSelectedGamePkg != null)) &&
                !hiddenByLandscape &&
                !hiddenByApp

        setPillAnimatedVisible(showFpsPill)

        // Zero-Accessibility fullscreen heuristic: landscape or an active selected game
        hudSidebarController?.setFullscreenMode(isLandscapeOrientation || activeSelectedGamePkg != null)
        hudSidebarController?.setVisible(showEdgeHandle)
        updateCrosshairWindow()

        val needsLiveMetrics = showFpsPill ||
            (showEdgeHandle && hudSidebarController?.isPanelOpen == true) ||
            activeGameSession != null
        if (needsLiveMetrics) {
            startFrameTracking()
            syncShizukuPollingState()
            syncPingPollingState()
        } else {
            stopPingPolling()
            stopShizukuPolling()
            stopFrameTracking()
        }
    }

    private fun updateCrosshairWindow() {
        if (!crosshairEnabled || !Settings.canDrawOverlays(this)) {
            detachCrosshairOverlay()
            return
        }

        val view = crosshairView ?: CrosshairOverlayView(this).also { crosshairView = it }
        view.updateConfig(
            style = crosshairStyle,
            color = crosshairColor,
            sizeDp = crosshairSizeDp,
            opacity = crosshairOpacity,
        )
        val sizePx = view.desiredPixelSize()

        if (!isCrosshairAdded) {
            val params = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.CENTER
                x = crosshairOffsetX
                y = crosshairOffsetY
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            crosshairLayoutParams = params
            try {
                windowManager.addView(view, params)
                isCrosshairAdded = true
            } catch (_: Exception) {
                isCrosshairAdded = false
                crosshairView = null
                crosshairLayoutParams = null
            }
        } else {
            val lp = crosshairLayoutParams ?: return
            lp.width = sizePx
            lp.height = sizePx
            lp.gravity = Gravity.CENTER
            lp.x = crosshairOffsetX
            lp.y = crosshairOffsetY
            try {
                windowManager.updateViewLayout(view, lp)
            } catch (_: Exception) {
                // Ignore if detached
            }
        }
    }

    private fun detachCrosshairOverlay() {
        if (isCrosshairAdded) {
            crosshairView?.let { view ->
                try {
                    windowManager.removeView(view)
                } catch (_: Exception) {
                    // Already detached
                }
            }
            isCrosshairAdded = false
        }
        crosshairView = null
        crosshairLayoutParams = null
    }

    private fun syncPingPollingState() {
        val shouldPoll = showLivePing && isChoreographerActive && isFpsPillCurrentlyVisible()
        if (!shouldPoll) {
            stopPingPolling()
            return
        }
        if (pingPollJob?.isActive == true) return

        pingPollJob = serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                if (!showLivePing || !isChoreographerActive) break
                val rttMs = measureRealTcpPingMs()
                latestPingMs = rttMs
                withContext(Dispatchers.Main.immediate) {
                    if (isChoreographerActive && isOverlayAdded) {
                        updateOverlayMetrics(currentDisplayRefreshHz)
                    }
                }
                delay(PING_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopPingPolling() {
        pingPollJob?.cancel()
        pingPollJob = null
        latestPingMs = PING_UNMEASURED
    }

    private fun measureRealTcpPingMs(): Int {
        measureTcpEndpoint("1.1.1.1", 443)?.let { return it }
        measureTcpEndpoint("8.8.8.8", 53)?.let { return it }
        return PING_OFFLINE
    }

    private fun measureTcpEndpoint(host: String, port: Int): Int? {
        var socket: Socket? = null
        return try {
            socket = Socket()
            val startElapsed = SystemClock.elapsedRealtime()
            socket.connect(InetSocketAddress(host, port), PING_TIMEOUT_MS)
            val elapsed = (SystemClock.elapsedRealtime() - startElapsed).toInt().coerceAtLeast(1)
            elapsed
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
                // Ignore close error
            }
        }
    }

    private fun updateActiveSelectedGame(nextPkg: String?) {
        if (nextPkg == activeSelectedGamePkg) return
        if (activeSelectedGamePkg != null) {
            finishActiveGameSession()
        }
        activeSelectedGamePkg = nextPkg
        activeGamePackage = nextPkg
        latestShizukuSample = null
        latestShizukuSampleElapsedMs = 0L
        shizukuFpsProvider.resetSessionCache()
        if (nextPkg != null) {
            startGameSession(nextPkg)
        }
        syncShizukuPollingState()
    }

    private fun syncShizukuPollingState() {
        val pkg = activeSelectedGamePkg
        val shouldPoll = shizukuProMode && pkg != null && isChoreographerActive
        if (!shouldPoll) {
            stopShizukuPolling()
            return
        }
        if (shizukuPollJob?.isActive == true) return

        shizukuPollJob = serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                val targetPkg = activeSelectedGamePkg
                if (!shizukuProMode || targetPkg == null) break

                val sample = try {
                    if (ShizukuFpsProvider.isAuthorized()) {
                        shizukuFpsProvider.sampleGameGpuFps(
                            packageName = targetPkg,
                            maxRefreshHz = currentDisplayRefreshHz,
                        )
                    } else {
                        null
                    }
                } catch (_: Throwable) {
                    null
                }

                if (sample != null) {
                    latestShizukuSample = sample
                    latestShizukuSampleElapsedMs = SystemClock.elapsedRealtime()
                    withContext(Dispatchers.Main.immediate) {
                        if (isChoreographerActive) {
                            updateOverlayMetrics(currentDisplayRefreshHz)
                        }
                    }
                } else {
                    val stale = latestShizukuSample != null &&
                        (SystemClock.elapsedRealtime() - latestShizukuSampleElapsedMs) > SHIZUKU_STALE_TIMEOUT_MS
                    if (stale) {
                        latestShizukuSample = null
                    }
                }
                delay(SHIZUKU_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopShizukuPolling() {
        shizukuPollJob?.cancel()
        shizukuPollJob = null
        latestShizukuSample = null
        latestShizukuSampleElapsedMs = 0L
        shizukuFpsProvider.resetSessionCache()
    }

    private fun startGameSession(packageName: String) {
        val nowWallMs = System.currentTimeMillis()
        val nowElapsedMs = SystemClock.elapsedRealtime()
        activeGameSession = ActiveGameSession(
            packageName = packageName,
            appLabel = resolveAppLabel(packageName),
            startTimeMs = nowWallMs,
            startElapsedMs = nowElapsedMs,
            peakTempC = getRealBatteryTempC().coerceAtLeast(0f),
        )
    }

    private fun recordSessionSampleIfActive(fps: Int, tempC: Float, hasValidSample: Boolean) {
        val session = activeGameSession ?: return
        if (tempC > session.peakTempC) {
            session.peakTempC = tempC
        }
        if (!hasValidSample || fps <= 0) return

        val nowElapsed = SystemClock.elapsedRealtime()
        if (session.lastSampleElapsedMs != 0L &&
            (nowElapsed - session.lastSampleElapsedMs) < SESSION_SAMPLE_INTERVAL_MS
        ) {
            return
        }

        session.lastSampleElapsedMs = nowElapsed
        session.fpsSamples.add(fps)
        if (session.fpsSamples.size > MAX_RAW_SESSION_SAMPLES) {
            val compacted = downsampleSessionSamples(session.fpsSamples, MAX_RAW_SESSION_SAMPLES / 2)
            session.fpsSamples.clear()
            session.fpsSamples.addAll(compacted)
        }
        session.sumFps += fps.toLong()
        session.sampleCount += 1
        if (fps < session.minFps) session.minFps = fps
        if (fps > session.maxFps) session.maxFps = fps
    }

    private fun finishActiveGameSession() {
        val session = activeGameSession ?: return
        activeGameSession = null

        val durationSec = ((SystemClock.elapsedRealtime() - session.startElapsedMs) / 1_000L).toInt()
        if (durationSec < MIN_SESSION_DURATION_SEC) return

        val avgFps: Int
        val minFps: Int
        val maxFps: Int
        val samples: List<Int>
        if (session.sampleCount > 0) {
            avgFps = (session.sumFps.toDouble() / session.sampleCount.toDouble()).roundToInt().coerceAtLeast(0)
            minFps = if (session.minFps == Int.MAX_VALUE) avgFps else session.minFps
            maxFps = session.maxFps.coerceAtLeast(avgFps)
            samples = downsampleSessionSamples(
                session.fpsSamples,
                HyperShieldSettingsState.MAX_SESSION_GRAPH_POINTS,
            )
        } else {
            val fallback = latestFps.coerceAtLeast(0)
            avgFps = fallback
            minFps = fallback
            maxFps = fallback
            samples = if (fallback > 0) listOf(fallback) else emptyList()
        }

        val rawPeak = if (session.peakTempC > 0f) session.peakTempC else getRealBatteryTempC()
        val peakTempC = ((rawPeak * 10f).roundToInt() / 10f).coerceAtLeast(0f)

        val record = GameSessionRecord(
            id = "${session.startTimeMs}_${session.packageName}",
            packageName = session.packageName,
            appLabel = session.appLabel,
            startTimeMs = session.startTimeMs,
            durationSec = durationSec,
            avgFps = avgFps,
            minFps = minFps,
            maxFps = maxFps,
            peakTempC = peakTempC,
            fpsSamples = samples,
        )

        sessionSaveScope.launch {
            try {
                preferences.saveGameSession(record)
            } catch (_: Exception) {
                // Ignore transient DataStore write errors
            }
        }
        postGameSessionSummaryNotification(record)
    }

    private fun downsampleSessionSamples(samples: List<Int>, maxPoints: Int): List<Int> {
        if (samples.size <= maxPoints) return samples.toList()
        val result = ArrayList<Int>(maxPoints)
        val step = samples.size.toDouble() / maxPoints.toDouble()
        for (i in 0 until maxPoints) {
            val start = (i * step).toInt().coerceIn(0, samples.lastIndex)
            val end = ((i + 1) * step).toInt().coerceIn(start + 1, samples.size)
            var sum = 0L
            for (j in start until end) {
                sum += samples[j]
            }
            result.add((sum.toDouble() / (end - start).toDouble()).roundToInt())
        }
        return result
    }

    private fun resolveAppLabel(packageName: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo)
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?: packageName.substringAfterLast('.')
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
    }

    private fun formatSessionDuration(durationSec: Int): String {
        val safeSec = durationSec.coerceAtLeast(0)
        val hours = safeSec / 3600
        val minutes = (safeSec % 3600) / 60
        val seconds = safeSec % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }

    private fun hasPostNotificationsPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            } catch (_: Exception) {
                false
            }
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.areNotificationsEnabled() ?: true
        }
    }

    private fun postGameSessionSummaryNotification(record: GameSessionRecord) {
        if (!hasPostNotificationsPermission()) return
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPending = PendingIntent.getActivity(
                this,
                109,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val durationText = formatSessionDuration(record.durationSec)
            val summaryLine =
                "Game Session Summary: ${record.appLabel} • $durationText • Avg ${record.avgFps} FPS • Peak ${"%.1f".format(record.peakTempC)}°C"

            val notification = NotificationCompat.Builder(this, SESSION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_shield)
                .setContentTitle("Game Session Summary: ${record.appLabel}")
                .setContentText("$durationText • Avg ${record.avgFps} FPS • Peak ${"%.1f".format(record.peakTempC)}°C")
                .setStyle(NotificationCompat.BigTextStyle().bigText(summaryLine))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setOngoing(false)
                .setContentIntent(openPending)
                .build()

            nm.notify(SESSION_SUMMARY_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notification permission revoked at runtime
        } catch (_: Exception) {
            // Safe fallback
        }
    }

    private fun pollSelectedGameLifecycle() {
        if (!HardwareTelemetry.hasUsageStatsPermission(this)) {
            updateActiveSelectedGame(null)
            return
        }
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val now = System.currentTimeMillis()
        val queryStart = if (lastProcessedUsageEventTs > 0L) {
            (lastProcessedUsageEventTs - 500L).coerceAtLeast(now - 10_000L)
        } else {
            now - 6_000L
        }
        val events = try {
            usm.queryEvents(queryStart, now)
        } catch (_: Exception) {
            return
        }

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.timeStamp <= lastProcessedUsageEventTs) continue
            lastProcessedUsageEventTs = event.timeStamp

            val pkg = event.packageName ?: continue
            val isResumed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            val isStopped = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_STOPPED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
            }

            if (isResumed) {
                currentForegroundPkg = pkg
                if (pkg in autoGamePackages) {
                    updateActiveSelectedGame(pkg)
                }
            } else if (isStopped) {
                if (pkg == currentForegroundPkg) {
                    currentForegroundPkg = null
                }
                if (pkg == activeSelectedGamePkg) {
                    updateActiveSelectedGame(null)
                }
            }
        }
    }

    private fun startFrameTracking() {
        if (isChoreographerActive) return
        isChoreographerActive = true
        windowFrameDeltas.clear()
        oneSecondFrameDeltas.clear()
        rollingFrameDeltasNs.clear()
        lastFrameTimeNs = 0L
        lastUiUpdateNs = 0L
        lastSlowTelemetryElapsedMs = 0L
        latestFps = 0
        latestFrameMs = 0f
        latestOnePercentLowFps = 0
        latestFrameStabilityPct = 0
        latestPeakSpikeMs = 0f
        latestJankCount = 0
        registerDisplayRefreshListener()
        sampleOfflineThermalAndPowerIfDue(force = true)
        choreographer.postFrameCallback(frameCallback)
    }

    private fun stopFrameTracking() {
        unregisterDisplayRefreshListener()
        if (!isChoreographerActive) return
        isChoreographerActive = false
        choreographer.removeFrameCallback(frameCallback)
        windowFrameDeltas.clear()
        oneSecondFrameDeltas.clear()
        rollingFrameDeltasNs.clear()
        lastFrameTimeNs = 0L
        lastSlowTelemetryElapsedMs = 0L
    }

    private fun registerDisplayRefreshListener() {
        refreshActiveDisplayHz()
        if (isDisplayListenerRegistered) return
        try {
            val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
            dm.registerDisplayListener(displayListener, mainHandler)
            isDisplayListenerRegistered = true
        } catch (_: Exception) {
            isDisplayListenerRegistered = false
        }
    }

    private fun unregisterDisplayRefreshListener() {
        if (!isDisplayListenerRegistered) return
        try {
            val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            dm?.unregisterDisplayListener(displayListener)
        } catch (_: Exception) {
            // Already unregistered
        } finally {
            isDisplayListenerRegistered = false
        }
    }

    private fun refreshActiveDisplayHz(): Int {
        val hz = getRealRefreshRateHz()
        currentDisplayRefreshHz = hz
        return hz
    }

    private fun isShizukuSampleFresh(): Boolean {
        if (!shizukuProMode || activeSelectedGamePkg == null) return false
        val sample = latestShizukuSample ?: return false
        val ageMs = SystemClock.elapsedRealtime() - latestShizukuSampleElapsedMs
        return sample.fps >= 0 && ageMs <= SHIZUKU_STALE_TIMEOUT_MS
    }

    private fun resolveRefreshRelativeFpsColor(fps: Int, refreshHz: Int): Int {
        val safeRefresh = refreshHz.coerceAtLeast(30).toFloat()
        val ratio = fps.toFloat() / safeRefresh
        return when {
            fps < 30 || ratio < 0.50f -> COLOR_RED
            ratio < 0.85f -> COLOR_AMBER
            else -> COLOR_EMERALD
        }
    }

    private fun updateOverlayMetrics(refreshHz: Int = currentDisplayRefreshHz.coerceAtLeast(30)) {
        val activeHz = refreshHz.coerceAtLeast(30)
        val shizukuSample = if (isShizukuSampleFresh()) latestShizukuSample else null
        val usingShizukuGpu = shizukuSample != null

        val clampedFps = (shizukuSample?.fps ?: latestFps).coerceIn(0, activeHz)
        val displayFrameMs = shizukuSample?.frameTimeMs ?: latestFrameMs
        val displayOnePercentLow = (shizukuSample?.onePercentLowFps ?: latestOnePercentLowFps)
            .coerceIn(0, clampedFps.coerceAtLeast(0))
        val displayJankCount = shizukuSample?.jankCount ?: latestJankCount
        val hasValidSample = usingShizukuGpu || (isChoreographerActive && rollingFrameDeltasNs.isNotEmpty())

        // Sample real offline PowerManager thermal status/headroom + BatteryManager power draw (W) every 2 seconds
        sampleOfflineThermalAndPowerIfDue(force = false)
        val tempC = latestBatteryTempC

        recordSessionSampleIfActive(clampedFps, tempC, hasValidSample)

        val sharpDrop = hasValidSample &&
            prevDisplayedFps >= 45 &&
            clampedFps > 0 &&
            clampedFps < 40 &&
            clampedFps < (prevDisplayedFps * 0.65f)
        if (hasValidSample && clampedFps > 0) {
            prevDisplayedFps = clampedFps
        }

        val thermalTriggered = thermalAlertEnabled && tempC >= thermalAlertThresholdC.toFloat()
        if (thermalTriggered != isThermalAlertActive) {
            isThermalAlertActive = thermalTriggered
            if (thermalTriggered) {
                triggerRimGlowPulse(COLOR_CORAL_RED)
            } else {
                overlayBackground?.setStroke(dpToPx(1.2f), COLOR_BORDER_NORMAL)
            }
        } else if (sharpDrop) {
            triggerRimGlowPulse(COLOR_AMBER)
        }
        if (thermalTriggered) {
            val nowElapsed = SystemClock.elapsedRealtime()
            if (lastThermalVibrationElapsedMs == 0L ||
                (nowElapsed - lastThermalVibrationElapsedMs) >= THERMAL_VIBRATION_COOLDOWN_MS
            ) {
                lastThermalVibrationElapsedMs = nowElapsed
                triggerThermalVibration()
            }
        }

        if (showLiveNetSpeed || hudSidebarController?.isPanelOpen == true) {
            latestNetSpeedText = sampleLiveNetSpeed()
        }

        val fpsNum = fpsNumberView
        val fpsUnit = fpsUnitView
        val frameMs = frameTimeView
        val thermalBadge = thermalBadgeView
        val tempTv = tempView
        val footerL = footerLeftView
        val footerR = footerRightView

        if (fpsNum != null && fpsUnit != null && frameMs != null && tempTv != null && footerL != null && footerR != null) {
            val fpsColor = resolveRefreshRelativeFpsColor(clampedFps, activeHz)
            val sourceTag = if (usingShizukuGpu) "GPU" else "Display"

            fpsNum.text = clampedFps.toString()
            fpsNum.setTextColor(fpsColor)

            fpsUnit.text = if (activePreset == FpsOverlayPreset.MINI) {
                if (usingShizukuGpu) " GPU" else " FPS"
            } else {
                " FPS"
            }
            fpsUnit.setTextColor(if (usingShizukuGpu) COLOR_FRAME_CYAN else COLOR_TEXT_MUTED)

            frameMs.text = if (activePreset == FpsOverlayPreset.MINI) {
                String.format(Locale.US, "%.1fms", displayFrameMs)
            } else {
                String.format(Locale.US, "%.1f ms", displayFrameMs)
            }

            thermalBadge?.let { badge ->
                val level = latestThermalLevel
                if (level != null) {
                    badge.visibility = View.VISIBLE
                    badge.text = level.label
                    badge.setTextColor(level.textColor)
                    badge.background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dpToPx(6f).toFloat()
                        setColor(level.bgColor)
                        setStroke(dpToPx(0.8f), level.textColor)
                    }
                } else {
                    badge.visibility = View.GONE
                }
            }

            val tempColor = if (thermalTriggered) COLOR_CORAL_RED else COLOR_TEMP_GOLD
            if (activePreset == FpsOverlayPreset.MINI || latestPowerWatts.isNaN() || latestPowerWatts <= 0f) {
                tempTv.text = String.format(Locale.US, "%.1f°C", tempC)
                tempTv.setTextColor(tempColor)
            } else {
                tempTv.text = buildTempAndPowerSpannable(tempC, tempColor, latestPowerWatts)
            }

            if (activePreset == FpsOverlayPreset.LARGE) {
                val onePctColor = resolveRefreshRelativeFpsColor(displayOnePercentLow, activeHz)
                largeOnePercentView?.apply {
                    text = "1% Low $displayOnePercentLow"
                    setTextColor(onePctColor)
                }
                val stabColor = when {
                    latestFrameStabilityPct >= 90 -> COLOR_EMERALD
                    latestFrameStabilityPct >= 75 -> COLOR_AMBER
                    else -> COLOR_CORAL_RED
                }
                largeStabilityView?.apply {
                    text = "Stab $latestFrameStabilityPct%"
                    setTextColor(stabColor)
                }
                val budgetMs = 1000f / activeHz.toFloat()
                val peakColor = when {
                    latestPeakSpikeMs <= 0f -> COLOR_TEXT_MUTED
                    latestPeakSpikeMs <= budgetMs * 1.25f -> COLOR_FRAME_CYAN
                    latestPeakSpikeMs <= budgetMs * 2.0f -> COLOR_AMBER
                    else -> COLOR_CORAL_RED
                }
                largePeakSpikeView?.apply {
                    text = if (latestPeakSpikeMs > 0f) {
                        String.format(Locale.US, "Peak %.1fms", latestPeakSpikeMs)
                    } else {
                        "Peak --ms"
                    }
                    setTextColor(peakColor)
                }
                footerL.text = "$sourceTag • ${activeHz}Hz"
            } else {
                footerL.text = "$sourceTag • ${activeHz}Hz • 1% $displayOnePercentLow"
            }

            if (showLiveNetSpeed && showLivePing) {
                footerR.visibility = View.VISIBLE
                footerR.text = buildNetAndPingSpannable(latestNetSpeedText, latestPingMs)
            } else if (showLivePing) {
                footerR.visibility = View.VISIBLE
                footerR.text = buildPingOnlySpannable(latestPingMs)
            } else if (showLiveNetSpeed) {
                footerR.visibility = View.VISIBLE
                footerR.setTextColor(COLOR_TEXT_MUTED)
                footerR.text = latestNetSpeedText
            } else if (activePreset == FpsOverlayPreset.LARGE) {
                footerR.visibility = View.VISIBLE
                footerR.setTextColor(COLOR_TEXT_MUTED)
                footerR.text = if (displayJankCount > 0) {
                    "Jank $displayJankCount"
                } else {
                    String.format(Locale.US, "RAM %.1fGB", getRealFreeRamGb())
                }
            } else {
                footerR.visibility = View.GONE
            }

            if (hasValidSample && overlayRoot?.visibility == View.VISIBLE) {
                sparklineView?.pushSample(clampedFps, activeHz)
            }
        }

        hudSidebarController?.updateLiveMetrics(
            HudLiveTelemetry(
                fps = clampedFps,
                refreshHz = activeHz,
                tempC = tempC,
                powerWatts = latestPowerWatts,
                thermalLevel = latestThermalLevel,
                thermalHeadroom = latestThermalHeadroom,
                onePercentLowFps = displayOnePercentLow,
                frameStabilityPct = latestFrameStabilityPct,
                peakSpikeMs = latestPeakSpikeMs,
                netSpeedText = latestNetSpeedText,
            ),
        )
    }

    private fun buildTempAndPowerSpannable(
        tempC: Float,
        tempColor: Int,
        powerWatts: Float,
    ): CharSequence {
        val builder = SpannableStringBuilder()
        builder.append(String.format(Locale.US, "%.1f°C", tempC))
        builder.setSpan(
            ForegroundColorSpan(tempColor),
            0,
            builder.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        val sepStart = builder.length
        builder.append(" • ")
        builder.setSpan(
            ForegroundColorSpan(COLOR_TEXT_MUTED),
            sepStart,
            builder.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        val pwrStart = builder.length
        builder.append(String.format(Locale.US, "%.1fW", powerWatts))
        val pwrColor = when {
            powerWatts >= 7.0f -> COLOR_CORAL_RED
            powerWatts >= 4.5f -> COLOR_AMBER
            else -> COLOR_FRAME_CYAN
        }
        builder.setSpan(
            ForegroundColorSpan(pwrColor),
            pwrStart,
            builder.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        return builder
    }

    /**
     * Reads real offline Android hardware telemetry every 2 seconds while HUD is active:
     * 1. PowerManager.currentThermalStatus (API 29+) & PowerManager.getThermalHeadroom(10) (API 30+)
     * 2. BatteryManager.BATTERY_PROPERTY_CURRENT_NOW + voltage (mV) -> real live Power Draw (W)
     * 3. Battery temperature (°C) & optional Smart Charging evaluation
     */
    private fun sampleOfflineThermalAndPowerIfDue(force: Boolean) {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!force &&
            lastSlowTelemetryElapsedMs != 0L &&
            (nowElapsed - lastSlowTelemetryElapsedMs) < SLOW_TELEMETRY_POLL_INTERVAL_MS
        ) {
            return
        }
        lastSlowTelemetryElapsedMs = nowElapsed

        // 1. Real Thermal Throttling Status & Thermal Headroom (PowerManager API 29+/30+)
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (powerManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            latestThermalLevel = try {
                when (powerManager.currentThermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE -> HudThermalLevel.COOL
                    PowerManager.THERMAL_STATUS_LIGHT -> HudThermalLevel.WARM
                    PowerManager.THERMAL_STATUS_MODERATE -> HudThermalLevel.THROTTLE
                    else -> HudThermalLevel.HOT // THERMAL_STATUS_SEVERE or higher
                }
            } catch (_: Throwable) {
                null
            }
        } else {
            latestThermalLevel = null
        }

        if (powerManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            latestThermalHeadroom = try {
                val headroom = powerManager.getThermalHeadroom(10)
                if (headroom.isNaN() || headroom.isInfinite() || headroom < 0f) Float.NaN else headroom
            } catch (_: Throwable) {
                Float.NaN
            }
        } else {
            latestThermalHeadroom = Float.NaN
        }

        // 2. Real Live Battery Temp (°C) + Offline Power Draw (W) with OEM uA/mA scaling
        val shouldEvaluateCharging = smartChargeAlarmEnabled ||
            (liveChargingCapsuleEnabled && LiveCapsuleSupport.isSupported(this))
        if (shouldEvaluateCharging) {
            val battery = HardwareTelemetry.getBatteryTelemetry(this)
            SmartChargingMonitor.evaluate(
                context = this,
                battery = battery,
                enabled = smartChargeAlarmEnabled,
                targetPercent = smartChargeTargetPercent,
                liveChargingCapsuleEnabled = liveChargingCapsuleEnabled,
                capsuleCompactMode = capsuleCompactMode,
                chargingGlowMode = chargingGlowMode,
                capsuleWidthDp = chargingCapsuleWidthDp,
                capsuleHeightDp = chargingCapsuleHeightDp,
                capsuleTopOffsetDp = chargingCapsuleTopOffsetDp,
            )
            latestBatteryTempC = battery.temperatureC
            latestPowerWatts = if (battery.livePowerWatts in 0.05f..200f) battery.livePowerWatts else Float.NaN
        } else {
            val batteryIntent = try {
                registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            } catch (_: Exception) {
                null
            }
            val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
            latestBatteryTempC = rawTemp / 10f

            val rawVoltage = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
            val voltageMv = when {
                rawVoltage <= 0 -> 0
                rawVoltage in 1..20 -> rawVoltage * 1_000
                rawVoltage > 100_000 -> rawVoltage / 1_000
                else -> rawVoltage
            }

            val batteryManager = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val rawCurrentNow = try {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Int.MIN_VALUE
            } catch (_: Throwable) {
                Int.MIN_VALUE
            }
            val rawCurrent = if (rawCurrentNow == Int.MIN_VALUE || rawCurrentNow == 0) {
                try {
                    batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE) ?: Int.MIN_VALUE
                } catch (_: Throwable) {
                    Int.MIN_VALUE
                }
            } else {
                rawCurrentNow
            }

            latestPowerWatts = if (voltageMv > 0 && rawCurrent != Int.MIN_VALUE && rawCurrent != 0) {
                val absCurrent = abs(rawCurrent.toLong())
                // Standard Android reports microamps (µA); some OEMs report milliamps (mA)
                val currentMa = if (absCurrent > 20_000L) absCurrent / 1_000.0 else absCurrent.toDouble()
                val watts = (voltageMv.toDouble() * currentMa) / 1_000_000.0
                if (watts in 0.05..200.0) watts.toFloat() else Float.NaN
            } else {
                Float.NaN
            }
        }
    }

    private fun resolvePingTextAndColor(pingMs: Int): Pair<String, Int> = when {
        pingMs == PING_OFFLINE -> "Offline" to COLOR_RED
        pingMs < 0 -> "-- ms" to COLOR_TEXT_MUTED
        pingMs < 60 -> "$pingMs ms" to COLOR_EMERALD
        pingMs <= 120 -> "$pingMs ms" to COLOR_AMBER
        else -> "$pingMs ms" to COLOR_RED
    }

    private fun buildPingOnlySpannable(pingMs: Int): CharSequence {
        val (pingText, pingColor) = resolvePingTextAndColor(pingMs)
        return SpannableStringBuilder(pingText).apply {
            setSpan(ForegroundColorSpan(pingColor), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun buildNetAndPingSpannable(netText: String, pingMs: Int): CharSequence {
        val (pingText, pingColor) = resolvePingTextAndColor(pingMs)
        val builder = SpannableStringBuilder()
        val netStart = 0
        builder.append(netText)
        builder.append(" • ")
        builder.setSpan(
            ForegroundColorSpan(COLOR_TEXT_MUTED),
            netStart,
            builder.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        val pingStart = builder.length
        builder.append(pingText)
        builder.setSpan(
            ForegroundColorSpan(pingColor),
            pingStart,
            builder.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        return builder
    }

    private fun resetTrafficCounters() {
        lastTrafficRxBytes = TrafficStats.UNSUPPORTED.toLong()
        lastTrafficTxBytes = TrafficStats.UNSUPPORTED.toLong()
        lastTrafficSampleElapsedMs = 0L
        smoothedNetBytesPerSec = 0.0
        lastNetArrow = "↓"
        consecutiveZeroTrafficTicks = 0
        latestNetSpeedText = "↓ 0 B/s"
    }

    private fun sampleLiveNetSpeed(): String {
        val now = SystemClock.elapsedRealtime()
        val prevElapsed = lastTrafficSampleElapsedMs

        // Decouple TrafficStats reads from fast 0.5s FPS ticks so kernel ~1s counter flushes never flicker to 0 B/s
        if (prevElapsed != 0L && (now - prevElapsed) < MIN_TRAFFIC_SAMPLE_INTERVAL_MS) {
            return latestNetSpeedText
        }

        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        if (rx == TrafficStats.UNSUPPORTED.toLong() || tx == TrafficStats.UNSUPPORTED.toLong()) {
            resetTrafficCounters()
            return latestNetSpeedText
        }

        val prevRx = lastTrafficRxBytes
        val prevTx = lastTrafficTxBytes

        lastTrafficRxBytes = rx
        lastTrafficTxBytes = tx
        lastTrafficSampleElapsedMs = now

        if (prevElapsed == 0L ||
            prevRx == TrafficStats.UNSUPPORTED.toLong() ||
            prevTx == TrafficStats.UNSUPPORTED.toLong()
        ) {
            return latestNetSpeedText
        }

        val elapsedMs = now - prevElapsed
        if (elapsedMs < MIN_TRAFFIC_SAMPLE_INTERVAL_MS) {
            return latestNetSpeedText
        }

        val deltaRx = (rx - prevRx).coerceAtLeast(0L)
        val deltaTx = (tx - prevTx).coerceAtLeast(0L)
        val rxPerSec = (deltaRx * 1_000L) / elapsedMs
        val txPerSec = (deltaTx * 1_000L) / elapsedMs

        val rawBytesPerSec: Long
        val arrow: String
        when {
            rxPerSec > 0L -> {
                rawBytesPerSec = rxPerSec
                arrow = "↓"
            }
            txPerSec > 0L -> {
                rawBytesPerSec = txPerSec
                arrow = "↑"
            }
            else -> {
                consecutiveZeroTrafficTicks += 1
                if (consecutiveZeroTrafficTicks >= 2 || smoothedNetBytesPerSec <= 0.0) {
                    smoothedNetBytesPerSec = 0.0
                    lastNetArrow = "↓"
                    return "↓ 0 B/s"
                }
                // Single 1s zero tick right after active traffic: decay smoothly for 1 tick before zeroing
                smoothedNetBytesPerSec *= 0.85
                return formatCompactSpeed(smoothedNetBytesPerSec.toLong().coerceAtLeast(0L), lastNetArrow)
            }
        }

        consecutiveZeroTrafficTicks = 0
        lastNetArrow = arrow
        smoothedNetBytesPerSec = if (smoothedNetBytesPerSec <= 0.0) {
            rawBytesPerSec.toDouble()
        } else {
            (0.7 * rawBytesPerSec.toDouble()) + (0.3 * smoothedNetBytesPerSec)
        }
        return formatCompactSpeed(smoothedNetBytesPerSec.toLong().coerceAtLeast(0L), arrow)
    }

    private fun formatCompactSpeed(bytesPerSec: Long, arrow: String): String = when {
        bytesPerSec >= 1_048_576L -> String.format(Locale.US, "%s %.1f MB/s", arrow, bytesPerSec / 1_048_576.0)
        bytesPerSec >= 1_024L -> "$arrow ${bytesPerSec / 1_024L} KB/s"
        else -> "$arrow $bytesPerSec B/s"
    }

    private fun triggerThermalVibration() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(
                VibrationEffect.createOneShot(120L, VibrationEffect.DEFAULT_AMPLITUDE),
            )
        } catch (_: Exception) {
            // Vibrator unavailable or restricted
        }
    }

    private fun getRealRefreshRateHz(): Int {
        return try {
            val display = (getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)
                ?.getDisplay(Display.DEFAULT_DISPLAY)
            val modeHz = display?.mode?.refreshRate
            val rawHz = if (modeHz != null && modeHz >= 24f) modeHz else display?.refreshRate
            rawHz?.roundToInt()?.coerceAtLeast(30) ?: 60
        } catch (_: Exception) {
            60
        }
    }

    private fun getRealBatteryTempC(): Float {
        val intent = try {
            registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }
        val rawTemp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return rawTemp / 10f
    }

    private fun getRealFreeRamGb(): Float {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0f
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return (info.availMem / 1_073_741_824.0).toFloat()
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).roundToInt()

    private fun spToPx(sp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics).roundToInt()

    companion object {
        private const val CHANNEL_ID = "hypershield_fps_hud_channel"
        private const val NOTIFICATION_ID = 1042
        private const val RESUME_NOTIFICATION_ID = 109
        private const val SESSION_CHANNEL_ID = "hypershield_game_session_channel"
        private const val SESSION_SUMMARY_NOTIFICATION_ID = 2050
        private const val SESSION_SAMPLE_INTERVAL_MS = 2_000L
        private const val MIN_SESSION_DURATION_SEC = 15
        private const val MAX_RAW_SESSION_SAMPLES = 1_200
        private const val USAGE_POLL_INTERVAL_MS = 1_000L
        private const val ONE_SECOND_NS = 1_000_000_000L
        private const val MAX_VALID_FRAME_DELTA_NS = 2_000_000_000L
        private const val ROLLING_FRAME_BUFFER_SIZE = 100
        private const val RESPONSIVE_HUD_UPDATE_MS = 400L
        private const val MIN_TRAFFIC_SAMPLE_INTERVAL_MS = 1_000L
        private const val SLOW_TELEMETRY_POLL_INTERVAL_MS = 2_000L
        private const val SHIZUKU_POLL_INTERVAL_MS = 1_000L
        private const val SHIZUKU_STALE_TIMEOUT_MS = 3_000L
        private const val PING_POLL_INTERVAL_MS = 2_500L
        private const val PING_TIMEOUT_MS = 1_500
        private const val PING_UNMEASURED = -2
        private const val PING_OFFLINE = -1
        private const val THERMAL_VIBRATION_COOLDOWN_MS = 60_000L

        const val ACTION_UPDATE = "com.rahuldebnath.hypershield.fps.ACTION_UPDATE"
        const val ACTION_STOP = "com.rahuldebnath.hypershield.fps.ACTION_STOP"

        const val EXTRA_ALWAYS_SHOW = "extra_always_show"
        const val EXTRA_AUTO_GAMES_ONLY = "extra_auto_games_only"
        const val EXTRA_SIDEBAR_ALWAYS_SHOW = "extra_sidebar_always_show"
        const val EXTRA_SIDEBAR_AUTO_GAMES_ONLY = "extra_sidebar_auto_games_only"
        const val EXTRA_PRESET = "extra_preset"
        const val EXTRA_WIDTH_DP = "extra_width_dp"
        const val EXTRA_HEIGHT_DP = "extra_height_dp"
        const val EXTRA_SCALE = "extra_scale"
        const val EXTRA_OPACITY = "extra_opacity"
        const val EXTRA_SHIELD_ORB_MODE = "extra_shield_orb_mode"
        const val EXTRA_SHIELD_ORB_GESTURE = "extra_shield_orb_gesture"
        const val EXTRA_SHIELD_ORB_SIZE_DP = "extra_shield_orb_size_dp"
        const val EXTRA_SHIELD_ORB_IDLE_OPACITY = "extra_shield_orb_idle_opacity"
        const val EXTRA_SHIELD_ORB_AUTO_TUCK = "extra_shield_orb_auto_tuck"
        const val EXTRA_SHIELD_ORB_MOVE_ASIDE_FULLSCREEN = "extra_shield_orb_move_aside_fullscreen"
        const val EXTRA_SHIELD_ORB_HIDE_ON_LANDSCAPE = "extra_shield_orb_hide_on_landscape"
        const val EXTRA_SHIELD_ORB_HIDDEN_APPS = "extra_shield_orb_hidden_apps"
        const val EXTRA_CLOSE_ORB_ON_OUTSIDE_TAP = "extra_close_orb_on_outside_tap"
        const val EXTRA_SHIELD_ORB_ACCENT = "extra_shield_orb_accent"
        const val EXTRA_SHIELD_ORB_SLOTS_JSON = "extra_shield_orb_slots_json"
        const val EXTRA_LOCK_HUD_POSITION = "extra_lock_hud_position"
        const val EXTRA_TELEMETRY_REFRESH_MS = "extra_telemetry_refresh_ms"
        const val EXTRA_THERMAL_ALERT_ENABLED = "extra_thermal_alert_enabled"
        const val EXTRA_THERMAL_THRESHOLD_C = "extra_thermal_threshold_c"
        const val EXTRA_SHOW_LIVE_NET_SPEED = "extra_show_live_net_speed"
        const val EXTRA_SHOW_LIVE_PING = "extra_show_live_ping"
        const val EXTRA_CROSSHAIR_ENABLED = "extra_crosshair_enabled"
        const val EXTRA_CROSSHAIR_STYLE = "extra_crosshair_style"
        const val EXTRA_CROSSHAIR_COLOR = "extra_crosshair_color"
        const val EXTRA_CROSSHAIR_SIZE_DP = "extra_crosshair_size_dp"
        const val EXTRA_CROSSHAIR_OPACITY = "extra_crosshair_opacity"
        const val EXTRA_CROSSHAIR_OFFSET_X = "extra_crosshair_offset_x"
        const val EXTRA_CROSSHAIR_OFFSET_Y = "extra_crosshair_offset_y"
        const val EXTRA_SHIZUKU_PRO_MODE = "extra_shizuku_pro_mode"
        const val EXTRA_SMART_CHARGE_ENABLED = "extra_smart_charge_enabled"
        const val EXTRA_SMART_CHARGE_TARGET = "extra_smart_charge_target"
        const val EXTRA_LIVE_CAPSULE_ENABLED = "extra_live_capsule_enabled"
        const val EXTRA_CAPSULE_COMPACT_MODE = "extra_capsule_compact_mode"
        const val EXTRA_CHARGING_GLOW_MODE = "extra_charging_glow_mode"
        const val EXTRA_CHARGING_CAPSULE_WIDTH_DP = "extra_charging_capsule_width_dp"
        const val EXTRA_CHARGING_CAPSULE_HEIGHT_DP = "extra_charging_capsule_height_dp"
        const val EXTRA_CHARGING_CAPSULE_TOP_OFFSET_DP = "extra_charging_capsule_top_offset_dp"
        const val EXTRA_AUTO_GAME_PACKAGES = "extra_auto_game_packages"
        const val EXTRA_CUSTOM_PRIVATE_DNS = "extra_custom_private_dns"
        const val EXTRA_CALL_BLOCK_TARGET = "extra_call_block_target"

        private val COLOR_OVERLAY_BG_TOP = Color.parseColor("#C918181B")
        private val COLOR_OVERLAY_BG_BOTTOM = Color.parseColor("#D609090B")
        private val COLOR_EMERALD = Color.parseColor("#34D399")
        private val COLOR_AMBER = Color.parseColor("#FBBF24")
        private val COLOR_TEMP_GOLD = Color.parseColor("#FBBF24")
        private val COLOR_FRAME_CYAN = Color.parseColor("#F5F5F7")
        private val COLOR_TEXT_MUTED = Color.parseColor("#A1A1AA")
        private val COLOR_RED = Color.parseColor("#F87171")
        private val COLOR_CORAL_RED = Color.parseColor("#F87171")
        private val COLOR_BORDER_NORMAL = Color.parseColor("#3DFFFFFF")

        val isServiceRunning = AtomicBoolean(false)

        @Volatile
        var activeGamePackage: String? = null

        private val _isServiceRunningFlow = MutableStateFlow(false)
        val isServiceRunningFlow: StateFlow<Boolean> = _isServiceRunningFlow.asStateFlow()

        private val _lastOverlayError = MutableStateFlow<String?>(null)
        val lastOverlayError: StateFlow<String?> = _lastOverlayError.asStateFlow()

        private val companionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val isEnsureSyncInFlight = AtomicBoolean(false)

        private fun setServiceRunning(running: Boolean) {
            isServiceRunning.set(running)
            _isServiceRunningFlow.value = running
        }

        fun clearOverlayError() {
            _lastOverlayError.value = null
        }

        fun ensureSyncedWithPreferences(context: Context) {
            val appContext = context.applicationContext
            if (!Settings.canDrawOverlays(appContext)) return
            if (isServiceRunning.get()) return
            if (!isEnsureSyncInFlight.compareAndSet(false, true)) return

            companionScope.launch {
                try {
                    val state = HyperShieldPreferences(appContext).readSnapshot()
                    if (state.hasAnyOverlayEnabled &&
                        Settings.canDrawOverlays(appContext) &&
                        !isServiceRunning.get()
                    ) {
                        withContext(Dispatchers.Main) {
                            syncWithSettings(appContext, state)
                        }
                    }
                } catch (_: Exception) {
                    // Safely ignore transient DataStore read errors
                } finally {
                    isEnsureSyncInFlight.set(false)
                }
            }
        }

        fun startFromBootOrBackground(context: Context, state: HyperShieldSettingsState) {
            val appContext = context.applicationContext
            if (!state.hasAnyOverlayEnabled || !Settings.canDrawOverlays(appContext)) return
            val intent = buildUpdateIntent(appContext, state)
            try {
                ContextCompat.startForegroundService(appContext, intent)
                cancelTapToResumeNotification(appContext)
            } catch (e: Exception) {
                val fgsBlocked = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) ||
                    e is IllegalStateException ||
                    e is SecurityException
                if (fgsBlocked) {
                    setServiceRunning(false)
                    postTapToResumeNotification(appContext)
                }
            }
        }

        fun postTapToResumeNotification(context: Context) {
            val appContext = context.applicationContext
            try {
                val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        appContext.getString(R.string.fps_service_channel_name),
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        description = appContext.getString(R.string.fps_service_channel_desc)
                        setShowBadge(false)
                        setSound(null, null)
                        enableVibration(false)
                    }
                    nm.createNotificationChannel(channel)
                }

                val openIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                val openPending = PendingIntent.getActivity(
                    appContext,
                    109,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val notif = NotificationCompat.Builder(appContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_shield)
                    .setContentTitle(appContext.getString(R.string.hud_resume_notification_title))
                    .setContentText(appContext.getString(R.string.hud_resume_notification_text))
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setSilent(true)
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(true)
                    .setContentIntent(openPending)
                    .build()

                nm.notify(RESUME_NOTIFICATION_ID, notif)
            } catch (_: SecurityException) {
                // POST_NOTIFICATIONS not granted
            } catch (_: Exception) {
                // Ignore notification post error
            }
        }

        fun cancelTapToResumeNotification(context: Context) {
            try {
                val nm = context.applicationContext
                    .getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(RESUME_NOTIFICATION_ID)
            } catch (_: Exception) {
                // Ignore cancellation error
            }
        }

        private fun buildUpdateIntent(context: Context, state: HyperShieldSettingsState): Intent =
            Intent(context, FloatingFpsService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_ALWAYS_SHOW, state.fpsAlwaysShow)
                putExtra(EXTRA_AUTO_GAMES_ONLY, state.fpsAutoGamesOnly)
                putExtra(EXTRA_SIDEBAR_ALWAYS_SHOW, state.sidebarAlwaysShow)
                putExtra(EXTRA_SIDEBAR_AUTO_GAMES_ONLY, state.sidebarAutoGamesOnly)
                putExtra(EXTRA_PRESET, state.fpsOverlayPreset.id)
                putExtra(EXTRA_WIDTH_DP, state.fpsOverlayWidthDp)
                putExtra(EXTRA_HEIGHT_DP, state.fpsOverlayHeightDp)
                putExtra(EXTRA_SCALE, state.fpsOverlayScale)
                putExtra(EXTRA_OPACITY, state.fpsOverlayOpacity)
                putExtra(EXTRA_SHIELD_ORB_MODE, state.shieldOrbMode.id)
                putExtra(EXTRA_SHIELD_ORB_GESTURE, state.shieldOrbGesture.id)
                putExtra(EXTRA_SHIELD_ORB_SIZE_DP, state.shieldOrbSizeDp)
                putExtra(EXTRA_SHIELD_ORB_IDLE_OPACITY, state.shieldOrbIdleOpacity)
                putExtra(EXTRA_SHIELD_ORB_AUTO_TUCK, state.shieldOrbAutoTuck)
                putExtra(EXTRA_SHIELD_ORB_MOVE_ASIDE_FULLSCREEN, state.shieldOrbMoveAsideFullscreen)
                putExtra(EXTRA_SHIELD_ORB_HIDE_ON_LANDSCAPE, state.shieldOrbHideOnLandscape)
                putStringArrayListExtra(
                    EXTRA_SHIELD_ORB_HIDDEN_APPS,
                    ArrayList(state.shieldOrbHiddenApps),
                )
                putExtra(EXTRA_CLOSE_ORB_ON_OUTSIDE_TAP, state.closeOrbOnOutsideTap)
                putExtra(EXTRA_SHIELD_ORB_ACCENT, state.shieldOrbAccent.id)
                putExtra(
                    EXTRA_SHIELD_ORB_SLOTS_JSON,
                    HyperShieldPreferences.serializeShieldOrbSlotsJson(state.shieldOrbSlots),
                )
                putExtra(EXTRA_LOCK_HUD_POSITION, state.lockHudPosition)
                putExtra(EXTRA_TELEMETRY_REFRESH_MS, state.telemetryRefreshIntervalMs)
                putExtra(EXTRA_THERMAL_ALERT_ENABLED, state.thermalAlertEnabled)
                putExtra(EXTRA_THERMAL_THRESHOLD_C, state.thermalAlertThresholdC)
                putExtra(EXTRA_SHOW_LIVE_NET_SPEED, state.showLiveNetSpeed)
                putExtra(EXTRA_SHOW_LIVE_PING, state.showLivePing)
                putExtra(EXTRA_CROSSHAIR_ENABLED, state.crosshairEnabled)
                putExtra(EXTRA_CROSSHAIR_STYLE, state.crosshairStyle.id)
                putExtra(EXTRA_CROSSHAIR_COLOR, state.crosshairColor)
                putExtra(EXTRA_CROSSHAIR_SIZE_DP, state.crosshairSizeDp)
                putExtra(EXTRA_CROSSHAIR_OPACITY, state.crosshairOpacity)
                putExtra(EXTRA_CROSSHAIR_OFFSET_X, state.crosshairOffsetX)
                putExtra(EXTRA_CROSSHAIR_OFFSET_Y, state.crosshairOffsetY)
                putExtra(EXTRA_SHIZUKU_PRO_MODE, state.shizukuProMode)
                putExtra(EXTRA_SMART_CHARGE_ENABLED, state.smartChargeAlarmEnabled)
                putExtra(EXTRA_SMART_CHARGE_TARGET, state.smartChargeTargetPercent)
                putExtra(EXTRA_LIVE_CAPSULE_ENABLED, state.liveChargingCapsuleEnabled)
                putExtra(EXTRA_CAPSULE_COMPACT_MODE, state.capsuleCompactMode.id)
                putExtra(EXTRA_CHARGING_GLOW_MODE, state.chargingGlowMode.id)
                putExtra(EXTRA_CHARGING_CAPSULE_WIDTH_DP, state.chargingCapsuleWidthDp)
                putExtra(EXTRA_CHARGING_CAPSULE_HEIGHT_DP, state.chargingCapsuleHeightDp)
                putExtra(EXTRA_CHARGING_CAPSULE_TOP_OFFSET_DP, state.chargingCapsuleTopOffsetDp)
                putStringArrayListExtra(
                    EXTRA_AUTO_GAME_PACKAGES,
                    ArrayList(state.autoFpsGamePackages),
                )
                putExtra(EXTRA_CUSTOM_PRIVATE_DNS, state.customPrivateDns)
                putExtra(EXTRA_CALL_BLOCK_TARGET, state.callBlockTarget.id)
            }

        fun syncWithSettings(context: Context, state: HyperShieldSettingsState) {
            if (!state.hasAnyOverlayEnabled) {
                _lastOverlayError.value = null
                cancelTapToResumeNotification(context)
                stop(context)
                return
            }

            if (!HardwareTelemetry.hasOverlayPermission(context)) {
                _lastOverlayError.value = "Grant 'Display over other apps' permission to enable the Floating HUD & Shield Orb."
                stop(context)
                return
            }

            val intent = buildUpdateIntent(context, state)
            try {
                if (isServiceRunning.get()) {
                    try {
                        context.startService(intent)
                    } catch (_: IllegalStateException) {
                        ContextCompat.startForegroundService(context, intent)
                    }
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
                cancelTapToResumeNotification(context)
                _lastOverlayError.value = null
            } catch (_: SecurityException) {
                setServiceRunning(false)
                _lastOverlayError.value = "Permission required: allow Display over other apps and Notifications in Settings."
            } catch (e: Exception) {
                setServiceRunning(false)
                val fgsBlocked = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) ||
                    e is IllegalStateException
                if (fgsBlocked) {
                    postTapToResumeNotification(context)
                    _lastOverlayError.value = "Android restricted starting the FPS HUD from the background. Toggle it again from inside HyperShield."
                } else {
                    _lastOverlayError.value = "Unable to start Floating FPS HUD service."
                }
            }
        }

        fun stop(context: Context) {
            if (!isServiceRunning.get()) return
            val intent = Intent(context, FloatingFpsService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.stopService(intent)
            } catch (_: Exception) {
                // Ignore if already stopped
            }
        }
    }
}
