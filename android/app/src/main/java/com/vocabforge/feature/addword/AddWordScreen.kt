@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vocabforge.feature.addword

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.data.local.relation.CollectionRow
import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.ContentOrigin
import com.vocabforge.domain.model.DictionarySource
import com.vocabforge.domain.model.ExampleContext
import com.vocabforge.domain.model.NewExampleInput
import com.vocabforge.domain.model.NewMeaningInput
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.NewMediaInput
import com.vocabforge.domain.model.NewWordInput
import com.vocabforge.data.remote.AiField
import com.vocabforge.data.remote.AiFillFieldInput
import com.vocabforge.data.remote.ImageCandidate
import com.vocabforge.data.remote.aiFieldKey
import com.vocabforge.ui.components.CefrBadge
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.ModernTextField
import com.vocabforge.ui.components.MediaImage
import com.vocabforge.ui.components.PageHeader
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.SectionLabel
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.components.StitchSecondaryButton
import com.vocabforge.ui.theme.BrandBright
import com.vocabforge.ui.theme.BrandDeep
import com.vocabforge.ui.theme.MonoMedium
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.Space
import java.util.Locale

private data class MeaningForm(
    val partOfSpeech: String = "",
    val definition: String = "",
    val translation: String = "",
    val cefrLevel: String = "",
    val notes: String = "",
    val example: String = "",
    val exampleOrigin: ContentOrigin = ContentOrigin.USER,
    val extraExamples: List<NewExampleInput> = emptyList(),
    val exampleContext: ExampleContext = ExampleContext.GENERAL,
    val register: String = "",
    val definitionLanguage: String = "en",
    val synonyms: String = "",
    val antonyms: String = "",
    val collocations: String = "",
    val wordForms: String = "",
    val source: String = "",
    val sourceUrl: String = "",
    val origin: ContentOrigin = ContentOrigin.USER,
    val image: NewMediaInput? = null,
)

@Composable
fun AddWordScreen(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddWordViewModel = hiltViewModel(),
) {
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val lookingUp by viewModel.lookingUp.collectAsStateWithLifecycle()
    val imageSearch by viewModel.imageSearch.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val aiFieldLoading by viewModel.aiFieldLoading.collectAsStateWithLifecycle()
    val aiFillAllLoading by viewModel.aiFillAllLoading.collectAsStateWithLifecycle()
    val defaultDictionarySource by viewModel.defaultDictionarySource.collectAsStateWithLifecycle()
    val aiFieldsEnabled = aiFieldLoading == null && !aiFillAllLoading

    var selectedDictionarySource by remember { mutableStateOf<DictionarySource?>(null) }
    val dictionarySource = selectedDictionarySource ?: defaultDictionarySource
    var word by remember { mutableStateOf("") }
    var phonetic by remember { mutableStateOf("") }
    var meanings by remember { mutableStateOf(listOf(MeaningForm())) }
    var selectedCollection by remember { mutableStateOf<Long?>(null) }
    var validation by remember { mutableStateOf<String?>(null) }
    var lookupWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
    var media by remember { mutableStateOf<List<NewMediaInput>>(emptyList()) }
    var selectedCardTypes by remember {
        mutableStateOf(setOf(CardType.RECOGNITION, CardType.PRODUCTION))
    }
    var lookupWord by remember { mutableStateOf("") }
    var expandedMeanings by remember { mutableStateOf(setOf<Int>()) }
    var importTargetIndex by remember { mutableStateOf<Int?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val target = importTargetIndex
        importTargetIndex = null
        if (uri != null && target != null) {
            viewModel.importImage(target, uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.saved.collect { onSaved(it) }
    }

    LaunchedEffect(Unit) {
        viewModel.aiFieldSuggestion.collect { suggestion ->
            if (suggestion.field == AiField.PHONETIC) {
                phonetic = suggestion.value
            } else if (suggestion.meaningIndex in meanings.indices) {
                val current = meanings[suggestion.meaningIndex]
                meanings = meanings.replaceAt(
                    suggestion.meaningIndex,
                    current.withAiField(suggestion.field, suggestion.value),
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.aiFillAllResult.collect { suggestions ->
            suggestions.forEach { suggestion ->
                if (suggestion.field == AiField.PHONETIC) {
                    phonetic = suggestion.value
                } else if (suggestion.meaningIndex in meanings.indices) {
                    val current = meanings[suggestion.meaningIndex]
                    meanings = meanings.replaceAt(
                        suggestion.meaningIndex,
                        current.withAiField(suggestion.field, suggestion.value),
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.importedImage.collect { imported ->
            if (imported.meaningIndex in meanings.indices) {
                val current = meanings[imported.meaningIndex]
                meanings = meanings.replaceAt(
                    imported.meaningIndex,
                    current.copy(
                        image = NewMediaInput(
                            type = MediaType.IMAGE,
                            remoteUrl = imported.remoteUrl,
                            localPath = imported.localPath,
                            attribution = imported.attribution,
                            license = imported.license,
                            altText = current.definition,
                            origin = imported.origin,
                        ),
                    ),
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.lookup.collect { result ->
            if (word.isNotBlank() && !word.trim().equals(result.input.word.trim(), ignoreCase = true)) {
                return@collect
            }
            word = result.input.word
            lookupWord = result.input.word
            phonetic = result.input.phonetic
            meanings = result.input.meanings.map { meaning ->
                val exampleDetails = meaning.exampleDetails
                val firstExample = exampleDetails.firstOrNull()
                MeaningForm(
                    partOfSpeech = meaning.partOfSpeech,
                    definition = meaning.definition,
                    translation = meaning.translation,
                    cefrLevel = meaning.cefrLevel,
                    notes = meaning.notes,
                    example = firstExample?.text ?: meaning.examples.firstOrNull().orEmpty(),
                    exampleOrigin = firstExample?.origin ?: meaning.origin,
                    extraExamples = exampleDetails.drop(1).ifEmpty {
                        meaning.examples.drop(1).map { text ->
                            NewExampleInput(text = text, origin = meaning.origin)
                        }
                    },
                    exampleContext = firstExample?.contextType ?: ExampleContext.GENERAL,
                    register = meaning.register,
                    definitionLanguage = meaning.definitionLanguage,
                    synonyms = meaning.synonyms.joinToString(", "),
                    antonyms = meaning.antonyms.joinToString(", "),
                    collocations = meaning.collocations.joinToString(", "),
                    wordForms = meaning.wordForms.joinToString(", "),
                    source = meaning.source,
                    sourceUrl = meaning.sourceUrl,
                    origin = meaning.origin,
                )
            }.ifEmpty { listOf(MeaningForm()) }
            expandedMeanings = emptySet()
            media = result.input.media
            lookupWarnings = result.warnings
        }
    }

    fun requestAiField(index: Int, field: AiField, currentValue: String) {
        val context = meanings.getOrNull(index) ?: meanings.firstOrNull() ?: MeaningForm()
        viewModel.requestAiField(
            meaningIndex = index,
            field = field,
            word = word,
            partOfSpeech = context.partOfSpeech,
            definition = context.definition,
            currentValue = currentValue,
            otherDefinitions = meanings
                .filterIndexed { i, _ -> i != index }
                .map { it.definition }
                .filter { it.isNotBlank() },
            targetLanguage = if (field == AiField.TRANSLATION) {
                Locale.getDefault().displayLanguage
            } else {
                ""
            },
        )
    }

    fun requestAiFillAll() {
        if (word.isBlank()) {
            validation = "Enter a word before using AI."
            return
        }
        validation = null
        viewModel.requestAiFillAll(
            word = word,
            phonetic = phonetic,
            meanings = meanings.map { form ->
                AiFillFieldInput(
                    partOfSpeech = form.partOfSpeech,
                    definition = form.definition,
                    translation = form.translation,
                    cefrLevel = form.cefrLevel,
                    example = form.example,
                    register = form.register,
                    synonyms = form.synonyms,
                    antonyms = form.antonyms,
                    collocations = form.collocations,
                    wordForms = form.wordForms,
                    notes = form.notes,
                )
            },
            targetLanguage = Locale.getDefault().displayLanguage,
        )
    }

    fun performLookup(generateAi: Boolean) {
        if (word.isBlank() || lookingUp) return
        lookupWarnings = emptyList()
        viewModel.lookup(word, generateAi, dictionarySource)
    }

    fun updateWord(value: String) {
        word = value
        if (lookupWord.isNotBlank() && !value.trim().equals(lookupWord.trim(), ignoreCase = true)) {
            lookupWord = ""
            media = emptyList()
            lookupWarnings = emptyList()
        }
    }

    StitchScaffold(modifier = modifier) {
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
                Text("Add word", style = MaterialTheme.typography.titleLarge)
                SectionLabel("BUILD A VOCABULARY ENTRY")
            }
        }

        OutlinedTextField(
            value = word,
            onValueChange = ::updateWord,
            placeholder = { Text("Lookup a word…") },
            singleLine = true,
            shape = Radii.md,
            leadingIcon = {
                IconButton(
                    onClick = { performLookup(generateAi = false) },
                    enabled = word.isNotBlank() && !lookingUp,
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "Search dictionary")
                }
            },
            trailingIcon = {
                if (lookingUp) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { performLookup(generateAi = false) }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Text(
                "Source",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DictionarySource.entries.forEach { source ->
                StitchChip(
                    text = source.displayName,
                    selected = dictionarySource == source,
                    onClick = { selectedDictionarySource = source },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            StitchSecondaryButton(
                text = "Dictionary",
                onClick = { performLookup(generateAi = false) },
                enabled = word.isNotBlank() && !lookingUp,
                modifier = Modifier.weight(1f),
            )
            StitchSecondaryButton(
                text = "Lookup + AI",
                onClick = { performLookup(generateAi = true) },
                enabled = word.isNotBlank() && !lookingUp,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            "${dictionarySource.displayName} dictionary selected" +
                (if (selectedDictionarySource == null) " (Profile default)" else "") +
                ". Dictionary and Lookup + AI both use it; change the default in Profile → Dictionary. " +
                "Lookup + AI also uses the AI endpoint in Profile.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (suggestions.isNotEmpty()) {
            Text(
                "Did you mean…",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowChips {
                suggestions.forEach { suggestion ->
                    StitchChip(
                        text = suggestion,
                        selected = false,
                        onClick = {
                            word = suggestion
                            viewModel.lookup(suggestion, generateAi = false, source = dictionarySource)
                        },
                    )
                }
            }
        }

        if (word.isNotBlank() || meanings.first().definition.isNotBlank()) {
            WordPreviewCard(
                word = word,
                phonetic = phonetic,
                partOfSpeech = meanings.first().partOfSpeech,
                definition = meanings.first().definition,
                cefr = meanings.first().cefrLevel,
                mediaCount = media.size,
                onPlay = { viewModel.previewAudio(word, media) },
            )
        }

        if (media.isNotEmpty()) {
            Text(
                "Found ${media.size} media item${if (media.size == 1) "" else "s"} (audio/image).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        lookupWarnings.forEach { warning ->
            Text(
                warning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionHeader(title = "Details")
        StitchCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StitchSecondaryButton(
                    text = if (aiFillAllLoading) {
                        "Filling empty fields…"
                    } else {
                        "Fill empty fields with AI"
                    },
                    onClick = { requestAiFillAll() },
                    icon = Icons.Filled.AutoAwesome,
                    enabled = word.isNotBlank() && aiFieldsEnabled && !lookingUp,
                )
                StitchField(
                    value = phonetic,
                    onValueChange = { phonetic = it },
                    label = "Phonetic transcription",
                    placeholder = "/fəˈnetɪk/",
                    aiEnabled = aiFieldsEnabled,
                    aiLoading = aiFieldLoading == aiFieldKey(-1, AiField.PHONETIC),
                    onAiClick = { requestAiField(-1, AiField.PHONETIC, phonetic) },
                )
                CollectionPicker(
                    collections = collections,
                    selected = selectedCollection,
                    onSelect = { selectedCollection = it },
                )
            }
        }

        meanings.forEachIndexed { index, form ->
            val expanded = index in expandedMeanings
            StitchCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedMeanings = if (expanded) {
                                    expandedMeanings - index
                                } else {
                                    expandedMeanings + index
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MediaImage(
                            localPath = form.image?.localPath.orEmpty(),
                            remoteUrl = form.image?.remoteUrl.orEmpty(),
                            fallbackText = word.ifBlank { "meaning" },
                            height = 52.dp,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(52.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    word.ifBlank { "Meaning ${index + 1}" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (form.cefrLevel.isNotBlank()) {
                                    CefrBadge(form.cefrLevel)
                                }
                                Icon(
                                    imageVector = if (expanded) {
                                        Icons.Filled.KeyboardArrowUp
                                    } else {
                                        Icons.Filled.KeyboardArrowDown
                                    },
                                    contentDescription = if (expanded) {
                                        "Close meaning"
                                    } else {
                                        "Expand meaning"
                                    },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                form.definition.ifBlank { "Tap to add a definition" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (expanded) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (expanded) "Close" else "Expand",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (expanded) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "Meaning ${index + 1} details",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            if (meanings.size > 1) {
                                TextButton(onClick = {
                                    meanings = meanings.filterIndexed { i, _ -> i != index }
                                    expandedMeanings = emptySet()
                                }) { Text("Remove") }
                            }
                        }
                        val otherDefinitions = meanings
                            .filterIndexed { i, _ -> i != index }
                            .map { it.definition }
                        val exampleTexts = (listOf(form.example) + form.extraExamples.map { it.text })
                            .map(String::trim)
                            .filter(String::isNotBlank)
                        MeaningImageRow(
                            image = form.image,
                            searching = imageSearch?.let { it.meaningIndex == index && it.loading } == true,
                            enabled = word.isNotBlank() || form.definition.isNotBlank(),
                            onSearch = {
                                viewModel.searchImages(
                                    meaningIndex = index,
                                    word = word,
                                    meaning = form.definition,
                                    partOfSpeech = form.partOfSpeech,
                                    synonyms = form.synonyms.splitList(),
                                    otherDefinitions = otherDefinitions,
                                    examples = exampleTexts,
                                    mode = ImageSearchMode.BASIC,
                                )
                            },
                            onAiSearch = {
                                viewModel.searchImages(
                                    meaningIndex = index,
                                    word = word,
                                    meaning = form.definition,
                                    partOfSpeech = form.partOfSpeech,
                                    synonyms = form.synonyms.splitList(),
                                    otherDefinitions = otherDefinitions,
                                    examples = exampleTexts,
                                    mode = ImageSearchMode.AI,
                                )
                            },
                            onGoogleSearch = {
                                viewModel.searchImages(
                                    meaningIndex = index,
                                    word = word.ifBlank { form.definition },
                                    meaning = form.definition,
                                    partOfSpeech = form.partOfSpeech,
                                    synonyms = form.synonyms.splitList(),
                                    otherDefinitions = otherDefinitions,
                                    examples = exampleTexts,
                                    mode = ImageSearchMode.GOOGLE,
                                )
                            },
                            onImport = {
                                importTargetIndex = index
                                imagePicker.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly,
                                    ),
                                )
                            },
                            onRemove = {
                                meanings = meanings.replaceAt(index, form.copy(image = null))
                            },
                            showThumbnail = false,
                        )
                    StitchField(
                        value = form.partOfSpeech,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(partOfSpeech = value))
                        },
                        label = "Part of speech",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.PART_OF_SPEECH),
                        onAiClick = { requestAiField(index, AiField.PART_OF_SPEECH, form.partOfSpeech) },
                    )
                    StitchField(
                        value = form.definition,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(
                                index,
                                form.copy(
                                    definition = value,
                                    origin = ContentOrigin.USER,
                                    exampleOrigin = if (form.example.isBlank()) {
                                        ContentOrigin.USER
                                    } else {
                                        form.exampleOrigin
                                    },
                                ),
                            )
                        },
                        label = "Definition *",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.DEFINITION),
                        onAiClick = { requestAiField(index, AiField.DEFINITION, form.definition) },
                        minLines = 2,
                    )
                    StitchField(
                        value = form.translation,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(translation = value))
                        },
                        label = "Translation (optional)",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.TRANSLATION),
                        onAiClick = { requestAiField(index, AiField.TRANSLATION, form.translation) },
                    )
                    StitchField(
                        value = form.cefrLevel,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(cefrLevel = value))
                        },
                        label = "CEFR level (A1-C2)",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.CEFR_LEVEL),
                        onAiClick = { requestAiField(index, AiField.CEFR_LEVEL, form.cefrLevel) },
                    )
                    StitchField(
                        value = form.example,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(
                                index,
                                form.copy(example = value, exampleOrigin = ContentOrigin.USER),
                            )
                        },
                        label = "Example sentence",
                        minLines = 2,
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.EXAMPLE),
                        onAiClick = { requestAiField(index, AiField.EXAMPLE, form.example) },
                    )
                    if (form.extraExamples.isNotEmpty()) {
                        Text(
                            "${form.extraExamples.size} more example(s) will be kept with this meaning.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowChips {
                        ExampleContext.entries.take(5).forEach { context ->
                            StitchChip(
                                text = context.label(),
                                selected = form.exampleContext == context,
                                onClick = {
                                    meanings = meanings.replaceAt(
                                        index,
                                        form.copy(exampleContext = context),
                                    )
                                },
                            )
                        }
                    }
                    StitchField(
                        value = form.register,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(register = value))
                        },
                        label = "Register (formal, informal, neutral)",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.REGISTER),
                        onAiClick = { requestAiField(index, AiField.REGISTER, form.register) },
                    )
                    StitchField(
                        value = form.synonyms,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(synonyms = value))
                        },
                        label = "Synonyms (comma separated)",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.SYNONYMS),
                        onAiClick = { requestAiField(index, AiField.SYNONYMS, form.synonyms) },
                    )
                    StitchField(
                        value = form.antonyms,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(antonyms = value))
                        },
                        label = "Antonyms (comma separated)",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.ANTONYMS),
                        onAiClick = { requestAiField(index, AiField.ANTONYMS, form.antonyms) },
                    )
                    StitchField(
                        value = form.collocations,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(collocations = value))
                        },
                        label = "Collocations (comma separated)",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.COLLOCATIONS),
                        onAiClick = { requestAiField(index, AiField.COLLOCATIONS, form.collocations) },
                    )
                    StitchField(
                        value = form.wordForms,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(wordForms = value))
                        },
                        label = "Word forms (comma separated)",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.WORD_FORMS),
                        onAiClick = { requestAiField(index, AiField.WORD_FORMS, form.wordForms) },
                    )
                    StitchField(
                        value = form.source,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(source = value))
                        },
                        label = "Source name",
                    )
                    StitchField(
                        value = form.sourceUrl,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(sourceUrl = value))
                        },
                        label = "Source URL",
                    )
                    StitchField(
                        value = form.notes,
                        onValueChange = { value ->
                            meanings = meanings.replaceAt(index, form.copy(notes = value))
                        },
                        label = "Personal notes",
                        aiEnabled = aiFieldsEnabled,
                        aiLoading = aiFieldLoading == aiFieldKey(index, AiField.NOTES),
                        onAiClick = { requestAiField(index, AiField.NOTES, form.notes) },
                        minLines = 2,
                    )
                    }
                }
            }
        }

        TextButton(onClick = {
            val newIndex = meanings.size
            meanings = meanings + MeaningForm()
            expandedMeanings = expandedMeanings + newIndex
        }) {
            Text("+ Add another meaning")
        }

        SectionHeader(title = "Learning cards")
        StitchCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowChips {
                    CardType.entries.forEach { type ->
                        StitchChip(
                            text = type.label(),
                            selected = type in selectedCardTypes,
                            onClick = {
                                selectedCardTypes = if (type in selectedCardTypes) {
                                    selectedCardTypes - type
                                } else {
                                    selectedCardTypes + type
                                }
                            },
                        )
                    }
                }
                if (CardType.LISTENING in selectedCardTypes && media.none {
                        it.type == com.vocabforge.domain.model.MediaType.UK_AUDIO ||
                            it.type == com.vocabforge.domain.model.MediaType.US_AUDIO ||
                            it.type == com.vocabforge.domain.model.MediaType.TTS
                    }
                ) {
                    Text(
                        "Listening cards will fall back to text-to-speech until audio is downloaded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        validation?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        message?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        StitchPrimaryButton(
            text = if (saving) "Saving…" else "Save Word",
            enabled = !saving,
            onClick = {
                validation = null
                when {
                    word.isBlank() -> validation = "Enter a word."
                    meanings.any { it.definition.isBlank() } -> validation = "Each meaning needs a definition."
                    else -> {
                        viewModel.clearMessage()
                        viewModel.save(
                            NewWordInput(
                                word = word,
                                phonetic = phonetic,
                                meanings = meanings.map {
                                    val firstExample = it.example.trim()
                                    val exampleDetails = buildList {
                                        if (firstExample.isNotBlank()) {
                                            add(
                                                NewExampleInput(
                                                    text = firstExample,
                                                    contextType = it.exampleContext,
                                                    origin = it.exampleOrigin,
                                                ),
                                            )
                                        }
                                        addAll(it.extraExamples.filter { example -> example.text.isNotBlank() })
                                    }.distinctBy { example -> example.text.trim() }
                                    NewMeaningInput(
                                        partOfSpeech = it.partOfSpeech,
                                        definition = it.definition,
                                        translation = it.translation,
                                        cefrLevel = it.cefrLevel,
                                        notes = it.notes,
                                        examples = exampleDetails.map { example -> example.text },
                                        exampleDetails = exampleDetails,
                                        register = it.register,
                                        definitionLanguage = it.definitionLanguage,
                                        synonyms = it.synonyms.splitList(),
                                        antonyms = it.antonyms.splitList(),
                                        collocations = it.collocations.splitList(),
                                        wordForms = it.wordForms.splitList(),
                                        source = it.source,
                                        sourceUrl = it.sourceUrl,
                                        image = it.image,
                                        origin = it.origin,
                                    )
                                },
                                collectionId = selectedCollection,
                                media = media,
                                cardTypes = selectedCardTypes.toList(),
                            ),
                        )
                    }
                }
            },
        )

        val activeImageSearch = imageSearch
        if (activeImageSearch != null) {
            ImageSearchDialog(
                state = activeImageSearch,
                onDismiss = viewModel::dismissImageSearch,
                onRetry = viewModel::retryImageSearch,
                onSelect = { candidate ->
                    viewModel.selectImage(activeImageSearch.meaningIndex, candidate)
                    viewModel.dismissImageSearch()
                },
            )
        }
    }
}

@Composable
private fun MeaningImageRow(
    image: NewMediaInput?,
    searching: Boolean,
    enabled: Boolean,
    onSearch: () -> Unit,
    onAiSearch: () -> Unit,
    onGoogleSearch: () -> Unit,
    onImport: () -> Unit,
    onRemove: () -> Unit,
    showThumbnail: Boolean = true,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showThumbnail) {
                if (image != null) {
                    MediaImage(
                        localPath = image.localPath,
                        remoteUrl = image.remoteUrl,
                        fallbackText = "image",
                        height = 52.dp,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(52.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Image for this meaning", style = MaterialTheme.typography.titleSmall)
                Text(
                    when {
                        searching -> "Finding the best image…"
                        image != null -> "Tap an option to replace this image."
                        else -> "Search or import an image for this definition."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (image != null) {
                StitchIconButton(
                    icon = Icons.Filled.Close,
                    contentDescription = "Remove meaning image",
                    onClick = onRemove,
                    size = 34.dp,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ImageSourceButton(
                icon = Icons.Filled.Search,
                label = "Classic",
                onClick = onSearch,
                enabled = enabled && !searching,
                modifier = Modifier.weight(1f),
            )
            ImageSourceButton(
                icon = Icons.Filled.AutoAwesome,
                label = "With AI",
                onClick = onAiSearch,
                enabled = enabled && !searching,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ImageSourceButton(
                icon = Icons.Filled.Language,
                label = "Google",
                onClick = onGoogleSearch,
                enabled = enabled && !searching,
                modifier = Modifier.weight(1f),
            )
            ImageSourceButton(
                icon = Icons.Filled.AddPhotoAlternate,
                label = "From phone",
                onClick = onImport,
                enabled = !searching,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ImageSourceButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = CircleShape
    Surface(
        modifier = modifier
            .heightIn(min = 38.dp)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape,
            )
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = if (enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun ImageSearchDialog(
    state: ImageSearchUiState,
    onDismiss: () -> Unit,
    onRetry: (String) -> Unit,
    onSelect: (ImageCandidate) -> Unit,
) {
    var visualDescription by remember(state.request, state.meaning?.visualDescription) {
        mutableStateOf(
            state.visualDescription.ifBlank {
                state.meaning?.visualDescription.orEmpty()
            },
        )
    }
    val isGoogle = state.mode == ImageSearchMode.GOOGLE
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .heightIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (isGoogle) "Google Images" else "Find an image for this meaning",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    StitchIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Close image search",
                        onClick = onDismiss,
                        size = 34.dp,
                    )
                }
                Text(
                    if (isGoogle) {
                        "Results for \"${state.request.word}\""
                    } else {
                        state.request.definition.ifBlank { "Selected definition" }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.loading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        Text(
                            if (isGoogle) {
                                "Searching Google Images for \"${state.request.word}\"…"
                            } else {
                                "Understanding the meaning and checking relevant images…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                } else {
                    if (!isGoogle) {
                        state.meaning?.visualConcept
                            ?.takeIf { it.isNotBlank() }
                            ?.let { concept ->
                                Text(
                                    "Visual concept: $concept",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        OutlinedTextField(
                            value = visualDescription,
                            onValueChange = { visualDescription = it },
                            label = { Text("Visual search description") },
                            placeholder = { Text("Describe the scene you want to see") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { onRetry(if (isGoogle) "" else visualDescription.trim()) },
                            enabled = isGoogle || visualDescription.isNotBlank(),
                        ) { Text("Search again") }
                    }
                    state.warnings.take(3).forEach { warning ->
                        Text(
                            warning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (state.images.isNotEmpty()) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                                .weight(1f, fill = false),
                        ) {
                            items(state.images, key = { it.thumbUrl }) { candidate ->
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelect(candidate) },
                                ) {
                                    MediaImage(
                                        localPath = "",
                                        remoteUrl = candidate.thumbUrl,
                                        fallbackText = candidate.title.ifBlank { "image" },
                                        height = 118.dp,
                                    )
                                    Text(
                                        text = candidate.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(6.dp),
                                    )
                                    Text(
                                        text = listOf(candidate.source, candidate.license)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            if (isGoogle) {
                                "No images were found for \"${state.request.word}\". " +
                                    "Try again or continue without an image."
                            } else {
                                "No suitable photograph was found for this meaning. " +
                                    "Try a more concrete description, retry, or continue without an image."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(onClick = onDismiss) { Text("Continue without image") }
                        Text(
                            "License and attribution are saved with the image.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WordPreviewCard(
    word: String,
    phonetic: String,
    partOfSpeech: String,
    definition: String,
    cefr: String,
    mediaCount: Int,
    onPlay: () -> Unit,
) {
    Surface(
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(Radii.md)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        word.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        word.ifBlank { "New word" },
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (phonetic.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            Text(
                                phonetic,
                                style = MonoMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Play pronunciation",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onPlay)
                                    .padding(2.dp),
                            )
                        }
                    }
                }
                if (cefr.isNotBlank()) CefrBadge(cefr)
            }
            if (partOfSpeech.isNotBlank()) {
                Text(
                    partOfSpeech,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (definition.isNotBlank()) {
                Text(
                    definition,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (mediaCount > 0) {
                Hairline()
                Text(
                    "$mediaCount audio or image detail${if (mediaCount == 1) "" else "s"} attached",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StitchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String? = null,
    minLines: Int = 1,
    aiLoading: Boolean = false,
    aiEnabled: Boolean = true,
    onAiClick: (() -> Unit)? = null,
) {
    ModernTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        singleLine = minLines == 1,
        minLines = minLines,
        trailingIcon = onAiClick?.let { onClick ->
            {
                IconButton(onClick = onClick, enabled = aiEnabled && !aiLoading) {
                    if (aiLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = "Fill $label with AI",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun FlowChips(content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun CollectionPicker(
    collections: List<CollectionRow>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Collection (optional)", style = MaterialTheme.typography.labelLarge)
        FlowChips {
            StitchChip(
                text = "None",
                selected = selected == null,
                onClick = { onSelect(null) },
            )
            collections.forEach { collection ->
                StitchChip(
                    text = collection.name,
                    selected = selected == collection.id,
                    onClick = { onSelect(if (selected == collection.id) null else collection.id) },
                )
            }
        }
    }
}

private fun <T> List<T>.replaceAt(index: Int, value: T): List<T> =
    mapIndexed { i, item -> if (i == index) value else item }

private fun MeaningForm.withAiField(field: AiField, value: String): MeaningForm = when (field) {
    AiField.PHONETIC -> this
    AiField.PART_OF_SPEECH -> copy(partOfSpeech = value)
    AiField.DEFINITION -> copy(definition = value)
    AiField.TRANSLATION -> copy(translation = value)
    AiField.CEFR_LEVEL -> copy(cefrLevel = value)
    AiField.EXAMPLE -> copy(example = value)
    AiField.REGISTER -> copy(register = value)
    AiField.SYNONYMS -> copy(synonyms = value)
    AiField.ANTONYMS -> copy(antonyms = value)
    AiField.COLLOCATIONS -> copy(collocations = value)
    AiField.WORD_FORMS -> copy(wordForms = value)
    AiField.NOTES -> copy(notes = value)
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

private fun CardType.label(): String = when (this) {
    CardType.RECOGNITION -> "Recognise"
    CardType.PRODUCTION -> "Produce"
    CardType.CLOZE -> "Cloze"
    CardType.LISTENING -> "Listening"
    CardType.CONTEXT -> "Context"
}
