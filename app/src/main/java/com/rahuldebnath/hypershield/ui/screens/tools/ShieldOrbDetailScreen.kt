package com.rahuldebnath.hypershield.ui.screens.tools

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rahuldebnath.hypershield.data.HyperShieldPreferences
import com.rahuldebnath.hypershield.data.HyperShieldSettingsState
import com.rahuldebnath.hypershield.data.ShieldOrbAccent
import com.rahuldebnath.hypershield.data.ShieldOrbActionType
import com.rahuldebnath.hypershield.data.ShieldOrbMode
import com.rahuldebnath.hypershield.data.ShieldOrbSlot
import com.rahuldebnath.hypershield.hardware.InstalledAppEntry
import com.rahuldebnath.hypershield.hardware.SystemSettingsNavigator
import com.rahuldebnath.hypershield.ui.PermissionSnapshot
import com.rahuldebnath.hypershield.ui.components.AppIconThumbnail
import com.rahuldebnath.hypershield.ui.components.GlassDetailTopBar
import com.rahuldebnath.hypershield.ui.components.LiquidGlassCard
import com.rahuldebnath.hypershield.ui.components.ObsidianInnerSurface
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.JetBrainsMonoFontFamily
import com.rahuldebnath.hypershield.ui.theme.ObsidianBorder
import com.rahuldebnath.hypershield.ui.theme.ObsidianCard as ObsidianCardColor
import com.rahuldebnath.hypershield.ui.theme.ObsidianCardElevated
import com.rahuldebnath.hypershield.ui.theme.ObsidianInnerRow
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ShieldOrbDetailScreen(
    settings: HyperShieldSettingsState,
    permissions: PermissionSnapshot,
    launcherApps: List<InstalledAppEntry>,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayHint: (String) -> Unit,
    onToggleSidebarAlwaysShow: (Boolean) -> Unit,
    onToggleSidebarAutoGamesOnly: (Boolean) -> Unit,
    onSelectShieldOrbMode: (ShieldOrbMode) -> Unit,
    onPreviewShieldOrbAppearance: (sizeDp: Int, idleOpacity: Float, accent: ShieldOrbAccent) -> Unit,
    onChangeShieldOrbSizeDp: (Int) -> Unit,
    onChangeShieldOrbIdleOpacity: (Float) -> Unit,
    onToggleShieldOrbAutoTuck: (Boolean) -> Unit,
    onSelectShieldOrbAccent: (ShieldOrbAccent) -> Unit,
    onChangeShieldOrbSlots: (List<ShieldOrbSlot>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var orbSizeDp by remember(settings.shieldOrbSizeDp) {
        mutableFloatStateOf(settings.shieldOrbSizeDp.toFloat())
    }
    var idleOpacity by remember(settings.shieldOrbIdleOpacity) {
        mutableFloatStateOf(settings.shieldOrbIdleOpacity)
    }
    var lastPreviewElapsedMs by remember { mutableLongStateOf(0L) }
    var editingSlotIndex by remember { mutableIntStateOf(-1) }
    var pickingAppForSlotIndex by remember { mutableIntStateOf(-1) }

    val appLookup = remember(launcherApps) { launcherApps.associateBy { it.packageName } }
    val normalizedSlots = remember(settings.shieldOrbSlots) {
        HyperShieldPreferences.normalizeShieldOrbSlots(settings.shieldOrbSlots)
    }
    val activeAccentColor = remember(settings.shieldOrbAccent) {
        Color(settings.shieldOrbAccent.colorInt)
    }

    fun pushThrottledPreview(
        sizeDp: Float = orbSizeDp,
        opacity: Float = idleOpacity,
        accent: ShieldOrbAccent = settings.shieldOrbAccent,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPreviewElapsedMs >= 120L) {
            lastPreviewElapsedMs = now
            onPreviewShieldOrbAppearance(sizeDp.roundToInt(), opacity, accent)
        }
    }

    fun updateSlot(index: Int, newSlot: ShieldOrbSlot) {
        if (index !in 0 until HyperShieldSettingsState.SHIELD_ORB_SLOT_COUNT) return
        val updated = normalizedSlots.toMutableList()
        updated[index] = newSlot
        onChangeShieldOrbSlots(updated)
    }

    if (editingSlotIndex in 0 until HyperShieldSettingsState.SHIELD_ORB_SLOT_COUNT) {
        val currentSlot = normalizedSlots[editingSlotIndex]
        ShieldOrbActionPickerDialog(
            slotNumber = editingSlotIndex + 1,
            currentSlot = currentSlot,
            accentColor = activeAccentColor,
            onSelectAction = { actionType ->
                if (actionType == ShieldOrbActionType.APP) {
                    pickingAppForSlotIndex = editingSlotIndex
                    editingSlotIndex = -1
                } else {
                    updateSlot(editingSlotIndex, ShieldOrbSlot(type = actionType))
                    editingSlotIndex = -1
                }
            },
            onDismiss = { editingSlotIndex = -1 },
        )
    }

    if (pickingAppForSlotIndex in 0 until HyperShieldSettingsState.SHIELD_ORB_SLOT_COUNT) {
        ShieldOrbAppPickerDialog(
            slotNumber = pickingAppForSlotIndex + 1,
            allApps = launcherApps,
            selectedPackage = normalizedSlots[pickingAppForSlotIndex].appPackage,
            accentColor = activeAccentColor,
            onPickApp = { pkg ->
                updateSlot(
                    pickingAppForSlotIndex,
                    ShieldOrbSlot(type = ShieldOrbActionType.APP, appPackage = pkg),
                )
                pickingAppForSlotIndex = -1
            },
            onDismiss = { pickingAppForSlotIndex = -1 },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassDetailTopBar(
                title = "Shield Orb",
                subtitle = "Floating Quick Arc & Morphing 4-Tab HUD",
                onBack = onBack,
            )
        }

        // Master Enable Shield Orb switches
        item {
            LiquidGlassCard(
                accentGlowColor = if (settings.sidebarAlwaysShow || settings.sidebarAutoGamesOnly) activeAccentColor else null,
                contentPadding = 16.dp,
            ) {
                Text(
                    text = "Enable Shield Orb",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "One draggable glass orb that morphs smoothly into either your Quick Arc or full 4-tab HUD panel",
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
                                text = "Keep Shield Orb floating everywhere during normal phone use",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.sidebarAlwaysShow,
                            onCheckedChange = { checked ->
                                if (checked && !permissions.hasOverlay) {
                                    onRequestOverlayHint("Grant 'Display over other apps' first, then return to enable Shield Orb.")
                                    SystemSettingsNavigator.openOverlayPermissionSettings(context)
                                } else {
                                    if (checked) onRequestNotificationPermission()
                                    onToggleSidebarAlwaysShow(checked)
                                }
                            },
                            modifier = Modifier.testTag("shield_orb_always_show_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = activeAccentColor,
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
                                        onRequestOverlayHint("Grant 'Display over other apps' first so Shield Orb can render over games.")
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
                            modifier = Modifier.testTag("shield_orb_auto_games_switch"),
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

        // Live preview & Default Open Mode
        item {
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "Live Preview & Default Mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Tap the orb to open your default view; switch anytime between Quick Arc and HUD Panel",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(12.dp))

                ShieldOrbPreviewStage(
                    orbSizeDp = orbSizeDp,
                    idleOpacity = idleOpacity,
                    autoTuck = settings.shieldOrbAutoTuck,
                    accentColor = activeAccentColor,
                    mode = settings.shieldOrbMode,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianInnerRow)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ShieldOrbMode.entries.forEach { mode ->
                        val selected = settings.shieldOrbMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectShieldOrbMode(mode) }
                                .testTag("shield_orb_mode_${mode.id.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) activeAccentColor.copy(alpha = 0.18f) else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, activeAccentColor.copy(alpha = 0.7f)) else null,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) activeAccentColor else TextSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Customize 5 Quick Arc Slots
        item {
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "Customize Quick Arc (5 Slots)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Pick any system shortcut, HyperShield toggle, or installed app for each radial button",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    normalizedSlots.forEachIndexed { index, slot ->
                        val appEntry = if (slot.type == ShieldOrbActionType.APP && slot.appPackage.isNotBlank()) {
                            appLookup[slot.appPackage]
                        } else {
                            null
                        }
                        val title = when {
                            slot.type == ShieldOrbActionType.APP && appEntry != null -> appEntry.appName
                            slot.type == ShieldOrbActionType.APP && slot.appPackage.isNotBlank() ->
                                slot.appPackage.substringAfterLast('.')
                            else -> slot.type.label
                        }
                        val subtitle = if (slot.type == ShieldOrbActionType.APP && slot.appPackage.isNotBlank()) {
                            "Slot ${index + 1} • Launch App"
                        } else {
                            "Slot ${index + 1} • Quick Action"
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { editingSlotIndex = index }
                                .testTag("shield_orb_slot_$index"),
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianInnerRow,
                            border = BorderStroke(1.dp, ObsidianBorder),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (slot.type == ShieldOrbActionType.APP && appEntry != null) {
                                    AppIconThumbnail(
                                        drawable = appEntry.icon,
                                        contentDescription = appEntry.appName,
                                        size = 38.dp,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(activeAccentColor.copy(alpha = 0.14f))
                                            .border(1.dp, activeAccentColor.copy(alpha = 0.4f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = shieldOrbActionIcon(slot.type),
                                            contentDescription = title,
                                            tint = activeAccentColor,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Edit slot ${index + 1}",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Appearance & Behavior
        item {
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "Appearance & Behavior",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Tune orb size, idle fade, edge-tucking, and luminous rim accent",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(12.dp))

                OrbLabeledSlider(
                    label = "Orb Size",
                    valueLabel = "${orbSizeDp.roundToInt()} dp",
                    value = orbSizeDp,
                    accentColor = activeAccentColor,
                    onValueChange = { value ->
                        orbSizeDp = value
                        pushThrottledPreview(sizeDp = value)
                    },
                    onValueChangeFinished = { onChangeShieldOrbSizeDp(orbSizeDp.roundToInt()) },
                    valueRange = HyperShieldSettingsState.MIN_SHIELD_ORB_SIZE_DP.toFloat()..
                        HyperShieldSettingsState.MAX_SHIELD_ORB_SIZE_DP.toFloat(),
                    testTag = "shield_orb_size_slider",
                )

                Spacer(modifier = Modifier.height(6.dp))

                OrbLabeledSlider(
                    label = "Idle Opacity",
                    valueLabel = "${(idleOpacity * 100).roundToInt()}%",
                    value = idleOpacity,
                    accentColor = activeAccentColor,
                    onValueChange = { value ->
                        idleOpacity = value
                        pushThrottledPreview(opacity = value)
                    },
                    onValueChangeFinished = { onChangeShieldOrbIdleOpacity(idleOpacity) },
                    valueRange = HyperShieldSettingsState.MIN_SHIELD_ORB_IDLE_OPACITY..
                        HyperShieldSettingsState.MAX_SHIELD_ORB_IDLE_OPACITY,
                    testTag = "shield_orb_idle_opacity_slider",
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
                                text = "Auto-Tuck into Edge",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Tucks half-hidden into the nearest screen edge after 3s of inactivity",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.shieldOrbAutoTuck,
                            onCheckedChange = onToggleShieldOrbAutoTuck,
                            modifier = Modifier.testTag("shield_orb_auto_tuck_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = activeAccentColor,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianCardColor,
                                uncheckedBorderColor = ObsidianBorder,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Accent Glow Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShieldOrbAccent.entries.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { accent ->
                                val swatchColor = Color(accent.colorInt)
                                val selected = settings.shieldOrbAccent == accent
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onSelectShieldOrbAccent(accent)
                                        }
                                        .testTag("shield_orb_accent_${accent.id.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) swatchColor.copy(alpha = 0.16f) else ObsidianInnerRow,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) swatchColor else ObsidianBorder,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                                        )
                                        Text(
                                            text = accent.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) TextPrimary else TextSecondary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = swatchColor,
                                                modifier = Modifier.size(16.dp),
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
    }
}

@Composable
private fun ShieldOrbPreviewStage(
    orbSizeDp: Float,
    idleOpacity: Float,
    autoTuck: Boolean,
    accentColor: Color,
    mode: ShieldOrbMode,
) {
    val previewSize = orbSizeDp.coerceIn(36f, 60f).dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianInnerRow)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        // Left-docked orb preview with subtle 5-dot arc hint
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(120.dp)
                .height(100.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val arcAngles = listOf(-64.0, -32.0, 0.0, 32.0, 64.0)
            val orbCenterX = previewSize / 2
            arcAngles.forEach { angleDeg ->
                val rad = Math.toRadians(angleDeg)
                val xOffset = orbCenterX + (cos(rad) * 44.0).dp - 4.dp
                val yOffset = (sin(rad) * 40.0).dp
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = xOffset, y = yOffset)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (mode == ShieldOrbMode.QUICK) 0.65f else 0.24f)),
                )
            }
            Box(
                modifier = Modifier
                    .size(previewSize)
                    .alpha(idleOpacity.coerceIn(0.25f, 1f))
                    .clip(CircleShape)
                    .background(ObsidianCardElevated.copy(alpha = 0.90f))
                    .border(1.5.dp, accentColor.copy(alpha = 0.90f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Shield Orb preview",
                    tint = accentColor,
                    modifier = Modifier.size((previewSize.value * 0.46f).dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(start = 112.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "${orbSizeDp.roundToInt()}dp • ${(idleOpacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = accentColor,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Opens ${mode.label}",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (autoTuck) "Auto-tucks after 3s idle" else "Always stays fully visible",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun OrbLabeledSlider(
    label: String,
    valueLabel: String,
    value: Float,
    accentColor: Color,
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
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = accentColor,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = ObsidianBorder,
            ),
        )
    }
}

@Composable
private fun ShieldOrbActionPickerDialog(
    slotNumber: Int,
    currentSlot: ShieldOrbSlot,
    accentColor: Color,
    onSelectAction: (ShieldOrbActionType) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCardElevated,
        title = {
            Text(
                text = "Quick Arc Slot $slotNumber",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ShieldOrbActionType.entries, key = { it.id }) { actionType ->
                    val selected = currentSlot.type == actionType
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectAction(actionType) }
                            .testTag("shield_orb_action_${actionType.id.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accentColor.copy(alpha = 0.16f) else ObsidianInnerRow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) accentColor.copy(alpha = 0.75f) else ObsidianBorder,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = shieldOrbActionIcon(actionType),
                                contentDescription = actionType.label,
                                tint = if (selected) accentColor else TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = actionType.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) TextPrimary else TextSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = HyperCyan)
            }
        },
    )
}

@Composable
private fun ShieldOrbAppPickerDialog(
    slotNumber: Int,
    allApps: List<InstalledAppEntry>,
    selectedPackage: String,
    accentColor: Color,
    onPickApp: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filteredApps = remember(allApps, query) {
        val trimmed = query.trim().lowercase()
        val sorted = allApps.sortedBy { it.appName.lowercase() }
        if (trimmed.isEmpty()) {
            sorted
        } else {
            sorted.filter {
                it.appName.lowercase().contains(trimmed) ||
                    it.packageName.lowercase().contains(trimmed)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCardElevated,
        title = {
            Text(
                text = "Pick App for Slot $slotNumber",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search installed apps…", color = TextSecondary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = TextSecondary,
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = TextSecondary,
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shield_orb_app_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = accentColor,
                    ),
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (filteredApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No matching apps found",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            val isSelected = app.packageName == selectedPackage
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPickApp(app.packageName) }
                                    .testTag("shield_orb_pick_app_${app.packageName}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) accentColor.copy(alpha = 0.16f) else ObsidianInnerRow,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) accentColor.copy(alpha = 0.7f) else ObsidianBorder,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AppIconThumbnail(
                                        drawable = app.icon,
                                        contentDescription = app.appName,
                                        size = 36.dp,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = HyperCyan)
            }
        },
    )
}

private fun shieldOrbActionIcon(actionType: ShieldOrbActionType): ImageVector = when (actionType) {
    ShieldOrbActionType.HOME -> Icons.Rounded.Home
    ShieldOrbActionType.APP -> Icons.Rounded.Apps
    ShieldOrbActionType.TORCH -> Icons.Rounded.FlashlightOn
    ShieldOrbActionType.VOLUME -> Icons.Rounded.VolumeUp
    ShieldOrbActionType.TOGGLE_FPS -> Icons.Rounded.Speed
    ShieldOrbActionType.CYCLE_DNS -> Icons.Rounded.Dns
    ShieldOrbActionType.CYCLE_HZ -> Icons.Rounded.Bolt
    ShieldOrbActionType.CYCLE_ANIM -> Icons.Rounded.Tune
    ShieldOrbActionType.CYCLE_CALL_BLOCK -> Icons.Rounded.PhoneDisabled
    ShieldOrbActionType.TRIM_RAM -> Icons.Rounded.Memory
    ShieldOrbActionType.TOGGLE_DND -> Icons.Rounded.DoNotDisturbOn
}
