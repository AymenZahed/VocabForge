package com.vocabforge.feature.history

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.data.local.relation.ReviewHistoryRow
import com.vocabforge.ui.components.EmptyState
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.SectionLabel
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.Space
import com.vocabforge.ui.theme.Success
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ReviewHistoryScreen(
    onBack: () -> Unit,
    onWordClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewHistoryViewModel = hiltViewModel(),
) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    val filter = Filter.entries[filterIndex]
    val loadedRows = rows
    val filtered = loadedRows?.filter {
        when (filter) {
            Filter.ALL -> true
            Filter.CORRECT -> it.wasCorrect
            Filter.MISSED -> !it.wasCorrect
        }
    }.orEmpty()
    val zone = ZoneId.systemDefault()
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    StitchScaffold(modifier = modifier, topPadding = Space.md, bottomPadding = Space.xxl) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            StitchIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Go back",
                onClick = onBack,
            )
            Column(Modifier.weight(1f)) {
                Text("Review history", style = MaterialTheme.typography.titleLarge)
                SectionLabel("EVERY SESSION, IN ORDER")
            }
        }

        when {
            loadedRows == null -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            loadedRows.isEmpty() -> EmptyState(
                "No reviews yet. Complete a review or practice session to build your history.",
            )

            else -> {
                HistorySummary(rows = loadedRows)

                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Filter.entries.forEachIndexed { index, option ->
                        StitchChip(
                            text = option.label,
                            selected = filterIndex == index,
                            onClick = { filterIndex = index },
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyState(
                        when (filter) {
                            Filter.CORRECT -> "No correct reviews match this filter yet."
                            Filter.MISSED -> "No missed reviews — a good sign."
                            Filter.ALL -> "No reviews yet."
                        },
                    )
                } else {
                    val grouped = filtered.groupBy {
                        Instant.ofEpochMilli(it.reviewedAt).atZone(zone).toLocalDate()
                    }
                    grouped.forEach { (date, dayRows) ->
                        SectionHeader(
                            title = dateLabel(date),
                            subtitle = "${dayRows.size} ${if (dayRows.size == 1) "review" else "reviews"}",
                        )
                        HistoryDayPanel(
                            rows = dayRows,
                            timeFormatter = timeFormatter,
                            zone = zone,
                            onWordClick = onWordClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySummary(rows: List<ReviewHistoryRow>) {
    val correct = rows.count { it.wasCorrect }
    val accuracy = if (rows.isEmpty()) 0 else (correct * 100 / rows.size)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier.padding(vertical = Space.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SummaryValue(
                value = rows.size.toString(),
                label = "Reviews",
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            )
            SummaryValue(
                value = "$accuracy%",
                label = "Accuracy",
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            )
            SummaryValue(
                value = rows.count { !it.wasCorrect }.toString(),
                label = "Missed",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryValue(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistoryDayPanel(
    rows: List<ReviewHistoryRow>,
    timeFormatter: DateTimeFormatter,
    zone: ZoneId,
    onWordClick: (Long) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Column {
            rows.forEachIndexed { index, row ->
                HistoryRow(
                    row = row,
                    time = Instant.ofEpochMilli(row.reviewedAt).atZone(zone).format(timeFormatter),
                    onClick = { onWordClick(row.vocabularyId) },
                )
                if (index != rows.lastIndex) Hairline()
            }
        }
    }
}

@Composable
private fun HistoryRow(
    row: ReviewHistoryRow,
    time: String,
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
            Text(
                row.word.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                row.word,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                Icon(
                    if (row.wasCorrect) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel,
                    contentDescription = null,
                    tint = if (row.wasCorrect) Success else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    exerciseLabel(row),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                time,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                formatDuration(row.responseTimeMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
        Spacer(Modifier.width(2.dp))
        Icon(
            Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(11.dp),
        )
    }
}

private enum class Filter(val label: String) {
    ALL("All"),
    CORRECT("Correct"),
    MISSED("Missed"),
}

private fun dateLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }
}

private fun exerciseLabel(row: ReviewHistoryRow): String {
    val type = row.exerciseType.name.lowercase().replace('_', ' ')
    val outcome = if (row.wasCorrect) "correct" else "missed"
    return "$outcome · $type"
}

private fun formatDuration(milliseconds: Long): String {
    if (milliseconds <= 0) return "—"
    val seconds = milliseconds / 1000.0
    return if (seconds < 60) {
        String.format(Locale.getDefault(), "%.1fs", seconds)
    } else {
        "${seconds.toInt() / 60}m ${seconds.toInt() % 60}s"
    }
}
