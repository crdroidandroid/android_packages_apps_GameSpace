/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemProperties
import android.os.UserHandle
import android.os.Vibrator
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crdroid.gamespace.data.GameOptimizationManager
import com.crdroid.gamespace.data.SystemSettings
import com.crdroid.gamespace.data.UserGame
import com.crdroid.gamespace.gamebar.RefreshRateLock
import com.crdroid.gamespace.utils.GameModeUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import androidx.palette.graphics.Palette
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lineageos.hardware.LineageHardwareManager

data class AppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
)

data class RegisteredGame(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap,
    val color: Int?,
    val mode: Int,
    val launchable: Boolean,
)

private data class GameArt(val version: Long, val icon: ImageBitmap, val color: Int?)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val systemSettings: SystemSettings,
    private val gameModeUtils: GameModeUtils,
    private val optimization: GameOptimizationManager,
) : ViewModel() {

    private val pm = context.packageManager

    private val _games = MutableStateFlow<List<RegisteredGame>?>(null)
    val games = _games.asStateFlow()

    private val artCache = ConcurrentHashMap<String, GameArt>()
    private var loadJob: Job? = null
    private val iconSizePx = (ICON_SIZE_DP * context.resources.displayMetrics.density).toInt()

    private val _launcherApps = MutableStateFlow<List<AppEntry>?>(null)
    val launcherApps = _launcherApps.asStateFlow()

    private val _autoGameDetect = MutableStateFlow(systemSettings.autoGameDetect)
    val autoGameDetect = _autoGameDetect.asStateFlow()

    private val _memoryManagement = MutableStateFlow(optimization.isMemoryManagementEnabled)
    val memoryManagement = _memoryManagement.asStateFlow()

    private val _cacheManagement = MutableStateFlow(optimization.isCacheManagementEnabled)
    val cacheManagement = _cacheManagement.asStateFlow()

    private val _bypassCharge = MutableStateFlow(systemSettings.bypassChargeEnabled)
    val bypassCharge = _bypassCharge.asStateFlow()

    val bypassChargeSupported = Build.MANUFACTURER.equals("Google", ignoreCase = true) ||
            SystemProperties.getBoolean("persist.sys.battery_bypass_supported", false)

    val fastChargeSupported = systemSettings.isFastChargeSupported

    val outdoorModeSupported = systemSettings.isOutdoorModeSupported

    val highTouchPollingSupported = runCatching {
        LineageHardwareManager.getInstance(context)
            .isSupported(LineageHardwareManager.FEATURE_HIGH_TOUCH_POLLING_RATE)
    }.getOrDefault(false)

    val hasVibrator = context.getSystemService(Vibrator::class.java)?.hasVibrator() == true

    val refreshRates: List<Int> = RefreshRateLock.availableRates(context)

    fun loadGames() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _games.value = withContext(Dispatchers.IO) {
                val userGames = systemSettings.userGames
                artCache.keys.retainAll(userGames.map { it.packageName }.toSet())
                userGames.mapNotNull { game ->
                    val info = appInfo(game.packageName) ?: return@mapNotNull null
                    val art = gameArt(info)
                    RegisteredGame(
                        packageName = game.packageName,
                        label = info.loadLabel(pm).toString(),
                        icon = art.icon,
                        color = art.color,
                        mode = game.mode,
                        launchable = pm.getLaunchIntentForPackage(game.packageName) != null,
                    )
                }.sortedBy { it.label.lowercase() }
            }
        }
    }

    private fun gameArt(info: ApplicationInfo): GameArt {
        val version = runCatching {
            pm.getPackageInfo(info.packageName, PackageManager.PackageInfoFlags.of(0)).lastUpdateTime
        }.getOrDefault(0L)
        artCache[info.packageName]?.takeIf { it.version == version }?.let { return it }
        val bitmap = info.loadIcon(pm).toBitmap(iconSizePx, iconSizePx)
        val palette = Palette.from(bitmap).maximumColorCount(PALETTE_COLORS).generate()
        val swatch = palette.vibrantSwatch ?: palette.dominantSwatch
        return GameArt(version, bitmap.asImageBitmap(), swatch?.rgb).also {
            artCache[info.packageName] = it
        }
    }

    fun loadLauncherApps() {
        if (_launcherApps.value != null) return
        viewModelScope.launch {
            _launcherApps.value = withContext(Dispatchers.IO) { queryLauncherApps(pm) }
        }
    }

    fun setAutoGameDetect(enabled: Boolean) {
        systemSettings.autoGameDetect = enabled
        _autoGameDetect.value = enabled
    }

    fun setMemoryManagement(enabled: Boolean) {
        optimization.isMemoryManagementEnabled = enabled
        _memoryManagement.value = enabled
    }

    fun setCacheManagement(enabled: Boolean) {
        optimization.isCacheManagementEnabled = enabled
        _cacheManagement.value = enabled
    }

    fun setBypassCharge(enabled: Boolean) {
        systemSettings.bypassChargeEnabled = enabled
        _bypassCharge.value = enabled
    }

    fun launchGame(packageName: String) {
        val intent = pm.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        runCatching { context.startActivity(intent) }
    }

    fun registerGame(packageName: String) {
        // Lift any earlier deny so the framework keeps this game on reinstall
        val denied = deniedList()
        if (denied.remove(packageName)) writeDeniedList(denied)

        val games = systemSettings.userGames
        if (games.none { it.packageName == packageName }) {
            systemSettings.userGames = games + UserGame(packageName)
        }
        loadGames()
    }

    fun unregisterGame(packageName: String) {
        // Remember the removal so auto detection skips this package
        if (appInfo(packageName)?.category == ApplicationInfo.CATEGORY_GAME) {
            val denied = deniedList()
            if (denied.add(packageName)) writeDeniedList(denied)
        }

        gameModeUtils.setAngleDriverChoice(packageName, GameModeUtils.DRIVER_CHOICE_DEFAULT)
        systemSettings.userGames = systemSettings.userGames.filter { it.packageName != packageName }
        loadGames()
    }

    private fun appInfo(packageName: String): ApplicationInfo? = try {
        pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private fun deniedList(): MutableSet<String> =
        Settings.System.getStringForUser(context.contentResolver, KEY_DENIED_LIST, UserHandle.USER_CURRENT)
            ?.split(';')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toMutableSet()
            ?: mutableSetOf()

    private fun writeDeniedList(set: Set<String>) {
        Settings.System.putStringForUser(
            context.contentResolver, KEY_DENIED_LIST, set.joinToString(";"), UserHandle.USER_CURRENT
        )
    }

    companion object {
        private const val KEY_DENIED_LIST = "gamespace_denied_list"
        private const val ICON_SIZE_DP = 80
        private const val PALETTE_COLORS = 12

        fun queryLauncherApps(pm: PackageManager, exclude: Set<String> = emptySet()): List<AppEntry> {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            return pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
                .asSequence()
                .mapNotNull { it.activityInfo?.applicationInfo }
                .distinctBy { it.packageName }
                .filter { it.packageName !in exclude }
                .map { AppEntry(it.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm)) }
                .sortedBy { it.label.lowercase() }
                .toList()
        }
    }
}
