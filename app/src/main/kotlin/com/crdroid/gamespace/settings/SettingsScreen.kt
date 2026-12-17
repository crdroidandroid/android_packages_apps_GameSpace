/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.settings

import android.content.SharedPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.ui.preferences.AppIcon
import com.crdroid.gamespace.ui.preferences.BasePreference
import com.crdroid.gamespace.ui.preferences.ClickablePreference
import com.crdroid.gamespace.ui.preferences.DialogOptionRow
import com.crdroid.gamespace.ui.preferences.ListPreference
import com.crdroid.gamespace.ui.preferences.PreferenceGroup
import com.crdroid.gamespace.ui.preferences.SettingsList
import com.crdroid.gamespace.ui.preferences.SettingsScaffold
import com.crdroid.gamespace.ui.preferences.SliderPreference
import com.crdroid.gamespace.ui.preferences.SwitchPreference
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTextButton
import com.crdroid.gamespace.ui.theme.GameSpaceTonalIconButton
import com.crdroid.gamespace.ui.viewmodel.AppEntry
import com.crdroid.gamespace.ui.viewmodel.SettingsViewModel
import com.crdroid.gamespace.utils.GameModeUtils.Companion.describeGameMode

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onAddGame: () -> Unit,
    onConfigureGame: (String) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    SettingsScaffold(title = stringResource(R.string.settings_title), onBack = onBack) { padding ->
        SettingsList(padding) {
            item { OptimizationSettings(viewModel) }
            item { InGameSettings(viewModel, prefs) }
            item { CallSettings(prefs) }
            item { OverlaySettings(viewModel, prefs) }
            item { LibrarySettings(viewModel, onAddGame, onConfigureGame) }
        }
    }
}

@Composable
private fun OptimizationSettings(viewModel: SettingsViewModel) {
    val memory by viewModel.memoryManagement.collectAsState()
    val cache by viewModel.cacheManagement.collectAsState()

    PreferenceGroup(title = stringResource(R.string.game_optimization_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.game_memory_management_title),
                summary = stringResource(R.string.game_memory_management_summary),
                icon = R.drawable.materialsymbols_ic_memory_rounded_filled,
                checked = memory,
                onCheckedChange = viewModel::setMemoryManagement,
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.game_cache_management_title),
                summary = stringResource(R.string.game_cache_management_summary_low_storage),
                icon = R.drawable.materialsymbols_ic_cleaning_services_rounded_filled,
                checked = cache,
                onCheckedChange = viewModel::setCacheManagement,
            )
        }
    }
}

@Composable
private fun InGameSettings(viewModel: SettingsViewModel, prefs: SharedPreferences) {
    val noAutoBrightness by prefs.booleanState(AppSettings.KEY_AUTO_BRIGHTNESS_DISABLE, true)
    val stayAwake by prefs.booleanState(AppSettings.KEY_STAY_AWAKE, false)
    val refreshRate by prefs.stringState(AppSettings.KEY_REFRESH_RATE_LOCK, "0")
    val noPulseHaptics by prefs.booleanState(AppSettings.KEY_PULSE_BASS_DISABLE, true)
    val noDoubleTapSleep by prefs.booleanState(AppSettings.KEY_DOUBLE_TAP_SLEEP_DISABLE, true)
    val sessionSummary by prefs.booleanState(AppSettings.KEY_SESSION_SUMMARY, true)
    val highTouchPolling by prefs.booleanState(AppSettings.KEY_HIGH_TOUCH_POLLING_RATE, false)
    val fastCharge by prefs.booleanState(AppSettings.KEY_FAST_CHARGE_ENABLED, false)
    val noAutoOutdoor by prefs.booleanState(AppSettings.KEY_AUTO_OUTDOOR_MODE_DISABLE, true)
    var showFastChargeWarning by rememberSaveable { mutableStateOf(false) }
    val heatWarning by prefs.booleanState(AppSettings.KEY_HEAT_WARNING, true)
    val heatTemp by prefs.observe(AppSettings.KEY_HEAT_WARNING_TEMP) {
        getInt(AppSettings.KEY_HEAT_WARNING_TEMP, AppSettings.DEFAULT_HEAT_WARNING_TEMP)
    }
    val heatBatteryMode by prefs.booleanState(AppSettings.KEY_HEAT_BATTERY_MODE, false)
    val context = LocalContext.current
    val bypassCharge by viewModel.bypassCharge.collectAsState()
    val noLock = stringResource(R.string.refresh_rate_lock_none)
    val rateOptions = listOf("0" to noLock) + viewModel.refreshRates.map {
        it.toString() to stringResource(R.string.refresh_rate_lock_entry, it)
    }

    PreferenceGroup(title = stringResource(R.string.in_game_preferences_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.auto_brightness_disabled_title),
                summary = stringResource(R.string.auto_brightness_disabled_summary),
                icon = R.drawable.materialsymbols_ic_brightness_auto_rounded_filled,
                checked = noAutoBrightness,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_AUTO_BRIGHTNESS_DISABLE, it) } },
            )
        }
        if (viewModel.outdoorModeSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.auto_outdoor_mode_disabled_title),
                    summary = stringResource(R.string.auto_outdoor_mode_disabled_summary),
                    icon = R.drawable.materialsymbols_ic_wb_sunny_rounded_filled,
                    checked = noAutoOutdoor,
                    onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_AUTO_OUTDOOR_MODE_DISABLE, it) } },
                )
            }
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.stay_awake_title),
                summary = stringResource(R.string.stay_awake_summary),
                icon = R.drawable.materialsymbols_ic_coffee_rounded_filled,
                checked = stayAwake,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_STAY_AWAKE, it) } },
            )
        }
        if (viewModel.refreshRates.size > 1) {
            item {
                ListPreference(
                    title = stringResource(R.string.refresh_rate_lock_title),
                    icon = R.drawable.materialsymbols_ic_60fps_select_rounded_filled,
                    options = rateOptions,
                    value = refreshRate.takeIf { v -> rateOptions.any { it.first == v } } ?: "0",
                    onValueChange = { prefs.edit { putString(AppSettings.KEY_REFRESH_RATE_LOCK, it) } },
                )
            }
        }
        if (viewModel.bypassChargeSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.bypass_charge_enabled_title),
                    summary = stringResource(R.string.bypass_charge_enabled_summary),
                    icon = R.drawable.materialsymbols_ic_battery_charging_full_rounded_filled,
                    checked = bypassCharge,
                    onCheckedChange = viewModel::setBypassCharge,
                )
            }
        }
        if (viewModel.fastChargeSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.fast_charge_enabled_title),
                    summary = stringResource(R.string.fast_charge_enabled_summary),
                    icon = R.drawable.materialsymbols_ic_bolt_rounded_filled,
                    checked = fastCharge,
                    onCheckedChange = {
                        if (it) {
                            showFastChargeWarning = true
                        } else {
                            prefs.edit { putBoolean(AppSettings.KEY_FAST_CHARGE_ENABLED, false) }
                        }
                    },
                )
            }
        }
        if (viewModel.hasVibrator) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.pulse_bass_haptics_disabled_title),
                    summary = stringResource(R.string.pulse_bass_haptics_disabled_summary),
                    icon = R.drawable.materialsymbols_ic_vibration_rounded_filled,
                    checked = noPulseHaptics,
                    onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_PULSE_BASS_DISABLE, it) } },
                )
            }
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.double_tap_sleep_disabled_title),
                summary = stringResource(R.string.double_tap_sleep_disabled_summary),
                icon = R.drawable.materialsymbols_ic_do_not_touch_rounded_filled,
                checked = noDoubleTapSleep,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_DOUBLE_TAP_SLEEP_DISABLE, it) } },
            )
        }
        if (viewModel.highTouchPollingSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.high_touch_polling_rate_title),
                    summary = stringResource(R.string.high_touch_polling_rate_summary),
                    icon = R.drawable.materialsymbols_ic_touch_app_rounded_filled,
                    checked = highTouchPolling,
                    onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_HIGH_TOUCH_POLLING_RATE, it) } },
                )
            }
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.session_summary_setting_title),
                summary = stringResource(R.string.session_summary_setting_summary),
                icon = R.drawable.materialsymbols_ic_insights_rounded_filled,
                checked = sessionSummary,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_SESSION_SUMMARY, it) } },
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.heat_warning_title),
                summary = stringResource(R.string.heat_warning_summary),
                icon = R.drawable.materialsymbols_ic_device_thermostat_rounded_filled,
                checked = heatWarning,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_HEAT_WARNING, it) } },
            )
        }
        item {
            SliderPreference(
                title = stringResource(R.string.heat_warning_temp_title),
                icon = R.drawable.materialsymbols_ic_thermostat_rounded_filled,
                value = heatTemp,
                range = 40..55,
                format = { context.getString(R.string.heat_warning_temp_entry, it) },
                onValueChange = { prefs.edit { putInt(AppSettings.KEY_HEAT_WARNING_TEMP, it) } },
                enabled = heatWarning,
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.heat_battery_mode_title),
                summary = stringResource(R.string.heat_battery_mode_summary),
                icon = R.drawable.ic_energy_savings_leaf,
                checked = heatBatteryMode,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_HEAT_BATTERY_MODE, it) } },
                enabled = heatWarning,
            )
        }
    }
    if (showFastChargeWarning) {
        FastChargeWarningDialog(
            onDismiss = { showFastChargeWarning = false },
            onConfirm = {
                showFastChargeWarning = false
                prefs.edit { putBoolean(AppSettings.KEY_FAST_CHARGE_ENABLED, true) }
            },
        )
    }
}

@Composable
private fun CallSettings(prefs: SharedPreferences) {
    val danmaku by prefs.booleanState(AppSettings.KEY_DANMAKU_NOTIFICATION_MODE, true)
    val autoDnd by prefs.booleanState(AppSettings.KEY_AUTO_DND, false)
    val ringerMode by prefs.stringState(AppSettings.KEY_RINGER_MODE, "3")
    val callOverlay by prefs.booleanState(AppSettings.KEY_CALL_OVERLAY_ENABLED, true)
    val callsMode by prefs.stringState(AppSettings.KEY_CALLS_MODE, "0")
    val callsDelay by prefs.observe(AppSettings.KEY_CALLS_DELAY) { getInt(AppSettings.KEY_CALLS_DELAY, 0) }
    val context = LocalContext.current

    PreferenceGroup(title = stringResource(R.string.calls_notifications_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.danmaku_notification_mode_title),
                summary = stringResource(R.string.danmaku_notification_mode_summary),
                icon = R.drawable.ic_chat,
                checked = danmaku,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_DANMAKU_NOTIFICATION_MODE, it) } },
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.auto_dnd_title),
                summary = stringResource(R.string.auto_dnd_summary),
                icon = R.drawable.materialsymbols_ic_do_not_disturb_on_rounded_filled,
                checked = autoDnd,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_AUTO_DND, it) } },
            )
        }
        item {
            ListPreference(
                title = stringResource(R.string.ringer_mode_title),
                icon = R.drawable.materialsymbols_ic_ring_volume_rounded_filled,
                options = options(R.array.ringer_mode_entries, R.array.ringer_mode_values),
                value = ringerMode,
                onValueChange = { prefs.edit { putString(AppSettings.KEY_RINGER_MODE, it) } },
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.call_overlay_enabled_title),
                summary = stringResource(R.string.call_overlay_enabled_summary),
                icon = R.drawable.materialsymbols_ic_call_rounded_filled,
                checked = callOverlay,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_CALL_OVERLAY_ENABLED, it) } },
            )
        }
        item {
            ListPreference(
                title = stringResource(R.string.in_game_calls_title),
                icon = R.drawable.materialsymbols_ic_phone_callback_rounded_filled,
                options = options(R.array.in_game_calls_entries, R.array.in_game_calls_values),
                value = callsMode,
                onValueChange = { prefs.edit { putString(AppSettings.KEY_CALLS_MODE, it) } },
            )
        }
        item {
            SliderPreference(
                title = stringResource(R.string.in_game_calls_delay_title),
                icon = R.drawable.materialsymbols_ic_timer_rounded_filled,
                value = callsDelay,
                range = 0..10,
                format = {
                    if (it == 0) context.getString(R.string.in_game_calls_delay_immediately)
                    else context.getString(R.string.in_game_calls_delay_entry, it)
                },
                onValueChange = { prefs.edit { putInt(AppSettings.KEY_CALLS_DELAY, it) } },
                enabled = callsMode != "0",
            )
        }
    }
}

@Composable
private fun OverlaySettings(viewModel: SettingsViewModel, prefs: SharedPreferences) {
    val noThreeFinger by prefs.booleanState(AppSettings.KEY_3SCREENSHOT_DISABLE, false)
    val lockGesture by prefs.booleanState(AppSettings.KEY_LOCK_GESTURE, false)
    val idleAlpha by prefs.observe(AppSettings.KEY_ICON_IDLE_ALPHA) {
        getInt(AppSettings.KEY_ICON_IDLE_ALPHA, 25)
    }
    val overlayStyle by prefs.stringState(AppSettings.KEY_OVERLAY_STYLE, "0")
    var showQuickStart by rememberSaveable { mutableStateOf(false) }

    PreferenceGroup(title = stringResource(R.string.gestures_overlay_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.three_screenshot_disabled_title),
                summary = stringResource(R.string.three_screenshot_disabled_summary),
                icon = R.drawable.materialsymbols_ic_swipe_rounded_filled,
                checked = noThreeFinger,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_3SCREENSHOT_DISABLE, it) } },
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.lock_gesture_title),
                summary = stringResource(R.string.lock_gesture_summary),
                icon = R.drawable.materialsymbols_ic_gesture_rounded_filled,
                checked = lockGesture,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_LOCK_GESTURE, it) } },
            )
        }
        item {
            SliderPreference(
                title = stringResource(R.string.icon_idle_opacity_title),
                icon = R.drawable.materialsymbols_ic_opacity_rounded_filled,
                value = idleAlpha,
                range = 5..100,
                step = 5,
                format = { "$it%" },
                onValueChange = { prefs.edit { putInt(AppSettings.KEY_ICON_IDLE_ALPHA, it) } },
            )
        }
        item {
            ListPreference(
                title = stringResource(R.string.overlay_style_title),
                icon = R.drawable.materialsymbols_ic_palette_rounded_filled,
                options = options(R.array.overlay_style_entries, R.array.overlay_style_values),
                value = overlayStyle,
                onValueChange = { prefs.edit { putString(AppSettings.KEY_OVERLAY_STYLE, it) } },
            )
        }
        item {
            ClickablePreference(
                title = stringResource(R.string.quick_start_apps_title),
                summary = stringResource(R.string.quick_start_apps_summary),
                icon = R.drawable.materialsymbols_ic_apps_rounded_filled,
                onClick = {
                    viewModel.loadLauncherApps()
                    showQuickStart = true
                },
            )
        }
    }

    if (showQuickStart) {
        val apps by viewModel.launcherApps.collectAsState()
        val saved by prefs.stringState(AppSettings.KEY_QUICK_START_APPS, "")
        QuickStartDialog(
            apps = apps,
            selected = saved.split(',').filter { it.isNotBlank() }.toSet(),
            onDismiss = { showQuickStart = false },
            onConfirm = {
                showQuickStart = false
                prefs.edit { putString(AppSettings.KEY_QUICK_START_APPS, it.joinToString(",")) }
            },
        )
    }
}

@Composable
private fun FastChargeWarningDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { GameSpaceIcon(R.drawable.materialsymbols_ic_battery_alert_rounded_filled, contentDescription = null) },
        title = { Text(stringResource(R.string.fast_charge_enabled_warning_title)) },
        text = { Text(stringResource(R.string.fast_charge_enabled_warning_message)) },
        confirmButton = {
            GameSpaceTextButton(onClick = onConfirm) {
                Text(stringResource(R.string.fast_charge_enabled_warning_confirm))
            }
        },
        dismissButton = {
            GameSpaceTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun QuickStartDialog(
    apps: List<AppEntry>?,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var checked by remember(selected) { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { GameSpaceIcon(R.drawable.materialsymbols_ic_apps_rounded_filled, contentDescription = null) },
        title = { Text(stringResource(R.string.quick_start_apps_title)) },
        text = {
            if (apps == null) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        val isChecked = app.packageName in checked
                        DialogOptionRow(
                            label = app.label,
                            leading = { AppIcon(app.icon, size = 32.dp) },
                            modifier = Modifier.toggleable(value = isChecked, role = Role.Checkbox) {
                                checked = if (it) checked + app.packageName else checked - app.packageName
                            },
                        ) {
                            Checkbox(checked = isChecked, onCheckedChange = null)
                        }
                    }
                }
            }
        },
        confirmButton = {
            GameSpaceTextButton(enabled = apps != null, onClick = { onConfirm(checked) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            GameSpaceTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun LibrarySettings(
    viewModel: SettingsViewModel,
    onAddGame: () -> Unit,
    onConfigureGame: (String) -> Unit,
) {
    val context = LocalContext.current
    val autoDetect by viewModel.autoGameDetect.collectAsState()
    val games by viewModel.games.collectAsState()

    PreferenceGroup(title = stringResource(R.string.game_list_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.auto_game_detect_title),
                summary = stringResource(R.string.auto_game_detect_summary),
                icon = R.drawable.materialsymbols_ic_auto_awesome_rounded_filled,
                checked = autoDetect,
                onCheckedChange = viewModel::setAutoGameDetect,
            )
        }
        item {
            ClickablePreference(
                title = stringResource(R.string.add_game),
                icon = R.drawable.materialsymbols_ic_library_add_rounded_filled,
                onClick = onAddGame,
            )
        }
        games.forEach { game ->
            item {
                BasePreference(
                    title = game.label,
                    summary = context.describeGameMode(game.mode),
                    leading = { AppIcon(game.icon) },
                    modifier = Modifier.clickable { onConfigureGame(game.packageName) },
                    widget = if (game.launchable) {
                        {
                            GameSpaceTonalIconButton(
                                icon = R.drawable.materialsymbols_ic_play_arrow_rounded_filled,
                                contentDescription = stringResource(R.string.launch_game),
                                onClick = { viewModel.launchGame(game.packageName) },
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun options(labels: Int, values: Int): List<Pair<String, String>> =
    stringArrayResource(values).zip(stringArrayResource(labels))

@Composable
private fun <T> SharedPreferences.observe(key: String, read: SharedPreferences.() -> T): State<T> {
    val state = remember(key) { mutableStateOf(read()) }
    DisposableEffect(key) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, changed ->
            if (changed == key) state.value = prefs.read()
        }
        registerOnSharedPreferenceChangeListener(listener)
        onDispose { unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state
}

@Composable
private fun SharedPreferences.booleanState(key: String, default: Boolean) =
    observe(key) { getBoolean(key, default) }

@Composable
private fun SharedPreferences.stringState(key: String, default: String) =
    observe(key) { getString(key, null) ?: default }
