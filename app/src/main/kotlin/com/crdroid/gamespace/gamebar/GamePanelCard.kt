/*
 * Copyright (C) 2025 AxionOS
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
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalAnimationApi::class, ExperimentalFoundationApi::class)

package com.crdroid.gamespace.gamebar

import android.app.GameManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.UserHandle
import android.text.format.DateFormat
import android.util.Log
import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.collection.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.EnergySavingsLeaf
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.android.settingslib.display.BrightnessUtils.GAMMA_SPACE_MAX
import com.android.settingslib.display.BrightnessUtils.GAMMA_SPACE_MIN
import com.android.settingslib.display.BrightnessUtils.convertLinearToGammaFloat
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.data.SystemSettings
import com.crdroid.gamespace.gamebar.brightness.BrightnessInteractor
import com.crdroid.gamespace.gamebar.fps.FpsInteractor
import com.crdroid.gamespace.gamebar.fps.FpsStability
import com.crdroid.gamespace.gamebar.tiles.DragTileData
import com.crdroid.gamespace.gamebar.tiles.DragType
import com.crdroid.gamespace.gamebar.tiles.TileAction
import com.crdroid.gamespace.gamebar.tiles.TileDragDropState
import com.crdroid.gamespace.gamebar.tiles.TileRepository
import com.crdroid.gamespace.gamebar.tiles.dragAndDropActiveGrid
import com.crdroid.gamespace.gamebar.tiles.dragAndDropAvailableTileSource
import com.crdroid.gamespace.gamebar.tiles.dragAndDropAvailableZone
import com.crdroid.gamespace.gamebar.tiles.dragAndDropTileSource
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTonalIconButton
import com.crdroid.gamespace.utils.GameModeUtils
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

private const val TAG = "GamePanelCard"
private const val TILE_COLUMNS = 4
private const val TILE_ROWS = 2

private val PanelWidth = 320.dp
private val PanelShape = RoundedCornerShape(28.dp)
private val SectionShape = RoundedCornerShape(20.dp)
private val TileHeight = 56.dp
private val TileCellHeight = 76.dp
private val SliderButtonSize = 52.dp
private val SliderThumbGap = 6.dp
private const val HAPTIC_SEGMENTS = 50
private const val LATENCY_INTERVAL_MS = 2000L
private const val HIGH_LATENCY_MS = 150

@Composable
fun GamePanelCard(
    interactor: BrightnessInteractor,
    fpsInteractor: FpsInteractor,
    musicController: MusicController,
    appSettings: AppSettings,
    apps: List<AppInfo>,
    gameModeUtils: GameModeUtils,
    systemSettings: SystemSettings,
    tileRepository: TileRepository,
    onDismiss: () -> Unit,
    maxHeight: Dp = Dp.Unspecified,
) {
    val context = LocalContext.current
    val packageName = gameModeUtils.activeGame?.packageName
    val gameInfo = remember(packageName) {
        packageName?.let { pkg ->
            runCatching {
                val pm = context.packageManager
                val info = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(info).toString() to pm.getApplicationIcon(info)
            }.getOrNull()
        }
    }
    val selectedMode = fromSystemGameMode(gameModeUtils.activeGame?.mode ?: GameManager.GAME_MODE_STANDARD)
    var editing by remember { mutableStateOf(false) }

    val resolvedMaxHeight = if (maxHeight != Dp.Unspecified) maxHeight else {
        (LocalConfiguration.current.screenHeightDp - 64).dp
    }
    val forward = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1

    Surface(
        modifier = Modifier
            .width(PanelWidth)
            .heightIn(max = resolvedMaxHeight),
        shape = PanelShape,
        color = LocalOverlayColors.current.panel,
        border = BorderStroke(1.dp, LocalOverlayColors.current.edge),
    ) {
        AnimatedContent(
            targetState = editing,
            transitionSpec = {
                val direction = if (targetState) forward else -forward
                (fadeIn(tween(170, delayMillis = 35)) +
                    slideInHorizontally(tween(225)) { direction * it / 10 })
                    .togetherWith(fadeOut(tween(110)) +
                        slideOutHorizontally(tween(170)) { -direction * it / 12 })
                    .using(SizeTransform(clip = true))
            },
            label = "panel_screen",
        ) { isEditing ->
            if (isEditing) {
                TileEditPanel(
                    tileRepository = tileRepository,
                    onClose = { editing = false },
                )
            } else {
                PanelDashboard(
                    title = gameInfo?.first ?: stringResource(R.string.settings_title),
                    icon = gameInfo?.second,
                    apps = apps,
                    selectedMode = selectedMode,
                    onModeChange = { mode ->
                        gameModeUtils.setActiveGameMode(systemSettings, mode.toSystemGameMode())
                    },
                    interactor = interactor,
                    fpsInteractor = fpsInteractor,
                    musicController = musicController,
                    appSettings = appSettings,
                    tileRepository = tileRepository,
                    onEdit = { editing = true },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun PanelDashboard(
    title: String,
    icon: Drawable?,
    apps: List<AppInfo>,
    selectedMode: GameMode,
    onModeChange: (GameMode) -> Unit,
    interactor: BrightnessInteractor,
    fpsInteractor: FpsInteractor,
    musicController: MusicController,
    appSettings: AppSettings,
    tileRepository: TileRepository,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PanelHeader(title, icon, onEdit, onDismiss)
        PanelStatus(selectedMode, appSettings.heatWarningTemp.takeIf { appSettings.heatWarning })
        if (apps.isNotEmpty()) {
            QuickStartAppStrip(apps, onDismiss)
        }
        if (tileRepository.isBoostMemoryVisible.value) {
            BoostButton(tileRepository::boostMemory)
        }
        if (tileRepository.isFpsGraphVisible.value) {
            FpsGraph(interactor = fpsInteractor)
        }
        if (tileRepository.isProfilesVisible.value) {
            GameModeSelector(selectedMode, onModeChange)
        }
        if (tileRepository.isBrightnessVisible.value) {
            BrightnessSlider(interactor)
        }
        if (tileRepository.isMusicControlsVisible.value) {
            MusicControlsCard(musicController)
        }
        TileGrid(tileRepository)
        if (tileRepository.isCrosshairEnabled.value) {
            CrosshairCard(appSettings)
        }
    }
}

@Composable
private fun PanelHeader(
    title: String,
    icon: Drawable?,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) {
            Image(
                painter = rememberDrawablePainter(icon),
                contentDescription = null,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = rememberCurrentTime(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        GameSpaceTonalIconButton(
            icon = R.drawable.materialsymbols_ic_edit_rounded_filled,
            contentDescription = stringResource(R.string.cd_edit_tiles),
            onClick = onEdit,
        )
        GameSpaceTonalIconButton(
            icon = R.drawable.materialsymbols_ic_close_rounded_filled,
            contentDescription = stringResource(R.string.cd_dismiss),
            onClick = onDismiss,
        )
    }
}

@Composable
private fun PanelStatus(mode: GameMode, hotTempC: Int?) {
    val battery = rememberBatteryInfo()
    val context = LocalContext.current
    val latencyMs by produceState<Int?>(null) {
        while (true) {
            value = withContext(Dispatchers.IO) { LatencyProbe.measureMs(context) }
            delay(LATENCY_INTERVAL_MS)
        }
    }
    val batteryIcon = when {
        battery.charging -> R.drawable.materialsymbols_ic_battery_charging_full_rounded_filled
        battery.level >= 90 -> R.drawable.materialsymbols_ic_battery_android_full_rounded_filled
        battery.level >= 70 -> R.drawable.materialsymbols_ic_battery_android_4_rounded_filled
        battery.level >= 50 -> R.drawable.materialsymbols_ic_battery_android_3_rounded_filled
        battery.level >= 30 -> R.drawable.materialsymbols_ic_battery_android_2_rounded_filled
        battery.level >= 10 -> R.drawable.materialsymbols_ic_battery_android_1_rounded_filled
        else -> R.drawable.materialsymbols_ic_battery_android_0_rounded_filled
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (battery.level >= 0) {
            StatusChip(painterResource(batteryIcon), "${battery.level}%")
        }
        StatusChip(
            painterResource(R.drawable.materialsymbols_ic_device_thermostat_rounded_filled),
            "${battery.temperatureC.roundToInt()}°",
            alert = hotTempC != null && battery.temperatureC >= hotTempC,
        )
        latencyMs?.let {
            StatusChip(
                painterResource(R.drawable.materialsymbols_ic_network_ping_rounded_filled),
                stringResource(R.string.latency_ms, it),
                alert = it >= HIGH_LATENCY_MS,
            )
        }
        StatusChip(
            rememberVectorPainter(mode.icon),
            stringResource(mode.label),
            highlighted = true,
        )
    }
}

@Composable
private fun StatusChip(icon: Painter, text: String, highlighted: Boolean = false, alert: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = when {
            alert -> colors.errorContainer
            highlighted -> colors.secondaryContainer
            else -> LocalOverlayColors.current.surfaceEffect1
        },
        contentColor = when {
            alert -> colors.onErrorContainer
            highlighted -> colors.onSecondaryContainer
            else -> colors.onSurfaceVariant
        },
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun BoostButton(onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Icon(
            painterResource(R.drawable.materialsymbols_ic_speed_rounded_filled),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.tile_boost_memory), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TileGrid(tileRepository: TileRepository) {
    val tiles = tileRepository.tiles
    val pages by remember(tiles) {
        derivedStateOf {
            tiles.chunked(TILE_COLUMNS * TILE_ROWS)
        }
    }
    if (pages.isEmpty()) return
    val pagerState = rememberPagerState { pages.size }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            pageSpacing = 8.dp,
            key = { "page_$it" },
        ) { pageIndex ->
            val pageTiles = pages.getOrNull(pageIndex).orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TileCellHeight * TILE_ROWS + 6.dp * (TILE_ROWS - 1)),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pageTiles.chunked(TILE_COLUMNS).forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowTiles.forEach { tile ->
                            key(tile.id) {
                                TileButton(tile, Modifier.weight(1f).height(TileCellHeight))
                            }
                        }
                        repeat(TILE_COLUMNS - rowTiles.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (pages.size > 1) {
            PageIndicator(pages.size, pagerState.currentPage, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun PageIndicator(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { index ->
            val selected = index == current
            val width by animateDpAsState(
                if (selected) 16.dp else 6.dp,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "page_indicator",
            )
            Box(
                Modifier
                    .size(width = width, height = 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                    )
            )
        }
    }
}

@Composable
fun TileButton(tile: TileAction, modifier: Modifier = Modifier) {
    val isEnabled by tile.observeEnabled()
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val background by animateColorAsState(
        if (isEnabled) colors.primary else LocalOverlayColors.current.surfaceEffect1,
        label = "tile_color",
    )
    val content by animateColorAsState(
        if (isEnabled) colors.onPrimary else colors.onSurface,
        label = "tile_content",
    )
    val corner by animateDpAsState(
        if (isEnabled) 24.dp else TileHeight / 2,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "tile_shape",
    )
    val scale by animateFloatAsState(
        if (isPressed) 0.92f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "tile_scale",
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            onClick = {
                view.performHapticFeedback(
                    if (isEnabled) HapticFeedbackConstants.TOGGLE_OFF else HapticFeedbackConstants.TOGGLE_ON
                )
                tile.toggle()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(TileHeight)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .semantics { contentDescription = tile.label },
            shape = RoundedCornerShape(corner),
            color = background,
            contentColor = content,
            interactionSource = interactionSource,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(if (isEnabled) tile.icon else tile.iconOff),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Text(
            text = tile.label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurface.copy(alpha = 0.9f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(),
        )
    }
}

@Composable
fun BrightnessSlider(interactor: BrightnessInteractor) {
    val brightnessInfo by interactor.brightnessInfo.collectAsState()
    val isAuto by interactor.isAuto.collectAsState()

    var sliderPosition by remember { mutableFloatStateOf(0.5f) }
    var userIsAdjusting by remember { mutableStateOf(false) }

    val targetSliderPosition = remember(brightnessInfo) {
        brightnessInfo?.let { info ->
            val gamma = convertLinearToGammaFloat(
                info.brightness,
                info.brightnessMinimum,
                info.brightnessMaximum
            )
            getPercentage(
                gamma.toDouble(),
                GAMMA_SPACE_MIN.toFloat(),
                GAMMA_SPACE_MAX.toFloat()
            ).toFloat()
        } ?: 0.5f
    }

    LaunchedEffect(targetSliderPosition) {
        if (!userIsAdjusting) {
            sliderPosition = targetSliderPosition
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow { sliderPosition }
            .distinctUntilChanged()
            .collectLatest { value ->
                if (userIsAdjusting) {
                    interactor.onUserInteracted()
                    interactor.setBrightness(value)
                    delay(100)
                }
            }
    }

    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val sliderColors = SliderDefaults.colors(
        thumbColor = colors.primary,
        activeTrackColor = colors.primary,
        inactiveTrackColor = LocalOverlayColors.current.surfaceEffect1,
        activeTickColor = colors.onPrimary,
        inactiveTickColor = colors.onSurface,
    )
    val interactionSource = remember { MutableInteractionSource() }
    val levelIcon = painterResource(
        when {
            sliderPosition < 0.33f -> R.drawable.materialsymbols_ic_brightness_low_rounded_filled
            sliderPosition < 0.66f -> R.drawable.materialsymbols_ic_brightness_medium_rounded_filled
            else -> R.drawable.materialsymbols_ic_brightness_high_rounded_filled
        }
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Slider(
            value = sliderPosition,
            onValueChange = { newValue ->
                if ((newValue * HAPTIC_SEGMENTS).roundToInt() != (sliderPosition * HAPTIC_SEGMENTS).roundToInt()) {
                    view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
                }
                userIsAdjusting = true
                sliderPosition = newValue
                interactor.onUserInteracted()
                interactor.setBrightness(newValue)
            },
            onValueChangeFinished = {
                userIsAdjusting = false
            },
            valueRange = 0f..1f,
            colors = sliderColors,
            interactionSource = interactionSource,
            modifier = Modifier.weight(1f),
            thumb = {
                SliderDefaults.Thumb(
                    interactionSource = interactionSource,
                    colors = sliderColors,
                    thumbSize = DpSize(4.dp, SliderButtonSize),
                )
            },
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    modifier = Modifier
                        .height(40.dp)
                        .drawWithContent {
                            drawContent()
                            val iconSize = 24.dp.toPx()
                            val padding = 8.dp.toPx()
                            val gap = SliderThumbGap.toPx()
                            val activeEnd = size.width * state.value - gap
                            val inactiveWidth = size.width - activeEnd - gap * 2
                            val (x, tint) = when {
                                inactiveWidth > iconSize + padding * 2 ->
                                    size.width - padding - iconSize to colors.onSurface
                                activeEnd > iconSize + padding * 2 ->
                                    activeEnd - padding - iconSize to colors.onPrimary
                                else -> return@drawWithContent
                            }
                            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - x - iconSize else x
                            translate(left, (size.height - iconSize) / 2f) {
                                with(levelIcon) {
                                    draw(Size(iconSize, iconSize), colorFilter = ColorFilter.tint(tint))
                                }
                            }
                        },
                    colors = sliderColors,
                    drawStopIndicator = null,
                    thumbTrackGapSize = SliderThumbGap,
                    trackInsideCornerSize = 2.dp,
                    trackCornerSize = 12.dp,
                )
            },
        )
        Spacer(Modifier.width(10.dp))
        AutoBrightnessButton(
            auto = isAuto == true,
            onClick = {
                if (brightnessInfo != null) {
                    view.performHapticFeedback(
                        if (isAuto == true) HapticFeedbackConstants.TOGGLE_OFF
                        else HapticFeedbackConstants.TOGGLE_ON
                    )
                    interactor.toggleAutoMode()
                }
            },
        )
    }
}

@Composable
private fun AutoBrightnessButton(auto: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        if (auto) colors.primary else LocalOverlayColors.current.surfaceEffect1,
        label = "auto_brightness_color",
    )
    val corner by animateDpAsState(
        if (auto) 12.dp else SliderButtonSize / 2,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "auto_brightness_shape",
    )
    Surface(
        onClick = onClick,
        modifier = Modifier.size(SliderButtonSize),
        shape = RoundedCornerShape(corner),
        color = background,
        contentColor = if (auto) colors.onPrimary else colors.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painterResource(
                    if (auto) R.drawable.materialsymbols_ic_brightness_auto_rounded_filled
                    else R.drawable.materialsymbols_ic_brightness_7_rounded_filled
                ),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
fun FpsGraph(
    interactor: FpsInteractor,
    modifier: Modifier = Modifier,
) {
    val fpsHistory by interactor.fpsHistory.collectAsState()
    val maxFps by interactor.maxFps.collectAsState()
    val colors = MaterialTheme.colorScheme

    val clampedMaxFps = maxFps.takeIf { it > 0f } ?: 60f
    val minFps = fpsHistory.minOrNull() ?: 0f
    val avgFps = if (fpsHistory.isEmpty()) 0f else fpsHistory.average().toFloat()
    val maxFpsSeen = fpsHistory.maxOrNull() ?: 0f
    val currentFps = fpsHistory.lastOrNull()
    val stability = remember(fpsHistory) { FpsStability.percent(FpsStability.histogram(fpsHistory)) }
    val isIdle = currentFps != null && currentFps <= 0f
    val lineColor = when {
        avgFps <= 0f -> colors.outline
        avgFps >= clampedMaxFps * 0.9f -> colors.primary
        avgFps >= clampedMaxFps * 0.5f -> colors.tertiary
        else -> colors.error
    }
    val points = remember(fpsHistory, clampedMaxFps) {
        fpsHistory.map { (it / clampedMaxFps).coerceIn(0f, 1f) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SectionShape)
            .background(LocalOverlayColors.current.surfaceEffect1)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = when {
                    isIdle -> stringResource(R.string.fps_idle)
                    else -> currentFps?.roundToInt()?.toString() ?: "—"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = if (isIdle) colors.onSurfaceVariant else lineColor,
            )
            if (!isIdle) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "FPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.padding(bottom = 3.dp),
            ) {
                stability?.let {
                    Text(
                        text = stringResource(R.string.fps_stability, it),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(R.string.fps_stats, minFps.toInt(), avgFps.toInt(), maxFpsSeen.toInt()),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            if (points.size < 2) return@Canvas
            val stepX = size.width / (points.size - 1)
            fun y(i: Int) = size.height - points[i] * size.height
            val line = Path().apply {
                moveTo(0f, y(0))
                for (i in 1 until points.size) {
                    val prevX = (i - 1) * stepX
                    val x = i * stepX
                    quadraticTo(prevX, y(i - 1), (prevX + x) / 2f, (y(i - 1) + y(i)) / 2f)
                }
                lineTo(size.width, y(points.size - 1))
            }
            val fill = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                fill,
                Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.35f), lineColor.copy(alpha = 0f))),
            )
            drawPath(
                line,
                lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun MusicControlsCard(controller: MusicController, modifier: Modifier = Modifier) {
    val hasMedia by controller.hasActiveMedia
    val title by controller.title
    val artist by controller.artist
    val albumArt by controller.albumArt
    val appIcon by controller.appIcon
    val isPlaying by controller.isPlaying
    val colors = MaterialTheme.colorScheme
    val art = remember(albumArt) { albumArt?.asImageBitmap() }
    val icon = remember(appIcon) { appIcon?.toBitmap(48, 48)?.asImageBitmap() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(SectionShape)
            .background(LocalOverlayColors.current.surfaceEffect1)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(48.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (art != null) {
                    Image(
                        bitmap = art,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    GameSpaceIcon(
                        R.drawable.materialsymbols_ic_music_note_rounded_filled,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            if (hasMedia && icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.BottomEnd)
                        .offset(4.dp, 4.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHighest)
                        .padding(1.5.dp)
                        .clip(CircleShape),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = if (hasMedia) title else stringResource(R.string.music_nothing_playing),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                text = if (hasMedia) artist else stringResource(R.string.music_tap_to_play),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = controller::skipToPrevious, shapes = IconButtonDefaults.shapes()) {
            GameSpaceIcon(
                R.drawable.materialsymbols_ic_skip_previous_rounded_filled,
                contentDescription = stringResource(R.string.cd_previous_track),
            )
        }
        FilledIconButton(onClick = controller::togglePlayPause, shapes = IconButtonDefaults.shapes()) {
            GameSpaceIcon(
                if (isPlaying) R.drawable.materialsymbols_ic_pause_rounded_filled
                else R.drawable.materialsymbols_ic_play_arrow_rounded_filled,
                contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
            )
        }
        IconButton(onClick = controller::skipToNext, shapes = IconButtonDefaults.shapes()) {
            GameSpaceIcon(
                R.drawable.materialsymbols_ic_skip_next_rounded_filled,
                contentDescription = stringResource(R.string.cd_next_track),
            )
        }
    }
}

private val CrosshairColors = listOf(
    0xFF00FF00, 0xFFFF1744, 0xFF00E5FF, 0xFFFFEA00, 0xFFFFFFFF, 0xFFFF4081,
).map { it.toInt() }

@Composable
fun CrosshairCard(appSettings: AppSettings, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    var style by remember { mutableIntStateOf(appSettings.crosshairStyle) }
    var color by remember { mutableIntStateOf(appSettings.crosshairColor) }
    var size by remember { mutableIntStateOf(appSettings.crosshairSize) }
    var opacity by remember { mutableFloatStateOf(appSettings.crosshairOpacity) }
    var offsetX by remember { mutableIntStateOf(appSettings.crosshairOffsetX) }
    var offsetY by remember { mutableIntStateOf(appSettings.crosshairOffsetY) }
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SectionShape)
            .background(LocalOverlayColors.current.surfaceEffect1)
            .animateContentSize(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(CrosshairController.styleRes(style)),
                contentDescription = null,
                tint = Color(color),
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = stringResource(R.string.crosshair),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            GameSpaceIcon(
                R.drawable.materialsymbols_ic_expand_more_rounded_filled,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { rotationZ = chevron },
            )
        }
        if (!expanded) return@Column

        Column(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CrosshairLabel(stringResource(R.string.crosshair_style))
            CrosshairController.STYLES.withIndex().chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (index, res) ->
                        val selected = index == style
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(if (selected) 24.dp else 12.dp))
                                .background(if (selected) colors.primaryContainer else LocalOverlayColors.current.surfaceEffect2)
                                .clickable {
                                    style = index
                                    appSettings.crosshairStyle = index
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(res),
                                contentDescription = null,
                                tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }

            CrosshairLabel(stringResource(R.string.crosshair_color))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CrosshairColors.forEach { value ->
                    val selected = value == color
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (selected) colors.onSurface else Color.Transparent)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(Color(value))
                            .clickable {
                                color = value
                                appSettings.crosshairColor = value
                            },
                    )
                }
            }

            CrosshairSlider(
                label = stringResource(R.string.crosshair_size),
                valueText = stringResource(R.string.crosshair_value_dp, size),
                value = size.toFloat(),
                range = 16f..96f,
                onChange = {
                    size = it.roundToInt()
                    appSettings.crosshairSize = size
                },
            )
            CrosshairSlider(
                label = stringResource(R.string.crosshair_opacity),
                valueText = stringResource(R.string.crosshair_value_percent, (opacity * 100).roundToInt()),
                value = opacity,
                range = 0.2f..1f,
                onChange = {
                    opacity = it
                    appSettings.crosshairOpacity = it
                },
            )
            CrosshairSlider(
                label = stringResource(R.string.crosshair_offset_x),
                valueText = stringResource(R.string.crosshair_value_dp, offsetX),
                value = offsetX.toFloat(),
                range = -150f..150f,
                onChange = {
                    offsetX = it.roundToInt()
                    appSettings.crosshairOffsetX = offsetX
                },
            )
            CrosshairSlider(
                label = stringResource(R.string.crosshair_offset_y),
                valueText = stringResource(R.string.crosshair_value_dp, offsetY),
                value = offsetY.toFloat(),
                range = -150f..150f,
                onChange = {
                    offsetY = it.roundToInt()
                    appSettings.crosshairOffsetY = offsetY
                },
            )
            FilledTonalButton(
                onClick = {
                    offsetX = 0
                    offsetY = 0
                    appSettings.crosshairOffsetX = 0
                    appSettings.crosshairOffsetY = 0
                },
                enabled = offsetX != 0 || offsetY != 0,
                modifier = Modifier.align(Alignment.End),
            ) {
                GameSpaceIcon(
                    R.drawable.materialsymbols_ic_restart_alt_rounded_filled,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.crosshair_reset_position))
            }
        }
    }
}

@Composable
private fun CrosshairLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CrosshairSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CrosshairLabel(label)
            Spacer(Modifier.weight(1f))
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
fun GameModeSelector(
    selectedMode: GameMode,
    onModeSelected: (GameMode) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GameMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            val background by animateColorAsState(
                if (isSelected) colors.secondaryContainer else LocalOverlayColors.current.surfaceEffect1,
                label = "mode_color",
            )
            val corner by animateDpAsState(
                if (isSelected) 24.dp else 14.dp,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "mode_shape",
            )
            Surface(
                onClick = {
                    if (!isSelected) {
                        onModeSelected(mode)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = RoundedCornerShape(corner),
                color = background,
                contentColor = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Icon(mode.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(mode.label),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickStartAppStrip(apps: List<AppInfo>, onLaunched: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(LocalOverlayColors.current.surfaceEffect1)
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        apps.forEach { app -> key(app.packageName) { QuickStartAppIcon(app, onLaunched) } }
    }
}

@Composable
fun QuickStartAppIcon(
    appInfo: AppInfo,
    onLaunched: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable {
                if (launchAppInFreeformMode(context, appInfo.packageName)) onLaunched()
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = rememberDrawablePainter(appInfo.icon),
            contentDescription = appInfo.name,
            modifier = Modifier.size(40.dp)
        )
    }
}

@Composable
fun TileEditPanel(
    tileRepository: TileRepository,
    onClose: () -> Unit
) {
    val allTiles = remember { tileRepository.allAvailableTiles }
    val dragDropState = remember { TileDragDropState(tileRepository.tiles, columns = 2) }

    val availableList = remember {
        val activeIds = tileRepository.tiles.map { it.id }.toSet()
        allTiles.filter { it.id !in activeIds }
            .map { DragTileData(it.id, it.label, it.icon) }
            .toMutableStateList()
    }

    var activeGridOffset by remember { mutableStateOf(Offset.Zero) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GameSpaceTonalIconButton(
                icon = R.drawable.ic_arrow_back,
                contentDescription = stringResource(R.string.back),
                onClick = onClose,
            )
            Text(
                text = stringResource(R.string.cd_edit_tiles),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    tileRepository.updateTileSelection(dragDropState.tileIds())
                    onClose()
                },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.save))
            }
        }

        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SectionShape)
                    .background(LocalOverlayColors.current.surfaceEffect1)
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                SettingToggleRow(
                    title = stringResource(R.string.tile_boost_memory),
                    checked = tileRepository.isBoostMemoryVisible.value,
                    onCheckedChange = { tileRepository.setBoostMemoryEnabled(it) }
                )
                SettingToggleRow(
                    title = stringResource(R.string.fps_graph),
                    checked = tileRepository.isFpsGraphVisible.value,
                    onCheckedChange = { tileRepository.setFpsGraphEnabled(it) }
                )
                SettingToggleRow(
                    title = stringResource(R.string.game_profiles),
                    checked = tileRepository.isProfilesVisible.value,
                    onCheckedChange = { tileRepository.setProfilesEnabled(it) }
                )
                SettingToggleRow(
                    title = stringResource(R.string.brightness_slider),
                    checked = tileRepository.isBrightnessVisible.value,
                    onCheckedChange = { tileRepository.setBrightnessEnabled(it) }
                )
                SettingToggleRow(
                    title = stringResource(R.string.music_controls),
                    checked = tileRepository.isMusicControlsVisible.value,
                    onCheckedChange = { tileRepository.setMusicControlsEnabled(it) }
                )
            }

            EditSectionTitle(stringResource(R.string.selected_tiles))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        activeGridOffset = coords.positionInRoot()
                    }
                    .dragAndDropActiveGrid(
                        contentOffset = { activeGridOffset },
                        dragDropState = dragDropState,
                    ) { ids ->
                        dragDropState.draggedTile?.let { dragged ->
                            if (dragDropState.dragType == DragType.Add) {
                                availableList.removeAll { it.id == dragged.id }
                            }
                        }
                        tileRepository.updateTileSelection(ids)
                    },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val tiles = dragDropState.tiles
                tiles.chunked(TILE_COLUMNS).forEachIndexed { rowIndex, rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowTiles.forEachIndexed { colIndex, tile ->
                            val index = rowIndex * TILE_COLUMNS + colIndex
                            val isBeingDragged = dragDropState.isMoving(tile.id)

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(80.dp)
                                    .onGloballyPositioned { coords ->
                                        val relativeOffset = coords.positionInRoot() - activeGridOffset
                                        dragDropState.updateItemPosition(
                                            tile.id,
                                            index,
                                            IntOffset(relativeOffset.x.toInt(), relativeOffset.y.toInt()),
                                            coords.size,
                                        )
                                    }
                            ) {
                                if (isBeingDragged) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .dragAndDropTileSource(tile, dragDropState, DragType.Move)
                                    ) {
                                        EditorGameTile(
                                            label = tile.label,
                                            icon = tile.icon,
                                            isAdded = true,
                                            onAction = {
                                                val removed = dragDropState.removeTile(tile.id)
                                                if (removed != null) {
                                                    availableList.add(removed)
                                                    tileRepository.updateTileSelection(dragDropState.tileIds())
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        repeat(TILE_COLUMNS - rowTiles.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                if (tiles.isEmpty()) {
                    EditPlaceholder(stringResource(R.string.drag_tiles_here))
                }
            }

            EditSectionTitle(stringResource(R.string.available_tiles))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dragAndDropAvailableZone(dragDropState) { id ->
                        val removed = dragDropState.removeTile(id)
                        if (removed != null) {
                            availableList.add(removed)
                            tileRepository.updateTileSelection(dragDropState.tileIds())
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                availableList.chunked(TILE_COLUMNS).forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowTiles.forEach { tile ->
                            val isBeingDragged = dragDropState.isMoving(tile.id)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(80.dp)
                                    .graphicsLayer { alpha = if (isBeingDragged) 0.3f else 1f }
                                    .dragAndDropAvailableTileSource(tile, dragDropState)
                            ) {
                                EditorGameTile(
                                    label = tile.label,
                                    icon = tile.icon,
                                    isAdded = false,
                                    onAction = {
                                        availableList.remove(tile)
                                        dragDropState.addTile(tile)
                                        tileRepository.updateTileSelection(dragDropState.tileIds())
                                    },
                                )
                            }
                        }
                        repeat(TILE_COLUMNS - rowTiles.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                if (availableList.isEmpty()) {
                    EditPlaceholder(stringResource(R.string.all_tiles_added))
                }
            }
        }
    }
}

@Composable
private fun EditSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

@Composable
private fun EditPlaceholder(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .clip(SectionShape)
            .background(LocalOverlayColors.current.surfaceEffect1),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun EditorGameTile(
    label: String,
    icon: Int,
    isAdded: Boolean,
    onAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isAdded) colors.primaryContainer else LocalOverlayColors.current.surfaceEffect1)
                    .clickable { onAction() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = label,
                    tint = if (isAdded) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .clip(CircleShape)
                    .background(if (isAdded) colors.error else colors.primary)
                    .clickable { onAction() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isAdded) Icons.Rounded.Remove else Icons.Rounded.Add,
                    contentDescription = null,
                    tint = if (isAdded) colors.onError else colors.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Text(
            text = label,
            color = colors.onSurface,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.fillMaxWidth().basicMarquee(),
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            thumbContent = {
                GameSpaceIcon(
                    if (checked) R.drawable.ic_check else R.drawable.materialsymbols_ic_close_rounded_filled,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
        )
    }
}

@Composable
fun rememberCurrentTime(): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val timeFormat = remember(configuration) { DateFormat.getTimeFormat(context) }
    var time by remember(timeFormat) { mutableStateOf(timeFormat.format(Date())) }

    LaunchedEffect(timeFormat) {
        while (true) {
            val now = Date()
            time = timeFormat.format(now)
            delay(60_000L - (now.time % 60_000L))
        }
    }
    return time
}

private val drawablePainterCache = LruCache<Int, Painter>(100)

@Composable
fun rememberDrawablePainter(drawable: Drawable?): Painter {
    return remember(drawable?.hashCode()) {
        drawable?.let {
            val key = it.hashCode()
            drawablePainterCache.get(key) ?: run {
                val painter = it.toPainter()
                drawablePainterCache.put(key, painter)
                painter
            }
        } ?: ColorPainter(Color.Gray)
    }
}

fun Drawable.toPainter(): Painter = BitmapPainter(toBitmap().asImageBitmap())

fun launchAppInFreeformMode(context: Context, packageName: String): Boolean {
    try {
        val packageManager = context.packageManager
        val activityName = packageManager.getLaunchIntentForPackage(packageName)
            ?.component?.className ?: return false

        val freeformIntent = Intent("com.libremobileos.freeform.START_FREEFORM").apply {
            setPackage("com.libremobileos.freeform")
            putExtra("packageName", packageName)
            putExtra("activityName", activityName)
            putExtra("userId", UserHandle.myUserId())
        }
        if (packageManager.queryBroadcastReceivers(freeformIntent, 0).isEmpty()) return false
        context.sendBroadcast(freeformIntent)
        return true
    } catch (e: Exception) {
        Log.e(TAG, "Failed to launch in freeform", e)
    }
    return false
}

@Composable
fun rememberBatteryInfo(): BatteryInfo {
    val context = LocalContext.current
    var batteryInfo by remember { mutableStateOf(BatteryInfo()) }

    DisposableEffect(context) {
        fun Intent.toBatteryInfo(): BatteryInfo {
            val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            return BatteryInfo(
                level = if (level >= 0 && scale > 0) level * 100 / scale else -1,
                temperatureC = getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
                charging = getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
            )
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                intent?.let { batteryInfo = it.toBatteryInfo() }
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.let { batteryInfo = it.toBatteryInfo() }
        onDispose { context.unregisterReceiver(receiver) }
    }
    return batteryInfo
}

private fun getPercentage(value: Double, min: Float, max: Float): Double {
    return ((value - min) / (max - min)).coerceIn(0.0, 1.0)
}

enum class GameMode(@StringRes val label: Int, val icon: ImageVector) {
    Balanced(R.string.game_mode_balanced, Icons.Filled.SportsEsports),
    PowerSave(R.string.game_mode_battery, Icons.Filled.EnergySavingsLeaf),
    Performance(R.string.game_mode_performance, Icons.Filled.ElectricBolt)
}

fun GameMode.toSystemGameMode(): Int = when (this) {
    GameMode.Balanced -> GameManager.GAME_MODE_STANDARD
    GameMode.PowerSave -> GameManager.GAME_MODE_BATTERY
    GameMode.Performance -> GameManager.GAME_MODE_PERFORMANCE
}

fun fromSystemGameMode(value: Int): GameMode = when (value) {
    GameManager.GAME_MODE_PERFORMANCE -> GameMode.Performance
    GameManager.GAME_MODE_BATTERY -> GameMode.PowerSave
    else -> GameMode.Balanced
}

data class AppInfo(
    val name: String,
    val icon: Drawable,
    val packageName: String
)

data class BatteryInfo(
    val level: Int = -1,
    val temperatureC: Float = 0f,
    val charging: Boolean = false,
)
