package com.vocabforge.feature.editword

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.repository.WordRepository
import com.vocabforge.domain.model.NewMeaningInput
import com.vocabforge.domain.model.WordDetails
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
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

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading

    private val _notFound = MutableStateFlow(false)
    val notFound: StateFlow<Boolean> = _notFound

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _loading.value = true
            _notFound.value = false
            _error.value = null
            runCatching { wordRepository.getDetails(vocabularyId) }
                .onSuccess { detail ->
                    _details.value = detail
                    _notFound.value = detail == null
                }
                .onFailure { error ->
                    _notFound.value = true
                    _error.value = error.message ?: "Could not load this word."
                }
            _loading.value = false
        }
    }

    fun save(
        word: String,
        phonetic: String,
        difficulty: Int,
        meaningId: Long,
        meaning: NewMeaningInput,
    ) {
        if (_saving.value) return
        if (word.isBlank() || meaning.definition.isBlank()) {
            _error.value = "Word and definition are required."
            return
        }
        viewModelScope.launch {
            _saving.value = true
            _error.value = null
            try {
                wordRepository.updateWordWithMeaning(
                    vocabularyId = vocabularyId,
                    word = word,
                    phonetic = phonetic,
                    difficulty = difficulty,
                    meaningId = meaningId,
                    input = meaning,
                )
                _saved.value = true
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _error.value = error.message ?: "Could not save changes."
            } finally {
                _saving.value = false
            }
        }
    }
}
