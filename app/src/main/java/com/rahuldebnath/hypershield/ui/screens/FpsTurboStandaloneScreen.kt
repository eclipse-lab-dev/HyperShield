package com.rahuldebnath.hypershield.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.rahuldebnath.hypershield.hardware.DeviceHardwareInfo
import com.rahuldebnath.hypershield.hardware.InstalledAppEntry
import com.rahuldebnath.hypershield.hardware.ShortcutHelper
import com.rahuldebnath.hypershield.ui.PermissionSnapshot
import com.rahuldebnath.hypershield.ui.components.GlassCircleIconButton
import com.rahuldebnath.hypershield.ui.components.HyperPrimaryGradient
import com.rahuldebnath.hypershield.ui.components.LiquidGlassBackdrop
import com.rahuldebnath.hypershield.ui.screens.tools.FpsTurboTab
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.ObsidianInnerRow
import com.rahuldebnath.hypershield.ui.theme.TextOnAccent
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FpsTurboStandaloneScreen(
    settings: HyperShieldSettingsState,
    permissions: PermissionSnapshot,
    deviceInfo: DeviceHardwareInfo,
    isFpsServiceRunning: Boolean,
    fpsOverlayNotice: String?,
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
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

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

    LiquidGlassBackdrop(modifier = modifier) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = TextPrimary,
                        navigationIconContentColor = TextPrimary,
                        actionIconContentColor = TextPrimary,
                    ),
                    navigationIcon = {
                        GlassCircleIconButton(
                            onClick = onBack,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .testTag("fps_turbo_back_button"),
                        )
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(HyperPrimaryGradient),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = "FPS Turbo",
                                    tint = TextOnAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "FPS Turbo",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${deviceInfo.refreshRateHz}Hz • Game HUD & Crosshair",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { ShortcutHelper.pinFpsTurboShortcut(context) }
                                .testTag("fps_turbo_pin_shortcut_button"),
                            shape = RoundedCornerShape(50),
                            color = ObsidianInnerRow,
                            border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddToHomeScreen,
                                    contentDescription = "Add FPS Turbo to Home Screen",
                                    tint = HyperCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Pin",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HyperCyan,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            FpsTurboTab(
                settings = settings,
                permissions = permissions,
                deviceInfo = deviceInfo,
                isFpsServiceRunning = isFpsServiceRunning,
                overlayNotice = fpsOverlayNotice,
                onDismissOverlayNotice = onDismissOverlayNotice,
                launcherApps = launcherApps,
                onToggleAlwaysShow = onToggleAlwaysShow,
                onToggleAutoGamesOnly = onToggleAutoGamesOnly,
                onToggleSidebarAlwaysShow = onToggleSidebarAlwaysShow,
                onToggleSidebarAutoGamesOnly = onToggleSidebarAutoGamesOnly,
                onSelectPreset = onSelectPreset,
                onPreviewOverlayAppearance = onPreviewOverlayAppearance,
                onChangeWidthDp = onChangeWidthDp,
                onChangeHeightDp = onChangeHeightDp,
                onChangeScale = onChangeScale,
                onChangeOpacity = onChangeOpacity,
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
                onToggleLockHudPosition = onToggleLockHudPosition,
                onSelectTelemetryRefreshMs = onSelectTelemetryRefreshMs,
                onToggleThermalAlert = onToggleThermalAlert,
                onSelectThermalThresholdC = onSelectThermalThresholdC,
                onToggleLiveNetSpeed = onToggleLiveNetSpeed,
                onToggleLivePing = onToggleLivePing,
                onToggleCrosshair = onToggleCrosshair,
                onSelectCrosshairStyle = onSelectCrosshairStyle,
                onSelectCrosshairColor = onSelectCrosshairColor,
                onPreviewCrosshairAppearance = onPreviewCrosshairAppearance,
                onChangeCrosshairSizeDp = onChangeCrosshairSizeDp,
                onChangeCrosshairOpacity = onChangeCrosshairOpacity,
                onNudgeCrosshairOffset = onNudgeCrosshairOffset,
                onResetCrosshairOffset = onResetCrosshairOffset,
                onSaveCustomPrivateDns = onSaveCustomPrivateDns,
                onSelectCallBlockTarget = onSelectCallBlockTarget,
                onToggleAutoBlockCallsInGames = onToggleAutoBlockCallsInGames,
                onToggleFallbackUnknownSim = onToggleFallbackUnknownSim,
                onResetBlockedCallCount = onResetBlockedCallCount,
                onToggleShizukuProMode = onToggleShizukuProMode,
                onClearGameSessions = onClearGameSessions,
                onAddGame = onAddGame,
                onRemoveGame = onRemoveGame,
                onToggleAutoFpsGame = onToggleAutoFpsGame,
                onRefreshPermissions = onRefreshPermissions,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }
    }
}
