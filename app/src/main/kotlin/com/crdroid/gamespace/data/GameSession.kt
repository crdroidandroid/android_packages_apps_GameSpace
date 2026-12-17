/*
 * Copyright (C) 2021 Chaldeaprjkt
 *               2022-2026 crDroid Android Project
 * Copyright (C) 2023 risingOS Android Project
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

import android.content.Context
import android.media.AudioManager
import com.google.gson.Gson
import javax.inject.Inject
import vendor.lineage.health.FastChargeMode

class GameSession @Inject constructor(
    private val context: Context,
    private val appSettings: AppSettings,
    private val systemSettings: SystemSettings,
    private val gson: Gson,
) {

    private val db by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    private val audioManager by lazy { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    private var state
        get() = db.getString(KEY_SAVED_SESSION, "")
            .takeIf { !it.isNullOrEmpty() }
            ?.let {
                try {
                    gson.fromJson(it, SessionState::class.java)
                } catch (e: RuntimeException) {
                    null
                }
            }
        set(value) = db.edit()
            .putString(KEY_SAVED_SESSION, value?.let {
                try {
                    gson.toJson(value)
                } catch (e: RuntimeException) {
                    ""
                }
            } ?: "")
            .apply()

    fun register(sessionName: String) {
        unregister()

        val saved = SessionState(packageName = sessionName)
        if (appSettings.noAutoBrightness) {
            saved.autoBrightness = systemSettings.autoBrightness
            saved.statusbarBrightness = systemSettings.statusbarBrightness
            systemSettings.autoBrightness = false
            systemSettings.statusbarBrightness = false
        }
        if (appSettings.danmakuNotification) {
            saved.headsup = systemSettings.headsup
            systemSettings.headsup = false
        }
        if (appSettings.ringerMode != 3) {
            saved.ringerMode = audioManager.ringerModeInternal
            audioManager.ringerModeInternal = appSettings.ringerMode
        }
        if (appSettings.noPulseBassHaptics) {
            saved.pulseBassHaptics = systemSettings.pulseBassHaptics
            systemSettings.pulseBassHaptics = 0
        }
        if (appSettings.noDoubleTapToSleep) {
            saved.doubleTapToSleep = systemSettings.doubleTapToSleep
            systemSettings.doubleTapToSleep = false
        }
        if (appSettings.highTouchPollingRate) {
            saved.highTouchPollingRate = systemSettings.highTouchPollingRate
            systemSettings.highTouchPollingRate = true
        }
        if (appSettings.noAutoOutdoorMode && systemSettings.isOutdoorModeSupported) {
            saved.autoOutdoorMode = systemSettings.autoOutdoorMode
            systemSettings.autoOutdoorMode = false
        }
        if (systemSettings.isFastChargeSupported) {
            val current = systemSettings.fastChargeMode
            saved.fastChargeMode = current
            systemSettings.fastChargeMode = when {
                !appSettings.fastChargeEnabled -> FastChargeMode.NONE
                current == FastChargeMode.NONE -> FastChargeMode.FAST_CHARGE
                else -> current
            }
        }
        state = saved
        systemSettings.stayAwake = appSettings.stayAwake
    }

    fun unregister() {
        systemSettings.stayAwake = false
        val orig = state ?: return
        orig.autoBrightness?.let { systemSettings.autoBrightness = it }
        orig.statusbarBrightness?.let { systemSettings.statusbarBrightness = it }
        orig.headsup?.let { systemSettings.headsup = it }
        orig.ringerMode?.let { audioManager.ringerModeInternal = it }
        orig.pulseBassHaptics?.let { systemSettings.pulseBassHaptics = it }
        orig.doubleTapToSleep?.let { systemSettings.doubleTapToSleep = it }
        orig.highTouchPollingRate?.let { systemSettings.highTouchPollingRate = it }
        orig.fastChargeMode?.let { systemSettings.fastChargeMode = it }
        orig.autoOutdoorMode?.let { systemSettings.autoOutdoorMode = it }
        state = null
    }

    fun setDanmaku(enabled: Boolean) {
        val current = state ?: return
        if (enabled && current.headsup == null) {
            current.headsup = systemSettings.headsup
            systemSettings.headsup = false
        } else if (!enabled) {
            current.headsup?.let { systemSettings.headsup = it }
            current.headsup = null
        }
        state = current
    }

    fun setStayAwake(enabled: Boolean) {
        if (state != null) systemSettings.stayAwake = enabled
    }

    companion object {
        const val PREFS_NAME = "persisted_session"
        const val KEY_SAVED_SESSION = "session"
    }
}
