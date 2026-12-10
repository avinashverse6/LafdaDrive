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

package io.github.avinashverse6.lafdadrive.ui.export

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.avinashverse6.lafdadrive.data.storage.ExportSummary
import io.github.avinashverse6.lafdadrive.data.storage.FolderExporter
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ExportUiState(
    val running: Boolean = false,
    val summary: ExportSummary? = null,
    val message: String? = null
)

/**
 * Drives the "Export" flow: confirm, pick a destination folder with the
 * Storage Access Framework, then copy the same folder structure there.
 */
@HiltViewModel
class ExportViewModel @Inject constructor(
    private val exporter: FolderExporter
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    fun consumeMessage() {
        _uiState.value = _uiState.value.copy(message = null, summary = null)
    }

    /** Copies everything into [destinationUri], chosen by the user. */
    fun exportTo(destinationUri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(running = true, message = null, summary = null)
            val summary = exporter.exportAll(destinationUri)
            val message = buildString {
                append("Exported ${summary.filesCopied} file")
                if (summary.filesCopied != 1) append("s")
                append(" into ${summary.foldersCreated} folders.")
                if (summary.failures.isNotEmpty()) {
                    append(" ${summary.failures.size} could not be copied.")
                }
            }
            _uiState.value = ExportUiState(
                running = false,
                summary = summary,
                message = message
            )
        }
    }
}
