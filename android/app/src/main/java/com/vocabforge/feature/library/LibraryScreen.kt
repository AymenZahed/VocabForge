package com.vocabforge.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.R
import com.vocabforge.domain.model.LearningState
import com.vocabforge.ui.components.EmptyState
import com.vocabforge.ui.components.PageHeader
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.WordCard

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
    var showNewCollection by remember { mutableStateOf(false) }
    var newCollectionName by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Spacer(Modifier.height(20.dp))
                PageHeader(title = stringResource(R.string.words_title))
                SearchBar(query = query, onQueryChange = viewModel::setQuery)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                    StitchIconButton(
                        icon = Icons.Filled.Tune,
                        contentDescription = "Filter options",
                        onClick = { showAdvanced = !showAdvanced },
                        size = 36.dp,
                    )
                }
                if (showAdvanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                StitchChip(
                                    text = "All collections",
                                    selected = selected == null,
                                    onClick = { viewModel.setCollection(null) },
                                )
                            }
                            items(collections, key = { it.id }) { collection ->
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
                            item {
                                StitchChip(
                                    text = "+ Collection",
                                    selected = false,
                                    onClick = { showNewCollection = true },
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(LearningState.entries.toList()) { state ->
                                StitchChip(
                                    text = state.name.lowercase().replaceFirstChar { it.uppercase() },
                                    selected = selectedState == state,
                                    onClick = {
                                        viewModel.setState(if (selectedState == state) null else state)
                                    },
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(WordSort.entries.toList()) { sort ->
                                StitchChip(
                                    text = sort.label,
                                    selected = selectedSort == sort,
                                    onClick = { viewModel.setSort(sort) },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (words.isEmpty()) {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    EmptyState(
                        if (query.isBlank()) {
                            stringResource(R.string.words_empty_body)
                        } else {
                            "No words match your search."
                        },
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(words, key = { "${it.vocabularyId}-${it.meaningId}" }) { word ->
                        WordCard(word = word, onClick = { onWordClick(word.vocabularyId) })
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 20.dp)
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(onClick = onAddWord),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = "Add new word",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }

    if (showNewCollection) {
        AlertDialog(
            onDismissRequest = { showNewCollection = false },
            title = { Text("New collection") },
            text = {
                OutlinedTextField(
                    value = newCollectionName,
                    onValueChange = { newCollectionName = it },
                    label = { Text("Name") },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createCollection(newCollectionName)
                        newCollectionName = ""
                        showNewCollection = false
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCollection = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        placeholder = { Text("Search words...") },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
