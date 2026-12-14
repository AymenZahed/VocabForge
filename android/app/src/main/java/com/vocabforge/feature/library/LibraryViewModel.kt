package com.vocabforge.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.local.relation.CollectionRow
import com.vocabforge.data.repository.CollectionRepository
import com.vocabforge.data.repository.WordRepository
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.WordSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val wordRepository: WordRepository,
    private val collectionRepository: CollectionRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val collectionId = MutableStateFlow<Long?>(null)
    private val cefrFilter = MutableStateFlow<String?>(null)
    private val stateFilter = MutableStateFlow<LearningState?>(null)
    private val sortMode = MutableStateFlow(WordSort.ALPHABETICAL)
    private val _collectionError = MutableStateFlow<String?>(null)
    val collectionError: StateFlow<String?> = _collectionError

    val collections: StateFlow<List<CollectionRow>> = collectionRepository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val words: StateFlow<List<WordSummary>> = combine(
        query.debounce(150),
        collectionId,
        cefrFilter,
        stateFilter,
        sortMode,
    ) { search, collection, cefr, state, sort ->
        FilterRequest(search, collection, cefr, state, sort)
    }
        .flatMapLatest { request ->
            wordRepository.observeWords(request.search, request.collection).map { rows ->
                rows.asSequence()
                    .filter { request.cefr == null || it.cefrLevel.equals(request.cefr, true) }
                    .filter { request.state == null || it.state == request.state }
                    .sortedWith(request.sort.comparator)
                    .toList()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val searchText: StateFlow<String> = query
    val selectedCollection: StateFlow<Long?> = collectionId
    val selectedCefr: StateFlow<String?> = cefrFilter
    val selectedState: StateFlow<LearningState?> = stateFilter
    val selectedSort: StateFlow<WordSort> = sortMode

    fun setQuery(value: String) {
        query.value = value
    }

    fun setCollection(id: Long?) {
        collectionId.value = id
    }

    fun setCefr(value: String?) {
        cefrFilter.value = value
    }

    fun setState(value: LearningState?) {
        stateFilter.value = value
    }

    fun setSort(value: WordSort) {
        sortMode.value = value
    }

    fun createCollection(name: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            _collectionError.value = null
            runCatching { collectionRepository.create(name) }
                .onSuccess { id ->
                    if (id > 0) {
                        onCreated(id)
                    } else {
                        _collectionError.value = "That collection name is already in use."
                    }
                }
                .onFailure { error ->
                    _collectionError.value = error.message ?: "Could not create this collection."
                }
        }
    }

    fun clearCollectionError() {
        _collectionError.value = null
    }

    fun deleteCollection(id: Long) {
        viewModelScope.launch {
            collectionRepository.delete(id)
            if (collectionId.value == id) collectionId.value = null
        }
    }
}

private data class FilterRequest(
    val search: String,
    val collection: Long?,
    val cefr: String?,
    val state: LearningState?,
    val sort: WordSort,
)

enum class WordSort(val label: String, val comparator: Comparator<WordSummary>) {
    ALPHABETICAL("A-Z", compareBy(String.CASE_INSENSITIVE_ORDER) { it.word }),
    RECENT("Recent", compareByDescending { it.createdAt }),
    DIFFICULTY("Difficulty", compareByDescending { it.difficulty }),
    LAPSES("Needs work", compareByDescending { it.lapses }),
}
