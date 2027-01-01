package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "yolmedya_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITE_IDS = stringSetPreferencesKey("favorite_channel_ids")
        val DARK_MODE = booleanPreferencesKey("dark_mode_enabled")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val LAST_CHANNEL_ID = stringPreferencesKey("last_channel_id")
        val COCKPIT_THEME = stringPreferencesKey("cockpit_theme_mode")
        val COCKPIT_LAYOUT = stringPreferencesKey("cockpit_layout_style")
        val LIVE_ANIMATIONS = booleanPreferencesKey("live_background_animations")
        val BREAK_REMINDERS_ENABLED = booleanPreferencesKey("break_reminders_enabled")
        val BREAK_INTERVAL_MINUTES = intPreferencesKey("break_interval_minutes")
        val COMPLETED_BREAKS = intPreferencesKey("completed_breaks_count")
        val MAP_3D_ENABLED = booleanPreferencesKey("map_3d_enabled")
        val APP_ICON = stringPreferencesKey("app_icon_option")
        val MAP_DISPLAY_MODE = stringPreferencesKey("map_display_mode")
        val MAP_PALETTE_MODE = stringPreferencesKey("map_palette_mode")
        val HOME_SHOW_SPEED = booleanPreferencesKey("home_show_speed")
        val HOME_SHOW_POWER_BARS = booleanPreferencesKey("home_show_power_bars")
        val HOME_SHOW_GEAR = booleanPreferencesKey("home_show_gear")
        val HOME_SHOW_SEARCH = booleanPreferencesKey("home_show_search")
        val HOME_SHOW_MAP_TOOLS = booleanPreferencesKey("home_show_map_tools")
        val HOME_SHOW_WEATHER = booleanPreferencesKey("home_show_weather")
        val HOME_SHOW_DOCK = booleanPreferencesKey("home_show_dock")
        val HOME_SHOW_STATUS = booleanPreferencesKey("home_show_status")
        val HOME_CUSTOM_TITLE = stringPreferencesKey("home_custom_title")
        val HOME_ACCENT_HEX = stringPreferencesKey("home_accent_hex")
        val HOME_DOCK_ORDER = stringPreferencesKey("home_dock_order")
        val HOME_HIDDEN_SHORTCUTS = stringPreferencesKey("home_hidden_shortcuts")
    }

    val favoriteIds: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.FAVORITE_IDS] ?: setOf("radio_powerturk", "radio_kral_pop", "tv_trt1", "tv_ntv")
    }

    val isDarkMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_MODE] ?: true
    }

    val orientationMode: Flow<OrientationMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.ORIENTATION_MODE] ?: OrientationMode.AUTO.name
        runCatching { OrientationMode.valueOf(raw) }.getOrDefault(OrientationMode.AUTO)
    }

    val lastChannelId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_CHANNEL_ID]
    }

    val cockpitThemeMode: Flow<CockpitThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.COCKPIT_THEME] ?: CockpitThemeMode.FIREPLACE.name
        runCatching { CockpitThemeMode.valueOf(raw) }.getOrDefault(CockpitThemeMode.FIREPLACE)
    }

    val cockpitLayoutStyle: Flow<CockpitLayoutStyle> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.COCKPIT_LAYOUT] ?: CockpitLayoutStyle.MINI_SATELLITE.name
        runCatching { CockpitLayoutStyle.valueOf(raw) }.getOrDefault(CockpitLayoutStyle.MINI_SATELLITE)
    }

    val liveAnimationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.LIVE_ANIMATIONS] ?: true
    }

    val breakRemindersEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.BREAK_REMINDERS_ENABLED] ?: true
    }

    val breakIntervalMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.BREAK_INTERVAL_MINUTES] ?: 90
    }

    val completedBreaksCount: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.COMPLETED_BREAKS] ?: 0
    }

    val map3dEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.MAP_3D_ENABLED] ?: true
    }

    val appIconOption: Flow<AppIconOption> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.APP_ICON] ?: AppIconOption.CLASSIC_BLUE.name
        runCatching { AppIconOption.valueOf(raw) }.getOrDefault(AppIconOption.CLASSIC_BLUE)
    }

    val mapDisplayMode: Flow<MapDisplayMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.MAP_DISPLAY_MODE]
        if (raw != null) {
            runCatching { MapDisplayMode.valueOf(raw) }.getOrDefault(MapDisplayMode.THREE_D)
        } else if (prefs[Keys.MAP_3D_ENABLED] == false) {
            MapDisplayMode.TWO_D
        } else {
            MapDisplayMode.THREE_D
        }
    }

    val mapPaletteMode: Flow<MapPaletteMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.MAP_PALETTE_MODE] ?: MapPaletteMode.AUTO.name
        runCatching { MapPaletteMode.valueOf(raw) }.getOrDefault(MapPaletteMode.AUTO)
    }

    val homeCustomization: Flow<HomeCustomization> = context.dataStore.data.map { prefs ->
        val accentRaw = prefs[Keys.HOME_ACCENT_HEX]
        HomeCustomization(
            showSpeedometer = prefs[Keys.HOME_SHOW_SPEED] ?: true,
            showPowerBars = prefs[Keys.HOME_SHOW_POWER_BARS] ?: true,
            showGearBadge = prefs[Keys.HOME_SHOW_GEAR] ?: true,
            showSearchPill = prefs[Keys.HOME_SHOW_SEARCH] ?: true,
            showMapTools = prefs[Keys.HOME_SHOW_MAP_TOOLS] ?: true,
            showWeatherPills = prefs[Keys.HOME_SHOW_WEATHER] ?: true,
            showBottomDockBar = prefs[Keys.HOME_SHOW_DOCK] ?: true,
            showStatusLine = prefs[Keys.HOME_SHOW_STATUS] ?: true,
            customTitle = prefs[Keys.HOME_CUSTOM_TITLE].orEmpty(),
            accentOverrideHex = accentRaw?.toLongOrNull(),
            dockOrder = HomeCustomization.decodeOrder(prefs[Keys.HOME_DOCK_ORDER]),
            hiddenShortcuts = HomeCustomization.decodeHidden(prefs[Keys.HOME_HIDDEN_SHORTCUTS]),
        )
    }

    suspend fun toggleFavorite(channelId: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITE_IDS] ?: setOf("radio_powerturk", "radio_kral_pop", "tv_trt1", "tv_ntv")).toMutableSet()
            if (!current.add(channelId)) {
                current.remove(channelId)
            }
            prefs[Keys.FAVORITE_IDS] = current
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }

    suspend fun setOrientationMode(mode: OrientationMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ORIENTATION_MODE] = mode.name
        }
    }

    suspend fun setLastChannelId(channelId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_CHANNEL_ID] = channelId
        }
    }

    suspend fun setCockpitThemeMode(mode: CockpitThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.COCKPIT_THEME] = mode.name
        }
    }

    suspend fun setCockpitLayoutStyle(style: CockpitLayoutStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.COCKPIT_LAYOUT] = style.name
        }
    }

    suspend fun setLiveAnimationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LIVE_ANIMATIONS] = enabled
        }
    }

    suspend fun setBreakRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BREAK_REMINDERS_ENABLED] = enabled
        }
    }

    suspend fun setBreakIntervalMinutes(minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BREAK_INTERVAL_MINUTES] = minutes.coerceIn(15, 180)
        }
    }

    suspend fun incrementCompletedBreaks() {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.COMPLETED_BREAKS] ?: 0
            prefs[Keys.COMPLETED_BREAKS] = current + 1
        }
    }

    suspend fun setMap3dEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MAP_3D_ENABLED] = enabled
        }
    }

    suspend fun setAppIconOption(option: AppIconOption) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_ICON] = option.name
        }
    }

    suspend fun setMapDisplayMode(mode: MapDisplayMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MAP_DISPLAY_MODE] = mode.name
            prefs[Keys.MAP_3D_ENABLED] = mode == MapDisplayMode.THREE_D
        }
    }

    suspend fun setMapPaletteMode(mode: MapPaletteMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MAP_PALETTE_MODE] = mode.name
        }
    }

    suspend fun setHomeCustomization(custom: HomeCustomization) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HOME_SHOW_SPEED] = custom.showSpeedometer
            prefs[Keys.HOME_SHOW_POWER_BARS] = custom.showPowerBars
            prefs[Keys.HOME_SHOW_GEAR] = custom.showGearBadge
            prefs[Keys.HOME_SHOW_SEARCH] = custom.showSearchPill
            prefs[Keys.HOME_SHOW_MAP_TOOLS] = custom.showMapTools
            prefs[Keys.HOME_SHOW_WEATHER] = custom.showWeatherPills
            prefs[Keys.HOME_SHOW_DOCK] = custom.showBottomDockBar
            prefs[Keys.HOME_SHOW_STATUS] = custom.showStatusLine
            prefs[Keys.HOME_CUSTOM_TITLE] = custom.customTitle.take(28)
            val hex = custom.accentOverrideHex
            if (hex == null) prefs.remove(Keys.HOME_ACCENT_HEX)
            else prefs[Keys.HOME_ACCENT_HEX] = hex.toString()
            prefs[Keys.HOME_DOCK_ORDER] = HomeCustomization.encodeOrder(custom.dockOrder)
            prefs[Keys.HOME_HIDDEN_SHORTCUTS] = HomeCustomization.encodeHidden(custom.hiddenShortcuts)
        }
    }
}
