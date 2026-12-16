/*
 * Copyright (C) 2021 Chaldeaprjkt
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
package com.crdroid.gamespace.utils.di

import android.content.Context
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.data.GameOptimizationManager
import com.crdroid.gamespace.data.GameSession
import com.crdroid.gamespace.data.SystemSettings
import com.crdroid.gamespace.gamebar.brightness.*
import com.crdroid.gamespace.gamebar.fps.FpsInteractor
import com.crdroid.gamespace.gamebar.tiles.TileRepository
import com.crdroid.gamespace.utils.GameModeUtils
import com.crdroid.gamespace.utils.ScreenUtils
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton


@Module
@InstallIn(SingletonComponent::class)
object MainModule {
    @Provides
    fun provideBaseGson() = Gson()

    @Provides
    @Singleton
    fun provideScreenUtils(@ApplicationContext context: Context) = ScreenUtils(context)

    @Provides
    @Singleton
    fun provideGameModeUtils(@ApplicationContext context: Context) = GameModeUtils(context)

    @Provides
    @Singleton
    fun provideAppSettings(@ApplicationContext context: Context) = AppSettings(context)

    @Provides
    @Singleton
    fun provideSystemSettings(@ApplicationContext context: Context, gameModeUtils: GameModeUtils) =
        SystemSettings(context, gameModeUtils)

    @Provides
    @Singleton
    fun provideGameSession(
        @ApplicationContext context: Context,
        appSettings: AppSettings,
        systemSettings: SystemSettings,
        gson: Gson
    ) = GameSession(context, appSettings, systemSettings, gson)
    
    @Provides
    @Singleton
    fun provideBrightnessRepository(@ApplicationContext context: Context): BrightnessRepository =
        BrightnessRepository(context)

    @Provides
    @Singleton
    fun provideBrightnessInteractor(
        repository: BrightnessRepository
    ): BrightnessInteractor = BrightnessInteractor(repository)

    @Provides
    @Singleton
    fun provideFpsInteractor(@ApplicationContext context: Context): FpsInteractor =
        FpsInteractor(context)
        
    @Provides
    @Singleton
    fun provideTileRepository(
        @ApplicationContext context: Context,
        appSettings: AppSettings,
        session: GameSession,
        optimizationManager: GameOptimizationManager,
    ): TileRepository = TileRepository(context, appSettings, session, optimizationManager)
}
