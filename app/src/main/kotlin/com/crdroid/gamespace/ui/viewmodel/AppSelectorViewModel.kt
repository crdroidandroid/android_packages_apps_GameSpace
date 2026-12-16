/*
 * Copyright (C) 2025 AxionOS
 * Copyright (C) 2026 crDroid Android Project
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
package com.crdroid.gamespace.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crdroid.gamespace.data.SystemSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class AppSelectorViewModel @Inject constructor(
    private val app: Application,
    private val settings: SystemSettings,
) : ViewModel() {

    private val allApps = MutableStateFlow<List<AppEntry>?>(null)

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    val apps = combine(allApps, _query) { apps, query ->
        apps?.filter {
            query.isEmpty() ||
                    it.label.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            val exclude = settings.userGames.map { it.packageName }.toSet() + app.packageName
            allApps.value = withContext(Dispatchers.IO) {
                SettingsViewModel.queryLauncherApps(app.packageManager, exclude)
            }
        }
    }

    fun setQuery(query: String) {
        _query.value = query
    }
}
