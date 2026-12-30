package com.rahuldebnath.hypershield.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.rahuldebnath.hypershield.hardware.DeviceHardwareInfo
import com.rahuldebnath.hypershield.hardware.FindingSeverity
import com.rahuldebnath.hypershield.hardware.HardwareTelemetry
import com.rahuldebnath.hypershield.hardware.SecurityDiagnosticReport
import com.rahuldebnath.hypershield.remote.EclipseRemoteManager
import com.rahuldebnath.hypershield.remote.RemoteBannerCard
import com.rahuldebnath.hypershield.ui.components.HyperGradientButton
import com.rahuldebnath.hypershield.ui.components.LiquidGlassCard
import com.rahuldebnath.hypershield.ui.components.ObsidianInnerSurface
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
import com.rahuldebnath.hypershield.ui.theme.TextOnAccent
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class QuickToolDestination {
    CLEANER,
    BATTERY,
    PERMISSION_AUDIT,
    APP_MANAGER,
    FLOATING_FPS,
    CHECK_UPDATES,
}

@Composable
fun HomeScreen(
    deviceInfo: DeviceHardwareInfo,
    report: SecurityDiagnosticReport,
    isScanning: Boolean,
    scanStatusText: String,
    cleanableTotalBytes: Long = 0L,
    highRiskAppCount: Int = 0,
    installedAppCount: Int = 0,
    armedGamesCount: Int = 0,
    isFpsRunning: Boolean = false,
    latestVersionLabel: String = "",
    onOptimizeClick: () -> Unit,
    onQuickToolClick: (QuickToolDestination) -> Unit,
    onPinFpsTurboShortcut: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scoreColor = when {
        report.score >= 80 -> HyperCyan
        report.score >= 55 -> HyperAmber
        else -> HyperRed
    }
    val scoreStatusLabel = when {
        report.score >= 80 -> "OPTIMAL • SECURE"
        report.score >= 55 -> "ATTENTION NEEDED"
        else -> "ACTION NEEDED"
    }
    val animatedScore by animateFloatAsState(
        targetValue = if (isScanning) 0f else report.score.toFloat(),
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "security_score_ring",
    )

    val cleanerSubtitle = if (cleanableTotalBytes > 0L) {
        "${HardwareTelemetry.formatBytes(cleanableTotalBytes)} found"
    } else {
        "${HardwareTelemetry.formatBytes(report.storage.usedBytes)} used"
    }
    val summaryLine = if (isScanning) {
        scanStatusText
    } else {
        val riskLabel = if (highRiskAppCount == 1) "1 high-risk app" else "$highRiskAppCount high-risk apps"
        "${HardwareTelemetry.formatBytes(cleanableTotalBytes)} Cleanable • $riskLabel"
    }

    val context = LocalContext.current
    val remoteConfig by EclipseRemoteManager.config.collectAsStateWithLifecycle()
    val dismissedBannerKey by EclipseRemoteManager.dismissedBannerKey.collectAsStateWithLifecycle()
    val activeBanner = remoteConfig.banner?.takeIf {
        it.isRenderable && (!it.dismissible || it.dismissalKey != dismissedBannerKey)
    }

    val displayVersion = latestVersionLabel.ifBlank { BuildConfig.VERSION_NAME }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (activeBanner != null) {
            item(key = "remote_banner_${activeBanner.dismissalKey}") {
                RemoteBannerCard(
                    banner = activeBanner,
                    onDismiss = {
                        EclipseRemoteManager.dismissBanner(context, activeBanner.dismissalKey)
                    },
                )
            }
        }

        // 1. Hero System Health Ring with Glowing sRGB + Love Glow Aura
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(226.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SystemHealthGaugeRing(
                        score = animatedScore,
                        accentColor = if (isScanning) HyperCyan else scoreColor,
                        isScanning = isScanning,
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(36.dp),
                                color = HyperCyan,
                                strokeWidth = 3.dp,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Scanning",
                                style = MaterialTheme.typography.titleMedium,
                                color = HyperCyan,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Text(
                                text = "${animatedScore.roundToInt()}%",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 46.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = TextPrimary,
                            )
                            Text(
                                text = "System Health",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusPill(
                                text = scoreStatusLabel,
                                accentColor = scoreColor,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                HyperGradientButton(
                    onClick = onOptimizeClick,
                    enabled = !isScanning,
                    height = 48.dp,
                    cornerRadius = 24.dp,
                    modifier = Modifier
                        .width(196.dp)
                        .testTag("optimize_now_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Boost & Clean",
                        tint = TextOnAccent,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isScanning) "Scanning..." else "Boost & Clean",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextOnAccent,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = summaryLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 2. Asymmetric Bento Row 1: Wide FPS Turbo + Stacked Battery / Storage
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Left Hero Bento Tile: FPS Turbo
                LiquidGlassCard(
                    modifier = Modifier
                        .weight(1.06f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(26.dp))
                        .clickable { onQuickToolClick(QuickToolDestination.FLOATING_FPS) }
                        .testTag("quick_tool_floating_fps"),
                    cornerRadius = 26.dp,
                    accentGlowColor = if (isFpsRunning) HyperEmerald else HyperCyan,
                    contentPadding = 14.dp,
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                HyperCyan.copy(alpha = 0.28f),
                                                HyperIndigo.copy(alpha = 0.24f),
                                            ),
                                        ),
                                    )
                                    .border(1.dp, HyperCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = "FPS Turbo",
                                    tint = HyperCyan,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 44.dp, minHeight = 36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onPinFpsTurboShortcut)
                                    .testTag("home_pin_fps_turbo_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = HyperCyan.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.45f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddToHomeScreen,
                                            contentDescription = "Pin FPS Turbo",
                                            tint = HyperCyan,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = "Pin",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HyperCyan,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "FPS Turbo",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (armedGamesCount > 0) {
                                    "$armedGamesCount Armed • ${deviceInfo.refreshRateHz}Hz"
                                } else {
                                    "${deviceInfo.refreshRateHz}Hz Game HUD"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        MiniGlowWaveform(
                            hzLabel = "${deviceInfo.refreshRateHz}Hz",
                            isActive = isFpsRunning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        StatusPill(
                            text = if (isFpsRunning) "HUD Active" else "Game Space Ready",
                            accentColor = if (isFpsRunning) HyperEmerald else HyperCyan,
                        )
                    }
                }

                // Right Column: Stacked Battery Center + Storage Cleaner
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Battery Center Bento Tile
                    val batAccent = when {
                        report.battery.isCharging -> HyperEmerald
                        report.battery.levelPercent <= 20 -> HyperRed
                        else -> HyperEmerald
                    }
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onQuickToolClick(QuickToolDestination.BATTERY) }
                            .testTag("quick_tool_battery"),
                        cornerRadius = 24.dp,
                        accentGlowColor = batAccent,
                        contentPadding = 13.dp,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(batAccent.copy(alpha = 0.20f))
                                    .border(1.dp, batAccent.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BatteryChargingFull,
                                    contentDescription = "Battery Center",
                                    tint = batAccent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = "Battery Center",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "${report.battery.levelPercent}%",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "${"%.1f".format(Locale.US, report.battery.temperatureC)}°C • ${report.battery.healthLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = batAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        MiniGlowProgressBar(
                            fraction = report.battery.levelPercent / 100f,
                            startColor = batAccent,
                            endColor = HyperCyan,
                        )
                    }

                    // Storage Cleaner Bento Tile
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onQuickToolClick(QuickToolDestination.CLEANER) }
                            .testTag("quick_tool_cleaner"),
                        cornerRadius = 24.dp,
                        accentGlowColor = HyperBlue,
                        contentPadding = 13.dp,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(HyperBlue.copy(alpha = 0.20f))
                                    .border(1.dp, HyperBlue.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CleaningServices,
                                    contentDescription = "Storage Cleaner",
                                    tint = HyperBlue,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = "Storage Cleaner",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "${HardwareTelemetry.formatBytes(report.storage.freeBytes)} Free",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = cleanerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        MiniGlowProgressBar(
                            fraction = report.storage.usedFraction,
                            startColor = HyperCyan,
                            endColor = HyperIndigo,
                        )
                    }
                }
            }
        }

        // 3. Bento Row 2: 3 Compact Glass Tiles (Permission Audit, App Manager, Check Updates)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompactBentoTile(
                    title = "Permissions",
                    value = "$highRiskAppCount Risk",
                    sublabel = "Audit apps",
                    icon = Icons.Rounded.PrivacyTip,
                    accent = if (highRiskAppCount > 0) HyperAmber else HyperEmerald,
                    showAlertDot = highRiskAppCount > 0,
                    onClick = { onQuickToolClick(QuickToolDestination.PERMISSION_AUDIT) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_tool_permission_audit"),
                )
                CompactBentoTile(
                    title = "Apps",
                    value = if (installedAppCount > 0) "$installedAppCount Apps" else "Inspect",
                    sublabel = "App Manager",
                    icon = Icons.Rounded.Apps,
                    accent = HyperIndigo,
                    showAlertDot = false,
                    onClick = { onQuickToolClick(QuickToolDestination.APP_MANAGER) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_tool_app_manager"),
                )
                CompactBentoTile(
                    title = "Updates",
                    value = "v$displayVersion",
                    sublabel = "GitHub",
                    icon = Icons.Rounded.SystemUpdate,
                    accent = HyperLoveGlow,
                    showAlertDot = latestVersionLabel.isNotBlank() && latestVersionLabel != BuildConfig.VERSION_NAME,
                    onClick = { onQuickToolClick(QuickToolDestination.CHECK_UPDATES) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_tool_check_updates"),
                )
            }
        }

        // 4. Real Hardware Diagnostic Breakdown
        item {
            SectionHeader(
                title = "Live Diagnostic Breakdown",
                subtitle = "Real-time StatFs, BatteryManager, and ActivityManager readings",
            )
        }

        item {
            LiquidGlassCard(contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    report.findings.forEach { finding ->
                        val (icon, tint) = when (finding.severity) {
                            FindingSeverity.GOOD -> Icons.Rounded.CheckCircle to HyperEmerald
                            FindingSeverity.WARNING -> Icons.Rounded.WarningAmber to HyperAmber
                            FindingSeverity.CRITICAL -> Icons.Rounded.ErrorOutline to HyperRed
                        }
                        ObsidianInnerSurface(
                            contentPaddingHorizontal = 12.dp,
                            contentPaddingVertical = 10.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(tint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = finding.title,
                                        tint = tint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = finding.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = finding.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemHealthGaugeRing(
    score: Float,
    accentColor: Color,
    isScanning: Boolean,
) {
    Canvas(modifier = Modifier.size(216.dp)) {
        val outerGlowRadius = size.minDimension * 0.56f
        // Soft multi-hue RGB + Love Glow ambient aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    HyperCyan.copy(alpha = 0.24f),
                    HyperIndigo.copy(alpha = 0.14f),
                    HyperLoveGlow.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = center,
                radius = outerGlowRadius,
            ),
            radius = outerGlowRadius,
            center = center,
        )

        val strokeWidth = 11.dp.toPx()
        val diameter = size.minDimension - strokeWidth - 18.dp.toPx()
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)

        // Subtle outer halo rim
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    HyperCyan.copy(alpha = 0.45f),
                    HyperBlue.copy(alpha = 0.35f),
                    HyperIndigo.copy(alpha = 0.45f),
                    HyperLoveGlow.copy(alpha = 0.38f),
                    HyperCyan.copy(alpha = 0.45f),
                ),
                center = center,
            ),
            radius = diameter / 2f + 10.dp.toPx(),
            center = center,
            style = Stroke(width = 1.6.dp.toPx()),
        )

        // Precision tick marks inside the ring
        val tickCount = 36
        val tickOuterR = diameter / 2f - 11.dp.toPx()
        val tickInnerR = tickOuterR - 5.dp.toPx()
        for (i in 0 until tickCount) {
            val angleRad = (i * (360.0 / tickCount) - 90.0) * (PI / 180.0)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val activeTick = (i.toFloat() / tickCount) <= (score / 100f)
            drawLine(
                color = if (activeTick) HyperCyan.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f),
                start = Offset(center.x + tickInnerR * cosA, center.y + tickInnerR * sinA),
                end = Offset(center.x + tickOuterR * cosA, center.y + tickOuterR * sinA),
                strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Base track
        drawArc(
            color = ObsidianBorder.copy(alpha = 0.5f),
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )

        // Active sRGB + Love Glow Sweep Arc
        val sweep = if (isScanning) 240f else (score.coerceIn(0f, 100f) / 100f) * 360f
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(
                    HyperCyan,
                    HyperBlue,
                    HyperIndigo,
                    HyperLoveGlow,
                    accentColor,
                    HyperCyan,
                ),
                center = center,
            ),
            startAngle = -90f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun MiniGlowWaveform(
    hzLabel: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val lineColor = if (isActive) HyperEmerald else HyperCyan
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x66091326))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val points = listOf(0.68f, 0.45f, 0.62f, 0.34f, 0.52f, 0.22f, 0.44f, 0.28f)
            val stepX = size.width / (points.size - 1)
            val strokePath = Path()
            val fillPath = Path()
            points.forEachIndexed { i, yFrac ->
                val x = i * stepX
                val y = size.height * yFrac
                if (i == 0) {
                    strokePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    val prevX = (i - 1) * stepX
                    val prevY = size.height * points[i - 1]
                    val cx = (prevX + x) / 2f
                    strokePath.cubicTo(cx, prevY, cx, y, x, y)
                    fillPath.cubicTo(cx, prevY, cx, y, x, y)
                }
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.32f), Color.Transparent),
                ),
            )
            drawPath(
                path = strokePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(lineColor, HyperBlue, HyperLoveGlow),
                ),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Text(
            text = hzLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = lineColor,
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}

@Composable
private fun MiniGlowProgressBar(
    fraction: Float,
    startColor: Color,
    endColor: Color,
) {
    val clamped = fraction.coerceIn(0.04f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.12f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(colors = listOf(startColor, endColor))),
        )
    }
}

@Composable
private fun CompactBentoTile(
    title: String,
    value: String,
    sublabel: String,
    icon: ImageVector,
    accent: Color,
    showAlertDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        cornerRadius = 22.dp,
        accentGlowColor = accent,
        contentPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (showAlertDot) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HyperRed),
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
