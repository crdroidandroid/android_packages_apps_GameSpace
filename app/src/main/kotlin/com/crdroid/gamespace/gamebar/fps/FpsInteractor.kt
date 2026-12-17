/*
 * Copyright (C) 2025 AxionOS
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
package com.crdroid.gamespace.gamebar.fps

import android.app.ActivityTaskManager
import android.content.Context
import android.view.WindowManager
import android.window.TaskFpsCallback
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class FpsStats(val avg: Float, val min: Float, val max: Float, val stability: Int?)

@Singleton
class FpsInteractor @Inject constructor(context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var sessionJob: Job? = null

    private val _fpsHistory = MutableStateFlow<List<Float>>(emptyList())
    val fpsHistory: StateFlow<List<Float>> get() = _fpsHistory

    private val _maxFps = MutableStateFlow(60f)
    val maxFps: StateFlow<Float> get() = _maxFps

    private val latestFps = AtomicReference<Float?>(null)

    @Volatile
    private var fpsListener: ((Float) -> Unit)? = null
    @Volatile
    private var gamePackage: String? = null
    @Volatile
    private var graphActive = false
    private var registeredTaskId = INVALID_TASK_ID

    private var sessionSum = 0.0
    private var sessionCount = 0
    private var sessionMin = Float.MAX_VALUE
    private var sessionMax = 0f
    private val sessionHist = IntArray(FpsStability.MAX_FPS + 1)

    // SurfaceFlinger reports to only one callback per task, so the bar and the graph share this one
    private val fpsCallback = object : TaskFpsCallback() {
        override fun onFpsReported(fps: Float) {
            latestFps.set(fps)
            fpsListener?.invoke(fps)
        }
    }

    fun setFpsListener(listener: ((Float) -> Unit)?) {
        fpsListener = listener
        updateRegistration()
    }

    // Tracks the graph for the whole session so the panel opens with history
    fun startSession(packageName: String, trackGraph: Boolean) {
        gamePackage = packageName
        resetSessionStats()
        setGraphTracking(trackGraph)
        sessionJob?.cancel()
        // The game task may not exist yet at launch, so keep resolving it
        sessionJob = coroutineScope.launch {
            while (isActive) {
                delay(SAMPLE_INTERVAL_MS)
                updateRegistration()
                sample()
            }
        }
    }

    fun stopSession(): FpsStats? {
        sessionJob?.cancel()
        sessionJob = null
        gamePackage = null
        setGraphTracking(false)
        unregister()
        return sessionStats()
    }

    fun setGraphTracking(enabled: Boolean) {
        graphActive = enabled
        _fpsHistory.value = emptyList()
        latestFps.set(null)
        updateRegistration()
    }

    private fun sample() {
        // SurfaceFlinger only reports while compositing, so silence means no new frames
        val fps = latestFps.getAndSet(null) ?: 0f
        recordSessionFps(fps)
        if (!graphActive) return
        _maxFps.value = wm.defaultDisplay?.refreshRate?.takeIf { it > 0f } ?: 60f
        _fpsHistory.update { (it + fps).takeLast(HISTORY_SIZE) }
    }

    @Synchronized
    private fun recordSessionFps(fps: Float) {
        if (fps <= 0f) return
        sessionSum += fps
        sessionCount++
        sessionMin = minOf(sessionMin, fps)
        sessionMax = maxOf(sessionMax, fps)
        FpsStability.add(sessionHist, fps)
    }

    @Synchronized
    private fun resetSessionStats() {
        sessionSum = 0.0
        sessionCount = 0
        sessionMin = Float.MAX_VALUE
        sessionMax = 0f
        sessionHist.fill(0)
    }

    @Synchronized
    private fun sessionStats(): FpsStats? {
        if (sessionCount == 0) return null
        return FpsStats(
            (sessionSum / sessionCount).toFloat(), sessionMin, sessionMax,
            FpsStability.percent(sessionHist),
        )
    }

    @Synchronized
    private fun updateRegistration() {
        if (gamePackage == null) {
            unregister()
            return
        }
        val taskId = gameTaskId() ?: return
        if (taskId == registeredTaskId) return
        unregister()
        runCatching {
            wm.registerTaskFpsCallback(taskId, Runnable::run, fpsCallback)
            registeredTaskId = taskId
        }
    }

    private fun gameTaskId(): Int? {
        val pkg = gamePackage ?: return null
        return runCatching {
            ActivityTaskManager.getInstance().getTasks(MAX_TASKS).firstOrNull {
                it.baseActivity?.packageName == pkg || it.topActivity?.packageName == pkg
            }?.taskId
        }.getOrNull()
    }

    @Synchronized
    private fun unregister() {
        if (registeredTaskId == INVALID_TASK_ID) return
        runCatching { wm.unregisterTaskFpsCallback(fpsCallback) }
        registeredTaskId = INVALID_TASK_ID
    }

    private companion object {
        const val HISTORY_SIZE = 60
        const val SAMPLE_INTERVAL_MS = 1000L
        const val INVALID_TASK_ID = -1
        const val MAX_TASKS = 10
    }
}
