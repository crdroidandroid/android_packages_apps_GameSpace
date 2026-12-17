/*
 * Copyright (C) 2025-2026 AxionOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.crdroid.gamespace.gamebar.tiles

import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.SensorPrivacyManager
import android.hardware.display.ColorDisplayManager
import android.net.TetheringManager
import android.os.Bundle
import android.os.ServiceManager
import android.os.SystemProperties
import android.os.UserManager
import android.provider.DeviceConfig
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.android.axion.platform.AxPlatformClient
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.data.GameOptimizationManager
import com.crdroid.gamespace.data.GameSession
import com.crdroid.gamespace.gamebar.RefreshRateLock
import com.crdroid.gamespace.gamebar.ThreeFingerStateService
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.thread
import lineageos.hardware.LineageHardwareManager
import vendor.lineage.powershare.IPowerShare

// Same check as SystemUI's one-handed mode tile
private const val SUPPORT_ONE_HANDED_MODE = "ro.support_one_handed_mode"
private const val SYSTEMUI_PACKAGE = "com.android.systemui"

interface TileAction {
    val id: String
    val label: String
    val icon: Int
    val iconOff: Int get() = icon
    val isEnabled: Boolean
    @Composable fun observeEnabled(): State<Boolean>
    fun toggle()
}

class ToggleableTile(
    override val id: String,
    override var label: String,
    override val icon: Int,
    private val state: MutableState<Boolean>,
    private val setter: (Boolean) -> Unit,
) : TileAction {
    override val isEnabled: Boolean get() = state.value
    @Composable override fun observeEnabled(): State<Boolean> = rememberUpdatedState(state.value)
    override fun toggle() {
        state.value = !state.value
        setter(state.value)
    }
}

class FixedActionTile(
    override val id: String,
    override val label: String,
    override val icon: Int,
    private val action: () -> Unit,
) : TileAction {
    override val isEnabled: Boolean = false
    @Composable override fun observeEnabled(): State<Boolean> = rememberUpdatedState(false)
    override fun toggle() = action()
}

class PlatformTile(
    override val id: String,
    override val icon: Int,
    override val iconOff: Int,
    private val feature: String,
    private val platform: AxPlatformClient,
) : TileAction {
    val activeState = mutableStateOf(false)
    val labelState = mutableStateOf("")

    override val label: String get() = labelState.value
    override val isEnabled: Boolean get() = activeState.value
    @Composable override fun observeEnabled(): State<Boolean> = rememberUpdatedState(activeState.value)

    override fun toggle() {
        platform.toggle(feature)
    }

    fun updateFromState(state: Bundle) {
        activeState.value = state.getBoolean("active", false)
        val newLabel = AxPlatformClient.getLabel(state)
        if (!newLabel.isNullOrBlank()) labelState.value = newLabel
    }
}

class RefreshRateTile(
    override val id: String,
    override val icon: Int,
    private val rates: List<Int>,
    private val labelFor: (Int) -> String,
    initial: Int,
    private val setter: (Int) -> Unit,
) : TileAction {
    private val rateState = mutableStateOf(if (initial in rates) initial else 0)

    override val label: String get() = labelFor(rateState.value)
    override val isEnabled: Boolean get() = rateState.value != 0
    @Composable override fun observeEnabled(): State<Boolean> = rememberUpdatedState(rateState.value != 0)

    override fun toggle() {
        val cycle = listOf(0) + rates
        val next = cycle[(cycle.indexOf(rateState.value) + 1) % cycle.size]
        rateState.value = next
        setter(next)
    }
}

@Singleton
class TileRepository @Inject constructor(
    private val context: Context,
    private val appSettings: AppSettings,
    private val session: GameSession,
    private val optimizationManager: GameOptimizationManager,
) {
    private lateinit var platform: AxPlatformClient

    private lateinit var defaultTiles: List<TileAction>
    private val platformTiles = mutableListOf<PlatformTile>()

    private val platformListener = object : AxPlatformClient.Listener() {
        override fun onFeatureChanged(feature: String, active: Boolean) {
            platformTiles.find { it.id == feature }?.activeState?.value = active
        }

        override fun onStateChanged(key: String, state: Bundle) {
            platformTiles.find { it.id == key }?.updateFromState(state)
        }
    }

    var onRefreshRateLockChanged: ((Int) -> Unit)? = null

    private val _tileOrder = mutableStateListOf<String>()

    val allAvailableTiles: List<TileAction>
        get() = defaultTiles

    private val _tiles = mutableStateListOf<TileAction>()
    val tiles: SnapshotStateList<TileAction> get() = _tiles

    private var powerShare: IPowerShare? = null
    private val powerShareState = mutableStateOf(false)

    val isBrightnessVisible: MutableState<Boolean> = mutableStateOf(appSettings.brightnessEnabled)
    val isFpsGraphVisible: MutableState<Boolean> = mutableStateOf(appSettings.fpsGraphEnabled)
    val isMusicControlsVisible: MutableState<Boolean> = mutableStateOf(appSettings.musicControlsEnabled)
    val isBoostMemoryVisible: MutableState<Boolean> = mutableStateOf(appSettings.boostMemoryEnabled)
    val isProfilesVisible: MutableState<Boolean> = mutableStateOf(appSettings.profilesEnabled)
    val isCrosshairEnabled: MutableState<Boolean> = mutableStateOf(appSettings.crosshairEnabled)
    fun init(platform: AxPlatformClient) {
        this.platform = platform

        defaultTiles = buildDefaultTiles()

        platform.addListener(platformListener)

        refreshPlatformStates()

        _tileOrder.clear()
        _tileOrder.addAll(loadTileOrder())
        _tiles.clear()
        _tiles.addAll(
            _tileOrder.mapNotNull { id ->
                defaultTiles.find { it.id == id }
            }
        )
    }

    fun refreshPlatformStates() {
        refreshPowerShare()
        if (!::platform.isInitialized) return
        platformTiles.forEach { tile ->
            val state = platform.getState(tile.id)
            if (!state.isEmpty) tile.updateFromState(state)
        }
    }

    fun dispose() {
        platform.removeListener(platformListener)
    }

    fun setBrightnessEnabled(enabled: Boolean) {
        isBrightnessVisible.value = enabled
        appSettings.brightnessEnabled = enabled
    }

    fun setFpsGraphEnabled(enabled: Boolean) {
        isFpsGraphVisible.value = enabled
        appSettings.fpsGraphEnabled = enabled
    }

    fun setMusicControlsEnabled(enabled: Boolean) {
        isMusicControlsVisible.value = enabled
        appSettings.musicControlsEnabled = enabled
    }

    fun setBoostMemoryEnabled(enabled: Boolean) {
        isBoostMemoryVisible.value = enabled
        appSettings.boostMemoryEnabled = enabled
    }

    fun setProfilesEnabled(enabled: Boolean) {
        isProfilesVisible.value = enabled
        appSettings.profilesEnabled = enabled
    }

    private fun saveTileOrder() {
        appSettings.tileOrder = _tileOrder
    }

    private fun loadTileOrder(): List<String> {
        val savedOrder = appSettings.tileOrder
        return if (savedOrder.isNotEmpty()) {
            savedOrder.filter { id -> defaultTiles.any { it.id == id } }
        } else {
            defaultTiles.map { it.id }
        }
    }

    fun boostMemory() {
        val game = ThreeFingerStateService.gamePackage
        thread(name = "BoostMemory") { optimizationManager.boostMemory(game) }
    }

    fun updateTileSelection(selectedIds: List<String>) {
        _tiles.clear()
        _tiles.addAll(selectedIds.mapNotNull { id ->
            defaultTiles.find { it.id == id }
        })
        _tileOrder.clear()
        _tileOrder.addAll(selectedIds)
        saveTileOrder()
    }

    private fun isHotspotSupported(): Boolean = try {
        val sysui = context.packageManager.getResourcesForApplication(SYSTEMUI_PACKAGE)
        val showId = sysui.getIdentifier("config_show_wifi_tethering", "bool", SYSTEMUI_PACKAGE)
        (showId == 0 || sysui.getBoolean(showId)) &&
            context.getSystemService(TetheringManager::class.java)
                .tetherableWifiRegexs.isNotEmpty() &&
            context.getSystemService(UserManager::class.java).isAdminUser
    } catch (e: Exception) {
        false
    }

    private fun supportsPrivacyToggle(sensor: Int, flag: String): Boolean =
        context.getSystemService(SensorPrivacyManager::class.java)
            ?.supportsSensorToggle(sensor) == true &&
            DeviceConfig.getBoolean(DeviceConfig.NAMESPACE_PRIVACY, flag, true)

    private fun hasManagedProfile(): Boolean =
        context.getSystemService(UserManager::class.java)
            .getEnabledProfiles(ActivityManager.getCurrentUser())
            .any { it.isManagedProfile }

    private fun platformTile(
        feature: String,
        iconRes: Int,
        fallbackLabel: String,
        iconOffRes: Int = iconRes,
    ): PlatformTile {
        val tile = PlatformTile(
            id = feature,
            icon = iconRes,
            iconOff = iconOffRes,
            feature = feature,
            platform = platform,
        )
        tile.labelState.value = fallbackLabel
        platformTiles.add(tile)
        return tile
    }

    // Same check as SystemUI's PowerShare tile: the HAL throws when missing or broken
    private fun powerShareHal(): IPowerShare? = runCatching {
        val hal = IPowerShare.Stub.asInterface(
            ServiceManager.getService(IPowerShare.DESCRIPTOR + "/default")
        ) ?: return null
        hal.isEnabled
        hal
    }.getOrNull()

    private fun refreshPowerShare() {
        val hal = powerShare ?: return
        powerShareState.value = runCatching { hal.isEnabled }.getOrDefault(false)
    }

    private fun buildDefaultTiles(): List<TileAction> = buildList {
        val pm = context.packageManager
        val tetheringSupported = try {
            context.getSystemService(TetheringManager::class.java)?.isTetheringSupported == true
        } catch (e: Exception) {
            false
        }
        platformTiles.clear()

        add(platformTile(
            AxPlatformClient.FEATURE_WIFI,
            R.drawable.ic_qs_tile_wifi,
            context.getString(R.string.tile_wifi),
            iconOffRes = R.drawable.ic_qs_tile_wifi_off,
        ))
        if (context.getSystemService(BluetoothManager::class.java)?.adapter != null) {
            add(platformTile(
                AxPlatformClient.FEATURE_BLUETOOTH,
                R.drawable.ic_qs_tile_bluetooth,
                context.getString(R.string.tile_bluetooth),
                iconOffRes = R.drawable.ic_qs_tile_bluetooth_off,
            ))
        }
        add(platformTile(
            AxPlatformClient.FEATURE_ZEN,
            R.drawable.ic_qs_tile_dnd,
            context.getString(R.string.tile_dnd),
            iconOffRes = R.drawable.ic_qs_tile_dnd_off,
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_ROTATION,
            R.drawable.ic_qs_tile_auto_rotate,
            context.getString(R.string.tile_auto_rotate),
            iconOffRes = R.drawable.ic_qs_tile_auto_rotate_off,
        ))
        if (context.getSystemService(TelephonyManager::class.java)?.isDataCapable == true) {
            add(platformTile(
                AxPlatformClient.FEATURE_MOBILE_DATA,
                R.drawable.ic_qs_tile_mobile_data,
                context.getString(R.string.tile_mobile_data),
                iconOffRes = R.drawable.ic_qs_tile_mobile_data_off,
            ))
        }
        add(platformTile(
            AxPlatformClient.FEATURE_AIRPLANE_MODE,
            R.drawable.ic_qs_tile_airplane,
            context.getString(R.string.tile_airplane_mode),
        ))
        if (pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            add(platformTile(
                AxPlatformClient.FEATURE_FLASHLIGHT,
                R.drawable.ic_qs_tile_flashlight,
                context.getString(R.string.tile_flashlight),
                iconOffRes = R.drawable.ic_qs_tile_flashlight_off,
            ))
        }
        add(platformTile(
            AxPlatformClient.FEATURE_DARK_MODE,
            R.drawable.ic_qs_tile_dark_mode,
            context.getString(R.string.tile_dark_mode),
            iconOffRes = R.drawable.ic_qs_tile_dark_mode_off,
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_LOCATION,
            R.drawable.ic_qs_tile_location,
            context.getString(R.string.tile_location),
            iconOffRes = R.drawable.ic_qs_tile_location_off,
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_BATTERY_SAVER,
            R.drawable.ic_qs_tile_battery_saver,
            context.getString(R.string.tile_battery_saver),
        ))
        if (tetheringSupported && isHotspotSupported()) {
            add(platformTile(
                AxPlatformClient.FEATURE_HOTSPOT,
                R.drawable.ic_qs_tile_hotspot,
                context.getString(R.string.tile_hotspot),
                iconOffRes = R.drawable.ic_qs_tile_hotspot_off,
            ))
        }
        if (pm.hasSystemFeature(PackageManager.FEATURE_NFC)) {
            add(platformTile(
                AxPlatformClient.FEATURE_NFC,
                R.drawable.ic_qs_tile_nfc,
                context.getString(R.string.tile_nfc),
            ))
        }
        if (ColorDisplayManager.isNightDisplayAvailable(context)) {
            add(platformTile(
                AxPlatformClient.FEATURE_NIGHT_LIGHT,
                R.drawable.ic_qs_tile_night_light,
                context.getString(R.string.tile_night_light),
            ))
        }
        add(platformTile(
            AxPlatformClient.FEATURE_DATA_SAVER,
            R.drawable.ic_qs_tile_data_saver,
            context.getString(R.string.tile_data_saver),
            iconOffRes = R.drawable.ic_qs_tile_data_saver_off,
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_COLOR_INVERSION,
            R.drawable.ic_qs_tile_color_inversion,
            context.getString(R.string.tile_color_inversion),
            iconOffRes = R.drawable.ic_qs_tile_color_inversion_off,
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_COLOR_CORRECTION,
            R.drawable.ic_qs_tile_color_correction,
            context.getString(R.string.tile_color_correction),
        ))
        if (ColorDisplayManager.isReduceBrightColorsAvailable(context)) {
            add(platformTile(
                AxPlatformClient.FEATURE_REDUCE_BRIGHTNESS,
                R.drawable.ic_qs_tile_reduce_brightness,
                context.getString(R.string.tile_reduce_brightness),
                iconOffRes = R.drawable.ic_qs_tile_reduce_brightness_off,
            ))
        }
        if (SystemProperties.getBoolean(SUPPORT_ONE_HANDED_MODE, false)) {
            add(platformTile(
                AxPlatformClient.FEATURE_ONE_HANDED_MODE,
                R.drawable.ic_qs_tile_one_handed,
                context.getString(R.string.tile_one_handed),
            ))
        }
        add(platformTile(
            AxPlatformClient.FEATURE_HEADS_UP,
            R.drawable.ic_qs_tile_heads_up,
            context.getString(R.string.tile_heads_up),
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_AUTO_SYNC,
            R.drawable.ic_qs_tile_sync,
            context.getString(R.string.tile_auto_sync),
        ))
        if (supportsPrivacyToggle(SensorPrivacyManager.Sensors.CAMERA, "camera_toggle_enabled")) {
            add(platformTile(
                AxPlatformClient.FEATURE_CAMERA_PRIVACY,
                R.drawable.ic_qs_tile_camera_access,
                context.getString(R.string.tile_camera_privacy),
                iconOffRes = R.drawable.ic_qs_tile_camera_access_off,
            ))
        }
        if (supportsPrivacyToggle(SensorPrivacyManager.Sensors.MICROPHONE, "mic_toggle_enabled")) {
            add(platformTile(
                AxPlatformClient.FEATURE_MIC_PRIVACY,
                R.drawable.ic_qs_tile_mic_access,
                context.getString(R.string.tile_mic_privacy),
                iconOffRes = R.drawable.ic_qs_tile_mic_access_off,
            ))
        }
        if (hasManagedProfile()) {
            add(platformTile(
                AxPlatformClient.FEATURE_WORK_PROFILE,
                R.drawable.ic_qs_tile_work_mode,
                context.getString(R.string.tile_work_profile),
            ))
        }
        if (tetheringSupported) {
            add(platformTile(
                AxPlatformClient.FEATURE_USB_TETHER,
                R.drawable.ic_qs_tile_usb_tether,
                context.getString(R.string.tile_usb_tether),
            ))
        }
        if (runCatching {
                LineageHardwareManager.getInstance(context)
                    .isSupported(LineageHardwareManager.FEATURE_READING_ENHANCEMENT)
            }.getOrDefault(false)) {
            add(platformTile(
                AxPlatformClient.FEATURE_READING_MODE,
                R.drawable.ic_qs_tile_reader,
                context.getString(R.string.tile_reading_mode),
            ))
        }
        powerShareHal()?.let { hal ->
            powerShare = hal
            refreshPowerShare()
            add(ToggleableTile(
                id = AxPlatformClient.FEATURE_POWER_SHARE,
                label = context.getString(R.string.tile_power_share),
                icon = R.drawable.ic_qs_tile_powershare,
                state = powerShareState,
                setter = { enabled ->
                    runCatching { hal.setEnabled(enabled) }
                    refreshPowerShare()
                }
            ))
        }
        add(platformTile(
            AxPlatformClient.FEATURE_VPN,
            R.drawable.ic_qs_tile_vpn,
            context.getString(R.string.tile_vpn),
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_CAST,
            R.drawable.ic_qs_tile_cast,
            context.getString(R.string.tile_cast),
            iconOffRes = R.drawable.ic_qs_tile_cast_off,
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_PROFILES,
            R.drawable.ic_qs_tile_profiles,
            context.getString(R.string.tile_profiles),
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_SMART_PIXELS,
            R.drawable.ic_qs_tile_smart_pixels,
            context.getString(R.string.tile_smart_pixels),
            iconOffRes = R.drawable.ic_qs_tile_smart_pixels_off,
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_SCREEN_RECORD,
            R.drawable.ic_qs_tile_screen_record,
            context.getString(R.string.tile_screen_record),
            iconOffRes = R.drawable.ic_qs_tile_screen_record_off,
        ))
        add(platformTile(
            AxPlatformClient.FEATURE_SCREENSHOT,
            R.drawable.ic_qs_tile_screenshot,
            context.getString(R.string.tile_screenshot),
        ))

        add(
            ToggleableTile(
                id = "notification",
                label = context.getString(R.string.tile_danmaku),
                icon = R.drawable.materialsymbols_ic_notifications_rounded_filled,
                state = mutableStateOf(appSettings.danmakuNotification),
                setter = {
                    appSettings.danmakuNotification = it
                    session.setDanmaku(it)
                }
            )
        )

        add(
            ToggleableTile(
                id = "stay_awake",
                label = context.getString(R.string.tile_stay_awake),
                icon = R.drawable.materialsymbols_ic_bedtime_rounded_filled,
                state = mutableStateOf(appSettings.stayAwake),
                setter = {
                    appSettings.stayAwake = it
                    session.setStayAwake(it)
                }
            )
        )

        add(
            ToggleableTile(
                id = "crosshair",
                label = context.getString(R.string.tile_crosshair),
                icon = R.drawable.materialsymbols_ic_point_scan_rounded_filled,
                state = isCrosshairEnabled,
                setter = { appSettings.crosshairEnabled = it }
            )
        )

        add(
            FixedActionTile(
                id = "settings",
                label = context.getString(R.string.tile_settings),
                icon = R.drawable.materialsymbols_ic_settings_rounded_filled,
                action = {
                    val intent = Intent(Settings.ACTION_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                }
            )
        )

        val rates = RefreshRateLock.availableRates(context)
        if (rates.size > 1) {
            add(
                RefreshRateTile(
                    id = "refresh_rate_lock",
                    icon = R.drawable.materialsymbols_ic_60fps_select_rounded_filled,
                    rates = rates,
                    labelFor = {
                        if (it == 0) context.getString(R.string.tile_refresh_rate_lock)
                        else context.getString(R.string.refresh_rate_lock_entry, it)
                    },
                    initial = appSettings.refreshRateLock,
                    setter = {
                        appSettings.refreshRateLock = it
                        onRefreshRateLockChanged?.invoke(it)
                    }
                )
            )
        }

        if (SystemProperties.getBoolean("persist.sys.ax_touch_boost", false)) {
            val touchBoostState = mutableStateOf(
                SystemProperties.getInt("persist.sys.touchboost_enable", 0) == 1
            )
            add(
                ToggleableTile(
                    id = "touch_boost",
                    label = context.getString(R.string.tile_touch_boost),
                    icon = R.drawable.materialsymbols_ic_touch_app_rounded_filled,
                    state = touchBoostState,
                    setter = {
                        val newVal = if (it) 1 else 0
                        SystemProperties.set("persist.sys.touchboost_enable", "$newVal")
                        touchBoostState.value = it
                    }
                )
            )
        }
    }
}
