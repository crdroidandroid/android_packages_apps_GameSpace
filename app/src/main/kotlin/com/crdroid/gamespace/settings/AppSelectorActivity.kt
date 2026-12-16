/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.settings

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.ui.preferences.AppIcon
import com.crdroid.gamespace.ui.preferences.BasePreference
import com.crdroid.gamespace.ui.preferences.ProvidePosition
import com.crdroid.gamespace.ui.preferences.SettingsList
import com.crdroid.gamespace.ui.preferences.SettingsScaffold
import com.crdroid.gamespace.ui.preferences.positionOf
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTheme
import com.crdroid.gamespace.ui.viewmodel.AppSelectorViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint(ComponentActivity::class)
class AppSelectorActivity : Hilt_AppSelectorActivity() {

    private val viewModel: AppSelectorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            GameSpaceTheme {
                val apps by viewModel.apps.collectAsState()
                val query by viewModel.query.collectAsState()
                SettingsScaffold(title = stringResource(R.string.app_selector_label), onBack = ::finish) {
                    SettingsList(it, spacing = 2.dp) {
                        item {
                            TextField(
                                value = query,
                                onValueChange = viewModel::setQuery,
                                singleLine = true,
                                placeholder = { Text(stringResource(R.string.generic_search)) },
                                leadingIcon = {
                                    GameSpaceIcon(
                                        R.drawable.materialsymbols_ic_search_rounded_filled,
                                        contentDescription = null,
                                    )
                                },
                                shape = CircleShape,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp),
                            )
                        }
                        val list = apps
                        if (list == null) {
                            item {
                                Box(
                                    Modifier.fillMaxWidth().padding(32.dp),
                                    contentAlignment = Alignment.Center,
                                ) { LoadingIndicator() }
                            }
                        } else {
                            itemsIndexed(list, key = { _, app -> app.packageName }) { index, app ->
                                ProvidePosition(positionOf(index, list.size)) {
                                    BasePreference(
                                        title = app.label,
                                        summary = app.packageName,
                                        leading = { AppIcon(app.icon) },
                                        modifier = Modifier.clickable {
                                            setResult(
                                                RESULT_OK,
                                                Intent().putExtra(EXTRA_APP, app.packageName),
                                            )
                                            finish()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_APP = "selected_app"
    }
}
