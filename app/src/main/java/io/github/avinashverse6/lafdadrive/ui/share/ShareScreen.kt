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

import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.avinashverse6.lafdadrive.util.DateFormat

/**
 * Share target UI: pick an existing Lafda (or create one inline) and
 * attach everything that was shared. Files are copied and hashed
 * before this screen closes.
 */
@Composable
fun ShareScreen(
    uris: List<Uri>,
    sharedText: String?,
    onDone: () -> Unit,
    viewModel: ShareViewModel = hiltViewModel()
) {
    val lafdass by viewModel.lafdass.collectAsState()
    val state by viewModel.uiState.collectAsState()
    var newTitle by remember { mutableStateOf("") }

    LaunchedEffect(state.done) {
        if (state.done) onDone()
    }

    val itemCount = uris.size + if (sharedText.isNullOrBlank()) 0 else 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Add to LafdaDrive",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (itemCount == 0) {
                "Nothing was shared."
            } else {
                "$itemCount item${if (itemCount == 1) "" else "s"} shared. Choose a Lafda:"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        if (state.busy) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(lafdass, key = { it.id }) { lafda ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.onSelectLafda(lafda.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.selectedLafdaId == lafda.id,
                            onClick = { viewModel.onSelectLafda(lafda.id) }
                        )
                        Column {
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

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = newTitle,
            onValueChange = { newTitle = it },
            label = { Text("Or create a new Lafda") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.attachSelected(uris, sharedText) },
                enabled = state.selectedLafdaId != null && !state.busy && itemCount > 0
            ) {
                Text("Attach")
            }
            Button(
                onClick = { viewModel.createAndAttach(newTitle, uris, sharedText) },
                enabled = newTitle.isNotBlank() && !state.busy && itemCount > 0
            ) {
                Text("Create & attach")
            }
        }
    }
}
