package com.vocabforge.feature.practice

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vocabforge.R
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.feature.exercise.ExerciseSessionViewModel
import com.vocabforge.ui.components.PageHeader
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.theme.BrandDeep
import com.vocabforge.ui.theme.LightInversePrimary
import com.vocabforge.ui.theme.LightPrimaryContainer

private data class PracticeMode(
    val id: String,
    val title: String,
    val icon: ImageVector,
)

private val modes = listOf(
    PracticeMode(ExerciseSessionViewModel.MODE_ADAPTIVE, "Adaptive Practice", Icons.Filled.AutoAwesome),
    PracticeMode(ExerciseType.MULTIPLE_CHOICE.name, "Multiple Choice", Icons.Filled.CheckCircle),
    PracticeMode(ExerciseType.FILL_BLANK.name, "Fill in the Blank", Icons.Filled.Keyboard),
    PracticeMode(ExerciseType.LISTENING.name, "Listening", Icons.Filled.Headphones),
    PracticeMode(ExerciseType.WORD_MATCHING.name, "Word Matching", Icons.Filled.Extension),
    PracticeMode(ExerciseType.SENTENCE_CONSTRUCTION.name, "Sentence Construction", Icons.Filled.Edit),
    PracticeMode(ExerciseType.PRONUNCIATION.name, "Pronunciation", Icons.Filled.Mic),
    PracticeMode(ExerciseType.COLLOCATION.name, "Collocations", Icons.Filled.Link),
    PracticeMode(ExerciseType.CONTEXTUAL.name, "Context Exercises", Icons.Filled.Description),
)

@Composable
fun PracticeScreen(
    onStartMode: (String) -> Unit,
    onStartReview: () -> Unit,
    modifier: Modifier = Modifier,
    onStats: () -> Unit = {},
) {
    StitchScaffold(modifier = modifier) {
        PageHeader(
            title = stringResource(R.string.practice_title),
            trailing = {
                StitchIconButton(
                    icon = Icons.Filled.BarChart,
                    contentDescription = "Practice stats",
                    onClick = onStats,
                )
            },
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(BrandDeep, LightPrimaryContainer)))
                .clickable(onClick = onStartReview)
                .padding(24.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.Style,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Start Flashcard Review",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                        )
                        Text(
                            text = "Review your due cards",
                            style = MaterialTheme.typography.bodySmall,
                            color = LightInversePrimary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        SectionHeader(title = "Practice Modes")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            modes.chunked(3).forEach { rowModes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowModes.forEach { mode ->
                        PracticeModeTile(
                            mode = mode,
                            onClick = { onStartMode(mode.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - rowModes.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeModeTile(
    mode: PracticeMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StitchCard(
        modifier = modifier.height(112.dp),
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    mode.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = mode.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}
