package com.vocabforge.feature.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.R
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.feature.exercise.ExerciseSessionViewModel
import com.vocabforge.ui.components.GradientCard
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.PageHeader
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.SectionLabelStyle
import com.vocabforge.ui.theme.Space

private data class PracticeMode(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
)

private data class PracticeGroup(
    val title: String,
    val subtitle: String,
    val modes: List<PracticeMode>,
)

private val groups = listOf(
    PracticeGroup(
        title = "Recall",
        subtitle = "Strengthen the link between form and meaning.",
        modes = listOf(
            PracticeMode(
                ExerciseType.MULTIPLE_CHOICE.name,
                "Multiple choice",
                "Pick the right meaning from close options.",
                Icons.Outlined.CheckCircle,
            ),
            PracticeMode(
                ExerciseType.FILL_BLANK.name,
                "Fill in the blank",
                "Retrieve the word inside a natural sentence.",
                Icons.Outlined.Keyboard,
            ),
            PracticeMode(
                ExerciseType.WORD_MATCHING.name,
                "Word matching",
                "Connect several words to their definitions.",
                Icons.Outlined.Extension,
            ),
        ),
    ),
    PracticeGroup(
        title = "Sound and production",
        subtitle = "Train listening, pronunciation and natural phrasing.",
        modes = listOf(
            PracticeMode(
                ExerciseType.LISTENING.name,
                "Listening",
                "Recognise the word from its pronunciation.",
                Icons.Outlined.Headphones,
            ),
            PracticeMode(
                ExerciseType.PRONUNCIATION.name,
                "Pronunciation",
                "Record, compare and self-assess your speech.",
                Icons.Outlined.Mic,
            ),
            PracticeMode(
                ExerciseType.COLLOCATION.name,
                "Collocations",
                "Learn the words that naturally travel together.",
                Icons.Outlined.Link,
            ),
        ),
    ),
    PracticeGroup(
        title = "Deep practice",
        subtitle = "Use vocabulary in context and build fluency.",
        modes = listOf(
            PracticeMode(
                ExerciseType.SENTENCE_CONSTRUCTION.name,
                "Sentence construction",
                "Write a complete sentence with the target word.",
                Icons.Outlined.Edit,
            ),
            PracticeMode(
                ExerciseType.CONTEXTUAL.name,
                "Context",
                "Infer the missing word from an example sentence.",
                Icons.Outlined.Description,
            ),
        ),
    ),
    PracticeGroup(
        title = "Spelling",
        subtitle = "Write the word yourself. No answer is shown first.",
        modes = listOf(
            PracticeMode(
                ExerciseType.SPELLING.name,
                "Spelling",
                "Listen, read a meaning or a sentence, then type the word.",
                Icons.Outlined.Spellcheck,
            ),
        ),
    ),
)

/** What each exercise trains, shown under its description. */
private fun trains(id: String): String = when (id) {
    ExerciseType.MULTIPLE_CHOICE.name -> "Trains recognition"
    ExerciseType.FILL_BLANK.name -> "Trains recall"
    ExerciseType.WORD_MATCHING.name -> "Trains recognition"
    ExerciseType.LISTENING.name -> "Trains listening"
    ExerciseType.PRONUNCIATION.name -> "Trains pronunciation"
    ExerciseType.COLLOCATION.name -> "Trains natural word combinations"
    ExerciseType.SENTENCE_CONSTRUCTION.name -> "Trains writing sentences"
    ExerciseType.CONTEXTUAL.name -> "Trains meaning in context"
    ExerciseType.SPELLING.name -> "Trains the written form"
    else -> ""
}

@Composable
fun PracticeScreen(
    onStartMode: (String) -> Unit,
    onStartReview: () -> Unit,
    modifier: Modifier = Modifier,
    onStats: () -> Unit,
    viewModel: PracticeViewModel = hiltViewModel(),
) {
    val due by viewModel.dueSummary.collectAsStateWithLifecycle()
    val wordCount by viewModel.wordCount.collectAsStateWithLifecycle()

    StitchScaffold(modifier = modifier, topPadding = Space.xs, bottomPadding = Space.xxl) {
        PageHeader(
            title = stringResource(R.string.practice_title),
            subtitle = when (val count = wordCount) {
                null -> "Choose a way to retrieve what you are learning."
                0 -> "Add words to your library to unlock practice."
                1 -> "1 word ready to practise."
                else -> "$count words ready to practise."
            },
            trailing = {
                StitchIconButton(
                    icon = Icons.Outlined.BarChart,
                    contentDescription = "Practice stats",
                    onClick = onStats,
                )
            },
        )

        GradientCard(onClick = onStartReview) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.lg),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(Radii.md)
                        .background(Color.White.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Replay,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "SPACED REVIEW",
                        style = SectionLabelStyle,
                        color = Color.White.copy(alpha = 0.62f),
                    )
                    Text(
                        text = "Review due words",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                    Text(
                        text = when {
                            due.due == 1 -> "1 word is due now."
                            due.due > 1 -> "${due.due} words are due now."
                            else -> "Nothing is due right now."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onStartMode(ExerciseSessionViewModel.MODE_ADAPTIVE) },
            shape = Radii.lg,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(Space.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Adaptive session", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "A balanced mix chosen from your current learning state.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        groups.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                SectionHeader(title = group.title, subtitle = group.subtitle)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = Radii.lg,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                    ),
                ) {
                    Column {
                        group.modes.forEachIndexed { index, mode ->
                            if (index > 0) {
                                Hairline(Modifier.padding(horizontal = Space.lg))
                            }
                            PracticeModeRow(
                                mode = mode,
                                onClick = { onStartMode(mode.id) },
                            )
                        }
                    }
                }
            }
        }

        Text(
            "Sessions use your saved words and review history. Nothing is invented here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs),
        )
    }
}

@Composable
private fun PracticeModeRow(
    mode: PracticeMode,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(Radii.sm)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = mode.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = mode.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = mode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = trains(mode.id),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(14.dp),
        )
    }
}
