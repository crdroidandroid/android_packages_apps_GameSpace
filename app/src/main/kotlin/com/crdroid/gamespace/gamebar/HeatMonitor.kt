/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.gamebar

import android.app.GameManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.Toast
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.utils.GameModeUtils
import kotlin.math.roundToInt

class HeatMonitor(
    private val context: Context,
    private val appSettings: AppSettings,
    private val gameModeUtils: GameModeUtils,
) {
    private var armed = true
    private var registered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let(::check)
        }
    }

    fun start() {
        armed = true
        if (registered) return
        context.registerReceiver(
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            Context.RECEIVER_NOT_EXPORTED,
        )
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(batteryReceiver) }
        registered = false
    }

    private fun check(intent: Intent) {
        if (!appSettings.heatWarning) return
        val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        if (temp == Int.MIN_VALUE) return
        val tempC = temp / 10f
        val threshold = appSettings.heatWarningTemp
        if (armed && tempC >= threshold) {
            armed = false
            warn(tempC)
        } else if (!armed && tempC <= threshold - REARM_DELTA_C) {
            armed = true
        }
    }

    private fun warn(tempC: Float) {
        val switched = appSettings.heatBatteryMode &&
            gameModeUtils.applySessionGameMode(GameManager.GAME_MODE_BATTERY)
        val message = context.getString(
            if (switched) R.string.heat_warning_battery_mode else R.string.heat_warning_toast,
            tempC.roundToInt(),
        )
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    private companion object {
        const val REARM_DELTA_C = 3
    }
}
