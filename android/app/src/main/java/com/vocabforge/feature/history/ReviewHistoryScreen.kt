package com.vocabforge.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.ui.components.EmptyState
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.theme.BrandBright
import com.vocabforge.ui.theme.BrandDeep
import com.vocabforge.ui.theme.LightError
import com.vocabforge.ui.theme.Success
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ReviewHistoryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewHistoryViewModel = hiltViewModel(),
) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(Filter.ALL) }
    val formatter = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())
    val filtered = rows.filter {
        when (filter) {
            Filter.ALL -> true
            Filter.CORRECT -> it.wasCorrect
            Filter.MISSED -> !it.wasCorrect
        }
    }

    StitchScaffold(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StitchIconButton(
                icon = Icons.Filled.History,
                contentDescription = "Go back",
                onClick = onBack,
            )
            Text("Review History", style = MaterialTheme.typography.headlineMedium)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Filter.entries.forEach { option ->
                Box(Modifier.weight(1f)) {
                    StitchChip(
                        text = option.label,
                        selected = filter == option,
                        onClick = { filter = option },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyState("No reviews yet.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filtered.forEach { row ->
                    HistoryRow(
                        word = row.word,
                        correct = row.wasCorrect,
                        time = Instant.ofEpochMilli(row.reviewedAt)
                            .atZone(ZoneId.systemDefault())
                            .format(formatter),
                        detail = "${row.cardType.name.lowercase().replaceFirstChar { it.uppercase() }} · " +
                            row.exerciseType.name.lowercase().replace('_', ' '),
                    )
                }
            }
        }
    }
}

private enum class Filter(val label: String) {
    ALL("All"),
    CORRECT("Correct"),
    MISSED("Missed"),
}

@Composable
private fun HistoryRow(word: String, correct: Boolean, time: String, detail: String) {
    StitchCard {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(BrandDeep, BrandBright))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    word.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(word, style = MaterialTheme.typography.titleMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        if (correct) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                        contentDescription = null,
                        tint = if (correct) Success else LightError,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        if (correct) "Correct" else "Missed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (correct) Success else LightError,
                    )
                    Text(
                        detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                time,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
