@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vocabforge.feature.worddetail

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.domain.model.ContentOrigin
import com.vocabforge.domain.model.MediaItem
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.MeaningDetails
import com.vocabforge.domain.model.WordDetails
import com.vocabforge.ui.components.CefrBadge
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.MediaImage
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.SectionLabel
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.components.StitchSecondaryButton
import com.vocabforge.ui.theme.MonoMedium
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.Space

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val downloading by viewModel.downloading.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh()
    }

    when {
        loading && details == null -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator() }

        details == null -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Text(
                    error ?: "Word not found.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StitchSecondaryButton(
                    text = "Try again",
                    onClick = viewModel::refresh,
                    modifier = Modifier.width(180.dp),
                )
            }
        }

        details != null -> {
            val detail = details!!
            val wordImage = detail.media.firstOrNull { it.type == MediaType.IMAGE }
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
                        Text("Word entry", style = MaterialTheme.typography.titleLarge)
                        SectionLabel("VOCABULARY DETAIL")
                    }
                    StitchIconButton(
                        icon = Icons.Outlined.Share,
                        contentDescription = "Share word",
                        onClick = { shareWord(context, detail) },
                    )
                }

                WordHero(
                    detail = detail,
                    image = wordImage,
                    onPlayUk = { viewModel.playAudio(MediaType.UK_AUDIO) },
                    onPlayUs = { viewModel.playAudio(MediaType.US_AUDIO) },
                    onSpeak = viewModel::speak,
                )

                if (detail.meanings.isNotEmpty()) {
                    SectionHeader(
                        title = "Meanings",
                        subtitle = if (detail.meanings.size == 1) {
                            "One saved definition"
                        } else {
                            "${detail.meanings.size} saved definitions"
                        },
                    )
                    detail.meanings.forEachIndexed { index, meaning ->
                        MeaningBlock(
                            index = index,
                            meaning = meaning,
                            fallbackImage = wordImage,
                        )
                    }
                }

                if (detail.media.isNotEmpty()) {
                    MediaDownloadRow(
                        downloading = downloading,
                        mediaCount = detail.media.size,
                        onClick = viewModel::downloadMedia,
                    )
                }

                if (cards.isNotEmpty()) {
                    SectionHeader(title = "Learning cards")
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
                            cards.forEachIndexed { index, card ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Space.lg, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Space.md),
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
                                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                                        ),
                                    )
                                }
                                if (index != cards.lastIndex) Hairline()
                            }
                        }
                    }
                }

                if (collections.isNotEmpty()) {
                    SectionHeader(title = "Collections")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.xs),
                        verticalArrangement = Arrangement.spacedBy(Space.xs),
                    ) {
                        collections.forEach { collection ->
                            val selected = detail.collections.contains(collection.name)
                            StitchChip(
                                text = collection.name,
                                selected = selected,
                                onClick = { viewModel.toggleCollection(collection.id) },
                            )
                        }
                    }
                }

                message?.let {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = Radii.lg,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(Space.lg),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = viewModel::clearMessage) { Text("Dismiss") }
                        }
                    }
                }

                Spacer(Modifier.height(Space.xs))
                StitchPrimaryButton(
                    text = "Edit word",
                    onClick = { onEdit(viewModel.vocabularyId) },
                    icon = Icons.Outlined.Edit,
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(Radii.md)
                        .clickable { confirmDelete = true },
                    shape = Radii.md,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.2f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 15.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(Space.sm))
                        Text(
                            "Delete word",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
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
private fun WordHero(
    detail: WordDetails,
    image: MediaItem?,
    onPlayUk: () -> Unit,
    onPlayUs: () -> Unit,
    onSpeak: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Radii.xl,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Column {
            if (image != null) {
                MediaImage(
                    localPath = image.localPath,
                    remoteUrl = image.remoteUrl,
                    fallbackText = detail.word,
                    height = 164.dp,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        detail.word.take(1).uppercase(),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f),
                    )
                    SectionLabel("WORD ENTRY")
                }
            }
            Column(
                modifier = Modifier.padding(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            detail.word,
                            style = MaterialTheme.typography.headlineLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            Text(
                                detail.phonetic.ifBlank { "No phonetic transcription" },
                                style = MonoMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable(onClick = onPlayUk),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = "Play pronunciation",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                    detail.meanings.firstOrNull()?.cefrLevel
                        ?.takeIf { it.isNotBlank() }
                        ?.let { CefrBadge(it) }
                }
                Hairline()
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    AudioChip("UK", onClick = onPlayUk)
                    AudioChip("US", onClick = onPlayUs)
                    AudioChip("Speak", onClick = onSpeak)
                }
            }
        }
    }
}

@Composable
private fun AudioChip(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun MediaDownloadRow(
    downloading: Boolean,
    mediaCount: Int,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(Radii.lg)
            .clickable(enabled = !downloading, onClick = onClick),
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier.padding(Space.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            if (downloading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (downloading) "Downloading media…" else "Keep media offline",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "$mediaCount audio or image file${if (mediaCount == 1) "" else "s"} available",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MeaningBlock(
    index: Int,
    meaning: MeaningDetails,
    fallbackImage: MediaItem?,
) {
    var expanded by remember(meaning.id) { mutableStateOf(index == 0) }
    val image = meaning.image ?: fallbackImage
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(Radii.lg)
            .clickable { expanded = !expanded },
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Column(
            modifier = Modifier.padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Text(
                    (index + 1).toString().padStart(2, '0'),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 3.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.xs),
                    ) {
                        if (meaning.partOfSpeech.isNotBlank()) {
                            Text(
                                meaning.partOfSpeech,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        meaning.cefrLevel.takeIf { it.isNotBlank() }?.let { CefrBadge(it) }
                        Spacer(Modifier.weight(1f))
                        Icon(
                            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = if (expanded) "Collapse meaning" else "Expand meaning",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        meaning.definition,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = if (expanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (meaning.translation.isNotBlank()) {
                        Text(
                            meaning.translation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    if (image != null) {
                        MediaImage(
                            localPath = image.localPath,
                            remoteUrl = image.remoteUrl,
                            fallbackText = meaning.definition,
                            height = 150.dp,
                        )
                    }
                    meaning.exampleDetails.forEach { example ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = Radii.md,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ) {
                            Column(
                                modifier = Modifier.padding(Space.md),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    "\u201C${example.text}\u201D",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (example.translation.isNotBlank()) {
                                    Text(
                                        example.translation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    )
                                }
                            }
                        }
                    }
                    if (meaning.exampleDetails.isEmpty()) {
                        meaning.examples.forEach { example ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = Radii.md,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            ) {
                                Text(
                                    "\u201C$example\u201D",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(Space.md),
                                )
                            }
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
                    if (meaning.notes.isNotBlank()) InfoRow("Note", meaning.notes)
                    if (meaning.register.isNotBlank()) InfoRow("Register", meaning.register)
                    if (meaning.definitionLanguage.isNotBlank() && meaning.definitionLanguage != "en") {
                        InfoRow("Definition language", meaning.definitionLanguage.uppercase())
                    }
                    if (meaning.source.isNotBlank()) {
                        InfoRow(
                            "Source",
                            listOf(meaning.source, meaning.sourceUrl).filter { it.isNotBlank() }.joinToString(" · "),
                        )
                    }
                    if (meaning.origin != ContentOrigin.USER) {
                        Text(
                            "Imported from ${meaning.origin.name.lowercase()}",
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
        shape = Radii.sm,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Space.md, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(104.dp),
            )
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun shareWord(context: android.content.Context, detail: WordDetails) {
    val body = buildString {
        appendLine(detail.word)
        if (detail.phonetic.isNotBlank()) appendLine(detail.phonetic)
        detail.meanings.take(3).forEachIndexed { index, meaning ->
            appendLine()
            appendLine("${index + 1}. ${meaning.definition}")
            meaning.examples.firstOrNull()?.let { appendLine("\u201C$it\u201D") }
        }
        appendLine()
        append("Shared from VocabForge")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, detail.word)
        putExtra(Intent.EXTRA_TEXT, body.trim())
    }
    context.startActivity(Intent.createChooser(intent, "Share word"))
}
