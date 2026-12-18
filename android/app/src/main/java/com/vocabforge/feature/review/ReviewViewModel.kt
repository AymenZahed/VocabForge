package com.vocabforge.feature.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.media.AudioPlayer
import com.vocabforge.data.preferences.SettingsRepository
import com.vocabforge.data.repository.StudyRepository
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.PracticeCard
import com.vocabforge.domain.model.PreferredAccent
import com.vocabforge.domain.model.Rating
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ReviewUiState(
    val cards: List<PracticeCard> = emptyList(),
    val index: Int = 0,
    val revealed: Boolean = false,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val finished: Boolean = false,
    val again: Int = 0,
    val hard: Int = 0,
    val good: Int = 0,
    val easy: Int = 0,
    val error: String? = null,
) {
    val current: PracticeCard? get() = cards.getOrNull(index)
    val total: Int get() = cards.size
    val completed: Int get() = again + hard + good + easy
}

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val studyRepository: StudyRepository,
    private val settingsRepository: SettingsRepository,
    private val audioPlayer: AudioPlayer,
) : ViewModel() {
    private val _state = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = _state
    private var shownAt = System.currentTimeMillis()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = ReviewUiState(loading = true)
            runCatching {
                val settings = settingsRepository.settings.first()
                studyRepository.getSessionCards(
                    sessionSize = settings.sessionSize,
                    newLimit = settings.dailyNewLimit,
                    reviewLimit = settings.dailyReviewLimit,
                )
            }.onSuccess { cards ->
                shownAt = System.currentTimeMillis()
                _state.value = if (cards.isEmpty()) {
                    ReviewUiState(loading = false, finished = true)
                } else {
                    ReviewUiState(cards = cards, loading = false)
                }
            }.onFailure { error ->
                _state.value = ReviewUiState(
                    loading = false,
                    error = error.message ?: "Could not load due cards.",
                )
            }
        }
    }

    fun reveal() {
        _state.value = _state.value.copy(revealed = true)
    }

    fun speak() {
        val card = _state.value.current ?: return
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val preferred = when (settings.preferredAccent) {
                PreferredAccent.UK -> MediaType.UK_AUDIO
                PreferredAccent.US -> MediaType.US_AUDIO
                PreferredAccent.TTS -> null
            }
            val media = preferred?.let { type -> card.media.firstOrNull { it.type == type } }
            if (media?.localPath?.isNotBlank() == true &&
                audioPlayer.playFile(media.localPath)
            ) {
                return@launch
            }
            if (media?.remoteUrl?.isNotBlank() == true) {
                audioPlayer.playRemote(media.remoteUrl, fallbackText = card.word)
                return@launch
            }
            audioPlayer.speak(card.word)
        }
    }

    fun rate(rating: Rating) {
        val current = _state.value.current ?: return
        if (_state.value.saving) return
        val responseTime = System.currentTimeMillis() - shownAt
        viewModelScope.launch {
            _state.value = _state.value.copy(saving = true, error = null)
            runCatching {
                studyRepository.rateCard(current, rating, responseTime)
            }.onFailure { error ->
                _state.value = _state.value.copy(
                    saving = false,
                    error = error.message ?: "Could not save review",
                )
                return@launch
            }
            val state = _state.value
            val next = when (rating) {
                Rating.AGAIN -> state.copy(again = state.again + 1)
                Rating.HARD -> state.copy(hard = state.hard + 1)
                Rating.GOOD -> state.copy(good = state.good + 1)
                Rating.EASY -> state.copy(easy = state.easy + 1)
            }
            val nextIndex = state.index + 1
            shownAt = System.currentTimeMillis()
            _state.value = if (nextIndex >= state.cards.size) {
                next.copy(finished = true, revealed = false, index = nextIndex, saving = false, error = null)
            } else {
                next.copy(
                    index = nextIndex,
                    revealed = false,
                    saving = false,
                    error = null,
                )
            }
        }
    }

    override fun onCleared() {
        audioPlayer.stop()
        super.onCleared()
    }
}
