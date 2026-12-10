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

package io.github.avinashverse6.lafdadrive.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remembers the one folder the user picked, via the Storage Access
 * Framework, as the source of call recordings.
 *
 * The tree URI is stored together with the persistable read permission
 * granted by the system picker, so it survives reboots and app restarts
 * without ever asking for READ_PHONE_STATE, the call log, or any
 * Accessibility service. We only ever read files from this one folder.
 */
@Singleton
class AudioSourceStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** The folder the user granted, or null when nothing was picked yet. */
    fun folderUri(): Uri? =
        prefs.getString(KEY_FOLDER_URI, null)?.let { runCatching { Uri.parse(it) }.getOrNull() }

    /** Human-readable label of the chosen folder, shown in the UI. */
    fun folderLabel(): String? = prefs.getString(KEY_FOLDER_LABEL, null)

    fun hasFolder(): Boolean = folderUri() != null

    /**
     * Persists [uri] and the system's read grant. [takeFlags] should come
     * from the intent flags returned by ACTION_OPEN_DOCUMENT_TREE.
     */
    fun save(uri: Uri, takeFlags: Int, label: String?) {
        val resolver = context.contentResolver
        val readFlags = takeFlags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        runCatching {
            resolver.takePersistableUriPermission(uri, readFlags)
        }
        prefs.edit()
            .putString(KEY_FOLDER_URI, uri.toString())
            .putString(KEY_FOLDER_LABEL, label)
            .apply()
    }

    /** Forgets the folder and releases the persisted permission. */
    fun clear() {
        folderUri()?.let { uri ->
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        prefs.edit()
            .remove(KEY_FOLDER_URI)
            .remove(KEY_FOLDER_LABEL)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "lafdadrive_audio_source"
        const val KEY_FOLDER_URI = "folder_uri"
        const val KEY_FOLDER_LABEL = "folder_label"
    }
}
