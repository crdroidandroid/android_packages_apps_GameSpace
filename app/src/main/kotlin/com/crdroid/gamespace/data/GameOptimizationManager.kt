/*
 * SPDX-FileCopyrightText: 2025 DerpFest AOSP
 * SPDX-FileCopyrightText: 2026 crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.data

import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.SharedPreferences
import android.os.UserHandle
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GameOptimizationManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences = context.getSharedPreferences(
        "game_optimization_settings",
        Context.MODE_PRIVATE
    )

    var isMemoryManagementEnabled: Boolean
        get() = prefs.getBoolean(KEY_MEMORY_MANAGEMENT, false)
        set(value) = prefs.edit().putBoolean(KEY_MEMORY_MANAGEMENT, value).apply()

    var isCacheManagementEnabled: Boolean
        get() = prefs.getBoolean(KEY_CACHE_MANAGEMENT, true)
        set(value) = prefs.edit().putBoolean(KEY_CACHE_MANAGEMENT, value).apply()

    fun optimizeGameLaunch(packageName: String) {
        if (isMemoryManagementEnabled) {
            clearBackgroundProcesses(packageName)
        }
        if (isCacheManagementEnabled) {
            optimizeGameCache(packageName)
        }
    }

    fun clearBackgroundProcesses(exclude: String? = null): Boolean {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val runningApps = activityManager.runningAppProcesses ?: return false
        var killed = false
        runningApps.forEach { info ->
            if (info.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED &&
                info.pkgList?.contains(exclude) != true
            ) {
                info.pkgList?.forEach { activityManager.killBackgroundProcesses(it) }
                killed = true
            }
        }
        return killed
    }

    private fun optimizeGameCache(packageName: String) {
        try {
            val pm = context.packageManager
            val userId = ActivityManager.getCurrentUser()
            val appInfo = pm.getApplicationInfoAsUser(packageName, 0, userId)
            val cacheSize = context.getSystemService(StorageStatsManager::class.java)
                .queryStatsForPackage(appInfo.storageUuid, packageName, UserHandle.of(userId))
                .cacheBytes
            if (cacheSize <= CACHE_THRESHOLD) return
            pm.deleteApplicationCacheFilesAsUser(packageName, userId, null)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to optimize cache for $packageName", e)
        }
    }

    companion object {
        private const val TAG = "GameOptimization"
        private const val KEY_MEMORY_MANAGEMENT = "memory_management"
        private const val KEY_CACHE_MANAGEMENT = "cache_management"
        private const val CACHE_THRESHOLD = 100 * 1024 * 1024L
    }
}
