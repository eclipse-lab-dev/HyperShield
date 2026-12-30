package com.rahuldebnath.hypershield.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rahuldebnath.hypershield.data.CapsuleCompactMode
import com.rahuldebnath.hypershield.data.ChargingGlowMode
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.hardware.BatteryTelemetry
import com.rahuldebnath.hypershield.hardware.DeviceHardwareInfo
import com.rahuldebnath.hypershield.hardware.HardwareTelemetry
import com.rahuldebnath.hypershield.hardware.LiveCapsuleSupport
import com.rahuldebnath.hypershield.hardware.RamTelemetry
import com.rahuldebnath.hypershield.hardware.StorageTelemetry
import com.rahuldebnath.hypershield.hardware.SystemSettingsNavigator
import com.rahuldebnath.hypershield.ui.BatteryCurvePoint
import com.rahuldebnath.hypershield.ui.ChargerSpeedTestState
import com.rahuldebnath.hypershield.ui.components.GlassOptionCard
import com.rahuldebnath.hypershield.ui.components.GlassSegmentedBar
import com.rahuldebnath.hypershield.ui.components.LiquidGlassCard
import com.rahuldebnath.hypershield.ui.components.StatusPill
import com.rahuldebnath.hypershield.ui.theme.HyperAmber
import com.rahuldebnath.hypershield.ui.theme.HyperBlue
import com.rahuldebnath.hypershield.ui.theme.HyperChargingGreen
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.HyperIndigo
import com.rahuldebnath.hypershield.ui.theme.HyperLoveGlow
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.JetBrainsMonoFontFamily
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private enum class BatteryHubSection(val label: String) {
    BATTERY_CONTROLS("Battery Controls"),
    DEEP_CLEAN("Storage Info"),
}

@Composable
fun BatteryScreen(
    battery: BatteryTelemetry,
    batteryCurvePoints: List<BatteryCurvePoint>,
    chargerTestState: ChargerSpeedTestState,
    deviceInfo: DeviceHardwareInfo,
    ram: RamTelemetry,
    storage: StorageTelemetry = StorageTelemetry(0L, 0L, 0L, 0f),
    cleanableTotalBytes: Long = 0L,
    isPowerSaveMode: Boolean,
    settings: HyperShieldSettingsState,
    onOpenCleaner: () -> Unit = {},
    onStartChargerTest: () -> Unit,
    onStopChargerTest: () -> Unit,
    onToggleSmartChargeAlarm: (Boolean) -> Unit,
    onSelectSmartChargeTarget: (Int) -> Unit,
    onToggleLiveChargingCapsule: (Boolean) -> Unit = {},
    onSelectCapsuleCompactMode: (CapsuleCompactMode) -> Unit = {},
    onSelectChargingGlowMode: (ChargingGlowMode) -> Unit = {},
    onPreviewChargingCapsuleAppearance: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onChangeChargingCapsuleWidthDp: (Int) -> Unit = {},
    onChangeChargingCapsuleHeightDp: (Int) -> Unit = {},
    onChangeChargingCapsuleTopOffsetDp: (Int) -> Unit = {},
    onPreviewLiveCapsule: () -> Boolean = { false },
    onTestChargingGlow: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLiveCapsuleSupported = remember(context) { LiveCapsuleSupport.isSupported(context) }
    val supportsAndroid16Capsule = remember(context) { LiveCapsuleSupport.supportsAndroid16LiveUpdates(context) }

    var activeDetail by rememberSaveable { mutableStateOf<BatteryDetailScreen?>(null) }
    var activeSection by rememberSaveable { mutableStateOf(BatteryHubSection.BATTERY_CONTROLS) }

    var hasPostNotifications by remember {
        mutableStateOf(LiveCapsuleSupport.hasPostNotificationPermission(context))
    }
    var hasPromotedPermission by remember {
        mutableStateOf(!supportsAndroid16Capsule || LiveCapsuleSupport.canPostPromotedNotifications(context))
    }

    fun refreshCapsulePermissions() {
        hasPostNotifications = LiveCapsuleSupport.hasPostNotificationPermission(context)
        hasPromotedPermission = !supportsAndroid16Capsule || LiveCapsuleSupport.canPostPromotedNotifications(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshCapsulePermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPostNotifications = granted || LiveCapsuleSupport.hasPostNotificationPermission(context)
        hasPromotedPermission = !supportsAndroid16Capsule || LiveCapsuleSupport.canPostPromotedNotifications(context)
        if (granted && settings.liveChargingCapsuleEnabled && battery.isCharging) {
            onPreviewLiveCapsule()
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = try {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            } catch (_: Exception) {
                true
            }
            if (!granted) {
                try {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } catch (_: Exception) {
                    LiveCapsuleSupport.openPromotedNotificationSettings(context)
                }
            }
        }
    }

    val intFormatter = remember { NumberFormat.getIntegerInstance(Locale.US) }

    when (activeDetail) {
        BatteryDetailScreen.CURVE_AND_SPEED_TEST -> {
            BatteryCurveDetailScreen(
                battery = battery,
                batteryCurvePoints = batteryCurvePoints,
                chargerTestState = chargerTestState,
                isPowerSaveMode = isPowerSaveMode,
                intFormatter = intFormatter,
                onStartChargerTest = onStartChargerTest,
                onStopChargerTest = onStopChargerTest,
                onBack = { activeDetail = null },
                modifier = modifier,
            )
            return
        }
        BatteryDetailScreen.SMART_CHARGING_ALARM -> {
            SmartChargingAlarmDetailScreen(
                battery = battery,
                settings = settings,
                onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
                onToggleSmartChargeAlarm = onToggleSmartChargeAlarm,
                onSelectSmartChargeTarget = onSelectSmartChargeTarget,
                onBack = { activeDetail = null },
                modifier = modifier,
            )
            return
        }
        BatteryDetailScreen.LIVE_CHARGING_CAPSULE -> {
            if (isLiveCapsuleSupported) {
                LiveChargingCapsuleDetailScreen(
                    battery = battery,
                    enabled = settings.liveChargingCapsuleEnabled,
                    capsuleCompactMode = settings.capsuleCompactMode,
                    chargingGlowMode = settings.chargingGlowMode,
                    capsuleWidthDp = settings.chargingCapsuleWidthDp,
                    capsuleHeightDp = settings.chargingCapsuleHeightDp,
                    capsuleTopOffsetDp = settings.chargingCapsuleTopOffsetDp,
                    hasPostNotifications = hasPostNotifications,
                    needsPromotedPermission = supportsAndroid16Capsule && !hasPromotedPermission,
                    onToggleEnabled = { nextEnabled ->
                        if (nextEnabled) requestNotificationPermissionIfNeeded()
                        onToggleLiveChargingCapsule(nextEnabled)
                    },
                    onSelectCapsuleCompactMode = onSelectCapsuleCompactMode,
                    onSelectChargingGlowMode = onSelectChargingGlowMode,
                    onPreviewCapsuleAppearance = onPreviewChargingCapsuleAppearance,
                    onChangeCapsuleWidthDp = onChangeChargingCapsuleWidthDp,
                    onChangeCapsuleHeightDp = onChangeChargingCapsuleHeightDp,
                    onChangeCapsuleTopOffsetDp = onChangeChargingCapsuleTopOffsetDp,
                    onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
                    onOpenPromotedSettings = { LiveCapsuleSupport.openPromotedNotificationSettings(context) },
                    onPreviewClick = {
                        val posted = onPreviewLiveCapsule()
                        val msg = if (posted) {
                            "Live Charging Capsule updated"
                        } else {
                            "Allow notifications to preview the capsule"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    },
                    onTestGlowClick = { onTestChargingGlow() },
                    onBack = { activeDetail = null },
                    modifier = modifier,
                )
                return
            } else {
                activeDetail = null
            }
        }
        null -> Unit
    }

    val statusAccent = when {
        battery.isCharging -> HyperChargingGreen
        battery.levelPercent <= 18 -> HyperRed
        battery.levelPercent <= 35 -> HyperAmber
        else -> HyperEmerald
    }
    val voltageVolts = battery.voltageMv / 1000f

    val animatedBatteryLevel by animateFloatAsState(
        targetValue = (battery.levelPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "battery_tank_fill",
    )
    val animatedStorageLevel by animateFloatAsState(
        targetValue = storage.usedFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "storage_tank_fill",
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Dual Liquid Glass Capsule Tanks (Battery + Storage Telemetry)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiquidGlassTankCard(
                    label = "BATTERY",
                    primaryValue = "${battery.levelPercent}%",
                    subtitle = "${"%.1f".format(Locale.US, battery.temperatureC)}°C • ${"%.1f".format(Locale.US, battery.livePowerWatts)}W",
                    footnote = if (battery.isCharging) battery.chargingSpeedTier else battery.healthLabel,
                    fillFraction = animatedBatteryLevel,
                    glowColor = statusAccent,
                    secondaryColor = HyperCyan,
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassTankCard(
                    label = "STORAGE",
                    primaryValue = if (storage.totalBytes > 0L) {
                        HardwareTelemetry.formatBytes(storage.usedBytes)
                    } else {
                        "—"
                    },
                    subtitle = if (storage.totalBytes > 0L) {
                        "${HardwareTelemetry.formatBytes(storage.freeBytes)} Free"
                    } else {
                        "Scanning..."
                    },
                    footnote = if (storage.totalBytes > 0L) {
                        "${(storage.usedFraction * 100).roundToInt()}% of ${HardwareTelemetry.formatBytes(storage.totalBytes)}"
                    } else {
                        "StatFs live"
                    },
                    fillFraction = animatedStorageLevel,
                    glowColor = HyperCyan,
                    secondaryColor = HyperLoveGlow,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable { onOpenCleaner() },
                )
            }
        }

        // 2. Live Compact Telemetry Strip
        item {
            LiquidGlassCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CompactBatteryMetricTile(
                        label = "Voltage",
                        value = "${"%.2f".format(Locale.US, voltageVolts)}V",
                        valueColor = HyperCyan,
                        modifier = Modifier.weight(1f),
                    )
                    CompactBatteryMetricTile(
                        label = "Est. Left",
                        value = battery.estimatedTimeLabel,
                        valueColor = statusAccent,
                        modifier = Modifier.weight(1f),
                    )
                    CompactBatteryMetricTile(
                        label = "Mode",
                        value = if (isPowerSaveMode) "Saver" else "Normal",
                        valueColor = if (isPowerSaveMode) HyperAmber else TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 3. Segmented Bar (Battery Controls / Storage Info)
        item {
            GlassSegmentedBar(
                options = BatteryHubSection.entries,
                selectedOption = activeSection,
                labelProvider = { it.label },
                onSelect = { activeSection = it },
                accentColor = if (activeSection == BatteryHubSection.BATTERY_CONTROLS) statusAccent else HyperCyan,
            )
        }

        if (activeSection == BatteryHubSection.BATTERY_CONTROLS) {
            item {
                GlassOptionCard(
                    title = "Live Charging Graph & Speed Test",
                    subtitle = "${"%.1f".format(Locale.US, battery.livePowerWatts)}W live draw • 30s charger benchmark",
                    icon = Icons.Rounded.AutoGraph,
                    iconAccent = HyperCyan,
                    statusBadgeText = if (chargerTestState.isRunning) "${chargerTestState.remainingSec}s" else "${batteryCurvePoints.size} pts",
                    statusBadgeColor = HyperCyan,
                    onClick = { activeDetail = BatteryDetailScreen.CURVE_AND_SPEED_TEST },
                    modifier = Modifier.testTag("battery_option_curve_test"),
                )
            }

            item {
                GlassOptionCard(
                    title = "Smart Charging Alarm",
                    subtitle = if (settings.smartChargeAlarmEnabled) {
                        "Active alert at ${settings.smartChargeTargetPercent}% charge"
                    } else {
                        "Alert to unplug at ${settings.smartChargeTargetPercent}% target"
                    },
                    icon = Icons.Rounded.NotificationsActive,
                    iconAccent = HyperEmerald,
                    statusBadgeText = if (settings.smartChargeAlarmEnabled) "${settings.smartChargeTargetPercent}%" else "OFF",
                    statusBadgeColor = if (settings.smartChargeAlarmEnabled) HyperEmerald else TextSecondary,
                    onClick = { activeDetail = BatteryDetailScreen.SMART_CHARGING_ALARM },
                    modifier = Modifier.testTag("battery_option_smart_alarm"),
                )
            }

            if (isLiveCapsuleSupported) {
                item {
                    GlassOptionCard(
                        title = "Live Charging Capsule",
                        subtitle = "Native status capsule • ${settings.chargingCapsuleWidthDp}×${settings.chargingCapsuleHeightDp}dp • ${settings.chargingGlowMode.label}",
                        icon = Icons.Rounded.BatteryChargingFull,
                        iconAccent = HyperChargingGreen,
                        statusBadgeText = if (settings.liveChargingCapsuleEnabled) "ON" else "OFF",
                        statusBadgeColor = if (settings.liveChargingCapsuleEnabled) HyperChargingGreen else TextSecondary,
                        onClick = { activeDetail = BatteryDetailScreen.LIVE_CHARGING_CAPSULE },
                        modifier = Modifier.testTag("battery_option_live_capsule"),
                    )
                }
            }
        } else {
            item {
                GlassOptionCard(
                    title = "Open Storage Cleaner",
                    subtitle = if (cleanableTotalBytes > 0L) {
                        "${HardwareTelemetry.formatBytes(cleanableTotalBytes)} cleanable items found"
                    } else {
                        "${HardwareTelemetry.formatBytes(storage.freeBytes)} available on device"
                    },
                    icon = Icons.Rounded.CleaningServices,
                    iconAccent = HyperBlue,
                    statusBadgeText = "Scan",
                    statusBadgeColor = HyperCyan,
                    onClick = onOpenCleaner,
                )
            }
            item {
                LiquidGlassCard(contentPadding = 16.dp, accentGlowColor = HyperIndigo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatusPill(text = "${deviceInfo.cpuCores} Cores", accentColor = HyperCyan)
                        StatusPill(text = "${deviceInfo.refreshRateHz}Hz", accentColor = HyperLoveGlow)
                        StatusPill(text = battery.technology, accentColor = HyperEmerald)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "${deviceInfo.deviceName} • ${deviceInfo.androidVersion}",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "RAM Free: ${HardwareTelemetry.formatBytes(ram.availableBytes)} / ${HardwareTelemetry.formatBytes(ram.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    if (storage.totalBytes > 0L) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            androidx.compose.material3.Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = "Storage",
                                tint = HyperCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Storage: ${HardwareTelemetry.formatBytes(storage.usedBytes)} used / ${HardwareTelemetry.formatBytes(storage.totalBytes)} total",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        // 4. Compact Battery Usage Shortcut Card
        item {
            LiquidGlassCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "${deviceInfo.deviceName} • Power Stats",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Open Android system battery drain details",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { SystemSettingsNavigator.openBatteryUsageSettings(context) }
                            .testTag("battery_usage_shortcut"),
                        shape = RoundedCornerShape(14.dp),
                        color = HyperCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "Usage",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = HyperCyan,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassTankCard(
    label: String,
    primaryValue: String,
    subtitle: String,
    footnote: String,
    fillFraction: Float,
    glowColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 28.dp,
        accentGlowColor = glowColor,
        contentPadding = 14.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = glowColor,
            )
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Glowing Liquid Glass Capsule Tank
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(116.dp),
            ) {
                val pad = 4.dp.toPx()
                val tankW = size.width - pad * 2f
                val tankH = size.height - pad * 2f
                val corner = tankW * 0.28f

                // Ambient glow behind tank
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = 0.28f),
                            secondaryColor.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height * 0.65f),
                        radius = size.maxDimension * 0.62f,
                    ),
                    radius = size.maxDimension * 0.62f,
                    center = Offset(size.width / 2f, size.height * 0.65f),
                )

                val tankPath = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = pad,
                            top = pad,
                            right = pad + tankW,
                            bottom = pad + tankH,
                            cornerRadius = CornerRadius(corner, corner),
                        ),
                    )
                }

                // Tank glass background
                drawPath(
                    path = tankPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.10f),
                            Color(0x660A1428),
                        ),
                    ),
                )

                // Clipped glowing liquid fill with soft wave crest
                clipPath(tankPath) {
                    val clamped = fillFraction.coerceIn(0.05f, 0.98f)
                    val fillTop = pad + tankH * (1f - clamped)
                    val wavePath = Path().apply {
                        moveTo(pad, size.height)
                        lineTo(pad, fillTop + 5.dp.toPx())
                        cubicTo(
                            pad + tankW * 0.30f, fillTop - 7.dp.toPx(),
                            pad + tankW * 0.68f, fillTop + 9.dp.toPx(),
                            pad + tankW, fillTop - 2.dp.toPx(),
                        )
                        lineTo(pad + tankW, size.height)
                        close()
                    }
                    drawPath(
                        path = wavePath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.92f),
                                secondaryColor.copy(alpha = 0.72f),
                                glowColor.copy(alpha = 0.45f),
                            ),
                            startY = fillTop,
                            endY = pad + tankH,
                        ),
                    )
                    // Specular vertical glass reflection
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.Transparent,
                            ),
                        ),
                        topLeft = Offset(pad + tankW * 0.14f, pad + 8.dp.toPx()),
                        size = Size(tankW * 0.12f, tankH * 0.78f),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                }

                // Subtle measurement ticks inside tank
                val tickCount = 6
                for (i in 1..tickCount) {
                    val y = pad + (tankH / (tickCount + 1)) * i
                    val halfW = if (i % 2 == 0) 10.dp.toPx() else 6.dp.toPx()
                    drawLine(
                        color = Color.White.copy(alpha = 0.28f),
                        start = Offset(size.width / 2f - halfW, y),
                        end = Offset(size.width / 2f + halfW, y),
                        strokeWidth = 1.2.dp.toPx(),
                    )
                }

                // Glowing glass tank rim
                drawPath(
                    path = tankPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.48f),
                            glowColor.copy(alpha = 0.65f),
                            secondaryColor.copy(alpha = 0.45f),
                        ),
                    ),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = footnote,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
