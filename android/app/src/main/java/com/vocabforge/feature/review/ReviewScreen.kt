package com.vocabforge.feature.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.domain.exercise.LetterStatus
import com.vocabforge.domain.exercise.spellingDiff
import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.PracticeCard
import com.vocabforge.domain.model.Rating
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.LoadingState
import com.vocabforge.ui.components.MediaImage
import com.vocabforge.ui.components.SectionLabel
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchSecondaryButton
import com.vocabforge.ui.theme.Easy
import com.vocabforge.ui.theme.EasyContainer
import com.vocabforge.ui.theme.LightErrorContainer
import com.vocabforge.ui.theme.LightOnErrorContainer
import com.vocabforge.ui.theme.MonoMedium
import com.vocabforge.ui.theme.OnEasyContainer
import com.vocabforge.ui.theme.OnSuccessContainer
import com.vocabforge.ui.theme.OnWarningContainer
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.Space
import com.vocabforge.ui.theme.Success
import com.vocabforge.ui.theme.SuccessContainer
import com.vocabforge.ui.theme.Warning
import com.vocabforge.ui.theme.WarningContainer

@Composable
fun ReviewScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    when {
        state.loading -> LoadingState(modifier = modifier, message = "Loading your review…")

        state.finished -> ReviewFinished(
            state = state,
            onAgain = viewModel::load,
            onClose = onClose,
            modifier = modifier,
        )

        state.current == null -> ReviewError(
            message = state.error ?: "No review card is available.",
            onRetry = viewModel::load,
            onClose = onClose,
            modifier = modifier,
        )

        else -> ReviewSession(
            state = state,
            onClose = onClose,
            onReveal = viewModel::reveal,
            onSpeak = viewModel::speak,
            onRate = viewModel::rate,
            modifier = modifier,
        )
    }
}

@Composable
private fun ReviewSession(
    state: ReviewUiState,
    onClose: () -> Unit,
    onReveal: () -> Unit,
    onSpeak: () -> Unit,
    onRate: (Rating) -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = state.current ?: return
    var typed by rememberSaveable(state.index) { mutableStateOf("") }

    LaunchedEffect(state.index, state.revealed) {
        if (state.revealed || card.cardType == CardType.LISTENING) onSpeak()
    }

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
            )
            .padding(horizontal = Space.screen)
            .padding(top = Space.md, bottom = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            StitchIconButton(
                icon = Icons.Filled.Close,
                contentDescription = "Close review",
                onClick = onClose,
            )
            Column(Modifier.weight(1f)) {
                Text("Review", style = MaterialTheme.typography.titleLarge)
                SectionLabel("SPACED REPETITION")
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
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

        ProgressBar(
            progress = (state.index + 1f) / state.total.coerceAtLeast(1),
        )

        Flashcard(
            card = card,
            revealed = state.revealed,
            typed = typed,
            onTypedChange = { typed = it },
            onReveal = onReveal,
            onSpeak = onSpeak,
            modifier = Modifier.weight(1f),
        )

        if (state.error != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = Radii.md,
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(
                    state.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(Space.md),
                )
            }
        }

        if (state.revealed) {
            RatingRow(
                enabled = !state.saving,
                saving = state.saving,
                onRate = onRate,
            )
        } else {
            StitchPrimaryButton(
                text = "Show answer",
                onClick = onReveal,
            )
        }
    }
}

@Composable
private fun ProgressBar(progress: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(5.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
        )
    }
}

@Composable
private fun Flashcard(
    card: PracticeCard,
    revealed: Boolean,
    typed: String,
    onTypedChange: (String) -> Unit,
    onReveal: () -> Unit,
    onSpeak: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val example = card.examples.firstOrNull()
    val maskedExample = example?.let { blankOut(it, card.word) }
    val maskedDefinition = maskWord(card.definition, card.word)
    val diff = if (revealed && typed.isNotBlank()) spellingDiff(typed, card.word) else null
    val image = card.media.firstOrNull {
        it.type == MediaType.IMAGE && it.meaningId == card.meaningId
    } ?: card.media.firstOrNull { it.type == MediaType.IMAGE }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = Radii.xl,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel(card.cardType.label().uppercase())
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(onClick = onSpeak),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = "Play pronunciation",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (!revealed) {
                if (image != null) {
                    MediaImage(
                        localPath = image.localPath,
                        remoteUrl = image.remoteUrl,
                        fallbackText = "image",
                        height = 160.dp,
                    )
                }
                if (card.partOfSpeech.isNotBlank()) PosChip(card.partOfSpeech)
                if (card.cardType == CardType.LISTENING) {
                    CardPrompt(
                        label = "LISTEN",
                        text = "What word do you hear?",
                        supporting = "Play the audio, then spell the word.",
                    )
                    StitchSecondaryButton(
                        text = "Play audio",
                        onClick = onSpeak,
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    )
                }
                if (maskedDefinition.isNotBlank()) {
                    Text(
                        maskedDefinition,
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (card.translation.isNotBlank()) {
                    Text(
                        card.translation,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (maskedExample != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = Radii.md,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            "\u201C$maskedExample\u201D",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(Space.md),
                        )
                    }
                }
                SupportingText(supportingPrompt(card.cardType))
                OutlinedTextField(
                    value = typed,
                    onValueChange = onTypedChange,
                    label = { Text("Your answer") },
                    placeholder = { Text("Type the word") },
                    singleLine = true,
                    shape = Radii.md,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onReveal() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                if (image != null) {
                    MediaImage(
                        localPath = image.localPath,
                        remoteUrl = image.remoteUrl,
                        fallbackText = "image",
                        height = 150.dp,
                    )
                }
                AnswerWord(card.word, diff)
                if (card.phonetic.isNotBlank()) {
                    Text(
                        card.phonetic,
                        style = MonoMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (card.partOfSpeech.isNotBlank()) PosChip(card.partOfSpeech)
                diff?.let {
                    SupportingText(it.hint(card.word.length))
                }

                Hairline()
                Text(
                    card.definition,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (card.translation.isNotBlank()) {
                    Text(
                        card.translation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                example?.let {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = Radii.md,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            "\u201C$it\u201D",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(Space.md),
                        )
                    }
                }
                if (card.synonyms.isNotEmpty()) {
                    InfoLine("Synonyms", card.synonyms.joinToString(", "))
                }
                if (card.collocations.isNotEmpty()) {
                    InfoLine("Collocations", card.collocations.joinToString(", "))
                }
            }
        }
    }
}

@Composable
private fun AnswerWord(word: String, diff: com.vocabforge.domain.exercise.SpellingDiff?) {
    if (diff == null) {
        Text(
            word,
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    val correctColor = MaterialTheme.colorScheme.onSurface
    val wrongColor = MaterialTheme.colorScheme.error
    val annotated = buildAnnotatedString {
        diff.target.forEach { letter ->
            val color = if (letter.status == LetterStatus.CORRECT) correctColor else wrongColor
            withStyle(SpanStyle(color = color)) { append(letter.char) }
        }
    }
    Text(
        annotated,
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun supportingPrompt(type: CardType): String = when (type) {
    CardType.LISTENING -> "Type the word you hear, then reveal."
    CardType.PRODUCTION -> "Recall and type the word for this meaning."
    CardType.CLOZE -> "Type the word that completes the sentence."
    CardType.CONTEXT -> "Infer and type the missing word."
    CardType.RECOGNITION -> "Recall and type the word, then reveal."
}

@Composable
private fun CardPrompt(label: String, text: String, supporting: String) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        SectionLabel(label)
        Text(
            text,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        SupportingText(supporting)
    }
}

@Composable
private fun SupportingText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Text(
        text = "$label · $value",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PosChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
private fun RatingRow(
    enabled: Boolean,
    saving: Boolean,
    onRate: (Rating) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        if (saving) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(Space.xs))
                Text(
                    "Saving review…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            RatingButton(
                label = "Again",
                icon = Icons.Outlined.Replay,
                containerColor = LightErrorContainer,
                textColor = LightOnErrorContainer,
                iconColor = MaterialTheme.colorScheme.error,
                enabled = enabled,
                onClick = { onRate(Rating.AGAIN) },
                modifier = Modifier.weight(1f),
            )
            RatingButton(
                label = "Hard",
                icon = Icons.Outlined.Equalizer,
                containerColor = WarningContainer,
                textColor = OnWarningContainer,
                iconColor = Warning,
                enabled = enabled,
                onClick = { onRate(Rating.HARD) },
                modifier = Modifier.weight(1f),
            )
            RatingButton(
                label = "Good",
                icon = Icons.Outlined.Check,
                containerColor = SuccessContainer,
                textColor = OnSuccessContainer,
                iconColor = Success,
                enabled = enabled,
                onClick = { onRate(Rating.GOOD) },
                modifier = Modifier.weight(1f),
            )
            RatingButton(
                label = "Easy",
                icon = Icons.Outlined.Star,
                containerColor = EasyContainer,
                textColor = OnEasyContainer,
                iconColor = Easy,
                enabled = enabled,
                onClick = { onRate(Rating.EASY) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RatingButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    textColor: Color,
    iconColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(Radii.md)
            .background(containerColor.copy(alpha = if (enabled) 1f else 0.55f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(18.dp),
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun ReviewFinished(
    state: ReviewUiState,
    onAgain: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            )
            .padding(Space.xl),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp),
                )
            }
            Text(
                if (state.completed == 0) "Nothing due right now" else "Review complete",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                if (state.completed == 0) {
                    "Add words or come back when your next cards are due."
                } else {
                    "You reviewed ${state.completed} card${if (state.completed == 1) "" else "s"} and updated their schedules."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (state.completed > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    CountPill("Again", state.again, Modifier.weight(1f))
                    CountPill("Hard", state.hard, Modifier.weight(1f))
                    CountPill("Good", state.good, Modifier.weight(1f))
                    CountPill("Easy", state.easy, Modifier.weight(1f))
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = Radii.lg,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(Space.lg),
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    StitchPrimaryButton(
                        text = if (state.completed == 0) "Check again" else "Review again",
                        onClick = onAgain,
                    )
                    StitchSecondaryButton(text = "Done", onClick = onClose)
                }
            }
        }
    }
}

@Composable
private fun CountPill(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = Radii.md,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(count.toString(), style = MaterialTheme.typography.titleMedium)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ReviewError(
    message: String,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(Space.xl),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Text("Review unavailable", style = MaterialTheme.typography.headlineSmall)
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            StitchPrimaryButton(text = "Try again", onClick = onRetry)
            StitchSecondaryButton(text = "Close", onClick = onClose)
        }
    }
}

private fun CardType.label(): String = when (this) {
    CardType.RECOGNITION -> "Recall"
    CardType.PRODUCTION -> "Produce"
    CardType.CLOZE -> "Cloze"
    CardType.LISTENING -> "Listening"
    CardType.CONTEXT -> "Context"
}

private fun blankOut(example: String, word: String): String = maskWord(example, word)

private fun maskWord(text: String, word: String): String {
    if (word.isBlank()) return text
    val regex = Regex("\\b${Regex.escape(word)}\\w*", RegexOption.IGNORE_CASE)
    return text.replace(regex, "____")
}
