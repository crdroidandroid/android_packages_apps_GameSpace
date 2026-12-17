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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.preference.PreferenceManager
import com.android.internal.graphics.cam.Cam
import com.crdroid.gamespace.data.AppSettings
import kotlin.math.roundToInt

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

private enum class OverlayStyle { DEFAULT, GLASS, TINTED }

// Night specs of SystemUI's Glass and Tinted shade styles
private class StyleSpec(
    val tone: Float,
    val chroma: Float,
    val alpha: Float,
    val maxAlpha: Float,
    val accentHue: Boolean,
)

private val GLASS = StyleSpec(8f, 4f, 0.40f, 0.72f, accentHue = false)
private val TINTED = StyleSpec(16f, 26f, 0.58f, 0.85f, accentHue = true)
private const val SURFACE_EFFECT_1_ALPHA = 0.54f
private const val SURFACE_EFFECT_2_ALPHA = 0.15f

fun overlayColors(context: Context): OverlayColors {
    val config = Configuration(context.resources.configuration).apply {
        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
    }
    val night = context.createConfigurationContext(config)
    fun color(id: Int) = Color(night.getColor(id))
    val style = OverlayStyle.entries.getOrElse(
        PreferenceManager.getDefaultSharedPreferences(context)
            .getString(AppSettings.KEY_OVERLAY_STYLE, "0")?.toIntOrNull() ?: 0
    ) { OverlayStyle.DEFAULT }
    val accentHue = Cam.fromInt(night.getColor(android.R.color.system_accent1_500)).hue
    val neutralHue = Cam.fromInt(night.getColor(android.R.color.system_neutral1_500)).hue
    fun hct(spec: StyleSpec, chroma: Float, tone: Float, alpha: Float) = Color(
        ColorUtils.setAlphaComponent(
            Cam.getInt(if (spec.accentHue) accentHue else neutralHue, chroma, tone),
            (alpha.coerceIn(0f, 1f) * 255).roundToInt(),
        )
    )
    val panel = when (style) {
        OverlayStyle.DEFAULT -> color(com.android.internal.R.color.shade_panel_fg)
            .compositeOver(color(com.android.internal.R.color.shade_panel_bg))
            .copy(alpha = PANEL_ALPHA)
        OverlayStyle.GLASS -> legible(night, hct(GLASS, GLASS.chroma, GLASS.tone, GLASS.alpha), GLASS, neutralHue)
        OverlayStyle.TINTED -> legible(night, hct(TINTED, TINTED.chroma, TINTED.tone, TINTED.alpha), TINTED, neutralHue)
    }
    val edge = when (style) {
        OverlayStyle.DEFAULT -> Color.White.copy(alpha = 0.1f)
        OverlayStyle.GLASS -> Color.White.copy(alpha = 38 / 255f)
        OverlayStyle.TINTED -> hct(TINTED, 32f, 60f, 0.22f)
    }
    return OverlayColors(
        panel = panel,
        surfaceEffect1 = color(com.android.internal.R.color.system_surface_effect_1_dark)
            .copy(alpha = SURFACE_EFFECT_1_ALPHA),
        surfaceEffect2 = color(com.android.internal.R.color.system_surface_effect_2_dark)
            .copy(alpha = SURFACE_EFFECT_2_ALPHA),
        edge = edge,
    )
}

// Raise alpha until text clears 4.5:1 over a light backdrop, as SystemUI does
private fun legible(night: Context, panel: Color, spec: StyleSpec, neutralHue: Float): Color {
    val text = night.getColor(android.R.color.system_neutral1_50)
    val backdrop = Cam.getInt(neutralHue, 6f, 82f)
    var alpha = panel.alpha
    while (alpha < spec.maxAlpha) {
        val c = panel.copy(alpha = alpha).toArgb()
        if (ColorUtils.calculateContrast(text, ColorUtils.compositeColors(c, backdrop)) >= 4.5) break
        alpha += 0.03f
    }
    return panel.copy(alpha = minOf(alpha, spec.maxAlpha))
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
