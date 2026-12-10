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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.avinashverse6.lafdadrive.data.local.entity.Attachment
import io.github.avinashverse6.lafdadrive.ui.components.AttachmentFilter
import io.github.avinashverse6.lafdadrive.ui.components.AttachmentItem
import io.github.avinashverse6.lafdadrive.ui.components.countFor
import io.github.avinashverse6.lafdadrive.ui.components.filterAttachments
import io.github.avinashverse6.lafdadrive.recording.MicRecordingService
import io.github.avinashverse6.lafdadrive.ui.export.ExportConfirmDialog
import io.github.avinashverse6.lafdadrive.ui.export.ExportViewModel
import io.github.avinashverse6.lafdadrive.recording.RecordingConsent
import io.github.avinashverse6.lafdadrive.recording.RecordingState
import io.github.avinashverse6.lafdadrive.recording.startForegroundServiceCompat
import io.github.avinashverse6.lafdadrive.ui.recording.RecordingConsentDialog
import io.github.avinashverse6.lafdadrive.ui.recording.RecordingWarningBanner
import io.github.avinashverse6.lafdadrive.util.AudioMeta
import io.github.avinashverse6.lafdadrive.util.DateFormat
import io.github.avinashverse6.lafdadrive.util.Tags

/**
 * Lafda detail: header, linked people, and a date-wise timeline of
 * attachments (grouped by day, newest day first).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LafdaDetailScreen(
    lafdaId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onProfileClick: (Long) -> Unit,
    viewModel: LafdaDetailViewModel = hiltViewModel()
) {
    val lafda by viewModel.lafda.collectAsState()
    val attachments by viewModel.attachments.collectAsState()
    val profiles by viewModel.profiles.collectAsState()
    val allProfiles by viewModel.allProfiles.collectAsState()
    val message by viewModel.message.collectAsState()
    val context = LocalContext.current
    val consent = remember(context) { RecordingConsent(context.applicationContext) }
    val recording by RecordingState.state.collectAsState()
    var consentAccepted by remember { mutableStateOf(consent.isAccepted()) }
    val recordPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            context.startForegroundServiceCompat(
                MicRecordingService.startIntent(context, lafdaId)
            )
        } else {
            viewModel.showMessage("Microphone permission is needed to record.")
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* The service still runs; the notification may be hidden. */ }
    val deleted by viewModel.deleted.collectAsState()

    LaunchedEffect(deleted) {
        if (deleted) onBack()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        val text = message
        if (text != null) {
            snackbarHostState.showSnackbar(text)
            viewModel.consumeMessage()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let(viewModel::addFromUri) }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let(viewModel::addFromUri) }
    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let(viewModel::importAudio) }

    var showAddMenu by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    val exportViewModel: ExportViewModel = hiltViewModel()
    val exportState by exportViewModel.uiState.collectAsState()
    var showExportConfirm by remember { mutableStateOf(false) }
    val exportDestination = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) exportViewModel.exportTo(uri) }

    var showConsent by remember { mutableStateOf(false) }
    // One-shot request: set when the user asks to record, consumed by the
    // effect below after consent exists. Avoids two owners of the flag.
    var micRequested by remember { mutableStateOf(false) }
    var showPeopleDialog by remember { mutableStateOf(false) }
    var showDeleteLafda by remember { mutableStateOf(false) }
    var pendingDeleteAttachment by remember { mutableStateOf<Attachment?>(null) }

    // Filter chips (item 4): All / Screenshots / Videos / Voice notes /
    // Call recordings / Links, each with a count.
    var filter by remember { mutableStateOf(AttachmentFilter.ALL) }
    val visible = remember(attachments, filter) {
        filterAttachments(attachments, filter)
    }

    // Date-wise timeline: group by day, newest day first.
    val grouped = remember(visible) {
        visible.groupBy { DateFormat.dayKey(it.createdAt) }
            .toSortedMap(compareByDescending { it })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lafda details") },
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
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Lafda")
                    }
                    IconButton(onClick = { showDeleteLafda = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete Lafda")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val current = lafda
                if (current != null) {
                    Column {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = DateFormat.day(current.date),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = current.status.name.lowercase()
                                    .replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (current.summary.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = current.summary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        val tagList = Tags.parse(current.tags)
                        if (tagList.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = tagList.joinToString("  ") { "#$it" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item {
                Column {
                    Text(
                        text = "People involved",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    if (profiles.isEmpty()) {
                        Text(
                            text = "No one linked yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(profiles, key = { it.id }) { profile ->
                                AssistChip(
                                    onClick = { onProfileClick(profile.id) },
                                    label = {
                                        Text(
                                            profile.nickname.ifBlank { profile.name }
                                        )
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = { showPeopleDialog = true }) {
                        Text("Link people")
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AttachmentFilter.entries.toList(), key = { it.name }) { entry ->
                        val count = countFor(attachments, entry)
                        FilterChip(
                            selected = filter == entry,
                            onClick = { filter = entry },
                            label = { Text("${entry.label} ($count)") }
                        )
                    }
                }
            }

            if (visible.isEmpty()) {
                item {
                    Text(
                        text = if (attachments.isEmpty()) {
                            "Nothing attached yet."
                        } else {
                            "No ${filter.label.lowercase()} in this Lafda."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            grouped.forEach { (_, dayAttachments) ->
                item {
                    Text(
                        text = DateFormat.day(dayAttachments.first().createdAt),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(dayAttachments, key = { it.id }) { attachment ->
                    AttachmentItem(
                        attachment = attachment,
                        onDelete = { pendingDeleteAttachment = attachment }
                    )
                }
            }

            item {
                Box {
                    Button(onClick = { showAddMenu = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text("Add attachment")
                    }
                    DropdownMenu(
                        expanded = showAddMenu,
                        onDismissRequest = { showAddMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Screenshot / photo") },
                            leadingIcon = { Icon(Icons.Filled.Photo, contentDescription = null) },
                            onClick = {
                                showAddMenu = false
                                photoPicker.launch("image/*")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Video") },
                            leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                            onClick = {
                                showAddMenu = false
                                videoPicker.launch("video/*")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Import audio") },
                            leadingIcon = { Icon(Icons.Filled.AudioFile, contentDescription = null) },
                            onClick = {
                                showAddMenu = false
                                audioPicker.launch("audio/*")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Record via mic (speakerphone)") },
                            leadingIcon = { Icon(Icons.Filled.Mic, contentDescription = null) },
                            onClick = {
                                showAddMenu = false
                                micRequested = true
                                if (!consentAccepted) showConsent = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Link") },
                            leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                            onClick = {
                                showAddMenu = false
                                showLinkDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Note") },
                            leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
                            onClick = {
                                showAddMenu = false
                                showNoteDialog = true
                            }
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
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
            snackbarHostState.showSnackbar(text)
            exportViewModel.consumeMessage()
        }
    }

    if (showConsent) {
        RecordingConsentDialog(
            onAccept = {
                consent.accept()
                consentAccepted = true
                showConsent = false
            },
            onDecline = {
                micRequested = false
                showConsent = false
            }
        )
    }

    // When a recording finishes, the service leaves the finished file in
    // RecordingState. Save it once (guarded by lastSavedRecording) so the
    // timeline gets the attachment without the user hunting for it.
    var lastSavedRecording by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(recording.active, recording.file) {
        val finished = recording.file
        if (!recording.active && finished != null && lastSavedRecording != finished.absolutePath) {
            lastSavedRecording = finished.absolutePath
            viewModel.addRecordedAudio(finished)
            RecordingState.clear()
        }
    }

    // Only one place starts a recording: consent must exist, then the
    // microphone permission is requested, then the service starts.
    LaunchedEffect(micRequested, consentAccepted, showConsent) {
        if (micRequested && consentAccepted && !showConsent) {
            micRequested = false
            notificationPermission.launch("android.permission.POST_NOTIFICATIONS")
            recordPermission.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }

    if (recording.active) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Recording via mic") },
            text = {
                Column {
                    Text("Elapsed: ${AudioMeta.format(recording.elapsedMs)}")
                    RecordingWarningBanner()
                    Text(
                        "Speakerphone capture only. Quality is not guaranteed and " +
                            "call audio itself is not captured.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    context.startForegroundServiceCompat(
                        MicRecordingService.stopIntent(context)
                    )
                }) { Text("Stop & save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    context.startForegroundServiceCompat(
                        MicRecordingService.cancelIntent(context)
                    )
                }) { Text("Discard") }
            }
        )
    }

    if (showLinkDialog) {
        LinkDialog(
            onDismiss = { showLinkDialog = false },
            onAdd = { url, caption ->
                viewModel.addLink(url, caption)
                showLinkDialog = false
            }
        )
    }

    if (showNoteDialog) {
        NoteDialog(
            onDismiss = { showNoteDialog = false },
            onAdd = { text ->
                viewModel.addNote(text)
                showNoteDialog = false
            }
        )
    }

    if (showPeopleDialog) {
        PeopleLinkDialog(
            allProfiles = allProfiles.map { it.id to (it.nickname.ifBlank { it.name }) },
            initiallyLinked = profiles.map { it.id }.toSet(),
            onDismiss = { showPeopleDialog = false },
            onSave = { ids ->
                viewModel.setLinkedProfiles(ids)
                showPeopleDialog = false
            }
        )
    }

    if (showDeleteLafda) {
        AlertDialog(
            onDismissRequest = { showDeleteLafda = false },
            title = { Text("Delete this Lafda?") },
            text = { Text("Its attachments and links will be deleted too.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteLafda = false
                    viewModel.deleteLafda()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteLafda = false }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteAttachment?.let { attachment ->
        AlertDialog(
            onDismissRequest = { pendingDeleteAttachment = null },
            title = { Text("Delete attachment?") },
            text = { Text("The stored file will be deleted from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAttachment(attachment)
                    pendingDeleteAttachment = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAttachment = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LinkDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var url by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add link") },
        text = {
            Column {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Caption (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(url, caption) },
                enabled = url.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NoteDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add note") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Note") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onAdd(text) },
                enabled = text.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PeopleLinkDialog(
    allProfiles: List<Pair<Long, String>>,
    initiallyLinked: Set<Long>,
    onDismiss: () -> Unit,
    onSave: (List<Long>) -> Unit
) {
    var selected by remember(initiallyLinked) { mutableStateOf(initiallyLinked) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link people") },
        text = {
            if (allProfiles.isEmpty()) {
                Text("No profiles yet. Create one from the Profiles screen.")
            } else {
                Column {
                    allProfiles.forEach { (id, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected.contains(id),
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + id else selected - id
                                }
                            )
                            Text(text = label)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selected.toList()) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
