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

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.avinashverse6.lafdadrive.data.storage.AttachmentStorage
import io.github.avinashverse6.lafdadrive.data.local.entity.Profile
import io.github.avinashverse6.lafdadrive.data.repository.ProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ProfileEditUiState(
    val name: String = "",
    val nickname: String = "",
    val socialLink: String = "",
    val notes: String = "",
    val photoPath: String? = null,
    val loaded: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null
)

/** Add/Edit form state for a Profile. [profileId] is null for "new". */
@HiltViewModel
class ProfileEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val profileRepository: ProfileRepository,
    private val storage: AttachmentStorage,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val profileId: Long? = savedStateHandle.get<Long>("id")?.takeIf { it > 0 }

    private val _uiState = MutableStateFlow(ProfileEditUiState())
    val uiState: StateFlow<ProfileEditUiState> = _uiState.asStateFlow()

    init {
        val id = profileId
        if (id == null) {
            _uiState.value = _uiState.value.copy(loaded = true)
        } else {
            viewModelScope.launch {
                val existing = profileRepository.getById(id)
                if (existing != null) {
                    _uiState.value = ProfileEditUiState(
                        name = existing.name,
                        nickname = existing.nickname,
                        socialLink = existing.socialLink,
                        notes = existing.notes,
                        photoPath = existing.photoPath,
                        loaded = true
                    )
                } else {
                    _uiState.value = _uiState.value.copy(loaded = true, error = "Profile not found")
                }
            }
        }
    }

    fun onNameChange(value: String) {
        _uiState.value = _uiState.value.copy(name = value, error = null)
    }

    fun onNicknameChange(value: String) {
        _uiState.value = _uiState.value.copy(nickname = value)
    }

    fun onSocialLinkChange(value: String) {
        _uiState.value = _uiState.value.copy(socialLink = value)
    }

    fun onNotesChange(value: String) {
        _uiState.value = _uiState.value.copy(notes = value)
    }

    /** Copies the picked photo into private storage and previews it. */
    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val mimeType = context.contentResolver.getType(uri)
                storage.copyUriTo(
                    dir = storage.photosDir(),
                    uri = uri,
                    extension = storage.extensionForMime(mimeType)
                )
            }
            val oldPath = _uiState.value.photoPath
            if (oldPath != null && oldPath != file.absolutePath) {
                withContext(Dispatchers.IO) { storage.delete(oldPath) }
            }
            _uiState.value = _uiState.value.copy(photoPath = file.absolutePath)
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.name.isBlank()) {
            _uiState.value = state.copy(error = "Name is required")
            return
        }
        viewModelScope.launch {
            val profile = Profile(
                id = profileId ?: 0,
                name = state.name.trim(),
                nickname = state.nickname.trim(),
                socialLink = state.socialLink.trim(),
                photoPath = state.photoPath,
                notes = state.notes.trim()
            )
            if (profileId == null) {
                profileRepository.create(profile)
            } else {
                profileRepository.update(profile)
            }
            _uiState.value = _uiState.value.copy(saved = true)
        }
    }
}
