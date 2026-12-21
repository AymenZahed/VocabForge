package com.vocabforge.feature.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.R
import com.vocabforge.domain.model.LearningState
import com.vocabforge.navigation.LocalBottomBarPadding
import com.vocabforge.navigation.LocalTopBarPadding
import com.vocabforge.ui.components.EmptyState
import com.vocabforge.ui.components.ModernTextField
import com.vocabforge.ui.components.SearchBar
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.PageHeader
import com.vocabforge.ui.components.SectionLabel
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchSecondaryButton
import com.vocabforge.ui.components.WordListRow
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.Space

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    onAddWord: () -> Unit,
    onWordClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val words by viewModel.words.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val query by viewModel.searchText.collectAsStateWithLifecycle()
    val selected by viewModel.selectedCollection.collectAsStateWithLifecycle()
    val selectedCefr by viewModel.selectedCefr.collectAsStateWithLifecycle()
    val selectedState by viewModel.selectedState.collectAsStateWithLifecycle()
    val selectedSort by viewModel.selectedSort.collectAsStateWithLifecycle()
    val collectionError by viewModel.collectionError.collectAsStateWithLifecycle()
    var showFilters by remember { mutableStateOf(false) }
    var showNewCollection by remember { mutableStateOf(false) }
    var newCollectionName by remember { mutableStateOf("") }
    val activeFilters = listOfNotNull(
        selected?.let { "collection" },
        selectedCefr,
        selectedState?.name,
    ).size

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(horizontal = Space.screen),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Spacer(Modifier.height(LocalTopBarPadding.current))
                PageHeader(
                    title = stringResource(R.string.words_title),
                    subtitle = if (words.isEmpty()) {
                        "Your personal vocabulary collection."
                    } else {
                        "${words.size} ${if (words.size == 1) "entry" else "entries"} in view"
                    },
                )
                SearchField(query = query, onQueryChange = viewModel::setQuery)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    FilterButton(
                        activeCount = activeFilters,
                        onClick = { showFilters = true },
                    )
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(Space.xs),
                    ) {
                        item {
                            StitchChip(
                                text = "All",
                                selected = selectedCefr == null,
                                onClick = { viewModel.setCefr(null) },
                            )
                        }
                        items(listOf("A1", "A2", "B1", "B2", "C1", "C2")) { level ->
                            StitchChip(
                                text = level,
                                selected = selectedCefr == level,
                                onClick = {
                                    viewModel.setCefr(if (selectedCefr == level) null else level)
                                },
                            )
                        }
                    }
                }
                if (activeFilters > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "$activeFilters active ${if (activeFilters == 1) "filter" else "filters"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.setCollection(null)
                                    viewModel.setCefr(null)
                                    viewModel.setState(null)
                                    viewModel.setSort(WordSort.ALPHABETICAL)
                                }
                                .padding(horizontal = Space.sm, vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(Space.sm))

            if (words.isEmpty()) {
                // Empty states now carry the action that resolves them, so a new
                // user or a dead-end search never needs to hunt for the fix.
                Column(
                    modifier = Modifier
                        .padding(horizontal = Space.screen)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    EmptyState(
                        when {
                            query.isNotBlank() ->
                                "No words match this search. Try a shorter phrase or clear the filters."
                            activeFilters > 0 ->
                                "No words match the current filters. Reset them to see your full library."
                            else ->
                                "Your library is empty. Add a word or scan your first definition."
                        },
                    )
                    when {
                        query.isNotBlank() -> StitchSecondaryButton(
                            text = "Clear search",
                            icon = Icons.Outlined.Close,
                            onClick = { viewModel.setQuery("") },
                        )
                        activeFilters > 0 -> StitchSecondaryButton(
                            text = "Reset filters",
                            icon = Icons.Outlined.Tune,
                            onClick = {
                                viewModel.setCollection(null)
                                viewModel.setCefr(null)
                                viewModel.setState(null)
                                viewModel.setSort(WordSort.ALPHABETICAL)
                            },
                        )
                        else -> StitchPrimaryButton(
                            text = "Add your first word",
                            icon = Icons.Outlined.Add,
                            onClick = onAddWord,
                        )
                    }
                    Spacer(Modifier.height(Space.xxl + LocalBottomBarPadding.current))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    // Matches the floating navigation bar measured by the app shell
                    // instead of the old hard-coded 116.dp, so the last row is never
                    // hidden behind the bar on smaller or gesture-nav devices.
                    contentPadding = PaddingValues(
                        start = Space.screen,
                        end = Space.screen,
                        bottom = Space.xxl + LocalBottomBarPadding.current,
                    ),
                ) {
                    itemsIndexed(
                        words,
                        key = { _, word -> "${word.vocabularyId}-${word.meaningId}" },
                        // Tells the lazy list that every row is interchangeable, so it
                        // can reuse slot content while scrolling instead of rebuilding.
                        contentType = { _, _ -> "word" },
                    ) { index, word ->
                        if (index > 0) Hairline()
                        WordListRow(word = word, onClick = { onWordClick(word.vocabularyId) })
                    }
                }
            }
        }
    }

    if (showFilters) {
        ModalBottomSheet(
            onDismissRequest = { showFilters = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.screen)
                    .padding(bottom = Space.xxl),
                verticalArrangement = Arrangement.spacedBy(Space.lg),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Refine your library", style = MaterialTheme.typography.headlineSmall)
                    StitchIconButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = "Close filters",
                        onClick = { showFilters = false },
                        size = 36.dp,
                    )
                }
                FilterGroup("Collections") {
                    StitchChip(
                        text = "All",
                        selected = selected == null,
                        onClick = { viewModel.setCollection(null) },
                    )
                    collections.forEach { collection ->
                        StitchChip(
                            text = collection.name,
                            selected = selected == collection.id,
                            onClick = {
                                viewModel.setCollection(
                                    if (selected == collection.id) null else collection.id,
                                )
                            },
                        )
                    }
                    StitchChip(
                        text = "+ New collection",
                        selected = false,
                        onClick = {
                            newCollectionName = ""
                            viewModel.clearCollectionError()
                            showNewCollection = true
                        },
                    )
                }
                FilterGroup("Learning state") {
                    LearningState.entries.forEach { state ->
                        StitchChip(
                            text = state.displayName(),
                            selected = selectedState == state,
                            onClick = {
                                viewModel.setState(if (selectedState == state) null else state)
                            },
                        )
                    }
                }
                FilterGroup("Sort by") {
                    WordSort.entries.forEach { sort ->
                        StitchChip(
                            text = sort.label,
                            selected = selectedSort == sort,
                            onClick = { viewModel.setSort(sort) },
                        )
                    }
                }
                TextButton(
                    onClick = {
                        viewModel.setCollection(null)
                        viewModel.setCefr(null)
                        viewModel.setState(null)
                        viewModel.setSort(WordSort.ALPHABETICAL)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reset filters")
                }
            }
        }
    }

    if (showNewCollection) {
        val validName = newCollectionName.isNotBlank()
        AlertDialog(
            onDismissRequest = {
                showNewCollection = false
                newCollectionName = ""
                viewModel.clearCollectionError()
            },
            title = { Text("New collection") },
            text = {
                ModernTextField(
                    value = newCollectionName,
                    onValueChange = { newCollectionName = it },
                    label = "Name",
                    isError = collectionError != null || (newCollectionName.isNotEmpty() && !validName),
                    supportingText = when {
                        collectionError != null -> collectionError.orEmpty()
                        newCollectionName.isNotEmpty() && !validName ->
                            "Enter a collection name."
                        else -> null
                    },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = validName,
                    onClick = {
                        viewModel.createCollection(newCollectionName.trim()) { id ->
                            viewModel.setCollection(id)
                            newCollectionName = ""
                            showNewCollection = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNewCollection = false
                        newCollectionName = ""
                        viewModel.clearCollectionError()
                    },
                ) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    SearchBar(
        value = query,
        onValueChange = onQueryChange,
        placeholder = "Search word, meaning, translation…",
    )
}

@Composable
private fun FilterButton(activeCount: Int, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .height(44.dp)
            .clickable(onClick = onClick),
        shape = Radii.md,
        color = if (activeCount > 0) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        contentColor = if (activeCount > 0) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Filters", style = MaterialTheme.typography.labelMedium)
            if (activeCount > 0) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = activeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        SectionLabel(title)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
            verticalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            content()
        }
    }
}

private fun LearningState.displayName(): String = when (this) {
    LearningState.NEW -> "New"
    LearningState.LEARNING -> "Learning"
    LearningState.REVIEW -> "Review"
    LearningState.RELEARNING -> "Relearning"
}
