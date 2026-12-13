package com.vocabforge.feature.progress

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.SkillStat
import com.vocabforge.domain.model.SkillType
import com.vocabforge.ui.components.EmptyState
import com.vocabforge.ui.components.IconBadge
import com.vocabforge.ui.components.PageHeader
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.components.WordCard
import com.vocabforge.ui.theme.Success
import com.vocabforge.ui.theme.SuccessContainer
import com.vocabforge.ui.theme.Warning
import com.vocabforge.ui.theme.WarningContainer

@Composable
fun ProgressScreen(
    onWordClick: (Long) -> Unit,
    onHistoryClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProgressViewModel = hiltViewModel(),
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()

    StitchScaffold(modifier = modifier) {
        PageHeader(
            title = stringResource(R.string.progress_title),
            trailing = {
                StitchIconButton(
                    icon = Icons.Filled.CalendarToday,
                    contentDescription = "Review history",
                    onClick = onHistoryClick,
                )
            },
        )

        SegmentedTabs()

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard(
                icon = Icons.Filled.EmojiEvents,
                value = summary.totalWords.toString(),
                label = "Total Words",
                container = WarningContainer,
                tint = Warning,
                modifier = Modifier.weight(1f),
            )
            SummaryCard(
                icon = Icons.Filled.Verified,
                value = "${summary.accuracyPercent}%",
                label = "Accuracy",
                container = SuccessContainer,
                tint = Success,
                modifier = Modifier.weight(1f),
            )
        }

        ActivityChartCard(
            title = "Learning Activity",
            data = summary.weeklyActivity.map { it.label to it.count },
        )

        SectionHeader(title = "Skills")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkillRing(
                label = "Recognition",
                percent = skillPercent(summary.skillStats, SkillType.RECOGNITION),
                modifier = Modifier.weight(1f),
            )
            SkillRing(
                label = "Recall",
                percent = skillPercent(summary.skillStats, SkillType.RECALL),
                modifier = Modifier.weight(1f),
            )
            SkillRing(
                label = "Listening",
                percent = skillPercent(summary.skillStats, SkillType.LISTENING),
                modifier = Modifier.weight(1f),
            )
            SkillRing(
                label = "Speaking",
                percent = skillPercent(summary.skillStats, SkillType.PRONUNCIATION),
                modifier = Modifier.weight(1f),
            )
        }

        SectionHeader(title = "Receptive vs productive")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val receptive = summary.skillStats.filter {
                it.skill in setOf(SkillType.RECOGNITION, SkillType.LISTENING)
            }.weightedAccuracy()
            val productive = summary.skillStats.filter {
                it.skill in setOf(SkillType.RECALL, SkillType.PRODUCTION, SkillType.PRONUNCIATION)
            }.weightedAccuracy()
            SummaryCard(
                icon = Icons.Filled.Verified,
                value = receptive?.let { "$it%" } ?: "—",
                label = "Receptive",
                container = MaterialTheme.colorScheme.secondaryContainer,
                tint = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.weight(1f),
            )
            SummaryCard(
                icon = Icons.Filled.EmojiEvents,
                value = productive?.let { "$it%" } ?: "—",
                label = "Productive",
                container = MaterialTheme.colorScheme.secondaryContainer,
                tint = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.weight(1f),
            )
        }

        StitchCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Memory stages", style = MaterialTheme.typography.titleMedium)
                val total = summary.stateCounts.values.sum().coerceAtLeast(1)
                LearningState.entries.forEach { state ->
                    val count = summary.stateCounts[state] ?: 0
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                state.name.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(count.toString(), style = MaterialTheme.typography.labelSmall)
                        }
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
                                    .fillMaxWidth(count.toFloat() / total)
                                    .height(8.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            )
                        }
                    }
                }
            }
        }

        ActivityChartCard(
            title = "Due forecast",
            data = summary.dueForecast.map { it.label to it.count },
        )

        SectionHeader(title = "Needs attention")
        if (summary.difficultWords.isEmpty()) {
            EmptyState("No repeated-lapse words yet.")
        } else {
            summary.difficultWords.forEach { word ->
                WordCard(word = word, onClick = { onWordClick(word.vocabularyId) })
            }
        }

        StitchCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(
                "These metrics measure behaviour in this app, not a clinical or scientific assessment of memory. " +
                    "Spaced retrieval is well supported, but individual results vary.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
            )
        }
    }
}

@Composable
private fun SegmentedTabs() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("7D", "30D", "90D").forEach { label ->
            val selected = label == "30D"
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        CircleShape,
                    )
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    container: Color,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    StitchCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconBadge(
                icon = icon,
                containerColor = container,
                tint = tint,
                size = 40.dp,
                shape = RoundedCornerShape(20.dp),
            )
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActivityChartCard(title: String, data: List<Pair<String, Int>>) {
    StitchCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (data.isEmpty()) {
                Text(
                    "No review activity yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val trimmed = if (data.size > 7) data.takeLast(7) else data
                val max = trimmed.maxOf { it.second }.coerceAtLeast(1)
                val lineColor = MaterialTheme.colorScheme.primaryContainer
                val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                ) {
                    val top = 8.dp.toPx()
                    val bottom = size.height - 8.dp.toPx()
                    val left = 4.dp.toPx()
                    val right = size.width - 4.dp.toPx()
                    val height = bottom - top
                    repeat(3) { index ->
                        val y = top + height * index / 2f
                        drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 1f)
                    }
                    val step = if (trimmed.size > 1) (right - left) / (trimmed.size - 1) else 0f
                    val points = trimmed.mapIndexed { index, (_, count) ->
                        Offset(
                            x = left + step * index,
                            y = bottom - (count.toFloat() / max) * height,
                        )
                    }
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(path, lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    points.forEach { point ->
                        drawCircle(lineColor, radius = 3.dp.toPx(), center = point)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    trimmed.forEach { (label, _) ->
                        Text(
                            text = label.take(3),
                            style = MaterialTheme.typography.labelSmall,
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
private fun SkillRing(label: String, percent: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(56.dp)) {
                val stroke = 5.dp.toPx()
                val radius = (size.minDimension - stroke) / 2
                drawCircle(
                    color = Color(0xFFE5E0EC),
                    radius = radius,
                    style = Stroke(width = stroke),
                )
                drawArc(
                    color = Color(0xFF4A34B5),
                    startAngle = -90f,
                    sweepAngle = 360f * (percent / 100f).coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Text("$percent%", style = MaterialTheme.typography.labelSmall)
        }
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun skillPercent(stats: List<SkillStat>, skill: SkillType): Int =
    stats.firstOrNull { it.skill == skill }?.accuracyPercent ?: 0

private fun List<SkillStat>.weightedAccuracy(): Int? {
    val attempts = sumOf { it.attempts }
    if (attempts == 0) return null
    return sumOf { it.correct } * 100 / attempts
}
