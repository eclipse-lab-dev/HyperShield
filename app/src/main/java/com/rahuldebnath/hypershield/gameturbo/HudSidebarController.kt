package com.rahuldebnath.hypershield.gameturbo

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.CrosshairStyle
import com.rahuldebnath.hypershield.data.FpsOverlayPreset
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.data.ShieldOrbMode
import com.rahuldebnath.hypershield.hardware.AnimationSpeedOption
import com.rahuldebnath.hypershield.hardware.CallBlockerHelper
import com.rahuldebnath.hypershield.hardware.DevMultiWindowTweak
import com.rahuldebnath.hypershield.hardware.DeveloperTweaksHelper
import com.rahuldebnath.hypershield.hardware.HardwareTelemetry
import com.rahuldebnath.hypershield.hardware.PowerTweakApplyOutcome
import com.rahuldebnath.hypershield.hardware.PrivateDnsPreset
import com.rahuldebnath.hypershield.hardware.RefreshRateLockOption
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HudThermalLevel(
    val label: String,
    val textColor: Int,
    val bgColor: Int,
) {
    COOL("COOL", Color.parseColor("#10B981"), Color.parseColor("#2410B981")),
    WARM("WARM", Color.parseColor("#00E5FF"), Color.parseColor("#2400E5FF")),
    THROTTLE("THROTTLE", Color.parseColor("#F59E0B"), Color.parseColor("#29F59E0B")),
    HOT("HOT!", Color.parseColor("#FF5C5C"), Color.parseColor("#33FF5C5C")),
}

data class HudLiveTelemetry(
    val fps: Int = 0,
    val refreshHz: Int = 60,
    val tempC: Float = 0f,
    val powerWatts: Float = Float.NaN,
    val thermalLevel: HudThermalLevel? = null,
    val thermalHeadroom: Float = Float.NaN,
    val onePercentLowFps: Int = 0,
    val frameStabilityPct: Int = 0,
    val peakSpikeMs: Float = 0f,
    val netSpeedText: String = "↓ 0 B/s",
)

data class HudControlState(
    val isFpsPillVisible: Boolean = false,
    val lockHudPosition: Boolean = false,
    val closeOrbOnOutsideTap: Boolean = false,
    val preset: FpsOverlayPreset = FpsOverlayPreset.MINI,
    val widthDp: Int = HyperShieldSettingsState.DEFAULT_OVERLAY_WIDTH_DP,
    val heightDp: Int = HyperShieldSettingsState.DEFAULT_OVERLAY_HEIGHT_DP,
    val scale: Float = 1.0f,
    val opacity: Float = 0.88f,
    val showLiveNetSpeed: Boolean = false,
    val showLivePing: Boolean = false,
    val telemetryRefreshIntervalMs: Long = HyperShieldSettingsState.DEFAULT_TELEMETRY_REFRESH_MS,
    val thermalAlertEnabled: Boolean = false,
    val thermalAlertThresholdC: Int = HyperShieldSettingsState.DEFAULT_THERMAL_THRESHOLD_C,
    val crosshairEnabled: Boolean = false,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.DOT,
    val crosshairColor: Int = HyperShieldSettingsState.DEFAULT_CROSSHAIR_COLOR,
    val crosshairSizeDp: Int = HyperShieldSettingsState.DEFAULT_CROSSHAIR_SIZE_DP,
    val crosshairOpacity: Float = HyperShieldSettingsState.DEFAULT_CROSSHAIR_OPACITY,
    val crosshairOffsetX: Int = 0,
    val crosshairOffsetY: Int = 0,
    val customPrivateDns: String = "",
    val callBlockTarget: CallBlockTarget = CallBlockTarget.OFF,
)

interface HudControlCallbacks {
    fun onToggleFpsPillMidGame(enable: Boolean)
    fun onToggleLockHudPosition(locked: Boolean)
    fun onToggleCloseOrbOnOutsideTap(closeOnOutside: Boolean)
    fun onCycleCallBlockTarget()
    fun onSelectPreset(preset: FpsOverlayPreset)
    fun onPreviewSizeAppearance(widthDp: Int, heightDp: Int, scale: Float, opacity: Float)
    fun onCommitWidthDp(widthDp: Int)
    fun onCommitHeightDp(heightDp: Int)
    fun onCommitScale(scale: Float)
    fun onCommitOpacity(opacity: Float)
    fun onToggleShowLiveNetSpeed(enabled: Boolean)
    fun onToggleShowLivePing(enabled: Boolean)
    fun onSelectTelemetryRefreshMs(intervalMs: Long)
    fun onToggleThermalAlert(enabled: Boolean)
    fun onSelectThermalThresholdC(thresholdC: Int)
    fun onToggleCrosshair(enabled: Boolean)
    fun onSelectCrosshairStyle(style: CrosshairStyle)
    fun onSelectCrosshairColor(colorInt: Int)
    fun onPreviewCrosshairAppearance(sizeDp: Int, opacity: Float)
    fun onCommitCrosshairSizeDp(sizeDp: Int)
    fun onCommitCrosshairOpacity(opacity: Float)
    fun onNudgeCrosshairOffset(dx: Int, dy: Int)
    fun onResetCrosshairOffset()
}

/**
 * Manages the unified draggable Liquid Glass **Shield Orb** (delegated to [ShieldOrbController])
 * and the morphing Dark Obsidian 4-Tab "HyperShield HUD" floating panel (Quick | Size | Alerts | Aim)
 * with zero-blur 120fps GPU scale-morphing, built-in Quick | HUD switcher, outside-tap dismiss,
 * and DataStore sync.
 */
class HudSidebarController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val activeGamePackageProvider: () -> String? = { null },
    private val controlStateProvider: () -> HudControlState = { HudControlState() },
    private val callbacks: HudControlCallbacks? = null,
    private val onPanelOpenChanged: (Boolean) -> Unit = {},
    private val onChangeShieldOrbMode: (ShieldOrbMode) -> Unit = {},
) {
    private enum class SidebarTab {
        QUICK,
        SIZE,
        ALERTS,
        AIM,
    }

    private var shieldOrbController: ShieldOrbController? = null
    private var isOrbVisibleTarget: Boolean = false
    private var activeOrbMode: ShieldOrbMode = ShieldOrbMode.QUICK
    private var closeOrbOnOutsideTap: Boolean = false

    private var panelView: FrameLayout? = null
    private var panelBackgroundDrawable: GradientDrawable? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var bodyScrollView: MaxHeightScrollView? = null
    private var isPanelAdded: Boolean = false
    private var isPanelOpenState: Boolean = false
    private var isPanelClosing: Boolean = false
    private var panelAnimGeneration: Int = 0
    private var lastPanelClosedElapsedMs: Long = 0L
    private var activeTab: SidebarTab = SidebarTab.QUICK
    private var isSyncingSliders: Boolean = false

    private var tabIndicatorView: View? = null
    private var tabBarHost: FrameLayout? = null
    private var tabIndicatorAnimator: ValueAnimator? = null
    private var headerTitleView: TextView? = null
    private var headerModeQuickBtn: TextView? = null
    private var headerModeHudBtn: TextView? = null
    private var inlineStatusCapsuleView: TextView? = null
    private val hideInlineStatusRunnable = Runnable { retractInlineStatusCapsule() }
    private val deferredRefreshRunnable = Runnable {
        if (isPanelOpenState) {
            scheduleBackgroundPanelStateRefresh()
        }
    }
    private val preInflatePanelRunnable = Runnable {
        if (isOrbVisibleTarget && !isPanelAdded) {
            ensurePanelAttached()
        }
    }

    // Segmented tab buttons + tab containers
    private val tabButtons = mutableMapOf<SidebarTab, TextView>()
    private val tabContainers = mutableMapOf<SidebarTab, LinearLayout>()

    // Tab 1 (Quick) views
    private var panelFpsValueView: TextView? = null
    private var panelTempPowerValueView: TextView? = null
    private var panelThermalBadgeView: TextView? = null
    private var panelOnePercentLowView: TextView? = null
    private var panelStabilityView: TextView? = null
    private var panelPeakSpikeView: TextView? = null
    private var panelNetValueView: TextView? = null
    private var panelHeadroomValueView: TextView? = null
    private var fpsPillToggleButton: TextView? = null
    private var lockTouchToggleButton: TextView? = null
    private var keepOpenToggleButton: TextView? = null
    private var callBlockCycleButton: TextView? = null
    private var dndToggleButton: TextView? = null
    private var brightnessLabelView: TextView? = null
    private var brightnessSeekBar: SeekBar? = null
    private var volumeLabelView: TextView? = null
    private var volumeSeekBar: SeekBar? = null
    private var isDevSectionExpanded: Boolean = true
    private var devStatusChipView: TextView? = null
    private var devChevronView: TextView? = null
    private var devSectionBody: LinearLayout? = null
    private var devEnabledContainer: LinearLayout? = null
    private var devDisabledContainer: LinearLayout? = null
    private val devTweakStatusViews = mutableMapOf<DevMultiWindowTweak, TextView>()
    private val animSpeedButtons = mutableMapOf<AnimationSpeedOption, TextView>()
    private val refreshLockButtons = mutableMapOf<RefreshRateLockOption, TextView>()
    private val privateDnsButtons = mutableMapOf<PrivateDnsPreset, TextView>()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val devTweaksExecutor = Executors.newSingleThreadExecutor()

    // Tab 2 (Size) views
    private val presetButtons = mutableMapOf<FpsOverlayPreset, TextView>()
    private var widthValueLabel: TextView? = null
    private var widthSeekBar: SeekBar? = null
    private var heightValueLabel: TextView? = null
    private var heightSeekBar: SeekBar? = null
    private var scaleValueLabel: TextView? = null
    private var scaleSeekBar: SeekBar? = null
    private var opacityValueLabel: TextView? = null
    private var opacitySeekBar: SeekBar? = null

    // Tab 3 (Alerts) views
    private var netSpeedToggleButton: TextView? = null
    private var livePingToggleButton: TextView? = null
    private val refreshButtons = mutableMapOf<Long, TextView>()
    private var thermalToggleButton: TextView? = null
    private val thermalThresholdButtons = mutableMapOf<Int, TextView>()

    // Tab 4 (Aim / Crosshair) views
    private var crosshairToggleButton: TextView? = null
    private val crosshairStyleButtons = mutableMapOf<CrosshairStyle, TextView>()
    private val crosshairSwatchViews = mutableMapOf<Int, View>()
    private var crosshairSizeLabel: TextView? = null
    private var crosshairSizeSeekBar: SeekBar? = null
    private var crosshairOpacityLabel: TextView? = null
    private var crosshairOpacitySeekBar: SeekBar? = null
    private var crosshairOffsetLabel: TextView? = null

    private var latestTelemetry: HudLiveTelemetry = HudLiveTelemetry()

    val isPanelOpen: Boolean
        get() = isPanelOpenState

    fun updateOrbConfig(config: ShieldOrbConfig) {
        activeOrbMode = config.mode
        closeOrbOnOutsideTap = config.closeOrbOnOutsideTap
        ensureOrbController().updateConfig(config)
        updateHeaderModeToggleUi()
    }

    fun setFullscreenMode(isFullscreen: Boolean) {
        shieldOrbController?.setFullscreenMode(isFullscreen)
    }

    fun setVisible(visible: Boolean) {
        val changed = isOrbVisibleTarget != visible
        isOrbVisibleTarget = visible
        if (visible) {
            ensureOrbController().setVisible(true)
            if (changed) {
                mainHandler.removeCallbacks(preInflatePanelRunnable)
                mainHandler.post(preInflatePanelRunnable)
            }
        } else {
            mainHandler.removeCallbacks(preInflatePanelRunnable)
            shieldOrbController?.setVisible(false)
            if (changed) {
                closePanel()
            }
        }
    }

    private fun ensureOrbController(): ShieldOrbController {
        shieldOrbController?.let { return it }
        val controller = ShieldOrbController(
            context = context,
            windowManager = windowManager,
            callbacks = object : ShieldOrbHostCallbacks {
                override fun onOrbPrimaryTap() {
                    if (activeOrbMode == ShieldOrbMode.QUICK) {
                        if (isPanelOpenState) {
                            closePanel()
                        }
                        shieldOrbController?.toggleQuickArc()
                    } else {
                        shieldOrbController?.closeQuickArc()
                        togglePanel()
                    }
                }

                override fun onSwitchToHudMode() {
                    activeOrbMode = ShieldOrbMode.HUD
                    onChangeShieldOrbMode(ShieldOrbMode.HUD)
                    updateHeaderModeToggleUi()
                    openPanel()
                }

                override fun onToggleFpsPill() {
                    val currentlyVisible = controlStateProvider().isFpsPillVisible
                    callbacks?.onToggleFpsPillMidGame(!currentlyVisible)
                }

                override fun onCycleCallBlockTarget() {
                    callbacks?.onCycleCallBlockTarget()
                }

                override fun onCyclePrivateDns() {
                    val current = DeveloperTweaksHelper.getCurrentPrivateDnsPreset(context)
                    val hasCustom = DeveloperTweaksHelper.sanitizePrivateDnsHostname(
                        controlStateProvider().customPrivateDns,
                    ) != null
                    val order = buildList {
                        add(PrivateDnsPreset.AUTO)
                        add(PrivateDnsPreset.ADGUARD)
                        add(PrivateDnsPreset.CLOUDFLARE)
                        if (hasCustom) add(PrivateDnsPreset.CUSTOM)
                    }
                    val idx = order.indexOf(current)
                    val next = order[(idx + 1) % order.size]
                    handlePrivateDnsClick(next)
                }

                override fun onCycleRefreshRate() {
                    val current = DeveloperTweaksHelper.getCurrentRefreshRateLock(context)
                    val order = RefreshRateLockOption.entries
                    val next = order[(order.indexOf(current) + 1) % order.size]
                    handleRefreshRateLockClick(next)
                }

                override fun onCycleAnimSpeed() {
                    val current = DeveloperTweaksHelper.getCurrentAnimationSpeed(context)
                    val order = listOf(
                        AnimationSpeedOption.NORMAL,
                        AnimationSpeedOption.FAST,
                        AnimationSpeedOption.OFF,
                    )
                    val idx = order.indexOf(current)
                    val next = if (idx >= 0) order[(idx + 1) % order.size] else AnimationSpeedOption.FAST
                    handleAnimationSpeedClick(next)
                }

                override fun onTrimRam() {
                    trimBackgroundRam()
                }

                override fun onToggleDnd() {
                    handleDndToggle()
                }

                override fun isFpsPillVisible(): Boolean = controlStateProvider().isFpsPillVisible

                override fun currentCallBlockTarget(): CallBlockTarget = controlStateProvider().callBlockTarget

                override fun isAnyModePanelOpen(): Boolean = isPanelOpenState
            },
        )
        shieldOrbController = controller
        return controller
    }

    fun updateLiveMetrics(telemetry: HudLiveTelemetry) {
        latestTelemetry = telemetry
        if (!isPanelOpenState) return

        val safeRefresh = telemetry.refreshHz.coerceAtLeast(30)
        val fpsColor = resolveRefreshRelativeColor(telemetry.fps, safeRefresh)
        panelFpsValueView?.apply {
            text = "${telemetry.fps}/${safeRefresh}Hz"
            setTextColor(fpsColor)
        }

        val state = controlStateProvider()
        val tempColor = when {
            state.thermalAlertEnabled && telemetry.tempC >= state.thermalAlertThresholdC.toFloat() -> COLOR_CORAL_RED
            telemetry.tempC >= 42f -> COLOR_CORAL_RED
            telemetry.tempC >= 38f -> COLOR_AMBER
            else -> COLOR_GOLD
        }
        panelTempPowerValueView?.text = buildTempAndPowerSpannable(
            tempC = telemetry.tempC,
            tempColor = tempColor,
            powerWatts = telemetry.powerWatts,
        )

        panelThermalBadgeView?.let { badge ->
            val level = telemetry.thermalLevel
            if (level != null) {
                badge.text = level.label
                badge.setTextColor(level.textColor)
                badge.background = roundedChipDrawable(level.bgColor, level.textColor, 8f)
            } else {
                badge.text = "N/A"
                badge.setTextColor(COLOR_TEXT_SECONDARY)
                badge.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 8f)
            }
        }

        val onePctColor = resolveRefreshRelativeColor(telemetry.onePercentLowFps, safeRefresh)
        panelOnePercentLowView?.apply {
            text = "${telemetry.onePercentLowFps} FPS"
            setTextColor(onePctColor)
        }

        val stabColor = when {
            telemetry.frameStabilityPct >= 90 -> COLOR_EMERALD
            telemetry.frameStabilityPct >= 75 -> COLOR_AMBER
            else -> COLOR_CORAL_RED
        }
        panelStabilityView?.apply {
            text = "${telemetry.frameStabilityPct}%"
            setTextColor(stabColor)
        }

        val budgetMs = 1000f / safeRefresh.toFloat()
        val peakColor = when {
            telemetry.peakSpikeMs <= 0f -> COLOR_TEXT_SECONDARY
            telemetry.peakSpikeMs <= budgetMs * 1.25f -> COLOR_CYAN
            telemetry.peakSpikeMs <= budgetMs * 2.0f -> COLOR_AMBER
            else -> COLOR_CORAL_RED
        }
        panelPeakSpikeView?.apply {
            text = if (telemetry.peakSpikeMs > 0f) {
                String.format(Locale.US, "%.1f ms", telemetry.peakSpikeMs)
            } else {
                "-- ms"
            }
            setTextColor(peakColor)
        }

        panelNetValueView?.text = "NET ${telemetry.netSpeedText}"
        panelHeadroomValueView?.let { hrView ->
            if (!telemetry.thermalHeadroom.isNaN() && telemetry.thermalHeadroom >= 0f) {
                val headroomPct = (telemetry.thermalHeadroom * 100f).roundToInt().coerceIn(0, 150)
                val hrColor = when {
                    headroomPct >= 95 -> COLOR_CORAL_RED
                    headroomPct >= 75 -> COLOR_AMBER
                    headroomPct >= 50 -> COLOR_CYAN
                    else -> COLOR_EMERALD
                }
                hrView.visibility = View.VISIBLE
                hrView.text = "THERM ${headroomPct}%"
                hrView.setTextColor(hrColor)
            } else {
                hrView.visibility = View.GONE
            }
        }
    }

    private fun resolveRefreshRelativeColor(fps: Int, refreshHz: Int): Int {
        val ratio = fps.toFloat() / refreshHz.coerceAtLeast(30).toFloat()
        return when {
            fps < 30 || ratio < 0.50f -> COLOR_CORAL_RED
            ratio < 0.85f -> COLOR_AMBER
            else -> COLOR_EMERALD
        }
    }

    private fun buildTempAndPowerSpannable(
        tempC: Float,
        tempColor: Int,
        powerWatts: Float,
    ): CharSequence {
        val builder = SpannableStringBuilder()
        val tempText = String.format(Locale.US, "%.1f°C", tempC)
        builder.append(tempText)
        builder.setSpan(
            ForegroundColorSpan(tempColor),
            0,
            builder.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        if (!powerWatts.isNaN() && powerWatts > 0f) {
            val sepStart = builder.length
            builder.append(" • ")
            builder.setSpan(
                ForegroundColorSpan(COLOR_TEXT_SECONDARY),
                sepStart,
                builder.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            val pwrStart = builder.length
            builder.append(String.format(Locale.US, "%.1fW", powerWatts))
            val pwrColor = when {
                powerWatts >= 7.0f -> COLOR_CORAL_RED
                powerWatts >= 4.5f -> COLOR_AMBER
                else -> COLOR_CYAN
            }
            builder.setSpan(
                ForegroundColorSpan(pwrColor),
                pwrStart,
                builder.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        return builder
    }

    fun syncControlState(state: HudControlState = controlStateProvider()) {
        shieldOrbController?.refreshQuickArcState()
        if (!isPanelAdded) return

        updateHeaderModeToggleUi()

        // Quick tab toggles
        fpsPillToggleButton?.let { btn ->
            if (state.isFpsPillVisible) {
                btn.text = "FPS Pill: ON"
                btn.setTextColor(COLOR_DARK_ON_ACCENT)
                btn.background = roundedChipDrawable(COLOR_EMERALD, COLOR_EMERALD, 11f)
            } else {
                btn.text = "FPS Pill: OFF"
                btn.setTextColor(COLOR_TEXT_SECONDARY)
                btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
            }
        }

        lockTouchToggleButton?.let { btn ->
            if (state.lockHudPosition) {
                btn.text = "Lock Touch: ON"
                btn.setTextColor(COLOR_DARK_ON_ACCENT)
                btn.background = roundedChipDrawable(COLOR_CYAN, COLOR_CYAN, 11f)
            } else {
                btn.text = "Lock Touch: OFF"
                btn.setTextColor(COLOR_TEXT_SECONDARY)
                btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
            }
        }

        callBlockCycleButton?.let { btn ->
            if (!CallBlockerHelper.isSupported()) {
                btn.visibility = View.GONE
            } else {
                btn.visibility = View.VISIBLE
                val target = state.callBlockTarget
                btn.text = "Call Block: ${target.shortLabel}"
                when (target) {
                    CallBlockTarget.OFF -> {
                        btn.setTextColor(COLOR_TEXT_SECONDARY)
                        btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
                    }
                    CallBlockTarget.SIM_1, CallBlockTarget.SIM_2 -> {
                        btn.setTextColor(COLOR_AMBER)
                        btn.background = roundedChipDrawable(Color.parseColor("#2E220D"), COLOR_AMBER, 11f)
                    }
                    CallBlockTarget.BOTH -> {
                        btn.setTextColor(Color.WHITE)
                        btn.background = roundedChipDrawable(COLOR_RED, COLOR_RED, 11f)
                    }
                }
            }
        }

        keepOpenToggleButton?.let { btn ->
            val keepOpen = !state.closeOrbOnOutsideTap
            if (keepOpen) {
                btn.text = "Keep Open: ON"
                btn.setTextColor(COLOR_DARK_ON_ACCENT)
                btn.background = roundedChipDrawable(COLOR_CYAN, COLOR_CYAN, 11f)
            } else {
                btn.text = "Keep Open: OFF"
                btn.setTextColor(COLOR_TEXT_SECONDARY)
                btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
            }
        }

        // Size tab presets & sliders
        presetButtons.forEach { (preset, btn) ->
            val selected = preset == state.preset
            btn.setTextColor(if (selected) COLOR_DARK_ON_ACCENT else COLOR_TEXT_SECONDARY)
            btn.background = roundedChipDrawable(
                if (selected) COLOR_CYAN else COLOR_INNER_BG,
                if (selected) COLOR_CYAN else COLOR_BORDER,
                10f,
            )
        }

        isSyncingSliders = true
        try {
            val widthProgress = (state.widthDp - HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP)
                .coerceIn(0, HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP - HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP)
            widthSeekBar?.progress = widthProgress
            widthValueLabel?.text = "${state.widthDp} dp"

            val heightProgress = (state.heightDp - HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP)
                .coerceIn(0, HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP - HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP)
            heightSeekBar?.progress = heightProgress
            heightValueLabel?.text = "${state.heightDp} dp"

            val scalePercent = (state.scale * 100f).roundToInt().coerceIn(70, 135)
            scaleSeekBar?.progress = scalePercent - 70
            scaleValueLabel?.text = "$scalePercent%"

            val opacityPercent = (state.opacity * 100f).roundToInt().coerceIn(40, 100)
            opacitySeekBar?.progress = opacityPercent - 40
            opacityValueLabel?.text = "$opacityPercent%"
        } finally {
            isSyncingSliders = false
        }

        // Alerts tab controls
        netSpeedToggleButton?.let { btn ->
            if (state.showLiveNetSpeed) {
                btn.text = "Show Live Net Speed: ON"
                btn.setTextColor(COLOR_DARK_ON_ACCENT)
                btn.background = roundedChipDrawable(COLOR_CYAN, COLOR_CYAN, 11f)
            } else {
                btn.text = "Show Live Net Speed: OFF"
                btn.setTextColor(COLOR_TEXT_PRIMARY)
                btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
            }
        }

        livePingToggleButton?.let { btn ->
            if (state.showLivePing) {
                btn.text = "Show Live Ping (ms): ON"
                btn.setTextColor(COLOR_DARK_ON_ACCENT)
                btn.background = roundedChipDrawable(COLOR_EMERALD, COLOR_EMERALD, 11f)
            } else {
                btn.text = "Show Live Ping (ms): OFF"
                btn.setTextColor(COLOR_TEXT_PRIMARY)
                btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
            }
        }

        refreshButtons.forEach { (intervalMs, btn) ->
            val selected = intervalMs == state.telemetryRefreshIntervalMs
            btn.setTextColor(if (selected) COLOR_DARK_ON_ACCENT else COLOR_TEXT_SECONDARY)
            btn.background = roundedChipDrawable(
                if (selected) COLOR_CYAN else COLOR_INNER_BG,
                if (selected) COLOR_CYAN else COLOR_BORDER,
                10f,
            )
        }

        thermalToggleButton?.let { btn ->
            if (state.thermalAlertEnabled) {
                btn.text = "Thermal Alert: ON"
                btn.setTextColor(Color.WHITE)
                btn.background = roundedChipDrawable(COLOR_RED, COLOR_RED, 11f)
            } else {
                btn.text = "Thermal Alert: OFF"
                btn.setTextColor(COLOR_TEXT_PRIMARY)
                btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
            }
        }

        thermalThresholdButtons.forEach { (tempC, btn) ->
            val selected = tempC == state.thermalAlertThresholdC
            val activeBg = if (state.thermalAlertEnabled) COLOR_RED else COLOR_AMBER
            btn.setTextColor(
                when {
                    selected && state.thermalAlertEnabled -> Color.WHITE
                    selected -> COLOR_DARK_ON_ACCENT
                    else -> COLOR_TEXT_SECONDARY
                },
            )
            btn.background = roundedChipDrawable(
                if (selected) activeBg else COLOR_INNER_BG,
                if (selected) activeBg else COLOR_BORDER,
                10f,
            )
        }

        // Aim tab controls
        crosshairToggleButton?.let { btn ->
            if (state.crosshairEnabled) {
                btn.text = "Crosshair: ON"
                btn.setTextColor(COLOR_DARK_ON_ACCENT)
                btn.background = roundedChipDrawable(COLOR_EMERALD, COLOR_EMERALD, 11f)
            } else {
                btn.text = "Crosshair: OFF"
                btn.setTextColor(COLOR_TEXT_PRIMARY)
                btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
            }
        }

        crosshairStyleButtons.forEach { (style, btn) ->
            val selected = style == state.crosshairStyle
            btn.setTextColor(if (selected) COLOR_DARK_ON_ACCENT else COLOR_TEXT_SECONDARY)
            btn.background = roundedChipDrawable(
                if (selected) COLOR_CYAN else COLOR_INNER_BG,
                if (selected) COLOR_CYAN else COLOR_BORDER,
                10f,
            )
        }

        crosshairSwatchViews.forEach { (swatchColor, view) ->
            val selected = swatchColor == state.crosshairColor
            view.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(swatchColor)
                setStroke(
                    dpToPx(if (selected) 2.5f else 1f),
                    if (selected) Color.WHITE else COLOR_BORDER,
                )
            }
            view.scaleX = if (selected) 1.12f else 1.0f
            view.scaleY = if (selected) 1.12f else 1.0f
        }

        isSyncingSliders = true
        try {
            val chSizeProgress = (state.crosshairSizeDp - HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP)
                .coerceIn(
                    0,
                    HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP - HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
                )
            crosshairSizeSeekBar?.progress = chSizeProgress
            crosshairSizeLabel?.text = "${state.crosshairSizeDp} dp"

            val chOpacityPct = (state.crosshairOpacity * 100f).roundToInt().coerceIn(30, 100)
            crosshairOpacitySeekBar?.progress = chOpacityPct - 30
            crosshairOpacityLabel?.text = "$chOpacityPct%"
        } finally {
            isSyncingSliders = false
        }

        crosshairOffsetLabel?.text = "X ${state.crosshairOffsetX}px • Y ${state.crosshairOffsetY}px"
    }

    fun onConfigurationChanged() {
        shieldOrbController?.onConfigurationChanged()

        val panel = panelView
        val pLp = panelParams
        if (isPanelAdded && panel != null && pLp != null) {
            bodyScrollView?.maxHeightPx = computeMaxBodyHeightPx()
            bodyScrollView?.requestLayout()
            positionPanelWindowForAnchor(panel, pLp)
        }
    }

    fun destroy() {
        mainHandler.removeCallbacks(hideInlineStatusRunnable)
        mainHandler.removeCallbacks(deferredRefreshRunnable)
        mainHandler.removeCallbacks(preInflatePanelRunnable)
        detachPanelImmediate()
        try {
            devTweaksExecutor.shutdownNow()
        } catch (_: Exception) {
            // Ignore executor shutdown error
        }
        shieldOrbController?.destroy()
        shieldOrbController = null
    }

    private fun togglePanel() {
        if (isPanelOpenState) {
            closePanel()
        } else {
            // Avoid reopening right after an outside-touch closed the panel on the orb tap
            if (SystemClock.elapsedRealtime() - lastPanelClosedElapsedMs < 200L) return
            openPanel()
        }
    }

    private fun ensurePanelAttached(): FrameLayout? {
        panelView?.let { if (isPanelAdded) return it }
        if (!Settings.canDrawOverlays(context)) return null

        val panel = buildHudPanelView()
        val windowFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        val params = WindowManager.LayoutParams(
            dpToPx(PANEL_WIDTH_DP),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            windowFlags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            x = dpToPx(12f)
            y = dpToPx(64f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        panel.visibility = View.GONE
        panel.alpha = 0f
        panel.scaleX = MORPH_START_SCALE
        panel.scaleY = MORPH_START_SCALE
        panelView = panel
        panelParams = params

        return try {
            windowManager.addView(panel, params)
            isPanelAdded = true
            panel
        } catch (_: Exception) {
            isPanelAdded = false
            panelView = null
            panelParams = null
            null
        }
    }

    private fun positionPanelWindowForAnchor(
        panel: FrameLayout,
        lp: WindowManager.LayoutParams,
    ): Pair<Float, Float> {
        val anchor = ensureOrbController().currentAnchor
        val screenW = getDisplayWidthPx()
        val screenH = getDisplayHeightPx()
        val panelW = dpToPx(PANEL_WIDTH_DP)
        val estimatedPanelH = panel.height.takeIf { it > 0 } ?: minOf(dpToPx(440f), (screenH * 0.72f).roundToInt())
        val safeTop = dpToPx(24f)
        val safeBottom = dpToPx(24f)
        val maxTop = (screenH - estimatedPanelH - safeBottom).coerceAtLeast(safeTop)
        val targetTop = (anchor.centerYOnScreenPx - (estimatedPanelH / 2)).coerceIn(safeTop, maxTop)
        val targetX = if (anchor.isDockedLeft) {
            (anchor.edgeMarginPx + anchor.orbSizePx + dpToPx(8f)).coerceAtMost((screenW - panelW).coerceAtLeast(0))
        } else {
            (screenW - anchor.edgeMarginPx - anchor.orbSizePx - dpToPx(8f) - panelW).coerceAtLeast(0)
        }

        val targetGravity = Gravity.START or Gravity.TOP
        if (lp.gravity != targetGravity || lp.width != panelW || lp.x != targetX || lp.y != targetTop) {
            lp.gravity = targetGravity
            lp.width = panelW
            lp.x = targetX
            lp.y = targetTop
            try {
                windowManager.updateViewLayout(panel, lp)
            } catch (_: Exception) {
                // Safely ignore if detached
            }
        }

        val pivotX = if (anchor.isDockedLeft) 0f else panelW.toFloat()
        val pivotY = (anchor.centerYOnScreenPx - targetTop).coerceIn(0, estimatedPanelH).toFloat()
        return pivotX to pivotY
    }

    private fun openPanel() {
        if (isPanelOpenState) return
        val panel = ensurePanelAttached() ?: return
        val lp = panelParams ?: return

        ensureOrbController().notifyHostPanelOpened()
        mainHandler.removeCallbacks(deferredRefreshRunnable)
        val gen = ++panelAnimGeneration
        isPanelOpenState = true
        isPanelClosing = false

        // Always start from cached control state & cached telemetry (zero IPC on open frame)
        syncControlState()
        updateLiveMetrics(latestTelemetry)

        val (pivotX, pivotY) = positionPanelWindowForAnchor(panel, lp)
        val anchor = ensureOrbController().currentAnchor
        val slideOffsetPx = if (anchor.isDockedLeft) -dpToPx(MORPH_SLIDE_DP).toFloat() else dpToPx(MORPH_SLIDE_DP).toFloat()
        panel.animate().setListener(null).cancel()
        panel.pivotX = pivotX
        panel.pivotY = pivotY
        panel.visibility = View.VISIBLE
        panel.alpha = 0f
        panel.scaleX = MORPH_START_SCALE
        panel.scaleY = MORPH_START_SCALE
        panel.translationX = slideOffsetPx
        panel.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        panel.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .translationX(0f)
            .alpha(1f)
            .setDuration(MORPH_OPEN_DURATION_MS)
            .setInterpolator(MORPH_INTERPOLATOR)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (gen == panelAnimGeneration) {
                        panel.setLayerType(View.LAYER_TYPE_NONE, null)
                    }
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (gen == panelAnimGeneration) {
                        panel.setLayerType(View.LAYER_TYPE_NONE, null)
                    }
                }
            })
            .start()

        panel.post {
            if (isPanelOpenState && panelView === panel) {
                positionTabIndicator(activeTab, animate = false)
            }
        }

        onPanelOpenChanged(true)

        // Defer all live system/telemetry queries until after the 165ms scale-morph completes
        mainHandler.postDelayed(deferredRefreshRunnable, DEFERRED_REFRESH_DELAY_MS)
    }

    private fun closePanelIfAutoClose() {
        if (closeOrbOnOutsideTap) {
            closePanel()
        }
    }

    fun closePanel(onFinished: (() -> Unit)? = null) {
        if (!isPanelOpenState && !isPanelClosing) {
            onFinished?.invoke()
            return
        }
        val panel = panelView
        if (panel == null || !isPanelAdded) {
            isPanelOpenState = false
            isPanelClosing = false
            onFinished?.invoke()
            return
        }
        mainHandler.removeCallbacks(deferredRefreshRunnable)
        mainHandler.removeCallbacks(hideInlineStatusRunnable)
        tabIndicatorAnimator?.cancel()
        val gen = ++panelAnimGeneration
        isPanelOpenState = false
        isPanelClosing = true
        lastPanelClosedElapsedMs = SystemClock.elapsedRealtime()

        val anchor = ensureOrbController().currentAnchor
        val panelW = panel.width.takeIf { it > 0 } ?: dpToPx(PANEL_WIDTH_DP)
        val lpY = panelParams?.y ?: 0
        val panelH = panel.height.takeIf { it > 0 } ?: dpToPx(420f)
        val slideOffsetPx = if (anchor.isDockedLeft) -dpToPx(MORPH_SLIDE_DP).toFloat() else dpToPx(MORPH_SLIDE_DP).toFloat()
        panel.pivotX = if (anchor.isDockedLeft) 0f else panelW.toFloat()
        panel.pivotY = (anchor.centerYOnScreenPx - lpY).coerceIn(0, panelH).toFloat()

        panel.animate().setListener(null).cancel()
        panel.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        panel.animate()
            .scaleX(MORPH_START_SCALE)
            .scaleY(MORPH_START_SCALE)
            .translationX(slideOffsetPx)
            .alpha(0f)
            .setDuration(MORPH_CLOSE_DURATION_MS)
            .setInterpolator(MORPH_INTERPOLATOR)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (gen == panelAnimGeneration) {
                        panel.setLayerType(View.LAYER_TYPE_NONE, null)
                        panel.translationX = 0f
                        panel.visibility = View.GONE
                        isPanelClosing = false
                        onPanelOpenChanged(false)
                        shieldOrbController?.notifyHostPanelClosed()
                        onFinished?.invoke()
                    }
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (gen == panelAnimGeneration) {
                        panel.setLayerType(View.LAYER_TYPE_NONE, null)
                    }
                }
            })
            .start()
    }

    private fun detachPanelImmediate() {
        mainHandler.removeCallbacks(hideInlineStatusRunnable)
        mainHandler.removeCallbacks(deferredRefreshRunnable)
        mainHandler.removeCallbacks(preInflatePanelRunnable)
        panelAnimGeneration++
        panelView?.animate()?.setListener(null)?.cancel()
        panelView?.setLayerType(View.LAYER_TYPE_NONE, null)
        tabIndicatorAnimator?.cancel()
        tabIndicatorAnimator = null
        val wasOpen = isPanelOpenState
        isPanelOpenState = false
        isPanelClosing = false

        if (!isPanelAdded && panelView == null) return
        panelView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
                // Already detached
            }
        }
        isPanelAdded = false
        lastPanelClosedElapsedMs = SystemClock.elapsedRealtime()
        panelView = null
        panelBackgroundDrawable = null
        panelParams = null
        bodyScrollView = null
        tabBarHost = null
        tabIndicatorView = null
        headerTitleView = null
        headerModeQuickBtn = null
        headerModeHudBtn = null
        inlineStatusCapsuleView = null
        tabButtons.clear()
        tabContainers.clear()
        presetButtons.clear()
        refreshButtons.clear()
        thermalThresholdButtons.clear()
        crosshairStyleButtons.clear()
        crosshairSwatchViews.clear()
        devTweakStatusViews.clear()
        animSpeedButtons.clear()
        refreshLockButtons.clear()
        privateDnsButtons.clear()
        panelFpsValueView = null
        panelTempPowerValueView = null
        panelThermalBadgeView = null
        panelOnePercentLowView = null
        panelStabilityView = null
        panelPeakSpikeView = null
        panelNetValueView = null
        panelHeadroomValueView = null
        fpsPillToggleButton = null
        lockTouchToggleButton = null
        callBlockCycleButton = null
        dndToggleButton = null
        brightnessLabelView = null
        brightnessSeekBar = null
        volumeLabelView = null
        volumeSeekBar = null
        devStatusChipView = null
        devChevronView = null
        devSectionBody = null
        devEnabledContainer = null
        devDisabledContainer = null
        widthValueLabel = null
        widthSeekBar = null
        heightValueLabel = null
        heightSeekBar = null
        scaleValueLabel = null
        scaleSeekBar = null
        opacityValueLabel = null
        opacitySeekBar = null
        netSpeedToggleButton = null
        livePingToggleButton = null
        thermalToggleButton = null
        crosshairToggleButton = null
        crosshairSizeLabel = null
        crosshairSizeSeekBar = null
        crosshairOpacityLabel = null
        crosshairOpacitySeekBar = null
        crosshairOffsetLabel = null
        if (wasOpen) {
            onPanelOpenChanged(false)
        }
    }

    private fun buildHudPanelView(): FrameLayout {
        tabButtons.clear()
        tabContainers.clear()
        presetButtons.clear()
        refreshButtons.clear()
        thermalThresholdButtons.clear()
        crosshairStyleButtons.clear()
        crosshairSwatchViews.clear()
        devTweakStatusViews.clear()
        animSpeedButtons.clear()
        refreshLockButtons.clear()
        privateDnsButtons.clear()

        val radiusPx = dpToPx(24f).toFloat()
        val bgDrawable = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#E0162744"),
                Color.parseColor("#DE0E182D"),
                Color.parseColor("#E01B1433"),
            ),
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setStroke(dpToPx(1.2f), COLOR_PANEL_BORDER)
        }
        panelBackgroundDrawable = bgDrawable

        val frameRoot = FrameLayout(context).apply {
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
                }
            }
            background = bgDrawable
            elevation = dpToPx(6f).toFloat()
            setOnTouchListener { _, event ->
                if (isPanelOpenState && event.action == MotionEvent.ACTION_OUTSIDE) {
                    if (closeOrbOnOutsideTap) {
                        closePanel()
                        true
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dpToPx(14f)
            setPadding(pad, pad, pad, pad)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        // 1. Header Row: "HyperShield HUD" + Inline Status Capsule + [ Quick | HUD ] Switch + Close (✕)
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val titleView = TextView(context).apply {
            text = "HyperShield"
            setTextColor(COLOR_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        headerTitleView = titleView

        val statusCapsule = TextView(context).apply {
            visibility = View.GONE
            alpha = 0f
            scaleX = 0.86f
            scaleY = 0.86f
            gravity = Gravity.CENTER
            setTextColor(COLOR_CYAN)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dpToPx(8f), dpToPx(3f), dpToPx(8f), dpToPx(3f))
            background = roundedChipDrawable(Color.parseColor("#2B2CE5C6"), COLOR_CYAN, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = dpToPx(6f)
            }
        }
        inlineStatusCapsuleView = statusCapsule

        // Segmented Quick | HUD mode switcher right in the header bar
        val modeSwitcher = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            val pad = dpToPx(2f)
            setPadding(pad, pad, pad, pad)
            background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = dpToPx(6f)
            }
        }
        val quickModeBtn = TextView(context).apply {
            text = "Quick"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dpToPx(8f), dpToPx(4f), dpToPx(8f), dpToPx(4f))
            setOnClickListener {
                animatePillTap(this)
                activeOrbMode = ShieldOrbMode.QUICK
                onChangeShieldOrbMode(ShieldOrbMode.QUICK)
                updateHeaderModeToggleUi()
                closePanel {
                    ensureOrbController().openQuickArc()
                }
            }
        }
        val hudModeBtn = TextView(context).apply {
            text = "HUD"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dpToPx(8f), dpToPx(4f), dpToPx(8f), dpToPx(4f))
            setOnClickListener {
                animatePillTap(this)
                activeOrbMode = ShieldOrbMode.HUD
                onChangeShieldOrbMode(ShieldOrbMode.HUD)
                updateHeaderModeToggleUi()
            }
        }
        headerModeQuickBtn = quickModeBtn
        headerModeHudBtn = hudModeBtn
        modeSwitcher.addView(quickModeBtn)
        modeSwitcher.addView(hudModeBtn)
        updateHeaderModeToggleUi()

        val closeButton = TextView(context).apply {
            text = "✕"
            gravity = Gravity.CENTER
            setTextColor(COLOR_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(COLOR_INNER_BG)
                setStroke(dpToPx(1f), COLOR_BORDER)
            }
            val size = dpToPx(30f)
            layoutParams = LinearLayout.LayoutParams(size, size)
            setOnClickListener {
                animatePillTap(this)
                closePanel()
            }
        }
        headerRow.addView(titleView)
        headerRow.addView(statusCapsule)
        headerRow.addView(modeSwitcher)
        headerRow.addView(closeButton)
        root.addView(headerRow)

        root.addView(verticalSpacer(10f))

        // 2. Clean 4-Pill Segmented Tab Bar with Sliding Aqua-Cyan Indicator: [ Quick | Size | Alerts | Aim ]
        val tabBarFrame = FrameLayout(context).apply {
            val pad = dpToPx(3f)
            setPadding(pad, pad, pad, pad)
            background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        tabBarHost = tabBarFrame

        val slidingIndicator = View(context).apply {
            background = roundedChipDrawable(COLOR_CYAN, COLOR_CYAN, 11f)
            layoutParams = FrameLayout.LayoutParams(
                dpToPx(64f),
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.START or Gravity.CENTER_VERTICAL,
            )
        }
        tabIndicatorView = slidingIndicator
        tabBarFrame.addView(slidingIndicator)

        val tabRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val tabItems = listOf(
            SidebarTab.QUICK to "Quick",
            SidebarTab.SIZE to "Size",
            SidebarTab.ALERTS to "Alerts",
            SidebarTab.AIM to "Aim",
        )
        tabItems.forEachIndexed { idx, (tab, label) ->
            val btn = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
                setPadding(dpToPx(4f), dpToPx(7f), dpToPx(4f), dpToPx(7f))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                background = null
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dpToPx(3f)
                }
                setOnClickListener {
                    animatePillTap(this)
                    selectSidebarTab(tab, animate = true)
                }
            }
            tabButtons[tab] = btn
            tabRow.addView(btn)
        }
        tabBarFrame.addView(tabRow)
        root.addView(tabBarFrame)

        root.addView(verticalSpacer(10f))

        // 3. Scrollable Max-Height Body Container hosting the 4 tab pages
        val scroll = MaxHeightScrollView(context, computeMaxBodyHeightPx()).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        bodyScrollView = scroll

        val bodyHost = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        val quickTab = buildQuickTabContent()
        val sizeTab = buildSizeTabContent()
        val alertsTab = buildAlertsTabContent()
        val aimTab = buildAimTabContent()

        tabContainers[SidebarTab.QUICK] = quickTab
        tabContainers[SidebarTab.SIZE] = sizeTab
        tabContainers[SidebarTab.ALERTS] = alertsTab
        tabContainers[SidebarTab.AIM] = aimTab

        bodyHost.addView(quickTab)
        bodyHost.addView(sizeTab)
        bodyHost.addView(alertsTab)
        bodyHost.addView(aimTab)

        scroll.addView(bodyHost)
        root.addView(scroll)
        frameRoot.addView(root)

        selectSidebarTab(activeTab, animate = false)
        return frameRoot
    }

    private fun selectSidebarTab(tab: SidebarTab, animate: Boolean = true) {
        activeTab = tab
        tabButtons.forEach { (t, btn) ->
            val selected = t == tab
            btn.setTextColor(if (selected) COLOR_DARK_ON_ACCENT else COLOR_TEXT_SECONDARY)
        }
        positionTabIndicator(tab, animate = animate)
        tabContainers.forEach { (t, container) ->
            if (t == tab) {
                container.visibility = View.VISIBLE
                if (animate) {
                    container.alpha = 0f
                    container.animate()
                        .alpha(1f)
                        .setDuration(180L)
                        .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f))
                        .start()
                } else {
                    container.alpha = 1f
                }
            } else {
                container.animate().cancel()
                container.visibility = View.GONE
            }
        }
        bodyScrollView?.scrollTo(0, 0)
    }

    private fun positionTabIndicator(tab: SidebarTab, animate: Boolean) {
        val indicator = tabIndicatorView ?: return
        val targetBtn = tabButtons[tab] ?: return
        val host = tabBarHost ?: return
        if (targetBtn.width <= 0 || host.width <= 0) {
            host.post { positionTabIndicator(tab, animate = false) }
            return
        }
        val targetX = targetBtn.x - host.paddingStart
        val targetW = targetBtn.width
        val targetH = targetBtn.height.coerceAtLeast(dpToPx(28f))

        tabIndicatorAnimator?.cancel()
        if (!animate || indicator.width <= 0) {
            indicator.translationX = targetX
            val lp = indicator.layoutParams
            if (lp.width != targetW || lp.height != targetH) {
                lp.width = targetW
                lp.height = targetH
                indicator.layoutParams = lp
            }
            return
        }

        val startX = indicator.translationX
        val startW = indicator.width
        tabIndicatorAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220L
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                indicator.translationX = startX + ((targetX - startX) * f)
                val lp = indicator.layoutParams
                lp.width = (startW + ((targetW - startW) * f)).roundToInt().coerceAtLeast(1)
                lp.height = targetH
                indicator.layoutParams = lp
            }
            start()
        }
    }

    private fun animatePillTap(view: View) {
        view.animate().cancel()
        view.animate()
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setDuration(65L)
            .withEndAction {
                view.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(150L)
                    .setInterpolator(OvershootInterpolator(1.6f))
                    .start()
            }
            .start()
    }

    private fun announceInlineStatus(message: String, accentColor: Int = COLOR_CYAN) {
        val capsule = inlineStatusCapsuleView ?: return
        val title = headerTitleView
        mainHandler.removeCallbacks(hideInlineStatusRunnable)
        capsule.text = message
        capsule.setTextColor(accentColor)
        val tintBg = Color.argb(46, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        capsule.background = roundedChipDrawable(tintBg, accentColor, 14f)
        if (capsule.visibility != View.VISIBLE) {
            capsule.visibility = View.VISIBLE
            capsule.alpha = 0f
            capsule.scaleX = 0.85f
            capsule.scaleY = 0.85f
        }
        title?.text = "HUD"
        capsule.animate().cancel()
        capsule.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(200L)
            .setInterpolator(OvershootInterpolator(1.1f))
            .start()
        mainHandler.postDelayed(hideInlineStatusRunnable, 2_200L)
    }

    private fun retractInlineStatusCapsule() {
        val capsule = inlineStatusCapsuleView ?: return
        val title = headerTitleView
        if (capsule.visibility != View.VISIBLE) return
        capsule.animate().cancel()
        capsule.animate()
            .alpha(0f)
            .scaleX(0.85f)
            .scaleY(0.85f)
            .setDuration(160L)
            .withEndAction {
                capsule.visibility = View.GONE
                title?.text = "HyperShield HUD"
            }
            .start()
    }

    // -------------------------------------------------------------------------
    // TAB 1: QUICK (Live stats, FPS Pill & Lock Touch toggles, DND, Trim RAM, Brightness, Volume)
    // -------------------------------------------------------------------------
    private fun buildQuickTabContent(): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        // Row 1: Primary Hardware & Thermal Strip: FPS/Hz | Temp °C • Power W | Thermal Badge
        val statsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val (fpsCard, fpsValueTv) = buildCompactMetricCard(
            label = "FPS/Hz",
            initialValue = "${latestTelemetry.fps}/${latestTelemetry.refreshHz}Hz",
            valueColor = COLOR_EMERALD,
            valueTextSp = 11.5f,
        )
        val (tempCard, tempPowerValueTv) = buildCompactMetricCard(
            label = "TEMP • PWR",
            initialValue = String.format(Locale.US, "%.1f°C", latestTelemetry.tempC),
            valueColor = COLOR_GOLD,
            valueTextSp = 11f,
        )
        val (thermalCard, thermalBadgeTv) = buildThermalBadgeCard(latestTelemetry.thermalLevel)

        panelFpsValueView = fpsValueTv
        panelTempPowerValueView = tempPowerValueTv
        panelThermalBadgeView = thermalBadgeTv

        fpsCard.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.95f).apply {
            marginEnd = dpToPx(4f)
        }
        tempCard.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.25f).apply {
            marginStart = dpToPx(2f)
            marginEnd = dpToPx(2f)
        }
        thermalCard.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.85f).apply {
            marginStart = dpToPx(4f)
        }
        statsRow.addView(fpsCard)
        statsRow.addView(tempCard)
        statsRow.addView(thermalCard)
        container.addView(statsRow)

        container.addView(verticalSpacer(6f))

        // Row 2: Frame Pacing Diagnostics: 1% Low | Stab % | Peak ms
        val pacingRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val (onePctCard, onePctTv) = buildCompactMetricCard(
            label = "1% LOW",
            initialValue = "${latestTelemetry.onePercentLowFps} FPS",
            valueColor = COLOR_EMERALD,
            valueTextSp = 11.5f,
        )
        val (stabCard, stabTv) = buildCompactMetricCard(
            label = "STAB %",
            initialValue = "${latestTelemetry.frameStabilityPct}%",
            valueColor = COLOR_EMERALD,
            valueTextSp = 11.5f,
        )
        val (peakCard, peakTv) = buildCompactMetricCard(
            label = "PEAK ms",
            initialValue = if (latestTelemetry.peakSpikeMs > 0f) {
                String.format(Locale.US, "%.1f ms", latestTelemetry.peakSpikeMs)
            } else {
                "-- ms"
            },
            valueColor = COLOR_CYAN,
            valueTextSp = 11.5f,
        )
        panelOnePercentLowView = onePctTv
        panelStabilityView = stabTv
        panelPeakSpikeView = peakTv

        onePctCard.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dpToPx(4f)
        }
        stabCard.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dpToPx(2f)
            marginEnd = dpToPx(2f)
        }
        peakCard.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dpToPx(4f)
        }
        pacingRow.addView(onePctCard)
        pacingRow.addView(stabCard)
        pacingRow.addView(peakCard)
        container.addView(pacingRow)

        container.addView(verticalSpacer(6f))

        // Row 3: Compact Net Speed + Thermal Headroom Strip
        val netStrip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(10f), dpToPx(5f), dpToPx(10f), dpToPx(5f))
            background = roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 10f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val netTv = TextView(context).apply {
            text = "NET ${latestTelemetry.netSpeedText}"
            setTextColor(COLOR_CYAN)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val headroomTv = TextView(context).apply {
            text = ""
            setTextColor(COLOR_EMERALD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
            gravity = Gravity.END
            visibility = View.GONE
            setPadding(dpToPx(8f), 0, 0, 0)
        }
        panelNetValueView = netTv
        panelHeadroomValueView = headroomTv
        netStrip.addView(netTv)
        netStrip.addView(headroomTv)
        container.addView(netStrip)

        container.addView(verticalSpacer(8f))

        // 2-column quick toggle pills: FPS Pill ON/OFF & Lock Touch-Through ON/OFF
        val toggleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val fpsPillBtn = buildPillActionButton(
            text = "FPS Pill: ON",
            onClick = {
                val next = !controlStateProvider().isFpsPillVisible
                callbacks?.onToggleFpsPillMidGame(next)
            },
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(4f)
            }
        }
        val lockTouchBtn = buildPillActionButton(
            text = "Lock Touch: OFF",
            onClick = {
                val next = !controlStateProvider().lockHudPosition
                callbacks?.onToggleLockHudPosition(next)
            },
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(4f)
            }
        }
        fpsPillToggleButton = fpsPillBtn
        lockTouchToggleButton = lockTouchBtn
        toggleRow.addView(fpsPillBtn)
        toggleRow.addView(lockTouchBtn)
        container.addView(toggleRow)

        container.addView(verticalSpacer(8f))

        // DND Mode + Trim Background RAM Row
        val actionRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val dndBtn = buildPillActionButton(
            text = "DND: OFF",
            onClick = { handleDndToggle() },
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(4f)
            }
        }
        dndToggleButton = dndBtn
        btnDndInitUi(dndBtn)

        val trimBtn = TextView(context).apply {
            text = "Trim RAM"
            gravity = Gravity.CENTER
            setTextColor(COLOR_DARK_ON_ACCENT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dpToPx(8f), dpToPx(10f), dpToPx(8f), dpToPx(10f))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(COLOR_CYAN, COLOR_BLUE_ACCENT),
            ).apply {
                cornerRadius = dpToPx(12f).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(4f)
            }
            setOnClickListener {
                animatePillTap(this)
                trimBackgroundRam()
            }
        }
        actionRow.addView(dndBtn)
        actionRow.addView(trimBtn)
        container.addView(actionRow)

        container.addView(verticalSpacer(6f))
        val utilityRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val keepOpenBtn = buildPillActionButton(
            text = "Keep Open: ON",
            onClick = {
                val nextCloseOnOutside = !controlStateProvider().closeOrbOnOutsideTap
                closeOrbOnOutsideTap = nextCloseOnOutside
                callbacks?.onToggleCloseOrbOnOutsideTap(nextCloseOnOutside)
                val keepOpen = !nextCloseOnOutside
                announceInlineStatus(
                    if (keepOpen) "Keep Open: ON" else "Close Outside: ON",
                    if (keepOpen) COLOR_CYAN else COLOR_TEXT_SECONDARY,
                )
            },
        )
        keepOpenToggleButton = keepOpenBtn

        if (CallBlockerHelper.isSupported()) {
            keepOpenBtn.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(4f)
            }
            val callBlockBtn = buildPillActionButton(
                text = "Call Block: OFF",
                onClick = {
                    val next = controlStateProvider().callBlockTarget.next()
                    callbacks?.onCycleCallBlockTarget()
                    val accent = when (next) {
                        CallBlockTarget.OFF -> COLOR_TEXT_SECONDARY
                        CallBlockTarget.SIM_1, CallBlockTarget.SIM_2 -> COLOR_AMBER
                        CallBlockTarget.BOTH -> COLOR_RED
                    }
                    announceInlineStatus("Call: ${next.shortLabel}", accent)
                },
            ).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dpToPx(4f)
                }
            }
            callBlockCycleButton = callBlockBtn
            utilityRow.addView(keepOpenBtn)
            utilityRow.addView(callBlockBtn)
        } else {
            keepOpenBtn.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            utilityRow.addView(keepOpenBtn)
        }
        container.addView(utilityRow)

        container.addView(verticalSpacer(10f))

        // Brightness + Media Volume Card
        val slidersCard = buildInnerCard()

        // Brightness Slider (populated asynchronously after open animation finishes)
        val (brightHeader, brightValTv) = buildSliderHeader("Brightness", "--%")
        brightnessLabelView = brightValTv

        val brightSeek = styledSeekBar(
            maxVal = BRIGHTNESS_MAX_RAW - BRIGHTNESS_MIN_RAW,
            initialVal = 128 - BRIGHTNESS_MIN_RAW,
        ).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                private var promptedPermission = false

                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val raw = (progress + BRIGHTNESS_MIN_RAW).coerceIn(BRIGHTNESS_MIN_RAW, BRIGHTNESS_MAX_RAW)
                    val pct = ((raw / 255f) * 100f).roundToInt().coerceIn(4, 100)
                    brightnessLabelView?.text = "$pct%"
                    if (fromUser) {
                        if (Settings.System.canWrite(context)) {
                            applyScreenBrightnessRaw(raw)
                        } else if (!promptedPermission) {
                            promptedPermission = true
                            openWriteSettingsPermission()
                        }
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {
                    promptedPermission = false
                    if (!Settings.System.canWrite(context)) {
                        promptedPermission = true
                        openWriteSettingsPermission()
                    }
                }

                override fun onStopTrackingTouch(sb: SeekBar?) {
                    promptedPermission = false
                }
            })
        }
        brightnessSeekBar = brightSeek

        slidersCard.addView(brightHeader)
        slidersCard.addView(brightSeek)
        slidersCard.addView(verticalSpacer(6f))

        // Media Volume Slider (populated asynchronously after open animation finishes)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val maxVol = 15
        val (volHeader, volValTv) = buildSliderHeader("Media Volume", "--%")
        volumeLabelView = volValTv

        val volSeek = styledSeekBar(maxVal = maxVol, initialVal = 0).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val effectiveMax = (sb?.max ?: maxVol).coerceAtLeast(1)
                    val pct = ((progress.toFloat() / effectiveMax.toFloat()) * 100f).roundToInt()
                    volumeLabelView?.text = "$pct%"
                    if (fromUser) {
                        try {
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0)
                        } catch (_: Exception) {
                            // Ignore audio restriction
                        }
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        }
        volumeSeekBar = volSeek

        slidersCard.addView(volHeader)
        slidersCard.addView(volSeek)
        container.addView(slidersCard)

        container.addView(verticalSpacer(10f))

        // Collapsible / Compact "Dev & Power" Section
        container.addView(buildDevMultiWindowCard())

        return container
    }

    private fun buildDevMultiWindowCard(): LinearLayout {
        val card = buildInnerCard()

        // Collapsible Header Row
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            setOnClickListener {
                isDevSectionExpanded = !isDevSectionExpanded
                applyDevSectionExpandedUi()
            }
        }

        val titleTv = TextView(context).apply {
            text = "Dev & Power"
            setTextColor(COLOR_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val statusChip = TextView(context).apply {
            text = "DEV OFF"
            gravity = Gravity.CENTER
            setTextColor(COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dpToPx(6f), dpToPx(2f), dpToPx(6f), dpToPx(2f))
            background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 7f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = dpToPx(6f)
            }
        }

        val chevronTv = TextView(context).apply {
            text = if (isDevSectionExpanded) "▾" else "▸"
            setTextColor(COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        devStatusChipView = statusChip
        devChevronView = chevronTv
        headerRow.addView(titleTv)
        headerRow.addView(statusChip)
        headerRow.addView(chevronTv)
        card.addView(headerRow)

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        devSectionBody = body

        // Power Tweaks 1-Tap Pill Rows (Anim | Hz | DNS)
        body.addView(verticalSpacer(8f))
        body.addView(
            buildCompactPowerPillRow(
                label = "Anim",
                items = AnimationSpeedOption.entries.map { it to it.shortLabel },
                targetMap = animSpeedButtons,
                onSelect = { opt -> handleAnimationSpeedClick(opt) },
            ),
        )
        body.addView(verticalSpacer(5f))
        body.addView(
            buildCompactPowerPillRow(
                label = "Hz",
                items = RefreshRateLockOption.entries.map { it to it.shortLabel },
                targetMap = refreshLockButtons,
                onSelect = { opt -> handleRefreshRateLockClick(opt) },
            ),
        )
        body.addView(verticalSpacer(5f))
        body.addView(
            buildCompactPowerPillRow(
                label = "DNS",
                items = PrivateDnsPreset.entries.map { it to it.shortLabel },
                targetMap = privateDnsButtons,
                onSelect = { preset -> handlePrivateDnsClick(preset) },
            ),
        )

        // Branch A: Developer Mode ON -> 3 live Multi-Window toggle rows + 1-tap Open Developer Options
        val enabledBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        enabledBox.addView(verticalSpacer(8f))

        DevMultiWindowTweak.entries.forEachIndexed { idx, tweak ->
            val (rowView, pillTv) = buildDevToggleRow(tweak)
            devTweakStatusViews[tweak] = pillTv
            enabledBox.addView(rowView)
            if (idx < DevMultiWindowTweak.entries.lastIndex) {
                enabledBox.addView(verticalSpacer(5f))
            }
        }

        enabledBox.addView(verticalSpacer(7f))

        val openDevOptionsBtn = buildPillActionButton(
            text = "Open Developer Options",
            onClick = {
                closePanelIfAutoClose()
                DeveloperTweaksHelper.openDeveloperOptions(context)
            },
        ).apply {
            setTextColor(COLOR_CYAN)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dpToPx(8f), dpToPx(8f), dpToPx(8f), dpToPx(8f))
            background = roundedChipDrawable(COLOR_INNER_BG, COLOR_CYAN_BORDER, 10f)
        }
        enabledBox.addView(openDevOptionsBtn)
        devEnabledContainer = enabledBox

        // Branch B: Developer Mode OFF -> Single 1-tap Enable Developer Mode button
        val disabledBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        disabledBox.addView(verticalSpacer(8f))

        val enableDevBtn = buildPillActionButton(
            text = "Enable Developer Mode (Open Settings)",
            onClick = {
                closePanelIfAutoClose()
                DeveloperTweaksHelper.openEnableDeveloperModeSettings(context)
            },
        ).apply {
            setTextColor(COLOR_AMBER)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(dpToPx(8f), dpToPx(9f), dpToPx(8f), dpToPx(9f))
            background = roundedChipDrawable(Color.parseColor("#24F59E0B"), COLOR_AMBER, 10f)
        }
        disabledBox.addView(enableDevBtn)
        devDisabledContainer = disabledBox

        body.addView(enabledBox)
        body.addView(disabledBox)
        card.addView(body)

        applyDevSectionExpandedUi()
        return card
    }

    private fun <T> buildCompactPowerPillRow(
        label: String,
        items: List<Pair<T, String>>,
        targetMap: MutableMap<T, TextView>,
        onSelect: (T) -> Unit,
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(7f), dpToPx(5f), dpToPx(7f), dpToPx(5f))
            background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 10f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        val labelTv = TextView(context).apply {
            text = "$label:"
            setTextColor(COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(dpToPx(36f), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dpToPx(4f)
            }
        }
        row.addView(labelTv)

        val pillsHost = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        items.forEachIndexed { idx, (key, chipLabel) ->
            val pill = TextView(context).apply {
                text = chipLabel
                gravity = Gravity.CENTER
                setTextColor(COLOR_TEXT_SECONDARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (items.size >= 4) 9f else 9.5f)
                setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
                setPadding(dpToPx(3f), dpToPx(5f), dpToPx(3f), dpToPx(5f))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                background = roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 7f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dpToPx(3f)
                }
                setOnClickListener {
                    animatePillTap(this)
                    onSelect(key)
                }
            }
            targetMap[key] = pill
            pillsHost.addView(pill)
        }

        row.addView(pillsHost)
        return row
    }

    private fun buildDevToggleRow(tweak: DevMultiWindowTweak): Pair<LinearLayout, TextView> {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(8f), dpToPx(7f), dpToPx(8f), dpToPx(7f))
            background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 10f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            setOnClickListener {
                animatePillTap(this)
                handleDevTweakToggleClick(tweak)
            }
        }

        val labelTv = TextView(context).apply {
            text = tweak.label
            setTextColor(COLOR_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(6f)
            }
        }

        val statusPill = TextView(context).apply {
            text = "OFF"
            gravity = Gravity.CENTER
            setTextColor(COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dpToPx(7f), dpToPx(2.5f), dpToPx(7f), dpToPx(2.5f))
            background = roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 7f)
        }

        row.addView(labelTv)
        row.addView(statusPill)
        return row to statusPill
    }

    private fun applyDevSectionExpandedUi() {
        devSectionBody?.visibility = if (isDevSectionExpanded) View.VISIBLE else View.GONE
        devChevronView?.text = if (isDevSectionExpanded) "▾" else "▸"
    }

    private fun btnDndInitUi(btn: TextView) {
        btn.text = "DND: OFF"
        btn.setTextColor(COLOR_TEXT_PRIMARY)
        btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
    }

    private fun scheduleBackgroundPanelStateRefresh() {
        try {
            devTweaksExecutor.execute {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val hasDndAccess = nm?.isNotificationPolicyAccessGranted == true
                val isDndOn = hasDndAccess && nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

                val brightRaw = readCurrentBrightnessRaw()
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val maxVol = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
                val curVol = (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0).coerceIn(0, maxVol)

                val isDevModeOn = DeveloperTweaksHelper.isDeveloperModeEnabled(context)
                val hasDirect = DeveloperTweaksHelper.hasWriteSecureSettings(context)
                val isShizukuOn = DeveloperTweaksHelper.isShizukuConnected()
                val activeAnim = DeveloperTweaksHelper.getCurrentAnimationSpeed(context)
                val activeHzLock = DeveloperTweaksHelper.getCurrentRefreshRateLock(context)
                val activeDns = DeveloperTweaksHelper.getCurrentPrivateDnsPreset(context)
                val tweakStates = if (isDevModeOn) {
                    DevMultiWindowTweak.entries.associateWith { DeveloperTweaksHelper.isTweakEnabled(context, it) }
                } else {
                    emptyMap()
                }

                mainHandler.post {
                    if (!isPanelOpenState) return@post
                    applyDndButtonState(hasDndAccess, isDndOn)

                    val brightPct = ((brightRaw / 255f) * 100f).roundToInt().coerceIn(4, 100)
                    brightnessLabelView?.text = "$brightPct%"
                    brightnessSeekBar?.progress = (brightRaw - BRIGHTNESS_MIN_RAW)
                        .coerceIn(0, BRIGHTNESS_MAX_RAW - BRIGHTNESS_MIN_RAW)

                    val volPct = ((curVol.toFloat() / maxVol.toFloat()) * 100f).roundToInt()
                    volumeLabelView?.text = "$volPct%"
                    volumeSeekBar?.max = maxVol
                    volumeSeekBar?.progress = curVol

                    applyDevMultiWindowSnapshot(
                        isDevModeOn = isDevModeOn,
                        hasDirect = hasDirect,
                        isShizukuOn = isShizukuOn,
                        activeAnim = activeAnim,
                        activeHzLock = activeHzLock,
                        activeDns = activeDns,
                        tweakStates = tweakStates,
                    )
                }
            }
        } catch (_: Exception) {
            // Executor shut down
        }
    }

    private fun refreshDevMultiWindowUi() {
        if (!isPanelAdded) return
        val isDevModeOn = DeveloperTweaksHelper.isDeveloperModeEnabled(context)
        val hasDirect = DeveloperTweaksHelper.hasWriteSecureSettings(context)
        val isShizukuOn = DeveloperTweaksHelper.isShizukuConnected()
        val activeAnim = DeveloperTweaksHelper.getCurrentAnimationSpeed(context)
        val activeHzLock = DeveloperTweaksHelper.getCurrentRefreshRateLock(context)
        val activeDns = DeveloperTweaksHelper.getCurrentPrivateDnsPreset(context)
        applyDevMultiWindowSnapshot(
            isDevModeOn = isDevModeOn,
            hasDirect = hasDirect,
            isShizukuOn = isShizukuOn,
            activeAnim = activeAnim,
            activeHzLock = activeHzLock,
            activeDns = activeDns,
            tweakStates = if (isDevModeOn) {
                DevMultiWindowTweak.entries.associateWith { DeveloperTweaksHelper.isTweakEnabled(context, it) }
            } else {
                emptyMap()
            },
        )
    }

    private fun applyDevMultiWindowSnapshot(
        isDevModeOn: Boolean,
        hasDirect: Boolean,
        isShizukuOn: Boolean,
        activeAnim: AnimationSpeedOption?,
        activeHzLock: RefreshRateLockOption,
        activeDns: PrivateDnsPreset,
        tweakStates: Map<DevMultiWindowTweak, Boolean>,
    ) {
        devStatusChipView?.let { chip ->
            when {
                hasDirect -> {
                    chip.text = "DIRECT"
                    chip.setTextColor(COLOR_EMERALD)
                    chip.background = roundedChipDrawable(Color.parseColor("#2410B981"), COLOR_EMERALD, 7f)
                }
                isShizukuOn -> {
                    chip.text = "SHIZUKU"
                    chip.setTextColor(COLOR_EMERALD)
                    chip.background = roundedChipDrawable(Color.parseColor("#2410B981"), COLOR_EMERALD, 7f)
                }
                isDevModeOn -> {
                    chip.text = "DEV ON"
                    chip.setTextColor(COLOR_CYAN)
                    chip.background = roundedChipDrawable(Color.parseColor("#2400E5FF"), COLOR_CYAN, 7f)
                }
                else -> {
                    chip.text = "DEV OFF"
                    chip.setTextColor(COLOR_AMBER)
                    chip.background = roundedChipDrawable(Color.parseColor("#24F59E0B"), COLOR_AMBER, 7f)
                }
            }
        }

        animSpeedButtons.forEach { (option, pill) ->
            val selected = option == activeAnim
            pill.setTextColor(if (selected) COLOR_DARK_ON_ACCENT else COLOR_TEXT_SECONDARY)
            pill.background = if (selected) {
                roundedChipDrawable(COLOR_CYAN, COLOR_CYAN, 7f)
            } else {
                roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 7f)
            }
        }

        refreshLockButtons.forEach { (option, pill) ->
            val selected = option == activeHzLock
            pill.setTextColor(if (selected) COLOR_DARK_ON_ACCENT else COLOR_TEXT_SECONDARY)
            pill.background = if (selected) {
                roundedChipDrawable(COLOR_EMERALD, COLOR_EMERALD, 7f)
            } else {
                roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 7f)
            }
        }

        privateDnsButtons.forEach { (preset, pill) ->
            val selected = preset == activeDns
            pill.setTextColor(if (selected) COLOR_DARK_ON_ACCENT else COLOR_TEXT_SECONDARY)
            pill.background = if (selected) {
                roundedChipDrawable(COLOR_CYAN, COLOR_CYAN, 7f)
            } else {
                roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 7f)
            }
        }

        if (isDevModeOn) {
            devEnabledContainer?.visibility = View.VISIBLE
            devDisabledContainer?.visibility = View.GONE
            devTweakStatusViews.forEach { (tweak, pill) ->
                val enabled = tweakStates[tweak] == true
                if (enabled) {
                    pill.text = "ON"
                    pill.setTextColor(COLOR_DARK_ON_ACCENT)
                    pill.background = roundedChipDrawable(COLOR_EMERALD, COLOR_EMERALD, 7f)
                } else {
                    pill.text = "OFF"
                    pill.setTextColor(COLOR_TEXT_SECONDARY)
                    pill.background = roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 7f)
                }
            }
        } else {
            devEnabledContainer?.visibility = View.GONE
            devDisabledContainer?.visibility = View.VISIBLE
        }
        applyDevSectionExpandedUi()
    }

    private fun handleAnimationSpeedClick(option: AnimationSpeedOption) {
        if (DeveloperTweaksHelper.hasWriteSecureSettings(context)) {
            val result = DeveloperTweaksHelper.applyAnimationSpeed(context, option)
            refreshDevMultiWindowUi()
            if (result.outcome == PowerTweakApplyOutcome.NEEDS_FALLBACK_SETTINGS) {
                closePanelIfAutoClose()
                DeveloperTweaksHelper.openDeveloperOptions(context)
            } else {
                announceInlineStatus("Anim: ${option.label}", COLOR_CYAN)
            }
            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            return
        }

        if (DeveloperTweaksHelper.isShizukuConnected()) {
            try {
                devTweaksExecutor.execute {
                    val result = DeveloperTweaksHelper.applyAnimationSpeed(context, option)
                    mainHandler.post {
                        refreshDevMultiWindowUi()
                        if (result.outcome == PowerTweakApplyOutcome.NEEDS_FALLBACK_SETTINGS) {
                            closePanelIfAutoClose()
                            DeveloperTweaksHelper.openDeveloperOptions(context)
                        } else {
                            announceInlineStatus("Anim: ${option.label}", COLOR_CYAN)
                        }
                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Exception) {
                refreshDevMultiWindowUi()
            }
            return
        }

        closePanelIfAutoClose()
        DeveloperTweaksHelper.openDeveloperOptions(context)
        Toast.makeText(
            context,
            "1-time Shizuku or ADB grant in Settings unlocks direct Animation Speed switching",
            Toast.LENGTH_LONG,
        ).show()
    }

    private fun handleRefreshRateLockClick(option: RefreshRateLockOption) {
        if (DeveloperTweaksHelper.hasWriteSystemSettings(context)) {
            val result = DeveloperTweaksHelper.applyRefreshRateLock(context, option)
            refreshDevMultiWindowUi()
            if (result.outcome == PowerTweakApplyOutcome.NEEDS_FALLBACK_SETTINGS) {
                closePanelIfAutoClose()
                DeveloperTweaksHelper.openRefreshRateFallbackSettings(context)
            } else {
                announceInlineStatus("Hz: ${option.label}", COLOR_EMERALD)
            }
            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            return
        }

        if (DeveloperTweaksHelper.isShizukuConnected()) {
            try {
                devTweaksExecutor.execute {
                    val result = DeveloperTweaksHelper.applyRefreshRateLock(context, option)
                    mainHandler.post {
                        refreshDevMultiWindowUi()
                        if (result.outcome == PowerTweakApplyOutcome.NEEDS_FALLBACK_SETTINGS) {
                            closePanelIfAutoClose()
                            DeveloperTweaksHelper.openRefreshRateFallbackSettings(context)
                        } else {
                            announceInlineStatus("Hz: ${option.label}", COLOR_EMERALD)
                        }
                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Exception) {
                refreshDevMultiWindowUi()
            }
            return
        }

        closePanelIfAutoClose()
        DeveloperTweaksHelper.openRefreshRateFallbackSettings(context)
        Toast.makeText(
            context,
            "Allow 'Modify system settings' or connect Shizuku for 1-tap Refresh Rate Lock",
            Toast.LENGTH_LONG,
        ).show()
    }

    private fun handlePrivateDnsClick(preset: PrivateDnsPreset) {
        val savedCustomDns = controlStateProvider().customPrivateDns
        if (preset == PrivateDnsPreset.CUSTOM &&
            DeveloperTweaksHelper.sanitizePrivateDnsHostname(savedCustomDns) == null
        ) {
            Toast.makeText(
                context,
                "Set Custom DNS in HyperShield Settings first",
                Toast.LENGTH_SHORT,
            ).show()
            return
        }

        if (DeveloperTweaksHelper.hasWriteSecureSettings(context)) {
            val result = DeveloperTweaksHelper.applyPrivateDns(context, preset, savedCustomDns)
            refreshDevMultiWindowUi()
            if (result.outcome == PowerTweakApplyOutcome.NEEDS_FALLBACK_SETTINGS) {
                closePanelIfAutoClose()
                DeveloperTweaksHelper.openPrivateDnsSettings(context)
            } else if (result.isSuccess) {
                announceInlineStatus("DNS: ${preset.shortLabel}", COLOR_CYAN)
            }
            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            return
        }

        if (DeveloperTweaksHelper.isShizukuConnected()) {
            try {
                devTweaksExecutor.execute {
                    val result = DeveloperTweaksHelper.applyPrivateDns(context, preset, savedCustomDns)
                    mainHandler.post {
                        refreshDevMultiWindowUi()
                        if (result.outcome == PowerTweakApplyOutcome.NEEDS_FALLBACK_SETTINGS) {
                            closePanelIfAutoClose()
                            DeveloperTweaksHelper.openPrivateDnsSettings(context)
                        } else if (result.isSuccess) {
                            announceInlineStatus("DNS: ${preset.shortLabel}", COLOR_CYAN)
                        }
                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Exception) {
                refreshDevMultiWindowUi()
            }
            return
        }

        closePanelIfAutoClose()
        DeveloperTweaksHelper.openPrivateDnsSettings(context)
        Toast.makeText(
            context,
            "1-time Shizuku or ADB grant in Settings unlocks direct 1-tap Private DNS switching",
            Toast.LENGTH_LONG,
        ).show()
    }

    private fun handleDevTweakToggleClick(tweak: DevMultiWindowTweak) {
        val targetEnable = !DeveloperTweaksHelper.isTweakEnabled(context, tweak)
        val stateLabel = if (targetEnable) "ON" else "OFF"

        // Priority 1 (Instant & Permanent — works even with Shizuku OFF)
        if (DeveloperTweaksHelper.hasWriteSecureSettings(context)) {
            val ok = DeveloperTweaksHelper.setTweakDirectly(context, tweak, targetEnable)
            refreshDevMultiWindowUi()
            val msg = if (ok) {
                "${tweak.label}: $stateLabel"
            } else {
                "Unable to toggle ${tweak.label} directly"
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            return
        }

        // Priority 2 (Shizuku running & authorized — permanently grant WRITE_SECURE_SETTINGS + toggle)
        if (DeveloperTweaksHelper.isShizukuConnected()) {
            devTweakStatusViews[tweak]?.apply {
                text = "..."
                setTextColor(COLOR_CYAN)
                background = roundedChipDrawable(COLOR_CARD_BG, COLOR_CYAN_BORDER, 7f)
            }
            try {
                devTweaksExecutor.execute {
                    val result = DeveloperTweaksHelper.setTweakViaShizukuAndUnlockDirect(
                        context = context,
                        tweak = tweak,
                        enable = targetEnable,
                    )
                    mainHandler.post {
                        refreshDevMultiWindowUi()
                        val msg = when {
                            result.success && result.newlyUnlockedPermanentDirect ->
                                "${tweak.label}: $stateLabel (Direct Unlocked!)"
                            result.success ->
                                "${tweak.label}: $stateLabel"
                            else ->
                                "Unable to toggle ${tweak.label} via Shizuku"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Exception) {
                refreshDevMultiWindowUi()
            }
            return
        }

        // Priority 3 (Neither granted — open Developer Options with helpful 1-time grant hint)
        closePanelIfAutoClose()
        DeveloperTweaksHelper.openDeveloperOptions(context)
        Toast.makeText(
            context,
            "1-time Shizuku or ADB grant in Settings unlocks direct 1-tap toggling",
            Toast.LENGTH_LONG,
        ).show()
    }

    // -------------------------------------------------------------------------
    // TAB 2: SIZE (Presets: Mini Pill | Medium | Large + 4 live sliders)
    // -------------------------------------------------------------------------
    private fun buildSizeTabContent(): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        // Preset selector row
        val presetLabel = TextView(context).apply {
            text = "Overlay Preset"
            setTextColor(COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        container.addView(presetLabel)
        container.addView(verticalSpacer(6f))

        val presetRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        FpsOverlayPreset.entries.forEachIndexed { idx, preset ->
            val btn = TextView(context).apply {
                text = preset.label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
                setPadding(dpToPx(6f), dpToPx(9f), dpToPx(6f), dpToPx(9f))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dpToPx(6f)
                }
                setOnClickListener {
                    animatePillTap(this)
                    callbacks?.onSelectPreset(preset)
                }
            }
            presetButtons[preset] = btn
            presetRow.addView(btn)
        }
        container.addView(presetRow)
        container.addView(verticalSpacer(10f))

        // 4 Live Sliders Card
        val slidersCard = buildInnerCard()
        val cur = controlStateProvider()

        fun currentSliderTuple(): Tuple4<Int, Int, Float, Float> {
            val w = (widthSeekBar?.progress ?: (cur.widthDp - HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP)) +
                HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP
            val h = (heightSeekBar?.progress ?: (cur.heightDp - HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP)) +
                HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP
            val s = ((scaleSeekBar?.progress ?: ((cur.scale * 100f).roundToInt() - 70)) + 70) / 100f
            val o = ((opacitySeekBar?.progress ?: ((cur.opacity * 100f).roundToInt() - 40)) + 40) / 100f
            return Tuple4(w, h, s, o)
        }

        // 1. Overlay Width (130..300dp)
        val (wHeader, wVal) = buildSliderHeader("Overlay Width", "${cur.widthDp} dp")
        widthValueLabel = wVal
        val wSeek = styledSeekBar(
            maxVal = HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP - HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
            initialVal = cur.widthDp - HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
        ).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val widthDp = progress + HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP
                    widthValueLabel?.text = "$widthDp dp"
                    if (fromUser && !isSyncingSliders) {
                        val (w, h, s, o) = currentSliderTuple()
                        callbacks?.onPreviewSizeAppearance(w, h, s, o)
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val widthDp = (sb?.progress ?: 0) + HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP
                    callbacks?.onCommitWidthDp(widthDp)
                }
            })
        }
        widthSeekBar = wSeek
        slidersCard.addView(wHeader)
        slidersCard.addView(wSeek)
        slidersCard.addView(verticalSpacer(6f))

        // 2. Overlay Height (56..180dp)
        val (hHeader, hVal) = buildSliderHeader("Overlay Height", "${cur.heightDp} dp")
        heightValueLabel = hVal
        val hSeek = styledSeekBar(
            maxVal = HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP - HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
            initialVal = cur.heightDp - HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
        ).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val heightDp = progress + HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP
                    heightValueLabel?.text = "$heightDp dp"
                    if (fromUser && !isSyncingSliders) {
                        val (w, h, s, o) = currentSliderTuple()
                        callbacks?.onPreviewSizeAppearance(w, h, s, o)
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val heightDp = (sb?.progress ?: 0) + HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP
                    callbacks?.onCommitHeightDp(heightDp)
                }
            })
        }
        heightSeekBar = hSeek
        slidersCard.addView(hHeader)
        slidersCard.addView(hSeek)
        slidersCard.addView(verticalSpacer(6f))

        // 3. Text Scale (70..135%)
        val initScalePct = (cur.scale * 100f).roundToInt().coerceIn(70, 135)
        val (sHeader, sVal) = buildSliderHeader("Text Scale", "$initScalePct%")
        scaleValueLabel = sVal
        val sSeek = styledSeekBar(maxVal = 135 - 70, initialVal = initScalePct - 70).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val pct = progress + 70
                    scaleValueLabel?.text = "$pct%"
                    if (fromUser && !isSyncingSliders) {
                        val (w, h, s, o) = currentSliderTuple()
                        callbacks?.onPreviewSizeAppearance(w, h, s, o)
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val scale = ((sb?.progress ?: 30) + 70) / 100f
                    callbacks?.onCommitScale(scale)
                }
            })
        }
        scaleSeekBar = sSeek
        slidersCard.addView(sHeader)
        slidersCard.addView(sSeek)
        slidersCard.addView(verticalSpacer(6f))

        // 4. Overlay Opacity (40..100%)
        val initOpacityPct = (cur.opacity * 100f).roundToInt().coerceIn(40, 100)
        val (oHeader, oVal) = buildSliderHeader("Overlay Opacity", "$initOpacityPct%")
        opacityValueLabel = oVal
        val oSeek = styledSeekBar(maxVal = 100 - 40, initialVal = initOpacityPct - 40).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val pct = progress + 40
                    opacityValueLabel?.text = "$pct%"
                    if (fromUser && !isSyncingSliders) {
                        val (w, h, s, o) = currentSliderTuple()
                        callbacks?.onPreviewSizeAppearance(w, h, s, o)
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val opacity = ((sb?.progress ?: 48) + 40) / 100f
                    callbacks?.onCommitOpacity(opacity)
                }
            })
        }
        opacitySeekBar = oSeek
        slidersCard.addView(oHeader)
        slidersCard.addView(oSeek)

        container.addView(slidersCard)
        return container
    }

    // -------------------------------------------------------------------------
    // TAB 3: ALERTS (Show Live Net Speed, Refresh Rate 0.5s/1s/2s, Thermal Alert + 42/44/46°C)
    // -------------------------------------------------------------------------
    private fun buildAlertsTabContent(): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        // Net Speed Toggle Button
        val netBtn = buildPillActionButton(
            text = "Show Live Net Speed: OFF",
            onClick = {
                val next = !controlStateProvider().showLiveNetSpeed
                callbacks?.onToggleShowLiveNetSpeed(next)
            },
        )
        netSpeedToggleButton = netBtn
        container.addView(netBtn)

        container.addView(verticalSpacer(8f))

        // Real Live Ping (ms) Toggle Button
        val pingBtn = buildPillActionButton(
            text = "Show Live Ping (ms): OFF",
            onClick = {
                val next = !controlStateProvider().showLivePing
                callbacks?.onToggleShowLivePing(next)
            },
        )
        livePingToggleButton = pingBtn
        container.addView(pingBtn)

        container.addView(verticalSpacer(10f))

        // Refresh Rate Card (0.5s | 1s | 2s)
        val refreshCard = buildInnerCard()
        refreshCard.addView(
            TextView(context).apply {
                text = "Telemetry Refresh Rate"
                setTextColor(COLOR_TEXT_PRIMARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            },
        )
        refreshCard.addView(verticalSpacer(8f))

        val refreshRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        HyperShieldSettingsState.TELEMETRY_REFRESH_OPTIONS_MS.forEachIndexed { idx, intervalMs ->
            val label = when (intervalMs) {
                500L -> "0.5s"
                1_000L -> "1s"
                else -> "2s"
            }
            val btn = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                setPadding(dpToPx(8f), dpToPx(8f), dpToPx(8f), dpToPx(8f))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dpToPx(6f)
                }
                setOnClickListener {
                    animatePillTap(this)
                    callbacks?.onSelectTelemetryRefreshMs(intervalMs)
                }
            }
            refreshButtons[intervalMs] = btn
            refreshRow.addView(btn)
        }
        refreshCard.addView(refreshRow)
        container.addView(refreshCard)

        container.addView(verticalSpacer(10f))

        // Thermal Alert Toggle + Threshold Card (42°C | 44°C | 46°C)
        val thermalCard = buildInnerCard()
        val thermalBtn = buildPillActionButton(
            text = "Thermal Alert: OFF",
            onClick = {
                val next = !controlStateProvider().thermalAlertEnabled
                callbacks?.onToggleThermalAlert(next)
            },
        )
        thermalToggleButton = thermalBtn
        thermalCard.addView(thermalBtn)

        thermalCard.addView(verticalSpacer(8f))
        thermalCard.addView(
            TextView(context).apply {
                text = "Alert Threshold (Red Border + Vibe)"
                setTextColor(COLOR_TEXT_SECONDARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            },
        )
        thermalCard.addView(verticalSpacer(6f))

        val threshRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        HyperShieldSettingsState.THERMAL_THRESHOLD_OPTIONS_C.forEachIndexed { idx, tempC ->
            val btn = TextView(context).apply {
                text = "$tempC°C"
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                setPadding(dpToPx(8f), dpToPx(8f), dpToPx(8f), dpToPx(8f))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dpToPx(6f)
                }
                setOnClickListener {
                    animatePillTap(this)
                    callbacks?.onSelectThermalThresholdC(tempC)
                }
            }
            thermalThresholdButtons[tempC] = btn
            threshRow.addView(btn)
        }
        thermalCard.addView(threshRow)
        container.addView(thermalCard)

        return container
    }

    // -------------------------------------------------------------------------
    // TAB 4: AIM (Touch-Through Floating Gaming Crosshair Studio)
    // -------------------------------------------------------------------------
    private fun buildAimTabContent(): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val cur = controlStateProvider()

        // Crosshair Master ON/OFF Toggle
        val toggleBtn = buildPillActionButton(
            text = "Crosshair: OFF",
            onClick = {
                val next = !controlStateProvider().crosshairEnabled
                callbacks?.onToggleCrosshair(next)
            },
        )
        crosshairToggleButton = toggleBtn
        container.addView(toggleBtn)

        container.addView(verticalSpacer(10f))

        // Style & Color Card
        val styleCard = buildInnerCard()
        styleCard.addView(
            TextView(context).apply {
                text = "Reticle Style"
                setTextColor(COLOR_TEXT_SECONDARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            },
        )
        styleCard.addView(verticalSpacer(6f))

        val styleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        CrosshairStyle.entries.forEachIndexed { idx, style ->
            val btn = TextView(context).apply {
                text = style.label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
                setPadding(dpToPx(4f), dpToPx(8f), dpToPx(4f), dpToPx(8f))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dpToPx(5f)
                }
                setOnClickListener {
                    animatePillTap(this)
                    callbacks?.onSelectCrosshairStyle(style)
                }
            }
            crosshairStyleButtons[style] = btn
            styleRow.addView(btn)
        }
        styleCard.addView(styleRow)
        styleCard.addView(verticalSpacer(10f))

        styleCard.addView(
            TextView(context).apply {
                text = "Reticle Color"
                setTextColor(COLOR_TEXT_SECONDARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            },
        )
        styleCard.addView(verticalSpacer(8f))

        val swatchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val swatchSizePx = dpToPx(26f)
        HyperShieldSettingsState.CROSSHAIR_COLOR_SWATCHES.forEachIndexed { idx, swatchColor ->
            val wrapper = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, dpToPx(34f), 1f).apply {
                    if (idx > 0) marginStart = dpToPx(2f)
                }
                setOnClickListener {
                    animatePillTap(this)
                    callbacks?.onSelectCrosshairColor(swatchColor)
                }
            }
            val circle = View(context).apply {
                layoutParams = FrameLayout.LayoutParams(swatchSizePx, swatchSizePx, Gravity.CENTER)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(swatchColor)
                    setStroke(dpToPx(1f), COLOR_BORDER)
                }
            }
            crosshairSwatchViews[swatchColor] = circle
            wrapper.addView(circle)
            swatchRow.addView(wrapper)
        }
        styleCard.addView(swatchRow)
        container.addView(styleCard)

        container.addView(verticalSpacer(10f))

        // Size & Opacity Sliders Card
        val slidersCard = buildInnerCard()

        fun currentAimPair(): Pair<Int, Float> {
            val sizeDp = (crosshairSizeSeekBar?.progress
                ?: (cur.crosshairSizeDp - HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP)) +
                HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP
            val opacity = ((crosshairOpacitySeekBar?.progress
                ?: ((cur.crosshairOpacity * 100f).roundToInt() - 30)) + 30) / 100f
            return sizeDp to opacity
        }

        val (sizeHeader, sizeVal) = buildSliderHeader("Crosshair Size", "${cur.crosshairSizeDp} dp")
        crosshairSizeLabel = sizeVal
        val sizeSeek = styledSeekBar(
            maxVal = HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP - HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
            initialVal = cur.crosshairSizeDp - HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
        ).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val sizeDp = progress + HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP
                    crosshairSizeLabel?.text = "$sizeDp dp"
                    if (fromUser && !isSyncingSliders) {
                        val (s, o) = currentAimPair()
                        callbacks?.onPreviewCrosshairAppearance(s, o)
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val sizeDp = (sb?.progress ?: 0) + HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP
                    callbacks?.onCommitCrosshairSizeDp(sizeDp)
                }
            })
        }
        crosshairSizeSeekBar = sizeSeek
        slidersCard.addView(sizeHeader)
        slidersCard.addView(sizeSeek)
        slidersCard.addView(verticalSpacer(6f))

        val initOpPct = (cur.crosshairOpacity * 100f).roundToInt().coerceIn(30, 100)
        val (opHeader, opVal) = buildSliderHeader("Crosshair Opacity", "$initOpPct%")
        crosshairOpacityLabel = opVal
        val opSeek = styledSeekBar(
            maxVal = 100 - 30,
            initialVal = initOpPct - 30,
        ).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val pct = progress + 30
                    crosshairOpacityLabel?.text = "$pct%"
                    if (fromUser && !isSyncingSliders) {
                        val (s, o) = currentAimPair()
                        callbacks?.onPreviewCrosshairAppearance(s, o)
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val opacity = ((sb?.progress ?: 55) + 30) / 100f
                    callbacks?.onCommitCrosshairOpacity(opacity)
                }
            })
        }
        crosshairOpacitySeekBar = opSeek
        slidersCard.addView(opHeader)
        slidersCard.addView(opSeek)
        container.addView(slidersCard)

        container.addView(verticalSpacer(10f))

        // Fine Position D-Pad Card (±2px nudges + Center Reset)
        val dpadCard = buildInnerCard()
        val (posHeader, posVal) = buildSliderHeader(
            "Fine Position (±2px)",
            "X ${cur.crosshairOffsetX}px • Y ${cur.crosshairOffsetY}px",
        )
        crosshairOffsetLabel = posVal
        dpadCard.addView(posHeader)
        dpadCard.addView(verticalSpacer(8f))

        fun buildDpadButton(label: String, isAccent: Boolean = false, onClick: () -> Unit): TextView =
            TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(if (isAccent) COLOR_CYAN else COLOR_TEXT_PRIMARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isAccent) 11f else 14f)
                setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
                setPadding(dpToPx(6f), dpToPx(8f), dpToPx(6f), dpToPx(8f))
                background = roundedChipDrawable(
                    COLOR_INNER_BG,
                    if (isAccent) COLOR_CYAN_BORDER else COLOR_BORDER,
                    10f,
                )
                setOnClickListener {
                    animatePillTap(this)
                    onClick()
                }
            }

        // Row 1: Up button centered
        val upRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        upRow.addView(
            buildDpadButton("↑") { callbacks?.onNudgeCrosshairOffset(0, -2) }.apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(74f), LinearLayout.LayoutParams.WRAP_CONTENT)
            },
        )
        dpadCard.addView(upRow)
        dpadCard.addView(verticalSpacer(5f))

        // Row 2: Left | Center Reset | Right
        val midRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        midRow.addView(
            buildDpadButton("←") { callbacks?.onNudgeCrosshairOffset(-2, 0) }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dpToPx(5f)
                }
            },
        )
        midRow.addView(
            buildDpadButton("Center", isAccent = true) { callbacks?.onResetCrosshairOffset() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f)
            },
        )
        midRow.addView(
            buildDpadButton("→") { callbacks?.onNudgeCrosshairOffset(2, 0) }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dpToPx(5f)
                }
            },
        )
        dpadCard.addView(midRow)
        dpadCard.addView(verticalSpacer(5f))

        // Row 3: Down button centered
        val downRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        downRow.addView(
            buildDpadButton("↓") { callbacks?.onNudgeCrosshairOffset(0, 2) }.apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(74f), LinearLayout.LayoutParams.WRAP_CONTENT)
            },
        )
        dpadCard.addView(downRow)

        container.addView(dpadCard)
        return container
    }

    // -------------------------------------------------------------------------
    // Reusable View Helpers
    // -------------------------------------------------------------------------
    private fun buildCompactMetricCard(
        label: String,
        initialValue: String,
        valueColor: Int,
        valueTextSp: Float = 12.5f,
    ): Pair<LinearLayout, TextView> {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dpToPx(5f), dpToPx(7f), dpToPx(5f), dpToPx(7f))
            background = roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 12f)
        }
        val labelTv = TextView(context).apply {
            text = label
            setTextColor(COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
        }
        val valueTv = TextView(context).apply {
            text = initialValue
            setTextColor(valueColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, valueTextSp)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        card.addView(labelTv)
        card.addView(verticalSpacer(3f))
        card.addView(valueTv)
        return card to valueTv
    }

    private fun buildThermalBadgeCard(
        initialLevel: HudThermalLevel?,
    ): Pair<LinearLayout, TextView> {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dpToPx(5f), dpToPx(7f), dpToPx(5f), dpToPx(7f))
            background = roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 12f)
        }
        val labelTv = TextView(context).apply {
            text = "THERMAL"
            setTextColor(COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
        }
        val badgeTv = TextView(context).apply {
            text = initialLevel?.label ?: "N/A"
            gravity = Gravity.CENTER
            setTextColor(initialLevel?.textColor ?: COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dpToPx(5f), dpToPx(2f), dpToPx(5f), dpToPx(2f))
            maxLines = 1
            background = if (initialLevel != null) {
                roundedChipDrawable(initialLevel.bgColor, initialLevel.textColor, 8f)
            } else {
                roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 8f)
            }
        }
        card.addView(labelTv)
        card.addView(verticalSpacer(3f))
        card.addView(badgeTv)
        return card to badgeTv
    }

    private fun buildInnerCard(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val pad = dpToPx(10f)
        setPadding(pad, pad, pad, pad)
        background = roundedChipDrawable(COLOR_CARD_BG, COLOR_BORDER, 14f)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
    }

    private fun buildPillActionButton(
        text: String,
        onClick: () -> Unit,
    ): TextView = TextView(context).apply {
        this.text = text
        gravity = Gravity.CENTER
        setTextColor(COLOR_TEXT_PRIMARY)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
        setPadding(dpToPx(8f), dpToPx(10f), dpToPx(8f), dpToPx(10f))
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 12f)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        setOnClickListener {
            animatePillTap(this)
            onClick()
        }
    }

    private fun buildSliderHeader(title: String, initialValue: String): Pair<LinearLayout, TextView> {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val titleTv = TextView(context).apply {
            text = title
            setTextColor(COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val valTv = TextView(context).apply {
            text = initialValue
            setTextColor(COLOR_CYAN)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        }
        row.addView(titleTv)
        row.addView(valTv)
        return row to valTv
    }

    private fun styledSeekBar(maxVal: Int, initialVal: Int): SeekBar = SeekBar(context).apply {
        max = maxVal.coerceAtLeast(1)
        progress = initialVal.coerceIn(0, max)
        progressTintList = ColorStateList.valueOf(COLOR_CYAN)
        thumbTintList = ColorStateList.valueOf(COLOR_CYAN)
        progressBackgroundTintList = ColorStateList.valueOf(COLOR_BORDER)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
    }

    private fun handleDndToggle() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) {
            try {
                val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                // Ignore if settings unavailable
            }
            Toast.makeText(
                context,
                "Grant Do Not Disturb access to toggle DND from HUD",
                Toast.LENGTH_SHORT,
            ).show()
            closePanelIfAutoClose()
            return
        }
        val currentlyOn = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        val nextEnable = !currentlyOn
        try {
            nm.setInterruptionFilter(
                if (nextEnable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL,
            )
            refreshDndButtonUi()
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to change DND mode", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshDndButtonUi() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val hasAccess = nm?.isNotificationPolicyAccessGranted == true
        val isOn = hasAccess && nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        applyDndButtonState(hasAccess, isOn)
    }

    private fun applyDndButtonState(hasAccess: Boolean, isOn: Boolean) {
        val btn = dndToggleButton ?: return
        if (isOn) {
            btn.text = "DND: ON"
            btn.setTextColor(COLOR_AMBER)
            btn.background = roundedChipDrawable(Color.parseColor("#2E220D"), COLOR_AMBER, 11f)
        } else {
            btn.text = if (hasAccess) "DND: OFF" else "DND (Grant)"
            btn.setTextColor(COLOR_TEXT_PRIMARY)
            btn.background = roundedChipDrawable(COLOR_INNER_BG, COLOR_BORDER, 11f)
        }
    }

    private fun trimBackgroundRam() {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val beforeInfo = ActivityManager.MemoryInfo()
        try {
            am.getMemoryInfo(beforeInfo)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to read memory info right now", Toast.LENGTH_SHORT).show()
            return
        }

        val activeGamePkg = activeGamePackageProvider()
        val candidatePackages = LinkedHashSet<String>()
        var permissionRestricted = false

        try {
            for (proc in am.runningAppProcesses.orEmpty()) {
                if (proc.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_BACKGROUND) {
                    proc.pkgList?.forEach { candidatePackages.add(it) }
                }
            }
        } catch (_: SecurityException) {
            permissionRestricted = true
        } catch (_: Exception) {
            // Fall back to installed user packages below
        }

        try {
            val installed = context.packageManager.getInstalledApplications(0)
            for (appInfo in installed) {
                val isUserApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0
                val isPersistent = (appInfo.flags and ApplicationInfo.FLAG_PERSISTENT) != 0
                if (isUserApp && !isPersistent) {
                    candidatePackages.add(appInfo.packageName)
                }
            }
        } catch (_: Exception) {
            // Safe fallback
        }

        for (pkg in candidatePackages) {
            if (pkg == context.packageName ||
                pkg == activeGamePkg ||
                pkg.startsWith("com.android.systemui")
            ) {
                continue
            }
            try {
                am.killBackgroundProcesses(pkg)
            } catch (_: SecurityException) {
                permissionRestricted = true
            } catch (_: IllegalStateException) {
                // Process state changed
            } catch (_: Exception) {
                // Skip protected process
            }
        }

        val afterInfo = ActivityManager.MemoryInfo()
        try {
            am.getMemoryInfo(afterInfo)
        } catch (_: Exception) {
            return
        }
        val freedBytes = (afterInfo.availMem - beforeInfo.availMem).coerceAtLeast(0L)
        val availText = HardwareTelemetry.formatBytes(afterInfo.availMem)
        val inlineText = when {
            freedBytes > 1_048_576L -> "Freed ${HardwareTelemetry.formatBytes(freedBytes)}"
            else -> "Avail $availText"
        }
        announceInlineStatus(inlineText, COLOR_EMERALD)
        val msg = when {
            freedBytes > 1_048_576L ->
                "Freed ${HardwareTelemetry.formatBytes(freedBytes)} RAM • Available: $availText"
            permissionRestricted ->
                "Background RAM trim restricted by OS • Available: $availText"
            else ->
                "Available RAM: $availText (0 MB reclaimed)"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    private fun readCurrentBrightnessRaw(): Int {
        return try {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                128,
            ).coerceIn(BRIGHTNESS_MIN_RAW, BRIGHTNESS_MAX_RAW)
        } catch (_: Exception) {
            128
        }
    }

    private fun applyScreenBrightnessRaw(rawValue: Int) {
        if (!Settings.System.canWrite(context)) return
        val clamped = rawValue.coerceIn(BRIGHTNESS_MIN_RAW, BRIGHTNESS_MAX_RAW)
        try {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                clamped,
            )
        } catch (_: Exception) {
            // Ignore write failure
        }
    }

    private fun openWriteSettingsPermission() {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Toast.makeText(
                context,
                "Allow 'Modify system settings' to control brightness from HUD",
                Toast.LENGTH_SHORT,
            ).show()
            closePanelIfAutoClose()
        } catch (_: Exception) {
            // Ignore if settings unavailable
        }
    }

    private fun computeMaxBodyHeightPx(): Int {
        val screenH = getDisplayHeightPx()
        val proportionalMax = (screenH * 0.60f).roundToInt()
        return minOf(dpToPx(360f), proportionalMax).coerceAtLeast(dpToPx(170f))
    }

    private fun roundedChipDrawable(fillColor: Int, strokeColor: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(radiusDp).toFloat()
            setColor(fillColor)
            setStroke(dpToPx(1f), strokeColor)
        }

    private fun verticalSpacer(dp: Float): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(dp))
    }

    private fun updateHeaderModeToggleUi() {
        val quickBtn = headerModeQuickBtn ?: return
        val hudBtn = headerModeHudBtn ?: return
        val isQuick = activeOrbMode == ShieldOrbMode.QUICK
        val accent = ensureOrbController().currentConfig.accent.colorInt
        if (isQuick) {
            quickBtn.setTextColor(COLOR_DARK_ON_ACCENT)
            quickBtn.background = roundedChipDrawable(accent, accent, 12f)
            hudBtn.setTextColor(COLOR_TEXT_SECONDARY)
            hudBtn.background = null
        } else {
            hudBtn.setTextColor(COLOR_DARK_ON_ACCENT)
            hudBtn.background = roundedChipDrawable(accent, accent, 12f)
            quickBtn.setTextColor(COLOR_TEXT_SECONDARY)
            quickBtn.background = null
        }
    }

    private fun getDisplayWidthPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                windowManager.currentWindowMetrics.bounds.width()
            } catch (_: Exception) {
                context.resources.displayMetrics.widthPixels
            }
        } else {
            context.resources.displayMetrics.widthPixels
        }
    }

    private fun getDisplayHeightPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                windowManager.currentWindowMetrics.bounds.height()
            } catch (_: Exception) {
                context.resources.displayMetrics.heightPixels
            }
        } else {
            context.resources.displayMetrics.heightPixels
        }
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, context.resources.displayMetrics).roundToInt()

    private class MaxHeightScrollView(
        context: Context,
        var maxHeightPx: Int,
    ) : ScrollView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val cappedSpec = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST)
            super.onMeasure(widthMeasureSpec, cappedSpec)
        }
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    companion object {
        private const val PANEL_WIDTH_DP = 296f
        private const val MORPH_START_SCALE = 0.72f
        private const val MORPH_SLIDE_DP = 14f
        private const val MORPH_OPEN_DURATION_MS = 165L
        private const val MORPH_CLOSE_DURATION_MS = 130L
        private const val BRIGHTNESS_MIN_RAW = 10
        private const val BRIGHTNESS_MAX_RAW = 255
        private const val DEFERRED_REFRESH_DELAY_MS = 180L
        private val MORPH_INTERPOLATOR = PathInterpolator(0.2f, 0.9f, 0.2f, 1f)

        private val COLOR_PANEL_BG = Color.parseColor("#E00F1B33")
        private val COLOR_PANEL_BORDER = Color.parseColor("#6638E8FF")
        private val COLOR_CARD_BG = Color.parseColor("#8A162644")
        private val COLOR_INNER_BG = Color.parseColor("#9412203A")
        private val COLOR_BORDER = Color.parseColor("#477BE4FF")
        private val COLOR_CYAN = Color.parseColor("#38E8FF")
        private val COLOR_BLUE_ACCENT = Color.parseColor("#A855F7")
        private val COLOR_CYAN_BORDER = Color.parseColor("#7338E8FF")
        private val COLOR_HANDLE_CYAN = Color.parseColor("#D9F472B6")
        private val COLOR_EMERALD = Color.parseColor("#34E89E")
        private val COLOR_AMBER = Color.parseColor("#FBBF24")
        private val COLOR_GOLD = Color.parseColor("#FBBF24")
        private val COLOR_RED = Color.parseColor("#FB7185")
        private val COLOR_CORAL_RED = Color.parseColor("#FB7185")
        private val COLOR_DARK_ON_ACCENT = Color.parseColor("#04121C")
        private val COLOR_TEXT_PRIMARY = Color.parseColor("#F3F8FF")
        private val COLOR_TEXT_SECONDARY = Color.parseColor("#A8B8D3")
    }
}
