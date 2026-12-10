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

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.avinashverse6.lafdadrive.data.local.entity.Attachment
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.local.entity.Profile
import io.github.avinashverse6.lafdadrive.data.repository.AddResult
import io.github.avinashverse6.lafdadrive.data.repository.AttachmentRepository
import io.github.avinashverse6.lafdadrive.data.repository.LafdaRepository
import io.github.avinashverse6.lafdadrive.data.repository.ProfileRepository
import io.github.avinashverse6.lafdadrive.data.storage.StorageOwner
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class LafdaDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val lafdaRepository: LafdaRepository,
    private val profileRepository: ProfileRepository,
    private val attachmentRepository: AttachmentRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val lafdaId: Long = savedStateHandle.get<Long>("id") ?: 0L

    val lafda: StateFlow<Lafda?> = lafdaRepository.observeById(lafdaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val attachments: StateFlow<List<Attachment>> =
        attachmentRepository.observeForLafda(lafdaId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profiles: StateFlow<List<Profile>> = lafdaRepository.observeProfilesForLafda(lafdaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProfiles: StateFlow<List<Profile>> = profileRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    fun consumeMessage() {
        _message.value = null
    }

    /** Shows a transient message in the detail screen's snackbar. */
    fun showMessage(text: String) {
        _message.value = text
    }

    /**
     * The owner drives where files are filed; the title is cosmetic and
     * may change without anything moving.
     */
    private fun owner(): StorageOwner =
        StorageOwner.Lafda(lafdaId, lafda.value?.title.orEmpty())

    fun addFromUri(uri: Uri) {
        viewModelScope.launch {
            val mimeType = context.contentResolver.getType(uri)
            when (attachmentRepository.addFromUri(owner(), uri, mimeType)) {
                is AddResult.Added -> _message.value = "Attachment added"
                AddResult.Duplicate -> _message.value = "Duplicate skipped (same SHA-256)"
            }
        }
    }

    fun addLink(url: String, caption: String) {
        viewModelScope.launch {
            attachmentRepository.addLink(owner(), url.trim(), caption.trim())
            _message.value = "Link added"
        }
    }

    fun addNote(text: String) {
        viewModelScope.launch {
            attachmentRepository.addNote(owner(), text.trim())
            _message.value = "Note added"
        }
    }

    /** Saves a mic capture made by MicRecordingService. */
    fun addRecordedAudio(file: File) {
        viewModelScope.launch {
            when (attachmentRepository.addRecordedAudio(owner(), file)) {
                is AddResult.Added -> _message.value = "Mic recording saved"
                AddResult.Duplicate -> _message.value = "Duplicate skipped (same SHA-256)"
            }
        }
    }

    /** Imports an audio file with the system file picker (not a call). */
    fun importAudio(uri: Uri) {
        viewModelScope.launch {
            val mimeType = context.contentResolver.getType(uri)
            when (attachmentRepository.addFromUri(owner(), uri, mimeType)) {
                is AddResult.Added -> _message.value = "Audio imported"
                AddResult.Duplicate -> _message.value = "Duplicate skipped (same SHA-256)"
            }
        }
    }

    fun deleteAttachment(attachment: Attachment) {
        viewModelScope.launch {
            attachmentRepository.delete(attachment)
            _message.value = "Attachment deleted"
        }
    }

    fun deleteLafda() {
        viewModelScope.launch {
            lafdaRepository.getById(lafdaId)?.let { lafdaRepository.delete(it) }
            _deleted.value = true
        }
    }

    /** Replaces the linked-people set with [ids] (links added/removed as needed). */
    fun setLinkedProfiles(ids: List<Long>) {
        viewModelScope.launch {
            val current = profiles.value.map { it.id }.toSet()
            val target = ids.toSet()
            (current - target).forEach { lafdaRepository.unlinkProfile(lafdaId, it) }
            (target - current).forEach { lafdaRepository.linkProfile(lafdaId, it) }
            _message.value = "People updated"
        }
    }
}
