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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Singleton
class FpsInteractor @Inject constructor(context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val taskManager = ActivityTaskManager.getService()

    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var sampler: Job? = null

    private val _fpsHistory = MutableStateFlow<List<Float>>(emptyList())
    val fpsHistory: StateFlow<List<Float>> get() = _fpsHistory

    private val _maxFps = MutableStateFlow(60f)
    val maxFps: StateFlow<Float> get() = _maxFps

    private val latestFps = AtomicReference<Float?>(null)

    @Volatile
    private var fpsListener: ((Float) -> Unit)? = null
    private var gamePackage: String? = null
    private var graphActive = false
    private var registeredTaskId = INVALID_TASK_ID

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
        setGraphTracking(trackGraph)
    }

    fun stopSession() {
        setGraphTracking(false)
        gamePackage = null
        updateRegistration()
    }

    fun setGraphTracking(enabled: Boolean) {
        sampler?.cancel()
        sampler = null
        graphActive = enabled
        _fpsHistory.value = emptyList()
        latestFps.set(null)
        updateRegistration()
        if (!enabled) return
        sampler = coroutineScope.launch {
            val history = ArrayDeque<Float>(HISTORY_SIZE)
            while (isActive) {
                delay(SAMPLE_INTERVAL_MS)
                updateRegistration()
                _maxFps.value = wm.defaultDisplay?.refreshRate?.takeIf { it > 0f } ?: 60f
                // SurfaceFlinger only reports while compositing, so silence means no new frames
                val fps = latestFps.getAndSet(null) ?: 0f
                if (history.size >= HISTORY_SIZE) history.removeFirst()
                history.addLast(fps)
                _fpsHistory.value = history.toList()
            }
        }
    }

    @Synchronized
    private fun updateRegistration() {
        if (!graphActive && fpsListener == null) {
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
        val pkg = gamePackage
        if (pkg != null) {
            runCatching {
                ActivityTaskManager.getInstance().getTasks(MAX_TASKS).firstOrNull {
                    it.baseActivity?.packageName == pkg || it.topActivity?.packageName == pkg
                }?.taskId
            }.getOrNull()?.let { return it }
        }
        return taskManager?.focusedRootTaskInfo?.taskId
    }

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
