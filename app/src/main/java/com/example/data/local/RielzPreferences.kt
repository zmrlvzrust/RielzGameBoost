package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.arielDataStore by preferencesDataStore(name = "ariel_prefs")

data class RielzPrefsState(
    val edgeSidebarEnabled: Boolean = true,
    val sidebarOnRight: Boolean = true,
    val sidebarAlpha: Float = 0.92f,
    val crosshairEnabled: Boolean = false,
    val crosshairColorHex: String = "#38BDF8",
    val crosshairSizeDp: Int = 18,
    val thermalGuardThresholdC: Float = 43.0f,
    val chargingHeatGuardEnabled: Boolean = true,
    val superLowRamThresholdPct: Int = 82,
    val autoDetectGameEnabled: Boolean = true,
    val autoExitSeconds: Int = 6,
    val oledAntiBurnInEnabled: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
    val dismissedUpdateTag: String = "",
    val quickShellHistoryRaw: String = "",
    val inGameRamGuardMode: String = InGameRamGuardMode.LIGHT_KILL_ALL
)

object InGameRamGuardMode {
    const val LIGHT_KILL_ALL = "LIGHT_KILL_ALL"
    const val SNIPER_TOP3 = "SNIPER_TOP3"
    const val MANUAL_ONLY = "MANUAL_ONLY"
    val validModes = setOf(LIGHT_KILL_ALL, SNIPER_TOP3, MANUAL_ONLY)
}

class RielzPreferences(private val context: Context) {

    private object Keys {
        val EDGE_SIDEBAR = booleanPreferencesKey("edge_sidebar_enabled")
        val SIDEBAR_RIGHT = booleanPreferencesKey("sidebar_on_right")
        val SIDEBAR_ALPHA = floatPreferencesKey("sidebar_alpha")
        val CROSSHAIR_ENABLED = booleanPreferencesKey("crosshair_enabled")
        val CROSSHAIR_COLOR = stringPreferencesKey("crosshair_color_hex")
        val CROSSHAIR_SIZE = intPreferencesKey("crosshair_size_dp")
        val THERMAL_THRESHOLD = floatPreferencesKey("thermal_guard_threshold_c")
        val CHARGING_HEAT_GUARD = booleanPreferencesKey("charging_heat_guard")
        val LOW_RAM_THRESHOLD = intPreferencesKey("super_low_ram_threshold_pct")
        val AUTO_DETECT_GAME = booleanPreferencesKey("auto_detect_game_enabled")
        val AUTO_EXIT_SECONDS = intPreferencesKey("auto_exit_seconds")
        val OLED_ANTI_BURN_IN = booleanPreferencesKey("oled_anti_burn_in")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check_ms")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
        val QUICKSHELL_HISTORY = stringPreferencesKey("quickshell_history_raw")
        val IN_GAME_RAM_GUARD_MODE = stringPreferencesKey("in_game_ram_guard_mode")
    }

    val prefsFlow: Flow<RielzPrefsState> = context.arielDataStore.data.map { p ->
        val rawGuardMode = p[Keys.IN_GAME_RAM_GUARD_MODE] ?: InGameRamGuardMode.LIGHT_KILL_ALL
        RielzPrefsState(
            edgeSidebarEnabled = p[Keys.EDGE_SIDEBAR] ?: true,
            sidebarOnRight = p[Keys.SIDEBAR_RIGHT] ?: true,
            sidebarAlpha = p[Keys.SIDEBAR_ALPHA] ?: 0.92f,
            crosshairEnabled = p[Keys.CROSSHAIR_ENABLED] ?: false,
            crosshairColorHex = p[Keys.CROSSHAIR_COLOR] ?: "#38BDF8",
            crosshairSizeDp = p[Keys.CROSSHAIR_SIZE] ?: 18,
            thermalGuardThresholdC = p[Keys.THERMAL_THRESHOLD] ?: 43.0f,
            chargingHeatGuardEnabled = p[Keys.CHARGING_HEAT_GUARD] ?: true,
            superLowRamThresholdPct = p[Keys.LOW_RAM_THRESHOLD] ?: 82,
            autoDetectGameEnabled = p[Keys.AUTO_DETECT_GAME] ?: true,
            autoExitSeconds = p[Keys.AUTO_EXIT_SECONDS] ?: 6,
            oledAntiBurnInEnabled = p[Keys.OLED_ANTI_BURN_IN] ?: true,
            lastUpdateCheckMs = p[Keys.LAST_UPDATE_CHECK] ?: 0L,
            dismissedUpdateTag = p[Keys.DISMISSED_UPDATE_TAG] ?: "",
            quickShellHistoryRaw = p[Keys.QUICKSHELL_HISTORY] ?: "",
            inGameRamGuardMode = if (rawGuardMode in InGameRamGuardMode.validModes) rawGuardMode else InGameRamGuardMode.LIGHT_KILL_ALL
        )
    }

    suspend fun setEdgeSidebarEnabled(value: Boolean) {
        context.arielDataStore.edit { it[Keys.EDGE_SIDEBAR] = value }
    }

    suspend fun setSidebarOnRight(value: Boolean) {
        context.arielDataStore.edit { it[Keys.SIDEBAR_RIGHT] = value }
    }

    suspend fun setSidebarAlpha(value: Float) {
        context.arielDataStore.edit { it[Keys.SIDEBAR_ALPHA] = value.coerceIn(0.6f, 1.0f) }
    }

    suspend fun setCrosshairEnabled(value: Boolean) {
        context.arielDataStore.edit { it[Keys.CROSSHAIR_ENABLED] = value }
    }

    suspend fun setCrosshairColor(hex: String) {
        context.arielDataStore.edit { it[Keys.CROSSHAIR_COLOR] = hex }
    }

    suspend fun setCrosshairSize(sizeDp: Int) {
        context.arielDataStore.edit { it[Keys.CROSSHAIR_SIZE] = sizeDp.coerceIn(10, 36) }
    }

    suspend fun setThermalThresholdC(tempC: Float) {
        context.arielDataStore.edit { it[Keys.THERMAL_THRESHOLD] = tempC.coerceIn(36f, 48f) }
    }

    suspend fun setChargingHeatGuard(enabled: Boolean) {
        context.arielDataStore.edit { it[Keys.CHARGING_HEAT_GUARD] = enabled }
    }

    suspend fun setSuperLowRamThreshold(pct: Int) {
        context.arielDataStore.edit { it[Keys.LOW_RAM_THRESHOLD] = pct.coerceIn(65, 92) }
    }

    suspend fun setAutoDetectGame(enabled: Boolean) {
        context.arielDataStore.edit { it[Keys.AUTO_DETECT_GAME] = enabled }
    }

    suspend fun setAutoExitSeconds(seconds: Int) {
        context.arielDataStore.edit { it[Keys.AUTO_EXIT_SECONDS] = seconds.coerceIn(3, 20) }
    }

    suspend fun setOledAntiBurnIn(enabled: Boolean) {
        context.arielDataStore.edit { it[Keys.OLED_ANTI_BURN_IN] = enabled }
    }

    suspend fun setLastUpdateCheck(timeMs: Long) {
        context.arielDataStore.edit { it[Keys.LAST_UPDATE_CHECK] = timeMs }
    }

    suspend fun setDismissedUpdateTag(tag: String) {
        context.arielDataStore.edit { it[Keys.DISMISSED_UPDATE_TAG] = tag }
    }

    suspend fun saveQuickShellHistory(commands: List<String>, maxItems: Int) {
        val capped = commands.takeLast(maxItems).joinToString("\u001F")
        context.arielDataStore.edit { it[Keys.QUICKSHELL_HISTORY] = capped }
    }

    suspend fun setInGameRamGuardMode(mode: String) {
        val safeMode = if (mode in InGameRamGuardMode.validModes) mode else InGameRamGuardMode.LIGHT_KILL_ALL
        context.arielDataStore.edit { it[Keys.IN_GAME_RAM_GUARD_MODE] = safeMode }
    }
}
