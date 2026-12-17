/*
 * Copyright (C) 2020 The exTHmUI Open Source Project
 * Copyright (C) 2021 AOSP-Krypton Project
 * Copyright (C) 2022 Nameless-AOSP Project
 * Copyright (C) 2023 the risingOS Android Project
 * Copyright (C) 2025 AxionOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.gamebar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener 
import android.telephony.TelephonyManager
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.utils.dp as extDp
import com.crdroid.gamespace.utils.repeatWhenAttached
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlin.math.ceil

@ServiceScoped
class CallListener @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appSettings: AppSettings,
) {
    private val audioManager = context.getSystemService(AudioManager::class.java)!!
    private val telephonyManager = context.getSystemService(TelephonyManager::class.java)!!
    private val telecomManager = context.getSystemService(TelecomManager::class.java)!!
    private val windowManager = context.getSystemService(WindowManager::class.java)!!

    private val callsMode get() = appSettings.callsMode
    private val callOverlayEnabled get() = appSettings.callOverlayEnabled

    private var isGameActive = false
    private var isListening = false
    private var pendingInGameAnswer = false
    private var speakerForcedByUs = false

    private val handler = Handler(Looper.getMainLooper())
    private var autoHandleAction: Runnable? = null

    private var ringerOverlay: ComposeView? = null
    private var isOverlayShowing = false

    @Suppress("DEPRECATION")
    private val phoneStateListener = object : PhoneStateListener() {
        override fun onCallStateChanged(state: Int, incomingNumber: String?) {
            val number = incomingNumber.orEmpty()
            when (state) {
                TelephonyManager.CALL_STATE_RINGING -> if (isGameActive) handleIncomingCall(number)
                TelephonyManager.CALL_STATE_OFFHOOK -> handleOffhookState()
                TelephonyManager.CALL_STATE_IDLE -> handleIdleState()
            }
        }
    }

    fun init() {
        isGameActive = true
        startListening()
    }

    fun destroy() {
        isGameActive = false
        pendingInGameAnswer = false
        cancelAutoHandle()
        dismissRingerOverlay(immediate = true)
        // Keep listening until the call ends so the speaker route we set can be cleared
        if (!speakerForcedByUs) stopListening()
    }

    fun release() {
        isGameActive = false
        pendingInGameAnswer = false
        cancelAutoHandle()
        dismissRingerOverlay(immediate = true)
        clearSpeakerOverride()
        stopListening()
    }

    private fun startListening() {
        if (isListening) return
        isListening = true
        @Suppress("DEPRECATION")
        telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE)
    }

    private fun stopListening() {
        if (!isListening) return
        isListening = false
        @Suppress("DEPRECATION")
        telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE)
    }

    private fun handleIncomingCall(incomingNumber: String) {
        val displayName = lookupContactName(incomingNumber).ifEmpty { incomingNumber }
        val answer = when (callsMode) {
            1 -> true
            2 -> false
            else -> null
        }
        val delayMs = appSettings.callsDelay * 1000L
        if (answer != null && delayMs <= 0) {
            autoHandle(answer, displayName)
            return
        }

        val auto = answer?.let {
            AutoHandle(it, SystemClock.uptimeMillis() + delayMs, delayMs).also { auto ->
                scheduleAutoHandle(auto, displayName)
            }
        }
        if (callOverlayEnabled) {
            showRingerOverlay(incomingNumber, auto)
        }
    }

    private fun scheduleAutoHandle(auto: AutoHandle, displayName: String) {
        cancelAutoHandle()
        autoHandleAction = Runnable {
            autoHandleAction = null
            if (telecomManager.isRinging) autoHandle(auto.answer, displayName)
        }.also { handler.postAtTime(it, auto.deadline) }
    }

    private fun cancelAutoHandle() {
        autoHandleAction?.let { handler.removeCallbacks(it) }
        autoHandleAction = null
    }

    private fun autoHandle(answer: Boolean, displayName: String) {
        if (answer) {
            pendingInGameAnswer = true
            telecomManager.acceptRingingCall()
        } else {
            telecomManager.endCall()
        }
        Toast.makeText(
            context,
            context.getString(
                if (answer) R.string.in_game_calls_received_number
                else R.string.in_game_calls_rejected_number,
                displayName
            ),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun handleOffhookState() {
        cancelAutoHandle()
        dismissRingerOverlay()

        // Only calls answered from the game get routed, not ones the user placed or picked up
        val answeredInGame = pendingInGameAnswer
        pendingInGameAnswer = false
        if (!answeredInGame) return

        if (isHeadsetPluggedIn()) {
            clearSpeakerOverride()
            return
        }
        val speaker = audioManager.availableCommunicationDevices
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        if (speaker != null && audioManager.setCommunicationDevice(speaker)) {
            speakerForcedByUs = true
        }
    }

    private fun handleIdleState() {
        cancelAutoHandle()
        pendingInGameAnswer = false
        dismissRingerOverlay()
        clearSpeakerOverride()
        if (!isGameActive) stopListening()
    }

    private fun clearSpeakerOverride() {
        if (!speakerForcedByUs) return
        speakerForcedByUs = false
        audioManager.clearCommunicationDevice()
    }

    private fun isHeadsetPluggedIn(): Boolean {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return devices.any { it.type in HEADSET_TYPES }
    }

    private fun lookupContactName(phoneNumber: String): String {
        if (phoneNumber.isBlank()) return ""
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
            } ?: ""
        } catch (_: SecurityException) {
            ""
        }
    }

    private fun showRingerOverlay(incomingNumber: String, auto: AutoHandle?) {
        if (isOverlayShowing) return

        val sidebarX = appSettings.x

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = if (sidebarX < 0)
                Gravity.TOP or Gravity.RIGHT
            else
                Gravity.TOP or Gravity.LEFT
            x = 1
            y = appSettings.y - 71.extDp
        }

        val callerPhoto = loadContactPhoto(context, incomingNumber)
        val callerName = lookupContactName(incomingNumber).ifEmpty { incomingNumber }
            .ifEmpty { context.getString(R.string.in_game_call_unknown) }

        ringerOverlay = ComposeView(context).apply {
            repeatWhenAttached {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    setViewCompositionStrategy(
                        ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
                    )
                    setContent {
                        MaterialExpressiveTheme(
                            colorScheme = dynamicDarkColorScheme(context),
                            motionScheme = MotionScheme.expressive(),
                        ) {
                            CallOverlay(
                                callerName = callerName,
                                onAccept = {
                                    cancelAutoHandle()
                                    pendingInGameAnswer = true
                                    telecomManager.acceptRingingCall()
                                    dismissRingerOverlay()
                                },
                                onReject = {
                                    cancelAutoHandle()
                                    telecomManager.endCall()
                                    dismissRingerOverlay()
                                },
                                onDismiss = {
                                    cancelAutoHandle()
                                    dismissRingerOverlay()
                                },
                                alignRight = sidebarX < 0,
                                onDismissAnimation = {
                                    delay(0)
                                },
                                callerPhoto = callerPhoto,
                                auto = auto,
                            )
                        }
                    }
                }
            }
        }
        windowManager.addView(ringerOverlay, layoutParams)
        isOverlayShowing = true
    }

    private fun dismissRingerOverlay(immediate: Boolean = false) {
        val overlay = ringerOverlay ?: return
        try {
            windowManager.removeView(overlay)
        } catch (_: IllegalArgumentException) {

        }
        ringerOverlay = null
        isOverlayShowing = false
    }

    private fun loadContactPhoto(context: Context, phoneNumber: String): ImageBitmap? {
        if (phoneNumber.isBlank()) return null
        val resolver = context.contentResolver
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        return try {
            resolver.query(uri, arrayOf(ContactsContract.PhoneLookup.PHOTO_URI), null, null, null)
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) return null
                    val photoUri = cursor.getString(0) ?: return null
                    resolver.openInputStream(Uri.parse(photoUri))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }
        } catch (_: SecurityException) {
            null
        }
    }
}

data class AutoHandle(val answer: Boolean, val deadline: Long, val durationMs: Long)

private val HEADSET_TYPES = setOf(
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_BLE_BROADCAST,
    AudioDeviceInfo.TYPE_HEARING_AID,
)

@Composable
fun CallOverlay(
    callerName: String,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit,
    alignRight: Boolean,
    onDismissAnimation: suspend () -> Unit,
    callerPhoto: ImageBitmap? = null,
    auto: AutoHandle? = null,
) {
    var isVisible by remember { mutableStateOf(false) }
    val autoProgress = remember(auto) {
        Animatable(auto?.let { remainingMs(it) / it.durationMs.toFloat() } ?: 0f)
    }
    LaunchedEffect(auto) {
        if (auto != null) {
            autoProgress.animateTo(0f, tween(remainingMs(auto).toInt(), easing = LinearEasing))
        }
    }
    val secondsLeft by remember(auto) {
        derivedStateOf { auto?.let { ceil(autoProgress.value * it.durationMs / 1000f).toInt() } ?: 0 }
    }
    val subtitle = when {
        auto == null || secondsLeft <= 0 -> stringResource(R.string.in_game_call_incoming)
        auto.answer -> stringResource(R.string.in_game_call_answering_in, secondsLeft)
        else -> stringResource(R.string.in_game_call_rejecting_in, secondsLeft)
    }
    var isDismissing by remember { mutableStateOf(false) }
    var btnPressed by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = when {
            isDismissing -> 0f
            isVisible -> 1f
            else -> 0f
        },
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "shrink_scale"
    )

    val fadeAlpha by animateFloatAsState(
        targetValue = if (isDismissing) 0f else 1f,
        animationSpec = tween(250),
        label = "fade"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val buttonScale by animateFloatAsState(
        targetValue = if (btnPressed) 0.85f else 1f,
        animationSpec = tween(100, easing = LinearOutSlowInEasing),
        label = "button_press"
    )

    var showPhoto by remember { mutableStateOf(false) }
    var acceptAlpha by remember { mutableStateOf(1f) }
    var photoAlpha by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        isVisible = true
        while (isVisible) {
            showPhoto = false
            acceptAlpha = 1f
            photoAlpha = 0f
            delay(1500)

            animate(
                initialValue = 1f,
                targetValue = 0f,
                animationSpec = tween(500)
            ) { value, _ -> acceptAlpha = value }
            showPhoto = true

            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(500)
            ) { value, _ -> photoAlpha = value }

            delay(1500)

            animate(
                initialValue = 1f,
                targetValue = 0f,
                animationSpec = tween(500)
            ) { value, _ -> photoAlpha = value }
        }
    }

    LaunchedEffect(isDismissing) {
        if (isDismissing) {
            isVisible = false
            delay(250)
            onDismissAnimation()
        }
    }

    // The window sits on an absolute side, so keep the name card inward in RTL too
    Row(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                alpha = fadeAlpha
            ),
        horizontalArrangement = Arrangement.Absolute.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alignRight) CallerNameCard(callerName, subtitle, visible = isVisible && !isDismissing, fromRight = true)
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(12.dp)
                .shadow(8.dp, CircleShape)
        ) {
            IconButton(
                onClick = {
                    btnPressed = true
                    onReject()
                    isDismissing = true
                },
                modifier = Modifier
                    .size(56.dp)
                    .scale(buttonScale)
                    .clip(CircleShape)
                    .background(Color(0xFFEF5350))
                    .countdownRing { if (auto?.answer == false) autoProgress.value else 0f }
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cd_reject),
                    tint = Color.White.copy(alpha = pulseAlpha),
                    modifier = Modifier.size(28.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .countdownRing { if (auto?.answer == true) autoProgress.value else 0f },
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = {
                        btnPressed = true
                        onAccept()
                        isDismissing = true
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = acceptAlpha }
                        .scale(buttonScale)
                        .clip(CircleShape)
                        .background(Color(0xFF4CAF50))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = stringResource(R.string.cd_accept),
                        tint = Color.White.copy(alpha = pulseAlpha),
                        modifier = Modifier.size(28.dp)
                    )
                }

                callerPhoto?.let { photo ->
                    IconButton(
                        onClick = {
                            btnPressed = true
                            onAccept()
                            isDismissing = true
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = photoAlpha }
                            .scale(buttonScale)
                            .clip(CircleShape)
                    ) {
                        Image(
                            bitmap = photo,
                            contentDescription = stringResource(R.string.cd_caller_photo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable {
                        isDismissing = true
                        onDismiss()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_dismiss),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (!alignRight) CallerNameCard(callerName, subtitle, visible = isVisible && !isDismissing, fromRight = false)
    }
}

@Composable
private fun CallerNameCard(callerName: String, subtitle: String, visible: Boolean, fromRight: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(spring(stiffness = Spring.StiffnessLow)) { if (fromRight) it else -it } +
            fadeIn(),
        exit = slideOutHorizontally(spring(stiffness = Spring.StiffnessLow)) { if (fromRight) it else -it } +
            fadeOut(),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 180.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = callerName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun remainingMs(auto: AutoHandle): Long =
    (auto.deadline - SystemClock.uptimeMillis()).coerceIn(0L, auto.durationMs)

private fun Modifier.countdownRing(progress: () -> Float): Modifier = drawWithContent {
    drawContent()
    val fraction = progress()
    if (fraction <= 0f) return@drawWithContent
    val stroke = 3.dp.toPx()
    drawArc(
        color = Color.White,
        startAngle = -90f,
        sweepAngle = 360f * fraction,
        useCenter = false,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
}
