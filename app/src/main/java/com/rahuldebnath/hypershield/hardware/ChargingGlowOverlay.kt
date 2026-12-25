package com.rahuldebnath.hypershield.hardware

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator
import com.rahuldebnath.hypershield.data.ChargingGlowMode
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import java.util.Locale
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Crash-proof, 100% touch-through Green Flowing-Wave Charging Bar & Glow Aura rendered
 * cleanly beneath/over the top status bar capsule when charging is active.
 *
 * All WindowManager and ValueAnimator operations execute strictly on the main thread,
 * guarded by [Settings.canDrawOverlays], parent/attachment checks, and [runCatching].
 */
object ChargingGlowOverlay {

    private const val BURST_HOLD_MS = 4_500L
    private const val FADE_IN_MS = 300L
    private const val FADE_OUT_MS = 420L

    private const val AURA_PAD_H_DP = 28f
    private const val AURA_PAD_TOP_DP = 18f
    private const val AURA_PAD_BOTTOM_DP = 28f

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var glowView: ChargingGlowView? = null

    @Volatile
    private var windowManager: WindowManager? = null

    @Volatile
    private var activeBurstToken: Long = 0L

    @Volatile
    private var isBurstActive: Boolean = false

    @Volatile
    private var lastIsCharging: Boolean = false

    @Volatile
    private var lastAccentColor: Int = LiveChargingCapsuleManager.COLOR_CHARGING_GREEN

    @Volatile
    private var lastLiveWatts: Float = 0f

    @Volatile
    private var lastTempC: Float = 34.0f

    @Volatile
    private var lastMode: ChargingGlowMode = ChargingGlowMode.BURST

    @Volatile
    private var lastCapsuleEnabled: Boolean = true

    @Volatile
    private var lastWidthDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_WIDTH_DP

    @Volatile
    private var lastHeightDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_HEIGHT_DP

    @Volatile
    private var lastTopOffsetDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_TOP_OFFSET_DP

    @Volatile
    private var screenStateReceiver: BroadcastReceiver? = null

    fun onPowerConnected(
        context: Context,
        battery: BatteryTelemetry?,
        capsuleEnabled: Boolean,
        mode: ChargingGlowMode,
        widthDp: Int = lastWidthDp,
        heightDp: Int = lastHeightDp,
        topOffsetDp: Int = lastTopOffsetDp,
    ) {
        val appContext = context.applicationContext ?: return
        appContextRef = appContext
        lastCapsuleEnabled = capsuleEnabled
        lastMode = mode
        lastIsCharging = true
        storeDimensions(widthDp, heightDp, topOffsetDp)

        if (!LiveChargingCapsuleManager.isActuallyCharging(appContext) ||
            !capsuleEnabled ||
            mode == ChargingGlowMode.OFF ||
            !LiveCapsuleSupport.isSupported(appContext) ||
            !canDrawOverlaySafely(appContext)
        ) {
            lastIsCharging = false
            clear(appContext)
            return
        }

        val watts = battery?.livePowerWatts?.coerceAtLeast(0f) ?: 0f
        val tempC = battery?.temperatureC?.takeIf { it > 0f } ?: 34.0f
        val accent = LiveChargingCapsuleManager.resolveAccentColor(watts, tempC).first
        lastLiveWatts = watts
        lastTempC = tempC
        lastAccentColor = accent

        when (mode) {
            ChargingGlowMode.BURST -> {
                registerScreenReceiver(appContext)
                if (isScreenInteractive(appContext)) {
                    triggerBurst(appContext, accent, watts, tempC, continuousAlpha = false)
                } else {
                    detachViewOnly()
                }
            }
            ChargingGlowMode.CONTINUOUS -> {
                registerScreenReceiver(appContext)
                if (isScreenInteractive(appContext)) {
                    showContinuous(appContext, accent, watts, tempC)
                } else {
                    detachViewOnly()
                }
            }
            ChargingGlowMode.OFF -> clear(appContext)
        }
    }

    fun onBatteryUpdate(
        context: Context,
        battery: BatteryTelemetry,
        capsuleEnabled: Boolean,
        mode: ChargingGlowMode,
        widthDp: Int = lastWidthDp,
        heightDp: Int = lastHeightDp,
        topOffsetDp: Int = lastTopOffsetDp,
    ) {
        val appContext = context.applicationContext ?: return
        appContextRef = appContext
        lastCapsuleEnabled = capsuleEnabled
        lastMode = mode
        val dimensionsChanged = storeDimensions(widthDp, heightDp, topOffsetDp)

        if (!battery.isCharging || !LiveChargingCapsuleManager.isActuallyCharging(appContext)) {
            lastIsCharging = false
            clear(appContext)
            return
        }

        val becameCharging = !lastIsCharging
        lastIsCharging = true

        if (!capsuleEnabled ||
            mode == ChargingGlowMode.OFF ||
            !LiveCapsuleSupport.isSupported(appContext) ||
            !canDrawOverlaySafely(appContext)
        ) {
            if (!isBurstActive) {
                clear(appContext)
            }
            return
        }

        val watts = battery.livePowerWatts.coerceAtLeast(0f)
        val tempC = battery.temperatureC
        val accent = LiveChargingCapsuleManager.resolveAccentColor(watts, tempC).first
        lastLiveWatts = watts
        lastTempC = tempC
        lastAccentColor = accent

        when (mode) {
            ChargingGlowMode.BURST -> {
                registerScreenReceiver(appContext)
                if (becameCharging) {
                    if (isScreenInteractive(appContext)) {
                        triggerBurst(appContext, accent, watts, tempC, continuousAlpha = false)
                    } else {
                        detachViewOnly()
                    }
                } else if (isBurstActive) {
                    mainHandler.post {
                        runCatching {
                            val view = glowView ?: return@runCatching
                            view.updateAccentColor(accent)
                            view.updateTelemetry(watts, tempC)
                            if (dimensionsChanged) {
                                applyDimensionsToViewOnMain(appContext, view)
                            }
                        }
                    }
                }
            }
            ChargingGlowMode.CONTINUOUS -> {
                registerScreenReceiver(appContext)
                if (isScreenInteractive(appContext)) {
                    showContinuous(appContext, accent, watts, tempC)
                } else {
                    detachViewOnly()
                }
            }
            ChargingGlowMode.OFF -> clear(appContext)
        }
    }

    fun onPowerDisconnected(context: Context) {
        lastIsCharging = false
        lastLiveWatts = 0f
        clear(context.applicationContext ?: context)
    }

    fun onModeChanged(
        context: Context,
        battery: BatteryTelemetry?,
        capsuleEnabled: Boolean,
        mode: ChargingGlowMode,
        widthDp: Int = lastWidthDp,
        heightDp: Int = lastHeightDp,
        topOffsetDp: Int = lastTopOffsetDp,
    ) {
        val appContext = context.applicationContext ?: return
        appContextRef = appContext
        lastCapsuleEnabled = capsuleEnabled
        lastMode = mode
        storeDimensions(widthDp, heightDp, topOffsetDp)

        if (!capsuleEnabled || mode == ChargingGlowMode.OFF) {
            clear(appContext)
            return
        }

        val isCharging = battery?.isCharging == true &&
            LiveChargingCapsuleManager.isActuallyCharging(appContext)
        lastIsCharging = isCharging
        if (!isCharging ||
            !LiveCapsuleSupport.isSupported(appContext) ||
            !canDrawOverlaySafely(appContext)
        ) {
            clear(appContext)
            return
        }

        val watts = battery?.livePowerWatts?.coerceAtLeast(0f) ?: 0f
        val tempC = battery?.temperatureC?.takeIf { it > 0f } ?: 34.0f
        val accent = LiveChargingCapsuleManager.resolveAccentColor(watts, tempC).first
        lastLiveWatts = watts
        lastTempC = tempC
        lastAccentColor = accent

        when (mode) {
            ChargingGlowMode.BURST -> {
                registerScreenReceiver(appContext)
                if (isScreenInteractive(appContext)) {
                    triggerBurst(appContext, accent, watts, tempC, continuousAlpha = false)
                } else {
                    detachViewOnly()
                }
            }
            ChargingGlowMode.CONTINUOUS -> {
                registerScreenReceiver(appContext)
                if (isScreenInteractive(appContext)) {
                    showContinuous(appContext, accent, watts, tempC)
                } else {
                    detachViewOnly()
                }
            }
            ChargingGlowMode.OFF -> clear(appContext)
        }
    }

    fun updateLayoutDimensions(
        context: Context,
        widthDp: Int,
        heightDp: Int,
        topOffsetDp: Int,
    ) {
        val appContext = context.applicationContext ?: return
        appContextRef = appContext
        storeDimensions(widthDp, heightDp, topOffsetDp)
        mainHandler.post {
            runCatching {
                val view = glowView ?: return@runCatching
                applyDimensionsToViewOnMain(appContext, view)
            }
        }
    }

    /**
     * Triggers a 4.5-second preview burst of the Green Flowing-Wave Charging Bar on demand.
     * Returns false if Draw Over Other Apps permission is not granted.
     */
    fun showTestGlow(
        context: Context,
        battery: BatteryTelemetry? = null,
        widthDp: Int = lastWidthDp,
        heightDp: Int = lastHeightDp,
        topOffsetDp: Int = lastTopOffsetDp,
    ): Boolean {
        val appContext = context.applicationContext ?: return false
        appContextRef = appContext
        storeDimensions(widthDp, heightDp, topOffsetDp)
        if (!canDrawOverlaySafely(appContext)) return false
        val watts = battery?.livePowerWatts?.takeIf { it > 0.5f } ?: 22.0f
        val tempC = battery?.temperatureC?.takeIf { it > 0f } ?: 34.0f
        val accent = LiveChargingCapsuleManager.resolveAccentColor(watts, tempC).first
        lastLiveWatts = watts
        lastTempC = tempC
        lastAccentColor = accent
        registerScreenReceiver(appContext)
        triggerBurst(appContext, accent, watts, tempC, continuousAlpha = false)
        return true
    }

    fun clear(context: Context) {
        val appContext = context.applicationContext ?: context
        isBurstActive = false
        activeBurstToken += 1L
        unregisterScreenReceiver(appContext)
        detachViewOnly()
    }

    private fun storeDimensions(widthDp: Int, heightDp: Int, topOffsetDp: Int): Boolean {
        val clampedW = widthDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_WIDTH_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_WIDTH_DP,
        )
        val clampedH = heightDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_HEIGHT_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_HEIGHT_DP,
        )
        val clampedTop = topOffsetDp.coerceIn(
            HyperShieldSettingsState.MIN_CHARGING_CAPSULE_TOP_OFFSET_DP,
            HyperShieldSettingsState.MAX_CHARGING_CAPSULE_TOP_OFFSET_DP,
        )
        val changed = clampedW != lastWidthDp || clampedH != lastHeightDp || clampedTop != lastTopOffsetDp
        lastWidthDp = clampedW
        lastHeightDp = clampedH
        lastTopOffsetDp = clampedTop
        return changed
    }

    private fun canDrawOverlaySafely(context: Context): Boolean =
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    private fun triggerBurst(
        context: Context,
        accentColor: Int,
        watts: Float,
        tempC: Float,
        continuousAlpha: Boolean,
    ) {
        val token = System.nanoTime()
        activeBurstToken = token
        isBurstActive = true
        mainHandler.post {
            runCatching {
                if (activeBurstToken != token) return@runCatching
                val view = ensureAttachedViewOnMain(context) ?: return@runCatching
                applyDimensionsToViewOnMain(context, view)
                view.setContinuousIntensity(continuousAlpha)
                view.updateAccentColor(accentColor)
                view.updateTelemetry(watts, tempC)
                view.fadeInAndPulse(FADE_IN_MS)

                mainHandler.postDelayed(
                    Runnable {
                        runCatching {
                            if (activeBurstToken != token) return@runCatching
                            val currentView = glowView
                            if (currentView == null) {
                                isBurstActive = false
                                return@runCatching
                            }
                            currentView.fadeOut(FADE_OUT_MS) {
                                if (activeBurstToken == token) {
                                    isBurstActive = false
                                    if (lastMode != ChargingGlowMode.CONTINUOUS || !lastIsCharging || !lastCapsuleEnabled) {
                                        detachViewImmediateOnMain()
                                    } else {
                                        currentView.setContinuousIntensity(true)
                                        currentView.fadeInAndPulse(240L)
                                    }
                                }
                            }
                        }
                    },
                    BURST_HOLD_MS,
                )
            }
        }
    }

    private fun showContinuous(
        context: Context,
        accentColor: Int,
        watts: Float,
        tempC: Float,
    ) {
        isBurstActive = false
        activeBurstToken += 1L
        mainHandler.post {
            runCatching {
                val view = ensureAttachedViewOnMain(context) ?: return@runCatching
                applyDimensionsToViewOnMain(context, view)
                view.setContinuousIntensity(true)
                view.updateAccentColor(accentColor)
                view.updateTelemetry(watts, tempC)
                view.ensureAnimationsStarted()
            }
        }
    }

    private fun ensureAttachedViewOnMain(context: Context): ChargingGlowView? {
        if (!canDrawOverlaySafely(context)) return null
        val existing = glowView
        if (existing != null && existing.parent != null && existing.isAttachedToWindow) {
            return existing
        }

        val wm = resolveWindowManager(context) ?: return null
        val view = existing ?: ChargingGlowView(context).also { glowView = it }
        view.updateCapsuleGeometry(lastWidthDp, lastHeightDp, AURA_PAD_TOP_DP)
        val params = buildWindowLayoutParams(context, lastWidthDp, lastHeightDp, lastTopOffsetDp)

        return runCatching {
            if (view.parent == null && !view.isAttachedToWindow) {
                wm.addView(view, params)
            }
            view
        }.getOrElse {
            glowView = null
            null
        }
    }

    private fun applyDimensionsToViewOnMain(context: Context, view: ChargingGlowView) {
        view.updateCapsuleGeometry(lastWidthDp, lastHeightDp, AURA_PAD_TOP_DP)
        if (!canDrawOverlaySafely(context)) return
        val wm = resolveWindowManager(context) ?: return
        if (view.parent != null && view.isAttachedToWindow) {
            val params = buildWindowLayoutParams(context, lastWidthDp, lastHeightDp, lastTopOffsetDp)
            runCatching {
                wm.updateViewLayout(view, params)
            }
        }
    }

    private fun resolveWindowManager(context: Context): WindowManager? {
        windowManager?.let { return it }
        val appCtx = context.applicationContext ?: context
        return (appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.also {
            windowManager = it
        }
    }

    private fun buildWindowLayoutParams(
        context: Context,
        capsuleWidthDp: Int,
        capsuleHeightDp: Int,
        topOffsetDp: Int,
    ): WindowManager.LayoutParams {
        val metrics = context.resources.displayMetrics
        val widthPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            capsuleWidthDp + (AURA_PAD_H_DP * 2f),
            metrics,
        ).roundToInt().coerceAtLeast(16)
        val heightPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            capsuleHeightDp + AURA_PAD_TOP_DP + AURA_PAD_BOTTOM_DP,
            metrics,
        ).roundToInt().coerceAtLeast(16)
        val yPx = (
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                topOffsetDp.toFloat(),
                metrics,
            ) - TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                AURA_PAD_TOP_DP,
                metrics,
            )
            ).roundToInt()

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        return WindowManager.LayoutParams(
            widthPx,
            heightPx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = yPx
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun detachViewOnly() {
        mainHandler.post { detachViewImmediateOnMain() }
    }

    private fun detachViewImmediateOnMain() {
        val view = glowView ?: return
        glowView = null
        runCatching { view.stopAnimators() }
        val wm = windowManager ?: appContextRef?.let { resolveWindowManager(it) }
        if (wm != null && (view.parent != null || view.isAttachedToWindow)) {
            val removedImmediate = runCatching {
                wm.removeViewImmediate(view)
                true
            }.getOrDefault(false)
            if (!removedImmediate) {
                runCatching {
                    if (view.parent != null || view.isAttachedToWindow) {
                        wm.removeView(view)
                    }
                }
            }
        }
    }

    private fun isScreenInteractive(context: Context): Boolean {
        val pm = runCatching {
            context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        }.getOrNull() ?: return true
        return runCatching { pm.isInteractive }.getOrDefault(true)
    }

    private fun registerScreenReceiver(context: Context) {
        if (screenStateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val appCtx = appContextRef ?: ctx?.applicationContext ?: return
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        isBurstActive = false
                        activeBurstToken += 1L
                        detachViewOnly()
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        if (!LiveChargingCapsuleManager.isActuallyCharging(appCtx)) {
                            lastIsCharging = false
                            clear(appCtx)
                            return
                        }
                        if (lastIsCharging &&
                            lastCapsuleEnabled &&
                            lastMode == ChargingGlowMode.CONTINUOUS &&
                            LiveCapsuleSupport.isSupported(appCtx) &&
                            canDrawOverlaySafely(appCtx)
                        ) {
                            showContinuous(appCtx, lastAccentColor, lastLiveWatts, lastTempC)
                        }
                    }
                }
            }
        }
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            context.registerReceiver(receiver, filter)
            screenStateReceiver = receiver
        }
    }

    private fun unregisterScreenReceiver(context: Context) {
        val receiver = screenStateReceiver ?: return
        screenStateReceiver = null
        runCatching {
            context.unregisterReceiver(receiver)
        }
    }

    private class ChargingGlowView(context: Context) : View(context) {

        private var accentColor: Int = LiveChargingCapsuleManager.COLOR_CHARGING_GREEN
        private var liveWatts: Float = 0f
        private var tempC: Float = 34.0f
        private var capsuleWidthDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_WIDTH_DP
        private var capsuleHeightDp: Int = HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_HEIGHT_DP
        private var topPadDp: Float = AURA_PAD_TOP_DP

        private var pulseProgress: Float = 0.5f
        private var waveProgress: Float = 0f
        private var fadeMultiplier: Float = 0f
        private var continuousSubtle: Boolean = false

        private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val capsuleBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val capsuleWavePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val capsuleRibbonPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val capsuleRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.05f
        }

        private val capsuleRect = RectF()
        private val capsuleClipPath = Path()
        private val wavePath = Path()
        private val waveMatrix = Matrix()

        private var cachedWaveWidthPx: Float = -1f
        private var cachedWaveAccentColor: Int = 0
        private var waveShader: LinearGradient? = null

        private var pulseAnimator: ValueAnimator? = null
        private var waveAnimator: ValueAnimator? = null
        private var fadeAnimator: ValueAnimator? = null
        private var fadeToken: Long = 0L

        init {
            isClickable = false
            isFocusable = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }

        fun updateCapsuleGeometry(widthDp: Int, heightDp: Int, auraTopPadDp: Float) {
            capsuleWidthDp = widthDp
            capsuleHeightDp = heightDp
            topPadDp = auraTopPadDp
            requestLayout()
            invalidate()
        }

        fun updateTelemetry(watts: Float, temperatureC: Float) {
            val safeWatts = watts.coerceAtLeast(0f)
            if (liveWatts != safeWatts || tempC != temperatureC) {
                liveWatts = safeWatts
                tempC = temperatureC
                invalidate()
            }
        }

        fun setContinuousIntensity(continuous: Boolean) {
            if (continuousSubtle != continuous) {
                continuousSubtle = continuous
                invalidate()
            }
        }

        fun updateAccentColor(color: Int) {
            if (accentColor != color) {
                accentColor = color
                waveShader = null
                invalidate()
            }
        }

        fun fadeInAndPulse(durationMs: Long) {
            ensureAnimationsStarted()
            fadeToken += 1L
            fadeAnimator?.cancel()
            fadeAnimator = ValueAnimator.ofFloat(fadeMultiplier, 1f).apply {
                duration = durationMs
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { anim ->
                    fadeMultiplier = (anim.animatedValue as? Float) ?: fadeMultiplier
                    invalidate()
                }
                start()
            }
        }

        fun fadeOut(durationMs: Long, onFinished: () -> Unit) {
            val currentToken = ++fadeToken
            fadeAnimator?.cancel()
            var finished = false
            var cancelled = false
            fun dispatchFinishOnce() {
                if (!finished) {
                    finished = true
                    onFinished()
                }
            }
            fadeAnimator = ValueAnimator.ofFloat(fadeMultiplier, 0f).apply {
                duration = durationMs
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { anim ->
                    fadeMultiplier = (anim.animatedValue as? Float) ?: 0f
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (!cancelled && fadeToken == currentToken) {
                            dispatchFinishOnce()
                        }
                    }
                })
                start()
            }
        }

        fun ensureAnimationsStarted() {
            if (fadeMultiplier < 0.99f && fadeAnimator == null) {
                fadeInAndPulse(FADE_IN_MS)
            }
            if (pulseAnimator?.isRunning != true) {
                pulseAnimator?.cancel()
                pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 2_100L
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.REVERSE
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        pulseProgress = (anim.animatedValue as? Float) ?: 0.5f
                        invalidate()
                    }
                    start()
                }
            }
            if (waveAnimator?.isRunning != true) {
                waveAnimator?.cancel()
                waveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 1_650L
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.RESTART
                    interpolator = LinearInterpolator()
                    addUpdateListener { anim ->
                        waveProgress = (anim.animatedValue as? Float) ?: 0f
                        invalidate()
                    }
                    start()
                }
            }
        }

        fun stopAnimators() {
            fadeToken += 1L
            pulseAnimator?.cancel()
            pulseAnimator = null
            waveAnimator?.cancel()
            waveAnimator = null
            fadeAnimator?.cancel()
            fadeAnimator = null
        }

        override fun onDetachedFromWindow() {
            stopAnimators()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 4f || h <= 4f || fadeMultiplier <= 0.01f) return

            val capW = dpToPx(capsuleWidthDp.toFloat()).coerceIn(dpToPx(40f), w)
            val capH = dpToPx(capsuleHeightDp.toFloat()).coerceIn(dpToPx(12f), h)
            val left = (w - capW) * 0.5f
            val top = dpToPx(topPadDp).coerceIn(0f, max(0f, h - capH))
            capsuleRect.set(left, top, left + capW, top + capH)

            val cx = capsuleRect.centerX()
            val cy = capsuleRect.centerY()
            val modeScale = if (continuousSubtle) 0.78f else 1.0f
            val breathAlphaFactor = (0.72f + (0.28f * pulseProgress)) * fadeMultiplier * modeScale
            val breathRadiusFactor = 0.90f + (0.10f * pulseProgress)

            val r = Color.red(accentColor)
            val g = Color.green(accentColor)
            val b = Color.blue(accentColor)

            // 1. Soft breathing outer glow radiating cleanly inside window bounds
            val maxHorizScale = 1.48f
            val maxVertScale = 0.88f
            val baseRadius = min(w / (2f * maxHorizScale), (h - cy) / maxVertScale) * breathRadiusFactor
            if (baseRadius > 4f) {
                val outerAlpha = (146f * breathAlphaFactor).roundToInt().coerceIn(0, 255)
                val midAlpha = (72f * breathAlphaFactor).roundToInt().coerceIn(0, 255)
                val softAlpha = (24f * breathAlphaFactor).roundToInt().coerceIn(0, 255)
                auraPaint.shader = RadialGradient(
                    cx,
                    cy,
                    baseRadius,
                    intArrayOf(
                        Color.argb(outerAlpha, r, g, b),
                        Color.argb(midAlpha, r, g, b),
                        Color.argb(softAlpha, r, g, b),
                        Color.argb(0, r, g, b),
                    ),
                    floatArrayOf(0f, 0.36f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.save()
                canvas.scale(maxHorizScale, maxVertScale, cx, cy)
                canvas.drawCircle(cx, cy, baseRadius, auraPaint)
                canvas.restore()
            }

            // 2. Translucent Midnight-Green Charging Pill Body
            val cornerRadius = capH * 0.5f
            capsuleClipPath.reset()
            capsuleClipPath.addRoundRect(capsuleRect, cornerRadius, cornerRadius, Path.Direction.CW)

            val bgAlpha = (206f * fadeMultiplier * (if (continuousSubtle) 0.86f else 1f))
                .roundToInt()
                .coerceIn(0, 255)
            capsuleBgPaint.color = if (tempC >= 42.0f) {
                Color.argb(bgAlpha, 28, 18, 6)
            } else {
                Color.argb(bgAlpha, 6, 20, 18)
            }
            canvas.drawPath(capsuleClipPath, capsuleBgPaint)

            // 3. Flowing 60fps Energy-Wave Shimmer (#00E676 -> #2CE5C6 -> #00E676) clipped inside pill
            canvas.save()
            canvas.clipPath(capsuleClipPath)

            val shaderWidth = capW * 1.15f
            if (waveShader == null || cachedWaveWidthPx != shaderWidth || cachedWaveAccentColor != accentColor) {
                cachedWaveWidthPx = shaderWidth
                cachedWaveAccentColor = accentColor
                val waveColors = if (tempC >= 42.0f) {
                    intArrayOf(
                        Color.argb(16, 245, 158, 11),
                        Color.argb(175, 245, 158, 11),
                        Color.argb(235, 251, 191, 36),
                        Color.argb(175, 245, 158, 11),
                        Color.argb(16, 245, 158, 11),
                    )
                } else {
                    intArrayOf(
                        Color.argb(16, 0, 230, 118),
                        Color.argb(185, 0, 230, 118),
                        Color.argb(235, 44, 229, 198),
                        Color.argb(185, 0, 230, 118),
                        Color.argb(16, 0, 230, 118),
                    )
                }
                waveShader = LinearGradient(
                    0f,
                    0f,
                    shaderWidth,
                    0f,
                    waveColors,
                    floatArrayOf(0f, 0.25f, 0.50f, 0.75f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }

            val sweepStart = capsuleRect.left - shaderWidth
            val sweepDistance = capW + (shaderWidth * 1.15f)
            val sweepX = sweepStart + (waveProgress * sweepDistance)
            waveMatrix.setTranslate(sweepX, 0f)
            waveShader?.setLocalMatrix(waveMatrix)
            capsuleWavePaint.shader = waveShader
            capsuleWavePaint.alpha = (162f * breathAlphaFactor).roundToInt().coerceIn(0, 255)
            canvas.drawRect(capsuleRect, capsuleWavePaint)

            // Liquid sine energy ribbon gliding smoothly along the lower portion of the pill
            val phase = waveProgress * (2f * PI.toFloat())
            val waveBaseY = capsuleRect.top + capH * 0.68f
            val amplitude = max(dpToPx(2.0f), capH * 0.13f)
            wavePath.reset()
            wavePath.moveTo(capsuleRect.left, capsuleRect.bottom + 2f)
            val steps = 16
            for (i in 0..steps) {
                val frac = i.toFloat() / steps.toFloat()
                val px = capsuleRect.left + (capW * frac)
                val py = waveBaseY + (sin(phase + frac * (2.6f * PI.toFloat())) * amplitude)
                wavePath.lineTo(px, py)
            }
            wavePath.lineTo(capsuleRect.right, capsuleRect.bottom + 2f)
            wavePath.close()

            capsuleRibbonPaint.color = Color.argb(
                (82f * breathAlphaFactor).roundToInt().coerceIn(0, 255),
                r,
                g,
                b,
            )
            canvas.drawPath(wavePath, capsuleRibbonPaint)
            canvas.restore()

            // 4. Crisp luminous rim border around the charging pill
            capsuleRimPaint.strokeWidth = dpToPx(1.25f)
            capsuleRimPaint.color = Color.argb(
                (230f * breathAlphaFactor).roundToInt().coerceIn(0, 255),
                r,
                g,
                b,
            )
            canvas.drawRoundRect(capsuleRect, cornerRadius, cornerRadius, capsuleRimPaint)

            // 5. Centered crisp telemetry label (auto-hidden when capsuleHeightDp < 22dp)
            if (capsuleHeightDp >= 22) {
                val label = if (tempC >= 42.0f) {
                    "WARM • ${"%.1f".format(Locale.US, tempC)}°C"
                } else {
                    "CHARGING • ${HardwareTelemetry.formatCompactWattsValue(liveWatts)}W"
                }
                val baseTextSizePx = (capH * 0.39f).coerceIn(dpToPx(9f), dpToPx(13f))
                textPaint.textSize = baseTextSizePx
                val maxLabelWidth = (capW - dpToPx(16f)).coerceAtLeast(dpToPx(24f))
                val measured = textPaint.measureText(label)
                if (measured > maxLabelWidth && measured > 0f) {
                    textPaint.textSize = (baseTextSizePx * (maxLabelWidth / measured)).coerceAtLeast(dpToPx(7.5f))
                }
                val textAlpha = (248f * fadeMultiplier).roundToInt().coerceIn(0, 255)
                textPaint.color = if (tempC >= 42.0f) {
                    Color.argb(textAlpha, 253, 230, 138)
                } else {
                    Color.argb(textAlpha, 167, 243, 208)
                }
                textPaint.setShadowLayer(dpToPx(2.5f), 0f, 0f, Color.argb(210, 4, 16, 12))
                val fm = textPaint.fontMetrics
                val baselineY = cy - (fm.ascent + fm.descent) * 0.5f
                canvas.drawText(label, cx, baselineY, textPaint)
            }
        }

        private fun dpToPx(dp: Float): Float =
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)
    }
}
