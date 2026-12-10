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

package io.github.avinashverse6.lafdadrive.ui.share

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.local.entity.LafdaStatus
import io.github.avinashverse6.lafdadrive.data.repository.AddResult
import io.github.avinashverse6.lafdadrive.data.repository.AttachmentRepository
import io.github.avinashverse6.lafdadrive.data.repository.LafdaRepository
import io.github.avinashverse6.lafdadrive.data.storage.StorageOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ShareUiState(
    val selectedLafdaId: Long? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val done: Boolean = false
)

/**
 * Handles content shared into the app: copies each URI into private
 * storage, computes its SHA-256, skips duplicates, and attaches the
 * rest to the chosen Lafda. Shared text is stored as a link (if it
 * looks like a URL) or as a note.
 */
@HiltViewModel
class ShareViewModel @Inject constructor(
    private val lafdaRepository: LafdaRepository,
    private val attachmentRepository: AttachmentRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val lafdass: StateFlow<List<Lafda>> = lafdaRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(ShareUiState())
    val uiState: StateFlow<ShareUiState> = _uiState.asStateFlow()

    fun onSelectLafda(id: Long) {
        _uiState.value = _uiState.value.copy(selectedLafdaId = id)
    }

    fun createAndAttach(title: String, uris: List<Uri>, sharedText: String?) {
        val trimmed = title.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val id = lafdaRepository.create(
                Lafda(
                    title = trimmed,
                    date = System.currentTimeMillis(),
                    status = LafdaStatus.ONGOING
                )
            )
            _uiState.value = _uiState.value.copy(selectedLafdaId = id)
            attach(id, uris, sharedText)
        }
    }

    fun attachSelected(uris: List<Uri>, sharedText: String?) {
        val id = _uiState.value.selectedLafdaId ?: return
        attach(id, uris, sharedText)
    }

    /** Original file name reported by the sharing app, if any. */
    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()

    private fun attach(lafdaId: Long, uris: List<Uri>, sharedText: String?) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true)
            var added = 0
            var duplicates = 0
            // The owner needs the title for the folder name; fall back to
            // the id-prefixed folder if the record vanished meanwhile.
            val title = lafdass.value.firstOrNull { it.id == lafdaId }?.title.orEmpty()
            val owner = StorageOwner.Lafda(lafdaId, title)
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    val mimeType = context.contentResolver.getType(uri)
                    val name = queryDisplayName(uri)
                    // addFromUri routes by MIME type, so shared audio
                    // (e.g. a WhatsApp voice note) becomes an audio
                    // attachment instead of a screenshot.
                    when (
                        attachmentRepository.addFromUri(
                            owner = owner,
                            uri = uri,
                            mimeType = mimeType,
                            displayName = name
                        )
                    ) {
                        is AddResult.Added -> added++
                        AddResult.Duplicate -> duplicates++
                    }
                }
                val text = sharedText?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    if (text.startsWith("http://") || text.startsWith("https://")) {
                        attachmentRepository.addLink(owner, text)
                    } else {
                        attachmentRepository.addNote(owner, text)
                    }
                    added++
                }
            }
            val summary = buildString {
                append("Added $added item${if (added == 1) "" else "s"}")
                if (duplicates > 0) append(", skipped $duplicates duplicate${if (duplicates == 1) "" else "s"}")
            }
            _uiState.value = _uiState.value.copy(
                busy = false,
                message = summary,
                done = true
            )
        }
    }
}
