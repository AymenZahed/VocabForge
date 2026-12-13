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
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.domain.exercise.Exercise
import com.vocabforge.domain.model.ExerciseType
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
    ) { granted -> if (granted) viewModel.startRecording() }

    when {
        state.loading -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator() }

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
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            StitchIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Go back",
                                onClick = onBack,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            )
                            Text(
                                "${state.index + 1} / ${state.total}",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                "Quiz",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(
                                        (state.index.toFloat() / state.total.coerceAtLeast(1))
                                            .coerceIn(0f, 1f),
                                    )
                                    .height(8.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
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
                            Text(
                                state.modeLabel,
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )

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
                                        StitchPrimaryButton(
                                            text = "I Said It Clearly",
                                            onClick = { viewModel.selfAssess(true) },
                                        )
                                        StitchSecondaryButton(
                                            text = "Not Yet",
                                            onClick = { viewModel.selfAssess(false) },
                                        )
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
                                            enabled = state.input.isNotBlank(),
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
                                            enabled = state.matchedPairs.size == exercise.pairs.size,
                                        )
                                    }
                                }

                                exercise.options.isNotEmpty() -> {
                                    PromptCard(exercise.prompt)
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
                                            enabled = state.input.isNotBlank(),
                                        )
                                    }
                                }

                                else -> {
                                    PromptCard(exercise.prompt)
                                    if (exercise.type == ExerciseType.LISTENING) {
                                        StitchSecondaryButton(
                                            text = "Play Audio",
                                            onClick = viewModel::playExerciseAudio,
                                            icon = Icons.Filled.VolumeUp,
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
                                            enabled = state.input.isNotBlank(),
                                        )
                                    }
                                }
                            }

                            state.feedback?.let { correct ->
                                FeedbackCard(
                                    correct = correct,
                                    answer = exercise.answer,
                                    hint = state.hint,
                                    example = exercise.example,
                                    retryUsed = state.retryUsed,
                                    onRetry = viewModel::retry,
                                )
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(BrandDeep, BrandBright)))
            .padding(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                exercise.word,
                style = MaterialTheme.typography.displayMedium,
                color = Color.White,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Hear Model",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable(onClick = onHearModel)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onRecord)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        if (recording) "Stop" else "Record",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (recordingPath != null) {
                Text(
                    "Play My Recording",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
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
        StitchCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (state.total == 0) "No words to practise" else "Practice Complete",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                if (state.total > 0) {
                    Text(
                        "${state.correctCount} / ${state.total} correct",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    )
                } else {
                    Text("Add words to your library first.")
                }
                Spacer(Modifier.height(8.dp))
                if (state.total > 0) {
                    StitchPrimaryButton(text = "Practice Again", onClick = onAgain)
                }
                StitchSecondaryButton(text = "Done", onClick = onBack)
            }
        }
    }
}
