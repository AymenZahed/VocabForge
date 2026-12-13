package com.vocabforge.feature.worddetail

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.domain.model.MediaItem
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.MeaningDetails
import com.vocabforge.ui.components.CefrBadge
import com.vocabforge.ui.components.IconBadge
import com.vocabforge.ui.components.MediaImage
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchSecondaryButton
import com.vocabforge.ui.theme.BrandBright
import com.vocabforge.ui.theme.BrandDeep
import com.vocabforge.ui.theme.MonoMedium

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WordDetailViewModel = hiltViewModel(),
) {
    val details by viewModel.details.collectAsStateWithLifecycle()
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val detail = details

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh()
    }

    if (detail == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text("Word not found.")
        }
    } else {
        val wordImage = detail.media.firstOrNull { it.type == MediaType.IMAGE }
        val image = detail.meanings.firstNotNullOfOrNull { it.image } ?: wordImage
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                MediaImage(
                    localPath = image?.localPath.orEmpty(),
                    remoteUrl = image?.remoteUrl.orEmpty(),
                    fallbackText = detail.word,
                    height = 220.dp,
                    shape = RoundedCornerShape(0.dp),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.5f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.2f),
                                ),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StitchIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go back",
                        onClick = onBack,
                        containerColor = Color.Black.copy(alpha = 0.35f),
                        tint = Color.White,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StitchIconButton(
                            icon = Icons.Filled.FavoriteBorder,
                            contentDescription = "Favorite word",
                            onClick = {},
                            containerColor = Color.Black.copy(alpha = 0.35f),
                            tint = Color.White,
                        )
                        StitchIconButton(
                            icon = Icons.Filled.Share,
                            contentDescription = "Share word",
                            onClick = {},
                            containerColor = Color.Black.copy(alpha = 0.35f),
                            tint = Color.White,
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-20).dp),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(detail.word, style = MaterialTheme.typography.displayMedium)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (detail.phonetic.isNotBlank()) {
                                Text(
                                    detail.phonetic,
                                    style = MonoMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.Filled.VolumeUp,
                                contentDescription = "Play audio",
                                tint = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { viewModel.playAudio(MediaType.UK_AUDIO) },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StitchChip(
                                text = "\uD83C\uDDEC\uD83C\uDDE7 UK",
                                selected = false,
                                onClick = { viewModel.playAudio(MediaType.UK_AUDIO) },
                            )
                            StitchChip(
                                text = "\uD83C\uDDFA\uD83C\uDDF8 US",
                                selected = false,
                                onClick = { viewModel.playAudio(MediaType.US_AUDIO) },
                            )
                            StitchChip(
                                text = "Speak",
                                selected = false,
                                onClick = viewModel::speak,
                            )
                        }
                    }

                    if (detail.meanings.isNotEmpty()) {
                        SectionHeader(title = "Meanings")
                        detail.meanings.forEach { meaning ->
                            MeaningBlock(
                                word = detail.word,
                                meaning = meaning,
                                fallbackImage = wordImage,
                            )
                        }
                    }

                    if (detail.media.isNotEmpty()) {
                        TextButton(onClick = viewModel::downloadMedia) {
                            Text("Download media for offline use")
                        }
                    }

                    if (cards.isNotEmpty()) {
                        SectionHeader(title = "Learning cards")
                        StitchCard {
                            Column(Modifier.padding(14.dp)) {
                                cards.forEachIndexed { index, card ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                viewModel.skillLabel(card),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                "${card.schedulerState.state.name.lowercase().replaceFirstChar { it.uppercase() }} · " +
                                                    if (card.schedulerState.intervalDays > 0) {
                                                        "${card.schedulerState.intervalDays} day interval"
                                                    } else {
                                                        "learning"
                                                    },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = card.enabled,
                                            onCheckedChange = { viewModel.setCardEnabled(card, it) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (collections.isNotEmpty()) {
                        SectionHeader(title = "Collections")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            collections.forEach { collection ->
                                StitchChip(
                                    text = if (detail.collections.contains(collection.name)) {
                                        "\u2713 ${collection.name}"
                                    } else {
                                        collection.name
                                    },
                                    selected = detail.collections.contains(collection.name),
                                    onClick = { viewModel.toggleCollection(collection.id) },
                                )
                            }
                        }
                    }

                    message?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        TextButton(onClick = viewModel::clearMessage) { Text("Dismiss") }
                    }

                    StitchPrimaryButton(
                        text = "Edit Word",
                        onClick = { onEdit(viewModel.vocabularyId) },
                    )
                    StitchSecondaryButton(
                        text = "Delete word",
                        onClick = { confirmDelete = true },
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete word?") },
            text = { Text("This removes the word, its examples and learning history from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete { onDeleted() }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun MeaningBlock(
    word: String,
    meaning: MeaningDetails,
    fallbackImage: MediaItem?,
) {
    var expanded by remember(meaning.id) { mutableStateOf(false) }
    val image = meaning.image ?: fallbackImage
    StitchCard(onClick = { expanded = !expanded }) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MediaImage(
                    localPath = image?.localPath.orEmpty(),
                    remoteUrl = image?.remoteUrl.orEmpty(),
                    fallbackText = word,
                    height = 64.dp,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(64.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            word,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (meaning.cefrLevel.isNotBlank()) {
                            CefrBadge(meaning.cefrLevel)
                        }
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Filled.KeyboardArrowUp
                            } else {
                                Icons.Filled.KeyboardArrowDown
                            },
                            contentDescription = if (expanded) {
                                "Collapse meaning"
                            } else {
                                "Expand meaning"
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        meaning.definition,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (expanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (meaning.partOfSpeech.isNotBlank()) {
                        Text(
                            meaning.partOfSpeech,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 12.dp, vertical = 3.dp),
                        )
                    }
                    if (meaning.translation.isNotBlank()) {
                        Text(
                            meaning.translation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    meaning.examples.forEach { example ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(16.dp),
                        ) {
                            Text(
                                "\u201C$example\u201D",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    meaning.synonyms.takeIf { it.isNotEmpty() }?.let {
                        InfoRow("Synonyms", it.joinToString(", "))
                    }
                    meaning.antonyms.takeIf { it.isNotEmpty() }?.let {
                        InfoRow("Antonyms", it.joinToString(", "))
                    }
                    meaning.collocations.takeIf { it.isNotEmpty() }?.let {
                        InfoRow("Collocations", it.joinToString(", "))
                    }
                    meaning.wordForms.takeIf { it.isNotEmpty() }?.let {
                        InfoRow("Word forms", it.joinToString(", "))
                    }
                    if (meaning.notes.isNotBlank()) {
                        InfoRow("Note", meaning.notes)
                    }
                    if (meaning.register.isNotBlank()) {
                        InfoRow("Register", meaning.register)
                    }
                    if (meaning.origin != com.vocabforge.domain.model.ContentOrigin.USER) {
                        Text(
                            "Source: ${meaning.origin.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Text(
                    value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
