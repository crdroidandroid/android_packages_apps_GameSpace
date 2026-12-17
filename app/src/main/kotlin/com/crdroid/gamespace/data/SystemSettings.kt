/*
 * Copyright (C) 2021 Chaldeaprjkt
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

import android.annotation.SuppressLint
import android.content.Context
import android.os.PowerManager
import android.os.UserHandle
import android.provider.Settings
import com.crdroid.gamespace.utils.GameModeUtils
import lineageos.hardware.LiveDisplayManager
import lineageos.health.HealthInterface
import lineageos.providers.LineageSettings
import vendor.lineage.health.FastChargeMode
import javax.inject.Inject

class SystemSettings @Inject constructor(
    context: Context,
    private val gameModeUtils: GameModeUtils
) {

    private val resolver = context.contentResolver

    private val wakelock = (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.FULL_WAKE_LOCK, "GameSpace")

    var headsup
        get() = Settings.Global.getInt(
            resolver, Settings.Global.HEADS_UP_NOTIFICATIONS_ENABLED, 1) == 1
        set(it) {
            Settings.Global.putInt(
                resolver, Settings.Global.HEADS_UP_NOTIFICATIONS_ENABLED,
                it.toInt()
            )
        }

    var autoBrightness
        get() =
            Settings.System.getIntForUser(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
                UserHandle.USER_CURRENT
            ) ==
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        set(auto) {
            Settings.System.putIntForUser(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (auto) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                UserHandle.USER_CURRENT
            )
        }

    var statusbarBrightness
        get() =
            Settings.System.getIntForUser(
                resolver, Settings.System.STATUS_BAR_BRIGHTNESS_CONTROL, 0,
                UserHandle.USER_CURRENT
            ) == 1
        set(value) {
            Settings.System.putIntForUser(
                resolver, Settings.System.STATUS_BAR_BRIGHTNESS_CONTROL,
                if (value) 1 else 0, UserHandle.USER_CURRENT
            )
        }

    var highTouchPollingRate
        get() = LineageSettings.System.getIntForUser(
            resolver, LineageSettings.System.HIGH_TOUCH_POLLING_RATE_ENABLE, 0,
            UserHandle.USER_CURRENT
        ) == 1
        set(value) {
            LineageSettings.System.putIntForUser(
                resolver, LineageSettings.System.HIGH_TOUCH_POLLING_RATE_ENABLE,
                if (value) 1 else 0, UserHandle.USER_CURRENT
            )
        }

    private val liveDisplay by lazy { runCatching { LiveDisplayManager.getInstance(context) }.getOrNull() }

    val isOutdoorModeSupported: Boolean
        get() = runCatching {
            liveDisplay?.config?.hasFeature(LiveDisplayManager.MODE_OUTDOOR) == true
        }.getOrDefault(false)

    var autoOutdoorMode: Boolean
        get() = runCatching { liveDisplay?.isAutomaticOutdoorModeEnabled == true }.getOrDefault(false)
        set(value) {
            runCatching { liveDisplay?.setAutomaticOutdoorModeEnabled(value) }
        }

    private val health by lazy { runCatching { HealthInterface.getInstance(context) }.getOrNull() }

    val isFastChargeSupported: Boolean
        get() = runCatching { health?.isFastChargeSupported == true }.getOrDefault(false)

    var fastChargeMode: Int
        get() = runCatching { health?.fastChargeMode }.getOrNull()
            ?.takeIf { it != 0 } ?: FastChargeMode.NONE
        set(value) {
            runCatching { health?.setFastChargeMode(value) }
        }

    var bypassChargeEnabled
        get() =
            Settings.System.getIntForUser(
                resolver, "bypass_charge_enabled", 0,
                UserHandle.USER_CURRENT
            ) == 1
        set(value) {
            Settings.System.putIntForUser(
                resolver, "bypass_charge_enabled",
                if (value) 1 else 0, UserHandle.USER_CURRENT
            )
        }

    var stayAwake: Boolean
        get() = wakelock.isHeld
        @SuppressLint("WakelockTimeout")
        set(enable) {
            if (enable) {
                if (!wakelock.isHeld) wakelock.acquire()
            } else {
                if (wakelock.isHeld) wakelock.release()
            }
        }

    var userGames
        get() =
            Settings.System.getStringForUser(
                resolver, "gamespace_game_list",
                UserHandle.USER_CURRENT
            )
                ?.split(";")
                ?.toList()?.filter { it.isNotEmpty() }
                ?.map { UserGame.fromSettings(it) } ?: emptyList()
        set(games) {
            Settings.System.putStringForUser(
                resolver,
                "gamespace_game_list",
                if (games.isEmpty()) "" else
                    games.joinToString(";") { it.toString() },
                UserHandle.USER_CURRENT
            )
            gameModeUtils.setupBatteryMode(games.isNotEmpty())
        }

    var autoGameDetect
        get() =
            Settings.System.getIntForUser(
                resolver, "gamespace_auto_game_detect", 1,
                UserHandle.USER_CURRENT
            ) == 1
        set(value) {
            Settings.System.putIntForUser(
                resolver, "gamespace_auto_game_detect",
                if (value) 1 else 0, UserHandle.USER_CURRENT
            )
        }

    var doubleTapToSleep
        get() =
            LineageSettings.System.getIntForUser(
                resolver, LineageSettings.System.DOUBLE_TAP_SLEEP_GESTURE, 1,
                UserHandle.USER_CURRENT
            ) == 1
        set(value) {
            LineageSettings.System.putIntForUser(
                resolver, LineageSettings.System.DOUBLE_TAP_SLEEP_GESTURE,
                value.toInt(), UserHandle.USER_CURRENT
            )
        }

    var pulseBassHaptics
        get() =
            Settings.Secure.getIntForUser(
                resolver, Settings.Secure.PULSE_BASS_HAPTICS, 0,
                UserHandle.USER_CURRENT
            )
        set(value) {
            Settings.Secure.putIntForUser(
                resolver, Settings.Secure.PULSE_BASS_HAPTICS,
                value, UserHandle.USER_CURRENT
            )
        }

    private fun Boolean.toInt() = if (this) 1 else 0
}
