/*
 * Copyright (C) 2021 Chaldeaprjkt
 * Copyright (C) 2022-2024 crDroid Android Project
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
package com.crdroid.gamespace.gamebar

import android.annotation.SuppressLint
import android.app.GameManager
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import com.android.axion.platform.AxPlatformClient
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.data.GameOptimizationManager
import com.crdroid.gamespace.data.GameSession
import com.crdroid.gamespace.data.SystemSettings
import com.crdroid.gamespace.gamebar.brightness.BrightnessInteractor
import com.crdroid.gamespace.gamebar.fps.FpsInteractor
import com.crdroid.gamespace.gamebar.mapper.MapperController
import com.crdroid.gamespace.gamebar.tiles.TileRepository
import com.crdroid.gamespace.utils.GameModeUtils
import com.crdroid.gamespace.utils.ScreenUtils
import dagger.hilt.android.AndroidEntryPoint
import com.google.gson.Gson
import androidx.preference.PreferenceManager
import javax.inject.Inject
import kotlin.concurrent.thread

@AndroidEntryPoint(Service::class)
class SessionService : Hilt_SessionService() {
    @Inject lateinit var appSettings: AppSettings
    @Inject lateinit var settings: SystemSettings
    @Inject lateinit var session: GameSession
    @Inject lateinit var screenUtils: ScreenUtils
    @Inject lateinit var gameModeUtils: GameModeUtils
    @Inject lateinit var callListener: CallListener
    @Inject lateinit var danmakuService: DanmakuService
    @Inject lateinit var brightnessInteractor: BrightnessInteractor
    @Inject lateinit var fpsInteractor: FpsInteractor
    @Inject lateinit var musicController: MusicController
    @Inject lateinit var tileRepository: TileRepository
    @Inject lateinit var gson: Gson
    @Inject lateinit var optimizationManager: GameOptimizationManager

    private var currentPackage: String? = null
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == AppSettings.KEY_3SCREENSHOT_DISABLE && currentPackage != null) {
            ThreeFingerStateService.notifyChanged(this)
        }
        if (key == AppSettings.KEY_FPS_GRAPH_ENABLED && currentPackage != null) {
            fpsInteractor.setGraphTracking(appSettings.fpsGraphEnabled)
        }
        if (key?.startsWith(AppSettings.KEY_CROSSHAIR_PREFIX) == true && currentPackage != null) {
            crosshairController.update()
        }
    }

    private lateinit var gameManager: GameManager
    private lateinit var sidebar: GameSidebar
    private lateinit var mapperController: MapperController
    private lateinit var platform: AxPlatformClient
    private lateinit var refreshRateLock: RefreshRateLock
    private lateinit var crosshairController: CrosshairController
    private lateinit var sessionSummary: SessionSummary
    private lateinit var heatMonitor: HeatMonitor

    private var dndEnabledByUs = false
    private var previousDndFilter = NotificationManager.INTERRUPTION_FILTER_ALL

    @SuppressLint("WrongConstant")
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "SessionService created")
        PreferenceManager.getDefaultSharedPreferences(this)
            .registerOnSharedPreferenceChangeListener(preferenceListener)

        platform = AxPlatformClient.getInstance()
        platform.init(this)

        gameManager = getSystemService(Context.GAME_SERVICE) as GameManager
        gameModeUtils.bind(gameManager)

        tileRepository.init(platform)

        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val mainHandler = Handler(Looper.getMainLooper())

        refreshRateLock = RefreshRateLock(this, windowManager)
        crosshairController = CrosshairController(this, windowManager, appSettings)
        sessionSummary = SessionSummary(this)
        heatMonitor = HeatMonitor(this, appSettings, gameModeUtils)
        tileRepository.onRefreshRateLockChanged = { rate ->
            if (currentPackage != null) refreshRateLock.apply(rate)
        }

        mapperController = MapperController(
            context = this,
            wm = windowManager,
            handler = mainHandler,
            gson = gson,
        )

        sidebar = GameSidebar(
            context = this,
            wm = windowManager,
            handler = mainHandler,
            appSettings = appSettings,
            screenUtils = screenUtils,
            danmakuService = danmakuService,
            brightnessInteractor = brightnessInteractor,
            fpsInteractor = fpsInteractor,
            musicController = musicController,
            gameModeUtils = gameModeUtils,
            settings = settings,
            tileRepository = tileRepository,
            platform = platform,
            mapperController = mapperController,
        )
        sidebar.onCreate()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_START) {
            val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME)
            if (packageName != null) {
                startGameSession(packageName)
            } else {
                Log.e(TAG, "No package name provided, stopping")
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        sidebar.onConfigurationChanged(newConfig)
    }

    private fun startGameSession(packageName: String) {
        if (currentPackage == packageName) {
            Log.d(TAG, "Session already active for $packageName")
            return
        }
        
        if (currentPackage != null) {
            stopGameSession()
        }
        
        Log.i(TAG, "Starting game session for $packageName")
        currentPackage = packageName
        ThreeFingerStateService.update(this, packageName)
        
        session.register(packageName)
        sessionSummary.start(packageName)
        thread(name = "GameOptimization") { optimizationManager.optimizeGameLaunch(packageName) }
        
        applyGameModeConfig(packageName)
        heatMonitor.start()
        
        applyAutoDnd()

        refreshRateLock.apply(appSettings.refreshRateLock)

        fpsInteractor.startSession(packageName, appSettings.fpsGraphEnabled)
        // Add before the bar so the bar stays above it
        crosshairController.update()
        sidebar.onGameStart(packageName)

        callListener.init()
    }

    private fun stopGameSession() {
        Log.i(TAG, "Stopping game session")

        sidebar.onGameLeave()
        sessionSummary.finish(fpsInteractor.stopSession(), appSettings.sessionSummary)
        heatMonitor.stop()
        crosshairController.hide()
        refreshRateLock.release()
        session.unregister()
        callListener.destroy()
        restoreAutoDnd()

        currentPackage = null
        ThreeFingerStateService.update(this, null)
    }

    private fun applyAutoDnd() {
        if (!appSettings.autoDnd) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val currentFilter = nm.currentInterruptionFilter
        if (currentFilter == NotificationManager.INTERRUPTION_FILTER_ALL ||
            currentFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) {
            previousDndFilter = currentFilter
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            dndEnabledByUs = true
        }
    }

    private fun restoreAutoDnd() {
        if (!dndEnabledByUs) return
        dndEnabledByUs = false
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.setInterruptionFilter(previousDndFilter)
    }

    private fun applyGameModeConfig(app: String) {
        val userGame = settings.userGames.firstOrNull { it.packageName == app }
        val preferred = userGame?.mode ?: GameModeUtils.defaultPreferredMode
        
        gameModeUtils.activeGame = userGame
        
        val availableModes = gameManager.getAvailableGameModes(app)
        if (availableModes.contains(preferred)) {
            gameManager.setGameMode(app, preferred)
        }
    }

    override fun onDestroy() {
        Log.d(TAG, "SessionService destroyed")
        PreferenceManager.getDefaultSharedPreferences(this)
            .unregisterOnSharedPreferenceChangeListener(preferenceListener)
        stopGameSession()
        callListener.release()
        tileRepository.onRefreshRateLockChanged = null
        tileRepository.dispose()
        gameModeUtils.unbind()
        danmakuService.destroy()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val TAG = "SessionService"
        const val ACTION_START = "game_start"
        const val EXTRA_PACKAGE_NAME = "package_name"
    }
}
