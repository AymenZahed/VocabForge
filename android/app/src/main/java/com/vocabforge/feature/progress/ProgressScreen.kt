package com.vocabforge.feature.progress

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.R
import com.vocabforge.domain.model.DailyActivity
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.SkillStat
import com.vocabforge.domain.model.SkillType
import com.vocabforge.ui.components.EmptyState
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.PageHeader
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.SectionLabel
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.components.WordListRow
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.SectionLabelStyle
import com.vocabforge.ui.theme.Space
import com.vocabforge.ui.theme.Success

@Composable
fun ProgressScreen(
    onWordClick: (Long) -> Unit,
    onHistoryClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProgressViewModel = hiltViewModel(),
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()

    StitchScaffold(modifier = modifier, topPadding = Space.xs, bottomPadding = Space.xxl) {
        PageHeader(
            title = stringResource(R.string.progress_title),
            subtitle = "Honest measures of recognition, recall and production.",
            trailing = {
                StitchIconButton(
                    icon = Icons.Outlined.CalendarMonth,
                    contentDescription = "Review history",
                    onClick = onHistoryClick,
                )
            },
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = Radii.xl,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f),
            ),
        ) {
            Column(
                modifier = Modifier.padding(Space.xl),
                verticalArrangement = Arrangement.spacedBy(Space.lg),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SectionLabel("VOCABULARY SIZE")
                        Text(
                            text = summary.totalWords.toString(),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "words in your library",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${summary.accuracyPercent}%",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "accuracy",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                MiniActivityLine(data = summary.weeklyActivity)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    MetricBlock(
                        icon = Icons.Outlined.LocalFireDepartment,
                        value = "${summary.streakDays}d",
                        label = "streak",
                        modifier = Modifier.weight(1f),
                    )
                    MetricBlock(
                        icon = Icons.AutoMirrored.Outlined.TrendingUp,
                        value = summary.totalReviews.toString(),
                        label = "reviews",
                        modifier = Modifier.weight(1f),
                    )
                    MetricBlock(
                        icon = Icons.Outlined.Schedule,
                        value = summary.dueNow.toString(),
                        label = "due now",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        AnalysisPanel(
            title = "Learning activity",
            subtitle = "Last 7 days",
        ) {
            if (summary.weeklyActivity.all { it.count == 0 }) {
                PanelEmpty("No review activity yet. Your first session will appear here.")
            } else {
                ActivityBarChart(data = summary.weeklyActivity)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            SectionHeader(
                title = "Skill performance",
                subtitle = "Accuracy by the type of retrieval you practised.",
            )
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
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    val visible = summary.skillStats
                    if (visible.isEmpty()) {
                        PanelEmpty("Skill accuracy appears after your first reviews.")
                    } else {
                        visible.forEach { stat ->
                            SkillBar(stat = stat)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            SectionHeader(
                title = "Receptive vs productive",
                subtitle = "Recognition and listening compared with recall and production.",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                val receptive = summary.skillStats.filter {
                    it.skill in setOf(SkillType.RECOGNITION, SkillType.LISTENING)
                }.weightedAccuracy()
                val productive = summary.skillStats.filter {
                    it.skill in setOf(
                        SkillType.RECALL,
                        SkillType.PRODUCTION,
                        SkillType.PRONUNCIATION,
                        SkillType.SPELLING,
                    )
                }.weightedAccuracy()
                ModeMetric(
                    title = "Receptive",
                    value = receptive,
                    caption = "understanding",
                    modifier = Modifier.weight(1f),
                )
                ModeMetric(
                    title = "Productive",
                    value = productive,
                    caption = "recalling",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        AnalysisPanel(
            title = "Memory stages",
            subtitle = "How your saved words are currently distributed.",
        ) {
            val total = summary.stateCounts.values.sum()
            if (total == 0) {
                PanelEmpty("Add words and complete a review to see memory stages.")
            } else {
                StageBar(stateCounts = summary.stateCounts, total = total)
                Spacer(Modifier.height(Space.md))
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    LearningState.entries.forEach { state ->
                        val count = summary.stateCounts[state] ?: 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(stateColor(state), CircleShape),
                            )
                            Spacer(Modifier.width(Space.sm))
                            Text(
                                text = state.displayName(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        AnalysisPanel(
            title = "Due forecast",
            subtitle = "The next seven days of review load.",
        ) {
            if (summary.dueForecast.all { it.count == 0 }) {
                PanelEmpty("Nothing scheduled yet.")
            } else {
                ForecastBars(data = summary.dueForecast.take(7))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            SectionHeader(title = "Needs attention")
            if (summary.difficultWords.isEmpty()) {
                EmptyState("No repeated-lapse words yet. This stays empty until a pattern appears.")
            } else {
                summary.difficultWords.forEachIndexed { index, word ->
                    if (index > 0) Hairline()
                    WordListRow(word = word, onClick = { onWordClick(word.vocabularyId) })
                }
            }
        }

        Text(
            "These metrics measure behaviour in this app, not a clinical assessment of memory. " +
                "Spaced retrieval is well supported, but individual results vary.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs),
        )
    }
}

@Composable
private fun MetricBlock(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp),
        )
        Column {
            Text(value, style = MaterialTheme.typography.titleMedium)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AnalysisPanel(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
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
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            content()
        }
    }
}

@Composable
private fun PanelEmpty(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = Space.sm),
    )
}

@Composable
private fun MiniActivityLine(data: List<DailyActivity>) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp),
    ) {
        if (data.isEmpty()) return@Canvas
        val max = data.maxOf { it.count }.coerceAtLeast(1)
        val step = if (data.size > 1) size.width / (data.size - 1) else size.width
        val points = data.mapIndexed { index, day ->
            Offset(
                x = step * index,
                y = size.height - (day.count.toFloat() / max) * (size.height - 4.dp.toPx()) -
                    2.dp.toPx(),
            )
        }
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
        points.forEach { point ->
            drawCircle(color, radius = 2.5.dp.toPx(), center = point)
        }
    }
}

@Composable
private fun ActivityBarChart(data: List<DailyActivity>) {
    val max = data.maxOf { it.count }.coerceAtLeast(1)
    val barColor = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalAlignment = Alignment.Bottom,
        ) {
            data.forEach { day ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height(
                                (12 + (day.count.toFloat() / max) * 82).dp,
                            )
                            .background(
                                if (day.count == 0) {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                } else {
                                    barColor.copy(alpha = 0.82f)
                                },
                                CircleShape,
                            ),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            data.forEach { day ->
                Text(
                    text = day.label.take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SkillBar(stat: SkillStat) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stat.skill.displayName(),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "${stat.accuracyPercent}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((stat.accuracyPercent / 100f).coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f), CircleShape),
            )
        }
    }
}

@Composable
private fun ModeMetric(
    title: String,
    value: Int?,
    caption: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value?.let { "$it%" } ?: "—",
                style = MaterialTheme.typography.headlineMedium,
                color = if ((value ?: 0) >= 70) Success else MaterialTheme.colorScheme.primary,
            )
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(
                caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StageBar(stateCounts: Map<LearningState, Int>, total: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
    ) {
        LearningState.entries.forEach { state ->
            val count = stateCounts[state] ?: 0
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .weight(count.toFloat())
                        .height(14.dp)
                        .background(stateColor(state)),
                )
            }
        }
    }
}

@Composable
private fun ForecastBars(data: List<DailyActivity>) {
    val max = data.maxOf { it.count }.coerceAtLeast(1)
    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(86.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalAlignment = Alignment.Bottom,
    ) {
        data.forEach { day ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text = day.count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height((10 + (day.count.toFloat() / max) * 46).dp)
                        .background(
                            if (day.count == 0) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                color.copy(alpha = 0.72f)
                            },
                            CircleShape,
                        ),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = day.label.take(2),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun stateColor(state: LearningState): Color = when (state) {
    LearningState.NEW -> MaterialTheme.colorScheme.primary
    LearningState.LEARNING -> MaterialTheme.colorScheme.tertiary
    LearningState.REVIEW -> Success
    LearningState.RELEARNING -> MaterialTheme.colorScheme.error
}

private fun LearningState.displayName(): String = when (this) {
    LearningState.NEW -> "New"
    LearningState.LEARNING -> "Learning"
    LearningState.REVIEW -> "Review"
    LearningState.RELEARNING -> "Relearning"
}

private fun SkillType.displayName(): String = when (this) {
    SkillType.RECOGNITION -> "Recognition"
    SkillType.RECALL -> "Recall"
    SkillType.PRODUCTION -> "Production"
    SkillType.LISTENING -> "Listening"
    SkillType.PRONUNCIATION -> "Pronunciation"
    SkillType.SPELLING -> "Spelling"
}

private fun List<SkillStat>.weightedAccuracy(): Int? {
    val attempts = sumOf { it.attempts }
    if (attempts == 0) return null
    return sumOf { it.correct } * 100 / attempts
}
