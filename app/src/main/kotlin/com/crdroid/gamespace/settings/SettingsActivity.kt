/*
 * Copyright (C) 2021 Chaldeaprjkt
 * Copyright (C) 2022-2026 crDroid Android Project
 * Copyright (C) 2025-2026 AxionOS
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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.crdroid.gamespace.ui.theme.GameSpaceTheme
import com.crdroid.gamespace.ui.viewmodel.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint(ComponentActivity::class)
class SettingsActivity : Hilt_SettingsActivity() {

    private val viewModel: SettingsViewModel by viewModels()

    private val selectorResult =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            result.data?.getStringExtra(AppSelectorActivity.EXTRA_APP)
                ?.takeIf { result.resultCode == RESULT_OK }
                ?.let(viewModel::registerGame)
        }

    private val perAppResult =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            result.data?.getStringExtra(PerAppSettingsActivity.EXTRA_UNREGISTER)
                ?.takeIf { result.resultCode == RESULT_OK }
                ?.let(viewModel::unregisterGame)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            GameSpaceTheme {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = ::finish,
                    onAddGame = {
                        selectorResult.launch(Intent(this, AppSelectorActivity::class.java))
                    },
                    onConfigureGame = { pkg ->
                        perAppResult.launch(
                            Intent(this, PerAppSettingsActivity::class.java)
                                .putExtra(PerAppSettingsActivity.EXTRA_PACKAGE, pkg)
                        )
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadGames()
    }
}
