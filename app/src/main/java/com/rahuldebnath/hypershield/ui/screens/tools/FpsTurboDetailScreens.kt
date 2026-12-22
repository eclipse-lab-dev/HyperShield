package com.rahuldebnath.hypershield.ui.screens.tools

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rahuldebnath.hypershield.data.CrosshairStyle
import com.rahuldebnath.hypershield.data.FpsOverlayPreset
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.hardware.DeviceHardwareInfo
import com.rahuldebnath.hypershield.hardware.HardwareTelemetry
import com.rahuldebnath.hypershield.hardware.InstalledAppEntry
import com.rahuldebnath.hypershield.hardware.SystemSettingsNavigator
import com.rahuldebnath.hypershield.ui.PermissionSnapshot
import com.rahuldebnath.hypershield.ui.components.AppIconThumbnail
import com.rahuldebnath.hypershield.ui.components.BackgroundKeepAliveCard
import com.rahuldebnath.hypershield.ui.components.GlassCircleIconButton
import com.rahuldebnath.hypershield.ui.components.GlassDetailTopBar
import com.rahuldebnath.hypershield.ui.components.HyperGradientButton
import com.rahuldebnath.hypershield.ui.components.LiquidGlassCard
import com.rahuldebnath.hypershield.ui.components.ObsidianInnerSurface
import com.rahuldebnath.hypershield.ui.components.PowerTweaksContent
import com.rahuldebnath.hypershield.ui.components.StatusPill
import com.rahuldebnath.hypershield.ui.theme.HyperAmber
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.JetBrainsMonoFontFamily
import com.rahuldebnath.hypershield.ui.theme.ObsidianBg
import com.rahuldebnath.hypershield.ui.theme.ObsidianBorder
import com.rahuldebnath.hypershield.ui.theme.ObsidianCard as ObsidianCardColor
import com.rahuldebnath.hypershield.ui.theme.ObsidianCardElevated
import com.rahuldebnath.hypershield.ui.theme.ObsidianInnerRow
import com.rahuldebnath.hypershield.ui.theme.TextOnAccent
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary
import kotlin.math.min
import kotlin.math.roundToInt

enum class FpsDetailScreen {
    OVERLAY_APPEARANCE,
    SIDEBAR_CONTROLS,
    POWER_TWEAKS,
    GAMING_CROSSHAIR,
    THERMAL_PING_ALERTS,
    ENGINE_AND_PROFILER,
    CALL_BLOCKER,
}

@Composable
fun FpsOverlayAppearanceDetailScreen(
    settings: HyperShieldSettingsState,
    permissions: PermissionSnapshot,
    deviceInfo: DeviceHardwareInfo,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayHint: (String) -> Unit,
    onToggleAlwaysShow: (Boolean) -> Unit,
    onToggleAutoGamesOnly: (Boolean) -> Unit,
    onSelectPreset: (FpsOverlayPreset) -> Unit,
    onPreviewOverlayAppearance: (widthDp: Int, heightDp: Int, scale: Float, opacity: Float) -> Unit,
    onChangeWidthDp: (Int) -> Unit,
    onChangeHeightDp: (Int) -> Unit,
    onChangeScale: (Float) -> Unit,
    onChangeOpacity: (Float) -> Unit,
    onToggleLockHudPosition: (Boolean) -> Unit,
    onToggleLiveNetSpeed: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var sliderWidthDp by remember(settings.fpsOverlayWidthDp) {
        mutableFloatStateOf(settings.fpsOverlayWidthDp.toFloat())
    }
    var sliderHeightDp by remember(settings.fpsOverlayHeightDp) {
        mutableFloatStateOf(settings.fpsOverlayHeightDp.toFloat())
    }
    var sliderScale by remember(settings.fpsOverlayScale) {
        mutableFloatStateOf(settings.fpsOverlayScale)
    }
    var sliderOpacity by remember(settings.fpsOverlayOpacity) {
        mutableFloatStateOf(settings.fpsOverlayOpacity)
    }
    var lastLiveSyncElapsedMs by remember { mutableLongStateOf(0L) }

    fun pushThrottledPreview(
        widthDp: Float = sliderWidthDp,
        heightDp: Float = sliderHeightDp,
        scale: Float = sliderScale,
        opacity: Float = sliderOpacity,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLiveSyncElapsedMs >= 120L) {
            lastLiveSyncElapsedMs = now
            onPreviewOverlayAppearance(
                widthDp.roundToInt(),
                heightDp.roundToInt(),
                scale,
                opacity,
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassDetailTopBar(
                title = "FPS Overlay & Appearance",
                subtitle = "${deviceInfo.refreshRateHz}Hz Display & Game Frame Meter",
                onBack = onBack,
            )
        }

        item {
            LiquidGlassCard(accentGlowColor = HyperCyan, contentPadding = 16.dp) {
                Text(
                    text = "Display Modes",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(10.dp))

                ObsidianInnerSurface {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Always Show (Normal Use)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Shows Display FPS overlay everywhere during normal phone use",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.fpsAlwaysShow,
                            onCheckedChange = { checked ->
                                if (checked && !permissions.hasOverlay) {
                                    onRequestOverlayHint("Grant 'Display over other apps' first, then return to enable Always Show.")
                                    SystemSettingsNavigator.openOverlayPermissionSettings(context)
                                } else {
                                    if (checked) onRequestNotificationPermission()
                                    onToggleAlwaysShow(checked)
                                }
                            },
                            modifier = Modifier.testTag("fps_always_show_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = HyperCyan,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianCardColor,
                                uncheckedBorderColor = ObsidianBorder,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ObsidianInnerSurface {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Only Selected Games (Auto)",
                                style = MaterialTheme.typography.titleSmall,
                                color = HyperEmerald,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Hidden in normal use; auto-shows when a selected game opens",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.fpsAutoGamesOnly,
                            onCheckedChange = { checked ->
                                when {
                                    checked && !permissions.hasOverlay -> {
                                        onRequestOverlayHint("Grant 'Display over other apps' first so the FPS HUD can render over games.")
                                        SystemSettingsNavigator.openOverlayPermissionSettings(context)
                                    }
                                    checked && !permissions.hasUsageAccess -> {
                                        onRequestOverlayHint("Grant 'Usage Access' so HyperShield can detect when your selected games open.")
                                        SystemSettingsNavigator.openUsageAccessSettings(context)
                                    }
                                    else -> {
                                        if (checked) onRequestNotificationPermission()
                                        onToggleAutoGamesOnly(checked)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("fps_auto_games_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = HyperEmerald,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianCardColor,
                                uncheckedBorderColor = ObsidianBorder,
                            ),
                        )
                    }
                }
            }
        }

        item {
            LiquidGlassCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "FPS Meter Size & Style",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${(sliderScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = HyperCyan,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xCC060A18))
                        .padding(horizontal = 8.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val previewW = sliderWidthDp.dp.coerceAtMost(maxWidth)
                    val previewH = sliderHeightDp.dp
                    val padV = if (sliderHeightDp <= 68f) 6.dp else 8.dp
                    val showPreviewSparkline = settings.fpsOverlayPreset != FpsOverlayPreset.MINI &&
                        sliderHeightDp >= if (settings.fpsOverlayPreset == FpsOverlayPreset.LARGE) 86f else 74f

                    Surface(
                        modifier = Modifier
                            .width(previewW)
                            .height(previewH)
                            .alpha(sliderOpacity),
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xE00B1228),
                        border = BorderStroke(1.2.dp, Color(0x47FFFFFF)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = padV),
                            verticalArrangement = if (showPreviewSparkline) {
                                Arrangement.spacedBy(2.dp)
                            } else {
                                Arrangement.Center
                            },
                        ) {
                            val previewNetSuffix = if (settings.showLiveNetSpeed) " • ↓ 124 KB/s" else ""
                            val previewEngineTag = if (settings.shizukuProMode) "GPU" else "Display"
                            val previewOnePercentLow = (deviceInfo.refreshRateHz * 0.92f).roundToInt()
                            when (settings.fpsOverlayPreset) {
                                FpsOverlayPreset.MINI -> {
                                    Text(
                                        text = "${deviceInfo.refreshRateHz} $previewEngineTag • 1% $previewOnePercentLow • 34.2°C",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = (12.5f * sliderScale).sp,
                                        ),
                                        color = HyperCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                FpsOverlayPreset.MEDIUM -> {
                                    Text(
                                        text = "${deviceInfo.refreshRateHz} FPS • 8.3 ms • 34.2°C",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = (13.5f * sliderScale).sp,
                                        ),
                                        color = HyperCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$previewEngineTag • ${deviceInfo.refreshRateHz}Hz • 1% $previewOnePercentLow$previewNetSuffix",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = (10.5f * sliderScale).sp,
                                        ),
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                FpsOverlayPreset.LARGE -> {
                                    Text(
                                        text = "${deviceInfo.refreshRateHz} FPS • 8.3 ms • 34.2°C",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = (14.5f * sliderScale).sp,
                                        ),
                                        color = HyperCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$previewEngineTag • ${deviceInfo.refreshRateHz}Hz • 1% Low $previewOnePercentLow",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = (10.5f * sliderScale).sp,
                                        ),
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (settings.showLiveNetSpeed) {
                                            "RAM: 4.12 GB • ↓ 124 KB/s"
                                        } else {
                                            "Free RAM: 4.12 GB"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = (10.5f * sliderScale).sp,
                                        ),
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (showPreviewSparkline) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                ) {
                                    val w = size.width
                                    val h = size.height
                                    if (w > 12f && h > 8f) {
                                        drawRoundRect(
                                            color = Color(0x8C080F24),
                                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                        )
                                        drawLine(
                                            color = Color(0x1EFFFFFF),
                                            start = Offset(4.dp.toPx(), h * 0.5f),
                                            end = Offset(w - 4.dp.toPx(), h * 0.5f),
                                            strokeWidth = 1.dp.toPx(),
                                        )
                                        val pts = listOf(0.74f, 0.80f, 0.78f, 0.88f, 0.85f, 0.92f, 0.90f, 0.95f)
                                        val pad = 5.dp.toPx()
                                        val stepX = (w - pad * 2f) / (pts.size - 1)
                                        val path = Path()
                                        pts.forEachIndexed { idx, norm ->
                                            val x = pad + idx * stepX
                                            val y = (h - pad) - norm * (h - pad * 2f)
                                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        }
                                        drawPath(
                                            path = path,
                                            color = HyperCyan,
                                            style = Stroke(
                                                width = 2.dp.toPx(),
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FpsOverlayPreset.entries.forEach { preset ->
                        val selected = settings.fpsOverlayPreset == preset
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectPreset(preset) }
                                .testTag("fps_preset_${preset.id.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) HyperCyan else ObsidianInnerRow,
                            border = BorderStroke(1.dp, if (selected) HyperCyan else ObsidianBorder),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) TextOnAccent else TextSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LabeledCyanSlider(
                    label = "Scale",
                    valueLabel = "${(sliderScale * 100).roundToInt()}%",
                    value = sliderScale,
                    onValueChange = { value ->
                        sliderScale = value
                        pushThrottledPreview(scale = value)
                    },
                    onValueChangeFinished = { onChangeScale(sliderScale) },
                    valueRange = HyperShieldSettingsState.MIN_OVERLAY_SCALE..HyperShieldSettingsState.MAX_OVERLAY_SCALE,
                    testTag = "fps_scale_slider",
                )

                LabeledCyanSlider(
                    label = "Opacity",
                    valueLabel = "${(sliderOpacity * 100).roundToInt()}%",
                    value = sliderOpacity,
                    onValueChange = { value ->
                        sliderOpacity = value
                        pushThrottledPreview(opacity = value)
                    },
                    onValueChangeFinished = { onChangeOpacity(sliderOpacity) },
                    valueRange = HyperShieldSettingsState.MIN_OVERLAY_OPACITY..HyperShieldSettingsState.MAX_OVERLAY_OPACITY,
                    testTag = "fps_opacity_slider",
                )

                LabeledCyanSlider(
                    label = "Overlay Width",
                    valueLabel = "${sliderWidthDp.roundToInt()} dp",
                    value = sliderWidthDp,
                    onValueChange = { value ->
                        sliderWidthDp = value
                        pushThrottledPreview(widthDp = value)
                    },
                    onValueChangeFinished = { onChangeWidthDp(sliderWidthDp.roundToInt()) },
                    valueRange = HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP.toFloat()..
                        HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP.toFloat(),
                    testTag = "fps_width_slider",
                )

                LabeledCyanSlider(
                    label = "Overlay Height",
                    valueLabel = "${sliderHeightDp.roundToInt()} dp",
                    value = sliderHeightDp,
                    onValueChange = { value ->
                        sliderHeightDp = value
                        pushThrottledPreview(heightDp = value)
                    },
                    onValueChangeFinished = { onChangeHeightDp(sliderHeightDp.roundToInt()) },
                    valueRange = HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP.toFloat()..
                        HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP.toFloat(),
                    testTag = "fps_height_slider",
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactPillToggleTile(
                        label = "Lock Position",
                        enabled = settings.lockHudPosition,
                        onClick = { onToggleLockHudPosition(!settings.lockHudPosition) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fps_lock_position_switch"),
                    )
                    CompactPillToggleTile(
                        label = "Net Speed",
                        enabled = settings.showLiveNetSpeed,
                        onClick = { onToggleLiveNetSpeed(!settings.showLiveNetSpeed) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fps_net_speed_switch"),
                    )
                }
            }
        }
    }
}

@Composable
fun HudSidebarControlsDetailScreen(
    settings: HyperShieldSettingsState,
    permissions: PermissionSnapshot,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayHint: (String) -> Unit,
    onToggleSidebarAlwaysShow: (Boolean) -> Unit,
    onToggleSidebarAutoGamesOnly: (Boolean) -> Unit,
    onPreviewEdgeHandleAppearance: (widthDp: Int, heightDp: Int, opacity: Float) -> Unit,
    onChangeEdgeHandleWidthDp: (Int) -> Unit,
    onChangeEdgeHandleHeightDp: (Int) -> Unit,
    onChangeEdgeHandleOpacity: (Float) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var edgeHandleWidthDp by remember(settings.edgeHandleWidthDp) {
        mutableFloatStateOf(settings.edgeHandleWidthDp.toFloat())
    }
    var edgeHandleHeightDp by remember(settings.edgeHandleHeightDp) {
        mutableFloatStateOf(settings.edgeHandleHeightDp.toFloat())
    }
    var edgeHandleOpacity by remember(settings.edgeHandleOpacity) {
        mutableFloatStateOf(settings.edgeHandleOpacity)
    }
    var lastEdgeSyncElapsedMs by remember { mutableLongStateOf(0L) }

    fun pushThrottledEdgeHandlePreview(
        widthDp: Float = edgeHandleWidthDp,
        heightDp: Float = edgeHandleHeightDp,
        opacity: Float = edgeHandleOpacity,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastEdgeSyncElapsedMs >= 120L) {
            lastEdgeSyncElapsedMs = now
            onPreviewEdgeHandleAppearance(
                widthDp.roundToInt(),
                heightDp.roundToInt(),
                opacity,
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassDetailTopBar(
                title = "HUD Sidebar & Handle",
                subtitle = "4-Tab Glass Game Sidebar & Edge Trigger",
                onBack = onBack,
            )
        }

        item {
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "Sidebar Display Modes",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Control Floating Sidebar for Normal Use & Selected Games independently",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(12.dp))

                ObsidianInnerSurface {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Always Show (Normal Use)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Keep floating Sidebar visible everywhere during normal phone use",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.sidebarAlwaysShow,
                            onCheckedChange = { checked ->
                                if (checked && !permissions.hasOverlay) {
                                    onRequestOverlayHint("Grant 'Display over other apps' first, then return to enable Always Show.")
                                    SystemSettingsNavigator.openOverlayPermissionSettings(context)
                                } else {
                                    if (checked) onRequestNotificationPermission()
                                    onToggleSidebarAlwaysShow(checked)
                                }
                            },
                            modifier = Modifier.testTag("sidebar_always_show_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = HyperCyan,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianCardColor,
                                uncheckedBorderColor = ObsidianBorder,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ObsidianInnerSurface {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Only Selected Games (Auto)",
                                style = MaterialTheme.typography.titleSmall,
                                color = HyperEmerald,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Auto-shows ONLY when a checked game is in foreground, hides on exit",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.sidebarAutoGamesOnly,
                            onCheckedChange = { checked ->
                                when {
                                    checked && !permissions.hasOverlay -> {
                                        onRequestOverlayHint("Grant 'Display over other apps' first so the Floating Sidebar can render over games.")
                                        SystemSettingsNavigator.openOverlayPermissionSettings(context)
                                    }
                                    checked && !permissions.hasUsageAccess -> {
                                        onRequestOverlayHint("Grant 'Usage Access' so HyperShield can detect when your selected games open.")
                                        SystemSettingsNavigator.openUsageAccessSettings(context)
                                    }
                                    else -> {
                                        if (checked) onRequestNotificationPermission()
                                        onToggleSidebarAutoGamesOnly(checked)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("sidebar_auto_games_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = HyperEmerald,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianCardColor,
                                uncheckedBorderColor = ObsidianBorder,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xCC060A18))
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height((edgeHandleHeightDp + 8f).coerceIn(48f, 92f).dp)
                            .background(HyperCyan.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(edgeHandleWidthDp.dp)
                                .height(edgeHandleHeightDp.coerceAtMost(84f).dp)
                                .alpha(edgeHandleOpacity)
                                .clip(
                                    RoundedCornerShape(
                                        topEnd = (edgeHandleWidthDp * 0.75f).coerceIn(4f, 10f).dp,
                                        bottomEnd = (edgeHandleWidthDp * 0.75f).coerceIn(4f, 10f).dp,
                                    ),
                                )
                                .background(Color(0xCC2CE5C6)),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(start = 28.dp, end = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "${edgeHandleWidthDp.roundToInt()}dp × ${edgeHandleHeightDp.roundToInt()}dp • ${(edgeHandleOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = HyperCyan,
                        )
                        Text(
                            text = "24dp easy-touch zone • Tap outside HUD to close",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LabeledCyanSlider(
                    label = "Handle Width",
                    valueLabel = "${edgeHandleWidthDp.roundToInt()} dp",
                    value = edgeHandleWidthDp,
                    onValueChange = { value ->
                        edgeHandleWidthDp = value
                        pushThrottledEdgeHandlePreview(widthDp = value)
                    },
                    onValueChangeFinished = { onChangeEdgeHandleWidthDp(edgeHandleWidthDp.roundToInt()) },
                    valueRange = HyperShieldSettingsState.MIN_EDGE_HANDLE_WIDTH_DP.toFloat()..
                        HyperShieldSettingsState.MAX_EDGE_HANDLE_WIDTH_DP.toFloat(),
                    testTag = "edge_handle_width_slider",
                )

                LabeledCyanSlider(
                    label = "Handle Height",
                    valueLabel = "${edgeHandleHeightDp.roundToInt()} dp",
                    value = edgeHandleHeightDp,
                    onValueChange = { value ->
                        edgeHandleHeightDp = value
                        pushThrottledEdgeHandlePreview(heightDp = value)
                    },
                    onValueChangeFinished = { onChangeEdgeHandleHeightDp(edgeHandleHeightDp.roundToInt()) },
                    valueRange = HyperShieldSettingsState.MIN_EDGE_HANDLE_HEIGHT_DP.toFloat()..
                        HyperShieldSettingsState.MAX_EDGE_HANDLE_HEIGHT_DP.toFloat(),
                    testTag = "edge_handle_height_slider",
                )

                LabeledCyanSlider(
                    label = "Handle Opacity",
                    valueLabel = "${(edgeHandleOpacity * 100).roundToInt()}%",
                    value = edgeHandleOpacity,
                    onValueChange = { value ->
                        edgeHandleOpacity = value
                        pushThrottledEdgeHandlePreview(opacity = value)
                    },
                    onValueChangeFinished = { onChangeEdgeHandleOpacity(edgeHandleOpacity) },
                    valueRange = HyperShieldSettingsState.MIN_EDGE_HANDLE_OPACITY..
                        HyperShieldSettingsState.MAX_EDGE_HANDLE_OPACITY,
                    testTag = "edge_handle_opacity_slider",
                )
            }
        }
    }
}

@Composable
fun FpsPowerTweaksDetailScreen(
    deviceInfo: DeviceHardwareInfo,
    customPrivateDns: String,
    onSaveCustomPrivateDns: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassDetailTopBar(
                title = "Power Tweaks",
                subtitle = "Animation scale, Hz lock & Private DNS",
                onBack = onBack,
            )
        }
        item {
            PowerTweaksContent(
                deviceInfo = deviceInfo,
                customPrivateDns = customPrivateDns,
                onSaveCustomPrivateDns = onSaveCustomPrivateDns,
                tagPrefix = "fps",
            )
        }
    }
}

@Composable
fun GamingCrosshairDetailScreen(
    settings: HyperShieldSettingsState,
    onRequestOverlayHint: (String) -> Unit,
    onToggleCrosshair: (Boolean) -> Unit,
    onSelectCrosshairStyle: (CrosshairStyle) -> Unit,
    onSelectCrosshairColor: (Int) -> Unit,
    onPreviewCrosshairAppearance: (sizeDp: Int, opacity: Float) -> Unit,
    onChangeCrosshairSizeDp: (Int) -> Unit,
    onChangeCrosshairOpacity: (Float) -> Unit,
    onNudgeCrosshairOffset: (deltaX: Int, deltaY: Int) -> Unit,
    onResetCrosshairOffset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var sliderSizeDp by remember(settings.crosshairSizeDp) {
        mutableFloatStateOf(settings.crosshairSizeDp.toFloat())
    }
    var sliderOpacity by remember(settings.crosshairOpacity) {
        mutableFloatStateOf(settings.crosshairOpacity)
    }
    var lastSyncMs by remember { mutableLongStateOf(0L) }

    fun pushPreview(sizeDp: Float = sliderSizeDp, opacity: Float = sliderOpacity) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSyncMs >= 100L) {
            lastSyncMs = now
            onPreviewCrosshairAppearance(sizeDp.roundToInt(), opacity)
        }
    }

    val reticleColor = Color(settings.crosshairColor)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassDetailTopBar(
                title = "Gaming Crosshair",
                subtitle = "Touch-through screen reticle overlay",
                onBack = onBack,
            )
        }

        item {
            LiquidGlassCard(
                accentGlowColor = if (settings.crosshairEnabled) reticleColor else null,
                contentPadding = 16.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Floating Crosshair Overlay",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Zero-touch overlay reticle centered on your display",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = settings.crosshairEnabled,
                        onCheckedChange = { next ->
                            if (next && !HardwareTelemetry.hasOverlayPermission(context)) {
                                onRequestOverlayHint("Grant 'Display over other apps' permission to enable the Floating Crosshair.")
                                SystemSettingsNavigator.openOverlayPermissionSettings(context)
                            } else {
                                onToggleCrosshair(next)
                            }
                        },
                        modifier = Modifier.testTag("fps_crosshair_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = HyperCyan,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = ObsidianCardColor,
                            uncheckedBorderColor = ObsidianBorder,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Live Reticle Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xCC060A18))
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val radius = (sliderSizeDp.dp.toPx() / 2f).coerceAtMost(min(cx, cy) - 6.dp.toPx())
                        val strokePx = 2.2.dp.toPx()
                        val outlineColor = Color.Black.copy(alpha = 0.7f * sliderOpacity)
                        val mainColor = reticleColor.copy(alpha = sliderOpacity)

                        when (settings.crosshairStyle) {
                            CrosshairStyle.DOT -> {
                                val r = (radius * 0.30f).coerceIn(2.5.dp.toPx(), 8.dp.toPx())
                                drawCircle(outlineColor, radius = r + 1.2.dp.toPx(), center = Offset(cx, cy))
                                drawCircle(mainColor, radius = r, center = Offset(cx, cy))
                            }
                            CrosshairStyle.PLUS -> {
                                val gap = (radius * 0.25f).coerceAtLeast(2.4.dp.toPx())
                                val outlineW = strokePx + 1.5.dp.toPx()
                                listOf(outlineColor to outlineW, mainColor to strokePx).forEach { (c, w) ->
                                    drawLine(c, Offset(cx - radius, cy), Offset(cx - gap, cy), strokeWidth = w, cap = StrokeCap.Round)
                                    drawLine(c, Offset(cx + gap, cy), Offset(cx + radius, cy), strokeWidth = w, cap = StrokeCap.Round)
                                    drawLine(c, Offset(cx, cy - radius), Offset(cx, cy - gap), strokeWidth = w, cap = StrokeCap.Round)
                                    drawLine(c, Offset(cx, cy + gap), Offset(cx, cy + radius), strokeWidth = w, cap = StrokeCap.Round)
                                }
                                drawCircle(mainColor, radius = 1.5.dp.toPx(), center = Offset(cx, cy))
                            }
                            CrosshairStyle.CIRCLE -> {
                                val r = radius * 0.82f
                                drawCircle(outlineColor, radius = r, center = Offset(cx, cy), style = Stroke(width = strokePx + 1.5.dp.toPx()))
                                drawCircle(mainColor, radius = r, center = Offset(cx, cy), style = Stroke(width = strokePx))
                                drawCircle(mainColor, radius = (radius * 0.18f).coerceAtLeast(2.dp.toPx()), center = Offset(cx, cy))
                            }
                            CrosshairStyle.X -> {
                                val outer = radius * 0.78f
                                val gap = (radius * 0.22f).coerceAtLeast(2.2.dp.toPx())
                                val outlineW = strokePx + 1.5.dp.toPx()
                                listOf(outlineColor to outlineW, mainColor to strokePx).forEach { (c, w) ->
                                    drawLine(c, Offset(cx - outer, cy - outer), Offset(cx - gap, cy - gap), strokeWidth = w, cap = StrokeCap.Round)
                                    drawLine(c, Offset(cx + gap, cy + gap), Offset(cx + outer, cy + outer), strokeWidth = w, cap = StrokeCap.Round)
                                    drawLine(c, Offset(cx + outer, cy - outer), Offset(cx + gap, cy - gap), strokeWidth = w, cap = StrokeCap.Round)
                                    drawLine(c, Offset(cx - gap, cy + gap), Offset(cx - outer, cy + outer), strokeWidth = w, cap = StrokeCap.Round)
                                }
                                drawCircle(mainColor, radius = 1.5.dp.toPx(), center = Offset(cx, cy))
                            }
                        }
                    }
                    Text(
                        text = "${settings.crosshairStyle.label} • ${sliderSizeDp.roundToInt()}dp • ${(sliderOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextSecondary,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Reticle Style",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CrosshairStyle.entries.forEach { style ->
                        val selected = settings.crosshairStyle == style
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectCrosshairStyle(style) }
                                .testTag("crosshair_style_${style.id.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) HyperCyan else ObsidianInnerRow,
                            border = BorderStroke(1.dp, if (selected) HyperCyan else ObsidianBorder),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) TextOnAccent else TextSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Reticle Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HyperShieldSettingsState.CROSSHAIR_COLOR_SWATCHES.forEachIndexed { idx, colorInt ->
                        val selected = settings.crosshairColor == colorInt
                        val swatchColor = Color(colorInt)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onSelectCrosshairColor(colorInt) }
                                .testTag("crosshair_color_$idx"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color(0x4DFFFFFF),
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected color",
                                        tint = Color(0xFF041620),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LabeledCyanSlider(
                    label = "Reticle Size",
                    valueLabel = "${sliderSizeDp.roundToInt()} dp",
                    value = sliderSizeDp,
                    onValueChange = { v ->
                        sliderSizeDp = v
                        pushPreview(sizeDp = v)
                    },
                    onValueChangeFinished = { onChangeCrosshairSizeDp(sliderSizeDp.roundToInt()) },
                    valueRange = HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP.toFloat()..
                        HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP.toFloat(),
                    testTag = "crosshair_size_slider",
                )

                LabeledCyanSlider(
                    label = "Reticle Opacity",
                    valueLabel = "${(sliderOpacity * 100).roundToInt()}%",
                    value = sliderOpacity,
                    onValueChange = { v ->
                        sliderOpacity = v
                        pushPreview(opacity = v)
                    },
                    onValueChangeFinished = { onChangeCrosshairOpacity(sliderOpacity) },
                    valueRange = HyperShieldSettingsState.MIN_CROSSHAIR_OPACITY..
                        HyperShieldSettingsState.MAX_CROSSHAIR_OPACITY,
                    testTag = "crosshair_opacity_slider",
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Screen Center Offset Nudge Controls
                ObsidianInnerSurface {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Position Offset",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "X:${settings.crosshairOffsetX}px  Y:${settings.crosshairOffsetY}px",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = HyperCyan,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassCircleIconButton(
                            onClick = { onNudgeCrosshairOffset(-2, 0) },
                            icon = Icons.Rounded.KeyboardArrowLeft,
                            contentDescription = "Nudge Left",
                            modifier = Modifier.testTag("crosshair_nudge_left"),
                        )
                        GlassCircleIconButton(
                            onClick = { onNudgeCrosshairOffset(0, -2) },
                            icon = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Nudge Up",
                            modifier = Modifier.testTag("crosshair_nudge_up"),
                        )
                        GlassCircleIconButton(
                            onClick = onResetCrosshairOffset,
                            icon = Icons.Rounded.CenterFocusStrong,
                            contentDescription = "Center Reset",
                            iconTint = HyperCyan,
                            modifier = Modifier.testTag("crosshair_nudge_reset"),
                        )
                        GlassCircleIconButton(
                            onClick = { onNudgeCrosshairOffset(0, 2) },
                            icon = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Nudge Down",
                            modifier = Modifier.testTag("crosshair_nudge_down"),
                        )
                        GlassCircleIconButton(
                            onClick = { onNudgeCrosshairOffset(2, 0) },
                            icon = Icons.Rounded.KeyboardArrowRight,
                            contentDescription = "Nudge Right",
                            modifier = Modifier.testTag("crosshair_nudge_right"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThermalPingAlertsDetailScreen(
    settings: HyperShieldSettingsState,
    permissions: PermissionSnapshot,
    onSelectTelemetryRefreshMs: (Long) -> Unit,
    onToggleLivePing: (Boolean) -> Unit,
    onToggleThermalAlert: (Boolean) -> Unit,
    onSelectThermalThresholdC: (Int) -> Unit,
    onRefreshPermissions: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassDetailTopBar(
                title = "Thermal, Ping & Alerts",
                subtitle = "Polling speed, live ping & gaming DND",
                onBack = onBack,
            )
        }

        item {
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "Telemetry Refresh Rate",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HyperShieldSettingsState.TELEMETRY_REFRESH_OPTIONS_MS.forEach { intervalMs ->
                        val selected = settings.telemetryRefreshIntervalMs == intervalMs
                        val label = when (intervalMs) {
                            500L -> "0.5s"
                            1_000L -> "1s"
                            else -> "2s"
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectTelemetryRefreshMs(intervalMs) }
                                .testTag("fps_refresh_rate_$intervalMs"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) HyperCyan else ObsidianInnerRow,
                            border = BorderStroke(1.dp, if (selected) HyperCyan else ObsidianBorder),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (selected) TextOnAccent else TextSecondary,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                CompactPillToggleTile(
                    label = "Live Ping (ms) in HUD",
                    enabled = settings.showLivePing,
                    onClick = { onToggleLivePing(!settings.showLivePing) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fps_live_ping_switch"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                ObsidianInnerSurface(
                    borderColor = if (settings.thermalAlertEnabled) HyperRed.copy(alpha = 0.45f) else ObsidianBorder,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Thermal Alert (>${settings.thermalAlertThresholdC}°C Red + Vibe)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.thermalAlertEnabled,
                            onCheckedChange = onToggleThermalAlert,
                            modifier = Modifier.testTag("fps_thermal_alert_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = HyperRed,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianCardColor,
                                uncheckedBorderColor = ObsidianBorder,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HyperShieldSettingsState.THERMAL_THRESHOLD_OPTIONS_C.forEach { thresholdC ->
                            val selected = settings.thermalAlertThresholdC == thresholdC
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectThermalThresholdC(thresholdC) }
                                    .testTag("fps_thermal_threshold_$thresholdC"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) HyperRed else ObsidianCardColor,
                                border = BorderStroke(1.dp, if (selected) HyperRed else ObsidianBorder),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "$thresholdC°C",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = if (selected) Color.White else TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                ObsidianInnerSurface {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Do Not Disturb while gaming",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (!permissions.hasDndAccess) {
                                Text(
                                    text = "Tap switch to grant DND Policy access",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = permissions.isDndActive,
                            onCheckedChange = { enable ->
                                SystemSettingsNavigator.toggleDndMode(context, enable)
                                onRefreshPermissions()
                            },
                            modifier = Modifier.testTag("fps_dnd_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = HyperEmerald,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianCardColor,
                                uncheckedBorderColor = ObsidianBorder,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EngineAndProfilerDetailScreen(
    settings: HyperShieldSettingsState,
    permissions: PermissionSnapshot,
    deviceInfo: DeviceHardwareInfo,
    selectedGames: List<InstalledAppEntry>,
    armedGamesCount: Int,
    onShowAddGamePicker: () -> Unit,
    onToggleShizukuProMode: (Boolean) -> Unit,
    onClearGameSessions: () -> Unit,
    onRemoveGame: (String) -> Unit,
    onToggleAutoFpsGame: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassDetailTopBar(
                title = "Engine & Session Profiler",
                subtitle = "Selected games, Shizuku GPU FPS & history",
                onBack = onBack,
            )
        }

        item {
            FpsEngineModeCard(
                shizukuProMode = settings.shizukuProMode,
                onToggleShizukuProMode = onToggleShizukuProMode,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Selected Games ($armedGamesCount/${selectedGames.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onShowAddGamePicker)
                        .testTag("add_game_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = HyperCyan.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add Game",
                            tint = HyperCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Add Game",
                            style = MaterialTheme.typography.labelLarge,
                            color = HyperCyan,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        if (selectedGames.isEmpty()) {
            item {
                LiquidGlassCard(contentPadding = 18.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = "No games selected",
                            tint = HyperCyan,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = "No Games Added Yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Tap '+ Add Game' to pick installed games for automatic FPS HUD & Sidebar launch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        } else {
            items(selectedGames, key = { it.packageName }) { game ->
                val autoEnabled = settings.autoFpsGamePackages.contains(game.packageName)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianCardColor,
                    border = BorderStroke(1.dp, if (autoEnabled) HyperEmerald.copy(alpha = 0.38f) else ObsidianBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = autoEnabled,
                            onCheckedChange = { checked -> onToggleAutoFpsGame(game.packageName, checked) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = HyperEmerald,
                                uncheckedColor = TextSecondary,
                                checkmarkColor = Color(0xFF002116),
                            ),
                        )
                        AppIconThumbnail(
                            drawable = game.icon,
                            contentDescription = game.appName,
                            size = 38.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = game.appName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (autoEnabled) {
                                    "Auto-FPS Armed • ${deviceInfo.refreshRateHz}Hz"
                                } else {
                                    "FPS Off for this game"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (autoEnabled) HyperEmerald else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        HyperGradientButton(
                            onClick = { SystemSettingsNavigator.launchApp(context, game.packageName) },
                            height = 48.dp,
                            cornerRadius = 12.dp,
                        ) {
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextOnAccent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(
                            onClick = { onRemoveGame(game.packageName) },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove ${game.appName}",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        item {
            GameSessionProfilerCard(
                sessions = settings.gameSessions,
                onClearSessions = onClearGameSessions,
            )
        }

        item {
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "Permissions",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Zero-root standard Android permissions for floating HUD & game detection",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PermissionHelperRow(
                        icon = Icons.Rounded.Layers,
                        title = "Display over other apps",
                        subtitle = "Renders the floating FPS HUD & Edge Sidebar",
                        isGranted = permissions.hasOverlay,
                        buttonTestTag = "fps_grant_overlay_button",
                        onGrantClick = { SystemSettingsNavigator.openOverlayPermissionSettings(context) },
                    )
                    PermissionHelperRow(
                        icon = Icons.Rounded.QueryStats,
                        title = "Usage Access",
                        subtitle = "Detects selected games in foreground",
                        isGranted = permissions.hasUsageAccess,
                        buttonTestTag = "fps_grant_usage_button",
                        onGrantClick = { SystemSettingsNavigator.openUsageAccessSettings(context) },
                    )
                }
            }
        }

        item(key = "fps_background_keep_alive_card") {
            BackgroundKeepAliveCard(isBatteryUnrestricted = permissions.isBatteryUnrestricted)
        }
    }
}

@Composable
private fun LabeledCyanSlider(
    label: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = HyperCyan,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            modifier = Modifier.testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = HyperCyan,
                activeTrackColor = HyperCyan,
                inactiveTrackColor = ObsidianBorder,
            ),
        )
    }
}

@Composable
private fun CompactPillToggleTile(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianInnerRow,
        border = BorderStroke(1.dp, if (enabled) HyperCyan.copy(alpha = 0.45f) else ObsidianBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (enabled) HyperCyan else ObsidianCardColor,
                border = BorderStroke(1.dp, if (enabled) HyperCyan else ObsidianBorder),
            ) {
                Text(
                    text = if (enabled) "ON" else "OFF",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (enabled) TextOnAccent else TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun PermissionHelperRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    buttonTestTag: String,
    onGrantClick: () -> Unit,
) {
    ObsidianInnerSurface(
        borderColor = if (isGranted) HyperEmerald.copy(alpha = 0.35f) else HyperAmber.copy(alpha = 0.4f),
        contentPaddingHorizontal = 12.dp,
        contentPaddingVertical = 10.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isGranted) HyperEmerald else HyperAmber,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            if (isGranted) {
                StatusPill(text = "GRANTED", accentColor = HyperEmerald)
            } else {
                OutlinedButton(
                    onClick = onGrantClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(buttonTestTag),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HyperAmber),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text("Grant", color = HyperAmber, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun AddGamePickerDialog(
    allApps: List<InstalledAppEntry>,
    alreadyAdded: Set<String>,
    onAddGame: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val candidates = remember(allApps, alreadyAdded, query) {
        allApps.filter { app ->
            !alreadyAdded.contains(app.packageName) &&
                (query.isBlank() ||
                    app.appName.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCardElevated,
        title = {
            Text(
                text = "Add Game or App",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search installed apps...", color = TextSecondary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = TextSecondary,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HyperCyan,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
                if (candidates.isEmpty()) {
                    Text(
                        text = "No additional launcher apps found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(candidates, key = { it.packageName }) { app ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onAddGame(app.packageName)
                                        onDismiss()
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, ObsidianBorder),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AppIconThumbnail(
                                        drawable = app.icon,
                                        contentDescription = app.appName,
                                        size = 36.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add",
                                        tint = HyperCyan,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = HyperCyan, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
