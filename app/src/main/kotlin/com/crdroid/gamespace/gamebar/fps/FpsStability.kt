/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.gamebar.fps

import kotlin.math.abs
import kotlin.math.roundToInt

// Share of active seconds that stayed within 10% of the typical (median) FPS
object FpsStability {
    const val MAX_FPS = 240
    private const val MIN_SAMPLES = 5
    private const val TOLERANCE = 0.1f

    fun histogram(samples: List<Float>): IntArray {
        val hist = IntArray(MAX_FPS + 1)
        samples.forEach { add(hist, it) }
        return hist
    }

    fun add(hist: IntArray, fps: Float) {
        if (fps <= 0f) return
        hist[fps.roundToInt().coerceIn(1, MAX_FPS)]++
    }

    fun percent(hist: IntArray): Int? {
        val total = hist.sum()
        if (total < MIN_SAMPLES) return null
        var seen = 0
        val median = hist.indices.first { seen += hist[it]; seen * 2 > total }
        val stable = hist.indices
            .filter { abs(it - median) <= median * TOLERANCE }
            .sumOf { hist[it] }
        return stable * 100 / total
    }
}
