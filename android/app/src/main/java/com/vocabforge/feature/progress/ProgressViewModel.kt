package com.vocabforge.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.repository.ProgressRepository
import com.vocabforge.domain.model.ProgressSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ProgressViewModel @Inject constructor(
    repository: ProgressRepository,
) : ViewModel() {
    val summary: StateFlow<ProgressSummary> = repository.summary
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
