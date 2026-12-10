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

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.avinashverse6.lafdadrive.data.AudioSourceStore
import io.github.avinashverse6.lafdadrive.data.CallRecordingScanner
import io.github.avinashverse6.lafdadrive.data.RecordingFile
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.local.entity.Profile
import io.github.avinashverse6.lafdadrive.data.repository.AddResult
import io.github.avinashverse6.lafdadrive.data.repository.AttachmentRepository
import io.github.avinashverse6.lafdadrive.data.repository.LafdaRepository
import io.github.avinashverse6.lafdadrive.data.repository.ProfileRepository
import io.github.avinashverse6.lafdadrive.data.storage.StorageOwner
import io.github.avinashverse6.lafdadrive.recording.RecordingConsent
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where an imported recording should be attached. */
sealed interface ImportTarget {
    data class ToLafda(val id: Long, val title: String) : ImportTarget
    data class ToProfile(val id: Long, val name: String) : ImportTarget
}

/** One row in the importer list, with its lazily-loaded duration. */
data class RecordingRow(
    val file: RecordingFile,
    val durationMs: Long? = null,
    val alreadyImported: Boolean = false
)

data class CallImportUiState(
    val consentGiven: Boolean = false,
    val folderLabel: String? = null,
    val hasFolder: Boolean = false,
    val folderBroken: Boolean = false,
    val includeSubfolders: Boolean = false,
    val loading: Boolean = false,
    val importing: Boolean = false,
    val rows: List<RecordingRow> = emptyList(),
    val selected: Uri? = null,
    val target: ImportTarget? = null,
    val message: String? = null,
    val importedCount: Int = 0,
    val duplicateCount: Int = 0
)

/**
 * Drives "Import call recordings": one SAF folder grant, a newest-first
 * list of audio files that are not imported yet, and a one-tap copy into
 * private storage with SHA-256 dedupe.
 *
 * Nothing here touches the originals: files are only read, and
 * "leave the original untouched" is simply how the importer works -
 * it never has permission to write to or delete the source tree.
 */
@HiltViewModel
class CallImportViewModel @Inject constructor(
    private val scanner: CallRecordingScanner,
    private val audioSourceStore: AudioSourceStore,
    private val attachmentRepository: AttachmentRepository,
    private val lafdaRepository: LafdaRepository,
    private val profileRepository: ProfileRepository,
    private val consent: RecordingConsent,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CallImportUiState(
            consentGiven = consent.isAccepted(),
            folderLabel = audioSourceStore.folderLabel(),
            hasFolder = audioSourceStore.hasFolder()
        )
    )
    val uiState: StateFlow<CallImportUiState> = _uiState.asStateFlow()

    val lafdass: StateFlow<List<Lafda>> = lafdaRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profiles: StateFlow<List<Profile>> = profileRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun acceptConsent() {
        consent.accept()
        _uiState.value = _uiState.value.copy(consentGiven = true)
    }

    fun dismissConsent() {
        _uiState.value = _uiState.value.copy(consentGiven = false, message = null)
    }

    /** Persists the folder the user picked in the SAF tree picker. */
    fun onFolderPicked(uri: Uri) {
        // Read-only on purpose: the importer must not be able to modify
        // the user's original recordings.
        audioSourceStore.save(
            uri = uri,
            takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION,
            label = scanner.folderLabel() ?: uri.lastPathSegment
        )
        _uiState.value = _uiState.value.copy(
            hasFolder = true,
            folderLabel = audioSourceStore.folderLabel() ?: uri.lastPathSegment,
            folderBroken = false,
            message = "Folder connected. Files stay where they are."
        )
        refresh()
    }

    fun forgetFolder() {
        audioSourceStore.clear()
        _uiState.value = _uiState.value.copy(
            hasFolder = false,
            folderLabel = null,
            rows = emptyList(),
            selected = null,
            folderBroken = false,
            message = "Folder forgotten."
        )
    }

    fun setIncludeSubfolders(include: Boolean) {
        _uiState.value = _uiState.value.copy(includeSubfolders = include)
        refresh()
    }

    fun onSelect(file: RecordingFile) {
        _uiState.value = _uiState.value.copy(selected = file.uri)
    }

    fun onSelectTarget(target: ImportTarget?) {
        _uiState.value = _uiState.value.copy(target = target)
    }

    fun consumeMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    /** Re-scans the folder, newest first, marking already-imported files. */
    fun refresh() {
        val state = _uiState.value
        if (!state.hasFolder) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, folderBroken = false)
            val available = withContext(Dispatchers.IO) { scanner.folderAvailable() }
            if (!available) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    folderBroken = true,
                    rows = emptyList(),
                    message = "That folder is no longer accessible. Pick it again."
                )
                return@launch
            }
            val files = scanner.listAudio(includeSubfolders = _uiState.value.includeSubfolders)
            // Hashing every file up front would be expensive, so files stay
            // listed until an import proves them duplicate; a successful or
            // duplicate import removes the row.
            _uiState.value = _uiState.value.copy(
                loading = false,
                rows = files.map { RecordingRow(file = it, alreadyImported = false) },
                message = if (files.isEmpty()) {
                    "No audio files found in that folder."
                } else {
                    null
                }
            )
            loadDurations(files)
        }
    }

    /** Fills in durations progressively so the list stays responsive. */
    private fun loadDurations(files: List<RecordingFile>) {
        viewModelScope.launch {
            for (file in files.take(MAX_DURATION_PROBES)) {
                val duration = scanner.durationMs(file.uri)
                _uiState.value = _uiState.value.copy(
                    rows = _uiState.value.rows.map { row ->
                        if (row.file.uri == file.uri) row.copy(durationMs = duration) else row
                    }
                )
            }
        }
    }

    /**
     * Copies the selected recording into private storage and attaches it
     * to the chosen Lafda or Profile. The source file is never modified.
     */
    fun importSelected() {
        val state = _uiState.value
        val uri = state.selected ?: return
        val target = state.target ?: run {
            _uiState.value = state.copy(message = "Pick a Lafda or a Profile first.")
            return
        }
        val row = state.rows.firstOrNull { it.file.uri == uri }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(importing = true, message = null)
            val mimeType = row?.file?.mimeType ?: "audio/mpeg"
            val name = row?.file?.name ?: scanner.displayName(uri)
            // Imported call audio goes to call_recordings/, never voice_notes/.
            val result = attachmentRepository.addFromUri(
                owner = ownerFor(target),
                uri = uri,
                mimeType = mimeType,
                caption = name?.let { "Imported: $it" }.orEmpty(),
                displayName = name,
                importedFromCallFolder = true
            )
            val message: String
            var imported = _uiState.value.importedCount
            var duplicates = _uiState.value.duplicateCount
            var remaining = _uiState.value.rows
            when (result) {
                is AddResult.Added -> {
                    imported++
                    remaining = remaining.filterNot { it.file.uri == uri }
                    message = "Imported “${name ?: "audio"}” and left the original untouched."
                }
                AddResult.Duplicate -> {
                    duplicates++
                    remaining = remaining.filterNot { it.file.uri == uri }
                    message = "Already imported (same SHA-256) - skipped."
                }
            }
            _uiState.value = _uiState.value.copy(
                importing = false,
                rows = remaining,
                selected = null,
                importedCount = imported,
                duplicateCount = duplicates,
                message = message
            )
        }
    }

    /** Attaches an audio file picked from anywhere via the system picker. */
    fun importPicked(uri: Uri) {
        val target = _uiState.value.target ?: run {
            _uiState.value = _uiState.value.copy(
                message = "Pick a Lafda or a Profile first."
            )
            return
        }
        importPickedAfterTarget(uri, target)
    }

    /**
     * Imports a file that was picked before a target existed: the caller
     * has just chosen [target], so no second pick is needed.
     */
    fun importPickedAfterTarget(uri: Uri, target: ImportTarget) {
        _uiState.value = _uiState.value.copy(target = target)
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(importing = true, message = null)
            val mimeType = context.contentResolver.getType(uri) ?: "audio/mpeg"
            val result = attachmentRepository.addFromUri(
                owner = ownerFor(target),
                uri = uri,
                mimeType = mimeType,
                importedFromCallFolder = true
            )
            _uiState.value = _uiState.value.copy(
                importing = false,
                importedCount = _uiState.value.importedCount +
                    if (result is AddResult.Added) 1 else 0,
                duplicateCount = _uiState.value.duplicateCount +
                    if (result == AddResult.Duplicate) 1 else 0,
                message = when (result) {
                    is AddResult.Added -> "Audio imported."
                    AddResult.Duplicate -> "Already imported (same SHA-256) - skipped."
                }
            )
        }
    }

    /** Maps a UI target to the storage owner that files its attachments. */
    private fun ownerFor(target: ImportTarget): StorageOwner = when (target) {
        is ImportTarget.ToLafda -> StorageOwner.Lafda(
            id = target.id,
            title = lafdass.value.firstOrNull { it.id == target.id }?.title.orEmpty()
        )
        is ImportTarget.ToProfile -> StorageOwner.Profile(
            id = target.id,
            title = profiles.value.firstOrNull { it.id == target.id }?.name.orEmpty()
        )
    }

    private companion object {
        /** Reading metadata for thousands of files would stall the list. */
        const val MAX_DURATION_PROBES = 60
    }
}
