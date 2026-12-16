package com.crdroid.gamespace.utils.di

import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.data.SystemSettings
import com.crdroid.gamespace.utils.GameModeUtils
import com.crdroid.gamespace.utils.ScreenUtils
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent


@EntryPoint
@InstallIn(SingletonComponent::class)
interface ServiceViewEntryPoint {
    fun appSettings(): AppSettings
    fun systemSettings(): SystemSettings
    fun screenUtils(): ScreenUtils
    fun gameModeUtils(): GameModeUtils
}
