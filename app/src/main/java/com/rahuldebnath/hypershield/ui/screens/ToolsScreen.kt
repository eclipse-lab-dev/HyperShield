package com.rahuldebnath.hypershield.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.hardware.AuditedAppEntry
import com.rahuldebnath.hypershield.hardware.CallBlockerHelper
import com.rahuldebnath.hypershield.hardware.InstalledAppEntry
import com.rahuldebnath.hypershield.hardware.RiskLevel
import com.rahuldebnath.hypershield.ui.components.GlassDetailTopBar
import com.rahuldebnath.hypershield.ui.components.GlassOptionCard
import com.rahuldebnath.hypershield.ui.components.LiquidGlassCard
import com.rahuldebnath.hypershield.ui.components.ObsidianInnerSurface
import com.rahuldebnath.hypershield.ui.components.SectionHeader
import com.rahuldebnath.hypershield.ui.screens.tools.AppManagerTab
import com.rahuldebnath.hypershield.ui.screens.tools.CallBlockerDetailScreen
import com.rahuldebnath.hypershield.ui.screens.tools.PermissionAuditTab
import com.rahuldebnath.hypershield.ui.theme.HyperAmber
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.HyperIndigo
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.JetBrainsMonoFontFamily
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary

enum class ToolsSubTab(val label: String) {
    PERMS("Perms"),
    APPS("Apps"),
}

private enum class ToolsDetailScreen {
    PERMISSION_AUDIT,
    APP_MANAGER,
    CALL_BLOCKER,
}

@Composable
fun ToolsScreen(
    selectedTab: ToolsSubTab,
    onSelectTab: (ToolsSubTab) -> Unit,
    deepLinkNonce: Int = 0,
    hubResetNonce: Int = 0,
    allInstalledApps: List<InstalledAppEntry>,
    isLoadingApps: Boolean,
    showSystemApps: Boolean,
    auditedApps: List<AuditedAppEntry>,
    isAuditingPermissions: Boolean,
    onRefreshAudit: () -> Unit,
    onToggleShowSystemApps: (Boolean) -> Unit,
    onRefreshApps: () -> Unit,
    settings: HyperShieldSettingsState = HyperShieldSettingsState(),
    onSelectCallBlockTarget: (CallBlockTarget) -> Unit = {},
    onToggleAutoBlockCallsInGames: (Boolean) -> Unit = {},
    onToggleFallbackUnknownSim: (Boolean) -> Unit = {},
    onResetBlockedCallCount: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var activeDetail by rememberSaveable { mutableStateOf<ToolsDetailScreen?>(null) }
    var lastDeepLinkNonce by rememberSaveable { mutableIntStateOf(0) }
    var lastHubResetNonce by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(deepLinkNonce, selectedTab) {
        if (deepLinkNonce > lastDeepLinkNonce) {
            lastDeepLinkNonce = deepLinkNonce
            activeDetail = when (selectedTab) {
                ToolsSubTab.PERMS -> ToolsDetailScreen.PERMISSION_AUDIT
                ToolsSubTab.APPS -> ToolsDetailScreen.APP_MANAGER
            }
        }
    }

    LaunchedEffect(hubResetNonce) {
        if (hubResetNonce > lastHubResetNonce) {
            lastHubResetNonce = hubResetNonce
            activeDetail = null
        }
    }

    when (activeDetail) {
        ToolsDetailScreen.PERMISSION_AUDIT -> {
            BackHandler { activeDetail = null }
            Column(modifier = modifier.fillMaxSize()) {
                GlassDetailTopBar(
                    title = "Permission Audit",
                    subtitle = "${auditedApps.size} user apps audited",
                    onBack = { activeDetail = null },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                PermissionAuditTab(
                    auditedApps = auditedApps,
                    isAuditing = isAuditingPermissions,
                    onRefreshAudit = onRefreshAudit,
                    modifier = Modifier.weight(1f),
                )
            }
            return
        }
        ToolsDetailScreen.APP_MANAGER -> {
            BackHandler { activeDetail = null }
            Column(modifier = modifier.fillMaxSize()) {
                GlassDetailTopBar(
                    title = "App Manager",
                    subtitle = "${allInstalledApps.size} packages indexed",
                    onBack = { activeDetail = null },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                AppManagerTab(
                    apps = allInstalledApps,
                    isLoading = isLoadingApps,
                    showSystemApps = showSystemApps,
                    onToggleShowSystemApps = onToggleShowSystemApps,
                    onRefreshApps = onRefreshApps,
                    modifier = Modifier.weight(1f),
                )
            }
            return
        }
        ToolsDetailScreen.CALL_BLOCKER -> {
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

    val highRiskCount = remember(auditedApps) { auditedApps.count { it.riskLevel == RiskLevel.HIGH } }
    val mediumRiskCount = remember(auditedApps) { auditedApps.count { it.riskLevel == RiskLevel.MEDIUM } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            LiquidGlassCard(
                accentGlowColor = if (highRiskCount > 0) HyperAmber else HyperCyan,
                contentPadding = 18.dp,
            ) {
                Text(
                    text = "Security & Package Hub",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Inspect sensitive Android permissions and installed applications on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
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
                            text = "High Risk Apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = "$highRiskCount",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (highRiskCount > 0) HyperAmber else HyperEmerald,
                        )
                    }
                    ObsidianInnerSurface(
                        modifier = Modifier.weight(1f),
                        contentPaddingHorizontal = 12.dp,
                        contentPaddingVertical = 10.dp,
                    ) {
                        Text(
                            text = "Indexed Apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = "${allInstalledApps.size}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = HyperCyan,
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "System Utilities",
                subtitle = "Open an inspector tool",
            )
        }

        item {
            GlassOptionCard(
                title = "Permission Audit",
                subtitle = "$highRiskCount high risk • $mediumRiskCount medium risk across ${auditedApps.size} apps",
                icon = Icons.Rounded.PrivacyTip,
                iconAccent = HyperAmber,
                statusBadgeText = "$highRiskCount high risk",
                statusBadgeColor = if (highRiskCount > 0) HyperAmber else HyperEmerald,
                onClick = {
                    onSelectTab(ToolsSubTab.PERMS)
                    activeDetail = ToolsDetailScreen.PERMISSION_AUDIT
                },
                modifier = Modifier.testTag("tools_tab_perms"),
            )
        }

        item {
            GlassOptionCard(
                title = "App Manager",
                subtitle = "Launch, inspect system packages, or uninstall apps",
                icon = Icons.Rounded.Apps,
                iconAccent = HyperIndigo,
                statusBadgeText = "${allInstalledApps.size} apps",
                statusBadgeColor = HyperCyan,
                onClick = {
                    onSelectTab(ToolsSubTab.APPS)
                    activeDetail = ToolsDetailScreen.APP_MANAGER
                },
                modifier = Modifier.testTag("tools_tab_apps"),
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
                    onClick = { activeDetail = ToolsDetailScreen.CALL_BLOCKER },
                    modifier = Modifier.testTag("tools_option_call_blocker"),
                )
            }
        }
    }
}
