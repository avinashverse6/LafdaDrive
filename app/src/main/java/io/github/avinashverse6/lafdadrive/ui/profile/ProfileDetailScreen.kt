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

package io.github.avinashverse6.lafdadrive.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.avinashverse6.lafdadrive.ui.components.AttachmentFilter
import io.github.avinashverse6.lafdadrive.ui.components.AttachmentItem
import io.github.avinashverse6.lafdadrive.ui.components.filterAttachments
import io.github.avinashverse6.lafdadrive.ui.components.countFor
import io.github.avinashverse6.lafdadrive.ui.export.ExportConfirmDialog
import io.github.avinashverse6.lafdadrive.ui.export.ExportViewModel
import io.github.avinashverse6.lafdadrive.util.DateFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileDetailScreen(
    profileId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onLafdaClick: (Long) -> Unit,
    viewModel: ProfileDetailViewModel = hiltViewModel()
) {
    val profile by viewModel.profile.collectAsState()
    val lafdass by viewModel.lafdass.collectAsState()
    val deleted by viewModel.deleted.collectAsState()
    val audio by viewModel.audio.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(deleted) {
        if (deleted) onBack()
    }

    var showDelete by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(AttachmentFilter.ALL) }
    val visibleAudio = remember(audio, filter) { filterAttachments(audio, filter) }

    val exportViewModel: ExportViewModel = hiltViewModel()
    val exportState by exportViewModel.uiState.collectAsState()
    var showExportConfirm by remember { mutableStateOf(false) }
    val exportDestination = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) exportViewModel.exportTo(uri) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showExportConfirm = true }) {
                        Icon(Icons.Filled.FileDownload, contentDescription = "Export folders")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit profile")
                    }
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete profile")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val current = profile
                if (current != null) {
                    Column {
                        Spacer(Modifier.height(8.dp))
                        Row {
                            ProfileAvatar(profile = current, size = 72)
                            Spacer(Modifier.padding(horizontal = 8.dp))
                            Column {
                                Text(
                                    text = current.name,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                if (current.nickname.isNotBlank()) {
                                    Text(
                                        text = "@${current.nickname}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (current.socialLink.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = current.socialLink,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(current.socialLink)
                                            )
                                        )
                                    }
                                }
                            )
                        }
                        if (current.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = current.notes,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Attachments",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AttachmentFilter.entries.toList(), key = { it.name }) { entry ->
                        FilterChip(
                            selected = filter == entry,
                            onClick = { filter = entry },
                            label = { Text("${entry.label} (${countFor(audio, entry)})") }
                        )
                    }
                }
            }
            if (visibleAudio.isEmpty()) {
                item {
                    Text(
                        text = if (audio.isEmpty()) {
                            "Nothing attached to this person yet."
                        } else {
                            "No ${filter.label.lowercase()} for this person."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(visibleAudio, key = { it.id }) { item ->
                    AttachmentItem(
                        attachment = item,
                        onDelete = { viewModel.deleteAudio(item) }
                    )
                }
            }

            item {
                Text(
                    text = "Linked lafdass",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (lafdass.isEmpty()) {
                item {
                    Text(
                        text = "Not linked to any Lafda yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(lafdass, key = { it.id }) { lafda ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLafdaClick(lafda.id) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = lafda.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = DateFormat.day(lafda.date),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExportConfirm) {
        ExportConfirmDialog(
            onConfirm = {
                showExportConfirm = false
                exportDestination.launch(null)
            },
            onDismiss = { showExportConfirm = false }
        )
    }

    LaunchedEffect(exportState.message) {
        val text = exportState.message
        if (text != null) {
            // Keep the profile flow quiet after a successful copy.
            exportViewModel.consumeMessage()
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete this profile?") },
            text = { Text("Its photo and links will be deleted too.") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    viewModel.deleteProfile()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel") }
            }
        )
    }
}
