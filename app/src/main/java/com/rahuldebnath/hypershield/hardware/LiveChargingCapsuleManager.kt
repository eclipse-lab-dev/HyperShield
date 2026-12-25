package com.rahuldebnath.hypershield.hardware

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.Icon
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.LruCache
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.rahuldebnath.hypershield.data.CapsuleCompactMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import org.json.JSONObject

/**
 * Manages the Live Charging Capsule ongoing notification on supported devices
 * (Android 16+ Promoted Live Updates and HyperOS 3+ native capsules).
 *
 * Uses a strict sticky ACTION_BATTERY_CHANGED unplug guard, balanced left/right
 * cutout split info, fixed session timestamps + 3s / >=0.3W throttling so it never
 * steals focus from music/media, real charging speed tiers, session peak wattage,
 * and negotiated max wattage.
 */
object LiveChargingCapsuleManager {

    private const val CHANNEL_ID = "hypershield_live_charging_capsule"
    private const val NOTIFICATION_ID = 2096
    private const val UPDATE_THROTTLE_MS = 3_000L
    private const val MIN_WATT_DELTA_TO_UPDATE = 0.3f
    private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"
    private const val FOCUS_PIC_KEY_SHIELD = "charging_shield"

    val COLOR_CHARGING_GREEN: Int = Color.parseColor("#00E676")
    val COLOR_AQUA_EMERALD: Int = COLOR_CHARGING_GREEN
    val COLOR_WARM_AMBER: Int = Color.parseColor("#F59E0B")

    private val iconBitmapCache = LruCache<Int, Bitmap>(4)

    @Volatile
    private var isCapsuleActive: Boolean = false

    @Volatile
    private var sessionStartTimeMs: Long = 0L

    @Volatile
    private var lastUpdateElapsedMs: Long = 0L

    @Volatile
    private var lastPostedPercent: Int = -1

    @Volatile
    private var lastPostedWatts: Float = -1f

    @Volatile
    private var lastPostedAccentColor: Int = COLOR_CHARGING_GREEN

    @Volatile
    private var lastCompactMode: CapsuleCompactMode = CapsuleCompactMode.WATT_ONLY

    @Volatile
    private var lastPostedCompactMode: CapsuleCompactMode = CapsuleCompactMode.WATT_ONLY

    /**
     * Strict real-time charging check directly against the sticky ACTION_BATTERY_CHANGED intent.
     * Prevents stale capsules or glow overlays from ever lingering after unplugging.
     */
    fun isActuallyCharging(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        val stickyIntent = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return false
        val plugged = stickyIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val status = stickyIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return plugged != 0 && (
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            )
    }

    /**
     * Immediately clears the capsule notification, glow overlay, and session peak wattage.
     */
    fun clearAllChargingUi(context: Context) {
        val appContext = context.applicationContext ?: context
        clear(appContext)
        ChargingGlowOverlay.onPowerDisconnected(appContext)
    }

    fun resolveAccentColor(watts: Float, tempC: Float): Pair<Int, String> =
        if (tempC >= 42.0f) {
            COLOR_WARM_AMBER to "#F59E0B"
        } else {
            COLOR_CHARGING_GREEN to "#00E676"
        }

    fun onBatteryUpdate(
        context: Context,
        battery: BatteryTelemetry? = null,
        enabled: Boolean = true,
        compactMode: CapsuleCompactMode = lastCompactMode,
        forceUpdate: Boolean = false,
    ): Boolean = runCatching {
        val appContext = context.applicationContext ?: return@runCatching false
        lastCompactMode = compactMode
        if (!LiveCapsuleSupport.isSupported(appContext)) {
            return@runCatching false
        }
        if (!enabled) {
            clear(appContext)
            return@runCatching false
        }

        if (!isActuallyCharging(appContext)) {
            clearAllChargingUi(appContext)
            return@runCatching false
        }

        val liveSnapshot = readLiveChargingSnapshot(appContext, battery)
        if (!liveSnapshot.isCharging) {
            clearAllChargingUi(appContext)
            return@runCatching false
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedSinceLast = nowElapsed - lastUpdateElapsedMs
        val percentChanged = liveSnapshot.percent != lastPostedPercent
        val wattsDelta = abs(liveSnapshot.watts - lastPostedWatts)
        val currentAccent = resolveAccentColor(liveSnapshot.watts, liveSnapshot.tempC).first
        val accentChanged = currentAccent != lastPostedAccentColor
        val compactModeChanged = compactMode != lastPostedCompactMode
        val significantChange = percentChanged ||
            lastPostedWatts < 0f ||
            wattsDelta >= MIN_WATT_DELTA_TO_UPDATE ||
            accentChanged ||
            compactModeChanged

        if (!forceUpdate && !compactModeChanged && isCapsuleActive) {
            if (elapsedSinceLast < UPDATE_THROTTLE_MS || !significantChange) {
                return@runCatching true
            }
        }

        postOrUpdateCapsule(
            context = appContext,
            snapshot = liveSnapshot,
            compactMode = compactMode,
            nowElapsed = nowElapsed,
        )
    }.getOrDefault(false)

    fun showPreview(
        context: Context,
        battery: BatteryTelemetry? = null,
        compactMode: CapsuleCompactMode = lastCompactMode,
    ): Boolean = runCatching {
        val appContext = context.applicationContext ?: return@runCatching false
        lastCompactMode = compactMode
        if (!LiveCapsuleSupport.isSupported(appContext)) return@runCatching false
        if (!isActuallyCharging(appContext)) {
            clearAllChargingUi(appContext)
            return@runCatching false
        }
        val liveSnapshot = readLiveChargingSnapshot(appContext, battery)
        if (!liveSnapshot.isCharging) {
            clearAllChargingUi(appContext)
            return@runCatching false
        }
        postOrUpdateCapsule(
            context = appContext,
            snapshot = liveSnapshot,
            compactMode = compactMode,
            nowElapsed = SystemClock.elapsedRealtime(),
        )
    }.getOrDefault(false)

    fun clear(context: Context) {
        val appContext = context.applicationContext ?: context
        HardwareTelemetry.resetChargingSessionPeak()
        runCatching {
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID)
        }
        isCapsuleActive = false
        sessionStartTimeMs = 0L
        lastPostedPercent = -1
        lastPostedWatts = -1f
        lastPostedAccentColor = COLOR_CHARGING_GREEN
        lastUpdateElapsedMs = 0L
    }

    private data class ChargingCapsuleSnapshot(
        val percent: Int,
        val isCharging: Boolean,
        val watts: Float,
        val peakWatts: Float,
        val maxWatts: Float,
        val speedTier: String,
        val tempC: Float,
    )

    private fun readLiveChargingSnapshot(
        context: Context,
        fallback: BatteryTelemetry?,
    ): ChargingCapsuleSnapshot {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val batteryManager = runCatching {
            context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        }.getOrNull()

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        val isCharging = plugged != 0 && (
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            )

        val intentLevel = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val intentScale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val capProp = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: Int.MIN_VALUE
        }.getOrDefault(Int.MIN_VALUE)
        val percent = when {
            intentLevel >= 0 && intentScale > 0 ->
                ((intentLevel * 100f) / intentScale).roundToInt().coerceIn(0, 100)
            capProp in 0..100 -> capProp
            else -> (fallback?.levelPercent ?: 0).coerceIn(0, 100)
        }

        val rawVoltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val voltageMv = when {
            rawVoltage <= 0 -> fallback?.voltageMv ?: 0
            rawVoltage in 1..20 -> rawVoltage * 1000
            rawVoltage > 100_000 -> rawVoltage / 1000
            else -> rawVoltage
        }

        val rawCurrent = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Int.MIN_VALUE
        }.getOrDefault(Int.MIN_VALUE)
        val currentAmps = when {
            rawCurrent == Int.MIN_VALUE || rawCurrent == 0 ->
                abs(fallback?.currentMa ?: 0f) / 1_000.0
            abs(rawCurrent) > 20_000 -> abs(rawCurrent.toDouble()) / 1_000_000.0
            else -> abs(rawCurrent.toDouble()) / 1_000.0
        }
        val computedWatts = if (voltageMv > 0 && currentAmps > 0.0) {
            (currentAmps * (voltageMv.toDouble() / 1_000.0)).toFloat()
        } else {
            fallback?.livePowerWatts?.coerceAtLeast(0f) ?: 0f
        }.coerceAtLeast(0f)

        val peakWatts = HardwareTelemetry.recordAndGetSessionPeakWatts(isCharging, computedWatts)
        val speedTier = HardwareTelemetry.resolveChargingSpeedTier(computedWatts)

        val maxCurrentUa = runCatching {
            intent?.getIntExtra("max_charging_current", 0) ?: 0
        }.getOrDefault(0)
        val maxVoltageUv = runCatching {
            intent?.getIntExtra("max_charging_voltage", 0) ?: 0
        }.getOrDefault(0)
        val negotiatedMaxWatts = if (isCharging && maxCurrentUa > 0 && maxVoltageUv > 0) {
            ((maxCurrentUa.toDouble() / 1_000_000.0) * (maxVoltageUv.toDouble() / 1_000_000.0))
                .toFloat()
                .coerceAtLeast(0f)
        } else {
            fallback?.negotiatedMaxWatts?.coerceAtLeast(0f) ?: 0f
        }

        val rawTemp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = if (rawTemp > 0) rawTemp / 10f else (fallback?.temperatureC ?: 0f)

        return ChargingCapsuleSnapshot(
            percent = percent.coerceIn(0, 100),
            isCharging = isCharging,
            watts = computedWatts,
            peakWatts = peakWatts,
            maxWatts = negotiatedMaxWatts,
            speedTier = speedTier,
            tempC = tempC,
        )
    }

    private fun postOrUpdateCapsule(
        context: Context,
        snapshot: ChargingCapsuleSnapshot,
        compactMode: CapsuleCompactMode,
        nowElapsed: Long,
    ): Boolean {
        if (!LiveCapsuleSupport.hasPostNotificationPermission(context)) {
            return false
        }

        return runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return@runCatching false

            ensureSilentChannel(context, nm)

            if (sessionStartTimeMs == 0L) {
                sessionStartTimeMs = System.currentTimeMillis()
            }
            val fixedSessionWhen = sessionStartTimeMs

            val wattCompact = HardwareTelemetry.formatCompactWattsValue(snapshot.watts)
            val wattageText = "${wattCompact}W"
            val peakText = "${HardwareTelemetry.formatCompactWattsValue(snapshot.peakWatts)}W"
            val tempText = "${"%.1f".format(Locale.US, snapshot.tempC)}°C"
            val maxWattsRounded = snapshot.maxWatts.roundToInt()
            val maxSegment = if (maxWattsRounded > 0) " • Max ${maxWattsRounded}W" else ""

            val titleText = "${snapshot.speedTier} • ${snapshot.percent}%"
            val subtitleText = "$wattageText • Peak $peakText • $tempText$maxSegment"
            val shortChipText = when (compactMode) {
                CapsuleCompactMode.WATT_ONLY -> wattageText
                CapsuleCompactMode.WATT_AND_PERCENT -> "${wattCompact}W•${snapshot.percent}%"
            }

            val (accentColor, accentHex) = resolveAccentColor(snapshot.watts, snapshot.tempC)
            val glowingShieldBitmap = getOrCreateGlowingShieldBitmap(context, accentColor)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val contentPendingIntent = runCatching {
                PendingIntent.getActivity(
                    context,
                    2097,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }.getOrNull()

            val builder = Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_shield)
                .setColor(accentColor)
                .setContentTitle(titleText)
                .setContentText(subtitleText)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setWhen(fixedSessionWhen)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setProgress(100, snapshot.percent, false)
            if (maxWattsRounded > 0) {
                builder.setSubText("Max ${maxWattsRounded}W")
            }
            if (glowingShieldBitmap != null) {
                builder.setLargeIcon(glowingShieldBitmap)
            }
            if (contentPendingIntent != null) {
                builder.setContentIntent(contentPendingIntent)
            }

            val extras = Bundle()

            if (LiveCapsuleSupport.supportsAndroid16LiveUpdates(context)) {
                applyAndroid16LiveUpdateFields(builder, extras, shortChipText)
            }

            if (LiveCapsuleSupport.supportsMiuiFocusCapsule()) {
                applyHyperOsFocusExtras(
                    extras = extras,
                    snapshot = snapshot,
                    titleText = titleText,
                    subtitleText = subtitleText,
                    wattageText = wattageText,
                    tempText = tempText,
                    shortChipText = shortChipText,
                    accentHex = accentHex,
                    shieldBitmap = glowingShieldBitmap,
                )
            }

            if (!extras.isEmpty) {
                builder.addExtras(extras)
            }

            nm.notify(NOTIFICATION_ID, builder.build())
            isCapsuleActive = true
            lastUpdateElapsedMs = nowElapsed
            lastPostedPercent = snapshot.percent
            lastPostedWatts = snapshot.watts
            lastPostedAccentColor = accentColor
            lastPostedCompactMode = compactMode
            true
        }.getOrDefault(false)
    }

    private fun ensureSilentChannel(context: Context, nm: NotificationManager) {
        runCatching {
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.live_capsule_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.live_capsule_channel_desc)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun applyAndroid16LiveUpdateFields(
        builder: Notification.Builder,
        extras: Bundle,
        shortCriticalText: String,
    ) {
        extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
        if (Build.VERSION.SDK_INT < 36) return

        runCatching {
            val promotedMethod = Notification.Builder::class.java.getMethod(
                "setRequestPromotedOngoing",
                Boolean::class.javaPrimitiveType,
            )
            promotedMethod.invoke(builder, true)
        }

        val setStringOk = runCatching {
            val shortTextMethod = Notification.Builder::class.java.getMethod(
                "setShortCriticalText",
                String::class.java,
            )
            shortTextMethod.invoke(builder, shortCriticalText)
            true
        }.getOrDefault(false)

        if (!setStringOk) {
            runCatching {
                val charSeqMethod = Notification.Builder::class.java.getMethod(
                    "setShortCriticalText",
                    CharSequence::class.java,
                )
                charSeqMethod.invoke(builder, shortCriticalText)
            }
        }
    }

    private fun applyHyperOsFocusExtras(
        extras: Bundle,
        snapshot: ChargingCapsuleSnapshot,
        titleText: String,
        subtitleText: String,
        wattageText: String,
        tempText: String,
        shortChipText: String,
        accentHex: String,
        shieldBitmap: Bitmap?,
    ) {
        runCatching {
            if (shieldBitmap != null) {
                val picsBundle = Bundle().apply {
                    putParcelable(FOCUS_PIC_KEY_SHIELD, Icon.createWithBitmap(shieldBitmap))
                }
                extras.putBundle("miui.focus.pics", picsBundle)
            }

            val baseInfo = JSONObject().apply {
                put("type", 2)
                put("title", titleText)
                put("content", subtitleText)
                put("subContent", snapshot.speedTier)
            }
            val progressInfo = JSONObject().apply {
                put("progress", snapshot.percent)
                put("colorProgress", accentHex)
                put("isCCW", false)
            }
            val hintInfo = JSONObject().apply {
                put("type", 1)
                put("title", wattageText)
                put("content", "${snapshot.percent}% • $tempText")
            }
            val paramIsland = JSONObject().apply {
                put("islandProperty", 1)
                put(
                    "bigIslandArea",
                    JSONObject().apply {
                        put(
                            "imageTextInfoLeft",
                            JSONObject().apply {
                                put("type", 1)
                                put(
                                    "picInfo",
                                    JSONObject().apply {
                                        put("type", 1)
                                        put("pic", FOCUS_PIC_KEY_SHIELD)
                                    },
                                )
                                put(
                                    "textInfo",
                                    JSONObject().apply {
                                        put("title", wattageText)
                                    },
                                )
                            },
                        )
                        put(
                            "imageTextInfoRight",
                            JSONObject().apply {
                                put("type", 1)
                                put(
                                    "textInfo",
                                    JSONObject().apply {
                                        put("title", "${snapshot.percent}%")
                                    },
                                )
                            },
                        )
                    },
                )
                put(
                    "smallIslandArea",
                    JSONObject().apply {
                        put(
                            "combinePicInfo",
                            JSONObject().apply {
                                put(
                                    "picInfo",
                                    JSONObject().apply {
                                        put("type", 1)
                                        put("pic", FOCUS_PIC_KEY_SHIELD)
                                    },
                                )
                                put(
                                    "progressInfo",
                                    JSONObject().apply {
                                        put("progress", snapshot.percent)
                                        put("color", accentHex)
                                    },
                                )
                            },
                        )
                    },
                )
            }

            val paramV2 = JSONObject().apply {
                put("business", "hypershield_live_charging")
                put("ticker", shortChipText)
                put("enableFloat", false)
                put("isShowNotification", true)
                put("updatable", true)
                put("baseInfo", baseInfo)
                put("progressInfo", progressInfo)
                put("hintInfo", hintInfo)
                put("param_island", paramIsland)
            }

            val focusJson = JSONObject().apply {
                put("protocol", 1)
                put("ticker", shortChipText)
                put("enableFloat", false)
                put("isShowNotification", true)
                put("updatable", true)
                put("baseInfo", baseInfo)
                put("progressInfo", progressInfo)
                put("hintInfo", hintInfo)
                put("param_v2", paramV2)
            }

            extras.putString("miui.focus.param", focusJson.toString())
            extras.putString("miui.focus.ticker", shortChipText)
            extras.putBoolean("miui.focus.enableFloat", false)
        }
    }

    private fun getOrCreateGlowingShieldBitmap(context: Context, accentColor: Int): Bitmap? {
        return runCatching {
            synchronized(iconBitmapCache) {
                iconBitmapCache.get(accentColor)?.let { cached ->
                    if (!cached.isRecycled) return@synchronized cached
                }
                val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
                val sizePx = (96f * density / 2f).roundToInt().coerceIn(72, 144)
                val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                val cx = sizePx * 0.5f
                val cy = sizePx * 0.5f
                val radius = sizePx * 0.46f

                val r = Color.red(accentColor)
                val g = Color.green(accentColor)
                val b = Color.blue(accentColor)

                val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx,
                        cy,
                        radius,
                        intArrayOf(
                            Color.argb(185, r, g, b),
                            Color.argb(72, r, g, b),
                            Color.argb(0, r, g, b),
                        ),
                        floatArrayOf(0.25f, 0.72f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawCircle(cx, cy, radius, haloPaint)

                val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#071610")
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(cx, cy, radius * 0.68f, discPaint)

                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    style = Paint.Style.STROKE
                    strokeWidth = sizePx * 0.048f
                }
                canvas.drawCircle(cx, cy, radius * 0.68f, ringPaint)

                val drawable = runCatching {
                    ContextCompat.getDrawable(context, R.drawable.ic_stat_shield)?.mutate()
                }.getOrNull()
                if (drawable != null) {
                    val iconHalf = (sizePx * 0.23f).roundToInt()
                    drawable.setBounds(
                        (cx - iconHalf).roundToInt(),
                        (cy - iconHalf).roundToInt(),
                        (cx + iconHalf).roundToInt(),
                        (cy + iconHalf).roundToInt(),
                    )
                    drawable.setColorFilter(accentColor, PorterDuff.Mode.SRC_IN)
                    drawable.draw(canvas)
                } else {
                    val shieldPath = Path().apply {
                        moveTo(cx, cy - sizePx * 0.20f)
                        lineTo(cx + sizePx * 0.16f, cy - sizePx * 0.12f)
                        lineTo(cx + sizePx * 0.14f, cy + sizePx * 0.06f)
                        lineTo(cx, cy + sizePx * 0.20f)
                        lineTo(cx - sizePx * 0.14f, cy + sizePx * 0.06f)
                        lineTo(cx - sizePx * 0.16f, cy - sizePx * 0.12f)
                        close()
                    }
                    val shieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accentColor
                        style = Paint.Style.FILL
                    }
                    canvas.drawPath(shieldPath, shieldPaint)
                }

                iconBitmapCache.put(accentColor, bitmap)
                bitmap
            }
        }.getOrNull()
    }
}
