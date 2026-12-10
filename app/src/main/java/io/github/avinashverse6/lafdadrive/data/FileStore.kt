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
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.avinashverse6.lafdadrive.util.Hashing
import java.io.File
import java.io.FileInputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Private on-device file storage. Attachments live in
 * `filesDir/attachments`, profile photos in `filesDir/photos`.
 * Nothing is ever written to shared/public storage.
 */
@Singleton
class FileStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun attachmentsDir(): File = File(context.filesDir, "attachments").apply { mkdirs() }

    fun photosDir(): File = File(context.filesDir, "photos").apply { mkdirs() }

    /** Copies [uri] into [dir] under a random name; returns the file. */
    fun copyUriTo(dir: File, uri: Uri, extension: String): File {
        val file = File(dir, "${UUID.randomUUID()}.$extension")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Could not open shared content: $uri")
        return file
    }

    /** Copies [uri] into the attachments folder and returns (file, sha256). */
    fun copyUriToAttachments(uri: Uri, extension: String): Pair<File, String> {
        val file = copyUriTo(attachmentsDir(), uri, extension)
        val sha = sha256Of(file)
        return file to sha
    }

    fun sha256Of(file: File): String =
        FileInputStream(file).use { Hashing.sha256Hex(it) }

    fun newVoiceFile(): File = File(attachmentsDir(), "${UUID.randomUUID()}.m4a")

    fun delete(filePath: String?) {
        if (!filePath.isNullOrBlank()) {
            runCatching { File(filePath).delete() }
        }
    }

    fun extensionForMime(mimeType: String?): String = when (mimeType) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "video/mp4" -> "mp4"
        "video/webm" -> "webm"
        "video/quicktime" -> "mov"
        // Audio: keep the real container so MediaPlayer can play it back.
        "audio/mp4", "audio/aac", "audio/x-m4a", "audio/m4a" -> "m4a"
        "audio/mpeg", "audio/mp3" -> "mp3"
        "audio/ogg", "audio/opus" -> "ogg"
        "audio/wav", "audio/x-wav", "audio/wave" -> "wav"
        "audio/amr" -> "amr"
        "audio/3gpp" -> "3gp"
        "audio/flac", "audio/x-flac" -> "flac"
        else -> "bin"
    }

    /** True when [mimeType] is audio (used to route shared/picked content). */
    fun isAudio(mimeType: String?): Boolean = mimeType?.startsWith("audio/") == true
}
