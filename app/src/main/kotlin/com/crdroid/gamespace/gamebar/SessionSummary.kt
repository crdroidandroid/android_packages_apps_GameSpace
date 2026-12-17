/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.gamebar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.os.BatteryManager
import android.os.SystemClock
import com.crdroid.gamespace.R
import com.crdroid.gamespace.gamebar.fps.FpsStats
import java.util.Locale
import kotlin.math.roundToInt

class SessionSummary(private val context: Context) {

    private val nm = context.getSystemService(NotificationManager::class.java)

    private var packageName: String? = null
    private var startTime = 0L
    private var startLevel = -1
    private var charged = false
    private var peakTempC: Float? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let(::track)
        }
    }

    fun start(packageName: String) {
        this.packageName = packageName
        startTime = SystemClock.elapsedRealtime()
        charged = false
        peakTempC = null
        val battery = context.registerReceiver(
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            Context.RECEIVER_NOT_EXPORTED,
        )
        startLevel = battery?.let(::levelOf) ?: -1
        battery?.let(::track)
    }

    fun finish(fps: FpsStats?, show: Boolean) {
        val pkg = packageName ?: return
        packageName = null
        runCatching { context.unregisterReceiver(batteryReceiver) }
        val playedMs = SystemClock.elapsedRealtime() - startTime
        if (!show || playedMs < MIN_SESSION_MS) return

        val endLevel = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.let(::levelOf) ?: -1
        val played = context.getString(R.string.session_summary_played, formatDuration(playedMs))
        val lines = buildList {
            add(played)
            fps?.let {
                add(context.getString(
                    R.string.session_summary_fps,
                    it.avg.roundToInt(), it.min.roundToInt(), it.max.roundToInt(),
                ))
                it.stability?.let { stability ->
                    add(context.getString(R.string.session_summary_stability, stability))
                }
            }
            if (!charged && startLevel >= 0 && endLevel >= 0) {
                add(context.getString(R.string.session_summary_battery, (startLevel - endLevel).coerceAtLeast(0)))
            }
            peakTempC?.let {
                add(context.getString(R.string.session_summary_temperature, it.roundToInt()))
            }
        }
        post(pkg, played, lines.joinToString("\n"))
    }

    private fun track(intent: Intent) {
        if (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0) charged = true
        val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        if (temp != Int.MIN_VALUE) {
            val tempC = temp / 10f
            peakTempC = peakTempC?.let { maxOf(it, tempC) } ?: tempC
        }
    }

    private fun levelOf(intent: Intent): Int {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) level * 100 / scale else -1
    }

    private fun formatDuration(ms: Long): String {
        val minutes = ms / 60_000
        val measures = buildList {
            if (minutes >= 60) add(Measure(minutes / 60, MeasureUnit.HOUR))
            if (minutes % 60 > 0 || minutes < 60) add(Measure(minutes % 60, MeasureUnit.MINUTE))
        }
        return MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.SHORT)
            .formatMeasures(*measures.toTypedArray())
    }

    private fun post(pkg: String, summary: String, details: String) {
        val title = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.session_summary_channel),
                NotificationManager.IMPORTANCE_LOW,
            )
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.materialsymbols_ic_sports_esports_rounded_filled)
            .setContentTitle(context.getString(R.string.session_summary_title, title))
            .setContentText(summary)
            .setStyle(Notification.BigTextStyle().bigText(details))
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val CHANNEL_ID = "session_summary"
        const val NOTIFICATION_ID = 1
        const val MIN_SESSION_MS = 60_000L
    }
}
