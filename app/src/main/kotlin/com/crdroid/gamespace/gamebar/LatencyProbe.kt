/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.gamebar

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

object LatencyProbe {
    private const val DEFAULT_HOST = "www.google.com"
    private const val PORT = 443
    private const val TIMEOUT_MS = 1500

    // TCP connect time to the connectivity check host, which the system already contacts
    fun measureMs(context: Context): Int? = runCatching {
        val host = Settings.Global.getString(
            context.contentResolver, Settings.Global.CAPTIVE_PORTAL_HTTPS_URL
        )?.let { Uri.parse(it).host } ?: DEFAULT_HOST
        val address = InetSocketAddress(InetAddress.getByName(host), PORT)
        Socket().use { socket ->
            val start = SystemClock.elapsedRealtimeNanos()
            socket.connect(address, TIMEOUT_MS)
            ((SystemClock.elapsedRealtimeNanos() - start) / 1_000_000).toInt()
        }
    }.getOrNull()
}
