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
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.avinashverse6.lafdadrive.util.AudioMeta
import io.github.avinashverse6.lafdadrive.util.Hashing
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One audio file discovered in the user's chosen folder. */
data class RecordingFile(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    /** Last-modified time in epoch millis, or 0 when unknown. */
    val modifiedAt: Long,
    val mimeType: String
)

/**
 * Lists audio files inside the folder the user granted once through the
 * Storage Access Framework. Read-only: nothing here writes to, renames
 * or deletes the user's originals.
 */
@Singleton
class CallRecordingScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioSourceStore: AudioSourceStore
) {

    /** True when the granted folder no longer resolves (revoked/unplugged). */
    fun folderAvailable(): Boolean {
        val uri = audioSourceStore.folderUri() ?: return false
        return runCatching { DocumentFile.fromTreeUri(context, uri)?.exists() == true }
            .getOrDefault(false)
    }

    /**
     * Audio files in the chosen folder, newest first. Duration is read
     * separately ([durationMs]) because it costs a metadata pass per
     * file; the importer only asks for visible rows.
     */
    suspend fun listAudio(
        includeSubfolders: Boolean = false
    ): List<RecordingFile> = withContext(Dispatchers.IO) {
        val treeUri = audioSourceStore.folderUri() ?: return@withContext emptyList()
        val root = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            ?: return@withContext emptyList()

        val found = mutableListOf<RecordingFile>()
        collect(root, includeSubfolders, found, depth = 0)
        found.sortedByDescending { it.modifiedAt }
    }

    private fun collect(
        dir: DocumentFile,
        recurse: Boolean,
        out: MutableList<RecordingFile>,
        depth: Int
    ) {
        if (depth > MAX_DEPTH) return
        val children = runCatching { dir.listFiles() }.getOrDefault(emptyArray())
        for (child in children) {
            if (child.isDirectory) {
                if (recurse) collect(child, recurse, out, depth + 1)
                continue
            }
            val mime = child.type ?: guessMime(child.name)
            if (!mime.startsWith("audio/")) continue
            out += RecordingFile(
                uri = child.uri,
                name = child.name ?: "audio",
                sizeBytes = child.length(),
                modifiedAt = child.lastModified(),
                mimeType = mime
            )
        }
    }

    /** SHA-256 of a picked file, computed by streaming it once. */
    suspend fun sha256Of(uri: Uri): String = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                Hashing.sha256Hex(input)
            }.orEmpty()
        }.getOrDefault("")
    }

    /** Reads the audio duration of [uri] without copying the file. */
    suspend fun durationMs(uri: Uri): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** The file name the content provider reports for [uri]. */
    suspend fun displayName(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()
    }

    fun folderLabel(): String? = audioSourceStore.folderLabel()

    private fun guessMime(name: String?): String {
        val extension = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return when (extension) {
            "m4a", "mp4", "aac" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "amr" -> "audio/amr"
            "3gp" -> "audio/3gpp"
            "flac" -> "audio/flac"
            else -> "application/octet-stream"
        }
    }

    private companion object {
        const val MAX_DEPTH = 3
    }
}

/** Formats a modification time for the importer list. */
fun formatRecordingDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Unknown date"
    val formatter = java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
    return java.time.Instant.ofEpochMilli(epochMillis)
        .atZone(java.time.ZoneId.systemDefault())
        .format(formatter)
}

/** "1.2 MB" style label. */
fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = listOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return if (index == 0) {
        "${value.toInt()} ${units[index]}"
    } else {
        String.format(java.util.Locale.US, "%.1f %s", value, units[index])
    }
}

/** Convenience for callers that need a friendly duration string. */
fun recordingDuration(ms: Long): String =
    if (ms > 0) AudioMeta.format(ms) else "—"
