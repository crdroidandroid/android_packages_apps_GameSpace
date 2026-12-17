/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.gamebar

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext

// Dark QS shade colors, without blur
@Immutable
data class OverlayColors(
    val panel: Color,
    val surfaceEffect1: Color,
    val surfaceEffect2: Color,
    val edge: Color,
)

val LocalOverlayColors = staticCompositionLocalOf {
    OverlayColors(
        panel = Color(0xD9161A22),
        surfaceEffect1 = Color(0x8A121317),
        surfaceEffect2 = Color(0x26D9E2FF),
        edge = Color(0x1AFFFFFF),
    )
}

private const val PANEL_ALPHA = 0.86f
private const val SURFACE_EFFECT_1_ALPHA = 0.54f
private const val SURFACE_EFFECT_2_ALPHA = 0.15f

fun overlayColors(context: Context): OverlayColors {
    val config = Configuration(context.resources.configuration).apply {
        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
    }
    val night = context.createConfigurationContext(config)
    fun color(id: Int) = Color(night.getColor(id))
    val panel = color(com.android.internal.R.color.shade_panel_fg)
        .compositeOver(color(com.android.internal.R.color.shade_panel_bg))
    return OverlayColors(
        panel = panel.copy(alpha = PANEL_ALPHA),
        surfaceEffect1 = color(com.android.internal.R.color.system_surface_effect_1_dark)
            .copy(alpha = SURFACE_EFFECT_1_ALPHA),
        surfaceEffect2 = color(com.android.internal.R.color.system_surface_effect_2_dark)
            .copy(alpha = SURFACE_EFFECT_2_ALPHA),
        edge = Color.White.copy(alpha = 0.1f),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OverlayTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colorScheme = remember(context) { dynamicDarkColorScheme(context) }
    val overlayColors = remember(context) { overlayColors(context) }
    MaterialExpressiveTheme(colorScheme = colorScheme, motionScheme = MotionScheme.expressive()) {
        CompositionLocalProvider(LocalOverlayColors provides overlayColors, content = content)
    }
}
