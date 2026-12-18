package com.vocabforge.feature.exercise

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.media.AudioPlayer
import com.vocabforge.data.media.AudioRecorder
import com.vocabforge.data.preferences.SettingsRepository
import com.vocabforge.data.repository.StudyRepository
import com.vocabforge.domain.adaptive.AdaptiveEngine
import com.vocabforge.domain.adaptive.SkillSignal
import com.vocabforge.domain.exercise.Exercise
import com.vocabforge.domain.exercise.ExerciseEngine
import com.vocabforge.domain.exercise.errorHint
import com.vocabforge.domain.exercise.isCorrect
import com.vocabforge.domain.exercise.matchingCorrect
import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.domain.model.PracticeCard
import com.vocabforge.domain.model.SkillType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random

data class ExerciseSessionUiState(
    val loading: Boolean = true,
    val modeLabel: String = "Practice",
    val exercises: List<Exercise> = emptyList(),
    val index: Int = 0,
    val input: String = "",
    val selectedTokens: List<String> = emptyList(),
    val matchingWord: String? = null,
    val matchingDefinition: String? = null,
    val matchedPairs: Map<String, String> = emptyMap(),
    val feedback: Boolean? = null,
    val hint: String? = null,
    val retryUsed: Boolean = false,
    /** Spelling only: the correct spelling is shown after a correct answer, a second miss, or "Show answer". */
    val spellingRevealed: Boolean = false,
    val correctCount: Int = 0,
    val finished: Boolean = false,
    val recording: Boolean = false,
    val recordingPath: String? = null,
    val saving: Boolean = false,
    val error: String? = null,
) {
    val current: Exercise? get() = exercises.getOrNull(index)
    val total: Int get() = exercises.size
}

@HiltViewModel
class ExerciseSessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val studyRepository: StudyRepository,
    private val settingsRepository: SettingsRepository,
    private val exerciseEngine: ExerciseEngine,
    private val adaptiveEngine: AdaptiveEngine,
    private val audioPlayer: AudioPlayer,
    private val audioRecorder: AudioRecorder,
) : ViewModel() {
    private val mode: String = savedStateHandle.get<String>("mode") ?: ExerciseType.MULTIPLE_CHOICE.name
    private val _state = MutableStateFlow(ExerciseSessionUiState())
    val state: StateFlow<ExerciseSessionUiState> = _state
    private var startedAt = System.currentTimeMillis()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = ExerciseSessionUiState(loading = true, modeLabel = label(mode))
            try {
                val cards = studyRepository.getAllCards()
                if (cards.isEmpty()) {
                    _state.value = _state.value.copy(loading = false, finished = true)
                    return@launch
                }
                val settings = settingsRepository.settings.first()
                val attempts = studyRepository.allExerciseAttempts()
                val stats = attempts.groupBy { it.meaningId }.mapValues { (_, rows) ->
                    rows.size to rows.count { it.isCorrect }
                }
                val random = Random(System.nanoTime())
                val shuffled = cards.filter { it.cardType == CardType.RECOGNITION }.shuffled(random)
                val skillSignals = cards.associate { card ->
                    card.meaningId to studyRepository.skillsForMeaning(card.meaningId).map {
                        SkillSignal(it.skillType, it.attempts, it.correct)
                    }
                }
                val candidates = if (shuffled.isEmpty()) cards else shuffled
                // Spelling starts with the words the learner has spelled least, or never.
                val ordered = if (mode == ExerciseType.SPELLING.name) {
                    candidates.sortedBy { card ->
                        skillSignals[card.meaningId].orEmpty()
                            .firstOrNull { it.skill == SkillType.SPELLING && it.attempts > 0 }
                            ?.let { it.correct.toDouble() / it.attempts }
                            ?: -1.0
                    }
                } else {
                    candidates
                }
                val session = ordered.take(settings.sessionSize)
                val exercises = session.mapIndexed { index, card ->
                    val type = if (mode == MODE_ADAPTIVE) {
                        val skills = skillSignals[card.meaningId].orEmpty()
                        if (skills.isNotEmpty()) {
                            adaptiveEngine.chooseFromSkills(skills, index).type
                        } else {
                            val stat = stats[card.meaningId] ?: (0 to 0)
                            adaptiveEngine.choose(stat.first, stat.second, index).type
                        }
                    } else {
                        runCatching { ExerciseType.valueOf(mode) }
                            .getOrDefault(ExerciseType.MULTIPLE_CHOICE)
                    }
                    exerciseEngine.generate(type, card, cards, random.nextLong())
                }
                startedAt = System.currentTimeMillis()
                _state.value = ExerciseSessionUiState(
                    loading = false,
                    modeLabel = label(mode),
                    exercises = exercises,
                )
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    error = error.message ?: "Could not prepare this practice session.",
                )
            }
        }
    }

    fun setInput(value: String) {
        _state.value = _state.value.copy(input = value)
    }

    fun toggleToken(token: String) {
        val state = _state.value
        if (state.feedback != null) return
        _state.value = state.copy(selectedTokens = state.selectedTokens + token)
    }

    fun clearTokens() {
        _state.value = _state.value.copy(selectedTokens = emptyList())
    }

    fun selectMatchingWord(word: String) {
        val state = _state.value
        if (state.feedback != null || state.matchedPairs.containsKey(word)) return
        val definition = state.matchingDefinition
        if (definition == null) {
            _state.value = state.copy(matchingWord = word)
            return
        }
        _state.value = state.copy(
            matchingWord = null,
            matchingDefinition = null,
            matchedPairs = state.matchedPairs + (word to definition),
        )
    }

    fun selectMatchingDefinition(definition: String) {
        val state = _state.value
        if (state.feedback != null || state.matchedPairs.containsValue(definition)) return
        val word = state.matchingWord
        if (word == null) {
            _state.value = state.copy(matchingDefinition = definition)
            return
        }
        _state.value = state.copy(
            matchingWord = null,
            matchingDefinition = null,
            matchedPairs = state.matchedPairs + (word to definition),
        )
    }

    fun submitMatching() {
        val exercise = _state.value.current ?: return
        val state = _state.value
        if (state.feedback != null || state.saving) return
        val correct = exercise.matchingCorrect(state.matchedPairs)
        record(exercise, state.matchedPairs.entries.joinToString("; ") { "${it.key}=${it.value}" }, correct)
    }

    fun retry() {
        val state = _state.value
        if (state.feedback != false || state.retryUsed) return
        _state.value = state.copy(
            input = if (state.current?.type?.let { it in KEEP_INPUT_ON_RETRY } == true) state.input else "",
            feedback = null,
            hint = null,
            retryUsed = true,
            matchingWord = null,
            matchingDefinition = null,
            matchedPairs = emptyMap(),
        )
    }

    /** Spelling only: give up on retrying and show the correct spelling. */
    fun revealSpelling() {
        val state = _state.value
        if (state.current?.type != ExerciseType.SPELLING || state.feedback != false) return
        _state.value = state.copy(spellingRevealed = true)
    }

    fun playExerciseAudio() {
        val exercise = _state.value.current ?: return
        if (exercise.speakText.isNotBlank()) {
            audioPlayer.speak(exercise.speakText)
            return
        }
        // Fall through to the next source when a file is missing/unplayable
        // instead of failing silently.
        if (exercise.audioPath.isNotBlank() && audioPlayer.playFile(exercise.audioPath)) {
            return
        }
        if (exercise.audioUrl.isNotBlank()) {
            audioPlayer.playRemote(exercise.audioUrl, fallbackText = exercise.word)
            return
        }
        audioPlayer.speak(exercise.word)
    }

    fun startRecording() {
        val state = _state.value
        if (state.recording) return
        runCatching {
            audioRecorder.start()
            _state.value = state.copy(recording = true, error = null)
        }.onFailure {
            _state.value = state.copy(error = "Could not start recording: ${it.message}")
        }
    }

    fun stopRecording() {
        val state = _state.value
        if (!state.recording) return
        runCatching { audioRecorder.stop() }
            .onSuccess { file ->
                _state.value = state.copy(
                    recording = false,
                    recordingPath = file?.absolutePath,
                    error = if (file == null) "No recording was captured. Try again." else null,
                )
            }
            .onFailure { error ->
                _state.value = state.copy(
                    recording = false,
                    error = "Could not stop recording: ${error.message}",
                )
            }
    }

    fun playRecording() {
        val path = _state.value.recordingPath ?: return
        audioRecorder.play(java.io.File(path))
    }

    fun submit() {
        val state = _state.value
        val exercise = state.current ?: return
        if (state.feedback != null || state.saving) return
        if (exercise.type == ExerciseType.WORD_MATCHING) {
            submitMatching()
            return
        }
        val answer = state.input
        record(exercise, answer, exercise.isCorrect(answer))
    }

    fun selfAssess(correct: Boolean) {
        val state = _state.value
        val exercise = state.current ?: return
        if (state.feedback != null || state.saving || state.recording) return
        record(exercise, state.recordingPath.orEmpty(), correct)
    }

    fun reportError(message: String) {
        _state.value = _state.value.copy(error = message)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun speakWord() {
        _state.value.current?.let { audioPlayer.speak(it.word) }
    }

    fun next() {
        val state = _state.value
        if (state.feedback == null || state.saving) return
        // After a first spelling miss the learner must retry or ask for the answer first.
        if (state.current?.type == ExerciseType.SPELLING && !state.spellingRevealed) return
        if (state.recording) {
            runCatching { audioRecorder.stop() }
        }
        val nextIndex = state.index + 1
        startedAt = System.currentTimeMillis()
        _state.value = if (nextIndex >= state.exercises.size) {
            state.copy(finished = true, feedback = null)
        } else {
            state.copy(
                index = nextIndex,
                input = "",
                selectedTokens = emptyList(),
                matchingWord = null,
                matchingDefinition = null,
                matchedPairs = emptyMap(),
                feedback = null,
                hint = null,
                retryUsed = false,
                spellingRevealed = false,
                recording = false,
                recordingPath = null,
                error = null,
            )
        }
    }

    private fun record(exercise: Exercise, answer: String, correct: Boolean) {
        if (_state.value.saving || _state.value.feedback != null) return
        _state.value = _state.value.copy(saving = true, error = null)
        val responseTime = System.currentTimeMillis() - startedAt
        viewModelScope.launch {
            try {
                studyRepository.recordExercise(
                    meaningId = exercise.meaningId,
                    exerciseType = exercise.type,
                    userAnswer = answer,
                    correctAnswer = exercise.answer,
                    isCorrect = correct,
                    responseTimeMs = responseTime,
                )
                val state = _state.value
                _state.value = state.copy(
                    saving = false,
                    feedback = correct,
                    hint = if (correct) null else exercise.errorHint(answer),
                    correctCount = state.correctCount + if (correct) 1 else 0,
                    spellingRevealed = exercise.type == ExerciseType.SPELLING && (correct || state.retryUsed),
                    input = if (exercise.type == ExerciseType.SENTENCE_CONSTRUCTION) state.input else answer,
                )
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    saving = false,
                    error = error.message ?: "Could not save this answer.",
                )
            }
        }
    }

    override fun onCleared() {
        audioRecorder.release()
        audioPlayer.stop()
        super.onCleared()
    }

    private fun label(mode: String): String = when (mode) {
        MODE_ADAPTIVE -> "Adaptive practice"
        ExerciseType.MULTIPLE_CHOICE.name -> "Multiple choice"
        ExerciseType.FILL_BLANK.name -> "Fill in the blank"
        ExerciseType.LISTENING.name -> "Listening"
        ExerciseType.WORD_MATCHING.name -> "Word matching"
        ExerciseType.SENTENCE_CONSTRUCTION.name -> "Sentence construction"
        ExerciseType.PRONUNCIATION.name -> "Pronunciation"
        ExerciseType.COLLOCATION.name -> "Collocations"
        ExerciseType.CONTEXTUAL.name -> "In context"
        ExerciseType.SPELLING.name -> "Spelling"
        else -> "Practice"
    }

    companion object {
        const val MODE_ADAPTIVE = "ADAPTIVE"
        private val KEEP_INPUT_ON_RETRY = setOf(ExerciseType.SENTENCE_CONSTRUCTION, ExerciseType.SPELLING)
    }
}
