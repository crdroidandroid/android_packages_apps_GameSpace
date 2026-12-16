/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.gamebar

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.ImageView
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings

class CrosshairController(
    private val context: Context,
    private val wm: WindowManager,
    private val appSettings: AppSettings,
) {

    private var view: ImageView? = null

    fun update() {
        if (appSettings.crosshairEnabled) show() else hide()
    }

    fun hide() {
        val v = view ?: return
        view = null
        runCatching { wm.removeViewImmediate(v) }
    }

    private fun show() {
        val v = view ?: ImageView(context)
        v.setImageResource(styleRes(appSettings.crosshairStyle))
        v.setColorFilter(appSettings.crosshairColor, PorterDuff.Mode.SRC_IN)
        v.alpha = appSettings.crosshairOpacity

        val size = dp(appSettings.crosshairSize)
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            title = "GameSpaceCrosshair"
            gravity = Gravity.CENTER
            x = dp(appSettings.crosshairOffsetX)
            y = dp(appSettings.crosshairOffsetY)
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        try {
            if (view == null) {
                wm.addView(v, params)
                view = v
            } else {
                wm.updateViewLayout(v, params)
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, "Failed to show crosshair", e)
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics
    ).toInt()

    companion object {
        private const val TAG = "CrosshairController"

        val STYLES = listOf(
            R.drawable.crosshair_style_1,
            R.drawable.crosshair_style_2,
            R.drawable.crosshair_style_3,
            R.drawable.crosshair_style_4,
            R.drawable.crosshair_style_5,
            R.drawable.crosshair_style_6,
            R.drawable.crosshair_style_7,
            R.drawable.crosshair_style_8,
        )

        fun styleRes(style: Int): Int = STYLES.getOrElse(style) { STYLES[0] }
    }
}
