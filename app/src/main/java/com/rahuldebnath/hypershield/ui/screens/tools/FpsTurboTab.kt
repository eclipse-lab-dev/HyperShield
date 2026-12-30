package com.rahuldebnath.hypershield.ui.screens.tools

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.rahuldebnath.hypershield.ui.components.SectionHeader
import com.rahuldebnath.hypershield.ui.components.StatusPill
import com.rahuldebnath.hypershield.ui.theme.HyperAmber
import com.rahuldebnath.hypershield.ui.theme.HyperBlue
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.HyperIndigo
import com.rahuldebnath.hypershield.ui.theme.HyperLoveGlow
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.JetBrainsMonoFontFamily
import com.rahuldebnath.hypershield.ui.theme.ObsidianBorder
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

        // 1. Live Telemetry Waveform Deck Hero Card
        item {
            LiquidGlassCard(
                accentGlowColor = if (isFpsServiceRunning) HyperEmerald else HyperCyan,
                contentPadding = 16.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${deviceInfo.refreshRateHz} Hz",
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp,
                            ),
                            color = HyperCyan,
                        )
                        Text(
                            text = if (isFpsServiceRunning) {
                                "HUD ACTIVE • ${if (settings.shizukuProMode) "SHIZUKU PRO" else "ZERO-ROOT"}"
                            } else {
                                "PANEL READY • $armedGamesCount ARMED"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }

                    // Dual sRGB + Love Glow Status Ring (Real Panel/Modules Readiness)
                    val activeModulesCount = listOf(
                        settings.fpsAlwaysShow || settings.fpsAutoGamesOnly,
                        settings.sidebarAlwaysShow || settings.sidebarAutoGamesOnly,
                        settings.crosshairEnabled,
                        settings.thermalAlertEnabled,
                        settings.callBlockTarget != CallBlockTarget.OFF || settings.autoBlockCallsInGames,
                    ).count { it }

                    Box(
                        modifier = Modifier.size(92.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val outerStroke = 7.dp.toPx()
                            val innerStroke = 5.dp.toPx()
                            val outerSize = size.minDimension - outerStroke
                            val innerSize = outerSize - 18.dp.toPx()
                            val outerTL = Offset((size.width - outerSize) / 2f, (size.height - outerSize) / 2f)
                            val innerTL = Offset((size.width - innerSize) / 2f, (size.height - innerSize) / 2f)

                            drawArc(
                                color = ObsidianBorder,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = outerTL,
                                size = Size(outerSize, outerSize),
                                style = Stroke(width = outerStroke, cap = StrokeCap.Round),
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(HyperCyan, HyperBlue, HyperIndigo, HyperCyan),
                                ),
                                startAngle = -90f,
                                sweepAngle = ((activeModulesCount / 5f).coerceIn(0.15f, 1f)) * 360f,
                                useCenter = false,
                                topLeft = outerTL,
                                size = Size(outerSize, outerSize),
                                style = Stroke(width = outerStroke, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = ObsidianBorder.copy(alpha = 0.55f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = innerTL,
                                size = Size(innerSize, innerSize),
                                style = Stroke(width = innerStroke, cap = StrokeCap.Round),
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(HyperEmerald, HyperLoveGlow, HyperCyan, HyperEmerald),
                                ),
                                startAngle = -90f,
                                sweepAngle = if (isFpsServiceRunning) 320f else 180f,
                                useCenter = false,
                                topLeft = innerTL,
                                size = Size(innerSize, innerSize),
                                style = Stroke(width = innerStroke, cap = StrokeCap.Round),
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$activeModulesCount/5",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = TextPrimary,
                            )
                            Text(
                                text = "Modules",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = TextSecondary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Soft glowing dual-wave deck graphic
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x66081224))
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gridColor = Color.White.copy(alpha = 0.08f)
                        for (i in 1..2) {
                            val y = size.height * (i / 3f)
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        }

                        val waveA = listOf(0.72f, 0.56f, 0.68f, 0.38f, 0.54f, 0.24f, 0.42f, 0.28f, 0.35f)
                        val waveB = listOf(0.58f, 0.48f, 0.52f, 0.62f, 0.42f, 0.34f, 0.48f, 0.32f, 0.24f)

                        fun drawWave(pts: List<Float>, strokeBrush: Brush, fillAlpha: Float, tint: Color) {
                            val step = size.width / (pts.size - 1)
                            val path = Path()
                            val fill = Path()
                            pts.forEachIndexed { idx, frac ->
                                val x = idx * step
                                val y = size.height * frac
                                if (idx == 0) {
                                    path.moveTo(x, y)
                                    fill.moveTo(x, size.height)
                                    fill.lineTo(x, y)
                                } else {
                                    val px = (idx - 1) * step
                                    val py = size.height * pts[idx - 1]
                                    val cx = (px + x) / 2f
                                    path.cubicTo(cx, py, cx, y, x, y)
                                    fill.cubicTo(cx, py, cx, y, x, y)
                                }
                            }
                            fill.lineTo(size.width, size.height)
                            fill.close()
                            drawPath(
                                path = fill,
                                brush = Brush.verticalGradient(listOf(tint.copy(alpha = fillAlpha), Color.Transparent)),
                            )
                            drawPath(
                                path = path,
                                brush = strokeBrush,
                                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }

                        drawWave(
                            waveA,
                            Brush.horizontalGradient(listOf(HyperEmerald, HyperCyan, HyperBlue)),
                            0.20f,
                            HyperCyan,
                        )
                        drawWave(
                            waveB,
                            Brush.horizontalGradient(listOf(HyperIndigo, HyperLoveGlow, HyperCyan)),
                            0.14f,
                            HyperLoveGlow,
                        )
                    }
                    StatusPill(
                        text = if (isFpsServiceRunning) "ACTIVE" else "STANDBY",
                        accentColor = if (isFpsServiceRunning) HyperEmerald else HyperCyan,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
        }

        // 2. Active Modules Horizontal Carousel
        item {
            SectionHeader(
                title = "Active Modules Carousel",
                subtitle = "Tap any glowing tile to configure instantly",
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    TurboCarouselCard(
                        title = "FPS Pill",
                        subtitle = fpsModeSummary,
                        icon = Icons.Rounded.Speed,
                        accent = HyperCyan,
                        active = settings.fpsAlwaysShow || settings.fpsAutoGamesOnly,
                        onClick = { activeDetail = FpsDetailScreen.OVERLAY_APPEARANCE },
                    )
                }
                item {
                    TurboCarouselCard(
                        title = "Shield Orb",
                        subtitle = sidebarModeSummary,
                        icon = Icons.Rounded.ViewSidebar,
                        accent = HyperEmerald,
                        active = settings.sidebarAlwaysShow || settings.sidebarAutoGamesOnly,
                        onClick = { activeDetail = FpsDetailScreen.SIDEBAR_CONTROLS },
                    )
                }
                item {
                    TurboCarouselCard(
                        title = "Crosshair",
                        subtitle = if (settings.crosshairEnabled) settings.crosshairStyle.label else "OFF",
                        icon = Icons.Rounded.CenterFocusStrong,
                        accent = HyperLoveGlow,
                        active = settings.crosshairEnabled,
                        onClick = { activeDetail = FpsDetailScreen.GAMING_CROSSHAIR },
                    )
                }
                item {
                    TurboCarouselCard(
                        title = "Thermal",
                        subtitle = if (settings.thermalAlertEnabled) "${settings.thermalAlertThresholdC}°C" else refreshLabel,
                        icon = Icons.Rounded.Thermostat,
                        accent = HyperAmber,
                        active = settings.thermalAlertEnabled,
                        onClick = { activeDetail = FpsDetailScreen.THERMAL_PING_ALERTS },
                    )
                }
                if (CallBlockerHelper.isSupported()) {
                    item {
                        val activeCall = settings.callBlockTarget != CallBlockTarget.OFF || settings.autoBlockCallsInGames
                        TurboCarouselCard(
                            title = "Call Block",
                            subtitle = if (activeCall) "Armed" else "OFF",
                            icon = Icons.Rounded.PhoneDisabled,
                            accent = HyperIndigo,
                            active = activeCall,
                            onClick = { activeDetail = FpsDetailScreen.CALL_BLOCKER },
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

@Composable
private fun TurboCarouselCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
) {
    LiquidGlassCard(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        cornerRadius = 22.dp,
        accentGlowColor = if (active) accent else null,
        contentPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (active) 0.26f else 0.14f))
                    .border(1.dp, accent.copy(alpha = if (active) 0.60f else 0.30f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (active) accent else TextSecondary,
                    modifier = Modifier.size(19.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (active) accent else Color.White.copy(alpha = 0.20f)),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) accent else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
