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

package io.github.avinashverse6.lafdadrive.ui.recording

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.avinashverse6.lafdadrive.data.formatFileSize
import io.github.avinashverse6.lafdadrive.data.formatRecordingDate
import io.github.avinashverse6.lafdadrive.data.recordingDuration

/**
 * "Import call recordings": grant the dialer's recordings folder once,
 * then attach individual audio files to a Lafda or a Profile.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallImportScreen(
    onBack: () -> Unit,
    viewModel: CallImportViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val lafdass by viewModel.lafdass.collectAsState()
    val profiles by viewModel.profiles.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showTargetPicker by remember { mutableStateOf(false) }
    // A picked file waiting for the user to choose where it should go.
    var pendingPick by remember { mutableStateOf<android.net.Uri?>(null) }

    LaunchedEffect(state.message) {
        val text = state.message
        if (text != null) {
            snackbarHostState.showSnackbar(text)
            viewModel.consumeMessage()
        }
    }

    // SAF folder picker: one grant, persisted by the ViewModel.
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let(viewModel::onFolderPicked) }

    // Plain audio picker for a single file from anywhere.
    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            if (state.target == null) {
                pendingPick = uri
                showTargetPicker = true
            } else {
                viewModel.importPicked(uri)
            }
        }
    }

    if (!state.consentGiven) {
        RecordingConsentDialog(
            onAccept = viewModel::acceptConsent,
            onDecline = onBack
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Import call recordings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (!state.consentGiven) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            RecordingWarningBanner()

            // --- Folder -------------------------------------------------
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        text = "Recordings folder",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.folderLabel
                            ?: "No folder connected yet. Choose the folder your dialer saves recordings to.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { folderPicker.launch(null) }) {
                            Icon(Icons.Filled.Folder, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text(if (state.hasFolder) "Change folder" else "Choose folder")
                        }
                        if (state.hasFolder) {
                            OutlinedButton(onClick = viewModel::forgetFolder) {
                                Icon(Icons.Filled.FolderOff, contentDescription = null)
                                Spacer(Modifier.size(6.dp))
                                Text("Forget")
                            }
                        }
                    }
                    if (state.hasFolder) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = state.includeSubfolders,
                                onCheckedChange = viewModel::setIncludeSubfolders
                            )
                            Text(
                                "Include subfolders",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Read-only access. Originals are never moved, renamed " +
                            "or deleted. Requires no phone or call-log permission.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // --- Target -------------------------------------------------
            Spacer(Modifier.height(8.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTargetPicker = true }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Attach to", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = when (val target = state.target) {
                                is ImportTarget.ToLafda -> "Lafda: ${target.title}"
                                is ImportTarget.ToProfile -> "Person: ${target.name}"
                                null -> "Choose a Lafda or a Profile"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showTargetPicker = true }) { Text("Change") }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                    enabled = !state.importing
                ) {
                    Icon(Icons.Filled.Upload, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text("Import audio file")
                }
                if (state.hasFolder) {
                    OutlinedButton(
                        onClick = viewModel::refresh,
                        enabled = !state.loading && !state.importing
                    ) { Text("Rescan") }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Newest first · ${state.rows.size} file" +
                    (if (state.rows.size == 1) "" else "s") + " not imported yet",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (state.loading) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            } else if (state.folderBroken) {
                Text(
                    text = "That folder is no longer accessible. Choose it again.",
                    modifier = Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(state.rows, key = { it.file.uri.toString() }) { row ->
                        val isSelected = state.selected == row.file.uri
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.onSelect(row.file) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { viewModel.onSelect(row.file) }
                                )
                                Icon(
                                    imageVector = Icons.Filled.AudioFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.size(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = row.file.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(formatRecordingDate(row.file.modifiedAt))
                                            append("  ·  ")
                                            append(recordingDuration(row.durationMs ?: 0L))
                                            append("  ·  ")
                                            append(formatFileSize(row.file.sizeBytes))
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = viewModel::importSelected,
                enabled = state.selected != null && state.target != null && !state.importing,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.importing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.size(8.dp))
                }
                Text("Attach selected file")
            }
            Text(
                text = "Copied into app storage, SHA-256 hashed, duplicates skipped. " +
                    "The original file is left exactly where it is.",
                modifier = Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showTargetPicker) {
        TargetPickerDialog(
            lafdass = lafdass.map { ImportTarget.ToLafda(it.id, it.title) },
            profiles = profiles.map { ImportTarget.ToProfile(it.id, it.name) },
            onDismiss = { showTargetPicker = false },
            onPick = { target ->
                viewModel.onSelectTarget(target)
                showTargetPicker = false
                // If the pick happened before a target existed, import now.
                pendingPick?.let { uri ->
                    pendingPick = null
                    viewModel.importPickedAfterTarget(uri, target)
                }
            }
        )
    }
}

@Composable
private fun TargetPickerDialog(
    lafdass: List<ImportTarget>,
    profiles: List<ImportTarget>,
    onDismiss: () -> Unit,
    onPick: (ImportTarget) -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attach recording to") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lafdass.isNotEmpty()) {
                    item {
                        Text("Lafdass", style = MaterialTheme.typography.titleSmall)
                    }
                    items(lafdass.size) { index ->
                        val target = lafdass[index]
                        val label = (target as ImportTarget.ToLafda).title
                        AssistChip(
                            onClick = { onPick(target) },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                if (profiles.isNotEmpty()) {
                    item {
                        Text("People", style = MaterialTheme.typography.titleSmall)
                    }
                    items(profiles.size) { index ->
                        val target = profiles[index]
                        val label = (target as ImportTarget.ToProfile).name
                        AssistChip(
                            onClick = { onPick(target) },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                if (lafdass.isEmpty() && profiles.isEmpty()) {
                    item {
                        Text(
                            "No lafdass or people yet - create one first.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
