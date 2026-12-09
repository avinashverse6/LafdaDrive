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

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.local.entity.LafdaStatus
import io.github.avinashverse6.lafdadrive.data.local.entity.Profile
import io.github.avinashverse6.lafdadrive.data.repository.LafdaRepository
import io.github.avinashverse6.lafdadrive.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LafdaEditUiState(
    val title: String = "",
    val date: Long = System.currentTimeMillis(),
    val status: LafdaStatus = LafdaStatus.ONGOING,
    val summary: String = "",
    val tags: String = "",
    val selectedProfileIds: Set<Long> = emptySet(),
    val loaded: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null
)

/** Add/Edit form state. [lafdaId] is null for "new". */
@HiltViewModel
class LafdaEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val lafdaRepository: LafdaRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    val lafdaId: Long? = savedStateHandle.get<Long>("id")?.takeIf { it > 0 }

    private val _uiState = MutableStateFlow(LafdaEditUiState())
    val uiState: StateFlow<LafdaEditUiState> = _uiState.asStateFlow()

    val allProfiles: StateFlow<List<Profile>> = profileRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        val id = lafdaId
        if (id == null) {
            _uiState.value = _uiState.value.copy(loaded = true)
        } else {
            viewModelScope.launch {
                val existing = lafdaRepository.getById(id)
                val linked = lafdaRepository.observeProfilesForLafda(id).first()
                if (existing != null) {
                    _uiState.value = LafdaEditUiState(
                        title = existing.title,
                        date = existing.date,
                        status = existing.status,
                        summary = existing.summary,
                        tags = existing.tags,
                        selectedProfileIds = linked.map { it.id }.toSet(),
                        loaded = true
                    )
                } else {
                    _uiState.value = _uiState.value.copy(loaded = true, error = "Lafda not found")
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        _uiState.value = _uiState.value.copy(title = value, error = null)
    }

    fun onDateChange(epochMillis: Long) {
        _uiState.value = _uiState.value.copy(date = epochMillis)
    }

    fun onStatusChange(status: LafdaStatus) {
        _uiState.value = _uiState.value.copy(status = status)
    }

    fun onSummaryChange(value: String) {
        _uiState.value = _uiState.value.copy(summary = value)
    }

    fun onTagsChange(value: String) {
        _uiState.value = _uiState.value.copy(tags = value)
    }

    fun onToggleProfile(profileId: Long) {
        val current = _uiState.value.selectedProfileIds
        val updated = if (current.contains(profileId)) current - profileId else current + profileId
        _uiState.value = _uiState.value.copy(selectedProfileIds = updated)
    }

    fun save() {
        val state = _uiState.value
        if (state.title.isBlank()) {
            _uiState.value = state.copy(error = "Title is required")
            return
        }
        viewModelScope.launch {
            val lafda = Lafda(
                id = lafdaId ?: 0,
                title = state.title.trim(),
                date = state.date,
                status = state.status,
                summary = state.summary.trim(),
                tags = state.tags
            )
            val profileIds = state.selectedProfileIds.toList()
            if (lafdaId == null) {
                lafdaRepository.create(lafda, profileIds)
            } else {
                lafdaRepository.update(lafda, profileIds)
            }
            _uiState.value = _uiState.value.copy(saved = true)
        }
    }
}
