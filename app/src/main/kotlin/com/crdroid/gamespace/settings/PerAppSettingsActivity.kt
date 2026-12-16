/*
 * Copyright (C) 2021 Chaldeaprjkt
 * Copyright (C) 2022-2026 crDroid Android Project
 * Copyright (C) 2025 AxionOS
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
package com.crdroid.gamespace.settings

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.ui.preferences.AppIcon
import com.crdroid.gamespace.ui.preferences.BasePreference
import com.crdroid.gamespace.ui.preferences.ListPreference
import com.crdroid.gamespace.ui.preferences.PreferenceGroup
import com.crdroid.gamespace.ui.preferences.SettingsList
import com.crdroid.gamespace.ui.preferences.SettingsScaffold
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTheme
import com.crdroid.gamespace.ui.viewmodel.PerAppSettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint(ComponentActivity::class)
class PerAppSettingsActivity : Hilt_PerAppSettingsActivity() {

    private val viewModel: PerAppSettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (!viewModel.loadGame(intent.getStringExtra(EXTRA_PACKAGE).orEmpty())) {
            finish()
            return
        }

        setContent {
            GameSpaceTheme {
                SettingsScaffold(title = stringResource(R.string.per_app_title), onBack = ::finish) {
                    SettingsList(it) {
                        item { GameHeader() }
                        item { GameOptions() }
                        item { RemoveGame() }
                    }
                }
            }
        }
    }

    @Composable
    private fun GameHeader() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(viewModel.gameIcon, size = 80.dp)
            Text(
                text = viewModel.gameLabel,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }

    @Composable
    private fun GameOptions() {
        PreferenceGroup {
            item {
                ListPreference(
                    title = stringResource(R.string.per_app_mode_title),
                    icon = R.drawable.materialsymbols_ic_speed_rounded_filled,
                    options = viewModel.gameModeOptions,
                    value = viewModel.preferredMode,
                    onValueChange = viewModel::updatePreferredMode,
                )
            }
            if (viewModel.angleFeatureAvailable) {
                item {
                    ListPreference(
                        title = stringResource(R.string.per_app_angle_title),
                        icon = R.drawable.materialsymbols_ic_developer_board_rounded_filled,
                        options = viewModel.angleDriverOptions,
                        value = viewModel.angleDriverChoice,
                        onValueChange = viewModel::updateAngleDriverChoice,
                    )
                }
            }
        }
    }

    @Composable
    private fun RemoveGame() {
        PreferenceGroup {
            item {
                BasePreference(
                    title = stringResource(R.string.per_app_unregister, viewModel.gameLabel),
                    titleColor = MaterialTheme.colorScheme.error,
                    leading = {
                        GameSpaceIcon(
                            R.drawable.materialsymbols_ic_delete_rounded_filled,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(8.dp),
                        )
                    },
                    modifier = Modifier.clickable {
                        setResult(RESULT_OK, Intent().putExtra(EXTRA_UNREGISTER, viewModel.packageName))
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "package_name"
        const val EXTRA_UNREGISTER = "per_app_unregister"
    }
}
