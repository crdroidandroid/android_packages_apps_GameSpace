/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.gamebar

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

// Telecom owns the call route, so ask it for the speaker on calls answered from the game
@Suppress("DEPRECATION")
class InGameCallRouteService : InCallService() {
    private val undecidedCalls = mutableSetOf<Call>()

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) = decide(call)
    }

    override fun onCallAdded(call: Call) {
        undecidedCalls += call
        call.registerCallback(callCallback)
        decide(call)
    }

    override fun onCallRemoved(call: Call) = forget(call)

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        undecidedCalls.toList().forEach(::decide)
    }

    private fun decide(call: Call) {
        if (call !in undecidedCalls || call.details.state != Call.STATE_ACTIVE) return
        val audioState = callAudioState ?: return
        if (CallListener.consumeInGameAnswer() &&
            audioState.route == CallAudioState.ROUTE_EARPIECE &&
            audioState.supportedRouteMask and HEADSET_ROUTES == 0
        ) {
            setAudioRoute(CallAudioState.ROUTE_SPEAKER)
        }
        forget(call)
    }

    private fun forget(call: Call) {
        undecidedCalls -= call
        call.unregisterCallback(callCallback)
    }

    private companion object {
        const val HEADSET_ROUTES = CallAudioState.ROUTE_BLUETOOTH or CallAudioState.ROUTE_WIRED_HEADSET
    }
}
