package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DiaryEntry
import com.example.model.MoodTag
import com.example.model.UiState
import com.example.ui.components.EntryPaperCard
import com.example.ui.components.FolioEmptyState
import com.example.ui.components.MoodFilterChip
import com.example.ui.components.OnThisDayBannerCard
import com.example.util.FolioDate

@Composable
fun JournalScreen(
    entriesState: UiState<List<DiaryEntry>>,
    filteredEntries: List<DiaryEntry>,
    onThisDayEntries: List<DiaryEntry>,
    searchQuery: String,
    selectedMood: MoodTag?,
    onSearchChange: (String) -> Unit,
    onMoodToggle: (MoodTag?) -> Unit,
    onOpenEntry: (DiaryEntry) -> Unit,
    onCreateFirstEntry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = FolioDate.today()
    val hasActiveFilter = searchQuery.isNotBlank() || selectedMood != null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_search_input"),
                placeholder = { Text("Search titles, thoughts, moods, or #tags…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.cd_search_entries),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.testTag("clear_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_clear_search)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    MoodFilterChip(
                        label = "All moods",
                        selected = selectedMood == null,
                        mood = null,
                        onClick = { onMoodToggle(null) },
                        modifier = Modifier.testTag("mood_filter_all")
                    )
                }
                items(MoodTag.entries) { mood ->
                    MoodFilterChip(
                        label = mood.label,
                        selected = selectedMood == mood,
                        mood = mood,
                        onClick = { onMoodToggle(mood) },
                        modifier = Modifier.testTag("mood_filter_${mood.wireKey}")
                    )
                }
            }
        }

        if (onThisDayEntries.isNotEmpty() && !hasActiveFilter) {
            item {
                OnThisDayBannerCard(
                    entry = onThisDayEntries.first(),
                    onClick = { onOpenEntry(onThisDayEntries.first()) }
                )
            }
        }

        when (entriesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Could not sync diary pages",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = entriesState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            is UiState.Success -> {
                if (entriesState.data.isEmpty()) {
                    item {
                        FolioEmptyState(
                            imageRes = R.drawable.img_empty_journal,
                            imageContentDescription = "Closed clothbound cream journal tied with a terracotta ribbon",
                            title = stringResource(R.string.empty_journal_title),
                            body = stringResource(R.string.empty_journal_body),
                            action = {
                                Button(
                                    onClick = onCreateFirstEntry,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("empty_write_first_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.EditNote,
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    Text("Write first page")
                                }
                            }
                        )
                    }
                } else if (filteredEntries.isEmpty()) {
                    item {
                        FolioEmptyState(
                            imageRes = R.drawable.img_empty_journal,
                            imageContentDescription = "Closed diary illustration",
                            title = stringResource(R.string.empty_search_title),
                            body = stringResource(R.string.empty_search_body),
                            action = {
                                TextButton(onClick = {
                                    onSearchChange("")
                                    onMoodToggle(null)
                                }) {
                                    Text("Clear filters")
                                }
                            }
                        )
                    }
                } else {
                    item {
                        Text(
                            text = if (hasActiveFilter) {
                                "${filteredEntries.size} matching ${if (filteredEntries.size == 1) "page" else "pages"}"
                            } else {
                                "Recent pages · ${today.formatDisplay()}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                        )
                    }
                    items(filteredEntries, key = { it.id }) { entry ->
                        val isOtd = FolioDate.parseOrNull(entry.entryDate)?.let {
                            it.toMonthDayKey() == today.toMonthDayKey() && it.year < today.year
                        } == true
                        EntryPaperCard(
                            entry = entry,
                            onClick = { onOpenEntry(entry) },
                            highlightOnThisDay = isOtd
                        )
                    }
                }
            }
        }
    }
}
