package com.rahuldebnath.hypershield.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.NotificationsActive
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
import com.rahuldebnath.hypershield.hardware.SystemSettingsNavigator
import com.rahuldebnath.hypershield.ui.BatteryCurvePoint
import com.rahuldebnath.hypershield.ui.ChargerSpeedTestState
import com.rahuldebnath.hypershield.ui.components.GlassOptionCard
import com.rahuldebnath.hypershield.ui.components.LiquidGlassCard
import com.rahuldebnath.hypershield.ui.components.SectionHeader
import com.rahuldebnath.hypershield.ui.components.StatusPill
import com.rahuldebnath.hypershield.ui.theme.HyperAmber
import com.rahuldebnath.hypershield.ui.theme.HyperChargingGreen
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.JetBrainsMonoFontFamily
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BatteryScreen(
    battery: BatteryTelemetry,
    batteryCurvePoints: List<BatteryCurvePoint>,
    chargerTestState: ChargerSpeedTestState,
    deviceInfo: DeviceHardwareInfo,
    ram: RamTelemetry,
    isPowerSaveMode: Boolean,
    settings: HyperShieldSettingsState,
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
                    onTestGlowClick = {
                        onTestChargingGlow()
                    },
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
        battery.isCharging -> HyperEmerald
        battery.levelPercent <= 18 -> HyperRed
        battery.levelPercent <= 35 -> HyperAmber
        else -> HyperEmerald
    }
    val voltageVolts = battery.voltageMv / 1000f

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Live Battery Hero Glass Card
        item {
            LiquidGlassCard(
                accentGlowColor = statusAccent,
                contentPadding = 18.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Battery Telemetry",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            text = if (isPowerSaveMode) "Power Saver" else "Normal",
                            accentColor = if (isPowerSaveMode) HyperAmber else HyperEmerald,
                        )
                        StatusPill(
                            text = battery.healthLabel,
                            accentColor = if (battery.isHealthy) HyperCyan else HyperRed,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "${battery.levelPercent}%",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 44.sp,
                        ),
                        color = TextPrimary,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val liveWattsText = "${HardwareTelemetry.formatCompactWattsValue(battery.livePowerWatts)}W"
                        val peakWattsText = "${HardwareTelemetry.formatCompactWattsValue(battery.peakChargingWatts)}W"
                        val tempText = "${"%.1f".format(Locale.US, battery.temperatureC)}°C"
                        val maxRounded = battery.negotiatedMaxWatts.roundToInt()
                        val maxSegment = if (maxRounded > 0) " • Max ${maxRounded}W" else ""

                        Text(
                            text = if (battery.isCharging) {
                                "${battery.chargingSpeedTier} • ${battery.levelPercent}%"
                            } else {
                                battery.statusLabel
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = statusAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (battery.isCharging) {
                                "$liveWattsText • Peak $peakWattsText • $tempText$maxSegment"
                            } else {
                                "${"%.1f".format(Locale.US, battery.livePowerWatts)}W • ${
                                    if (battery.cycleCount >= 0) "${intFormatter.format(battery.cycleCount)} cycles" else battery.technology
                                }"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                            ),
                            color = statusAccent.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CompactBatteryMetricTile(
                        label = "Temp",
                        value = "${"%.1f".format(Locale.US, battery.temperatureC)}°C",
                        valueColor = when {
                            battery.temperatureC >= 42f -> HyperRed
                            battery.temperatureC >= 38f -> HyperAmber
                            else -> TextPrimary
                        },
                        modifier = Modifier.weight(1f),
                    )
                    CompactBatteryMetricTile(
                        label = "Voltage",
                        value = "${"%.2f".format(Locale.US, voltageVolts)}V",
                        valueColor = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    CompactBatteryMetricTile(
                        label = "Est. Left",
                        value = battery.estimatedTimeLabel,
                        valueColor = HyperEmerald,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 2. Compact Device & RAM Hardware Strip
        item {
            LiquidGlassCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "${deviceInfo.deviceName} • ${deviceInfo.cpuCores} Cores",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "RAM Free: ${HardwareTelemetry.formatBytes(ram.availableBytes)} / ${HardwareTelemetry.formatBytes(ram.totalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${deviceInfo.androidVersion} • ${deviceInfo.refreshRateHz}Hz • ${battery.technology}",
                            style = MaterialTheme.typography.labelSmall,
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
                        border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.38f)),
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

        // 3. Drill-Down Option Cards
        item {
            SectionHeader(
                title = "Battery Controls",
                subtitle = "Tap an option to inspect graphs, alarms & capsule settings",
            )
        }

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
    }
}
