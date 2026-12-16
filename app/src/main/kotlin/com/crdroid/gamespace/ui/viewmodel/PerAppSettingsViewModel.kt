/*
 * Copyright (C) 2025 AxionOS
 * Copyright (C) 2026 crDroid Android Project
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
package com.crdroid.gamespace.ui.viewmodel

import android.app.GameManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.SystemSettings
import com.crdroid.gamespace.utils.GameModeUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

@HiltViewModel
class PerAppSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val systemSettings: SystemSettings,
    private val gameModeUtils: GameModeUtils
) : ViewModel() {

    var packageName by mutableStateOf("")
        private set

    var gameLabel by mutableStateOf("")
        private set

    var gameIcon by mutableStateOf<Drawable?>(null)
        private set

    var preferredMode by mutableIntStateOf(GameManager.GAME_MODE_STANDARD)
        private set

    var angleDriverChoice by mutableStateOf(GameModeUtils.DRIVER_CHOICE_DEFAULT)
        private set

    var angleFeatureAvailable by mutableStateOf(false)
        private set

    val gameModeOptions = listOf(
        GameManager.GAME_MODE_STANDARD to context.getString(R.string.game_mode_balanced),
        GameManager.GAME_MODE_PERFORMANCE to context.getString(R.string.game_mode_performance),
        GameManager.GAME_MODE_BATTERY to context.getString(R.string.game_mode_battery),
    )

    val angleDriverOptions = listOf(
        GameModeUtils.DRIVER_CHOICE_DEFAULT to context.getString(R.string.per_app_angle_default),
        GameModeUtils.DRIVER_CHOICE_ANGLE to "ANGLE",
        GameModeUtils.DRIVER_CHOICE_NATIVE to context.getString(R.string.per_app_angle_native),
    )

    fun loadGame(pkg: String): Boolean {
        if (pkg.isEmpty()) return false
        val pm = context.packageManager
        val appInfo = try {
            pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
        } catch (e: PackageManager.NameNotFoundException) {
            return false
        }
        packageName = pkg
        gameLabel = appInfo.loadLabel(pm).toString()
        gameIcon = appInfo.loadIcon(pm)
        preferredMode = systemSettings.userGames.firstOrNull { it.packageName == pkg }?.mode
            ?: GameManager.GAME_MODE_STANDARD
        angleFeatureAvailable =
            gameModeUtils.findAnglePackage()?.isEnabled == true && gameModeUtils.isVulkanSupported()
        angleDriverChoice = gameModeUtils.getAngleDriverChoice(pkg)
        return true
    }

    fun updatePreferredMode(mode: Int) {
        preferredMode = mode
        gameModeUtils.setGameModeFor(packageName, systemSettings, mode)
    }

    fun updateAngleDriverChoice(choice: String) {
        angleDriverChoice = choice
        gameModeUtils.setAngleDriverChoice(packageName, choice)
    }
}
