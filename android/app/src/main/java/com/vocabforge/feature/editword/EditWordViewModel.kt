package com.vocabforge.feature.editword

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.repository.WordRepository
import com.vocabforge.domain.model.NewMeaningInput
import com.vocabforge.domain.model.WordDetails
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class EditWordViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val wordRepository: WordRepository,
) : ViewModel() {
    val vocabularyId: Long = savedStateHandle.get<String>("wordId")?.toLongOrNull() ?: 0

    private val _details = MutableStateFlow<WordDetails?>(null)
    val details: StateFlow<WordDetails?> = _details

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    init {
        viewModelScope.launch {
            _details.value = wordRepository.getDetails(vocabularyId)
        }
    }

    fun save(
        word: String,
        phonetic: String,
        difficulty: Int,
        meaningId: Long,
        meaning: NewMeaningInput,
    ) {
        viewModelScope.launch {
            if (word.isBlank() || meaning.definition.isBlank()) {
                _error.value = "Word and definition are required."
                return@launch
            }
            runCatching {
                wordRepository.updateWord(vocabularyId, word, phonetic, difficulty)
                wordRepository.updateMeaning(meaningId, meaning)
            }.onSuccess {
                _saved.value = true
            }.onFailure {
                _error.value = it.message ?: "Could not save changes."
            }
        }
    }
}
