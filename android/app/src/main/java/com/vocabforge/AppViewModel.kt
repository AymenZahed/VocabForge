package com.vocabforge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.preferences.AppSettings
import com.vocabforge.data.preferences.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class AppViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /**
     * True once the settings DataStore has delivered its first snapshot. The root
     * keeps the splash up until then so the first real frame already has the right
     * theme, accent and other preferences.
     */
    val settingsLoaded: StateFlow<Boolean> = settingsRepository.settings
        .map { true }
        // A corrupt or unreadable store must not pin the splash on screen forever.
        .catch { emit(true) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
}
