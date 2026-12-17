/*
 * Copyright (C) 2021 Chaldeaprjkt
 * Copyright (C) 2023 risingOS Android Project
 *               2022-2026 crDroid Android Project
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
package com.crdroid.gamespace.data

import android.app.Service
import android.content.Context
import android.provider.Settings
import android.view.WindowManager
import androidx.preference.PreferenceManager
import com.crdroid.gamespace.utils.dp
import com.crdroid.gamespace.utils.statusbarHeight
import javax.inject.Inject

class AppSettings @Inject constructor(private val context: Context) {

    private val db by lazy { PreferenceManager.getDefaultSharedPreferences(context) }
    private val wm by lazy { context.getSystemService(Service.WINDOW_SERVICE) as WindowManager }

    var x
        get() = db.getInt("offset_x", wm.maximumWindowMetrics.bounds.width() / 2)
        set(point) = db.edit().putInt("offset_x", point).apply()

    var y
        get() = db.getInt("offset_y", context.statusbarHeight + 8.dp)
        set(point) = db.edit().putInt("offset_y", point).apply()

    var showFps
        get() = db.getBoolean("show_fps", false)
        set(point) = db.edit().putBoolean("show_fps", point).apply()

    var noAutoBrightness
        get() = db.getBoolean(KEY_AUTO_BRIGHTNESS_DISABLE, true)
        set(it) = db.edit().putBoolean(KEY_AUTO_BRIGHTNESS_DISABLE, it).apply()

    var noThreeScreenshot
        get() = db.getBoolean(KEY_3SCREENSHOT_DISABLE, false)
        set(it) = db.edit().putBoolean(KEY_3SCREENSHOT_DISABLE, it).apply()

    var danmakuNotification
        get() = db.getBoolean(KEY_DANMAKU_NOTIFICATION_MODE, true)
        set(value) = db.edit().putBoolean(KEY_DANMAKU_NOTIFICATION_MODE, value).apply()

    var callsMode: Int
        get() = db.getString(KEY_CALLS_MODE, "0")?.toIntOrNull() ?: 0
        set(value) = db.edit().putString(KEY_CALLS_MODE, value.toString()).apply()

    var callsDelay: Int
        get() = db.getInt(KEY_CALLS_DELAY, 0)
        set(value) = db.edit().putInt(KEY_CALLS_DELAY, value).apply()

    var ringerMode: Int
        get() = db.getString(KEY_RINGER_MODE, "3")?.toIntOrNull() ?: 3
        set(value) = db.edit().putString(KEY_RINGER_MODE, value.toString()).apply()

    var menuOpacity: Int
        get() = db.getInt(KEY_MENU_OPACITY, 100)
        set(value) = db.edit().putInt(KEY_MENU_OPACITY, value).apply()

    var tileOrder: List<String>
        get() = db.getString(KEY_TILE_ORDER, null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
        set(value) = db.edit().putString(KEY_TILE_ORDER, value.joinToString(",")).apply()

    var brightnessEnabled: Boolean
        get() = db.getBoolean(KEY_BRIGHTNESS_ENABLED, true)
        set(value) = db.edit().putBoolean(KEY_BRIGHTNESS_ENABLED, value).apply()

    var fpsGraphEnabled: Boolean
        get() = db.getBoolean(KEY_FPS_GRAPH_ENABLED, true)
        set(value) = db.edit().putBoolean(KEY_FPS_GRAPH_ENABLED, value).apply()

    var musicControlsEnabled: Boolean
        get() = db.getBoolean(KEY_MUSIC_CONTROLS_ENABLED, true)
        set(value) = db.edit().putBoolean(KEY_MUSIC_CONTROLS_ENABLED, value).apply()

    var boostMemoryEnabled: Boolean
        get() = db.getBoolean(KEY_BOOST_MEMORY_ENABLED, true)
        set(value) = db.edit().putBoolean(KEY_BOOST_MEMORY_ENABLED, value).apply()

    var profilesEnabled: Boolean
        get() = db.getBoolean(KEY_PROFILES_ENABLED, true)
        set(value) = db.edit().putBoolean(KEY_PROFILES_ENABLED, value).apply()

    var crosshairEnabled: Boolean
        get() = db.getBoolean(KEY_CROSSHAIR_ENABLED, false)
        set(value) = db.edit().putBoolean(KEY_CROSSHAIR_ENABLED, value).apply()

    var crosshairStyle: Int
        get() = db.getInt(KEY_CROSSHAIR_STYLE, 0)
        set(value) = db.edit().putInt(KEY_CROSSHAIR_STYLE, value).apply()

    var crosshairSize: Int
        get() = db.getInt(KEY_CROSSHAIR_SIZE, 36)
        set(value) = db.edit().putInt(KEY_CROSSHAIR_SIZE, value).apply()

    var crosshairColor: Int
        get() = db.getInt(KEY_CROSSHAIR_COLOR, 0xFF00FF00.toInt())
        set(value) = db.edit().putInt(KEY_CROSSHAIR_COLOR, value).apply()

    var crosshairOpacity: Float
        get() = db.getFloat(KEY_CROSSHAIR_OPACITY, 1f)
        set(value) = db.edit().putFloat(KEY_CROSSHAIR_OPACITY, value).apply()

    var crosshairOffsetX: Int
        get() = db.getInt(KEY_CROSSHAIR_OFFSET_X, 0)
        set(value) = db.edit().putInt(KEY_CROSSHAIR_OFFSET_X, value).apply()

    var crosshairOffsetY: Int
        get() = db.getInt(KEY_CROSSHAIR_OFFSET_Y, 0)
        set(value) = db.edit().putInt(KEY_CROSSHAIR_OFFSET_Y, value).apply()
        
    var quickStartApps: String
        get() = db.getString(KEY_QUICK_START_APPS, "") ?: ""
        set(value) = db.edit().putString(KEY_QUICK_START_APPS, value).apply()

    var callOverlayEnabled
        get() = db.getBoolean(KEY_CALL_OVERLAY_ENABLED, true)
        set(point) = db.edit().putBoolean(KEY_CALL_OVERLAY_ENABLED, point).apply()

    var iconIdleAlpha: Int
        get() = db.getInt(KEY_ICON_IDLE_ALPHA, 25)
        set(value) = db.edit().putInt(KEY_ICON_IDLE_ALPHA, value).apply()

    var autoDnd: Boolean
        get() = db.getBoolean(KEY_AUTO_DND, false)
        set(value) = db.edit().putBoolean(KEY_AUTO_DND, value).apply()

    var lockGesture
        get() = db.getBoolean(KEY_LOCK_GESTURE, false)
        set(value) = db.edit().putBoolean(KEY_LOCK_GESTURE, value).apply()

    var sessionSummary: Boolean
        get() = db.getBoolean(KEY_SESSION_SUMMARY, true)
        set(value) = db.edit().putBoolean(KEY_SESSION_SUMMARY, value).apply()

    var heatWarning: Boolean
        get() = db.getBoolean(KEY_HEAT_WARNING, true)
        set(value) = db.edit().putBoolean(KEY_HEAT_WARNING, value).apply()

    val heatWarningTemp: Int
        get() = db.getInt(KEY_HEAT_WARNING_TEMP, DEFAULT_HEAT_WARNING_TEMP)

    var heatBatteryMode: Boolean
        get() = db.getBoolean(KEY_HEAT_BATTERY_MODE, false)
        set(value) = db.edit().putBoolean(KEY_HEAT_BATTERY_MODE, value).apply()

    var stayAwake
        get() = db.getBoolean(KEY_STAY_AWAKE, false)
        set(value) = db.edit().putBoolean(KEY_STAY_AWAKE, value).apply()

    var noAutoOutdoorMode
        get() = db.getBoolean(KEY_AUTO_OUTDOOR_MODE_DISABLE, true)
        set(it) = db.edit().putBoolean(KEY_AUTO_OUTDOOR_MODE_DISABLE, it).apply()

    var fastChargeEnabled
        get() = db.getBoolean(KEY_FAST_CHARGE_ENABLED, false)
        set(it) = db.edit().putBoolean(KEY_FAST_CHARGE_ENABLED, it).apply()

    var highTouchPollingRate
        get() = db.getBoolean(KEY_HIGH_TOUCH_POLLING_RATE, false)
        set(it) = db.edit().putBoolean(KEY_HIGH_TOUCH_POLLING_RATE, it).apply()

    var noDoubleTapToSleep
        get() = db.getBoolean(KEY_DOUBLE_TAP_SLEEP_DISABLE, true)
        set(it) = db.edit().putBoolean(KEY_DOUBLE_TAP_SLEEP_DISABLE, it).apply()

    var noPulseBassHaptics
        get() = db.getBoolean(KEY_PULSE_BASS_DISABLE, true)
        set(it) = db.edit().putBoolean(KEY_PULSE_BASS_DISABLE, it).apply()

    var refreshRateLock: Int
        get() = db.getString(KEY_REFRESH_RATE_LOCK, "0")?.toIntOrNull() ?: 0
        set(value) = db.edit().putString(KEY_REFRESH_RATE_LOCK, value.toString()).apply()

    companion object {
        const val KEY_REFRESH_RATE_LOCK = "gamespace_refresh_rate_lock"
        const val KEY_AUTO_BRIGHTNESS_DISABLE = "gamespace_auto_brightness_disabled"
        const val KEY_3SCREENSHOT_DISABLE = "gamespace_tfgesture_disabled"
        const val KEY_STAY_AWAKE = "gamespace_stay_awake"
        const val KEY_SESSION_SUMMARY = "gamespace_session_summary"
        const val KEY_HEAT_WARNING = "gamespace_heat_warning"
        const val KEY_HEAT_WARNING_TEMP = "gamespace_heat_warning_temp"
        const val KEY_HEAT_BATTERY_MODE = "gamespace_heat_battery_mode"
        const val DEFAULT_HEAT_WARNING_TEMP = 45
        const val KEY_DANMAKU_NOTIFICATION_MODE = "gamespace_danmaku_notification_mode"
        const val KEY_CALLS_MODE = "gamespace_calls_mode"
        const val KEY_CALLS_DELAY = "gamespace_calls_delay"
        const val KEY_RINGER_MODE = "gamespace_ringer_mode"
        const val KEY_LOCK_GESTURE = "gamespace_lock_gesture"
        const val KEY_MENU_OPACITY = "gamespace_menu_opacity"
        const val KEY_TILE_ORDER = "tile_order"
        const val KEY_BRIGHTNESS_ENABLED = "brightness_enabled"
        const val KEY_FPS_GRAPH_ENABLED = "fps_graph_enabled"
        const val KEY_MUSIC_CONTROLS_ENABLED = "music_controls_enabled"
        const val KEY_BOOST_MEMORY_ENABLED = "boost_memory_enabled"
        const val KEY_PROFILES_ENABLED = "profiles_enabled"
        const val KEY_CROSSHAIR_PREFIX = "crosshair_"
        const val KEY_CROSSHAIR_ENABLED = "crosshair_enabled"
        const val KEY_CROSSHAIR_STYLE = "crosshair_style"
        const val KEY_CROSSHAIR_SIZE = "crosshair_size"
        const val KEY_CROSSHAIR_COLOR = "crosshair_color"
        const val KEY_CROSSHAIR_OPACITY = "crosshair_opacity"
        const val KEY_CROSSHAIR_OFFSET_X = "crosshair_offset_x"
        const val KEY_CROSSHAIR_OFFSET_Y = "crosshair_offset_y"
        const val KEY_QUICK_START_APPS = "quick_start_apps"
        const val KEY_CALL_OVERLAY_ENABLED = "call_overlay_enabled"
        const val KEY_OVERLAY_STYLE = "gamespace_overlay_style"
        const val KEY_ICON_IDLE_ALPHA = "gamespace_icon_idle_alpha"
        const val KEY_AUTO_DND = "gamespace_auto_dnd"
        const val KEY_PULSE_BASS_DISABLE = "gamespace_pulse_bass_haptics_disabled"
        const val KEY_DOUBLE_TAP_SLEEP_DISABLE = "gamespace_double_tap_sleep_disabled"
        const val KEY_HIGH_TOUCH_POLLING_RATE = "gamespace_high_touch_polling_rate"
        const val KEY_FAST_CHARGE_ENABLED = "gamespace_fast_charge_enabled"
        const val KEY_AUTO_OUTDOOR_MODE_DISABLE = "gamespace_auto_outdoor_mode_disabled"
    }
}
