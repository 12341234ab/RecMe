package com.recme.recorder.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recme.recorder.domain.model.Recording
import com.recme.recorder.presentation.components.GamingButton
import com.recme.recorder.presentation.components.GamingCard
import com.recme.recorder.presentation.components.GamingFilterChip
import com.recme.recorder.presentation.components.GamingSectionHeader
import com.recme.recorder.presentation.components.RecordingCard
import com.recme.recorder.presentation.theme.DarkNavyBase
import com.recme.recorder.presentation.theme.DarkNavyBorder
import com.recme.recorder.presentation.theme.DarkNavyCard
import com.recme.recorder.presentation.theme.DarkNavySurface
import com.recme.recorder.presentation.theme.ElectricBlue
import com.recme.recorder.presentation.theme.GamingRed
import com.recme.recorder.presentation.theme.NeonPurple
import com.recme.recorder.presentation.theme.RecMeTheme
import com.recme.recorder.presentation.theme.TextMuted
import com.recme.recorder.presentation.theme.TextPrimary
import com.recme.recorder.presentation.theme.TextSecondary

@Composable
fun RecordingsScreen(
    recordings: List<Recording>,
    searchQuery: String,
    selectedFilter: String,
    sortMode: String,
    onSearchQueryChange: (String) -> Unit,
    onFilterSelect: (String) -> Unit,
    onSortModeChange: (String) -> Unit,
    onFavoriteClick: (String) -> Unit,
    onPlayClick: (Recording) -> Unit,
    onShareClick: (Recording) -> Unit,
    onDeleteRealClick: (Recording) -> Unit,
    onRenameRealClick: (Recording, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filters = listOf("All", "Favorites", "60 FPS")

    var renamingTarget by remember { mutableStateOf<Recording?>(null) }
    var deletingTarget by remember { mutableStateOf<Recording?>(null) }
    var renameInputText by remember { mutableStateOf("") }

    val filteredList = recordings.filter { recording ->
        val matchesQuery = searchQuery.isEmpty() ||
                recording.title.contains(searchQuery, ignoreCase = true) ||
                recording.gameName.contains(searchQuery, ignoreCase = true)

        val matchesFilter = when (selectedFilter) {
            "Favorites" -> recording.isFavorite
            "60 FPS" -> recording.fps == 60
            else -> true
        }

        matchesQuery && matchesFilter
    }

    val sortedRecordings = if (sortMode == "Oldest") {
        filteredList.reversed()
    } else {
        filteredList
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkNavyBase)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Top Header
        GamingSectionHeader(
            title = "Clips & Recordings",
            subtitle = "${recordings.size} total gameplay recordings saved"
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Search & Sort Bar Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Search clips...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = ElectricBlue
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = TextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = DarkNavyCard,
                    unfocusedContainerColor = DarkNavyCard,
                    focusedBorderColor = ElectricBlue,
                    unfocusedBorderColor = DarkNavyBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Sort Mode Toggle Chip
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(DarkNavyCard)
                    .border(1.dp, ElectricBlue.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .clickable {
                        onSortModeChange(if (sortMode == "Newest") "Oldest" else "Newest")
                    }
                    .padding(horizontal = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Sort,
                        contentDescription = "Sort",
                        tint = ElectricBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = sortMode,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Filter Chips Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(filters) { filter ->
                GamingFilterChip(
                    text = filter,
                    isSelected = filter == selectedFilter,
                    onClick = { onFilterSelect(filter) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Recordings Gallery List
        if (sortedRecordings.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 80.dp)
            ) {
                GamingCard(
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VideoLibrary,
                            contentDescription = null,
                            tint = NeonPurple.copy(alpha = 0.5f),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Clips Found",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty()) "No recording matches '$searchQuery'"
                            else "No recordings saved in gallery",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(sortedRecordings, key = { it.id }) { item ->
                    RecordingCard(
                        recording = item,
                        onPlayClick = { onPlayClick(item) },
                        onFavoriteClick = { onFavoriteClick(item.id) },
                        onShareClick = { onShareClick(item) },
                        onDeleteClick = { deletingTarget = item },
                        onRenameClick = {
                            renamingTarget = item
                            renameInputText = item.title
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(80.dp)) // Clearance for bottom navigation bar
                }
            }
        }

        // RENAME ALERT DIALOG
        renamingTarget?.let { target ->
            AlertDialog(
                onDismissRequest = { renamingTarget = null },
                containerColor = DarkNavyCard,
                title = {
                    Text(
                        text = "Rename Recording",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "Enter a new title for this clip:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = renameInputText,
                            onValueChange = { renameInputText = it },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = DarkNavySurface,
                                unfocusedContainerColor = DarkNavySurface,
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = DarkNavyBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (renameInputText.isNotBlank()) {
                                onRenameRealClick(target, renameInputText.trim())
                            }
                            renamingTarget = null
                        }
                    ) {
                        Text("Save Title", color = ElectricBlue, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { renamingTarget = null }) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }

        // DELETE CONFIRMATION ALERT DIALOG
        deletingTarget?.let { target ->
            AlertDialog(
                onDismissRequest = { deletingTarget = null },
                containerColor = DarkNavyCard,
                icon = {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = GamingRed,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = {
                    Text(
                        text = "Delete Recording?",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                },
                text = {
                    Text(
                        text = "Are you sure you want to permanently delete '${target.title}'? This action cannot be undone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteRealClick(target)
                            deletingTarget = null
                        }
                    ) {
                        Text("Delete", color = GamingRed, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingTarget = null }) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF070A12)
@Composable
fun RecordingsScreenPreview() {
    RecMeTheme {
        RecordingsScreen(
            recordings = emptyList(),
            searchQuery = "",
            selectedFilter = "All",
            sortMode = "Newest",
            onSearchQueryChange = {},
            onFilterSelect = {},
            onSortModeChange = {},
            onFavoriteClick = {},
            onPlayClick = {},
            onShareClick = {},
            onDeleteRealClick = {},
            onRenameRealClick = { _, _ -> }
        )
    }
}
