package com.rahuldebnath.hypershield.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.hyperShieldDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hypershield_prefs"
)

enum class FpsOverlayPreset(
    val id: String,
    val label: String,
    val defaultWidthDp: Int,
    val defaultHeightDp: Int,
) {
    MINI("MINI", "Mini Pill", defaultWidthDp = 172, defaultHeightDp = 58),
    MEDIUM("MEDIUM", "Medium", defaultWidthDp = 200, defaultHeightDp = 98),
    LARGE("LARGE", "Large", defaultWidthDp = 228, defaultHeightDp = 132);

    companion object {
        fun fromId(id: String?): FpsOverlayPreset = entries.firstOrNull { it.id == id } ?: MINI
    }
}

enum class CrosshairStyle(
    val id: String,
    val label: String,
) {
    DOT("DOT", "Dot"),
    PLUS("PLUS", "Plus"),
    CIRCLE("CIRCLE", "Circle"),
    X("X", "X");

    companion object {
        fun fromId(id: String?): CrosshairStyle = entries.firstOrNull { it.id == id } ?: DOT
    }
}

enum class ChargingGlowMode(
    val id: String,
    val label: String,
) {
    BURST("BURST", "Plug-in Burst"),
    CONTINUOUS("CONTINUOUS", "Continuous"),
    OFF("OFF", "Off");

    companion object {
        fun fromId(id: String?): ChargingGlowMode = entries.firstOrNull { it.id == id } ?: BURST
    }
}

enum class CapsuleCompactMode(
    val id: String,
    val label: String,
    val subtitle: String,
    val previewText: String,
) {
    WATT_ONLY(
        id = "WATT_ONLY",
        label = "Compact (7.8W)",
        subtitle = "Keeps dual-SIM signal bars visible",
        previewText = "7.8W",
    ),
    WATT_AND_PERCENT(
        id = "WATT_AND_PERCENT",
        label = "Detailed (7.8W•39%)",
        subtitle = "Shows wattage and percent inside the pill",
        previewText = "7.8W•39%",
    );

    companion object {
        fun fromId(id: String?): CapsuleCompactMode = entries.firstOrNull { it.id == id } ?: WATT_ONLY
    }
}

enum class CallBlockTarget(
    val id: String,
    val label: String,
    val shortLabel: String,
) {
    OFF("OFF", "Off", "OFF"),
    SIM_1("SIM_1", "SIM 1", "SIM 1"),
    SIM_2("SIM_2", "SIM 2", "SIM 2"),
    BOTH("BOTH", "Both SIMs", "BOTH");

    fun next(): CallBlockTarget = when (this) {
        OFF -> SIM_1
        SIM_1 -> SIM_2
        SIM_2 -> BOTH
        BOTH -> OFF
    }

    companion object {
        fun fromId(id: String?): CallBlockTarget = entries.firstOrNull { it.id == id } ?: OFF
    }
}

enum class ShieldOrbMode(
    val id: String,
    val label: String,
    val shortLabel: String,
) {
    QUICK("QUICK", "Quick Arc", "Quick"),
    HUD("HUD", "HUD Panel", "HUD");

    companion object {
        fun fromId(id: String?): ShieldOrbMode = entries.firstOrNull { it.id == id } ?: QUICK
    }
}

enum class ShieldOrbGesture(
    val id: String,
    val label: String,
    val shortLabel: String,
) {
    TAP("TAP", "Tap", "Tap"),
    SWIPE("SWIPE", "Swipe", "Swipe");

    companion object {
        fun fromId(id: String?): ShieldOrbGesture = entries.firstOrNull { it.id == id } ?: TAP
    }
}

enum class ShieldOrbAccent(
    val id: String,
    val label: String,
    val colorInt: Int,
) {
    PURE_WHITE("PURE_WHITE", "Ghost White", 0xFFF5F5F7.toInt()),
    AQUA_CYAN("AQUA_CYAN", "Aqua Cyan", 0xFF2CE5C6.toInt()),
    EMERALD_GREEN("EMERALD_GREEN", "Emerald Green", 0xFF34D399.toInt()),
    ELECTRIC_BLUE("ELECTRIC_BLUE", "Soft Blue", 0xFF60A5FA.toInt());

    companion object {
        fun fromId(id: String?): ShieldOrbAccent = entries.firstOrNull { it.id == id } ?: PURE_WHITE
    }
}

enum class ShieldOrbActionType(
    val id: String,
    val label: String,
    val shortLabel: String,
) {
    HOME("HOME", "Home Screen", "Home"),
    APP("APP", "Launch App", "App"),
    TORCH("TORCH", "Flashlight / Torch", "Torch"),
    VOLUME("VOLUME", "Volume Panel", "Volume"),
    WIFI_SETTINGS("WIFI_SETTINGS", "Wi-Fi Settings", "Wi-Fi"),
    TOGGLE_FPS("TOGGLE_FPS", "FPS Pill", "FPS"),
    OPEN_HUD("OPEN_HUD", "HUD Panel", "HUD"),
    CYCLE_DNS("CYCLE_DNS", "Private DNS", "DNS"),
    CYCLE_HZ("CYCLE_HZ", "Refresh Rate Lock", "Hz"),
    CYCLE_ANIM("CYCLE_ANIM", "Animation Speed", "Anim"),
    CYCLE_CALL_BLOCK("CYCLE_CALL_BLOCK", "SIM Call Blocker", "Calls"),
    TRIM_RAM("TRIM_RAM", "Trim RAM", "RAM"),
    TOGGLE_DND("TOGGLE_DND", "Do Not Disturb", "DND");

    companion object {
        fun fromId(id: String?): ShieldOrbActionType = entries.firstOrNull { it.id == id } ?: HOME
    }
}

data class ShieldOrbSlot(
    val type: ShieldOrbActionType,
    val appPackage: String = "",
)

data class GameSessionRecord(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val startTimeMs: Long,
    val durationSec: Int,
    val avgFps: Int,
    val minFps: Int,
    val maxFps: Int,
    val peakTempC: Float,
    val fpsSamples: List<Int>,
)

data class HyperShieldSettingsState(
    val fpsAlwaysShow: Boolean = false,
    val fpsAutoGamesOnly: Boolean = false,
    val sidebarAlwaysShow: Boolean = false,
    val sidebarAutoGamesOnly: Boolean = false,
    val fpsOverlayPreset: FpsOverlayPreset = FpsOverlayPreset.MINI,
    val fpsOverlayWidthDp: Int = DEFAULT_OVERLAY_WIDTH_DP,
    val fpsOverlayHeightDp: Int = DEFAULT_OVERLAY_HEIGHT_DP,
    val fpsOverlayScale: Float = 1.0f,
    val fpsOverlayOpacity: Float = 0.88f,
    val edgeHandleWidthDp: Int = DEFAULT_EDGE_HANDLE_WIDTH_DP,
    val edgeHandleHeightDp: Int = DEFAULT_EDGE_HANDLE_HEIGHT_DP,
    val edgeHandleOpacity: Float = DEFAULT_EDGE_HANDLE_OPACITY,
    val lockHudPosition: Boolean = false,
    val telemetryRefreshIntervalMs: Long = DEFAULT_TELEMETRY_REFRESH_MS,
    val thermalAlertEnabled: Boolean = false,
    val thermalAlertThresholdC: Int = DEFAULT_THERMAL_THRESHOLD_C,
    val showLiveNetSpeed: Boolean = false,
    val showLivePing: Boolean = false,
    val crosshairEnabled: Boolean = false,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.DOT,
    val crosshairColor: Int = DEFAULT_CROSSHAIR_COLOR,
    val crosshairSizeDp: Int = DEFAULT_CROSSHAIR_SIZE_DP,
    val crosshairOpacity: Float = DEFAULT_CROSSHAIR_OPACITY,
    val crosshairOffsetX: Int = 0,
    val crosshairOffsetY: Int = 0,
    val shizukuProMode: Boolean = false,
    val smartChargeAlarmEnabled: Boolean = false,
    val smartChargeTargetPercent: Int = DEFAULT_SMART_CHARGE_TARGET_PERCENT,
    val selectedGamePackages: Set<String> = emptySet(),
    val autoFpsGamePackages: Set<String> = emptySet(),
    val lastSecurityScore: Int = -1,
    val lastScanTimestamp: Long = 0L,
    val gameSessions: List<GameSessionRecord> = emptyList(),
    val customPrivateDns: String = "",
    val liveChargingCapsuleEnabled: Boolean = true,
    val capsuleCompactMode: CapsuleCompactMode = CapsuleCompactMode.WATT_ONLY,
    val chargingGlowMode: ChargingGlowMode = ChargingGlowMode.BURST,
    val chargingCapsuleWidthDp: Int = DEFAULT_CHARGING_CAPSULE_WIDTH_DP,
    val chargingCapsuleHeightDp: Int = DEFAULT_CHARGING_CAPSULE_HEIGHT_DP,
    val chargingCapsuleTopOffsetDp: Int = DEFAULT_CHARGING_CAPSULE_TOP_OFFSET_DP,
    val callBlockTarget: CallBlockTarget = CallBlockTarget.OFF,
    val autoBlockCallsInGames: Boolean = false,
    val fallbackBlockUnknownSim: Boolean = false,
    val blockedCallCount: Int = 0,
    val lastCallBlockerEvent: String = "",
    val shieldOrbMode: ShieldOrbMode = ShieldOrbMode.QUICK,
    val shieldOrbGesture: ShieldOrbGesture = ShieldOrbGesture.TAP,
    val shieldOrbSizeDp: Int = DEFAULT_SHIELD_ORB_SIZE_DP,
    val shieldOrbIdleOpacity: Float = DEFAULT_SHIELD_ORB_IDLE_OPACITY,
    val shieldOrbAutoTuck: Boolean = true,
    val shieldOrbMoveAsideFullscreen: Boolean = true,
    val shieldOrbHideOnLandscape: Boolean = false,
    val shieldOrbHiddenApps: Set<String> = emptySet(),
    val closeOrbOnOutsideTap: Boolean = false,
    val shieldOrbAccent: ShieldOrbAccent = ShieldOrbAccent.PURE_WHITE,
    val shieldOrbSlots: List<ShieldOrbSlot> = DEFAULT_SHIELD_ORB_SLOTS,
) {
    val hasAnyOverlayEnabled: Boolean
        get() = fpsAlwaysShow || fpsAutoGamesOnly || sidebarAlwaysShow || sidebarAutoGamesOnly || crosshairEnabled

    companion object {
        const val MIN_OVERLAY_WIDTH_DP = 130
        const val MAX_OVERLAY_WIDTH_DP = 300
        const val DEFAULT_OVERLAY_WIDTH_DP = 184

        const val MIN_OVERLAY_HEIGHT_DP = 56
        const val MAX_OVERLAY_HEIGHT_DP = 180
        const val DEFAULT_OVERLAY_HEIGHT_DP = 76

        const val MIN_OVERLAY_SCALE = 0.70f
        const val MAX_OVERLAY_SCALE = 1.35f

        const val MIN_OVERLAY_OPACITY = 0.40f
        const val MAX_OVERLAY_OPACITY = 1.0f

        const val MIN_EDGE_HANDLE_WIDTH_DP = 4
        const val MAX_EDGE_HANDLE_WIDTH_DP = 16
        const val DEFAULT_EDGE_HANDLE_WIDTH_DP = 6

        const val MIN_EDGE_HANDLE_HEIGHT_DP = 44
        const val MAX_EDGE_HANDLE_HEIGHT_DP = 120
        const val DEFAULT_EDGE_HANDLE_HEIGHT_DP = 64

        const val MIN_EDGE_HANDLE_OPACITY = 0.15f
        const val MAX_EDGE_HANDLE_OPACITY = 1.0f
        const val DEFAULT_EDGE_HANDLE_OPACITY = 0.55f

        const val DEFAULT_TELEMETRY_REFRESH_MS = 500L
        val TELEMETRY_REFRESH_OPTIONS_MS = listOf(500L, 1_000L, 2_000L)

        const val DEFAULT_THERMAL_THRESHOLD_C = 44
        val THERMAL_THRESHOLD_OPTIONS_C = listOf(42, 44, 46)

        const val DEFAULT_SMART_CHARGE_TARGET_PERCENT = 85
        val SMART_CHARGE_TARGET_OPTIONS = listOf(80, 85, 90, 95)

        const val MAX_SAVED_GAME_SESSIONS = 15
        const val MAX_SESSION_GRAPH_POINTS = 40

        const val MIN_CROSSHAIR_SIZE_DP = 12
        const val MAX_CROSSHAIR_SIZE_DP = 48
        const val DEFAULT_CROSSHAIR_SIZE_DP = 24

        const val MIN_CROSSHAIR_OPACITY = 0.30f
        const val MAX_CROSSHAIR_OPACITY = 1.0f
        const val DEFAULT_CROSSHAIR_OPACITY = 0.85f

        const val MAX_CROSSHAIR_OFFSET_PX = 240
        const val DEFAULT_CROSSHAIR_COLOR = 0xFF00E5FF.toInt()
        val CROSSHAIR_COLOR_SWATCHES = listOf(
            0xFF00E5FF.toInt(), // Cyan
            0xFF22C55E.toInt(), // Neon Green
            0xFFEF4444.toInt(), // Red
            0xFFFACC15.toInt(), // Yellow
            0xFFFFFFFF.toInt(), // White
            0xFFE879F9.toInt(), // Magenta
        )

        const val MIN_CHARGING_CAPSULE_WIDTH_DP = 100
        const val MAX_CHARGING_CAPSULE_WIDTH_DP = 280
        const val DEFAULT_CHARGING_CAPSULE_WIDTH_DP = 168

        const val MIN_CHARGING_CAPSULE_HEIGHT_DP = 20
        const val MAX_CHARGING_CAPSULE_HEIGHT_DP = 64
        const val DEFAULT_CHARGING_CAPSULE_HEIGHT_DP = 32

        const val MIN_CHARGING_CAPSULE_TOP_OFFSET_DP = 0
        const val MAX_CHARGING_CAPSULE_TOP_OFFSET_DP = 60
        const val DEFAULT_CHARGING_CAPSULE_TOP_OFFSET_DP = 8

        const val SHIELD_ORB_SLOT_COUNT = 5
        const val MIN_SHIELD_ORB_SIZE_DP = 36
        const val MAX_SHIELD_ORB_SIZE_DP = 64
        const val DEFAULT_SHIELD_ORB_SIZE_DP = 46

        const val MIN_SHIELD_ORB_IDLE_OPACITY = 0.25f
        const val MAX_SHIELD_ORB_IDLE_OPACITY = 1.0f
        const val DEFAULT_SHIELD_ORB_IDLE_OPACITY = 0.48f

        val DEFAULT_SHIELD_ORB_SLOTS: List<ShieldOrbSlot> = listOf(
            ShieldOrbSlot(ShieldOrbActionType.HOME),
            ShieldOrbSlot(ShieldOrbActionType.TORCH),
            ShieldOrbSlot(ShieldOrbActionType.VOLUME),
            ShieldOrbSlot(ShieldOrbActionType.TOGGLE_FPS),
            ShieldOrbSlot(ShieldOrbActionType.TRIM_RAM),
        )
    }
}

class HyperShieldPreferences(private val context: Context) {

    private object Keys {
        val FPS_ALWAYS_SHOW = booleanPreferencesKey("fps_always_show")
        val FPS_AUTO_GAMES_ONLY = booleanPreferencesKey("fps_auto_games_only")
        val FPS_EDGE_SIDEBAR_ENABLED = booleanPreferencesKey("fps_edge_sidebar_enabled")
        val SIDEBAR_ALWAYS_SHOW = booleanPreferencesKey("sidebar_always_show")
        val SIDEBAR_AUTO_GAMES_ONLY = booleanPreferencesKey("sidebar_auto_games_only")
        val FPS_OVERLAY_PRESET = stringPreferencesKey("fps_overlay_preset")
        val FPS_OVERLAY_WIDTH_DP = intPreferencesKey("fps_overlay_width_dp")
        val FPS_OVERLAY_HEIGHT_DP = intPreferencesKey("fps_overlay_height_dp")
        val FPS_OVERLAY_SCALE = floatPreferencesKey("fps_overlay_scale")
        val FPS_OVERLAY_OPACITY = floatPreferencesKey("fps_overlay_opacity")
        val EDGE_HANDLE_WIDTH_DP = intPreferencesKey("edge_handle_width_dp")
        val EDGE_HANDLE_HEIGHT_DP = intPreferencesKey("edge_handle_height_dp")
        val EDGE_HANDLE_OPACITY = floatPreferencesKey("edge_handle_opacity")
        val LOCK_HUD_POSITION = booleanPreferencesKey("lock_hud_position")
        val TELEMETRY_REFRESH_INTERVAL_MS = longPreferencesKey("telemetry_refresh_interval_ms")
        val THERMAL_ALERT_ENABLED = booleanPreferencesKey("thermal_alert_enabled")
        val THERMAL_ALERT_THRESHOLD_C = intPreferencesKey("thermal_alert_threshold_c")
        val SHOW_LIVE_NET_SPEED = booleanPreferencesKey("show_live_net_speed")
        val SHOW_LIVE_PING = booleanPreferencesKey("show_live_ping")
        val CROSSHAIR_ENABLED = booleanPreferencesKey("crosshair_enabled")
        val CROSSHAIR_STYLE = stringPreferencesKey("crosshair_style")
        val CROSSHAIR_COLOR = intPreferencesKey("crosshair_color")
        val CROSSHAIR_SIZE_DP = intPreferencesKey("crosshair_size_dp")
        val CROSSHAIR_OPACITY = floatPreferencesKey("crosshair_opacity")
        val CROSSHAIR_OFFSET_X = intPreferencesKey("crosshair_offset_x")
        val CROSSHAIR_OFFSET_Y = intPreferencesKey("crosshair_offset_y")
        val SHIZUKU_PRO_MODE = booleanPreferencesKey("shizuku_pro_mode")
        val SMART_CHARGE_ALARM_ENABLED = booleanPreferencesKey("smart_charge_alarm_enabled")
        val SMART_CHARGE_TARGET_PERCENT = intPreferencesKey("smart_charge_target_percent")
        val SELECTED_GAME_PACKAGES = stringSetPreferencesKey("selected_game_packages")
        val AUTO_FPS_GAME_PACKAGES = stringSetPreferencesKey("auto_fps_game_packages")
        val LAST_SECURITY_SCORE = intPreferencesKey("last_security_score")
        val LAST_SCAN_TIMESTAMP = longPreferencesKey("last_scan_timestamp")
        val GAME_SESSIONS_JSON = stringPreferencesKey("game_sessions_json")
        val CUSTOM_PRIVATE_DNS = stringPreferencesKey("custom_private_dns")
        val LIVE_CHARGING_CAPSULE_ENABLED = booleanPreferencesKey("live_charging_capsule_enabled")
        val CAPSULE_COMPACT_MODE = stringPreferencesKey("capsule_compact_mode")
        val CHARGING_GLOW_MODE = stringPreferencesKey("charging_glow_mode")
        val CHARGING_CAPSULE_WIDTH_DP = intPreferencesKey("charging_capsule_width_dp")
        val CHARGING_CAPSULE_HEIGHT_DP = intPreferencesKey("charging_capsule_height_dp")
        val CHARGING_CAPSULE_TOP_OFFSET_DP = intPreferencesKey("charging_capsule_top_offset_dp")
        val CALL_BLOCK_TARGET = stringPreferencesKey("call_block_target")
        val AUTO_BLOCK_CALLS_IN_GAMES = booleanPreferencesKey("auto_block_calls_in_games")
        val FALLBACK_BLOCK_UNKNOWN_SIM = booleanPreferencesKey("fallback_block_unknown_sim")
        val BLOCKED_CALL_COUNT = intPreferencesKey("blocked_call_count")
        val LAST_CALL_BLOCKER_EVENT = stringPreferencesKey("last_call_blocker_event")
        val SHIELD_ORB_MODE = stringPreferencesKey("shield_orb_mode")
        val SHIELD_ORB_GESTURE = stringPreferencesKey("shield_orb_gesture")
        val SHIELD_ORB_SIZE_DP = intPreferencesKey("shield_orb_size_dp")
        val SHIELD_ORB_IDLE_OPACITY = floatPreferencesKey("shield_orb_idle_opacity")
        val SHIELD_ORB_AUTO_TUCK = booleanPreferencesKey("shield_orb_auto_tuck")
        val SHIELD_ORB_MOVE_ASIDE_FULLSCREEN = booleanPreferencesKey("shield_orb_move_aside_fullscreen")
        val SHIELD_ORB_HIDE_ON_LANDSCAPE = booleanPreferencesKey("shield_orb_hide_on_landscape")
        val SHIELD_ORB_HIDDEN_APPS = stringSetPreferencesKey("shield_orb_hidden_apps")
        val CLOSE_ORB_ON_OUTSIDE_TAP = booleanPreferencesKey("close_orb_on_outside_tap")
        val SHIELD_ORB_ACCENT = stringPreferencesKey("shield_orb_accent")
        val SHIELD_ORB_SLOTS_JSON = stringPreferencesKey("shield_orb_slots_json")
    }

    val settingsFlow: Flow<HyperShieldSettingsState> = context.hyperShieldDataStore.data.map { prefs ->
        val preset = FpsOverlayPreset.fromId(prefs[Keys.FPS_OVERLAY_PRESET])
        val storedRefreshMs = prefs[Keys.TELEMETRY_REFRESH_INTERVAL_MS]
            ?: HyperShieldSettingsState.DEFAULT_TELEMETRY_REFRESH_MS
        val storedThermalC = prefs[Keys.THERMAL_ALERT_THRESHOLD_C]
            ?: HyperShieldSettingsState.DEFAULT_THERMAL_THRESHOLD_C
        val storedChargeTarget = prefs[Keys.SMART_CHARGE_TARGET_PERCENT]
            ?: HyperShieldSettingsState.DEFAULT_SMART_CHARGE_TARGET_PERCENT

        val fpsAlways = prefs[Keys.FPS_ALWAYS_SHOW] ?: false
        val fpsAutoGames = prefs[Keys.FPS_AUTO_GAMES_ONLY] ?: false
        val legacySidebar = prefs[Keys.FPS_EDGE_SIDEBAR_ENABLED]
        val hasSidebarDualKeys = prefs[Keys.SIDEBAR_ALWAYS_SHOW] != null ||
            prefs[Keys.SIDEBAR_AUTO_GAMES_ONLY] != null
        val sidebarAlways = if (hasSidebarDualKeys) {
            prefs[Keys.SIDEBAR_ALWAYS_SHOW] ?: false
        } else {
            legacySidebar == true && fpsAlways
        }
        val sidebarAutoGames = if (hasSidebarDualKeys) {
            prefs[Keys.SIDEBAR_AUTO_GAMES_ONLY] ?: false
        } else {
            legacySidebar == true && fpsAutoGames
        }

        HyperShieldSettingsState(
            fpsAlwaysShow = fpsAlways,
            fpsAutoGamesOnly = fpsAutoGames,
            sidebarAlwaysShow = sidebarAlways,
            sidebarAutoGamesOnly = sidebarAutoGames,
            fpsOverlayPreset = preset,
            fpsOverlayWidthDp = (prefs[Keys.FPS_OVERLAY_WIDTH_DP] ?: preset.defaultWidthDp)
                .coerceIn(
                    HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
                    HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP,
                ),
            fpsOverlayHeightDp = (prefs[Keys.FPS_OVERLAY_HEIGHT_DP] ?: preset.defaultHeightDp)
                .coerceIn(
                    HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
                    HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP,
                ),
            fpsOverlayScale = (prefs[Keys.FPS_OVERLAY_SCALE] ?: 1.0f)
                .coerceIn(
                    HyperShieldSettingsState.MIN_OVERLAY_SCALE,
                    HyperShieldSettingsState.MAX_OVERLAY_SCALE,
                ),
            fpsOverlayOpacity = (prefs[Keys.FPS_OVERLAY_OPACITY] ?: 0.88f)
                .coerceIn(
                    HyperShieldSettingsState.MIN_OVERLAY_OPACITY,
                    HyperShieldSettingsState.MAX_OVERLAY_OPACITY,
                ),
            edgeHandleWidthDp = (prefs[Keys.EDGE_HANDLE_WIDTH_DP]
                ?: HyperShieldSettingsState.DEFAULT_EDGE_HANDLE_WIDTH_DP)
                .coerceIn(
                    HyperShieldSettingsState.MIN_EDGE_HANDLE_WIDTH_DP,
                    HyperShieldSettingsState.MAX_EDGE_HANDLE_WIDTH_DP,
                ),
            edgeHandleHeightDp = (prefs[Keys.EDGE_HANDLE_HEIGHT_DP]
                ?: HyperShieldSettingsState.DEFAULT_EDGE_HANDLE_HEIGHT_DP)
                .coerceIn(
                    HyperShieldSettingsState.MIN_EDGE_HANDLE_HEIGHT_DP,
                    HyperShieldSettingsState.MAX_EDGE_HANDLE_HEIGHT_DP,
                ),
            edgeHandleOpacity = (prefs[Keys.EDGE_HANDLE_OPACITY]
                ?: HyperShieldSettingsState.DEFAULT_EDGE_HANDLE_OPACITY)
                .coerceIn(
                    HyperShieldSettingsState.MIN_EDGE_HANDLE_OPACITY,
                    HyperShieldSettingsState.MAX_EDGE_HANDLE_OPACITY,
                ),
            lockHudPosition = prefs[Keys.LOCK_HUD_POSITION] ?: false,
            telemetryRefreshIntervalMs = if (storedRefreshMs in HyperShieldSettingsState.TELEMETRY_REFRESH_OPTIONS_MS) {
                storedRefreshMs
            } else {
                HyperShieldSettingsState.DEFAULT_TELEMETRY_REFRESH_MS
            },
            thermalAlertEnabled = prefs[Keys.THERMAL_ALERT_ENABLED] ?: false,
            thermalAlertThresholdC = if (storedThermalC in HyperShieldSettingsState.THERMAL_THRESHOLD_OPTIONS_C) {
                storedThermalC
            } else {
                HyperShieldSettingsState.DEFAULT_THERMAL_THRESHOLD_C
            },
            showLiveNetSpeed = prefs[Keys.SHOW_LIVE_NET_SPEED] ?: false,
            showLivePing = prefs[Keys.SHOW_LIVE_PING] ?: false,
            crosshairEnabled = prefs[Keys.CROSSHAIR_ENABLED] ?: false,
            crosshairStyle = CrosshairStyle.fromId(prefs[Keys.CROSSHAIR_STYLE]),
            crosshairColor = prefs[Keys.CROSSHAIR_COLOR] ?: HyperShieldSettingsState.DEFAULT_CROSSHAIR_COLOR,
            crosshairSizeDp = (prefs[Keys.CROSSHAIR_SIZE_DP]
                ?: HyperShieldSettingsState.DEFAULT_CROSSHAIR_SIZE_DP)
                .coerceIn(
                    HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
                    HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP,
                ),
            crosshairOpacity = (prefs[Keys.CROSSHAIR_OPACITY]
                ?: HyperShieldSettingsState.DEFAULT_CROSSHAIR_OPACITY)
                .coerceIn(
                    HyperShieldSettingsState.MIN_CROSSHAIR_OPACITY,
                    HyperShieldSettingsState.MAX_CROSSHAIR_OPACITY,
                ),
            crosshairOffsetX = (prefs[Keys.CROSSHAIR_OFFSET_X] ?: 0)
                .coerceIn(
                    -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                    HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                ),
            crosshairOffsetY = (prefs[Keys.CROSSHAIR_OFFSET_Y] ?: 0)
                .coerceIn(
                    -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                    HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                ),
            shizukuProMode = prefs[Keys.SHIZUKU_PRO_MODE] ?: false,
            smartChargeAlarmEnabled = prefs[Keys.SMART_CHARGE_ALARM_ENABLED] ?: false,
            smartChargeTargetPercent = if (storedChargeTarget in HyperShieldSettingsState.SMART_CHARGE_TARGET_OPTIONS) {
                storedChargeTarget
            } else {
                HyperShieldSettingsState.DEFAULT_SMART_CHARGE_TARGET_PERCENT
            },
            selectedGamePackages = prefs[Keys.SELECTED_GAME_PACKAGES] ?: emptySet(),
            autoFpsGamePackages = prefs[Keys.AUTO_FPS_GAME_PACKAGES] ?: emptySet(),
            lastSecurityScore = prefs[Keys.LAST_SECURITY_SCORE] ?: -1,
            lastScanTimestamp = prefs[Keys.LAST_SCAN_TIMESTAMP] ?: 0L,
            gameSessions = parseGameSessionsJson(prefs[Keys.GAME_SESSIONS_JSON]),
            customPrivateDns = prefs[Keys.CUSTOM_PRIVATE_DNS]?.trim().orEmpty(),
            liveChargingCapsuleEnabled = prefs[Keys.LIVE_CHARGING_CAPSULE_ENABLED] ?: true,
            capsuleCompactMode = CapsuleCompactMode.fromId(prefs[Keys.CAPSULE_COMPACT_MODE]),
            chargingGlowMode = ChargingGlowMode.fromId(prefs[Keys.CHARGING_GLOW_MODE]),
            chargingCapsuleWidthDp = (prefs[Keys.CHARGING_CAPSULE_WIDTH_DP]
                ?: HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_WIDTH_DP)
                .coerceIn(
                    HyperShieldSettingsState.MIN_CHARGING_CAPSULE_WIDTH_DP,
                    HyperShieldSettingsState.MAX_CHARGING_CAPSULE_WIDTH_DP,
                ),
            chargingCapsuleHeightDp = (prefs[Keys.CHARGING_CAPSULE_HEIGHT_DP]
                ?: HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_HEIGHT_DP)
                .coerceIn(
                    HyperShieldSettingsState.MIN_CHARGING_CAPSULE_HEIGHT_DP,
                    HyperShieldSettingsState.MAX_CHARGING_CAPSULE_HEIGHT_DP,
                ),
            chargingCapsuleTopOffsetDp = (prefs[Keys.CHARGING_CAPSULE_TOP_OFFSET_DP]
                ?: HyperShieldSettingsState.DEFAULT_CHARGING_CAPSULE_TOP_OFFSET_DP)
                .coerceIn(
                    HyperShieldSettingsState.MIN_CHARGING_CAPSULE_TOP_OFFSET_DP,
                    HyperShieldSettingsState.MAX_CHARGING_CAPSULE_TOP_OFFSET_DP,
                ),
            callBlockTarget = CallBlockTarget.fromId(prefs[Keys.CALL_BLOCK_TARGET]),
            autoBlockCallsInGames = prefs[Keys.AUTO_BLOCK_CALLS_IN_GAMES] ?: false,
            fallbackBlockUnknownSim = prefs[Keys.FALLBACK_BLOCK_UNKNOWN_SIM] ?: false,
            blockedCallCount = (prefs[Keys.BLOCKED_CALL_COUNT] ?: 0).coerceAtLeast(0),
            lastCallBlockerEvent = prefs[Keys.LAST_CALL_BLOCKER_EVENT].orEmpty(),
            shieldOrbMode = ShieldOrbMode.fromId(prefs[Keys.SHIELD_ORB_MODE]),
            shieldOrbGesture = ShieldOrbGesture.fromId(prefs[Keys.SHIELD_ORB_GESTURE]),
            shieldOrbSizeDp = (prefs[Keys.SHIELD_ORB_SIZE_DP]
                ?: HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SIZE_DP)
                .coerceIn(
                    HyperShieldSettingsState.MIN_SHIELD_ORB_SIZE_DP,
                    HyperShieldSettingsState.MAX_SHIELD_ORB_SIZE_DP,
                ),
            shieldOrbIdleOpacity = (prefs[Keys.SHIELD_ORB_IDLE_OPACITY]
                ?: HyperShieldSettingsState.DEFAULT_SHIELD_ORB_IDLE_OPACITY)
                .coerceIn(
                    HyperShieldSettingsState.MIN_SHIELD_ORB_IDLE_OPACITY,
                    HyperShieldSettingsState.MAX_SHIELD_ORB_IDLE_OPACITY,
                ),
            shieldOrbAutoTuck = prefs[Keys.SHIELD_ORB_AUTO_TUCK] ?: true,
            shieldOrbMoveAsideFullscreen = prefs[Keys.SHIELD_ORB_MOVE_ASIDE_FULLSCREEN] ?: true,
            shieldOrbHideOnLandscape = prefs[Keys.SHIELD_ORB_HIDE_ON_LANDSCAPE] ?: false,
            shieldOrbHiddenApps = prefs[Keys.SHIELD_ORB_HIDDEN_APPS] ?: emptySet(),
            closeOrbOnOutsideTap = prefs[Keys.CLOSE_ORB_ON_OUTSIDE_TAP] ?: false,
            shieldOrbAccent = ShieldOrbAccent.fromId(prefs[Keys.SHIELD_ORB_ACCENT]),
            shieldOrbSlots = parseShieldOrbSlotsJson(prefs[Keys.SHIELD_ORB_SLOTS_JSON]),
        )
    }

    suspend fun readSnapshot(): HyperShieldSettingsState = settingsFlow.first()

    suspend fun setFpsAlwaysShow(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.FPS_ALWAYS_SHOW] = enabled }
    }

    suspend fun setFpsAutoGamesOnly(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.FPS_AUTO_GAMES_ONLY] = enabled }
    }

    suspend fun setSidebarAlwaysShow(enabled: Boolean) {
        context.hyperShieldDataStore.edit {
            it[Keys.SIDEBAR_ALWAYS_SHOW] = enabled
            it[Keys.FPS_EDGE_SIDEBAR_ENABLED] = enabled || (it[Keys.SIDEBAR_AUTO_GAMES_ONLY] ?: false)
        }
    }

    suspend fun setSidebarAutoGamesOnly(enabled: Boolean) {
        context.hyperShieldDataStore.edit {
            it[Keys.SIDEBAR_AUTO_GAMES_ONLY] = enabled
            it[Keys.FPS_EDGE_SIDEBAR_ENABLED] = (it[Keys.SIDEBAR_ALWAYS_SHOW] ?: false) || enabled
        }
    }

    suspend fun setFpsOverlayPreset(preset: FpsOverlayPreset) {
        context.hyperShieldDataStore.edit {
            it[Keys.FPS_OVERLAY_PRESET] = preset.id
            it[Keys.FPS_OVERLAY_WIDTH_DP] = preset.defaultWidthDp
            it[Keys.FPS_OVERLAY_HEIGHT_DP] = preset.defaultHeightDp
        }
    }

    suspend fun setFpsOverlayWidthDp(widthDp: Int) {
        context.hyperShieldDataStore.edit {
            it[Keys.FPS_OVERLAY_WIDTH_DP] = widthDp.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_WIDTH_DP,
                HyperShieldSettingsState.MAX_OVERLAY_WIDTH_DP,
            )
        }
    }

    suspend fun setFpsOverlayHeightDp(heightDp: Int) {
        context.hyperShieldDataStore.edit {
            it[Keys.FPS_OVERLAY_HEIGHT_DP] = heightDp.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_HEIGHT_DP,
                HyperShieldSettingsState.MAX_OVERLAY_HEIGHT_DP,
            )
        }
    }

    suspend fun setFpsOverlayScale(scale: Float) {
        context.hyperShieldDataStore.edit {
            it[Keys.FPS_OVERLAY_SCALE] = scale.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_SCALE,
                HyperShieldSettingsState.MAX_OVERLAY_SCALE,
            )
        }
    }

    suspend fun setFpsOverlayOpacity(opacity: Float) {
        context.hyperShieldDataStore.edit {
            it[Keys.FPS_OVERLAY_OPACITY] = opacity.coerceIn(
                HyperShieldSettingsState.MIN_OVERLAY_OPACITY,
                HyperShieldSettingsState.MAX_OVERLAY_OPACITY,
            )
        }
    }

    suspend fun setEdgeHandleWidthDp(widthDp: Int) {
        context.hyperShieldDataStore.edit {
            it[Keys.EDGE_HANDLE_WIDTH_DP] = widthDp.coerceIn(
                HyperShieldSettingsState.MIN_EDGE_HANDLE_WIDTH_DP,
                HyperShieldSettingsState.MAX_EDGE_HANDLE_WIDTH_DP,
            )
        }
    }

    suspend fun setEdgeHandleHeightDp(heightDp: Int) {
        context.hyperShieldDataStore.edit {
            it[Keys.EDGE_HANDLE_HEIGHT_DP] = heightDp.coerceIn(
                HyperShieldSettingsState.MIN_EDGE_HANDLE_HEIGHT_DP,
                HyperShieldSettingsState.MAX_EDGE_HANDLE_HEIGHT_DP,
            )
        }
    }

    suspend fun setEdgeHandleOpacity(opacity: Float) {
        context.hyperShieldDataStore.edit {
            it[Keys.EDGE_HANDLE_OPACITY] = opacity.coerceIn(
                HyperShieldSettingsState.MIN_EDGE_HANDLE_OPACITY,
                HyperShieldSettingsState.MAX_EDGE_HANDLE_OPACITY,
            )
        }
    }

    suspend fun setLockHudPosition(locked: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.LOCK_HUD_POSITION] = locked }
    }

    suspend fun setTelemetryRefreshIntervalMs(intervalMs: Long) {
        val valid = if (intervalMs in HyperShieldSettingsState.TELEMETRY_REFRESH_OPTIONS_MS) {
            intervalMs
        } else {
            HyperShieldSettingsState.DEFAULT_TELEMETRY_REFRESH_MS
        }
        context.hyperShieldDataStore.edit { it[Keys.TELEMETRY_REFRESH_INTERVAL_MS] = valid }
    }

    suspend fun setThermalAlertEnabled(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.THERMAL_ALERT_ENABLED] = enabled }
    }

    suspend fun setThermalAlertThresholdC(thresholdC: Int) {
        val valid = if (thresholdC in HyperShieldSettingsState.THERMAL_THRESHOLD_OPTIONS_C) {
            thresholdC
        } else {
            HyperShieldSettingsState.DEFAULT_THERMAL_THRESHOLD_C
        }
        context.hyperShieldDataStore.edit { it[Keys.THERMAL_ALERT_THRESHOLD_C] = valid }
    }

    suspend fun setShowLiveNetSpeed(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.SHOW_LIVE_NET_SPEED] = enabled }
    }

    suspend fun setShowLivePing(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.SHOW_LIVE_PING] = enabled }
    }

    suspend fun setCrosshairEnabled(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.CROSSHAIR_ENABLED] = enabled }
    }

    suspend fun setCrosshairStyle(style: CrosshairStyle) {
        context.hyperShieldDataStore.edit { it[Keys.CROSSHAIR_STYLE] = style.id }
    }

    suspend fun setCrosshairColor(colorInt: Int) {
        context.hyperShieldDataStore.edit { it[Keys.CROSSHAIR_COLOR] = colorInt }
    }

    suspend fun setCrosshairSizeDp(sizeDp: Int) {
        context.hyperShieldDataStore.edit {
            it[Keys.CROSSHAIR_SIZE_DP] = sizeDp.coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_SIZE_DP,
                HyperShieldSettingsState.MAX_CROSSHAIR_SIZE_DP,
            )
        }
    }

    suspend fun setCrosshairOpacity(opacity: Float) {
        context.hyperShieldDataStore.edit {
            it[Keys.CROSSHAIR_OPACITY] = opacity.coerceIn(
                HyperShieldSettingsState.MIN_CROSSHAIR_OPACITY,
                HyperShieldSettingsState.MAX_CROSSHAIR_OPACITY,
            )
        }
    }

    suspend fun setCrosshairOffset(offsetX: Int, offsetY: Int) {
        context.hyperShieldDataStore.edit {
            it[Keys.CROSSHAIR_OFFSET_X] = offsetX.coerceIn(
                -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            )
            it[Keys.CROSSHAIR_OFFSET_Y] = offsetY.coerceIn(
                -HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
                HyperShieldSettingsState.MAX_CROSSHAIR_OFFSET_PX,
            )
        }
    }

    suspend fun setShizukuProMode(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.SHIZUKU_PRO_MODE] = enabled }
    }

    suspend fun setSmartChargeAlarmEnabled(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.SMART_CHARGE_ALARM_ENABLED] = enabled }
    }

    suspend fun setSmartChargeTargetPercent(targetPercent: Int) {
        val valid = if (targetPercent in HyperShieldSettingsState.SMART_CHARGE_TARGET_OPTIONS) {
            targetPercent
        } else {
            HyperShieldSettingsState.DEFAULT_SMART_CHARGE_TARGET_PERCENT
        }
        context.hyperShieldDataStore.edit { it[Keys.SMART_CHARGE_TARGET_PERCENT] = valid }
    }

    suspend fun addSelectedGame(packageName: String) {
        context.hyperShieldDataStore.edit { prefs ->
            val currentGames = prefs[Keys.SELECTED_GAME_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            currentGames.add(packageName)
            prefs[Keys.SELECTED_GAME_PACKAGES] = currentGames

            val currentAuto = prefs[Keys.AUTO_FPS_GAME_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            currentAuto.add(packageName)
            prefs[Keys.AUTO_FPS_GAME_PACKAGES] = currentAuto
        }
    }

    suspend fun removeSelectedGame(packageName: String) {
        context.hyperShieldDataStore.edit { prefs ->
            val currentGames = prefs[Keys.SELECTED_GAME_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            currentGames.remove(packageName)
            prefs[Keys.SELECTED_GAME_PACKAGES] = currentGames

            val currentAuto = prefs[Keys.AUTO_FPS_GAME_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            currentAuto.remove(packageName)
            prefs[Keys.AUTO_FPS_GAME_PACKAGES] = currentAuto
        }
    }

    suspend fun toggleAutoFpsForGame(packageName: String, enabled: Boolean) {
        context.hyperShieldDataStore.edit { prefs ->
            val currentAuto = prefs[Keys.AUTO_FPS_GAME_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (enabled) currentAuto.add(packageName) else currentAuto.remove(packageName)
            prefs[Keys.AUTO_FPS_GAME_PACKAGES] = currentAuto
        }
    }

    suspend fun saveScanResult(score: Int, timestamp: Long) {
        context.hyperShieldDataStore.edit {
            it[Keys.LAST_SECURITY_SCORE] = score
            it[Keys.LAST_SCAN_TIMESTAMP] = timestamp
        }
    }

    suspend fun saveGameSession(record: GameSessionRecord) {
        context.hyperShieldDataStore.edit { prefs ->
            val existing = parseGameSessionsJson(prefs[Keys.GAME_SESSIONS_JSON])
            val updated = buildList {
                add(record)
                existing.forEach { item ->
                    if (item.id != record.id && size < HyperShieldSettingsState.MAX_SAVED_GAME_SESSIONS) {
                        add(item)
                    }
                }
            }
            prefs[Keys.GAME_SESSIONS_JSON] = serializeGameSessionsJson(updated)
        }
    }

    suspend fun clearGameSessions() {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.GAME_SESSIONS_JSON] = "[]"
        }
    }

    suspend fun setCustomPrivateDns(hostname: String) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_PRIVATE_DNS] = hostname.trim()
        }
    }

    suspend fun setLiveChargingCapsuleEnabled(enabled: Boolean) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.LIVE_CHARGING_CAPSULE_ENABLED] = enabled
        }
    }

    suspend fun setCapsuleCompactMode(mode: CapsuleCompactMode) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.CAPSULE_COMPACT_MODE] = mode.id
        }
    }

    suspend fun setChargingGlowMode(mode: ChargingGlowMode) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.CHARGING_GLOW_MODE] = mode.id
        }
    }

    suspend fun setChargingCapsuleWidthDp(widthDp: Int) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.CHARGING_CAPSULE_WIDTH_DP] = widthDp.coerceIn(
                HyperShieldSettingsState.MIN_CHARGING_CAPSULE_WIDTH_DP,
                HyperShieldSettingsState.MAX_CHARGING_CAPSULE_WIDTH_DP,
            )
        }
    }

    suspend fun setChargingCapsuleHeightDp(heightDp: Int) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.CHARGING_CAPSULE_HEIGHT_DP] = heightDp.coerceIn(
                HyperShieldSettingsState.MIN_CHARGING_CAPSULE_HEIGHT_DP,
                HyperShieldSettingsState.MAX_CHARGING_CAPSULE_HEIGHT_DP,
            )
        }
    }

    suspend fun setChargingCapsuleTopOffsetDp(topOffsetDp: Int) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.CHARGING_CAPSULE_TOP_OFFSET_DP] = topOffsetDp.coerceIn(
                HyperShieldSettingsState.MIN_CHARGING_CAPSULE_TOP_OFFSET_DP,
                HyperShieldSettingsState.MAX_CHARGING_CAPSULE_TOP_OFFSET_DP,
            )
        }
    }

    suspend fun setCallBlockTarget(target: CallBlockTarget) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.CALL_BLOCK_TARGET] = target.id
        }
    }

    suspend fun setAutoBlockCallsInGames(enabled: Boolean) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.AUTO_BLOCK_CALLS_IN_GAMES] = enabled
        }
    }

    suspend fun setFallbackBlockUnknownSim(enabled: Boolean) {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.FALLBACK_BLOCK_UNKNOWN_SIM] = enabled
        }
    }

    suspend fun incrementBlockedCallCount(): Int {
        var nextCount = 0
        context.hyperShieldDataStore.edit { prefs ->
            nextCount = ((prefs[Keys.BLOCKED_CALL_COUNT] ?: 0).coerceAtLeast(0)) + 1
            prefs[Keys.BLOCKED_CALL_COUNT] = nextCount
        }
        return nextCount
    }

    suspend fun resetBlockedCallCount() {
        context.hyperShieldDataStore.edit { prefs ->
            prefs[Keys.BLOCKED_CALL_COUNT] = 0
            prefs[Keys.LAST_CALL_BLOCKER_EVENT] = ""
        }
    }

    suspend fun recordCallBlockerDecision(event: String, incrementBlocked: Boolean) {
        context.hyperShieldDataStore.edit { prefs ->
            if (incrementBlocked) {
                val nextCount = ((prefs[Keys.BLOCKED_CALL_COUNT] ?: 0).coerceAtLeast(0)) + 1
                prefs[Keys.BLOCKED_CALL_COUNT] = nextCount
            }
            prefs[Keys.LAST_CALL_BLOCKER_EVENT] = event
        }
    }

    suspend fun setShieldOrbMode(mode: ShieldOrbMode) {
        context.hyperShieldDataStore.edit { it[Keys.SHIELD_ORB_MODE] = mode.id }
    }

    suspend fun setShieldOrbSizeDp(sizeDp: Int) {
        context.hyperShieldDataStore.edit {
            it[Keys.SHIELD_ORB_SIZE_DP] = sizeDp.coerceIn(
                HyperShieldSettingsState.MIN_SHIELD_ORB_SIZE_DP,
                HyperShieldSettingsState.MAX_SHIELD_ORB_SIZE_DP,
            )
        }
    }

    suspend fun setShieldOrbIdleOpacity(opacity: Float) {
        context.hyperShieldDataStore.edit {
            it[Keys.SHIELD_ORB_IDLE_OPACITY] = opacity.coerceIn(
                HyperShieldSettingsState.MIN_SHIELD_ORB_IDLE_OPACITY,
                HyperShieldSettingsState.MAX_SHIELD_ORB_IDLE_OPACITY,
            )
        }
    }

    suspend fun setShieldOrbAutoTuck(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.SHIELD_ORB_AUTO_TUCK] = enabled }
    }

    suspend fun setShieldOrbAccent(accent: ShieldOrbAccent) {
        context.hyperShieldDataStore.edit { it[Keys.SHIELD_ORB_ACCENT] = accent.id }
    }

    suspend fun setShieldOrbGesture(gesture: ShieldOrbGesture) {
        context.hyperShieldDataStore.edit { it[Keys.SHIELD_ORB_GESTURE] = gesture.id }
    }

    suspend fun setShieldOrbMoveAsideFullscreen(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.SHIELD_ORB_MOVE_ASIDE_FULLSCREEN] = enabled }
    }

    suspend fun setShieldOrbHideOnLandscape(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.SHIELD_ORB_HIDE_ON_LANDSCAPE] = enabled }
    }

    suspend fun setShieldOrbHiddenApps(packages: Set<String>) {
        context.hyperShieldDataStore.edit { it[Keys.SHIELD_ORB_HIDDEN_APPS] = packages }
    }

    suspend fun setCloseOrbOnOutsideTap(enabled: Boolean) {
        context.hyperShieldDataStore.edit { it[Keys.CLOSE_ORB_ON_OUTSIDE_TAP] = enabled }
    }

    suspend fun setShieldOrbSlots(slots: List<ShieldOrbSlot>) {
        val normalized = normalizeShieldOrbSlots(slots)
        context.hyperShieldDataStore.edit {
            it[Keys.SHIELD_ORB_SLOTS_JSON] = serializeShieldOrbSlotsJson(normalized)
        }
    }

    suspend fun resetShieldOrbDefaults() {
        context.hyperShieldDataStore.edit {
            it[Keys.SHIELD_ORB_MODE] = ShieldOrbMode.QUICK.id
            it[Keys.SHIELD_ORB_GESTURE] = ShieldOrbGesture.TAP.id
            it[Keys.SHIELD_ORB_SIZE_DP] = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SIZE_DP
            it[Keys.SHIELD_ORB_IDLE_OPACITY] = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_IDLE_OPACITY
            it[Keys.SHIELD_ORB_AUTO_TUCK] = true
            it[Keys.SHIELD_ORB_MOVE_ASIDE_FULLSCREEN] = true
            it[Keys.SHIELD_ORB_HIDE_ON_LANDSCAPE] = false
            it[Keys.SHIELD_ORB_HIDDEN_APPS] = emptySet()
            it[Keys.CLOSE_ORB_ON_OUTSIDE_TAP] = false
            it[Keys.SHIELD_ORB_ACCENT] = ShieldOrbAccent.PURE_WHITE.id
            it[Keys.SHIELD_ORB_SLOTS_JSON] = serializeShieldOrbSlotsJson(
                HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS,
            )
        }
    }

    companion object {
        fun normalizeShieldOrbSlots(raw: List<ShieldOrbSlot>): List<ShieldOrbSlot> {
            val defaults = HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS
            return List(HyperShieldSettingsState.SHIELD_ORB_SLOT_COUNT) { index ->
                raw.getOrNull(index) ?: defaults[index]
            }
        }

        fun serializeShieldOrbSlotsJson(slots: List<ShieldOrbSlot>): String {
            val normalized = normalizeShieldOrbSlots(slots)
            val array = JSONArray()
            normalized.forEach { slot ->
                val obj = JSONObject().apply {
                    put("type", slot.type.id)
                    if (slot.appPackage.isNotBlank()) {
                        put("pkg", slot.appPackage.trim())
                    }
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun parseShieldOrbSlotsJson(raw: String?): List<ShieldOrbSlot> {
            if (raw.isNullOrBlank()) return HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS
            return try {
                val array = JSONArray(raw)
                val parsed = ArrayList<ShieldOrbSlot>(HyperShieldSettingsState.SHIELD_ORB_SLOT_COUNT)
                for (i in 0 until array.length().coerceAtMost(HyperShieldSettingsState.SHIELD_ORB_SLOT_COUNT)) {
                    val obj = array.optJSONObject(i)
                    if (obj == null) {
                        parsed.add(HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS[i])
                        continue
                    }
                    val type = ShieldOrbActionType.fromId(obj.optString("type", "HOME"))
                    val pkg = obj.optString("pkg", "").trim()
                    if (type == ShieldOrbActionType.APP && pkg.isEmpty()) {
                        parsed.add(HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS[i])
                    } else {
                        parsed.add(ShieldOrbSlot(type = type, appPackage = pkg))
                    }
                }
                normalizeShieldOrbSlots(parsed)
            } catch (_: Exception) {
                HyperShieldSettingsState.DEFAULT_SHIELD_ORB_SLOTS
            }
        }

        private fun parseGameSessionsJson(raw: String?): List<GameSessionRecord> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(raw)
                val list = ArrayList<GameSessionRecord>(array.length())
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val pkg = obj.optString("packageName", "").trim()
                    if (pkg.isEmpty()) continue
                    val samplesArray = obj.optJSONArray("fpsSamples")
                    val samples = ArrayList<Int>(samplesArray?.length() ?: 0)
                    if (samplesArray != null) {
                        for (j in 0 until samplesArray.length()) {
                            samples.add(samplesArray.optInt(j, 0).coerceAtLeast(0))
                        }
                    }
                    val startMs = obj.optLong("startTimeMs", 0L)
                    list.add(
                        GameSessionRecord(
                            id = obj.optString("id", "${startMs}_$pkg").ifBlank { "${startMs}_$pkg" },
                            packageName = pkg,
                            appLabel = obj.optString("appLabel", pkg.substringAfterLast('.'))
                                .ifBlank { pkg.substringAfterLast('.') },
                            startTimeMs = startMs,
                            durationSec = obj.optInt("durationSec", 0).coerceAtLeast(0),
                            avgFps = obj.optInt("avgFps", 0).coerceAtLeast(0),
                            minFps = obj.optInt("minFps", 0).coerceAtLeast(0),
                            maxFps = obj.optInt("maxFps", 0).coerceAtLeast(0),
                            peakTempC = obj.optDouble("peakTempC", 0.0).toFloat().coerceAtLeast(0f),
                            fpsSamples = samples.take(HyperShieldSettingsState.MAX_SESSION_GRAPH_POINTS),
                        ),
                    )
                }
                list.take(HyperShieldSettingsState.MAX_SAVED_GAME_SESSIONS)
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeGameSessionsJson(records: List<GameSessionRecord>): String {
            val array = JSONArray()
            records.take(HyperShieldSettingsState.MAX_SAVED_GAME_SESSIONS).forEach { record ->
                val samplesArray = JSONArray()
                record.fpsSamples.take(HyperShieldSettingsState.MAX_SESSION_GRAPH_POINTS).forEach { fps ->
                    samplesArray.put(fps.coerceAtLeast(0))
                }
                val obj = JSONObject().apply {
                    put("id", record.id)
                    put("packageName", record.packageName)
                    put("appLabel", record.appLabel)
                    put("startTimeMs", record.startTimeMs)
                    put("durationSec", record.durationSec)
                    put("avgFps", record.avgFps)
                    put("minFps", record.minFps)
                    put("maxFps", record.maxFps)
                    put("peakTempC", record.peakTempC.toDouble())
                    put("fpsSamples", samplesArray)
                }
                array.put(obj)
            }
            return array.toString()
        }
    }
}
