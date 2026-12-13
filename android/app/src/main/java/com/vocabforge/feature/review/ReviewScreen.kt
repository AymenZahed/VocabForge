package com.vocabforge.feature.review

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.PracticeCard
import com.vocabforge.domain.model.Rating
import com.vocabforge.ui.components.MediaImage
import com.vocabforge.ui.components.StitchCard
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
        state.loading -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator() }

        state.finished -> ReviewFinished(
            state = state,
            onAgain = viewModel::load,
            onClose = onClose,
            modifier = modifier,
        )

        else -> {
            val card = state.current
            if (card == null) {
                ReviewFinished(state, viewModel::load, onClose, modifier)
            } else {
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .padding(top = 16.dp, bottom = 24.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StitchIconButton(
                            icon = Icons.Filled.Close,
                            contentDescription = "Close review",
                            onClick = onClose,
                        )
                        Text(
                            "${state.index + 1} / ${state.total}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            "Review",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    CircleShape,
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                CircleShape,
                            ),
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
                    Spacer(Modifier.height(16.dp))
                    Flashcard(
                        card = card,
                        revealed = state.revealed,
                        onReveal = viewModel::reveal,
                        onSpeak = viewModel::speak,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.error != null) {
                        Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(12.dp))
                    if (state.revealed) {
                        RatingRow(onRate = viewModel::rate)
                    } else {
                        StitchPrimaryButton(
                            text = "Show Answer",
                            onClick = viewModel::reveal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Flashcard(
    card: PracticeCard,
    revealed: Boolean,
    onReveal: () -> Unit,
    onSpeak: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val example = card.examples.firstOrNull()
    val cloze = example?.let { blankOut(it, card.word) }
    val image = card.media.firstOrNull {
        it.type == MediaType.IMAGE && it.meaningId == card.meaningId
    } ?: card.media.firstOrNull { it.type == MediaType.IMAGE }
    val accentType = MediaType.UK_AUDIO
    StitchCard(modifier = modifier, onClick = if (!revealed) onReveal else null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScrollSafe(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when {
                        card.cardType == CardType.LISTENING && !revealed -> {
                            Text(
                                "Listen and recall the word.",
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                            )
                            StitchSecondaryButton(
                                text = "Play Audio",
                                onClick = onSpeak,
                            )
                        }

                        card.cardType == CardType.PRODUCTION && !revealed -> {
                            if (card.partOfSpeech.isNotBlank()) {
                                PosChip(card.partOfSpeech)
                            }
                            Text(
                                card.definition,
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                            )
                            if (card.translation.isNotBlank()) {
                                Text(
                                    card.translation,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            Text(
                                "Which word matches this meaning?",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        card.cardType == CardType.CLOZE && !revealed -> {
                            Text(
                                cloze ?: card.definition,
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                "Which word completes the sentence?",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        card.cardType == CardType.CONTEXT && !revealed -> {
                            Text(
                                example ?: card.definition,
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                            )
                        }

                        else -> {
                            if (image != null) {
                                MediaImage(
                                    localPath = image.localPath,
                                    remoteUrl = image.remoteUrl,
                                    fallbackText = card.word,
                                    height = 176.dp,
                                )
                            }
                            Text(
                                card.word,
                                style = MaterialTheme.typography.displayMedium,
                                textAlign = TextAlign.Center,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (card.phonetic.isNotBlank()) {
                                    Text(
                                        card.phonetic,
                                        style = MonoMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    Icons.Filled.VolumeUp,
                                    contentDescription = "Play pronunciation",
                                    tint = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable(onClick = onSpeak),
                                )
                            }
                            if (card.partOfSpeech.isNotBlank()) {
                                PosChip(card.partOfSpeech)
                            }
                            Text(
                                card.definition,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    if (revealed) {
                        if (card.cardType != CardType.RECOGNITION && card.cardType != CardType.LISTENING) {
                            Text(
                                card.word,
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center,
                            )
                            if (card.phonetic.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        card.phonetic,
                                        style = MonoMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Icon(
                                        Icons.Filled.VolumeUp,
                                        contentDescription = "Play pronunciation",
                                        tint = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clickable(onClick = onSpeak),
                                    )
                                }
                            }
                            if (card.partOfSpeech.isNotBlank()) {
                                PosChip(card.partOfSpeech)
                            }
                            Text(
                                card.definition,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (card.translation.isNotBlank()) {
                            Text(
                                card.translation,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                            )
                        }
                        example?.let {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerLow,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .padding(16.dp),
                            ) {
                                Text(
                                    "\u201C$it\u201D",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (card.synonyms.isNotEmpty()) {
                            Text(
                                "Synonyms: ${card.synonyms.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (card.collocations.isNotEmpty()) {
                            Text(
                                "Collocations: ${card.collocations.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else if (card.cardType == CardType.RECOGNITION) {
                        Text(
                            "Try to recall the meaning, then tap to reveal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
            .padding(horizontal = 12.dp, vertical = 3.dp),
    )
}

private fun Modifier.verticalScrollSafe(): Modifier = this

@Composable
private fun RatingRow(onRate: (Rating) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RatingButton("Again", Icons.Filled.Replay, LightErrorContainer, LightOnErrorContainer, MaterialTheme.colorScheme.error, Modifier.weight(1f)) {
            onRate(Rating.AGAIN)
        }
        RatingButton("Hard", Icons.Filled.Equalizer, WarningContainer, OnWarningContainer, Warning, Modifier.weight(1f)) {
            onRate(Rating.HARD)
        }
        RatingButton("Good", Icons.Filled.Check, SuccessContainer, OnSuccessContainer, Success, Modifier.weight(1f)) {
            onRate(Rating.GOOD)
        }
        RatingButton("Easy", Icons.Filled.Star, EasyContainer, OnEasyContainer, Easy, Modifier.weight(1f)) {
            onRate(Rating.EASY)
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
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .background(containerColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(iconColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = textColor)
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
                    if (state.completed == 0) "No cards due" else "Session Complete",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    if (state.completed == 0) {
                        "Add words or come back when reviews are due."
                    } else {
                        "You reviewed ${state.completed} card${if (state.completed == 1) "" else "s"}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (state.completed > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CountPill("Again", state.again)
                        CountPill("Hard", state.hard)
                        CountPill("Good", state.good)
                        CountPill("Easy", state.easy)
                    }
                }
                Spacer(Modifier.height(4.dp))
                StitchPrimaryButton(text = "Review Again", onClick = onAgain)
                StitchSecondaryButton(text = "Done", onClick = onClose)
            }
        }
    }
}

@Composable
private fun CountPill(label: String, count: Int) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(count.toString(), style = MaterialTheme.typography.titleMedium)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun blankOut(example: String, word: String): String {
    val regex = Regex("\\b${Regex.escape(word)}\\w*", RegexOption.IGNORE_CASE)
    return example.replace(regex, "____")
}
