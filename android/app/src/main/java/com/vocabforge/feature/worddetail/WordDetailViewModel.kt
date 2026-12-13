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
            _details.value = wordRepository.getDetails(vocabularyId)
            _cards.value = studyRepository.getCardsForMeaning(
                _details.value?.meanings?.firstOrNull()?.id ?: return@launch,
            )
        }
    }

    fun playAudio(type: MediaType) {
        val media = _details.value?.media?.firstOrNull { it.type == type }
        if (media == null) {
            audioPlayer.speak(_details.value?.word.orEmpty())
            return
        }
        if (media.localPath.isNotBlank()) {
            audioPlayer.playFile(media.localPath)
        } else if (media.remoteUrl.isNotBlank()) {
            audioPlayer.playRemote(media.remoteUrl)
        } else {
            audioPlayer.speak(_details.value?.word.orEmpty())
        }
    }

    fun speak() {
        audioPlayer.speak(_details.value?.word.orEmpty())
    }

    fun downloadMedia() {
        viewModelScope.launch {
            val count = mediaDownloader.downloadForVocabulary(vocabularyId)
            _message.value = if (count > 0) {
                "Downloaded $count media file${if (count == 1) "" else "s"} for offline use."
            } else {
                "No downloadable audio or image found."
            }
            refresh()
        }
    }

    fun setCardEnabled(card: PracticeCard, enabled: Boolean) {
        viewModelScope.launch {
            studyRepository.setCardTypeEnabled(card, enabled)
            refresh()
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
            wordRepository.deleteWord(vocabularyId)
            _deleted.value = true
            onDeleted()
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
