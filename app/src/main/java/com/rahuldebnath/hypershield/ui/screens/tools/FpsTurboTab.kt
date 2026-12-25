package com.rahuldebnath.hypershield.ui.screens.tools

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.CrosshairStyle
import com.rahuldebnath.hypershield.data.FpsOverlayPreset
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.data.ShieldOrbAccent
import com.rahuldebnath.hypershield.data.ShieldOrbGesture
import com.rahuldebnath.hypershield.data.ShieldOrbMode
import com.rahuldebnath.hypershield.data.ShieldOrbSlot
import com.rahuldebnath.hypershield.gameturbo.FloatingFpsService
import com.rahuldebnath.hypershield.hardware.CallBlockerHelper
import com.rahuldebnath.hypershield.hardware.DeveloperTweaksHelper
import com.rahuldebnath.hypershield.hardware.DeviceHardwareInfo
import com.rahuldebnath.hypershield.hardware.InstalledAppEntry
import com.rahuldebnath.hypershield.ui.PermissionSnapshot
import com.rahuldebnath.hypershield.ui.components.GlassOptionCard
import com.rahuldebnath.hypershield.ui.components.LiquidGlassCard
import com.rahuldebnath.hypershield.ui.components.ObsidianInnerSurface
import com.rahuldebnath.hypershield.ui.components.SectionHeader
import com.rahuldebnath.hypershield.ui.components.StatusPill
import com.rahuldebnath.hypershield.ui.theme.HyperAmber
import com.rahuldebnath.hypershield.ui.theme.HyperBlue
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.HyperIndigo
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun FpsTurboTab(
    settings: HyperShieldSettingsState,
    permissions: PermissionSnapshot,
    deviceInfo: DeviceHardwareInfo,
    isFpsServiceRunning: Boolean,
    overlayNotice: String?,
    onDismissOverlayNotice: () -> Unit,
    launcherApps: List<InstalledAppEntry>,
    onToggleAlwaysShow: (Boolean) -> Unit,
    onToggleAutoGamesOnly: (Boolean) -> Unit,
    onToggleSidebarAlwaysShow: (Boolean) -> Unit,
    onToggleSidebarAutoGamesOnly: (Boolean) -> Unit,
    onSelectPreset: (FpsOverlayPreset) -> Unit,
    onPreviewOverlayAppearance: (widthDp: Int, heightDp: Int, scale: Float, opacity: Float) -> Unit,
    onChangeWidthDp: (Int) -> Unit,
    onChangeHeightDp: (Int) -> Unit,
    onChangeScale: (Float) -> Unit,
    onChangeOpacity: (Float) -> Unit,
    onSelectShieldOrbMode: (ShieldOrbMode) -> Unit,
    onSelectShieldOrbGesture: (ShieldOrbGesture) -> Unit,
    onPreviewShieldOrbAppearance: (sizeDp: Int, idleOpacity: Float, accent: ShieldOrbAccent) -> Unit,
    onChangeShieldOrbSizeDp: (Int) -> Unit,
    onChangeShieldOrbIdleOpacity: (Float) -> Unit,
    onToggleShieldOrbAutoTuck: (Boolean) -> Unit,
    onToggleShieldOrbMoveAsideFullscreen: (Boolean) -> Unit,
    onToggleShieldOrbHideOnLandscape: (Boolean) -> Unit,
    onToggleCloseOrbOnOutsideTap: (Boolean) -> Unit,
    onChangeShieldOrbHiddenApps: (Set<String>) -> Unit,
    onSelectShieldOrbAccent: (ShieldOrbAccent) -> Unit,
    onChangeShieldOrbSlots: (List<ShieldOrbSlot>) -> Unit,
    onResetShieldOrbDefaults: () -> Unit,
    onToggleLockHudPosition: (Boolean) -> Unit,
    onSelectTelemetryRefreshMs: (Long) -> Unit,
    onToggleThermalAlert: (Boolean) -> Unit,
    onSelectThermalThresholdC: (Int) -> Unit,
    onToggleLiveNetSpeed: (Boolean) -> Unit,
    onToggleLivePing: (Boolean) -> Unit,
    onToggleCrosshair: (Boolean) -> Unit,
    onSelectCrosshairStyle: (CrosshairStyle) -> Unit = {},
    onSelectCrosshairColor: (Int) -> Unit = {},
    onPreviewCrosshairAppearance: (sizeDp: Int, opacity: Float) -> Unit = { _, _ -> },
    onChangeCrosshairSizeDp: (Int) -> Unit = {},
    onChangeCrosshairOpacity: (Float) -> Unit = {},
    onNudgeCrosshairOffset: (deltaX: Int, deltaY: Int) -> Unit = { _, _ -> },
    onResetCrosshairOffset: () -> Unit = {},
    onSaveCustomPrivateDns: (String) -> Unit = {},
    onSelectCallBlockTarget: (CallBlockTarget) -> Unit = {},
    onToggleAutoBlockCallsInGames: (Boolean) -> Unit = {},
    onToggleFallbackUnknownSim: (Boolean) -> Unit = {},
    onResetBlockedCallCount: () -> Unit = {},
    onToggleShizukuProMode: (Boolean) -> Unit,
    onClearGameSessions: () -> Unit,
    onAddGame: (String) -> Unit,
    onRemoveGame: (String) -> Unit,
    onToggleAutoFpsGame: (String, Boolean) -> Unit,
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var activeDetail by rememberSaveable { mutableStateOf<FpsDetailScreen?>(null) }
    var showAddGamePicker by remember { mutableStateOf(false) }
    var localPermissionHint by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(context) {
        FloatingFpsService.ensureSyncedWithPreferences(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                FloatingFpsService.ensureSyncedWithPreferences(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            localPermissionHint = "Notifications are optional, but enabling them keeps the Floating FPS HUD status visible on Android 13+."
        }
        onRefreshPermissions()
    }

    fun requestNotificationIfNeeded() {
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
                } catch (_: SecurityException) {
                    localPermissionHint = "Enable Notifications for HyperShield in App Info if the FPS HUD notification is hidden."
                } catch (_: IllegalStateException) {
                    // Safely ignore if activity cannot launch runtime prompt
                } catch (_: Exception) {
                    // Safely ignore if activity cannot launch runtime prompt
                }
            }
        }
    }

    val appLookup = remember(launcherApps) { launcherApps.associateBy { it.packageName } }
    val selectedGames = remember(settings.selectedGamePackages, appLookup) {
        settings.selectedGamePackages.mapNotNull { pkg ->
            appLookup[pkg] ?: InstalledAppEntry(
                packageName = pkg,
                appName = pkg.substringAfterLast('.'),
                versionName = "",
                isSystemApp = false,
                isLaunchable = true,
                icon = null,
            )
        }.sortedBy { it.appName.lowercase() }
    }
    val armedGamesCount = remember(selectedGames, settings.autoFpsGamePackages) {
        selectedGames.count { settings.autoFpsGamePackages.contains(it.packageName) }
    }

    if (showAddGamePicker) {
        AddGamePickerDialog(
            allApps = launcherApps,
            alreadyAdded = settings.selectedGamePackages,
            onAddGame = { pkg -> onAddGame(pkg) },
            onDismiss = { showAddGamePicker = false },
        )
    }

    when (activeDetail) {
        FpsDetailScreen.OVERLAY_APPEARANCE -> {
            FpsOverlayAppearanceDetailScreen(
                settings = settings,
                permissions = permissions,
                deviceInfo = deviceInfo,
                onRequestNotificationPermission = { requestNotificationIfNeeded() },
                onRequestOverlayHint = { localPermissionHint = it },
                onToggleAlwaysShow = onToggleAlwaysShow,
                onToggleAutoGamesOnly = onToggleAutoGamesOnly,
                onSelectPreset = onSelectPreset,
                onPreviewOverlayAppearance = onPreviewOverlayAppearance,
                onChangeWidthDp = onChangeWidthDp,
                onChangeHeightDp = onChangeHeightDp,
                onChangeScale = onChangeScale,
                onChangeOpacity = onChangeOpacity,
                onToggleLockHudPosition = onToggleLockHudPosition,
                onToggleLiveNetSpeed = onToggleLiveNetSpeed,
                onBack = { activeDetail = null },
                modifier = modifier,
            )
            return
        }
        FpsDetailScreen.SIDEBAR_CONTROLS -> {
            ShieldOrbDetailScreen(
                settings = settings,
                permissions = permissions,
                launcherApps = launcherApps,
                onRequestNotificationPermission = { requestNotificationIfNeeded() },
                onRequestOverlayHint = { localPermissionHint = it },
                onToggleSidebarAlwaysShow = onToggleSidebarAlwaysShow,
                onToggleSidebarAutoGamesOnly = onToggleSidebarAutoGamesOnly,
                onSelectShieldOrbMode = onSelectShieldOrbMode,
                onSelectShieldOrbGesture = onSelectShieldOrbGesture,
                onPreviewShieldOrbAppearance = onPreviewShieldOrbAppearance,
                onChangeShieldOrbSizeDp = onChangeShieldOrbSizeDp,
                onChangeShieldOrbIdleOpacity = onChangeShieldOrbIdleOpacity,
                onToggleShieldOrbAutoTuck = onToggleShieldOrbAutoTuck,
                onToggleShieldOrbMoveAsideFullscreen = onToggleShieldOrbMoveAsideFullscreen,
                onToggleShieldOrbHideOnLandscape = onToggleShieldOrbHideOnLandscape,
                onToggleCloseOrbOnOutsideTap = onToggleCloseOrbOnOutsideTap,
                onChangeShieldOrbHiddenApps = onChangeShieldOrbHiddenApps,
                onSelectShieldOrbAccent = onSelectShieldOrbAccent,
                onChangeShieldOrbSlots = onChangeShieldOrbSlots,
                onResetShieldOrbDefaults = onResetShieldOrbDefaults,
                onBack = { activeDetail = null },
                modifier = modifier,
            )
            return
        }
        FpsDetailScreen.POWER_TWEAKS -> {
            FpsPowerTweaksDetailScreen(
                deviceInfo = deviceInfo,
                customPrivateDns = settings.customPrivateDns,
                onSaveCustomPrivateDns = onSaveCustomPrivateDns,
                onBack = { activeDetail = null },
                modifier = modifier,
            )
            return
        }
        FpsDetailScreen.GAMING_CROSSHAIR -> {
            GamingCrosshairDetailScreen(
                settings = settings,
                onRequestOverlayHint = { localPermissionHint = it },
                onToggleCrosshair = onToggleCrosshair,
                onSelectCrosshairStyle = onSelectCrosshairStyle,
                onSelectCrosshairColor = onSelectCrosshairColor,
                onPreviewCrosshairAppearance = onPreviewCrosshairAppearance,
                onChangeCrosshairSizeDp = onChangeCrosshairSizeDp,
                onChangeCrosshairOpacity = onChangeCrosshairOpacity,
                onNudgeCrosshairOffset = onNudgeCrosshairOffset,
                onResetCrosshairOffset = onResetCrosshairOffset,
                onBack = { activeDetail = null },
                modifier = modifier,
            )
            return
        }
        FpsDetailScreen.THERMAL_PING_ALERTS -> {
            ThermalPingAlertsDetailScreen(
                settings = settings,
                permissions = permissions,
                onSelectTelemetryRefreshMs = onSelectTelemetryRefreshMs,
                onToggleLivePing = onToggleLivePing,
                onToggleThermalAlert = onToggleThermalAlert,
                onSelectThermalThresholdC = onSelectThermalThresholdC,
                onRefreshPermissions = onRefreshPermissions,
                onBack = { activeDetail = null },
                modifier = modifier,
            )
            return
        }
        FpsDetailScreen.ENGINE_AND_PROFILER -> {
            EngineAndProfilerDetailScreen(
                settings = settings,
                permissions = permissions,
                deviceInfo = deviceInfo,
                selectedGames = selectedGames,
                armedGamesCount = armedGamesCount,
                onShowAddGamePicker = { showAddGamePicker = true },
                onToggleShizukuProMode = onToggleShizukuProMode,
                onClearGameSessions = onClearGameSessions,
                onRemoveGame = onRemoveGame,
                onToggleAutoFpsGame = onToggleAutoFpsGame,
                onBack = { activeDetail = null },
                modifier = modifier,
            )
            return
        }
        FpsDetailScreen.CALL_BLOCKER -> {
            CallBlockerDetailScreen(
                settings = settings,
                onSelectCallBlockTarget = onSelectCallBlockTarget,
                onToggleAutoBlockInGames = onToggleAutoBlockCallsInGames,
                onToggleFallbackUnknownSim = onToggleFallbackUnknownSim,
                onResetBlockedCallCount = onResetBlockedCallCount,
                onBack = { activeDetail = null },
                modifier = modifier,
            )
            return
        }
        null -> Unit
    }

    val fpsModeSummary = when {
        settings.fpsAlwaysShow -> "Always On"
        settings.fpsAutoGamesOnly -> "Auto ($armedGamesCount)"
        else -> "Standby"
    }
    val sidebarModeSummary = when {
        settings.sidebarAlwaysShow -> "Always On"
        settings.sidebarAutoGamesOnly -> "Auto ($armedGamesCount)"
        else -> "Standby"
    }
    val refreshLabel = when (settings.telemetryRefreshIntervalMs) {
        500L -> "0.5s"
        1_000L -> "1s"
        else -> "2s"
    }
    val hasWriteSecure = remember(context, permissions) {
        DeveloperTweaksHelper.hasWriteSecureSettings(context)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val activeBanner = overlayNotice ?: localPermissionHint
        if (!activeBanner.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = HyperAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, HyperAmber.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fps_permission_notice_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = activeBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = HyperAmber,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                localPermissionHint = null
                                onDismissOverlayNotice()
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss notice",
                                tint = HyperAmber,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Master HUD Status Hero Card
        item {
            LiquidGlassCard(
                accentGlowColor = if (isFpsServiceRunning) HyperCyan else null,
                contentPadding = 18.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Game HUD Engine",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Zero-root Display FPS • ${deviceInfo.refreshRateHz}Hz Panel",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = if (isFpsServiceRunning) "ACTIVE" else "STANDBY",
                        accentColor = if (isFpsServiceRunning) HyperEmerald else TextSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ObsidianInnerSurface(
                        modifier = Modifier.weight(1f),
                        contentPaddingHorizontal = 12.dp,
                        contentPaddingVertical = 10.dp,
                    ) {
                        Text(
                            text = "Overlay",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = fpsModeSummary,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (settings.fpsAlwaysShow || settings.fpsAutoGamesOnly) HyperCyan else TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    ObsidianInnerSurface(
                        modifier = Modifier.weight(1f),
                        contentPaddingHorizontal = 12.dp,
                        contentPaddingVertical = 10.dp,
                    ) {
                        Text(
                            text = "Shield Orb",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = sidebarModeSummary,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (settings.sidebarAlwaysShow || settings.sidebarAutoGamesOnly) HyperEmerald else TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "HUD Modules",
                subtitle = "Configure overlays, controls, crosshair & game sessions",
            )
        }

        item {
            GlassOptionCard(
                title = "FPS Overlay & Appearance",
                subtitle = "${settings.fpsOverlayPreset.label} • ${(settings.fpsOverlayScale * 100).roundToInt()}% scale • Lock & Net Speed",
                icon = Icons.Rounded.Speed,
                iconAccent = HyperCyan,
                statusBadgeText = fpsModeSummary,
                statusBadgeColor = if (settings.fpsAlwaysShow || settings.fpsAutoGamesOnly) HyperCyan else TextSecondary,
                onClick = { activeDetail = FpsDetailScreen.OVERLAY_APPEARANCE },
                modifier = Modifier.testTag("fps_option_overlay_appearance"),
            )
        }

        item {
            GlassOptionCard(
                title = "Shield Orb & Quick Arc",
                subtitle = "${settings.shieldOrbMode.label} • ${settings.shieldOrbSizeDp}dp orb • 5 shortcuts",
                icon = Icons.Rounded.ViewSidebar,
                iconAccent = HyperEmerald,
                statusBadgeText = sidebarModeSummary,
                statusBadgeColor = if (settings.sidebarAlwaysShow || settings.sidebarAutoGamesOnly) HyperEmerald else TextSecondary,
                onClick = { activeDetail = FpsDetailScreen.SIDEBAR_CONTROLS },
                modifier = Modifier.testTag("fps_option_sidebar_controls"),
            )
        }

        item {
            GlassOptionCard(
                title = "Power Tweaks",
                subtitle = "Animation scale, refresh rate lock & Private DNS",
                icon = Icons.Rounded.Bolt,
                iconAccent = HyperBlue,
                statusBadgeText = if (hasWriteSecure) "Unlocked" else "1-Time Setup",
                statusBadgeColor = if (hasWriteSecure) HyperEmerald else HyperAmber,
                onClick = { activeDetail = FpsDetailScreen.POWER_TWEAKS },
                modifier = Modifier.testTag("fps_option_power_tweaks"),
            )
        }

        item {
            GlassOptionCard(
                title = "Gaming Crosshair",
                subtitle = "${settings.crosshairStyle.label} reticle • ${settings.crosshairSizeDp}dp • Offset (${settings.crosshairOffsetX}, ${settings.crosshairOffsetY})",
                icon = Icons.Rounded.CenterFocusStrong,
                iconAccent = HyperIndigo,
                statusBadgeText = if (settings.crosshairEnabled) "ON" else "OFF",
                statusBadgeColor = if (settings.crosshairEnabled) HyperCyan else TextSecondary,
                onClick = { activeDetail = FpsDetailScreen.GAMING_CROSSHAIR },
                modifier = Modifier.testTag("fps_option_gaming_crosshair"),
            )
        }

        item {
            GlassOptionCard(
                title = "Thermal, Ping & Alerts",
                subtitle = "Poll $refreshLabel • Threshold ${settings.thermalAlertThresholdC}°C • DND",
                icon = Icons.Rounded.Thermostat,
                iconAccent = HyperRed,
                statusBadgeText = if (settings.thermalAlertEnabled) "${settings.thermalAlertThresholdC}°C" else refreshLabel,
                statusBadgeColor = if (settings.thermalAlertEnabled) HyperRed else HyperCyan,
                onClick = { activeDetail = FpsDetailScreen.THERMAL_PING_ALERTS },
                modifier = Modifier.testTag("fps_option_thermal_ping"),
            )
        }

        if (CallBlockerHelper.isSupported()) {
            item {
                val callBadgeText = when {
                    settings.callBlockTarget != CallBlockTarget.OFF -> settings.callBlockTarget.shortLabel
                    settings.autoBlockCallsInGames -> "Auto"
                    else -> "Off"
                }
                val callBadgeColor = when {
                    settings.callBlockTarget == CallBlockTarget.BOTH -> HyperRed
                    settings.callBlockTarget != CallBlockTarget.OFF -> HyperAmber
                    settings.autoBlockCallsInGames -> HyperCyan
                    else -> TextSecondary
                }
                GlassOptionCard(
                    title = "Game Call Blocker",
                    subtitle = "Zero-root Dual-SIM call screening • ${settings.blockedCallCount} blocked",
                    icon = Icons.Rounded.PhoneDisabled,
                    iconAccent = if (settings.callBlockTarget != CallBlockTarget.OFF) HyperRed else HyperCyan,
                    statusBadgeText = callBadgeText,
                    statusBadgeColor = callBadgeColor,
                    onClick = { activeDetail = FpsDetailScreen.CALL_BLOCKER },
                    modifier = Modifier.testTag("fps_option_call_blocker"),
                )
            }
        }

        item {
            GlassOptionCard(
                title = "FPS Engine & Session Profiler",
                subtitle = "${settings.gameSessions.size} sessions • $armedGamesCount armed games • Keep-Alive",
                icon = Icons.Rounded.QueryStats,
                iconAccent = HyperAmber,
                statusBadgeText = if (settings.shizukuProMode) "Shizuku" else "Zero-Root",
                statusBadgeColor = if (settings.shizukuProMode) HyperCyan else HyperEmerald,
                onClick = { activeDetail = FpsDetailScreen.ENGINE_AND_PROFILER },
                modifier = Modifier.testTag("fps_option_engine_profiler"),
            )
        }
    }
}
