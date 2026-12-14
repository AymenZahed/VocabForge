@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vocabforge.feature.editword

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.domain.model.ExampleContext
import com.vocabforge.domain.model.NewExampleInput
import com.vocabforge.domain.model.NewMeaningInput
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.SectionLabel
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.Space

private data class EditExampleForm(
    val text: String,
    val translation: String = "",
    val context: ExampleContext = ExampleContext.GENERAL,
    val origin: com.vocabforge.domain.model.ContentOrigin = com.vocabforge.domain.model.ContentOrigin.USER,
)

@Composable
fun EditWordScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditWordViewModel = hiltViewModel(),
) {
    val details by viewModel.details.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val notFound by viewModel.notFound.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    val detail = details
    var selectedMeaningId by remember(detail?.vocabularyId) {
        mutableLongStateOf(detail?.meanings?.firstOrNull()?.id ?: 0L)
    }
    val meaning = detail?.meanings?.firstOrNull { it.id == selectedMeaningId }
        ?: detail?.meanings?.firstOrNull()

    var word by remember(detail) { mutableStateOf(detail?.word.orEmpty()) }
    var phonetic by remember(detail) { mutableStateOf(detail?.phonetic.orEmpty()) }
    var partOfSpeech by remember(meaning) { mutableStateOf(meaning?.partOfSpeech.orEmpty()) }
    var definition by remember(meaning) { mutableStateOf(meaning?.definition.orEmpty()) }
    var translation by remember(meaning) { mutableStateOf(meaning?.translation.orEmpty()) }
    var cefr by remember(meaning) { mutableStateOf(meaning?.cefrLevel.orEmpty()) }
    var notes by remember(meaning) { mutableStateOf(meaning?.notes.orEmpty()) }
    var register by remember(meaning) { mutableStateOf(meaning?.register.orEmpty()) }
    var synonyms by remember(meaning) { mutableStateOf(meaning?.synonyms?.joinToString(", ").orEmpty()) }
    var antonyms by remember(meaning) { mutableStateOf(meaning?.antonyms?.joinToString(", ").orEmpty()) }
    var collocations by remember(meaning) { mutableStateOf(meaning?.collocations?.joinToString(", ").orEmpty()) }
    var wordForms by remember(meaning) { mutableStateOf(meaning?.wordForms?.joinToString(", ").orEmpty()) }
    var source by remember(meaning) { mutableStateOf(meaning?.source.orEmpty()) }
    var sourceUrl by remember(meaning) { mutableStateOf(meaning?.sourceUrl.orEmpty()) }
    var examples by remember(meaning) {
        mutableStateOf(
            meaning?.exampleDetails?.map { example ->
                EditExampleForm(
                    text = example.text,
                    translation = example.translation,
                    context = example.contextType,
                    origin = example.origin,
                )
            } ?: meaning?.examples?.map { EditExampleForm(text = it) }.orEmpty(),
        )
    }
    var dirty by remember(detail) { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var pendingMeaningId by remember { mutableStateOf<Long?>(null) }

    fun requestBack() {
        if (dirty && !saving) {
            pendingMeaningId = null
            showDiscard = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = dirty && !saving) {
        pendingMeaningId = null
        showDiscard = true
    }

    LaunchedEffect(saved) {
        if (saved) {
            dirty = false
            onSaved()
        }
    }

    StitchScaffold(modifier = modifier, bottomPadding = Space.xxl) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            StitchIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Go back",
                onClick = ::requestBack,
            )
            Column(Modifier.weight(1f)) {
                Text("Edit entry", style = MaterialTheme.typography.titleLarge)
                SectionLabel("CHANGES ARE SAVED LOCALLY")
            }
        }

        when {
            loading && detail == null -> LoadingState()
            notFound || detail == null || meaning == null -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = Radii.lg,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.padding(Space.xl),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        Text("Word unavailable", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "This entry could not be loaded. It may have been deleted.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = viewModel::load) { Text("Try again") }
                    }
                }
            }

            else -> {
                WordIdentityCard(word = word, phonetic = phonetic)

                if (detail.meanings.size > 1) {
                    SectionHeader(title = "Meaning to edit")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.xs),
                        verticalArrangement = Arrangement.spacedBy(Space.xs),
                    ) {
                        detail.meanings.forEachIndexed { index, item ->
                            StitchChip(
                                text = "Meaning ${index + 1}",
                                selected = item.id == meaning.id,
                                onClick = {
                                    if (dirty) {
                                        pendingMeaningId = item.id
                                        showDiscard = true
                                    } else {
                                        selectedMeaningId = item.id
                                    }
                                },
                            )
                        }
                    }
                }

                SectionHeader(title = "Word")
                FormPanel {
                    EditField(word, { word = it; dirty = true }, "Word")
                    EditField(phonetic, { phonetic = it; dirty = true }, "Phonetic transcription")
                }

                SectionHeader(title = "Meaning")
                FormPanel {
                    EditField(partOfSpeech, { partOfSpeech = it; dirty = true }, "Part of speech")
                    EditField(
                        value = definition,
                        onValueChange = { definition = it; dirty = true },
                        label = "Definition *",
                        minLines = 2,
                    )
                    EditField(translation, { translation = it; dirty = true }, "Translation")
                    EditField(cefr, { cefr = it; dirty = true }, "CEFR level (A1–C2)")
                    EditField(register, { register = it; dirty = true }, "Register")
                }

                SectionHeader(title = "Examples")
                FormPanel {
                    if (examples.isEmpty()) {
                        Text(
                            "No examples yet. Add one to keep this word in context.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Space.lg),
                        )
                    }
                    examples.forEachIndexed { index, example ->
                        ExampleEditor(
                            index = index,
                            example = example,
                            onChange = { updated ->
                                examples = examples.toMutableList().also { it[index] = updated }
                                dirty = true
                            },
                            onRemove = {
                                examples = examples.filterIndexed { i, _ -> i != index }
                                dirty = true
                            },
                        )
                        if (index != examples.lastIndex) Hairline()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                examples = examples + EditExampleForm("")
                                dirty = true
                            }
                            .padding(horizontal = Space.lg, vertical = Space.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            "Add example",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                SectionHeader(title = "Relationships")
                FormPanel {
                    EditField(synonyms, { synonyms = it; dirty = true }, "Synonyms (comma separated)")
                    EditField(antonyms, { antonyms = it; dirty = true }, "Antonyms (comma separated)")
                    EditField(collocations, { collocations = it; dirty = true }, "Collocations (comma separated)")
                    EditField(wordForms, { wordForms = it; dirty = true }, "Word forms (comma separated)")
                }

                SectionHeader(title = "Source and notes")
                FormPanel {
                    EditField(source, { source = it; dirty = true }, "Source name")
                    EditField(sourceUrl, { sourceUrl = it; dirty = true }, "Source URL")
                    EditField(
                        value = notes,
                        onValueChange = { notes = it; dirty = true },
                        label = "Personal notes",
                        minLines = 2,
                    )
                }

                error?.let {
                    Surface(
                        shape = Radii.md,
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(Space.md),
                        )
                    }
                }

                StitchPrimaryButton(
                    text = if (saving) "Saving…" else "Save changes",
                    enabled = !saving,
                    onClick = {
                        viewModel.save(
                            word = word,
                            phonetic = phonetic,
                            difficulty = detail.difficulty,
                            meaningId = meaning.id,
                            meaning = NewMeaningInput(
                                partOfSpeech = partOfSpeech,
                                definition = definition,
                                translation = translation,
                                cefrLevel = cefr,
                                notes = notes,
                                examples = examples.map { it.text.trim() }.filter { it.isNotBlank() },
                                exampleDetails = examples
                                    .filter { it.text.isNotBlank() }
                                    .map { example ->
                                        NewExampleInput(
                                            text = example.text.trim(),
                                            translation = example.translation,
                                            contextType = example.context,
                                            origin = example.origin,
                                        )
                                    },
                                register = register,
                                definitionLanguage = meaning.definitionLanguage,
                                source = source,
                                sourceUrl = sourceUrl,
                                synonyms = synonyms.splitList(),
                                antonyms = antonyms.splitList(),
                                collocations = collocations.splitList(),
                                wordForms = wordForms.splitList(),
                                origin = meaning.origin,
                            ),
                        )
                    },
                )
            }
        }
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = {
                Text(if (pendingMeaningId != null) "Switch meaning?" else "Discard changes?")
            },
            text = {
                Text(
                    if (pendingMeaningId != null) {
                        "Switching meanings will discard your unsaved edits."
                    } else {
                        "Your unsaved edits will be lost."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDiscard = false
                    val target = pendingMeaningId
                    pendingMeaningId = null
                    if (target != null) {
                        selectedMeaningId = target
                        dirty = false
                    } else {
                        onBack()
                    }
                }) {
                    Text(if (pendingMeaningId != null) "Switch" else "Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDiscard = false
                    pendingMeaningId = null
                }) { Text("Keep editing") }
            },
        )
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun WordIdentityCard(word: String, phonetic: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier.padding(Space.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(Radii.md)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    word.take(1).uppercase().ifBlank { "W" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    word.ifBlank { "Untitled word" },
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    phonetic.ifBlank { "No phonetic transcription" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.Outlined.EditNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun FormPanel(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Column(
            modifier = Modifier.padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
            content = content,
        )
    }
}

@Composable
private fun ExampleEditor(
    index: Int,
    example: EditExampleForm,
    onChange: (EditExampleForm) -> Unit,
    onRemove: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (index == 0) 0.dp else Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Example ${index + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            StitchIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = "Remove example",
                onClick = onRemove,
                size = 30.dp,
            )
        }
        EditField(
            value = example.text,
            onValueChange = { onChange(example.copy(text = it)) },
            label = "Sentence",
            minLines = 2,
        )
        EditField(
            value = example.translation,
            onValueChange = { onChange(example.copy(translation = it)) },
            label = "Translation (optional)",
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            ExampleContext.entries.take(5).forEach { context ->
                StitchChip(
                    text = context.label(),
                    selected = example.context == context,
                    onClick = { onChange(example.copy(context = context)) },
                )
            }
        }
    }
}

@Composable
private fun EditField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        minLines = minLines,
        shape = Radii.md,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun String.splitList(): List<String> =
    split(',').map { it.trim() }.filter { it.isNotBlank() }.distinct()

private fun ExampleContext.label(): String = when (this) {
    ExampleContext.GENERAL -> "General"
    ExampleContext.DEFINITION -> "Definition"
    ExampleContext.COLLOCATION -> "Collocation"
    ExampleContext.IDIOM -> "Idiom"
    ExampleContext.ACADEMIC -> "Academic"
    ExampleContext.NEWS -> "News"
    ExampleContext.SPOKEN -> "Spoken"
    ExampleContext.LITERATURE -> "Literature"
    ExampleContext.OTHER -> "Other"
}
