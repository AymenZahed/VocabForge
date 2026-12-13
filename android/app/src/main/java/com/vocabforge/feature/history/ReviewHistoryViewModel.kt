package com.vocabforge.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.local.relation.ReviewHistoryRow
import com.vocabforge.data.repository.ProgressRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ReviewHistoryViewModel @Inject constructor(
    repository: ProgressRepository,
) : ViewModel() {
    val rows: StateFlow<List<ReviewHistoryRow>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
