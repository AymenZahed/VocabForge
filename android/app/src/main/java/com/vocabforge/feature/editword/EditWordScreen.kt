package com.vocabforge.feature.editword

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.domain.model.ExampleContext
import com.vocabforge.domain.model.NewExampleInput
import com.vocabforge.domain.model.NewMeaningInput
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchScaffold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditWordScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditWordViewModel = hiltViewModel(),
) {
    val details by viewModel.details.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val detail = details
    val meaning = detail?.meanings?.firstOrNull()

    var word by remember(detail) { mutableStateOf(detail?.word.orEmpty()) }
    var phonetic by remember(detail) { mutableStateOf(detail?.phonetic.orEmpty()) }
    var partOfSpeech by remember(detail) { mutableStateOf(meaning?.partOfSpeech.orEmpty()) }
    var definition by remember(detail) { mutableStateOf(meaning?.definition.orEmpty()) }
    var translation by remember(detail) { mutableStateOf(meaning?.translation.orEmpty()) }
    var cefr by remember(detail) { mutableStateOf(meaning?.cefrLevel.orEmpty()) }
    var example by remember(detail) { mutableStateOf(meaning?.examples?.firstOrNull().orEmpty()) }
    var notes by remember(detail) { mutableStateOf(meaning?.notes.orEmpty()) }
    var register by remember(detail) { mutableStateOf(meaning?.register.orEmpty()) }
    var synonyms by remember(detail) { mutableStateOf(meaning?.synonyms?.joinToString(", ").orEmpty()) }
    var antonyms by remember(detail) { mutableStateOf(meaning?.antonyms?.joinToString(", ").orEmpty()) }
    var collocations by remember(detail) { mutableStateOf(meaning?.collocations?.joinToString(", ").orEmpty()) }
    var wordForms by remember(detail) { mutableStateOf(meaning?.wordForms?.joinToString(", ").orEmpty()) }
    var source by remember(detail) { mutableStateOf(meaning?.source.orEmpty()) }
    var sourceUrl by remember(detail) { mutableStateOf(meaning?.sourceUrl.orEmpty()) }
    var context by remember(detail) {
        mutableStateOf(meaning?.exampleDetails?.firstOrNull()?.contextType ?: ExampleContext.GENERAL)
    }

    LaunchedEffect(saved) {
        if (saved) onSaved()
    }

    StitchScaffold(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StitchIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Go back",
                onClick = onBack,
            )
            Text("Edit Word", style = MaterialTheme.typography.headlineSmall)
        }

        if (detail == null || meaning == null) {
            Text("Loading…", style = MaterialTheme.typography.bodyMedium)
            return@StitchScaffold
        }

        StitchCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EditField(word, { word = it }, "Word")
                EditField(phonetic, { phonetic = it }, "Phonetic")
                EditField(partOfSpeech, { partOfSpeech = it }, "Part of speech")
                EditField(definition, { definition = it }, "Definition", minLines = 2)
                EditField(translation, { translation = it }, "Translation")
                EditField(cefr, { cefr = it }, "CEFR level")
                EditField(example, { example = it }, "Example", minLines = 2)
            }
        }

        SectionHeader(title = "Relationships")
        StitchCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EditField(register, { register = it }, "Register")
                EditField(synonyms, { synonyms = it }, "Synonyms (comma separated)")
                EditField(antonyms, { antonyms = it }, "Antonyms (comma separated)")
                EditField(collocations, { collocations = it }, "Collocations (comma separated)")
                EditField(wordForms, { wordForms = it }, "Word forms (comma separated)")
                EditField(source, { source = it }, "Source")
                EditField(sourceUrl, { sourceUrl = it }, "Source URL")
                EditField(notes, { notes = it }, "Notes", minLines = 2)
            }
        }

        SectionHeader(title = "Example context")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ExampleContext.entries.take(5).forEach { option ->
                StitchChip(
                    text = option.name.lowercase().replaceFirstChar { it.uppercase() },
                    selected = context == option,
                    onClick = { context = option },
                )
            }
        }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        StitchPrimaryButton(
            text = "Save Changes",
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
                        examples = listOfNotNull(example.takeIf { it.isNotBlank() }),
                        exampleDetails = listOfNotNull(
                            example.takeIf { it.isNotBlank() }?.let {
                                NewExampleInput(text = it, contextType = context)
                            },
                        ),
                        register = register,
                        synonyms = synonyms.splitList(),
                        antonyms = antonyms.splitList(),
                        collocations = collocations.splitList(),
                        wordForms = wordForms.splitList(),
                        source = source,
                        sourceUrl = sourceUrl,
                        origin = meaning.origin,
                    ),
                )
            },
        )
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
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primaryContainer,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun String.splitList(): List<String> =
    split(',').map { it.trim() }.filter { it.isNotBlank() }.distinct()
