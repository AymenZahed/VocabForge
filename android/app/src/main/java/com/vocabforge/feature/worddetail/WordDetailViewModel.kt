package com.vocabforge.feature.worddetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.local.relation.CollectionRow
import com.vocabforge.data.media.AudioPlayer
import com.vocabforge.data.media.MediaDownloader
import com.vocabforge.data.repository.CollectionRepository
import com.vocabforge.data.repository.StudyRepository
import com.vocabforge.data.repository.WordRepository
import com.vocabforge.domain.model.MediaItem
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.PracticeCard
import com.vocabforge.domain.model.SkillType
import com.vocabforge.domain.model.WordDetails
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class WordDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val wordRepository: WordRepository,
    private val collectionRepository: CollectionRepository,
    private val studyRepository: StudyRepository,
    private val mediaDownloader: MediaDownloader,
    private val audioPlayer: AudioPlayer,
) : ViewModel() {
    val vocabularyId: Long = savedStateHandle.get<String>("wordId")?.toLongOrNull() ?: 0

    private val _details = MutableStateFlow<WordDetails?>(null)
    val details: StateFlow<WordDetails?> = _details

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _downloading = MutableStateFlow(false)
    val downloading: StateFlow<Boolean> = _downloading

    private val _cards = MutableStateFlow<List<PracticeCard>>(emptyList())
    val cards: StateFlow<List<PracticeCard>> = _cards

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted

    val collections: StateFlow<List<CollectionRow>> = collectionRepository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            if (_details.value == null) _loading.value = true
            runCatching { wordRepository.getDetails(vocabularyId) }
                .onSuccess { detail ->
                    _details.value = detail
                    _error.value = if (detail == null) "Word not found." else null
                    _cards.value = detail?.meanings.orEmpty().flatMap { meaning ->
                        studyRepository.getCardsForMeaning(meaning.id)
                    }
                }
                .onFailure { error ->
                    _error.value = error.message ?: "Could not load this word."
                }
            _loading.value = false
        }
    }

    fun playAudio(type: MediaType) {
        val detail = _details.value ?: return
        val fallbackTypes = if (type == MediaType.UK_AUDIO) {
            listOf(MediaType.UK_AUDIO, MediaType.US_AUDIO, MediaType.TTS)
        } else {
            listOf(type, MediaType.UK_AUDIO, MediaType.US_AUDIO, MediaType.TTS)
        }
        val media = fallbackTypes.firstNotNullOfOrNull { candidate ->
            detail.media.firstOrNull { it.type == candidate }
        }
        if (media?.localPath?.isNotBlank() == true &&
            audioPlayer.playFile(media.localPath)
        ) {
            return
        }
        if (media?.remoteUrl?.isNotBlank() == true) {
            audioPlayer.playRemote(media.remoteUrl, fallbackText = detail.word)
            return
        }
        audioPlayer.speak(detail.word)
    }

    fun speak() {
        audioPlayer.speak(_details.value?.word.orEmpty())
    }

    fun downloadMedia() {
        if (_downloading.value) return
        viewModelScope.launch {
            _downloading.value = true
            runCatching { mediaDownloader.downloadForVocabulary(vocabularyId) }
                .onSuccess { count ->
                    _message.value = if (count > 0) {
                        "Downloaded $count media file${if (count == 1) "" else "s"} for offline use."
                    } else {
                        "No downloadable audio or image found."
                    }
                    refresh()
                }
                .onFailure { error ->
                    _message.value = error.message ?: "Could not download media."
                }
            _downloading.value = false
        }
    }

    fun setCardEnabled(card: PracticeCard, enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                studyRepository.setCardTypeEnabled(card, enabled)
                refresh()
            }.onFailure { error ->
                _message.value = error.message ?: "Could not update this learning card."
            }
        }
    }

    fun toggleCollection(collectionId: Long) {
        val details = _details.value ?: return
        val collection = collections.value.firstOrNull { it.id == collectionId } ?: return
        viewModelScope.launch {
            if (details.collections.contains(collection.name)) {
                collectionRepository.removeWord(collectionId, vocabularyId)
            } else {
                collectionRepository.addWord(collectionId, vocabularyId)
            }
            refresh()
        }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            runCatching { wordRepository.deleteWord(vocabularyId) }
                .onSuccess {
                    _deleted.value = true
                    onDeleted()
                }
                .onFailure { error ->
                    _message.value = error.message ?: "Could not delete this word."
                }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun skillLabel(card: PracticeCard): String = when (card.cardType.name) {
        "RECOGNITION" -> "Recognition"
        "PRODUCTION" -> "Production"
        "CLOZE" -> "Cloze"
        "LISTENING" -> "Listening"
        else -> "Context"
    }

    fun mediaFor(type: MediaType): MediaItem? =
        _details.value?.media?.firstOrNull { it.type == type }

    fun audioLabel(type: MediaType): String = when (type) {
        MediaType.UK_AUDIO -> "UK"
        MediaType.US_AUDIO -> "US"
        else -> "Audio"
    }
}
