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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.repository.LafdaRepository
import io.github.avinashverse6.lafdadrive.util.Tags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Lafda list with text search and tag filtering. Filtering happens in
 * memory over the Room flow - fine for a personal, on-device dataset.
 */
@HiltViewModel
class LafdaListViewModel @Inject constructor(
    repository: LafdaRepository
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val selectedTag = MutableStateFlow<String?>(null)

    val lafdass: StateFlow<List<Lafda>> = combine(
        repository.observeAll(),
        query,
        selectedTag
    ) { list, q, tag ->
        list.filter { lafda ->
            val matchesQuery = q.isBlank() ||
                lafda.title.contains(q, ignoreCase = true) ||
                lafda.summary.contains(q, ignoreCase = true) ||
                lafda.tags.contains(q, ignoreCase = true)
            val matchesTag = tag == null || Tags.parse(lafda.tags).contains(tag)
            matchesQuery && matchesTag
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tags: StateFlow<List<String>> = repository.observeAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTag: StateFlow<String?> = selectedTag

    val searchQuery: StateFlow<String> = query

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onTagSelected(tag: String?) {
        selectedTag.value = tag
    }
}
