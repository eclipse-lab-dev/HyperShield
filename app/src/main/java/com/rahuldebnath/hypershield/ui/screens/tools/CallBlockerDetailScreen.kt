package com.rahuldebnath.hypershield.ui.screens.tools

import android.Manifest
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rahuldebnath.hypershield.data.CallBlockTarget
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.hardware.CallBlockerHelper
import com.rahuldebnath.hypershield.ui.components.GlassDetailTopBar
import com.rahuldebnath.hypershield.ui.components.HyperGradientButton
import com.rahuldebnath.hypershield.ui.components.LiquidGlassCard
import com.rahuldebnath.hypershield.ui.components.ObsidianInnerSurface
import com.rahuldebnath.hypershield.ui.components.StatusPill
import com.rahuldebnath.hypershield.ui.theme.HyperAmber
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.JetBrainsMonoFontFamily
import com.rahuldebnath.hypershield.ui.theme.ObsidianBorder
import com.rahuldebnath.hypershield.ui.theme.ObsidianInnerRow
import com.rahuldebnath.hypershield.ui.theme.TextOnAccent
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary

@Composable
fun CallBlockerDetailScreen(
    settings: HyperShieldSettingsState,
    onSelectCallBlockTarget: (CallBlockTarget) -> Unit,
    onToggleAutoBlockInGames: (Boolean) -> Unit,
    onToggleFallbackUnknownSim: (Boolean) -> Unit,
    onResetBlockedCallCount: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isSupported = remember { CallBlockerHelper.isSupported() }

    var isRoleHeld by remember(context) { mutableStateOf(CallBlockerHelper.isCallScreeningRoleHeld(context)) }
    var hasContactsPermission by remember(context) { mutableStateOf(CallBlockerHelper.hasReadContactsPermission(context)) }
    var hasPhonePermission by remember(context) { mutableStateOf(CallBlockerHelper.hasReadPhoneStatePermission(context)) }
    var hasAnswerPermission by remember(context) { mutableStateOf(CallBlockerHelper.hasAnswerPhoneCallsPermission(context)) }
    var simLabels by remember(context, hasPhonePermission) {
        mutableStateOf(CallBlockerHelper.getActiveSimLabels(context))
    }
    var pendingSimTarget by remember { mutableStateOf<CallBlockTarget?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun refreshState() {
        isRoleHeld = CallBlockerHelper.isCallScreeningRoleHeld(context)
        hasContactsPermission = CallBlockerHelper.hasReadContactsPermission(context)
        val phoneGranted = CallBlockerHelper.hasReadPhoneStatePermission(context)
        hasPhonePermission = phoneGranted
        hasAnswerPermission = CallBlockerHelper.hasAnswerPhoneCallsPermission(context)
        simLabels = if (phoneGranted) CallBlockerHelper.getActiveSimLabels(context) else emptyList()
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshState()
        statusMessage = if (CallBlockerHelper.isCallScreeningRoleHeld(context)) {
            "Call Screening role enabled. HyperShield can now block calls cleanly."
        } else {
            "Role not granted. Enable HyperShield as your Caller ID & Spam app to block calls."
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        refreshState()
        statusMessage = if (granted) {
            "Contacts access granted. Incoming calls from saved contacts can now be blocked."
        } else {
            "Contacts access denied. Android may skip call screening for saved contacts."
        }
    }

    val phonePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val phoneGranted = results[Manifest.permission.READ_PHONE_STATE] == true ||
            CallBlockerHelper.hasReadPhoneStatePermission(context)
        val answerGranted = results[Manifest.permission.ANSWER_PHONE_CALLS] == true ||
            CallBlockerHelper.hasAnswerPhoneCallsPermission(context)
        refreshState()
        val pending = pendingSimTarget
        pendingSimTarget = null
        statusMessage = when {
            phoneGranted && answerGranted && pending != null -> {
                onSelectCallBlockTarget(pending)
                "Phone & Call Reject granted. ${pending.label} blocking armed."
            }
            phoneGranted && pending != null -> {
                onSelectCallBlockTarget(pending)
                "Phone state granted for ${pending.label}. Grant Call Reject for backup rejection."
            }
            phoneGranted && answerGranted -> {
                "Phone & Call Reject permissions granted."
            }
            phoneGranted -> {
                "Phone state granted. Grant Call Reject to enable instant backup reject."
            }
            else -> {
                "Phone state permission is needed to detect SIM slots. You can still block Both SIMs."
            }
        }
    }

    val allPhonePermsGranted = hasPhonePermission && hasAnswerPermission
    val allRequiredReady = isRoleHeld && hasContactsPermission && allPhonePermsGranted
    val sim1Label = simLabels.firstOrNull { it.slotIndex == 0 }?.displayLabel ?: "SIM 1"
    val sim2Label = simLabels.firstOrNull { it.slotIndex == 1 }?.displayLabel ?: "SIM 2"
    val armedGamesCount = settings.autoFpsGamePackages.size

    Column(modifier = modifier.fillMaxSize()) {
        GlassDetailTopBar(
            title = "Game Call Blocker",
            subtitle = if (isSupported) "Zero-root Dual-SIM Call Screening" else "Android 10+ required",
            onBack = onBack,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!isSupported) {
                item {
                    LiquidGlassCard(accentGlowColor = HyperAmber, contentPadding = 18.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneDisabled,
                                contentDescription = "Unsupported Android version",
                                tint = HyperAmber,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Requires Android 10 (API 29) or newer",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Dual-SIM call screening uses Android's official Call Screening role introduced in Android 10.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
                return@LazyColumn
            }

            if (!statusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = HyperCyan.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = HyperCyan,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            // 1. Permissions Setup Card (Role, Contacts, Phone & Call Reject)
            item {
                LiquidGlassCard(
                    accentGlowColor = if (allRequiredReady) HyperEmerald else HyperAmber,
                    contentPadding = 18.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Blocking Permissions",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        StatusPill(
                            text = if (allRequiredReady) "READY" else "SETUP",
                            accentColor = if (allRequiredReady) HyperEmerald else HyperAmber,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    PermissionChecklistRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "Call Screening Role",
                        subtitle = if (isRoleHeld) {
                            "Active via official Android role (no root)"
                        } else {
                            "Grant once to enable automatic & manual blocking"
                        },
                        isGranted = isRoleHeld,
                        buttonText = "Enable Call Screening Role",
                        testTag = "call_blocker_grant_role_button",
                        useGradientPrimary = true,
                        onGrantClick = {
                            val intent = CallBlockerHelper.createRequestRoleIntent(context)
                            if (intent != null) {
                                try {
                                    roleLauncher.launch(intent)
                                } catch (_: Exception) {
                                    statusMessage = "Unable to open the Call Screening role prompt on this device."
                                }
                            } else {
                                statusMessage = "Call Screening role is unavailable on this device."
                            }
                        },
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = ObsidianBorder.copy(alpha = 0.6f),
                    )

                    PermissionChecklistRow(
                        icon = Icons.Rounded.Contacts,
                        title = "Contacts Access",
                        subtitle = "Required by Android so saved contacts are also blocked",
                        isGranted = hasContactsPermission,
                        buttonText = "Grant Contacts Access",
                        testTag = "call_blocker_grant_contacts_button",
                        useGradientPrimary = false,
                        onGrantClick = {
                            try {
                                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                            } catch (_: Exception) {
                                statusMessage = "Unable to request Contacts permission right now."
                            }
                        },
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = ObsidianBorder.copy(alpha = 0.6f),
                    )

                    PermissionChecklistRow(
                        icon = Icons.Rounded.PhoneInTalk,
                        title = "Phone & Call Reject",
                        subtitle = "Matches SIM 1 / SIM 2 and enables instant backup reject",
                        isGranted = allPhonePermsGranted,
                        buttonText = "Grant Phone & Call Reject",
                        testTag = "call_blocker_grant_phone_button",
                        useGradientPrimary = false,
                        onGrantClick = {
                            try {
                                phonePermissionsLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_PHONE_STATE,
                                        Manifest.permission.ANSWER_PHONE_CALLS,
                                    ),
                                )
                            } catch (_: Exception) {
                                statusMessage = "Unable to request Phone & Call Reject permissions right now."
                            }
                        },
                    )
                }
            }

            // 2. Auto-Block in Selected Games Card
            item {
                LiquidGlassCard(contentPadding = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Block in Selected Games",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (armedGamesCount > 0) {
                                    "Automatically rejects incoming calls while any of your $armedGamesCount armed games is in the foreground."
                                } else {
                                    "Add games in FPS Engine & Session Profiler to enable automatic in-game call blocking."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Switch(
                            checked = settings.autoBlockCallsInGames,
                            onCheckedChange = { enabled ->
                                onToggleAutoBlockInGames(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = TextOnAccent,
                                checkedTrackColor = HyperCyan,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianInnerRow,
                            ),
                            modifier = Modifier.testTag("call_blocker_auto_games_switch"),
                        )
                    }
                }
            }

            // 3. Manual Dual-SIM Selector Card
            item {
                LiquidGlassCard(
                    accentGlowColor = when (settings.callBlockTarget) {
                        CallBlockTarget.OFF -> null
                        CallBlockTarget.SIM_1, CallBlockTarget.SIM_2 -> HyperAmber
                        CallBlockTarget.BOTH -> HyperRed
                    },
                    contentPadding = 18.dp,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SimCard,
                            contentDescription = "Manual SIM Blocker",
                            tint = HyperCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Manual SIM Blocker",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (hasPhonePermission && simLabels.isNotEmpty()) {
                            "Detected: ${simLabels.joinToString("  •  ") { it.displayLabel }}"
                        } else {
                            "Selecting SIM 1 or SIM 2 requests Phone & Call Reject permissions to read your active SIM slots."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    val options = listOf(
                        Triple(CallBlockTarget.OFF, "Off", "Allow all incoming calls"),
                        Triple(CallBlockTarget.SIM_1, sim1Label, "Block incoming on slot 1"),
                        Triple(CallBlockTarget.SIM_2, sim2Label, "Block incoming on slot 2"),
                        Triple(CallBlockTarget.BOTH, "Both SIMs", "Reject all incoming calls"),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowItems.forEach { (target, title, desc) ->
                                    val selected = settings.callBlockTarget == target
                                    val accent = when (target) {
                                        CallBlockTarget.OFF -> HyperEmerald
                                        CallBlockTarget.SIM_1, CallBlockTarget.SIM_2 -> HyperAmber
                                        CallBlockTarget.BOTH -> HyperRed
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) accent.copy(alpha = 0.18f) else ObsidianInnerRow,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) accent else ObsidianBorder,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 60.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                val needsSimPerm = target == CallBlockTarget.SIM_1 || target == CallBlockTarget.SIM_2
                                                if (needsSimPerm && !CallBlockerHelper.hasReadPhoneStatePermission(context)) {
                                                    pendingSimTarget = target
                                                    try {
                                                        phonePermissionsLauncher.launch(
                                                            arrayOf(
                                                                Manifest.permission.READ_PHONE_STATE,
                                                                Manifest.permission.ANSWER_PHONE_CALLS,
                                                            ),
                                                        )
                                                    } catch (_: Exception) {
                                                        pendingSimTarget = null
                                                        statusMessage = "Unable to request Phone & Call Reject permissions right now."
                                                    }
                                                } else {
                                                    onSelectCallBlockTarget(target)
                                                }
                                            }
                                            .testTag("call_blocker_target_${target.id.lowercase()}"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        ) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) accent else TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fallback for Masked SIM Info",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Block if your carrier hides which SIM received the call while SIM 1 or SIM 2 is selected.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                        Switch(
                            checked = settings.fallbackBlockUnknownSim,
                            onCheckedChange = onToggleFallbackUnknownSim,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = TextOnAccent,
                                checkedTrackColor = HyperAmber,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianInnerRow,
                            ),
                            modifier = Modifier.testTag("call_blocker_fallback_switch"),
                        )
                    }
                }
            }

            // 4. Blocked Calls Counter, Last Event & SIM Settings Shortcut Card
            item {
                LiquidGlassCard(contentPadding = 18.dp) {
                    ObsidianInnerSurface(
                        modifier = Modifier.fillMaxWidth(),
                        contentPaddingHorizontal = 14.dp,
                        contentPaddingVertical = 12.dp,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = "Blocked calls counter",
                                        tint = if (settings.blockedCallCount > 0) HyperRed else TextSecondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "Blocked Calls",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                        Text(
                                            text = "${settings.blockedCallCount}",
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = if (settings.blockedCallCount > 0) HyperRed else HyperCyan,
                                        )
                                    }
                                }
                                if (settings.blockedCallCount > 0 || settings.lastCallBlockerEvent.isNotBlank()) {
                                    TextButton(
                                        onClick = onResetBlockedCallCount,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("call_blocker_reset_count_button"),
                                    ) {
                                        Text(
                                            text = "Reset",
                                            color = HyperCyan,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }

                            if (settings.lastCallBlockerEvent.isNotBlank()) {
                                Text(
                                    text = "Last event: ${settings.lastCallBlockerEvent}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                    ),
                                    color = if (settings.lastCallBlockerEvent.startsWith("Blocked")) {
                                        HyperAmber
                                    } else {
                                        TextSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("call_blocker_last_event_text"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { CallBlockerHelper.openSimSettings(context) },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("call_blocker_open_sim_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Open SIM Settings",
                            tint = HyperCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open SIM Settings",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // 5. HyperOS Background Reliability Tip
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianInnerRow,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "HyperOS background note",
                            tint = HyperCyan,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Text(
                            text = "HyperOS tip: Enable Autostart and set Battery Saver to Unrestricted for HyperShield so incoming call blocking stays instant in the background.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionChecklistRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    buttonText: String,
    testTag: String,
    useGradientPrimary: Boolean,
    onGrantClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isGranted) HyperEmerald else HyperAmber,
                    modifier = Modifier.size(22.dp),
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                text = if (isGranted) "ACTIVE" else "NEEDED",
                accentColor = if (isGranted) HyperEmerald else HyperAmber,
            )
        }

        if (!isGranted) {
            Spacer(modifier = Modifier.height(10.dp))
            if (useGradientPrimary) {
                HyperGradientButton(
                    onClick = onGrantClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag),
                ) {
                    Text(
                        text = buttonText,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextOnAccent,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onGrantClick,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HyperAmber.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(testTag),
                ) {
                    Text(
                        text = buttonText,
                        style = MaterialTheme.typography.labelLarge,
                        color = HyperAmber,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
