/*
 * LafdaDrive - personal offline organiser for online drama/disputes.
 * Copyright (C) 2026 Avinash
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.avinashverse6.lafdadrive.ui.lafda

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.local.entity.LafdaStatus
import io.github.avinashverse6.lafdadrive.util.DateFormat
import io.github.avinashverse6.lafdadrive.util.Tags

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LafdaListScreen(
    onLafdaClick: (Long) -> Unit,
    onAddLafda: () -> Unit,
    onProfilesClick: () -> Unit,
    onImportRecordingsClick: () -> Unit,
    onLockClick: () -> Unit,
    onPinSetupClick: () -> Unit,
    viewModel: LafdaListViewModel = hiltViewModel()
) {
    val lafdass by viewModel.lafdass.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val activeTag by viewModel.activeTag.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("LafdaDrive") },
                actions = {
                    IconButton(onClick = onProfilesClick) {
                        Icon(Icons.Filled.People, contentDescription = "Profiles")
                    }
                    IconButton(onClick = onImportRecordingsClick) {
                        Icon(Icons.Filled.AudioFile, contentDescription = "Import call recordings")
                    }
                    IconButton(onClick = onPinSetupClick) {
                        Icon(Icons.Filled.Key, contentDescription = "Set PIN")
                    }
                    IconButton(onClick = onLockClick) {
                        Icon(Icons.Filled.Lock, contentDescription = "Lock now")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddLafda) {
                Icon(Icons.Filled.Add, contentDescription = "Add Lafda")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search title, summary, tags") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true
            )
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = activeTag == null,
                            onClick = { viewModel.onTagSelected(null) },
                            label = { Text("All") }
                        )
                    }
                    items(tags) { tag ->
                        FilterChip(
                            selected = activeTag == tag,
                            onClick = {
                                viewModel.onTagSelected(if (activeTag == tag) null else tag)
                            },
                            label = { Text(tag) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (lafdass.isEmpty()) {
                Text(
                    text = "No lafdass yet. Tap + to record your first one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(lafdass, key = { it.id }) { lafda ->
                        LafdaCard(lafda = lafda, onClick = { onLafdaClick(lafda.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun LafdaCard(lafda: Lafda, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = lafda.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = DateFormat.day(lafda.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = lafda.status.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor(lafda.status)
                )
            }
            if (lafda.summary.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = lafda.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val tagList = Tags.parse(lafda.tags)
            if (tagList.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = tagList.joinToString("  ") { "#$it" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun statusColor(status: LafdaStatus) = when (status) {
    LafdaStatus.ONGOING -> MaterialTheme.colorScheme.error
    LafdaStatus.RESOLVED -> MaterialTheme.colorScheme.primary
    LafdaStatus.ARCHIVED -> MaterialTheme.colorScheme.onSurfaceVariant
}
