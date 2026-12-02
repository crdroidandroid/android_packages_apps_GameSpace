/*
 * Copyright (C) 2026 crDroid Android Project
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
package io.chaldeaprjkt.gamespace.gamebar

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.RemoteException
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import io.chaldeaprjkt.gamespace.data.AppSettings
import javax.inject.Inject

@AndroidEntryPoint(Service::class)
class ThreeFingerStateService : Hilt_ThreeFingerStateService() {
    @Inject lateinit var appSettings: AppSettings

    private val messenger = Messenger(Handler(Looper.getMainLooper()) { msg ->
        if (msg.what == MSG_QUERY) reply(msg.replyTo)
        true
    })

    private fun reply(target: Messenger?) {
        target ?: return
        val game = gamePackage
        val data = Bundle().apply {
            putString(KEY_GAME_PACKAGE, game)
            putBoolean(KEY_SUPPRESSED, game != null && appSettings.noThreeScreenshot)
        }
        try {
            target.send(Message.obtain(null, MSG_STATE).apply { this.data = data })
        } catch (e: RemoteException) {
            Log.w(TAG, "Unable to reply three-finger state", e)
        }
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    companion object {
        private const val TAG = "ThreeFingerState"
        // Must match GameSpaceThreeFingerController.
        private const val ACTION_CHANGED =
            "io.chaldeaprjkt.gamespace.action.THREE_FINGER_STATE_CHANGED"
        private const val MSG_QUERY = 1
        private const val MSG_STATE = 2
        private const val KEY_SUPPRESSED = "suppressed"
        private const val KEY_GAME_PACKAGE = "game_package"

        @Volatile
        var gamePackage: String? = null
            private set

        fun update(context: Context, game: String?) {
            gamePackage = game
            notifyChanged(context)
        }

        fun notifyChanged(context: Context) {
            context.sendBroadcastAsUser(
                Intent(ACTION_CHANGED).setPackage("android"), Process.myUserHandle()
            )
        }
    }
}
