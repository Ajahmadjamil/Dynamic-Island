package com.codewithaj.pixelisland.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.MultiProcessDataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesFileSerializer
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException

/**
 * Settings shared between the island process and the ":ui" process.
 *
 * A *multi-process* DataStore is required: the regular one caches in memory per process and
 * would never notice writes made by the other process. With this one, a slider moved on the
 * calibration screen reaches the running overlay within a few milliseconds.
 */
class SettingsRepository(context: Context) {

    private val dataStore: DataStore<Preferences> = MultiProcessDataStoreFactory.create(
        serializer = PreferencesFileSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = { File(context.applicationContext.filesDir, "datastore/islet_settings.preferences_pb") },
    )

    val settings: Flow<IslandSettings> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toSettings() }
        .distinctUntilChanged()

    suspend fun update(transform: (IslandSettings) -> IslandSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toSettings())
            prefs.write(updated)
        }
    }

    suspend fun updateCalibration(transform: (Calibration) -> Calibration) =
        update { it.copy(calibration = transform(it.calibration)) }

    private fun Preferences.toSettings(): IslandSettings {
        val d = IslandSettings()
        val c = d.calibration
        return IslandSettings(
            islandEnabled = this[K.enabled] ?: d.islandEnabled,
            showIdlePill = this[K.showIdle] ?: d.showIdlePill,
            hideInLandscape = this[K.hideLandscape] ?: d.hideInLandscape,
            hideInFullscreen = this[K.hideFullscreen] ?: d.hideInFullscreen,
            useFallbackOverlay = this[K.fallback] ?: d.useFallbackOverlay,
            onboardingDone = this[K.onboardingDone] ?: d.onboardingDone,
            calibrating = this[K.calibrating] ?: d.calibrating,
            calibration = Calibration(
                offsetXDp = this[K.offX] ?: c.offsetXDp,
                offsetYDp = this[K.offY] ?: c.offsetYDp,
                widthDp = this[K.width] ?: c.widthDp,
                heightDp = this[K.height] ?: c.heightDp,
                cornerRadiusDp = this[K.radius] ?: c.cornerRadiusDp,
                compactExtraDp = this[K.compactExtra] ?: c.compactExtraDp,
                expandedWidthDp = this[K.expandedWidth] ?: c.expandedWidthDp,
            ),
            animationSpeed = this[K.speed]
                ?.let { name -> AnimationSpeed.entries.firstOrNull { it.name == name } }
                ?: d.animationSpeed,
            showMedia = this[K.showMedia] ?: d.showMedia,
            showCalls = this[K.showCalls] ?: d.showCalls,
            showTimers = this[K.showTimers] ?: d.showTimers,
            showLiveUpdates = this[K.showLiveUpdates] ?: d.showLiveUpdates,
            alertCharging = this[K.alertCharging] ?: d.alertCharging,
            alertRinger = this[K.alertRinger] ?: d.alertRinger,
            alertBluetooth = this[K.alertBluetooth] ?: d.alertBluetooth,
            alertConnectivity = this[K.alertConnectivity] ?: d.alertConnectivity,
            notificationPreviews = this[K.previews] ?: d.notificationPreviews,
            popUpChannels = this[K.popUpChannels] ?: d.popUpChannels,
            appFilterMode = this[K.filterMode]
                ?.let { name -> AppFilterMode.entries.firstOrNull { it.name == name } }
                ?: d.appFilterMode,
            appFilterPackages = this[K.filterPackages] ?: d.appFilterPackages,
            appFilterLiveActivities = this[K.filterLive] ?: d.appFilterLiveActivities,
            islandSkin = this[K.skin]
                ?.let { name -> IslandSkin.entries.firstOrNull { it.name == name } }
                ?: d.islandSkin,
            borderMode = this[K.borderMode]
                ?.let { name -> BorderMode.entries.firstOrNull { it.name == name } }
                ?: d.borderMode,
            borderColor = this[K.borderColor] ?: d.borderColor,
            borderGlow = this[K.borderGlow] ?: d.borderGlow,
            musicBar = this[K.musicBar]
                ?.let { name -> MusicBarStyle.entries.firstOrNull { it.name == name } }
                ?: d.musicBar,
            musicBackground = this[K.musicBackground]
                ?.let { name -> MusicBackground.entries.firstOrNull { it.name == name } }
                ?: d.musicBackground,
            musicColor = this[K.musicColor]
                ?.let { name -> MusicColor.entries.firstOrNull { it.name == name } }
                ?: d.musicColor,
        )
    }

    private fun MutablePreferences.write(s: IslandSettings) {
        this[K.enabled] = s.islandEnabled
        this[K.showIdle] = s.showIdlePill
        this[K.hideLandscape] = s.hideInLandscape
        this[K.hideFullscreen] = s.hideInFullscreen
        this[K.fallback] = s.useFallbackOverlay
        this[K.onboardingDone] = s.onboardingDone
        this[K.calibrating] = s.calibrating
        this[K.offX] = s.calibration.offsetXDp
        this[K.offY] = s.calibration.offsetYDp
        this[K.width] = s.calibration.widthDp
        this[K.height] = s.calibration.heightDp
        this[K.radius] = s.calibration.cornerRadiusDp
        this[K.compactExtra] = s.calibration.compactExtraDp
        this[K.expandedWidth] = s.calibration.expandedWidthDp
        this[K.speed] = s.animationSpeed.name
        this[K.showMedia] = s.showMedia
        this[K.showCalls] = s.showCalls
        this[K.showTimers] = s.showTimers
        this[K.showLiveUpdates] = s.showLiveUpdates
        this[K.alertCharging] = s.alertCharging
        this[K.alertRinger] = s.alertRinger
        this[K.alertBluetooth] = s.alertBluetooth
        this[K.alertConnectivity] = s.alertConnectivity
        this[K.previews] = s.notificationPreviews
        this[K.popUpChannels] = s.popUpChannels
        this[K.filterMode] = s.appFilterMode.name
        this[K.filterPackages] = s.appFilterPackages
        this[K.filterLive] = s.appFilterLiveActivities
        this[K.skin] = s.islandSkin.name
        this[K.borderMode] = s.borderMode.name
        this[K.borderColor] = s.borderColor
        this[K.borderGlow] = s.borderGlow
        this[K.musicBar] = s.musicBar.name
        this[K.musicBackground] = s.musicBackground.name
        this[K.musicColor] = s.musicColor.name
    }

    private object K {
        val enabled = booleanPreferencesKey("island_enabled")
        val showIdle = booleanPreferencesKey("show_idle_pill")
        val hideLandscape = booleanPreferencesKey("hide_landscape")
        val hideFullscreen = booleanPreferencesKey("hide_fullscreen")
        val fallback = booleanPreferencesKey("use_fallback_overlay")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val calibrating = booleanPreferencesKey("calibrating")
        val offX = floatPreferencesKey("cal_offset_x")
        val offY = floatPreferencesKey("cal_offset_y")
        val width = floatPreferencesKey("cal_width")
        val height = floatPreferencesKey("cal_height")
        val radius = floatPreferencesKey("cal_radius")
        val compactExtra = floatPreferencesKey("cal_compact_extra")
        val expandedWidth = floatPreferencesKey("cal_expanded_width")
        val speed = stringPreferencesKey("animation_speed")
        val showMedia = booleanPreferencesKey("show_media")
        val showCalls = booleanPreferencesKey("show_calls")
        val showTimers = booleanPreferencesKey("show_timers")
        val showLiveUpdates = booleanPreferencesKey("show_live_updates")
        val alertCharging = booleanPreferencesKey("alert_charging")
        val alertRinger = booleanPreferencesKey("alert_ringer")
        val alertBluetooth = booleanPreferencesKey("alert_bluetooth")
        val alertConnectivity = booleanPreferencesKey("alert_connectivity")
        val previews = booleanPreferencesKey("notification_previews")
        val popUpChannels = stringSetPreferencesKey("pop_up_channels")
        val filterMode = stringPreferencesKey("app_filter_mode")
        val filterPackages = stringSetPreferencesKey("app_filter_packages")
        val filterLive = booleanPreferencesKey("app_filter_live")
        val skin = stringPreferencesKey("island_skin")
        val borderMode = stringPreferencesKey("border_mode")
        val borderColor = intPreferencesKey("border_color")
        val borderGlow = booleanPreferencesKey("border_glow")
        val musicBar = stringPreferencesKey("music_bar")
        val musicBackground = stringPreferencesKey("music_background")
        val musicColor = stringPreferencesKey("music_color")
    }
}
