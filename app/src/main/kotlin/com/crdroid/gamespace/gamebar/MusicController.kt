/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.gamebar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.mutableStateOf
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MusicController @Inject constructor(@ApplicationContext private val context: Context) {

    private val audioManager = context.getSystemService(AudioManager::class.java)!!
    private val sessionManager = context.getSystemService(MediaSessionManager::class.java)!!
    private val handler = Handler(Looper.getMainLooper())

    val hasActiveMedia = mutableStateOf(false)
    val title = mutableStateOf("")
    val artist = mutableStateOf("")
    val albumArt = mutableStateOf<Bitmap?>(null)
    val appIcon = mutableStateOf<Drawable?>(null)
    val isPlaying = mutableStateOf(false)

    private var activeController: MediaController? = null
    private var registered = false

    private val sessionCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = updateMetadata(metadata)

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            isPlaying.value = state?.state == PlaybackState.STATE_PLAYING
        }

        override fun onSessionDestroyed() = refreshSessions()
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { setController(pickController(it)) }

    fun register() {
        if (registered) return
        registered = runCatching {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, null, handler)
        }.isSuccess
        refreshSessions()
    }

    fun unregister() {
        if (registered) {
            runCatching { sessionManager.removeOnActiveSessionsChangedListener(sessionsListener) }
            registered = false
        }
        setController(null)
    }

    fun togglePlayPause() {
        val controls = activeController?.transportControls
        when {
            controls == null -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            isPlaying.value -> controls.pause()
            else -> controls.play()
        }
    }

    fun skipToPrevious() {
        activeController?.transportControls?.skipToPrevious()
            ?: sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    fun skipToNext() {
        activeController?.transportControls?.skipToNext()
            ?: sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    private fun refreshSessions() {
        val sessions = runCatching { sessionManager.getActiveSessions(null) }.getOrNull()
        setController(pickController(sessions))
    }

    // Prefer what is playing, otherwise the most recent session
    private fun pickController(controllers: List<MediaController>?): MediaController? =
        controllers?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers?.firstOrNull()

    private fun setController(controller: MediaController?) {
        if (controller?.sessionToken == activeController?.sessionToken) return
        activeController?.unregisterCallback(sessionCallback)
        activeController = controller
        if (controller == null) {
            hasActiveMedia.value = false
            isPlaying.value = false
            albumArt.value = null
            appIcon.value = null
            return
        }
        controller.registerCallback(sessionCallback, handler)
        appIcon.value = runCatching {
            context.packageManager.getApplicationIcon(controller.packageName)
        }.getOrNull()
        updateMetadata(controller.metadata)
        isPlaying.value = controller.playbackState?.state == PlaybackState.STATE_PLAYING
    }

    private fun updateMetadata(metadata: MediaMetadata?) {
        title.value = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        artist.value = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        albumArt.value = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        hasActiveMedia.value = title.value.isNotEmpty()
    }

    private fun sendMediaKey(keyCode: Int) {
        val time = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(time, time, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(time, time, KeyEvent.ACTION_UP, keyCode, 0))
    }
}
