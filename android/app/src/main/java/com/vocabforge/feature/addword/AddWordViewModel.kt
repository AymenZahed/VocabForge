package com.vocabforge.feature.addword

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.local.relation.CollectionRow
import com.vocabforge.data.media.AudioPlayer
import com.vocabforge.data.media.MediaDownloader
import com.vocabforge.data.preferences.AppSettings
import com.vocabforge.data.preferences.SettingsRepository
import com.vocabforge.data.remote.AiEnrichmentService
import com.vocabforge.data.remote.AiField
import com.vocabforge.data.remote.AiFieldRequest
import com.vocabforge.data.remote.BackendClient
import com.vocabforge.data.remote.BackendLookup
import com.vocabforge.data.remote.DictionarySuggestionsException
import com.vocabforge.data.remote.ImageCandidate
import com.vocabforge.data.remote.ImageMeaning
import com.vocabforge.data.remote.ImageSearchRequest
import com.vocabforge.data.remote.ImageSearchService
import com.vocabforge.data.remote.MeaningImageSearchService
import com.vocabforge.data.remote.aiFieldKey
import com.vocabforge.data.repository.CollectionRepository
import com.vocabforge.data.repository.WordRepository
import com.vocabforge.domain.model.AddWordResult
import com.vocabforge.domain.model.ContentOrigin
import com.vocabforge.domain.model.NewExampleInput
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.NewMediaInput
import com.vocabforge.domain.model.NewWordInput
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AddWordViewModel @Inject constructor(
    private val wordRepository: WordRepository,
    collectionRepository: CollectionRepository,
    private val settingsRepository: SettingsRepository,
    private val backendClient: BackendClient,
    private val basicImageSearch: ImageSearchService,
    private val meaningImageSearch: MeaningImageSearchService,
    private val aiEnrichment: AiEnrichmentService,
    private val mediaDownloader: MediaDownloader,
    private val audioPlayer: AudioPlayer,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val collections: StateFlow<List<CollectionRow>> = collectionRepository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val _saved = MutableSharedFlow<Long>(replay = 1)
    val saved: SharedFlow<Long> = _saved

    private val _lookingUp = MutableStateFlow(false)
    val lookingUp: StateFlow<Boolean> = _lookingUp

    private val _lookup = MutableSharedFlow<BackendLookup>()
    val lookup: SharedFlow<BackendLookup> = _lookup

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions

    private val _imageSearch = MutableStateFlow<ImageSearchUiState?>(null)
    val imageSearch: StateFlow<ImageSearchUiState?> = _imageSearch
    private var imageSearchJob: Job? = null

    private val _importedImage = MutableSharedFlow<ImportedImage>()
    val importedImage: SharedFlow<ImportedImage> = _importedImage

    private val _aiFieldLoading = MutableStateFlow<String?>(null)
    val aiFieldLoading: StateFlow<String?> = _aiFieldLoading

    private val _aiFieldSuggestion = MutableSharedFlow<AiFieldSuggestion>()
    val aiFieldSuggestion: SharedFlow<AiFieldSuggestion> = _aiFieldSuggestion

    fun save(input: NewWordInput) {
        if (_saving.value) return
        viewModelScope.launch {
            _saving.value = true
            try {
                when (val result = wordRepository.addWord(input)) {
                    is AddWordResult.Invalid -> _message.value = result.reason
                    is AddWordResult.Added -> {
                        if (result.addedMeanings == 0) {
                            _message.value = "That word and meaning already exist."
                        } else {
                            val settings = settingsRepository.settings.first()
                            if (settings.autoDownloadMedia) {
                                mediaDownloader.downloadForVocabulary(result.vocabularyId)
                            }
                            _saved.emit(result.vocabularyId)
                        }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _message.value = error.message ?: "Could not save this word."
            } finally {
                _saving.value = false
            }
        }
    }

    fun previewAudio(word: String, media: List<NewMediaInput>) {
        val preferred = listOf(MediaType.UK_AUDIO, MediaType.US_AUDIO, MediaType.TTS)
            .firstNotNullOfOrNull { type -> media.firstOrNull { it.type == type } }
        when {
            preferred?.localPath?.isNotBlank() == true -> audioPlayer.playFile(preferred.localPath)
            preferred?.remoteUrl?.isNotBlank() == true -> audioPlayer.playRemote(preferred.remoteUrl)
            else -> audioPlayer.speak(word)
        }
    }

    fun lookup(word: String, generateAi: Boolean) {
        if (word.isBlank() || _lookingUp.value) return
        viewModelScope.launch {
            _lookingUp.value = true
            _suggestions.value = emptyList()
            _message.value = null
            try {
                val settings = settingsRepository.settings.first()
                backendClient.lookup(settings.backendUrl, word.trim(), generateAi)
                    .mapCatching { result ->
                        when {
                            generateAi && settings.aiConfigured -> enrichWithAi(result, settings)
                            generateAi && settings.backendUrl.isBlank() -> result.copy(
                                warnings = result.warnings + "AI is not configured. Add a base URL and model in Profile → AI.",
                            )
                            else -> result
                        }
                    }
                    .onSuccess {
                        _suggestions.value = emptyList()
                        _lookup.emit(it)
                    }
                    .onFailure { error ->
                        if (error is DictionarySuggestionsException) {
                            _suggestions.value = error.suggestions
                            _message.value =
                                "No dictionary entry for \"${error.word}\". Pick a suggestion near the search bar."
                        } else {
                            _suggestions.value = emptyList()
                            _message.value = error.message ?: "Lookup failed"
                        }
                    }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _message.value = error.message ?: "Lookup failed"
            } finally {
                _lookingUp.value = false
            }
        }
    }

    fun searchImages(
        meaningIndex: Int,
        word: String,
        meaning: String = "",
        partOfSpeech: String = "",
        synonyms: List<String> = emptyList(),
        otherDefinitions: List<String> = emptyList(),
        examples: List<String> = emptyList(),
        visualDescription: String = "",
        mode: ImageSearchMode = ImageSearchMode.AI,
    ) {
        val query = word.trim()
        if (query.isBlank() && meaning.isBlank()) return
        startImageSearch(
            meaningIndex = meaningIndex,
            request = ImageSearchRequest(
                word = query,
                partOfSpeech = partOfSpeech,
                definition = meaning,
                synonyms = synonyms,
                otherDefinitions = otherDefinitions,
                examples = examples,
            ),
            visualDescription = visualDescription,
            mode = mode,
        )
    }

    fun retryImageSearch(visualDescription: String) {
        val current = _imageSearch.value ?: return
        startImageSearch(
            meaningIndex = current.meaningIndex,
            request = current.request,
            visualDescription = visualDescription,
            mode = current.mode,
        )
    }

    fun importImage(meaningIndex: Int, uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching {
                    val directory = File(context.filesDir, "images").apply { mkdirs() }
                    val target = File(directory, "user_${UUID.randomUUID()}.img")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Could not open the selected image.")
                    target.absolutePath
                }.getOrNull()
            }
            if (path == null) {
                _message.value = "Could not import that image. Try another photo."
            } else {
                _importedImage.emit(ImportedImage(meaningIndex, path))
            }
        }
    }

    fun dismissImageSearch() {
        imageSearchJob?.cancel()
        imageSearchJob = null
        _imageSearch.value = null
    }

    private fun startImageSearch(
        meaningIndex: Int,
        request: ImageSearchRequest,
        visualDescription: String,
        mode: ImageSearchMode,
    ) {
        imageSearchJob?.cancel()
        _message.value = null
        _imageSearch.value = ImageSearchUiState(
            meaningIndex = meaningIndex,
            request = request,
            loading = true,
            visualDescription = visualDescription,
            mode = mode,
        )
        imageSearchJob = viewModelScope.launch {
            try {
                ensureActive()
                if (mode == ImageSearchMode.BASIC) {
                    val description = visualDescription.ifBlank { request.definition }
                    val outcome = basicImageSearch.search(
                        request = request.copy(
                            definition = description,
                            visualDescription = description,
                        ),
                        maxQueries = 5,
                        perProviderLimit = 10,
                    )
                    ensureActive()
                    _imageSearch.value = ImageSearchUiState(
                        meaningIndex = meaningIndex,
                        request = request,
                        loading = false,
                        visualDescription = description,
                        images = outcome.images,
                        warnings = outcome.warnings,
                        mode = mode,
                    )
                } else {
                    val settings = settingsRepository.settings.first()
                    ensureActive()
                    val outcome = meaningImageSearch.search(
                        request = request,
                        settings = settings,
                        visualDescriptionOverride = visualDescription,
                    )
                    ensureActive()
                    _imageSearch.value = ImageSearchUiState(
                        meaningIndex = meaningIndex,
                        request = request,
                        loading = false,
                        meaning = outcome.meaning,
                        visualDescription = outcome.meaning.visualDescription,
                        images = outcome.images,
                        warnings = outcome.warnings,
                        mode = mode,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (isActive) {
                    _imageSearch.value = _imageSearch.value?.copy(
                        loading = false,
                        warnings = listOf(
                            "Image search could not finish. Edit the description or try again.",
                        ),
                    )
                }
            }
        }
    }

    fun requestAiField(
        meaningIndex: Int,
        field: AiField,
        word: String,
        partOfSpeech: String,
        definition: String,
        currentValue: String,
        otherDefinitions: List<String> = emptyList(),
        targetLanguage: String = "",
    ) {
        val key = aiFieldKey(meaningIndex, field)
        if (_aiFieldLoading.value != null) return
        if (word.isBlank()) {
            _message.value = "Enter a word before using AI."
            return
        }
        _aiFieldLoading.value = key
        viewModelScope.launch {
            _message.value = null
            try {
                val settings = settingsRepository.settings.first()
                aiEnrichment.suggestField(
                    request = AiFieldRequest(
                        field = field,
                        word = word.trim(),
                        partOfSpeech = partOfSpeech,
                        definition = definition,
                        currentValue = currentValue,
                        otherDefinitions = otherDefinitions,
                        targetLanguage = targetLanguage,
                    ),
                    settings = settings,
                ).onSuccess { value ->
                    _aiFieldSuggestion.emit(
                        AiFieldSuggestion(
                            meaningIndex = meaningIndex,
                            field = field,
                            value = value,
                        ),
                    )
                }.onFailure { error ->
                    _message.value = error.message ?: "AI field assist failed."
                }
            } finally {
                _aiFieldLoading.value = null
            }
        }
    }

    private suspend fun enrichWithAi(
        result: BackendLookup,
        settings: AppSettings,
    ): BackendLookup {
        val first = result.input.meanings.firstOrNull() ?: return result
        return aiEnrichment.enrich(
            word = result.input.word,
            partOfSpeech = first.partOfSpeech,
            definition = first.definition,
            settings = settings,
        ).fold(
            onSuccess = { ai ->
                val examples = ai.examples.ifEmpty { first.examples }
                val enriched = first.copy(
                    examples = examples,
                    exampleDetails = examples.map {
                        NewExampleInput(text = it, origin = ContentOrigin.AI)
                    },
                    synonyms = ai.synonyms.ifEmpty { first.synonyms },
                    antonyms = ai.antonyms.ifEmpty { first.antonyms },
                    register = ai.register.ifBlank { first.register },
                    collocations = ai.collocations.ifEmpty { first.collocations },
                    wordForms = ai.wordForms.ifEmpty { first.wordForms },
                    cefrLevel = ai.cefrLevel.ifBlank { first.cefrLevel },
                    notes = ai.notes.ifBlank { first.notes },
                    origin = ContentOrigin.AI,
                )
                result.copy(
                    input = result.input.copy(
                        meanings = listOf(enriched) + result.input.meanings.drop(1),
                    ),
                    warnings = result.warnings.filterNot { it.startsWith("AI enrichment needs") },
                    origin = ContentOrigin.AI,
                )
            },
            onFailure = { error ->
                result.copy(warnings = result.warnings + "AI: ${error.message}")
            },
        )
    }

    fun clearMessage() {
        _message.value = null
    }
}

data class AiFieldSuggestion(
    val meaningIndex: Int,
    val field: AiField,
    val value: String,
)

enum class ImageSearchMode {
    BASIC,
    AI,
}

data class ImportedImage(
    val meaningIndex: Int,
    val localPath: String,
)

data class ImageSearchUiState(
    val meaningIndex: Int,
    val request: ImageSearchRequest,
    val loading: Boolean,
    val meaning: ImageMeaning? = null,
    val visualDescription: String = "",
    val images: List<ImageCandidate> = emptyList(),
    val warnings: List<String> = emptyList(),
    val mode: ImageSearchMode = ImageSearchMode.AI,
)
