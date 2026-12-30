package com.rahuldebnath.hypershield.ui.screens.tools

import android.os.SystemClock
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.graphics.Brush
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
import com.rahuldebnath.hypershield.data.ShieldOrbGesture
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
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.JetBrainsMonoFontFamily
import com.rahuldebnath.hypershield.ui.theme.ObsidianBorder
import com.rahuldebnath.hypershield.ui.theme.ObsidianCard as ObsidianCardColor
import com.rahuldebnath.hypershield.ui.theme.ObsidianCardElevated
import com.rahuldebnath.hypershield.ui.theme.ObsidianInnerRow
import com.rahuldebnath.hypershield.ui.theme.TextOnAccent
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
    var showHiddenAppsDialog by remember { mutableStateOf(false) }

    val appLookup = remember(launcherApps) { launcherApps.associateBy { it.packageName } }
    val normalizedSlots = remember(settings.shieldOrbSlots) {
        HyperShieldPreferences.normalizeShieldOrbSlots(settings.shieldOrbSlots)
    }
    val activeAccentColor = remember(settings.shieldOrbAccent) {
        Color(settings.shieldOrbAccent.colorInt)
    }
    val switchThumbColor = remember(settings.shieldOrbAccent) {
        if (settings.shieldOrbAccent == ShieldOrbAccent.PURE_WHITE) TextOnAccent else Color.White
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

    if (showHiddenAppsDialog) {
        ShieldOrbHiddenAppsDialog(
            allApps = launcherApps,
            initialSelected = settings.shieldOrbHiddenApps,
            accentColor = activeAccentColor,
            onSave = { selected ->
                onChangeShieldOrbHiddenApps(selected)
                showHiddenAppsDialog = false
            },
            onDismiss = { showHiddenAppsDialog = false },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            GlassDetailTopBar(
                title = "Shield Orb",
                subtitle = "Floating Quick Arc & Morphing HUD",
                onBack = onBack,
            )
        }

        // 1. Turn on Shield Orb
        item {
            LiquidGlassCard(
                accentGlowColor = if (settings.sidebarAlwaysShow || settings.sidebarAutoGamesOnly) activeAccentColor else null,
                contentPadding = 18.dp,
            ) {
                Text(
                    text = "Turn on Shield Orb",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "One draggable glass orb that morphs smoothly into your Quick Arc or full 4-tab HUD panel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(14.dp))

                ObsidianInnerSurface(contentPaddingHorizontal = 14.dp, contentPaddingVertical = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Always Show",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Keep Shield Orb floating everywhere during normal use",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.sidebarAlwaysShow,
                            onCheckedChange = { checked ->
                                if (checked && !permissions.hasOverlay) {
                                    onRequestOverlayHint("Grant 'Display over other apps' first, then return to turn on Shield Orb.")
                                    SystemSettingsNavigator.openOverlayPermissionSettings(context)
                                } else {
                                    if (checked) onRequestNotificationPermission()
                                    onToggleSidebarAlwaysShow(checked)
                                }
                            },
                            modifier = Modifier.testTag("shield_orb_always_show_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = switchThumbColor,
                                checkedTrackColor = activeAccentColor,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianCardColor,
                                uncheckedBorderColor = ObsidianBorder,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ObsidianInnerSurface(contentPaddingHorizontal = 14.dp, contentPaddingVertical = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Selected Games Only",
                                style = MaterialTheme.typography.titleSmall,
                                color = HyperEmerald,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Shows automatically only inside checked games and hides on exit",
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
                                checkedThumbColor = TextOnAccent,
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

        // 2. Default Open Mode + Live Preview
        item {
            LiquidGlassCard(contentPadding = 18.dp) {
                Text(
                    text = "Default Open Mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose what opens first when you interact with Shield Orb. You can switch anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(14.dp))

                ShieldOrbPreviewStage(
                    orbSizeDp = orbSizeDp,
                    idleOpacity = idleOpacity,
                    autoTuck = settings.shieldOrbAutoTuck,
                    accentColor = activeAccentColor,
                    mode = settings.shieldOrbMode,
                    gesture = settings.shieldOrbGesture,
                )

                Spacer(modifier = Modifier.height(14.dp))

                OrbSegmentedChoice(
                    options = ShieldOrbMode.entries,
                    selected = settings.shieldOrbMode,
                    labelOf = { it.label },
                    tagOf = { "shield_orb_mode_${it.id.lowercase()}" },
                    accentColor = activeAccentColor,
                    onSelect = onSelectShieldOrbMode,
                )
            }
        }

        // 3. Select Shortcuts (5 Slots)
        item {
            LiquidGlassCard(contentPadding = 18.dp) {
                Text(
                    text = "Select Shortcuts",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Customize all 5 radial slots with quick tools, system shortcuts, or installed apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            "Slot ${index + 1} • Quick Shortcut"
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp)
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
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                            .background(activeAccentColor.copy(alpha = 0.12f))
                                            .border(1.dp, activeAccentColor.copy(alpha = 0.38f), CircleShape),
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
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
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

        // 4. Preferred Gesture
        item {
            LiquidGlassCard(contentPadding = 18.dp) {
                Text(
                    text = "Preferred Gesture",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (settings.shieldOrbGesture == ShieldOrbGesture.SWIPE) {
                        "Slide out from the orb to highlight a shortcut and release to launch. Hold 0.3s to drag the orb."
                    } else {
                        "Tap the orb to fan out your shortcuts, then tap any action to run it."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(14.dp))

                OrbSegmentedChoice(
                    options = ShieldOrbGesture.entries,
                    selected = settings.shieldOrbGesture,
                    labelOf = { it.label },
                    tagOf = { "shield_orb_gesture_${it.id.lowercase()}" },
                    accentColor = activeAccentColor,
                    onSelect = onSelectShieldOrbGesture,
                )
            }
        }

        // 5. Hide Automatically
        item {
            val hiddenCount = settings.shieldOrbHiddenApps.size
            val summaryText = when (hiddenCount) {
                0 -> "None selected"
                1 -> "Hidden in 1 app"
                else -> "Hidden in $hiddenCount apps"
            }
            LiquidGlassCard(contentPadding = 18.dp) {
                Text(
                    text = "Hide Automatically",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Automatically conceal Shield Orb when selected apps are open on screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (!permissions.hasUsageAccess) {
                                onRequestOverlayHint("Grant 'Usage Access' so HyperShield can hide Shield Orb in selected apps.")
                                SystemSettingsNavigator.openUsageAccessSettings(context)
                            } else {
                                showHiddenAppsDialog = true
                            }
                        }
                        .testTag("shield_orb_hidden_apps_row"),
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianInnerRow,
                    border = BorderStroke(1.dp, ObsidianBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(activeAccentColor.copy(alpha = 0.12f))
                                .border(1.dp, activeAccentColor.copy(alpha = 0.36f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Hidden apps",
                                tint = activeAccentColor,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hide Shield Orb in selected apps",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (!permissions.hasUsageAccess) {
                                    "Tap to grant Usage Access first"
                                } else {
                                    summaryText
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hiddenCount > 0 && permissions.hasUsageAccess) activeAccentColor else TextSecondary,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Choose apps to hide Shield Orb",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // 6. Orb Size, Idle Opacity & Accent Glow
        item {
            LiquidGlassCard(contentPadding = 18.dp) {
                Text(
                    text = "Orb Size & Appearance",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Resize live on screen, adjust resting opacity, and choose your glass rim accent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(14.dp))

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

                Spacer(modifier = Modifier.height(8.dp))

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

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Accent Glow Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )

                Spacer(modifier = Modifier.height(10.dp))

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
                                        .clickable { onSelectShieldOrbAccent(accent) }
                                        .testTag("shield_orb_accent_${accent.id.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) swatchColor.copy(alpha = 0.14f) else ObsidianInnerRow,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) swatchColor.copy(alpha = 0.85f) else ObsidianBorder,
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

        // 7, 8, 9. Edge & Orientation Behavior Toggles
        item {
            LiquidGlassCard(contentPadding = 18.dp) {
                Text(
                    text = "Edge & Display Behavior",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(12.dp))

                // 7. Stick to edge after 3s of inactivity
                OrbToggleRow(
                    title = "Stick to edge after 3s of inactivity",
                    subtitle = "Morphs into a sleek half-tucked crescent along the nearest screen edge",
                    checked = settings.shieldOrbAutoTuck,
                    accentColor = activeAccentColor,
                    thumbColor = switchThumbColor,
                    testTag = "shield_orb_auto_tuck_switch",
                    onCheckedChange = onToggleShieldOrbAutoTuck,
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 8. Move aside when fullscreen
                OrbToggleRow(
                    title = "Move aside when fullscreen",
                    subtitle = "Tucks tightly against the bezel during games and landscape video",
                    checked = settings.shieldOrbMoveAsideFullscreen,
                    accentColor = activeAccentColor,
                    thumbColor = switchThumbColor,
                    testTag = "shield_orb_move_aside_fullscreen_switch",
                    onCheckedChange = onToggleShieldOrbMoveAsideFullscreen,
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 9. Hide on Landscape
                OrbToggleRow(
                    title = "Hide on Landscape",
                    subtitle = "Automatically hides Shield Orb when rotated sideways and restores in portrait",
                    checked = settings.shieldOrbHideOnLandscape,
                    accentColor = activeAccentColor,
                    thumbColor = switchThumbColor,
                    testTag = "shield_orb_hide_landscape_switch",
                    onCheckedChange = onToggleShieldOrbHideOnLandscape,
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 10. Close on Outside Tap
                OrbToggleRow(
                    title = "Close on Outside Tap",
                    subtitle = "Turn off to keep Shield Orb & HUD open while touching background apps; tap the orb again to close",
                    checked = settings.closeOrbOnOutsideTap,
                    accentColor = activeAccentColor,
                    thumbColor = switchThumbColor,
                    testTag = "shield_orb_close_outside_tap_switch",
                    onCheckedChange = onToggleCloseOrbOnOutsideTap,
                )
            }
        }

        // 10. Restore Defaults
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        onResetShieldOrbDefaults()
                        orbSizeDp = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SIZE_DP.toFloat()
                        idleOpacity = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_IDLE_OPACITY
                        Toast
                            .makeText(context, "Shield Orb reset to defaults", Toast.LENGTH_SHORT)
                            .show()
                    }
                    .testTag("shield_orb_restore_defaults_button"),
                shape = RoundedCornerShape(18.dp),
                color = HyperRed.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, HyperRed.copy(alpha = 0.34f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Restore defaults",
                        tint = HyperRed,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Restore Defaults",
                        style = MaterialTheme.typography.titleSmall,
                        color = HyperRed,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> OrbSegmentedChoice(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    tagOf: (T) -> String,
    accentColor: Color,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianInnerRow)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { item ->
            val isSelected = selected == item
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(item) }
                    .testTag(tagOf(item)),
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) accentColor.copy(alpha = 0.16f) else Color.Transparent,
                border = if (isSelected) BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)) else null,
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(
                        text = labelOf(item),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) TextPrimary else TextSecondary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun OrbToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    thumbColor: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    ObsidianInnerSurface(contentPaddingHorizontal = 14.dp, contentPaddingVertical = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = thumbColor,
                    checkedTrackColor = accentColor,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = ObsidianCardColor,
                    uncheckedBorderColor = ObsidianBorder,
                ),
            )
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
    gesture: ShieldOrbGesture,
) {
    val previewSize = orbSizeDp.coerceIn(36f, 64f).dp
    val glassFill = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xA61F1F24),
                Color(0xC20D0D10),
            ),
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(glassFill)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(126.dp)
                .height(104.dp),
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
                        .background(accentColor.copy(alpha = if (mode == ShieldOrbMode.QUICK) 0.7f else 0.25f)),
                )
            }
            Box(
                modifier = Modifier
                    .size(previewSize)
                    .alpha(idleOpacity.coerceIn(0.25f, 1f))
                    .clip(CircleShape)
                    .background(ObsidianCardElevated.copy(alpha = 0.85f))
                    .border(1.5.dp, accentColor.copy(alpha = 0.88f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Shield Orb preview",
                    tint = accentColor,
                    modifier = Modifier.size((previewSize.value * 0.45f).dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(start = 116.dp),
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
                text = "${gesture.label} → ${mode.label}",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (autoTuck) "Sticks to edge after 3s" else "Always stays full orb",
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
                    .height(380.dp),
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
                        color = if (selected) accentColor.copy(alpha = 0.14f) else ObsidianInnerRow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) accentColor.copy(alpha = 0.7f) else ObsidianBorder,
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
                                color = if (isSelected) accentColor.copy(alpha = 0.14f) else ObsidianInnerRow,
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

@Composable
private fun ShieldOrbHiddenAppsDialog(
    allApps: List<InstalledAppEntry>,
    initialSelected: Set<String>,
    accentColor: Color,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedPackages by remember(initialSelected) { mutableStateOf(initialSelected) }

    val filteredApps = remember(allApps, query, selectedPackages) {
        val trimmed = query.trim().lowercase()
        val sorted = allApps.sortedWith(
            compareByDescending<InstalledAppEntry> { it.packageName in selectedPackages }
                .thenBy { it.appName.lowercase() },
        )
        if (trimmed.isEmpty()) {
            sorted
        } else {
            sorted.filter {
                it.appName.lowercase().contains(trimmed) ||
                    it.packageName.lowercase().contains(trimmed)
            }
        }
    }

    fun togglePackage(pkg: String) {
        selectedPackages = if (pkg in selectedPackages) {
            selectedPackages - pkg
        } else {
            selectedPackages + pkg
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCardElevated,
        title = {
            Text(
                text = "Hide Shield Orb in selected apps",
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
                    placeholder = { Text("Search apps…", color = TextSecondary) },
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
                        .testTag("shield_orb_hidden_apps_search"),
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
                            val isChecked = app.packageName in selectedPackages
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { togglePackage(app.packageName) }
                                    .testTag("shield_orb_hide_app_${app.packageName}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChecked) accentColor.copy(alpha = 0.14f) else ObsidianInnerRow,
                                border = BorderStroke(
                                    1.dp,
                                    if (isChecked) accentColor.copy(alpha = 0.65f) else ObsidianBorder,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AppIconThumbnail(
                                        drawable = app.icon,
                                        contentDescription = app.appName,
                                        size = 34.dp,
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
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { togglePackage(app.packageName) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = accentColor,
                                            uncheckedColor = TextSecondary,
                                            checkmarkColor = if (accentColor == Color(0xFFF5F5F7) || accentColor == Color(0xFF38E8FF)) TextOnAccent else Color.White,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(selectedPackages) },
                modifier = Modifier.testTag("shield_orb_hidden_apps_save"),
            ) {
                Text("Save (${selectedPackages.size})", color = HyperCyan, fontWeight = FontWeight.Bold)
            }
        },
    )
}

private fun shieldOrbActionIcon(actionType: ShieldOrbActionType): ImageVector = when (actionType) {
    ShieldOrbActionType.HOME -> Icons.Rounded.Home
    ShieldOrbActionType.APP -> Icons.Rounded.Apps
    ShieldOrbActionType.TORCH -> Icons.Rounded.FlashlightOn
    ShieldOrbActionType.VOLUME -> Icons.Rounded.VolumeUp
    ShieldOrbActionType.WIFI_SETTINGS -> Icons.Rounded.Wifi
    ShieldOrbActionType.TOGGLE_FPS -> Icons.Rounded.Speed
    ShieldOrbActionType.OPEN_HUD -> Icons.Rounded.Dashboard
    ShieldOrbActionType.CYCLE_DNS -> Icons.Rounded.Dns
    ShieldOrbActionType.CYCLE_HZ -> Icons.Rounded.Bolt
    ShieldOrbActionType.CYCLE_ANIM -> Icons.Rounded.Tune
    ShieldOrbActionType.CYCLE_CALL_BLOCK -> Icons.Rounded.PhoneDisabled
    ShieldOrbActionType.TRIM_RAM -> Icons.Rounded.Memory
    ShieldOrbActionType.TOGGLE_DND -> Icons.Rounded.DoNotDisturbOn
}
