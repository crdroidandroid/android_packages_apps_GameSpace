/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.CarouselItemScope
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.viewmodel.RegisteredGame
import com.crdroid.gamespace.utils.GameModeUtils.Companion.describeGameMode

private val CarouselHeight = 220.dp
private val PreferredItemWidth = 176.dp
private val ItemSpacing = 8.dp
private const val ACTIONS_VISIBLE_FRACTION = 0.85f

@Composable
fun GameCarousel(
    games: List<RegisteredGame>?,
    onAddGame: () -> Unit,
    onConfigureGame: (String) -> Unit,
    onLaunchGame: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (games == null) {
        Box(modifier.fillMaxWidth().height(CarouselHeight))
        return
    }
    val itemCount by rememberUpdatedState(games.size + 1)
    val state = rememberCarouselState { itemCount }
    HorizontalMultiBrowseCarousel(
        state = state,
        preferredItemWidth = PreferredItemWidth,
        itemSpacing = ItemSpacing,
        modifier = modifier.fillMaxWidth().height(CarouselHeight),
    ) { index ->
        val game = games.getOrNull(index)
        val shape = MaterialTheme.shapes.extraLarge
        val itemModifier = Modifier.fillMaxSize().maskClip(shape)
        if (game == null) {
            AddGameCard(onAddGame, itemModifier)
        } else {
            GameCard(
                game = game,
                onClick = { onConfigureGame(game.packageName) },
                onLaunch = { onLaunchGame(game.packageName) },
                modifier = itemModifier,
            )
        }
    }
}

// 0 when the item is fully collapsed, 1 when it is at its largest
private fun CarouselItemScope.expansion(): Float {
    val info = carouselItemDrawInfo
    val range = info.maxSize - info.minSize
    return if (range <= 0f) 1f else ((info.size - info.minSize) / range).coerceIn(0f, 1f)
}

@Composable
private fun CarouselItemScope.GameCard(
    game: RegisteredGame,
    onClick: () -> Unit,
    onLaunch: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val accent = game.color?.let(::Color) ?: MaterialTheme.colorScheme.primaryContainer
    val background = remember(accent, surface) {
        Brush.verticalGradient(0f to accent.copy(alpha = 0.6f), 0.75f to surface)
    }
    val actionsVisible by remember { derivedStateOf { expansion() > ACTIONS_VISIBLE_FRACTION } }

    Box(
        modifier
            .background(background)
            .clickable(onClickLabel = game.label, role = Role.Button, onClick = onClick),
    ) {
        Image(
            bitmap = game.icon,
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 32.dp)
                .size(80.dp)
                .graphicsLayer {
                    val e = expansion()
                    scaleX = 0.85f + 0.15f * e
                    scaleY = scaleX
                },
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, bottom = 14.dp)
                .graphicsLayer { alpha = expansion() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = game.label,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = context.describeGameMode(game.mode),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (game.launchable) {
                FilledIconButton(
                    onClick = onLaunch,
                    enabled = actionsVisible,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(40.dp),
                ) {
                    GameSpaceIcon(
                        R.drawable.materialsymbols_ic_play_arrow_rounded_filled,
                        contentDescription = stringResource(R.string.launch_game),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CarouselItemScope.AddGameCard(onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(72.dp)
                .background(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialShapes.Cookie9Sided.toShape(),
                ),
            contentAlignment = Alignment.Center,
        ) {
            GameSpaceIcon(
                R.drawable.materialsymbols_ic_add_rounded_filled,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(32.dp),
            )
        }
        Text(
            text = stringResource(R.string.add_game),
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier
                .padding(top = 16.dp)
                .graphicsLayer { alpha = expansion() },
        )
    }
}
