package com.vocabforge.feature.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.repository.ProgressRepository
import com.vocabforge.data.repository.StudyRepository
import com.vocabforge.domain.model.DueSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Counts shown on the Practice screen. Both come from the saved library. */
@HiltViewModel
class PracticeViewModel @Inject constructor(
    studyRepository: StudyRepository,
    progressRepository: ProgressRepository,
) : ViewModel() {
    val dueSummary: StateFlow<DueSummary> = studyRepository.observeDueSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DueSummary(0, 0, 0, 0))

    /** Number of saved words, or null until it has loaded. */
    val wordCount: StateFlow<Int?> = progressRepository.summary
        .map<_, Int?> { it.totalWords }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
