package com.vocabforge.feature.exercise

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import com.vocabforge.domain.exercise.Letter
import com.vocabforge.domain.exercise.LetterStatus
import com.vocabforge.domain.exercise.SpellingMode
import com.vocabforge.domain.exercise.spellingDiff
import com.vocabforge.ui.theme.SplineSansMono
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.domain.exercise.Exercise
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.ui.components.LoadingState
import com.vocabforge.ui.components.SectionLabel
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchSecondaryButton
import com.vocabforge.ui.theme.BrandBright
import com.vocabforge.ui.theme.BrandDeep
import com.vocabforge.ui.theme.Success
import com.vocabforge.ui.theme.SuccessContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseSessionScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExerciseSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val recordPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.startRecording()
        } else {
            viewModel.reportError("Microphone permission is needed to record pronunciation.")
        }
    }

    when {
        state.loading -> LoadingState(modifier = modifier, message = "Preparing your exercise…")

        state.error != null && state.exercises.isEmpty() -> ExerciseLoadError(
            message = state.error.orEmpty(),
            onRetry = viewModel::load,
            onBack = onBack,
            modifier = modifier,
        )

        state.finished -> FinishSummary(
            state = state,
            onAgain = viewModel::load,
            onBack = onBack,
            modifier = modifier,
        )

        else -> {
            val exercise = state.current
            if (exercise == null) {
                FinishSummary(state, viewModel::load, onBack, modifier)
            } else {
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surface,
                                    MaterialTheme.colorScheme.background,
                                ),
                            ),
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StitchIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Go back",
                                onClick = onBack,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            )
                            Column(Modifier.weight(1f)) {
                                Text(state.modeLabel, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Focused practice",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                ),
                            ) {
                                Text(
                                    "${state.index + 1} / ${state.total}",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(
                                        ((state.index + 1f) / state.total.coerceAtLeast(1))
                                            .coerceIn(0f, 1f),
                                    )
                                    .height(5.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            state.error?.let { error ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            error,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            "Dismiss",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier
                                                .clickable(onClick = viewModel::clearError)
                                                .padding(4.dp),
                                        )
                                    }
                                }
                            }

                            when {
                                exercise.type == ExerciseType.PRONUNCIATION -> {
                                    PronunciationCard(
                                        exercise = exercise,
                                        recording = state.recording,
                                        recordingPath = state.recordingPath,
                                        feedback = state.feedback,
                                        onHearModel = viewModel::playExerciseAudio,
                                        onPlayRecording = viewModel::playRecording,
                                        onRecord = {
                                            if (ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO,
                                                ) == PackageManager.PERMISSION_GRANTED
                                            ) {
                                                if (state.recording) {
                                                    viewModel.stopRecording()
                                                } else {
                                                    viewModel.startRecording()
                                                }
                                            } else {
                                                recordPermission.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        },
                                    )
                                    if (state.feedback == null) {
                                        if (state.recording) {
                                            Text(
                                                "Stop recording before assessing your pronunciation.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        } else {
                                            StitchPrimaryButton(
                                                text = "I Said It Clearly",
                                                onClick = { viewModel.selfAssess(true) },
                                                enabled = !state.saving,
                                            )
                                            StitchSecondaryButton(
                                                text = "Not Yet",
                                                onClick = { viewModel.selfAssess(false) },
                                                enabled = !state.saving,
                                            )
                                            Text(
                                                "Recording is optional. Assess your own pronunciation honestly.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }

                                exercise.type == ExerciseType.SENTENCE_CONSTRUCTION -> {
                                    PromptCard(exercise.prompt)
                                    Text(
                                        "Write a complete sentence that uses this word.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    StitchAnswerField(
                                        value = state.input,
                                        onValueChange = viewModel::setInput,
                                        label = "Your sentence",
                                        minLines = 3,
                                        enabled = state.feedback == null,
                                    )
                                    if (state.feedback == null) {
                                        StitchPrimaryButton(
                                            text = "Check Sentence",
                                            onClick = viewModel::submit,
                                            enabled = state.input.isNotBlank() && !state.saving,
                                        )
                                    }
                                }

                                exercise.type == ExerciseType.SPELLING -> {
                                    SpellingPrompt(
                                        exercise = exercise,
                                        onPlay = viewModel::playExerciseAudio,
                                    )
                                    if (state.feedback == null) {
                                        SpellingField(
                                            value = state.input,
                                            onValueChange = viewModel::setInput,
                                            onDone = {
                                                if (state.input.isNotBlank()) viewModel.submit()
                                            },
                                        )
                                        StitchPrimaryButton(
                                            text = "Check Spelling",
                                            onClick = viewModel::submit,
                                            enabled = state.input.isNotBlank() && !state.saving,
                                        )
                                    }
                                }

                                exercise.pairs.isNotEmpty() -> {
                                    val words = remember(exercise.pairs) {
                                        exercise.pairs.map { it.word }.shuffled()
                                    }
                                    val definitions = remember(exercise.pairs) {
                                        exercise.pairs.map { it.definition }.shuffled()
                                    }
                                    Text(
                                        "Select a word, then its meaning.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text("Words", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        words.forEach { word ->
                                            val matched = state.matchedPairs.containsKey(word)
                                            StitchChip(
                                                text = word,
                                                selected = state.matchingWord == word || matched,
                                                enabled = state.feedback == null && !matched,
                                                onClick = { viewModel.selectMatchingWord(word) },
                                            )
                                        }
                                    }
                                    Text("Meanings", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        definitions.forEach { definition ->
                                            val matched = state.matchedPairs.containsValue(definition)
                                            StitchChip(
                                                text = definition,
                                                selected = state.matchingDefinition == definition || matched,
                                                enabled = state.feedback == null && !matched,
                                                onClick = { viewModel.selectMatchingDefinition(definition) },
                                            )
                                        }
                                    }
                                    if (state.feedback == null) {
                                        StitchPrimaryButton(
                                            text = "Check Matches",
                                            onClick = viewModel::submitMatching,
                                            enabled = state.matchedPairs.size == exercise.pairs.size && !state.saving,
                                        )
                                    }
                                }

                                exercise.options.isNotEmpty() -> {
                                    PromptCard(exercise.prompt)
                                    if (exercise.type == ExerciseType.LISTENING) {
                                        StitchSecondaryButton(
                                            text = "Play Audio",
                                            onClick = viewModel::playExerciseAudio,
                                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                                        )
                                    }
                                    exercise.options.forEach { option ->
                                        val selected = state.input == option
                                        val correctOption = state.feedback != null && option == exercise.answer
                                        val wrongSelection = state.feedback == false && selected
                                        val container = when {
                                            correctOption -> SuccessContainer
                                            wrongSelection -> MaterialTheme.colorScheme.errorContainer
                                            selected -> MaterialTheme.colorScheme.secondaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        }
                                        OptionCard(
                                            text = option,
                                            containerColor = container,
                                            enabled = state.feedback == null,
                                            onClick = { viewModel.setInput(option) },
                                        )
                                    }
                                    if (state.feedback == null) {
                                        StitchPrimaryButton(
                                            text = "Check Answer",
                                            onClick = viewModel::submit,
                                            enabled = state.input.isNotBlank() && !state.saving,
                                        )
                                    }
                                }

                                else -> {
                                    PromptCard(exercise.prompt)
                                    if (exercise.type == ExerciseType.LISTENING) {
                                        StitchSecondaryButton(
                                            text = "Play Audio",
                                            onClick = viewModel::playExerciseAudio,
                                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                                        )
                                    }
                                    StitchAnswerField(
                                        value = state.input,
                                        onValueChange = viewModel::setInput,
                                        label = "Your answer",
                                        enabled = state.feedback == null,
                                    )
                                    if (state.feedback == null) {
                                        StitchPrimaryButton(
                                            text = "Check Answer",
                                            onClick = viewModel::submit,
                                            enabled = state.input.isNotBlank() && !state.saving,
                                        )
                                    }
                                }
                            }

                            state.feedback?.let { correct ->
                                if (exercise.type == ExerciseType.SPELLING) {
                                    SpellingFeedback(
                                        exercise = exercise,
                                        attempt = state.input,
                                        correct = correct,
                                        revealed = state.spellingRevealed,
                                        hint = state.hint,
                                        onRetry = viewModel::retry,
                                        onReveal = viewModel::revealSpelling,
                                    )
                                } else {
                                    FeedbackCard(
                                        correct = correct,
                                        answer = exercise.answer,
                                        hint = state.hint,
                                        example = exercise.example,
                                        retryUsed = state.retryUsed,
                                        onRetry = viewModel::retry,
                                    )
                                }
                                if (exercise.type != ExerciseType.SPELLING || state.spellingRevealed) {
                                    StitchPrimaryButton(
                                        text = if (state.index + 1 >= state.total) "Finish" else "Next Question",
                                        onClick = viewModel::next,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptCard(prompt: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(20.dp),
    ) {
        Text(
            prompt,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun OptionCard(
    text: String,
    containerColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StitchAnswerField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean = true,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        minLines = minLines,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primaryContainer,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The prompt for a Spelling exercise. It never shows the word being asked for. */
@Composable
private fun SpellingPrompt(
    exercise: Exercise,
    onPlay: () -> Unit,
) {
    val mode = exercise.spellingMode
    if (mode != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StitchChip(text = mode.label, selected = true, onClick = {}, enabled = false)
            if (exercise.letterHint.isNotBlank()) {
                StitchChip(text = exercise.letterHint, selected = false, onClick = {}, enabled = false)
            }
        }
    }
    PromptCard(exercise.prompt)
    if (exercise.contextLabel.isNotBlank()) {
        Text(
            exercise.contextLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (mode == SpellingMode.LISTEN_WRITE || mode == SpellingMode.WORD_FORM) {
        StitchSecondaryButton(
            text = "Play Audio",
            onClick = onPlay,
            icon = Icons.AutoMirrored.Filled.VolumeUp,
        )
    }
}

/** Answer field for Spelling. Autocorrect is off so a wrong spelling is never silently fixed. */
@Composable
private fun SpellingField(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("Type the word") },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = SplineSansMono),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Feedback for Spelling.
 * - Correct: confirms the spelling.
 * - First miss: marks the wrong letters in the learner's answer and offers a retry.
 *   The correct spelling stays hidden.
 * - After a second miss or "Show answer": shows both spellings side by side.
 */
@Composable
private fun SpellingFeedback(
    exercise: Exercise,
    attempt: String,
    correct: Boolean,
    revealed: Boolean,
    hint: String?,
    onRetry: () -> Unit,
    onReveal: () -> Unit,
) {
    val container = if (correct) SuccessContainer else MaterialTheme.colorScheme.errorContainer
    val accent = if (correct) Success else MaterialTheme.colorScheme.error
    val diff = remember(attempt, exercise.answer) { spellingDiff(attempt, exercise.answer) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = when {
                    correct -> "Spelled correctly"
                    revealed -> "Review this spelling"
                    else -> "Not quite. Check the marked letters."
                },
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )
            if (correct) {
                Text(
                    text = exercise.answer,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = SplineSansMono),
                    color = Success,
                )
            } else {
                Text("You wrote", style = MaterialTheme.typography.labelSmall)
                Text(
                    text = letters(diff.attempt, accent),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = SplineSansMono),
                )
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (revealed) {
                    Text("Correct spelling", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = letters(diff.target, accent),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = SplineSansMono),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StitchChip(text = "Try again", selected = true, onClick = onRetry)
                        StitchChip(text = "Show answer", selected = false, onClick = onReveal)
                    }
                }
            }
            if ((correct || revealed) && exercise.example.isNotBlank()) {
                Text(exercise.example, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Letters that are wrong, extra or missing are bold, underlined and coloured. */
private fun letters(letters: List<Letter>, highlight: Color) = buildAnnotatedString {
    letters.forEach { letter ->
        if (letter.status == LetterStatus.CORRECT) {
            append(letter.char)
        } else {
            withStyle(
                SpanStyle(
                    color = highlight,
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.Underline,
                ),
            ) { append(letter.char) }
        }
    }
}

@Composable
private fun PronunciationCard(
    exercise: Exercise,
    recording: Boolean,
    recordingPath: String?,
    feedback: Boolean?,
    onHearModel: () -> Unit,
    onPlayRecording: () -> Unit,
    onRecord: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionLabel("SPEAK ALOUD")
            Text(
                exercise.word,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
            )
            Text(
                exercise.prompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable(onClick = onHearModel),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(5.dp))
                        Text(
                            "Hear model",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable(enabled = feedback == null, onClick = onRecord),
                    shape = CircleShape,
                    color = if (recording) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(5.dp))
                        Text(
                            if (recording) "Stop" else "Record",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
            if (recordingPath != null) {
                Text(
                    "Play my recording",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                        .clickable(onClick = onPlayRecording)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun FeedbackCard(
    correct: Boolean,
    answer: String,
    hint: String?,
    example: String,
    retryUsed: Boolean,
    onRetry: () -> Unit,
) {
    val container = if (correct) SuccessContainer else MaterialTheme.colorScheme.errorContainer
    val content = if (correct) Success else MaterialTheme.colorScheme.error
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (correct) "Correct" else "Review this",
                style = MaterialTheme.typography.titleMedium,
                color = content,
            )
            if (!correct) {
                Text("Answer: $answer", style = MaterialTheme.typography.bodyMedium)
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (!retryUsed) {
                    StitchChip(
                        text = "Try again",
                        selected = false,
                        onClick = onRetry,
                    )
                }
            }
            if (example.isNotBlank()) {
                Text(example, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ExerciseLoadError(
    message: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Practice unavailable", style = MaterialTheme.typography.headlineSmall)
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            StitchPrimaryButton(text = "Try again", onClick = onRetry)
            StitchSecondaryButton(text = "Done", onClick = onBack)
        }
    }
}

@Composable
private fun FinishSummary(
    state: ExerciseSessionUiState,
    onAgain: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp),
                )
            }
            Text(
                if (state.total == 0) "No words to practise" else "Practice complete",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            if (state.total > 0) {
                Text(
                    "${state.correctCount} of ${state.total} correct",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                val accuracy = state.correctCount * 100 / state.total.coerceAtLeast(1)
                Text(
                    "$accuracy% accuracy in this session",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    "Add words to your library before starting practice.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.total > 0) {
                        StitchPrimaryButton(text = "Practice again", onClick = onAgain)
                    }
                    StitchSecondaryButton(text = "Done", onClick = onBack)
                }
            }
        }
    }
}
