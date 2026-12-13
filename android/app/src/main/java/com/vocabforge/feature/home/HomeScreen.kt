package com.vocabforge.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.R
import com.vocabforge.domain.model.WordSummary
import com.vocabforge.ui.components.EmptyState
import com.vocabforge.ui.components.GradientCard
import com.vocabforge.ui.components.IconBadge
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.components.StitchSecondaryButton
import com.vocabforge.ui.components.StatTile
import com.vocabforge.ui.components.WordCard
import com.vocabforge.ui.theme.BrandBright
import com.vocabforge.ui.theme.BrandDeep
import com.vocabforge.ui.theme.Easy
import com.vocabforge.ui.theme.EasyContainer
import com.vocabforge.ui.theme.LightInversePrimary
import com.vocabforge.ui.theme.LightPrimaryContainer
import com.vocabforge.ui.theme.Success
import com.vocabforge.ui.theme.SuccessContainer
import com.vocabforge.ui.theme.Warning
import com.vocabforge.ui.theme.WarningContainer

@Composable
fun HomeScreen(
    onStartReview: () -> Unit,
    onAddWord: () -> Unit,
    onWordClick: (Long) -> Unit,
    onSeeAllWords: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val due by viewModel.dueSummary.collectAsStateWithLifecycle()
    val recent by viewModel.recentWords.collectAsStateWithLifecycle()
    val difficult by viewModel.difficultWords.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val goal = settings.dailyGoal.coerceAtLeast(1)
    val progress = (due.reviewedToday.toFloat() / goal.toFloat()).coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxWidth()) {
        HomeHeader()
        StitchScaffold(topPadding = 0.dp) {
            GradientCard(onClick = onStartReview) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Today's Review",
                            style = MaterialTheme.typography.labelLarge,
                            color = LightInversePrimary,
                        )
                        Text(
                            text = "${due.due} cards",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                        )
                    }
                    ProgressRing(
                        progress = progress,
                        label = "${(progress * 100).toInt()}%",
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    icon = Icons.Filled.MenuBook,
                    label = stringResource(R.string.home_new_words),
                    value = due.newCount.toString(),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    tint = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    icon = Icons.Filled.CheckCircle,
                    label = stringResource(R.string.home_completed),
                    value = due.reviewedToday.toString(),
                    containerColor = SuccessContainer,
                    tint = Success,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    icon = Icons.Filled.LocalFireDepartment,
                    label = "Due Now",
                    value = due.due.toString(),
                    containerColor = WarningContainer,
                    tint = Warning,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    icon = Icons.Filled.TrackChanges,
                    label = stringResource(R.string.home_daily_goal),
                    value = "${due.reviewedToday} / $goal",
                    containerColor = EasyContainer,
                    tint = Easy,
                    modifier = Modifier.weight(1f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StitchPrimaryButton(
                    text = stringResource(R.string.home_start_learning),
                    onClick = onStartReview,
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                )
                StitchSecondaryButton(
                    text = "Add New Word",
                    onClick = onAddWord,
                    icon = Icons.Filled.Add,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = stringResource(R.string.home_recent_words),
                    actionText = "See all",
                    onAction = onSeeAllWords,
                )
                if (recent.isEmpty()) {
                    EmptyState("No words yet. Add your first word to begin.")
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(4) { index ->
                            val word = recent.getOrNull(index)
                            if (word != null) {
                                RecentTile(
                                    word = word,
                                    onClick = { onWordClick(word.vocabularyId) },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (difficult.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = stringResource(R.string.home_difficult_words))
                    difficult.take(3).forEach { word ->
                        WordCard(word = word, onClick = { onWordClick(word.vocabularyId) })
                    }
                }
            }

            DailyGoalNote(
                reviewed = due.reviewedToday,
                goal = goal,
                progress = progress,
            )
        }
    }
}

@Composable
private fun HomeHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        MaterialTheme.colorScheme.surface,
                    ),
                ),
            )
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp, bottom = 24.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StitchIconButton(Icons.Filled.Menu, "Open menu", onClick = {})
                StitchIconButton(Icons.Filled.Notifications, "Notifications", onClick = {})
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Hello, Learner \uD83D\uDC4B",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Keep going! You're making great progress.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RecentTile(
    word: WordSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(BrandDeep, BrandBright)))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = word.word.take(1).uppercase(),
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
            )
        }
        Text(
            text = word.word,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProgressRing(progress: Float, label: String) {
    Box(
        modifier = Modifier.size(64.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(64.dp)) {
            val stroke = 6.dp.toPx()
            val radius = (size.minDimension - stroke) / 2
            drawCircle(
                color = Color.White.copy(alpha = 0.2f),
                radius = radius,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
            )
            drawArc(
                color = Color.White,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = stroke,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                ),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
        )
    }
}

@Composable
private fun DailyGoalNote(reviewed: Int, goal: Int, progress: Float) {
    StitchCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(
                icon = Icons.Filled.TrackChanges,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                tint = MaterialTheme.colorScheme.primaryContainer,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (progress >= 1f) "Daily goal reached" else "Daily goal",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = if (progress >= 1f) {
                        "Extra reviews still strengthen retention."
                    } else {
                        "${(goal - reviewed).coerceAtLeast(0)} reviews to reach today's goal."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
