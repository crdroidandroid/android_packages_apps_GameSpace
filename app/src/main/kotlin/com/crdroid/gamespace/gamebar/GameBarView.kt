/*
 * Copyright (C) 2025-2026 AxionOS
 *               2026 Lunaris AOSP
 *               2026 crDroid Android Project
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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.gamebar

import com.crdroid.gamespace.R
import kotlin.math.abs
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.android.compose.animation.scene.SceneTransitionLayout
import com.android.compose.animation.scene.SwipeDetector
import com.android.compose.animation.scene.rememberMutableSceneTransitionLayoutState

private const val PILL_WIDTH_DP = 56
private const val PILL_BUTTON_SIZE_DP = 44
private const val NOTCH_WIDTH_DP = 14
private const val NOTCH_HEIGHT_DP = 36
private const val NOTCH_CHEVRON_SIZE_DP = 10
private const val NOTCH_TOUCH_WIDTH_DP = 28
private const val DRAG_THRESHOLD_DP = 12

@Composable
fun GameBarView(
    showFps: Boolean,
    fpsText: String,
    isLocked: Boolean,
    isIdle: Boolean,
    idleAlpha: Float,
    dockedOnLeft: Boolean,
    mapperEnabled: Boolean,
    onShowPanel: () -> Unit,
    onToggleLock: () -> Unit,
    onMapControls: () -> Unit,
    pillExpanded: Boolean,
    barTopPx: Int,
    onToggleFps: () -> Unit,
    onExpanded: () -> Unit,
    onCollapsed: () -> Unit,
    collapseRequestKey: Int,
    onDragStart: () -> Pair<Int, Int>,
    onDragUpdate: (Int, Int) -> Unit,
    onDragEnd: (Int, Int) -> Unit,
) {
    val state = rememberMutableSceneTransitionLayoutState(
        initialScene = GameBarScenes.Pill,
        transitions = GameBarTransitions,
    )
    val scope = rememberCoroutineScope()
    val noSwipe = remember {
        object : SwipeDetector {
            override fun detectSwipe(change: PointerInputChange) = false
        }
    }

    val animatedPillAlpha by animateFloatAsState(
        targetValue = if (isIdle) idleAlpha else 1f,
        label = "pillAlpha",
    )

    LaunchedEffect(collapseRequestKey) {
        if (collapseRequestKey > 0) {
            state.setTargetScene(GameBarScenes.Pill, scope)
            onCollapsed()
        }
    }

    var startWindowX by remember { mutableIntStateOf(0) }
    var startWindowY by remember { mutableIntStateOf(0) }
    var accDragX by remember { mutableFloatStateOf(0f) }
    var accDragY by remember { mutableFloatStateOf(0f) }
    var repositioning by remember { mutableStateOf(false) }

    val pointerModifier = Modifier
        .pointerInput(dockedOnLeft) {
            val dragThresholdPx = DRAG_THRESHOLD_DP.dp.toPx()
            detectDragGestures(
                onDragStart = { _ ->
                    val pos = onDragStart()
                    startWindowX = pos.first
                    startWindowY = pos.second
                    accDragX = 0f
                    accDragY = 0f
                    repositioning = false
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    accDragX += dragAmount.x
                    accDragY += dragAmount.y
                    if (!repositioning &&
                        (abs(accDragY) > dragThresholdPx || abs(accDragX) > dragThresholdPx)
                    ) {
                        repositioning = true
                    }
                    if (repositioning) {
                        onDragUpdate(
                            startWindowX + accDragX.toInt(),
                            startWindowY + accDragY.toInt(),
                        )
                    }
                },
                onDragEnd = {
                    if (repositioning) {
                        onDragEnd(
                            startWindowX + accDragX.toInt(),
                            startWindowY + accDragY.toInt(),
                        )
                    } else {
                        onDragEnd(startWindowX, startWindowY)
                    }
                },
                onDragCancel = {
                    onDragEnd(startWindowX, startWindowY)
                },
            )
        }

    val density = LocalDensity.current
    val barTopDp = with(density) { barTopPx.toDp() }

    val sceneContent = @Composable {
        SceneTransitionLayout(
            state = state,
            swipeDetector = noSwipe,
        ) {
            scene(GameBarScenes.Pill) {
                PillTab(
                    dockedOnLeft = dockedOnLeft,
                    showFps = showFps,
                    fpsText = fpsText,
                    idleAlpha = animatedPillAlpha,
                    pointerModifier = pointerModifier,
                    onTap = {
                        state.setTargetScene(GameBarScenes.VerticalPill, scope)
                        onExpanded()
                    },
                    modifier = Modifier.element(GameBarElements.PillContent),
                )
            }
            scene(GameBarScenes.VerticalPill) {
                VerticalPill(
                    isLocked = isLocked,
                    mapperEnabled = mapperEnabled,
                    dockedOnLeft = dockedOnLeft,
                    showFps = showFps,
                    onToggleFps = onToggleFps,
                    onShowPanel = onShowPanel,
                    onToggleLock = onToggleLock,
                    onMapControls = onMapControls,
                    modifier = Modifier.element(GameBarElements.VerticalPillContent),
                )
            }
        }
    }

    if (pillExpanded) {
        val dismissAlignment = if (dockedOnLeft) AbsoluteAlignment.TopLeft else AbsoluteAlignment.TopRight
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        state.setTargetScene(GameBarScenes.Pill, scope)
                        onCollapsed()
                    },
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = barTopDp),
                contentAlignment = dismissAlignment,
            ) {
                sceneContent()
            }
        }
    } else {
        sceneContent()
    }
}

private const val FPS_CIRCLE_SIZE_DP = 32

@Composable
private fun PillTab(
    dockedOnLeft: Boolean,
    showFps: Boolean,
    fpsText: String,
    idleAlpha: Float,
    pointerModifier: Modifier,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    if (showFps) {
        Box(
            modifier = modifier
                .size(FPS_CIRCLE_SIZE_DP.dp)
                .alpha(idleAlpha)
                .then(pointerModifier)
                .pointerInput(onTap) { detectTapGestures(onTap = { onTap() }) }
                .border(1.dp, colors.primary.copy(alpha = 0.5f), CircleShape)
                .clip(CircleShape)
                .background(LocalOverlayColors.current.panel),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = fpsText,
                color = colors.primary,
                style = MaterialTheme.typography.labelMediumEmphasized,
                maxLines = 1,
            )
        }
    } else {
        val notchShape = if (dockedOnLeft) {
            AbsoluteRoundedCornerShape(topRightPercent = 100, bottomRightPercent = 100)
        } else {
            AbsoluteRoundedCornerShape(topLeftPercent = 100, bottomLeftPercent = 100)
        }
        Box(
            modifier = modifier
                .width(NOTCH_TOUCH_WIDTH_DP.dp)
                .height(NOTCH_HEIGHT_DP.dp)
                .then(pointerModifier)
                .pointerInput(onTap) { detectTapGestures(onTap = { onTap() }) },
            contentAlignment = if (dockedOnLeft) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight,
        ) {
            Box(
                modifier = Modifier
                    .width(NOTCH_WIDTH_DP.dp)
                    .height(NOTCH_HEIGHT_DP.dp)
                    .alpha(idleAlpha)
                    .border(0.5.dp, colors.outlineVariant, notchShape)
                    .clip(notchShape)
                    .background(LocalOverlayColors.current.panel),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(
                        if (dockedOnLeft) R.drawable.ic_arrow_left
                        else R.drawable.ic_arrow_right
                    ),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(NOTCH_CHEVRON_SIZE_DP.dp),
                )
            }
        }
    }
}

@Composable
private fun VerticalPill(
    isLocked: Boolean,
    mapperEnabled: Boolean,
    dockedOnLeft: Boolean,
    showFps: Boolean,
    onToggleFps: () -> Unit,
    onShowPanel: () -> Unit,
    onToggleLock: () -> Unit,
    onMapControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .absolutePadding(
                left = if (dockedOnLeft) 12.dp else 0.dp,
                right = if (dockedOnLeft) 0.dp else 12.dp,
            )
            .width(PILL_WIDTH_DP.dp)
            .clip(CircleShape)
            .background(LocalOverlayColors.current.panel)
            .border(1.dp, LocalOverlayColors.current.edge, CircleShape)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PillButton(
            icon = R.drawable.ic_fps,
            contentDescription = stringResource(R.string.tile_fps_info),
            checked = showFps,
            onClick = onToggleFps,
        )
        PillButton(
            icon = R.drawable.materialsymbols_ic_dashboard_rounded_filled,
            contentDescription = stringResource(R.string.settings_title),
            onClick = onShowPanel,
        )
        PillButton(
            icon = if (isLocked) R.drawable.materialsymbols_ic_lock_rounded_filled
            else R.drawable.materialsymbols_ic_lock_open_rounded_filled,
            contentDescription = stringResource(R.string.lock_gesture_title),
            checked = isLocked,
            onClick = onToggleLock,
        )
        if (mapperEnabled) {
            PillButton(
                icon = R.drawable.materialsymbols_ic_sports_esports_rounded_filled,
                contentDescription = stringResource(R.string.mapper_map_controls),
                onClick = onMapControls,
            )
        }
    }
}

@Composable
private fun PillButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    checked: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (checked) colors.primary else LocalOverlayColors.current.surfaceEffect1,
        label = "pill_button_color",
    )
    val corner by animateDpAsState(
        if (checked) 14.dp else (PILL_BUTTON_SIZE_DP / 2).dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pill_button_shape",
    )
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(PILL_BUTTON_SIZE_DP.dp)
            .semantics { this.contentDescription = contentDescription },
        shape = RoundedCornerShape(corner),
        color = container,
        contentColor = if (checked) colors.onPrimary else colors.onSurfaceVariant,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
