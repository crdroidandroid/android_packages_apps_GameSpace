/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.ui.preferences

import android.database.ContentObserver
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.android.crdroid.utils.IconTinterUtils
import com.crdroid.gamespace.R
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTextButton
import com.crdroid.gamespace.ui.theme.segmented
import kotlin.math.roundToInt

private const val DISABLED_ALPHA = 0.38f

enum class PreferencePosition { Single, Top, Middle, Bottom }

private val LocalPreferencePosition = compositionLocalOf { PreferencePosition.Single }

fun positionOf(index: Int, count: Int): PreferencePosition = when {
    count == 1 -> PreferencePosition.Single
    index == 0 -> PreferencePosition.Top
    index == count - 1 -> PreferencePosition.Bottom
    else -> PreferencePosition.Middle
}

@Composable
fun ProvidePosition(position: PreferencePosition, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPreferencePosition provides position, content = content)
}

@Composable
private fun preferenceShape(position: PreferencePosition): Shape = MaterialTheme.shapes.segmented(
    first = position == PreferencePosition.Single || position == PreferencePosition.Top,
    last = position == PreferencePosition.Single || position == PreferencePosition.Bottom,
)

class PreferenceGroupScope internal constructor() {
    internal val items = mutableListOf<@Composable () -> Unit>()

    fun item(content: @Composable () -> Unit) {
        items += content
    }
}

@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val container = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = container,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBack,
                        modifier = Modifier.padding(start = 8.dp),
                        shape = IconButtonDefaults.smallRoundShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    ) {
                        GameSpaceIcon(
                            R.drawable.ic_arrow_back,
                            contentDescription = stringResource(R.string.generic_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = container,
                    scrolledContainerColor = container,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing,
        content = { padding -> ProvideIconStyle { content(padding) } },
    )
}

@Composable
fun SettingsList(
    padding: PaddingValues,
    spacing: Dp = 16.dp,
    content: LazyListScope.() -> Unit,
) {
    val direction = LocalLayoutDirection.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + 16.dp,
            end = padding.calculateEndPadding(direction) + 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

@Composable
fun PreferenceGroupTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
    )
}

@Composable
fun PreferenceGroup(title: String? = null, content: PreferenceGroupScope.() -> Unit) {
    val items = PreferenceGroupScope().apply(content).items
    if (items.isEmpty()) return
    Column {
        if (title != null) PreferenceGroupTitle(title)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items.forEachIndexed { index, item ->
                ProvidePosition(positionOf(index, items.size), item)
            }
        }
    }
}

private val IconStyleKeys = listOf(
    "settings_icon_style",
    "settings_icon_random_colors",
    "settings_icon_corner_style",
)

private val LocalIconStyleVersion = compositionLocalOf { 0 }

@Composable
private fun ProvideIconStyle(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                version++
            }
        }
        IconStyleKeys.forEach {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(it), false, observer, UserHandle.USER_CURRENT
            )
        }
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    CompositionLocalProvider(LocalIconStyleVersion provides version, content = content)
}

// Follows the icon style picked for Settings, keyed like a preference for stable colors
@Composable
fun PreferenceIcon(@DrawableRes icon: Int, enabled: Boolean = true, key: String? = null) {
    val context = LocalContext.current
    val version = LocalIconStyleVersion.current
    val bitmap = remember(icon, key, version) {
        AppCompatResources.getDrawable(context, icon)?.let { source ->
            val tinted = IconTinterUtils.tintDrawable(
                source, key ?: context.resources.getResourceEntryName(icon), context
            ) ?: source
            tinted.toBitmap().asImageBitmap()
        }
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) Image(bitmap = bitmap, contentDescription = null)
    }
}

@Composable
fun AppIcon(drawable: Drawable?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val bitmap = remember(drawable) { drawable?.toBitmap()?.asImageBitmap() }
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = modifier.size(size))
    } else {
        Box(
            modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
        )
    }
}

@Composable
fun BasePreference(
    title: String,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceBright,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    widget: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(preferenceShape(LocalPreferencePosition.current))
            .background(containerColor)
            .then(modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Column(Modifier.alpha(if (enabled) 1f else DISABLED_ALPHA)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!summary.isNullOrEmpty()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            below?.invoke(this)
        }
        if (widget != null) {
            Spacer(Modifier.width(16.dp))
            widget()
        }
    }
}

@Composable
fun BasePreference(
    title: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    widget: (@Composable () -> Unit)? = null,
) {
    BasePreference(
        title = title,
        leading = { PreferenceIcon(icon, enabled) },
        modifier = modifier,
        summary = summary,
        enabled = enabled,
        below = below,
        widget = widget,
    )
}

@Composable
fun ClickablePreference(
    title: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    BasePreference(
        title = title,
        icon = icon,
        summary = summary,
        enabled = enabled,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    )
}

@Composable
fun SwitchPreference(
    title: String,
    @DrawableRes icon: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    BasePreference(
        title = title,
        icon = icon,
        summary = summary,
        enabled = enabled,
        modifier = Modifier.toggleable(
            value = checked,
            interactionSource = interactionSource,
            indication = ripple(),
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        widget = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                interactionSource = interactionSource,
                thumbContent = {
                    Crossfade(checked, animationSpec = MaterialTheme.motionScheme.slowEffectsSpec()) {
                        GameSpaceIcon(
                            id = if (it) {
                                R.drawable.ic_check
                            } else {
                                R.drawable.materialsymbols_ic_close_rounded_filled
                            },
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    }
                },
            )
        },
    )
}

@Composable
fun <T> ListPreference(
    title: String,
    @DrawableRes icon: Int,
    options: List<Pair<T, String>>,
    value: T,
    onValueChange: (T) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    ClickablePreference(
        title = title,
        icon = icon,
        summary = summary ?: options.firstOrNull { it.first == value }?.second,
        enabled = enabled,
        onClick = { showDialog = true },
    )
    if (!showDialog) return
    AlertDialog(
        onDismissRequest = { showDialog = false },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { GameSpaceIcon(icon, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                options.forEach { (key, label) ->
                    DialogOptionRow(
                        label = label,
                        modifier = Modifier.selectable(
                            selected = key == value,
                            role = Role.RadioButton,
                            onClick = {
                                showDialog = false
                                if (key != value) onValueChange(key)
                            },
                        ),
                    ) {
                        RadioButton(selected = key == value, onClick = null)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            GameSpaceTextButton(onClick = { showDialog = false }) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
fun SliderPreference(
    title: String,
    @DrawableRes icon: Int,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    step: Int = 1,
    format: (Int) -> String = { it.toString() },
    enabled: Boolean = true,
) {
    var current by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val view = LocalView.current
    BasePreference(
        title = title,
        icon = icon,
        summary = format(current.toInt()),
        enabled = enabled,
        below = {
            Slider(
                value = current,
                onValueChange = {
                    if (it.roundToInt() != current.roundToInt()) {
                        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
                    }
                    current = it
                },
                onValueChangeFinished = {
                    if (current.toInt() != value) onValueChange(current.toInt())
                },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
                enabled = enabled,
            )
        },
    )
}

@Composable
fun DialogOptionRow(
    label: String,
    modifier: Modifier,
    leading: (@Composable () -> Unit)? = null,
    control: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .then(modifier)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        control()
        Spacer(Modifier.width(16.dp))
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
