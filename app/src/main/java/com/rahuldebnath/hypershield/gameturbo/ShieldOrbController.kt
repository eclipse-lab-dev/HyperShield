package com.rahuldebnath.hypershield.gameturbo

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.data.ShieldOrbAccent
import com.rahuldebnath.hypershield.data.ShieldOrbActionType
import com.rahuldebnath.hypershield.data.ShieldOrbGesture
import com.rahuldebnath.hypershield.data.ShieldOrbMode
import com.rahuldebnath.hypershield.data.ShieldOrbSlot
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class ShieldOrbAnchor(
    val isDockedLeft: Boolean,
    val centerYOnScreenPx: Int,
    val orbSizePx: Int,
    val edgeMarginPx: Int,
)

data class ShieldOrbConfig(
    val mode: ShieldOrbMode = ShieldOrbMode.QUICK,
    val gesture: ShieldOrbGesture = ShieldOrbGesture.TAP,
    val sizeDp: Int = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SIZE_DP,
    val idleOpacity: Float = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_IDLE_OPACITY,
    val autoTuck: Boolean = true,
    val moveAsideFullscreen: Boolean = true,
    val hideOnLandscape: Boolean = false,
    val closeOrbOnOutsideTap: Boolean = false,
    val accent: ShieldOrbAccent = ShieldOrbAccent.PURE_WHITE,
    val slots: List<ShieldOrbSlot> = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS,
)

interface ShieldOrbHostCallbacks {
    fun onOrbPrimaryTap()
    fun onSwitchToHudMode()
    fun onToggleFpsPill()
    fun onCycleCallBlockTarget()
    fun onCyclePrivateDns()
    fun onCycleRefreshRate()
    fun onCycleAnimSpeed()
    fun onTrimRam()
    fun onToggleDnd()
    fun isFpsPillVisible(): Boolean
    fun currentCallBlockTarget(): CallBlockTarget
    fun isAnyModePanelOpen(): Boolean
}

/**
 * Unified, draggable Liquid Glass floating orb ("Shield Orb") with:
 * - Nearest-edge spring snap (200ms) and 3s idle edge-tuck at customizable opacity
 * - Zero-blur, GPU-accelerated 120fps scale-morph Quick Arc (5 customizable shortcuts + HUD switch chip)
 * - Exact screen-coordinate anchor shared with [HudSidebarController] for seamless HUD Panel morphing
 */
class ShieldOrbController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val callbacks: ShieldOrbHostCallbacks,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private var config: ShieldOrbConfig = ShieldOrbConfig()

    private enum class OrbVisualState {
        EXPANDED_ORB,
        TUCKED_CRESCENT,
    }

    // Orb window views & state
    private var orbWindowContainer: FrameLayout? = null
    private var orbCircleView: FrameLayout? = null
    private var orbBgDrawable: GradientDrawable? = null
    private var orbEmblemView: ShieldOrbEmblemView? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var isOrbAdded: Boolean = false
    private var isDockedLeft: Boolean = true
    private var orbYFraction: Float = 0.48f
    private var orbVisualState: OrbVisualState = OrbVisualState.EXPANDED_ORB
    private var isOrbTucked: Boolean = false
    private var isAutoTuckScheduled: Boolean = false
    private var orbTuckGeneration: Int = 0
    private var tuckAnimator: ValueAnimator? = null
    private var isFullscreenMode: Boolean = false
    private var isDragging: Boolean = false
    private var snapAnimator: ValueAnimator? = null

    private val ovalOutlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setOval(0, 0, view.width, view.height)
        }
    }

    // Quick Arc window views & state
    private var arcRoot: FrameLayout? = null
    private var arcParams: WindowManager.LayoutParams? = null
    private var isArcAdded: Boolean = false
    private var isArcOpenState: Boolean = false
    private var isArcClosing: Boolean = false
    private var arcAnimGeneration: Int = 0
    private var lastArcClosedElapsedMs: Long = 0L
    private val arcSlotViews = mutableListOf<View>()
    private val arcSlotCircleHosts = mutableListOf<FrameLayout>()
    private val arcSlotIconViews = mutableListOf<OrbActionIconView?>()
    private val arcSlotLabelViews = mutableListOf<TextView>()
    private val arcSlotCentersRelPx = mutableListOf<Pair<Float, Float>>()
    private val appIconCache = mutableMapOf<String, Drawable?>()
    private val appLabelCache = mutableMapOf<String, String>()
    private var arcBuiltForDockedLeft: Boolean? = null
    private var arcBuiltAccentColor: Int = 0
    private var arcHudSwitchChip: TextView? = null
    private var arcHudChipCenterRelPx: Pair<Float, Float>? = null
    private var swipeHoveredSlotIndex: Int = HOVER_NONE
    private var arcSlotsDirty: Boolean = true

    // Torch state (zero-permission CameraManager.setTorchMode on API 23+)
    private var torchCameraId: String? = null
    private var isTorchOn: Boolean = false
    private var isTorchCallbackRegistered: Boolean = false
    private val cameraManager: CameraManager? by lazy {
        try {
            context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        } catch (_: Throwable) {
            null
        }
    }
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (torchCameraId == null || cameraId == torchCameraId) {
                isTorchOn = enabled
                mainHandler.post {
                    if (isArcOpenState) {
                        arcSlotsDirty = true
                        rebuildArcContents()
                    }
                }
            }
        }
    }

    private val autoTuckRunnable = Runnable {
        isAutoTuckScheduled = false
        if (!isDragging && !isArcOpenState && !callbacks.isAnyModePanelOpen()) {
            applyOrbIdleState(tuck = config.autoTuck, animate = true)
        }
    }

    private val preInflateArcRunnable = Runnable {
        if (isOrbAdded && !isArcAdded) {
            ensureArcAttached()
        }
    }

    val isQuickArcOpen: Boolean
        get() = isArcOpenState

    val currentConfig: ShieldOrbConfig
        get() = config

    val currentAnchor: ShieldOrbAnchor
        get() {
            val sizePx = dpToPx(config.sizeDp.toFloat())
            val edgeMarginPx = dpToPx(ORB_EDGE_MARGIN_DP)
            val screenH = getDisplayHeightPx()
            val lp = orbParams
            val centerY = if (lp != null) {
                (lp.y + lp.height / 2)
            } else {
                val winHeightPx = sizePx + dpToPx(ORB_TOUCH_PAD_DP * 2f)
                ((screenH - winHeightPx) * orbYFraction).roundToInt() + winHeightPx / 2
            }.coerceIn(dpToPx(48f), (screenH - dpToPx(48f)).coerceAtLeast(dpToPx(48f)))
            return ShieldOrbAnchor(
                isDockedLeft = isDockedLeft,
                centerYOnScreenPx = centerY,
                orbSizePx = sizePx,
                edgeMarginPx = edgeMarginPx,
            )
        }

    fun updateConfig(newConfig: ShieldOrbConfig) {
        val clamped = newConfig.copy(
            sizeDp = newConfig.sizeDp.coerceIn(
                HyperShieldSettingsState.MIN_SHIELD_ORB_SIZE_DP,
                HyperShieldSettingsState.MAX_SHIELD_ORB_SIZE_DP,
            ),
            idleOpacity = newConfig.idleOpacity.coerceIn(
                HyperShieldSettingsState.MIN_SHIELD_ORB_IDLE_OPACITY,
                HyperShieldSettingsState.MAX_SHIELD_ORB_IDLE_OPACITY,
            ),
        )
        val slotsOrAccentChanged = clamped.slots != config.slots || clamped.accent != config.accent
        val sizeChanged = clamped.sizeDp != config.sizeDp
        val autoTuckChanged = clamped.autoTuck != config.autoTuck
        val fullscreenChanged = clamped.moveAsideFullscreen != config.moveAsideFullscreen
        config = clamped

        applyOrbAppearance(sizeChanged = sizeChanged)
        if (slotsOrAccentChanged) {
            arcSlotsDirty = true
            if (isArcOpenState && isArcAdded) {
                rebuildArcContents()
            }
        }
        if ((autoTuckChanged || fullscreenChanged) && !isArcOpenState && !callbacks.isAnyModePanelOpen()) {
            if (isFullscreenMode && clamped.moveAsideFullscreen) {
                applyOrbIdleState(tuck = true, animate = true)
            } else if (clamped.autoTuck) {
                scheduleAutoTuck()
            } else {
                wakeOrb(animate = true)
                scheduleAutoTuck()
            }
        } else if (orbVisualState == OrbVisualState.TUCKED_CRESCENT && !isDragging && !isArcOpenState && !callbacks.isAnyModePanelOpen()) {
            orbCircleView?.alpha = clamped.idleOpacity.coerceIn(MIN_CRESCENT_ALPHA, 1.0f)
        }
    }

    fun setFullscreenMode(isFullscreen: Boolean) {
        if (isFullscreenMode == isFullscreen) return
        isFullscreenMode = isFullscreen
        if (!isOrbAdded || isDragging || isArcOpenState || callbacks.isAnyModePanelOpen()) return
        if (isFullscreen && config.moveAsideFullscreen) {
            cancelAutoTuck()
            applyOrbIdleState(tuck = true, animate = true)
        } else {
            wakeOrb(animate = true)
            scheduleAutoTuck()
        }
    }

    fun setVisible(visible: Boolean) {
        if (visible) {
            val wasAlreadyVisible = isOrbAdded &&
                orbWindowContainer != null &&
                orbWindowContainer?.visibility == View.VISIBLE
            ensureOrbAttached()
            orbWindowContainer?.let { view ->
                if (view.visibility != View.VISIBLE) {
                    view.visibility = View.VISIBLE
                }
            }
            if (!wasAlreadyVisible) {
                wakeOrb(animate = false)
                scheduleAutoTuck()
            } else if (
                orbVisualState == OrbVisualState.EXPANDED_ORB &&
                !isAutoTuckScheduled &&
                tuckAnimator == null &&
                !isDragging &&
                !isArcOpenState &&
                !callbacks.isAnyModePanelOpen()
            ) {
                scheduleAutoTuck()
            }
        } else {
            cancelAutoTuck()
            closeQuickArc()
            orbWindowContainer?.let { view ->
                if (view.visibility != View.GONE) {
                    view.visibility = View.GONE
                }
            }
        }
    }

    fun toggleQuickArc() {
        if (isArcOpenState) {
            closeQuickArc()
        } else {
            if (SystemClock.elapsedRealtime() - lastArcClosedElapsedMs < 180L) return
            openQuickArc()
        }
    }

    fun openQuickArc() {
        if (isArcOpenState) return
        val root = ensureArcAttached() ?: return
        wakeOrb(animate = true)
        cancelAutoTuck()

        val anchor = currentAnchor
        if (needsArcRebuild(anchor.isDockedLeft)) {
            rebuildArcContents()
        } else {
            refreshArcSlotVisualsInPlace()
        }

        val screenW = getDisplayWidthPx()
        val screenH = getDisplayHeightPx()
        val arcW = dpToPx(ARC_WIDTH_DP)
        val arcH = dpToPx(ARC_HEIGHT_DP)
        val gapPx = dpToPx(ARC_ORB_GAP_DP)
        val minTopPx = dpToPx(ARC_SAFE_VERTICAL_MARGIN_DP)
        val maxTopPx = (screenH - arcH - minTopPx).coerceAtLeast(minTopPx)
        val targetTop = (anchor.centerYOnScreenPx - (arcH / 2)).coerceIn(minTopPx, maxTopPx)
        val targetX = if (anchor.isDockedLeft) {
            (anchor.edgeMarginPx + anchor.orbSizePx + gapPx).coerceAtMost((screenW - arcW).coerceAtLeast(0))
        } else {
            (screenW - anchor.edgeMarginPx - anchor.orbSizePx - gapPx - arcW).coerceAtLeast(0)
        }

        arcParams?.let { lp ->
            val targetGravity = Gravity.START or Gravity.TOP
            if (lp.gravity != targetGravity || lp.width != arcW || lp.height != arcH || lp.x != targetX || lp.y != targetTop) {
                lp.gravity = targetGravity
                lp.width = arcW
                lp.height = arcH
                lp.x = targetX
                lp.y = targetTop
                try {
                    windowManager.updateViewLayout(root, lp)
                } catch (_: Exception) {
                    // Safely ignore if detached
                }
            }
        }

        val pivotY = (anchor.centerYOnScreenPx - targetTop).coerceIn(0, arcH).toFloat()
        val slideOffsetPx = if (anchor.isDockedLeft) -dpToPx(MORPH_SLIDE_DP).toFloat() else dpToPx(MORPH_SLIDE_DP).toFloat()
        val gen = ++arcAnimGeneration
        isArcOpenState = true
        isArcClosing = false

        root.animate().setListener(null).cancel()
        root.pivotX = if (anchor.isDockedLeft) 0f else arcW.toFloat()
        root.pivotY = pivotY
        root.visibility = View.VISIBLE
        root.alpha = 0f
        root.scaleX = MORPH_START_SCALE
        root.scaleY = MORPH_START_SCALE
        root.translationX = slideOffsetPx
        root.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        root.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .translationX(0f)
            .alpha(1f)
            .setDuration(MORPH_OPEN_DURATION_MS)
            .setInterpolator(MORPH_INTERPOLATOR)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (gen == arcAnimGeneration) {
                        root.setLayerType(View.LAYER_TYPE_NONE, null)
                    }
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (gen == arcAnimGeneration) {
                        root.setLayerType(View.LAYER_TYPE_NONE, null)
                    }
                }
            })
            .start()
    }

    private fun closeQuickArcIfAutoClose() {
        if (config.closeOrbOnOutsideTap) {
            closeQuickArc()
        }
    }

    fun closeQuickArc(onFinished: (() -> Unit)? = null) {
        if (!isArcOpenState && !isArcClosing) {
            onFinished?.invoke()
            return
        }
        val root = arcRoot
        if (root == null || !isArcAdded) {
            isArcOpenState = false
            isArcClosing = false
            onFinished?.invoke()
            return
        }

        val anchor = currentAnchor
        val arcW = root.width.takeIf { it > 0 } ?: dpToPx(ARC_WIDTH_DP)
        val lpY = arcParams?.y ?: 0
        val pivotY = (anchor.centerYOnScreenPx - lpY).coerceIn(0, dpToPx(ARC_HEIGHT_DP)).toFloat()
        val slideOffsetPx = if (anchor.isDockedLeft) -dpToPx(MORPH_SLIDE_DP).toFloat() else dpToPx(MORPH_SLIDE_DP).toFloat()

        val gen = ++arcAnimGeneration
        isArcOpenState = false
        isArcClosing = true
        lastArcClosedElapsedMs = SystemClock.elapsedRealtime()

        root.animate().setListener(null).cancel()
        root.pivotX = if (anchor.isDockedLeft) 0f else arcW.toFloat()
        root.pivotY = pivotY
        root.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        root.animate()
            .scaleX(MORPH_START_SCALE)
            .scaleY(MORPH_START_SCALE)
            .translationX(slideOffsetPx)
            .alpha(0f)
            .setDuration(MORPH_CLOSE_DURATION_MS)
            .setInterpolator(MORPH_INTERPOLATOR)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (gen == arcAnimGeneration) {
                        root.setLayerType(View.LAYER_TYPE_NONE, null)
                        root.translationX = 0f
                        root.visibility = View.GONE
                        isArcClosing = false
                        if (!callbacks.isAnyModePanelOpen()) {
                            scheduleAutoTuck()
                        }
                        onFinished?.invoke()
                    }
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (gen == arcAnimGeneration) {
                        root.setLayerType(View.LAYER_TYPE_NONE, null)
                    }
                }
            })
            .start()
    }

    fun notifyHostPanelOpened() {
        cancelAutoTuck()
        wakeOrb(animate = true)
        closeQuickArc()
    }

    fun notifyHostPanelClosed() {
        if (!isArcOpenState && !isDragging) {
            scheduleAutoTuck()
        }
    }

    fun refreshQuickArcState() {
        if (isArcOpenState) {
            if (needsArcRebuild(isDockedLeft)) {
                rebuildArcContents()
            } else {
                refreshArcSlotVisualsInPlace()
            }
        } else {
            arcSlotsDirty = true
        }
    }

    private fun needsArcRebuild(dockedLeft: Boolean): Boolean =
        arcSlotsDirty ||
            arcSlotViews.isEmpty() ||
            arcBuiltForDockedLeft != dockedLeft ||
            arcBuiltAccentColor != config.accent.colorInt

    fun onConfigurationChanged() {
        if (isArcOpenState) {
            closeQuickArc()
        }
        val container = orbWindowContainer
        val lp = orbParams
        if (isOrbAdded && container != null && lp != null) {
            val screenW = getDisplayWidthPx()
            val screenH = getDisplayHeightPx()
            if (orbVisualState == OrbVisualState.TUCKED_CRESCENT) {
                val hitW = dpToPx(TUCKED_HITBOX_DP)
                val hitH = dpToPx(TUCKED_HITBOX_HEIGHT_DP)
                val minY = dpToPx(ORB_SAFE_TOP_DP)
                val maxY = (screenH - hitH - dpToPx(ORB_SAFE_BOTTOM_DP)).coerceAtLeast(minY)
                lp.gravity = Gravity.START or Gravity.TOP
                lp.width = hitW
                lp.height = hitH
                lp.x = if (isDockedLeft) 0 else (screenW - hitW).coerceAtLeast(0)
                lp.y = (minY + ((maxY - minY) * orbYFraction)).roundToInt().coerceIn(minY, maxY)
                updateCircleViewGravity()
                orbCircleView?.background = buildCrescentDrawable(config.accent.colorInt, isDockedLeft)
                try {
                    windowManager.updateViewLayout(container, lp)
                } catch (_: Exception) {
                    // Ignore if detached during rotation
                }
            } else {
                val sizePx = dpToPx(config.sizeDp.toFloat())
                val winHeightPx = sizePx + dpToPx(ORB_TOUCH_PAD_DP * 2f)
                val winWidthPx = fullOrbWindowWidthPx(sizePx)
                val minY = dpToPx(ORB_SAFE_TOP_DP)
                val maxY = (screenH - winHeightPx - dpToPx(ORB_SAFE_BOTTOM_DP)).coerceAtLeast(minY)
                lp.gravity = Gravity.START or Gravity.TOP
                lp.width = winWidthPx
                lp.height = winHeightPx
                lp.x = if (isDockedLeft) 0 else (screenW - winWidthPx).coerceAtLeast(0)
                lp.y = (minY + ((maxY - minY) * orbYFraction)).roundToInt().coerceIn(minY, maxY)
                updateCircleViewGravity()
                orbCircleView?.translationX = awakeTranslationXPx()
                try {
                    windowManager.updateViewLayout(container, lp)
                } catch (_: Exception) {
                    // Ignore if detached during rotation
                }
            }
        }
    }

    fun destroy() {
        cancelAutoTuck()
        mainHandler.removeCallbacks(preInflateArcRunnable)
        snapAnimator?.cancel()
        snapAnimator = null
        unregisterTorchCallback()

        arcAnimGeneration++
        arcRoot?.animate()?.setListener(null)?.cancel()
        arcRoot?.setLayerType(View.LAYER_TYPE_NONE, null)
        if (isArcAdded) {
            arcRoot?.let { view ->
                try {
                    windowManager.removeView(view)
                } catch (_: Exception) {
                    // Already detached
                }
            }
            isArcAdded = false
        }
        arcRoot = null
        arcParams = null
        arcSlotViews.clear()
        arcSlotCircleHosts.clear()
        arcSlotCentersRelPx.clear()
        arcHudSwitchChip = null
        arcHudChipCenterRelPx = null
        swipeHoveredSlotIndex = HOVER_NONE
        isArcOpenState = false
        isArcClosing = false

        orbTuckGeneration++
        tuckAnimator?.cancel()
        tuckAnimator = null
        orbCircleView?.animate()?.setListener(null)?.cancel()
        orbEmblemView?.animate()?.cancel()
        if (isOrbAdded) {
            orbWindowContainer?.let { view ->
                try {
                    windowManager.removeView(view)
                } catch (_: Exception) {
                    // Already detached
                }
            }
            isOrbAdded = false
        }
        orbWindowContainer = null
        orbCircleView = null
        orbBgDrawable = null
        orbEmblemView = null
        orbParams = null
        orbVisualState = OrbVisualState.EXPANDED_ORB
        isOrbTucked = false
    }

    private fun ensureOrbAttached() {
        if (isOrbAdded && orbWindowContainer != null) return
        if (!Settings.canDrawOverlays(context)) return

        registerTorchCallbackIfAvailable()

        val sizePx = dpToPx(config.sizeDp.toFloat())
        val padPx = dpToPx(ORB_TOUCH_PAD_DP)
        val winWidthPx = fullOrbWindowWidthPx(sizePx)
        val winHeightPx = sizePx + padPx * 2
        val accentColor = config.accent.colorInt

        val bgDrawable = buildOrbGlassDrawable(accentColor)
        orbBgDrawable = bgDrawable

        val emblem = ShieldOrbEmblemView(context, accentColor).apply {
            val emblemSize = (sizePx * 0.56f).roundToInt().coerceAtLeast(dpToPx(20f))
            layoutParams = FrameLayout.LayoutParams(emblemSize, emblemSize, Gravity.CENTER)
        }
        orbEmblemView = emblem

        val circleGravity = if (isDockedLeft) {
            Gravity.START or Gravity.CENTER_VERTICAL
        } else {
            Gravity.END or Gravity.CENTER_VERTICAL
        }
        val circleView = FrameLayout(context).apply {
            background = bgDrawable
            elevation = dpToPx(6f).toFloat()
            clipToOutline = true
            outlineProvider = ovalOutlineProvider
            layoutParams = FrameLayout.LayoutParams(sizePx, sizePx, circleGravity)
            translationX = awakeTranslationXPx()
            addView(emblem)
        }
        orbCircleView = circleView

        // Outer clip container stays flush against screen edge so WindowManager never clamps tucking
        val container = FrameLayout(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            clipChildren = true
            clipToPadding = true
            isClickable = true
            contentDescription = "Open Shield Orb"
            addView(circleView)
        }

        val screenW = getDisplayWidthPx()
        val screenH = getDisplayHeightPx()
        val minY = dpToPx(ORB_SAFE_TOP_DP)
        val maxY = (screenH - winHeightPx - dpToPx(ORB_SAFE_BOTTOM_DP)).coerceAtLeast(minY)
        val startY = (minY + ((maxY - minY) * orbYFraction)).roundToInt().coerceIn(minY, maxY)

        val params = WindowManager.LayoutParams(
            winWidthPx,
            winHeightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            x = if (isDockedLeft) 0 else (screenW - winWidthPx).coerceAtLeast(0)
            y = startY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val touchSlopPx = dpToPx(8f)
        val swipeTriggerSlopPx = dpToPx(10f)
        val hitRadiusPx = dpToPx(50f).toFloat()
        container.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startYPos = 0
            private var startRawX = 0f
            private var startRawY = 0f
            private var moved = false
            private var isLongPressDrag = false
            private var isSwipeSelecting = false
            private val longPressRunnable = Runnable {
                if (!moved && !isSwipeSelecting) {
                    isLongPressDrag = true
                    isDragging = true
                    performSubtleHaptic(container)
                    visualTouchScaleTarget(circleView, 1.08f, 90L)
                }
            }

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val lp = orbParams ?: return false
                return when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        snapAnimator?.cancel()
                        cancelAutoTuck()
                        mainHandler.removeCallbacks(longPressRunnable)
                        wakeOrb(animate = true)
                        startX = lp.x
                        startYPos = lp.y
                        startRawX = event.rawX
                        startRawY = event.rawY
                        moved = false
                        isLongPressDrag = false
                        isSwipeSelecting = false
                        isDragging = false
                        swipeHoveredSlotIndex = HOVER_NONE
                        visualTouchScaleTarget(circleView, 0.92f, 80L)
                        if (config.gesture == ShieldOrbGesture.SWIPE) {
                            mainHandler.postDelayed(longPressRunnable, SWIPE_LONG_PRESS_DRAG_MS)
                        }
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - startRawX
                        val dy = event.rawY - startRawY
                        val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()

                        if (config.gesture == ShieldOrbGesture.SWIPE && !isLongPressDrag) {
                            if (!isSwipeSelecting && dist > swipeTriggerSlopPx) {
                                mainHandler.removeCallbacks(longPressRunnable)
                                isSwipeSelecting = true
                                moved = true
                                if (!isArcOpenState) {
                                    openQuickArc()
                                }
                                performSubtleHaptic(container)
                            }
                            if (isSwipeSelecting) {
                                val nextHover = findHoveredArcSlot(event.rawX, event.rawY, hitRadiusPx)
                                if (nextHover != swipeHoveredSlotIndex) {
                                    swipeHoveredSlotIndex = nextHover
                                    applyArcHoverVisuals(nextHover)
                                    if (nextHover != HOVER_NONE) {
                                        performSubtleHaptic(container)
                                    }
                                }
                            }
                            return true
                        }

                        if (!moved && (abs(dx) > touchSlopPx || abs(dy) > touchSlopPx)) {
                            mainHandler.removeCallbacks(longPressRunnable)
                            moved = true
                            isDragging = true
                            if (isArcOpenState) {
                                closeQuickArc()
                            }
                        }
                        if (moved && isOrbAdded) {
                            val sW = getDisplayWidthPx()
                            val sH = getDisplayHeightPx()
                            val curWinW = lp.width
                            val curWinH = lp.height
                            val minX = 0
                            val maxX = (sW - curWinW).coerceAtLeast(minX)
                            val minTop = dpToPx(ORB_SAFE_TOP_DP)
                            val maxTop = (sH - curWinH - dpToPx(ORB_SAFE_BOTTOM_DP)).coerceAtLeast(minTop)
                            lp.x = (startX + dx.roundToInt()).coerceIn(minX, maxX)
                            lp.y = (startYPos + dy.roundToInt()).coerceIn(minTop, maxTop)
                            updateYFraction(lp.y, minTop, maxTop)
                            try {
                                windowManager.updateViewLayout(container, lp)
                            } catch (_: Exception) {
                                // Safely ignore if detached
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        mainHandler.removeCallbacks(longPressRunnable)
                        circleView.animate()
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .setDuration(140L)
                            .setInterpolator(OvershootInterpolator(1.5f))
                            .start()
                        isDragging = false
                        if (isSwipeSelecting) {
                            val chosen = swipeHoveredSlotIndex
                            swipeHoveredSlotIndex = HOVER_NONE
                            applyArcHoverVisuals(HOVER_NONE)
                            isSwipeSelecting = false
                            when {
                                chosen in 0 until HyperShieldSettingsState.SHIELD_ORB_SLOT_COUNT -> {
                                    val slots = config.slots.ifEmpty { HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS }
                                    val slot = slots.getOrElse(chosen) { HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS[chosen] }
                                    executeOrbSlotAction(slot)
                                    if (slot.type == ShieldOrbActionType.TORCH ||
                                        slot.type == ShieldOrbActionType.TOGGLE_FPS ||
                                        slot.type == ShieldOrbActionType.CYCLE_DNS ||
                                        slot.type == ShieldOrbActionType.CYCLE_HZ ||
                                        slot.type == ShieldOrbActionType.CYCLE_ANIM ||
                                        slot.type == ShieldOrbActionType.CYCLE_CALL_BLOCK ||
                                        slot.type == ShieldOrbActionType.TOGGLE_DND
                                    ) {
                                        closeQuickArcIfAutoClose()
                                    }
                                }
                                chosen == HOVER_HUD_CHIP -> {
                                    closeQuickArc {
                                        callbacks.onSwitchToHudMode()
                                    }
                                }
                                else -> closeQuickArcIfAutoClose()
                            }
                            scheduleAutoTuck()
                        } else if (moved) {
                            snapOrbToNearestEdge()
                            scheduleAutoTuck()
                        } else {
                            v.performClick()
                            callbacks.onOrbPrimaryTap()
                        }
                        isLongPressDrag = false
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        mainHandler.removeCallbacks(longPressRunnable)
                        visualTouchScaleTarget(circleView, 1.0f, 100L)
                        isDragging = false
                        if (isSwipeSelecting) {
                            swipeHoveredSlotIndex = HOVER_NONE
                            applyArcHoverVisuals(HOVER_NONE)
                            isSwipeSelecting = false
                            closeQuickArcIfAutoClose()
                        } else if (moved) {
                            snapOrbToNearestEdge()
                        }
                        isLongPressDrag = false
                        scheduleAutoTuck()
                        true
                    }
                    else -> false
                }
            }
        })

        orbWindowContainer = container
        orbParams = params
        orbVisualState = OrbVisualState.EXPANDED_ORB
        isOrbTucked = false
        try {
            windowManager.addView(container, params)
            isOrbAdded = true
            scheduleAutoTuck()
            mainHandler.removeCallbacks(preInflateArcRunnable)
            mainHandler.post(preInflateArcRunnable)
        } catch (_: Exception) {
            isOrbAdded = false
            orbWindowContainer = null
            orbCircleView = null
            orbBgDrawable = null
            orbEmblemView = null
            orbParams = null
        }
    }

    private fun fullOrbWindowWidthPx(sizePx: Int): Int =
        (sizePx + dpToPx(ORB_EDGE_MARGIN_DP) + dpToPx(ORB_TOUCH_PAD_DP)).coerceAtLeast(dpToPx(TUCKED_HITBOX_DP))

    private fun awakeTranslationXPx(): Float {
        val marginPx = dpToPx(ORB_EDGE_MARGIN_DP).toFloat()
        return if (isDockedLeft) marginPx else -marginPx
    }

    private fun updateCircleViewGravity() {
        val circleView = orbCircleView ?: return
        val lp = circleView.layoutParams as? FrameLayout.LayoutParams ?: return
        val targetGravity = if (isDockedLeft) {
            Gravity.START or Gravity.CENTER_VERTICAL
        } else {
            Gravity.END or Gravity.CENTER_VERTICAL
        }
        if (lp.gravity != targetGravity) {
            lp.gravity = targetGravity
            circleView.layoutParams = lp
        }
    }

    private fun visualTouchScaleTarget(view: View, scale: Float, durationMs: Long) {
        view.animate().scaleX(scale).scaleY(scale).setDuration(durationMs).start()
    }

    private fun applyOrbAppearance(sizeChanged: Boolean) {
        val accentColor = config.accent.colorInt
        orbBgDrawable?.setStroke(dpToPx(1.2f), blendAccentRim(accentColor))
        orbEmblemView?.updateAccentColor(accentColor)

        val container = orbWindowContainer ?: return
        val circleView = orbCircleView ?: return
        val emblem = orbEmblemView ?: return
        val lp = orbParams ?: return
        if (!isOrbAdded) return

        if (orbVisualState == OrbVisualState.TUCKED_CRESCENT) {
            circleView.background = buildCrescentDrawable(accentColor, isDockedLeft)
            return
        }

        if (sizeChanged) {
            val sizePx = dpToPx(config.sizeDp.toFloat())
            val winHeightPx = sizePx + dpToPx(ORB_TOUCH_PAD_DP * 2f)
            val winWidthPx = fullOrbWindowWidthPx(sizePx)
            val circleGravity = if (isDockedLeft) {
                Gravity.START or Gravity.CENTER_VERTICAL
            } else {
                Gravity.END or Gravity.CENTER_VERTICAL
            }
            circleView.layoutParams = FrameLayout.LayoutParams(sizePx, sizePx, circleGravity)
            circleView.translationX = awakeTranslationXPx()
            val emblemSize = (sizePx * 0.56f).roundToInt().coerceAtLeast(dpToPx(20f))
            emblem.layoutParams = FrameLayout.LayoutParams(emblemSize, emblemSize, Gravity.CENTER)

            val screenW = getDisplayWidthPx()
            val screenH = getDisplayHeightPx()
            val minY = dpToPx(ORB_SAFE_TOP_DP)
            val maxY = (screenH - winHeightPx - dpToPx(ORB_SAFE_BOTTOM_DP)).coerceAtLeast(minY)
            lp.width = winWidthPx
            lp.height = winHeightPx
            lp.x = if (isDockedLeft) 0 else (screenW - winWidthPx).coerceAtLeast(0)
            lp.y = lp.y.coerceIn(minY, maxY)
            try {
                windowManager.updateViewLayout(container, lp)
            } catch (_: Exception) {
                // Ignore if detached
            }
        }
    }

    private fun snapOrbToNearestEdge() {
        val container = orbWindowContainer ?: return
        val lp = orbParams ?: return
        if (!isOrbAdded) return

        val screenW = getDisplayWidthPx()
        val centerX = lp.x + lp.width / 2
        val snapLeft = centerX <= screenW / 2
        val sideChanged = snapLeft != isDockedLeft
        isDockedLeft = snapLeft
        if (sideChanged) {
            updateCircleViewGravity()
        }
        val targetX = if (snapLeft) 0 else (screenW - lp.width).coerceAtLeast(0)
        val startX = lp.x
        orbCircleView?.animate()
            ?.translationX(awakeTranslationXPx())
            ?.setDuration(EDGE_SNAP_DURATION_MS)
            ?.setInterpolator(CRESCENT_EASE_INTERPOLATOR)
            ?.start()
        if (startX == targetX) return

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(startX, targetX).apply {
            duration = EDGE_SNAP_DURATION_MS
            interpolator = MORPH_INTERPOLATOR
            addUpdateListener { anim ->
                if (!isOrbAdded || orbWindowContainer !== container) return@addUpdateListener
                lp.x = anim.animatedValue as Int
                try {
                    windowManager.updateViewLayout(container, lp)
                } catch (_: Exception) {
                    // Safely ignore if detached
                }
            }
            start()
        }
    }

    private fun cancelAutoTuck() {
        mainHandler.removeCallbacks(autoTuckRunnable)
        isAutoTuckScheduled = false
    }

    private fun scheduleAutoTuck() {
        mainHandler.removeCallbacks(autoTuckRunnable)
        isAutoTuckScheduled = false
        if (!isOrbAdded || isDragging || isArcOpenState || callbacks.isAnyModePanelOpen()) return
        if (orbVisualState == OrbVisualState.TUCKED_CRESCENT) return
        isAutoTuckScheduled = true
        mainHandler.postDelayed(autoTuckRunnable, AUTO_TUCK_DELAY_MS)
    }

    private fun wakeOrb(animate: Boolean) {
        val container = orbWindowContainer ?: return
        val circleView = orbCircleView ?: return
        val emblem = orbEmblemView
        val lp = orbParams ?: return
        val wasCrescent = orbVisualState == OrbVisualState.TUCKED_CRESCENT
        orbTuckGeneration++
        tuckAnimator?.cancel()
        tuckAnimator = null
        circleView.animate().setListener(null).cancel()
        emblem?.animate()?.cancel()

        orbVisualState = OrbVisualState.EXPANDED_ORB
        isOrbTucked = false

        val sizePx = dpToPx(config.sizeDp.toFloat())
        val fullW = fullOrbWindowWidthPx(sizePx)
        val fullH = sizePx + dpToPx(ORB_TOUCH_PAD_DP * 2f)
        val targetTx = awakeTranslationXPx()
        val circleGravity = if (isDockedLeft) {
            Gravity.START or Gravity.CENTER_VERTICAL
        } else {
            Gravity.END or Gravity.CENTER_VERTICAL
        }

        val currentCenterY = lp.y + lp.height / 2
        val screenW = getDisplayWidthPx()
        val screenH = getDisplayHeightPx()
        val minY = dpToPx(ORB_SAFE_TOP_DP)
        val maxY = (screenH - fullH - dpToPx(ORB_SAFE_BOTTOM_DP)).coerceAtLeast(minY)
        val targetX = if (isDockedLeft) 0 else (screenW - fullW).coerceAtLeast(0)
        val targetY = (currentCenterY - fullH / 2).coerceIn(minY, maxY)

        if (wasCrescent || lp.width != fullW || lp.height != fullH || lp.x != targetX) {
            lp.width = fullW
            lp.height = fullH
            lp.x = targetX
            lp.y = targetY
            updateYFraction(lp.y, minY, maxY)
            circleView.background = orbBgDrawable ?: buildOrbGlassDrawable(config.accent.colorInt).also { orbBgDrawable = it }
            circleView.outlineProvider = ovalOutlineProvider
            circleView.clipToOutline = true
            circleView.elevation = dpToPx(6f).toFloat()
            circleView.layoutParams = FrameLayout.LayoutParams(sizePx, sizePx, circleGravity)
            if (isOrbAdded) {
                try {
                    windowManager.updateViewLayout(container, lp)
                } catch (_: Exception) {
                    // Safely ignore if detached
                }
            }
        }

        emblem?.visibility = View.VISIBLE
        emblem?.alpha = 1f
        circleView.translationX = targetTx
        circleView.alpha = 1.0f

        if (animate && wasCrescent) {
            circleView.scaleX = 0.72f
            circleView.scaleY = 0.72f
            circleView.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(WAKE_ANIM_DURATION_MS)
                .setInterpolator(CRESCENT_EASE_INTERPOLATOR)
                .start()
        } else {
            circleView.scaleX = 1f
            circleView.scaleY = 1f
        }
    }

    private fun applyOrbIdleState(tuck: Boolean, animate: Boolean) {
        val container = orbWindowContainer ?: return
        val circleView = orbCircleView ?: return
        val emblem = orbEmblemView
        val lp = orbParams ?: return
        if (!isOrbAdded) return

        val shouldTuck = tuck || (isFullscreenMode && config.moveAsideFullscreen)
        val gen = ++orbTuckGeneration
        tuckAnimator?.cancel()
        tuckAnimator = null
        circleView.animate().setListener(null).cancel()
        emblem?.animate()?.cancel()

        if (!shouldTuck) {
            wakeOrb(animate = animate)
            circleView.alpha = config.idleOpacity.coerceIn(
                HyperShieldSettingsState.MIN_SHIELD_ORB_IDLE_OPACITY,
                HyperShieldSettingsState.MAX_SHIELD_ORB_IDLE_OPACITY,
            )
            return
        }

        orbVisualState = OrbVisualState.TUCKED_CRESCENT
        isOrbTucked = true

        val crescentW = dpToPx(CRESCENT_WIDTH_DP)
        val crescentH = dpToPx(CRESCENT_HEIGHT_DP)
        val hitW = dpToPx(TUCKED_HITBOX_DP)
        val hitH = dpToPx(TUCKED_HITBOX_HEIGHT_DP)
        val targetAlpha = config.idleOpacity.coerceIn(MIN_CRESCENT_ALPHA, 1.0f)
        val circleGravity = if (isDockedLeft) {
            Gravity.START or Gravity.CENTER_VERTICAL
        } else {
            Gravity.END or Gravity.CENTER_VERTICAL
        }

        val currentCenterY = lp.y + lp.height / 2
        val screenW = getDisplayWidthPx()
        val screenH = getDisplayHeightPx()
        val minY = dpToPx(ORB_SAFE_TOP_DP)
        val maxY = (screenH - hitH - dpToPx(ORB_SAFE_BOTTOM_DP)).coerceAtLeast(minY)
        val tuckedX = if (isDockedLeft) 0 else (screenW - hitW).coerceAtLeast(0)
        val tuckedY = (currentCenterY - hitH / 2).coerceIn(minY, maxY)

        // Immediately hide inner shield icon and switch to sleek half-pill crescent drawable
        emblem?.visibility = View.GONE
        emblem?.alpha = 0f
        circleView.background = buildCrescentDrawable(config.accent.colorInt, isDockedLeft)
        circleView.outlineProvider = ViewOutlineProvider.BACKGROUND
        circleView.clipToOutline = false
        circleView.elevation = 0f

        val tuckedTx = if (isDockedLeft) -dpToPx(1.5f).toFloat() else dpToPx(1.5f).toFloat()

        val commitTuckedWindowLayout = {
            if (isOrbAdded && orbWindowContainer === container && orbVisualState == OrbVisualState.TUCKED_CRESCENT) {
                circleView.layoutParams = FrameLayout.LayoutParams(crescentW, crescentH, circleGravity)
                circleView.translationX = tuckedTx
                circleView.scaleX = 1f
                circleView.scaleY = 1f
                circleView.alpha = targetAlpha
                circleView.requestLayout()
                lp.width = hitW
                lp.height = hitH
                lp.x = tuckedX
                lp.y = tuckedY
                updateYFraction(lp.y, minY, maxY)
                try {
                    windowManager.updateViewLayout(container, lp)
                } catch (_: Exception) {
                    // Safely ignore if detached
                }
            }
        }

        if (!animate) {
            commitTuckedWindowLayout()
            return
        }

        val startW = circleView.width.takeIf { it > 0 } ?: dpToPx(config.sizeDp.toFloat())
        val startH = circleView.height.takeIf { it > 0 } ?: dpToPx(config.sizeDp.toFloat())
        val startTx = circleView.translationX
        val startAlpha = circleView.alpha

        tuckAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TUCK_ANIM_DURATION_MS
            interpolator = CRESCENT_EASE_INTERPOLATOR
            addUpdateListener { anim ->
                if (gen != orbTuckGeneration || orbVisualState != OrbVisualState.TUCKED_CRESCENT) return@addUpdateListener
                val f = anim.animatedValue as Float
                val curW = (startW + (crescentW - startW) * f).roundToInt().coerceAtLeast(1)
                val curH = (startH + (crescentH - startH) * f).roundToInt().coerceAtLeast(1)
                val cLp = circleView.layoutParams as? FrameLayout.LayoutParams ?: return@addUpdateListener
                cLp.width = curW
                cLp.height = curH
                cLp.gravity = circleGravity
                circleView.layoutParams = cLp
                circleView.translationX = startTx + (tuckedTx - startTx) * f
                circleView.alpha = startAlpha + (targetAlpha - startAlpha) * f
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    tuckAnimator = null
                    if (!cancelled && gen == orbTuckGeneration && orbVisualState == OrbVisualState.TUCKED_CRESCENT) {
                        commitTuckedWindowLayout()
                    }
                }
            })
            start()
        }
    }

    private fun updateYFraction(currentY: Int, minY: Int, maxY: Int) {
        val span = (maxY - minY).coerceAtLeast(1)
        orbYFraction = ((currentY - minY).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    private fun ensureArcAttached(): FrameLayout? {
        arcRoot?.let { if (isArcAdded) return it }
        if (!Settings.canDrawOverlays(context)) return null

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            clipChildren = false
            clipToPadding = false
            visibility = View.GONE
            alpha = 0f
            setOnTouchListener { _, event ->
                if (isArcOpenState && event.action == MotionEvent.ACTION_OUTSIDE) {
                    if (config.closeOrbOnOutsideTap) {
                        closeQuickArc()
                        true
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
        }

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        val params = WindowManager.LayoutParams(
            dpToPx(ARC_WIDTH_DP),
            dpToPx(ARC_HEIGHT_DP),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        arcRoot = root
        arcParams = params
        return try {
            windowManager.addView(root, params)
            isArcAdded = true
            rebuildArcContents()
            root
        } catch (_: Exception) {
            isArcAdded = false
            arcRoot = null
            arcParams = null
            null
        }
    }

    private fun rebuildArcContents() {
        val root = arcRoot ?: return
        root.removeAllViews()
        arcSlotViews.clear()
        arcSlotCircleHosts.clear()
        arcSlotIconViews.clear()
        arcSlotLabelViews.clear()
        arcSlotCentersRelPx.clear()
        arcHudSwitchChip = null
        arcHudChipCenterRelPx = null
        arcSlotsDirty = false

        val arcW = dpToPx(ARC_WIDTH_DP)
        val arcH = dpToPx(ARC_HEIGHT_DP)
        val accentColor = config.accent.colorInt
        val dockLeft = isDockedLeft
        val dir = if (dockLeft) 1f else -1f
        arcBuiltForDockedLeft = dockLeft
        arcBuiltAccentColor = accentColor

        // Virtual orb center sits outside the arc edge so the arc wraps around the orb cleanly
        val originOffsetOutsidePx = dpToPx((config.sizeDp / 2f) + ARC_ORB_GAP_DP)
        val originX = if (dockLeft) -originOffsetOutsidePx.toFloat() else (arcW + originOffsetOutsidePx).toFloat()
        val originY = arcH / 2f
        val radiusPx = dpToPx(ARC_RADIUS_DP).toFloat()
        val anglesDeg = floatArrayOf(-68f, -34f, 0f, 34f, 68f)
        val slotItemW = dpToPx(56f)
        val slotItemH = dpToPx(60f)

        val slots = config.slots.ifEmpty { HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS }
        for (i in 0 until HyperShieldSettingsState.SHIELD_ORB_SLOT_COUNT) {
            val slot = slots.getOrElse(i) { HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS[i] }
            val rad = Math.toRadians(anglesDeg[i].toDouble())
            val centerX = originX + (dir * radiusPx * cos(rad).toFloat())
            val centerY = originY + (radiusPx * sin(rad).toFloat())
            val leftPx = (centerX - slotItemW / 2f).roundToInt().coerceIn(0, (arcW - slotItemW).coerceAtLeast(0))
            val topPx = (centerY - slotItemH / 2f).roundToInt().coerceIn(0, (arcH - slotItemH).coerceAtLeast(0))

            val built = buildArcSlotButton(slot, accentColor, slotItemW)
            built.container.layoutParams = FrameLayout.LayoutParams(slotItemW, slotItemH).apply {
                leftMargin = leftPx
                topMargin = topPx
            }
            root.addView(built.container)
            arcSlotViews.add(built.container)
            arcSlotCircleHosts.add(built.circleHost)
            arcSlotIconViews.add(built.iconView)
            arcSlotLabelViews.add(built.labelView)
            arcSlotCentersRelPx.add((leftPx + slotItemW / 2f) to (topPx + dpToPx(21f).toFloat()))
        }

        // Compact "HUD" mode-switch chip right beside the orb
        val chipW = dpToPx(54f)
        val chipH = dpToPx(32f)
        val chipLeft = if (dockLeft) dpToPx(4f) else (arcW - chipW - dpToPx(4f)).coerceAtLeast(0)
        val chipTop = (originY - chipH / 2f).roundToInt()
        val hudChip = TextView(context).apply {
            text = if (dockLeft) "HUD ›" else "‹ HUD"
            gravity = Gravity.CENTER
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 1
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(16f).toFloat()
                setColor(COLOR_ARC_CHIP_BG)
                setStroke(dpToPx(1.1f), blendAccentRim(accentColor))
            }
            elevation = dpToPx(5f).toFloat()
            layoutParams = FrameLayout.LayoutParams(chipW, chipH).apply {
                leftMargin = chipLeft
                topMargin = chipTop
            }
            setOnClickListener {
                animateQuickTap(this)
                closeQuickArc {
                    callbacks.onSwitchToHudMode()
                }
            }
        }
        arcHudSwitchChip = hudChip
        arcHudChipCenterRelPx = (chipLeft + chipW / 2f) to (chipTop + chipH / 2f)
        root.addView(hudChip)
    }

    private fun refreshArcSlotVisualsInPlace() {
        val accentColor = config.accent.colorInt
        val slots = config.slots.ifEmpty { HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS }
        val strokeInactive = Color.parseColor("#3DFFFFFF")
        for (i in arcSlotCircleHosts.indices) {
            val slot = slots.getOrNull(i) ?: continue
            val isActive = isSlotCurrentlyActive(slot.type)
            val host = arcSlotCircleHosts[i]
            (host.background as? GradientDrawable)?.apply {
                setColor(if (isActive) withAlpha(accentColor, 0.26f) else COLOR_ORB_GLASS_BG)
                setStroke(
                    dpToPx(if (isActive) 1.4f else 1.0f),
                    if (isActive) accentColor else strokeInactive,
                )
            }
            val iconColor = if (isActive) accentColor else COLOR_TEXT_PRIMARY
            arcSlotIconViews.getOrNull(i)?.updateTintColor(iconColor)
            val labelView = arcSlotLabelViews.getOrNull(i) ?: continue
            if (slot.type != ShieldOrbActionType.APP || slot.appPackage.isBlank()) {
                val nextLabel = resolveSlotShortLabel(slot.type)
                if (labelView.text != nextLabel) {
                    labelView.text = nextLabel
                    arcSlotViews.getOrNull(i)?.contentDescription = nextLabel
                }
            }
            labelView.setTextColor(if (isActive) accentColor else COLOR_TEXT_PRIMARY)
        }
    }

    private data class BuiltArcSlot(
        val container: LinearLayout,
        val circleHost: FrameLayout,
        val iconView: OrbActionIconView?,
        val labelView: TextView,
    )

    private fun buildArcSlotButton(
        slot: ShieldOrbSlot,
        accentColor: Int,
        containerWidthPx: Int,
    ): BuiltArcSlot {
        val isActive = isSlotCurrentlyActive(slot.type)
        val circleSizePx = dpToPx(42f)
        val circleBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (isActive) withAlpha(accentColor, 0.26f) else COLOR_ORB_GLASS_BG)
            setStroke(
                dpToPx(if (isActive) 1.4f else 1.0f),
                if (isActive) accentColor else Color.parseColor("#3DFFFFFF"),
            )
        }

        val circleHost = FrameLayout(context).apply {
            background = circleBg
            elevation = dpToPx(5f).toFloat()
            clipToOutline = true
            outlineProvider = ovalOutlineProvider
            layoutParams = LinearLayout.LayoutParams(circleSizePx, circleSizePx).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }

        val labelText: String
        var iconView: OrbActionIconView? = null
        if (slot.type == ShieldOrbActionType.APP && slot.appPackage.isNotBlank()) {
            val loadedIcon = loadAppIcon(slot.appPackage)
            val appName = loadAppLabel(slot.appPackage)
            labelText = appName
            if (loadedIcon != null) {
                val img = ImageView(context).apply {
                    setImageDrawable(loadedIcon)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    val inset = dpToPx(4f)
                    setPadding(inset, inset, inset, inset)
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                    )
                }
                circleHost.addView(img)
            } else {
                iconView = buildGlyphView(ShieldOrbActionType.APP, if (isActive) accentColor else COLOR_TEXT_PRIMARY)
                circleHost.addView(iconView)
            }
        } else {
            labelText = resolveSlotShortLabel(slot.type)
            val iconColor = if (isActive) accentColor else COLOR_TEXT_PRIMARY
            iconView = buildGlyphView(slot.type, iconColor)
            circleHost.addView(iconView)
        }

        val labelView = TextView(context).apply {
            text = labelText
            gravity = Gravity.CENTER
            setTextColor(if (isActive) accentColor else COLOR_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.2f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dpToPx(4f), dpToPx(1f), dpToPx(4f), dpToPx(1f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(7f).toFloat()
                setColor(Color.parseColor("#C409090B"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dpToPx(2f)
                maxWidthOrConstrain(containerWidthPx)
            }
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            isClickable = true
            contentDescription = labelText
            addView(circleHost)
            addView(labelView)
            setOnClickListener {
                animateQuickTap(circleHost)
                executeOrbSlotAction(slot)
            }
        }
        return BuiltArcSlot(container, circleHost, iconView, labelView)
    }

    private fun findHoveredArcSlot(rawX: Float, rawY: Float, hitRadiusPx: Float): Int {
        val lp = arcParams ?: return HOVER_NONE
        val root = arcRoot ?: return HOVER_NONE
        val loc = IntArray(2)
        root.getLocationOnScreen(loc)
        val winX = if (loc[0] != 0 || loc[1] != 0) loc[0].toFloat() else lp.x.toFloat()
        val winY = if (loc[0] != 0 || loc[1] != 0) loc[1].toFloat() else lp.y.toFloat()

        var bestIndex = HOVER_NONE
        var bestDist = hitRadiusPx
        for (i in arcSlotCentersRelPx.indices) {
            val (cxRel, cyRel) = arcSlotCentersRelPx[i]
            val dist = kotlin.math.hypot((rawX - (winX + cxRel)).toDouble(), (rawY - (winY + cyRel)).toDouble()).toFloat()
            if (dist < bestDist) {
                bestDist = dist
                bestIndex = i
            }
        }
        arcHudChipCenterRelPx?.let { (cxRel, cyRel) ->
            val dist = kotlin.math.hypot((rawX - (winX + cxRel)).toDouble(), (rawY - (winY + cyRel)).toDouble()).toFloat()
            if (dist < bestDist && dist < dpToPx(42f).toFloat()) {
                bestIndex = HOVER_HUD_CHIP
            }
        }
        return bestIndex
    }

    private fun applyArcHoverVisuals(hoveredIndex: Int) {
        val accentColor = config.accent.colorInt
        val slots = config.slots.ifEmpty { HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS }
        arcSlotCircleHosts.forEachIndexed { idx, host ->
            val isHovered = idx == hoveredIndex
            val slotType = slots.getOrNull(idx)?.type ?: ShieldOrbActionType.HOME
            val isActive = isSlotCurrentlyActive(slotType)
            val targetScale = if (isHovered) 1.24f else 1.0f
            host.animate().scaleX(targetScale).scaleY(targetScale).setDuration(90L).start()
            (host.background as? GradientDrawable)?.apply {
                setColor(
                    when {
                        isHovered -> withAlpha(accentColor, 0.36f)
                        isActive -> withAlpha(accentColor, 0.26f)
                        else -> COLOR_ORB_GLASS_BG
                    },
                )
                setStroke(
                    dpToPx(if (isHovered || isActive) 1.6f else 1.0f),
                    if (isHovered || isActive) accentColor else Color.parseColor("#3DFFFFFF"),
                )
            }
        }
        arcHudSwitchChip?.let { chip ->
            val chipHovered = hoveredIndex == HOVER_HUD_CHIP
            chip.animate().scaleX(if (chipHovered) 1.18f else 1f).scaleY(if (chipHovered) 1.18f else 1f).setDuration(90L).start()
            (chip.background as? GradientDrawable)?.setStroke(
                dpToPx(if (chipHovered) 1.8f else 1.1f),
                if (chipHovered) accentColor else blendAccentRim(accentColor),
            )
        }
    }

    private fun performSubtleHaptic(anchorView: View) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                } else {
                    vibrator.vibrate(VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE))
                }
                return
            }
        } catch (_: Throwable) {
            // Fall through to View haptic fallback
        }
        try {
            anchorView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } catch (_: Throwable) {
            // Safely ignore
        }
    }

    private fun LinearLayout.LayoutParams.maxWidthOrConstrain(maxW: Int) {
        if (maxW > 0) {
            this.width = maxW
        }
    }

    private fun buildGlyphView(type: ShieldOrbActionType, tintColor: Int): OrbActionIconView {
        val iconPx = dpToPx(20f)
        return OrbActionIconView(context, type, tintColor).apply {
            layoutParams = FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER)
        }
    }

    private fun isSlotCurrentlyActive(type: ShieldOrbActionType): Boolean = when (type) {
        ShieldOrbActionType.TORCH -> isTorchOn
        ShieldOrbActionType.TOGGLE_FPS -> callbacks.isFpsPillVisible()
        ShieldOrbActionType.CYCLE_CALL_BLOCK -> callbacks.currentCallBlockTarget() != CallBlockTarget.OFF
        ShieldOrbActionType.TOGGLE_DND -> {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.isNotificationPolicyAccessGranted == true &&
                nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        }
        else -> false
    }

    private fun resolveSlotShortLabel(type: ShieldOrbActionType): String = when (type) {
        ShieldOrbActionType.CYCLE_CALL_BLOCK -> {
            val t = callbacks.currentCallBlockTarget()
            if (t == CallBlockTarget.OFF) "Calls" else t.shortLabel
        }
        ShieldOrbActionType.TORCH -> if (isTorchOn) "On" else "Torch"
        ShieldOrbActionType.TOGGLE_FPS -> if (callbacks.isFpsPillVisible()) "FPS On" else "FPS"
        else -> type.shortLabel
    }

    private fun executeOrbSlotAction(slot: ShieldOrbSlot) {
        when (slot.type) {
            ShieldOrbActionType.HOME -> {
                closeQuickArcIfAutoClose()
                try {
                    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(homeIntent)
                } catch (_: Exception) {
                    Toast.makeText(context, "Unable to open Home Screen", Toast.LENGTH_SHORT).show()
                }
            }
            ShieldOrbActionType.APP -> {
                closeQuickArcIfAutoClose()
                val pkg = slot.appPackage.trim()
                if (pkg.isEmpty()) {
                    Toast.makeText(context, "Assign an app in Shield Orb settings", Toast.LENGTH_SHORT).show()
                    return
                }
                try {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (launchIntent != null) {
                        context.startActivity(launchIntent)
                    } else {
                        Toast.makeText(context, "App not available on this device", Toast.LENGTH_SHORT).show()
                    }
                } catch (_: Exception) {
                    Toast.makeText(context, "Unable to launch app", Toast.LENGTH_SHORT).show()
                }
            }
            ShieldOrbActionType.TORCH -> {
                toggleTorch()
            }
            ShieldOrbActionType.VOLUME -> {
                closeQuickArcIfAutoClose()
                try {
                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    audioManager?.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_SAME,
                        AudioManager.FLAG_SHOW_UI,
                    )
                } catch (_: Exception) {
                    Toast.makeText(context, "Unable to open volume panel", Toast.LENGTH_SHORT).show()
                }
            }
            ShieldOrbActionType.WIFI_SETTINGS -> {
                closeQuickArcIfAutoClose()
                try {
                    val wifiIntent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(wifiIntent)
                } catch (_: Exception) {
                    try {
                        context.startActivity(
                            Intent(Settings.ACTION_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            },
                        )
                    } catch (_: Exception) {
                        Toast.makeText(context, "Unable to open Wi-Fi Settings", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            ShieldOrbActionType.OPEN_HUD -> {
                closeQuickArc {
                    callbacks.onSwitchToHudMode()
                }
            }
            ShieldOrbActionType.TOGGLE_FPS -> {
                callbacks.onToggleFpsPill()
                refreshQuickArcState()
            }
            ShieldOrbActionType.CYCLE_DNS -> {
                callbacks.onCyclePrivateDns()
            }
            ShieldOrbActionType.CYCLE_HZ -> {
                callbacks.onCycleRefreshRate()
            }
            ShieldOrbActionType.CYCLE_ANIM -> {
                callbacks.onCycleAnimSpeed()
            }
            ShieldOrbActionType.CYCLE_CALL_BLOCK -> {
                callbacks.onCycleCallBlockTarget()
                val next = callbacks.currentCallBlockTarget()
                Toast.makeText(context, "Call Block: ${next.label}", Toast.LENGTH_SHORT).show()
                refreshQuickArcState()
            }
            ShieldOrbActionType.TRIM_RAM -> {
                callbacks.onTrimRam()
                closeQuickArcIfAutoClose()
            }
            ShieldOrbActionType.TOGGLE_DND -> {
                callbacks.onToggleDnd()
                mainHandler.postDelayed({ refreshQuickArcState() }, 120L)
            }
        }
    }

    private fun toggleTorch() {
        val cm = cameraManager
        if (cm == null) {
            Toast.makeText(context, "Flashlight unavailable", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val camId = torchCameraId ?: findRearFlashCameraId(cm).also { torchCameraId = it }
            if (camId == null) {
                Toast.makeText(context, "No flashlight hardware found", Toast.LENGTH_SHORT).show()
                return
            }
            val next = !isTorchOn
            cm.setTorchMode(camId, next)
            isTorchOn = next
            refreshQuickArcState()
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to toggle flashlight", Toast.LENGTH_SHORT).show()
        }
    }

    private fun findRearFlashCameraId(cm: CameraManager): String? {
        return try {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun registerTorchCallbackIfAvailable() {
        if (isTorchCallbackRegistered) return
        val cm = cameraManager ?: return
        try {
            if (torchCameraId == null) {
                torchCameraId = findRearFlashCameraId(cm)
            }
            cm.registerTorchCallback(torchCallback, mainHandler)
            isTorchCallbackRegistered = true
        } catch (_: Throwable) {
            // Safe ignore on restricted OEMs
        }
    }

    private fun unregisterTorchCallback() {
        if (!isTorchCallbackRegistered) return
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Throwable) {
            // Safe ignore
        }
        isTorchCallbackRegistered = false
    }

    private fun loadAppIcon(pkg: String): Drawable? =
        appIconCache.getOrPut(pkg) {
            try {
                context.packageManager.getApplicationIcon(pkg)
            } catch (_: Throwable) {
                null
            }
        }

    private fun loadAppLabel(pkg: String): String =
        appLabelCache.getOrPut(pkg) {
            try {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(appInfo).toString().trim().ifEmpty { pkg.substringAfterLast('.') }
            } catch (_: Throwable) {
                pkg.substringAfterLast('.').ifEmpty { "App" }
            }
        }

    private fun animateQuickTap(view: View) {
        view.animate().cancel()
        view.animate()
            .scaleX(0.88f)
            .scaleY(0.88f)
            .setDuration(65L)
            .withEndAction {
                view.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(140L)
                    .setInterpolator(OvershootInterpolator(1.6f))
                    .start()
            }
            .start()
    }

    private fun buildOrbGlassDrawable(accentColor: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(COLOR_ORB_GLASS_BG)
            setStroke(dpToPx(1.2f), blendAccentRim(accentColor))
        }

    private fun buildCrescentDrawable(accentColor: Int, dockedLeft: Boolean): GradientDrawable {
        val r = dpToPx(CRESCENT_CORNER_RADIUS_DP).toFloat()
        val radii = if (dockedLeft) {
            floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
        } else {
            floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
        }
        val strokeColor = if (config.accent == ShieldOrbAccent.PURE_WHITE) {
            COLOR_CRESCENT_RIM
        } else {
            withAlpha(blendAccentRim(accentColor), 0.56f)
        }
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = radii
            setColor(COLOR_CRESCENT_BG)
            setStroke(dpToPx(1.2f), strokeColor)
        }
    }

    private fun blendAccentRim(accentColor: Int): Int {
        val r = (Color.red(accentColor) * 0.65f + 255f * 0.35f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(accentColor) * 0.65f + 255f * 0.35f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(accentColor) * 0.65f + 255f * 0.35f).roundToInt().coerceIn(0, 255)
        return Color.argb(205, r, g, b)
    }

    private fun withAlpha(color: Int, alphaFraction: Float): Int =
        Color.argb(
            (alphaFraction.coerceIn(0f, 1f) * 255f).roundToInt(),
            Color.red(color),
            Color.green(color),
            Color.blue(color),
        )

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

    /**
     * Lightweight crisp vector shield emblem drawn directly on Canvas (zero blur, zero bitmaps).
     */
    private class ShieldOrbEmblemView(
        context: Context,
        private var accentColor: Int,
    ) : View(context) {

        private val shieldPath = Path()
        private val outerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val shieldStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        private val innerCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(72, 255, 255, 255)
            strokeCap = Paint.Cap.ROUND
        }

        fun updateAccentColor(nextColor: Int) {
            if (accentColor != nextColor) {
                accentColor = nextColor
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val cx = w / 2f
            val cy = h / 2f

            outerGlowPaint.color = Color.argb(
                44,
                Color.red(accentColor),
                Color.green(accentColor),
                Color.blue(accentColor),
            )
            canvas.drawCircle(cx, cy, minOf(w, h) * 0.44f, outerGlowPaint)

            val padX = w * 0.17f
            val topY = h * 0.13f
            val shoulderY = h * 0.25f
            val waistY = h * 0.56f
            val bottomY = h * 0.89f
            shieldPath.reset()
            shieldPath.moveTo(cx, topY)
            shieldPath.lineTo(w - padX, shoulderY)
            shieldPath.lineTo(w - padX, waistY)
            shieldPath.quadTo(w - padX, h * 0.77f, cx, bottomY)
            shieldPath.quadTo(padX, h * 0.77f, padX, waistY)
            shieldPath.lineTo(padX, shoulderY)
            shieldPath.close()

            shieldStrokePaint.strokeWidth = maxOf(2.4f, minOf(w, h) * 0.085f)
            shieldStrokePaint.color = accentColor
            canvas.drawPath(shieldPath, shieldStrokePaint)

            innerCorePaint.color = accentColor
            canvas.drawCircle(cx, cy + h * 0.02f, minOf(w, h) * 0.11f, innerCorePaint)

            sheenPaint.strokeWidth = maxOf(1.6f, minOf(w, h) * 0.055f)
            val arcRect = RectF(w * 0.10f, h * 0.08f, w * 0.90f, h * 0.54f)
            canvas.drawArc(arcRect, 208f, 124f, false, sheenPaint)
        }
    }

    /**
     * Crisp vector Canvas icons for each built-in Quick Arc shortcut slot (zero external drawables).
     */
    private class OrbActionIconView(
        context: Context,
        private val actionType: ShieldOrbActionType,
        private var tintColor: Int,
    ) : View(context) {

        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = tintColor
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = tintColor
        }
        private val path = Path()

        fun updateTintColor(nextColor: Int) {
            if (tintColor != nextColor) {
                tintColor = nextColor
                strokePaint.color = nextColor
                fillPaint.color = nextColor
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val s = minOf(w, h)
            val cx = w / 2f
            val cy = h / 2f
            strokePaint.strokeWidth = maxOf(2.2f, s * 0.095f)

            when (actionType) {
                ShieldOrbActionType.HOME -> {
                    path.reset()
                    path.moveTo(w * 0.15f, h * 0.50f)
                    path.lineTo(cx, h * 0.18f)
                    path.lineTo(w * 0.85f, h * 0.50f)
                    canvas.drawPath(path, strokePaint)
                    path.reset()
                    path.moveTo(w * 0.25f, h * 0.48f)
                    path.lineTo(w * 0.25f, h * 0.84f)
                    path.lineTo(w * 0.75f, h * 0.84f)
                    path.lineTo(w * 0.75f, h * 0.48f)
                    canvas.drawPath(path, strokePaint)
                }
                ShieldOrbActionType.TORCH -> {
                    path.reset()
                    path.moveTo(w * 0.56f, h * 0.12f)
                    path.lineTo(w * 0.24f, h * 0.54f)
                    path.lineTo(w * 0.50f, h * 0.54f)
                    path.lineTo(w * 0.42f, h * 0.88f)
                    path.lineTo(w * 0.76f, h * 0.44f)
                    path.lineTo(w * 0.50f, h * 0.44f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                }
                ShieldOrbActionType.VOLUME -> {
                    path.reset()
                    path.moveTo(w * 0.16f, h * 0.39f)
                    path.lineTo(w * 0.32f, h * 0.39f)
                    path.lineTo(w * 0.50f, h * 0.22f)
                    path.lineTo(w * 0.50f, h * 0.78f)
                    path.lineTo(w * 0.32f, h * 0.61f)
                    path.lineTo(w * 0.16f, h * 0.61f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                    canvas.drawArc(RectF(w * 0.48f, h * 0.32f, w * 0.70f, h * 0.68f), -55f, 110f, false, strokePaint)
                    canvas.drawArc(RectF(w * 0.46f, h * 0.18f, w * 0.86f, h * 0.82f), -55f, 110f, false, strokePaint)
                }
                ShieldOrbActionType.TOGGLE_FPS -> {
                    canvas.drawArc(RectF(w * 0.14f, h * 0.20f, w * 0.86f, h * 0.90f), 195f, 150f, false, strokePaint)
                    canvas.drawLine(cx, h * 0.62f, w * 0.69f, h * 0.35f, strokePaint)
                    canvas.drawCircle(cx, h * 0.62f, s * 0.08f, fillPaint)
                }
                ShieldOrbActionType.CYCLE_DNS -> {
                    canvas.drawCircle(cx, cy, s * 0.36f, strokePaint)
                    canvas.drawLine(w * 0.16f, cy, w * 0.84f, cy, strokePaint)
                    canvas.drawOval(RectF(w * 0.32f, h * 0.14f, w * 0.68f, h * 0.86f), strokePaint)
                }
                ShieldOrbActionType.CYCLE_HZ -> {
                    canvas.drawArc(RectF(w * 0.16f, h * 0.16f, w * 0.84f, h * 0.84f), -40f, 250f, false, strokePaint)
                    path.reset()
                    path.moveTo(w * 0.66f, h * 0.16f)
                    path.lineTo(w * 0.84f, h * 0.24f)
                    path.lineTo(w * 0.70f, h * 0.38f)
                    canvas.drawPath(path, strokePaint)
                }
                ShieldOrbActionType.CYCLE_ANIM -> {
                    path.reset()
                    path.moveTo(w * 0.22f, h * 0.24f)
                    path.lineTo(w * 0.50f, cy)
                    path.lineTo(w * 0.22f, h * 0.76f)
                    canvas.drawPath(path, strokePaint)
                    path.reset()
                    path.moveTo(w * 0.50f, h * 0.24f)
                    path.lineTo(w * 0.78f, cy)
                    path.lineTo(w * 0.50f, h * 0.76f)
                    canvas.drawPath(path, strokePaint)
                }
                ShieldOrbActionType.CYCLE_CALL_BLOCK -> {
                    canvas.drawArc(RectF(w * 0.20f, h * 0.20f, w * 0.80f, h * 0.80f), 0f, 360f, false, strokePaint)
                    canvas.drawLine(w * 0.27f, h * 0.73f, w * 0.73f, h * 0.27f, strokePaint)
                }
                ShieldOrbActionType.TRIM_RAM -> {
                    canvas.drawRoundRect(RectF(w * 0.24f, h * 0.24f, w * 0.76f, h * 0.76f), s * 0.08f, s * 0.08f, strokePaint)
                    canvas.drawLine(w * 0.38f, h * 0.12f, w * 0.38f, h * 0.24f, strokePaint)
                    canvas.drawLine(w * 0.62f, h * 0.12f, w * 0.62f, h * 0.24f, strokePaint)
                    canvas.drawLine(w * 0.38f, h * 0.76f, w * 0.38f, h * 0.88f, strokePaint)
                    canvas.drawLine(w * 0.62f, h * 0.76f, w * 0.62f, h * 0.88f, strokePaint)
                    canvas.drawLine(w * 0.12f, h * 0.38f, w * 0.24f, h * 0.38f, strokePaint)
                    canvas.drawLine(w * 0.12f, h * 0.62f, w * 0.24f, h * 0.62f, strokePaint)
                    canvas.drawLine(w * 0.76f, h * 0.38f, w * 0.88f, h * 0.38f, strokePaint)
                    canvas.drawLine(w * 0.76f, h * 0.62f, w * 0.88f, h * 0.62f, strokePaint)
                }
                ShieldOrbActionType.TOGGLE_DND -> {
                    canvas.drawArc(RectF(w * 0.20f, h * 0.18f, w * 0.82f, h * 0.82f), 55f, 250f, false, strokePaint)
                    canvas.drawArc(RectF(w * 0.40f, h * 0.22f, w * 0.86f, h * 0.72f), 115f, 165f, false, strokePaint)
                }
                ShieldOrbActionType.WIFI_SETTINGS -> {
                    canvas.drawArc(RectF(w * 0.12f, h * 0.24f, w * 0.88f, h * 0.96f), 222f, 96f, false, strokePaint)
                    canvas.drawArc(RectF(w * 0.25f, h * 0.40f, w * 0.75f, h * 0.90f), 222f, 96f, false, strokePaint)
                    canvas.drawCircle(cx, h * 0.74f, s * 0.085f, fillPaint)
                }
                ShieldOrbActionType.OPEN_HUD -> {
                    val r = s * 0.10f
                    canvas.drawRoundRect(RectF(w * 0.16f, h * 0.20f, w * 0.84f, h * 0.80f), r, r, strokePaint)
                    canvas.drawLine(w * 0.28f, h * 0.40f, w * 0.72f, h * 0.40f, strokePaint)
                    canvas.drawLine(w * 0.28f, h * 0.60f, w * 0.56f, h * 0.60f, strokePaint)
                }
                ShieldOrbActionType.APP -> {
                    val r = s * 0.09f
                    canvas.drawRoundRect(RectF(w * 0.18f, h * 0.18f, w * 0.44f, h * 0.44f), r, r, strokePaint)
                    canvas.drawRoundRect(RectF(w * 0.56f, h * 0.18f, w * 0.82f, h * 0.44f), r, r, strokePaint)
                    canvas.drawRoundRect(RectF(w * 0.18f, h * 0.56f, w * 0.44f, h * 0.82f), r, r, strokePaint)
                    canvas.drawRoundRect(RectF(w * 0.56f, h * 0.56f, w * 0.82f, h * 0.82f), r, r, strokePaint)
                }
            }
        }
    }

    companion object {
        private const val ORB_TOUCH_PAD_DP = 5f
        private const val ORB_EDGE_MARGIN_DP = 4f
        private const val ORB_SAFE_TOP_DP = 42f
        private const val ORB_SAFE_BOTTOM_DP = 48f
        private const val ARC_WIDTH_DP = 158f
        private const val ARC_HEIGHT_DP = 292f
        private const val ARC_RADIUS_DP = 118f
        private const val ARC_ORB_GAP_DP = 6f
        private const val ARC_SAFE_VERTICAL_MARGIN_DP = 20f

        private const val HOVER_NONE = -1
        private const val HOVER_HUD_CHIP = -2
        private const val SWIPE_LONG_PRESS_DRAG_MS = 320L

        private const val MORPH_START_SCALE = 0.72f
        private const val MORPH_SLIDE_DP = 14f
        private const val MORPH_OPEN_DURATION_MS = 165L
        private const val MORPH_CLOSE_DURATION_MS = 130L
        private const val EDGE_SNAP_DURATION_MS = 200L
        private const val TUCK_ANIM_DURATION_MS = 200L
        private const val WAKE_ANIM_DURATION_MS = 160L
        private const val AUTO_TUCK_DELAY_MS = 3_000L
        private const val TUCKED_HITBOX_DP = 24f
        private const val TUCKED_HITBOX_HEIGHT_DP = 52f
        private const val CRESCENT_WIDTH_DP = 14f
        private const val CRESCENT_HEIGHT_DP = 44f
        private const val CRESCENT_CORNER_RADIUS_DP = 22f
        private const val MIN_CRESCENT_ALPHA = 0.55f

        private val MORPH_INTERPOLATOR = PathInterpolator(0.2f, 0.9f, 0.2f, 1f)
        private val CRESCENT_EASE_INTERPOLATOR = PathInterpolator(0.22f, 1f, 0.36f, 1f)

        private val COLOR_ORB_GLASS_BG = Color.parseColor("#C2141417")
        private val COLOR_CRESCENT_BG = Color.parseColor("#99141E38")
        private val COLOR_CRESCENT_RIM = Color.parseColor("#80FFFFFF")
        private val COLOR_ARC_CHIP_BG = Color.parseColor("#CC141417")
        private val COLOR_TEXT_PRIMARY = Color.parseColor("#F5F5F7")
    }
}
