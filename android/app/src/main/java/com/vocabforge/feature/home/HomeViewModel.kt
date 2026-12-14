package com.vocabforge.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.preferences.AppSettings
import com.vocabforge.data.preferences.SettingsRepository
import com.vocabforge.data.repository.ProgressRepository
import com.vocabforge.data.repository.StudyRepository
import com.vocabforge.data.repository.WordRepository
import com.vocabforge.domain.model.DueSummary
import com.vocabforge.domain.model.ProgressSummary
import com.vocabforge.domain.model.WordSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class HomeViewModel @Inject constructor(
    studyRepository: StudyRepository,
    wordRepository: WordRepository,
    settingsRepository: SettingsRepository,
    progressRepository: ProgressRepository,
) : ViewModel() {
    val dueSummary: StateFlow<DueSummary> = studyRepository.observeDueSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DueSummary(0, 0, 0, 0))

    val recentWords: StateFlow<List<WordSummary>> = wordRepository.observeRecent(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val difficultWords: StateFlow<List<WordSummary>> = wordRepository.observeDifficult(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val summary: StateFlow<ProgressSummary> = progressRepository.summary
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ProgressSummary(
                totalWords = 0,
                totalReviews = 0,
                accuracyPercent = 0,
                streakDays = 0,
                dueNow = 0,
                stateCounts = emptyMap(),
                skillStats = emptyList(),
                weeklyActivity = emptyList(),
                difficultWords = emptyList(),
            ),
        )
}
