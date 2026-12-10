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

package io.github.avinashverse6.lafdadrive.data.storage

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.avinashverse6.lafdadrive.util.Hashing
import java.io.File
import java.io.FileInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What an export actually wrote. */
data class ExportSummary(
    val filesCopied: Int,
    val foldersCreated: Int,
    val failures: List<String>
) {
    val success: Boolean get() = failures.isEmpty()
}

/**
 * Copies the app's per-record folder structure to a destination the user
 * picks with the Storage Access Framework.
 *
 * Exported files leave app-private storage, so they are no longer
 * protected by the app lock - the UI confirms before calling this.
 */
@Singleton
class FolderExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storage: AttachmentStorage
) {

    /**
     * Mirrors `files/lafdas` and `files/profiles` into [destinationUri],
     * creating the same folder names and type sub-folders. Existing files
     * with the same name are overwritten.
     */
    suspend fun exportAll(destinationUri: Uri): ExportSummary = withContext(Dispatchers.IO) {
        val destination = DocumentFile.fromTreeUri(context, destinationUri)
            ?: return@withContext ExportSummary(0, 0, listOf("Destination is not accessible"))

        var copied = 0
        var folders = 0
        val failures = mutableListOf<String>()

        val roots = listOf(StoragePaths.LAFDAS_ROOT, StoragePaths.PROFILES_ROOT)
        for (rootName in roots) {
            val sourceRoot = File(storage.filesRoot(), rootName)
            if (!sourceRoot.isDirectory) continue

            val destinationRoot = destination.findFile(rootName)
                ?: destination.createDirectory(rootName)
            if (destinationRoot == null) {
                failures += "Could not create $rootName/ at the destination"
                return@withContext ExportSummary(copied, folders, failures)
            }
            folders++

            val ownerDirs = sourceRoot.listFiles()?.filter { it.isDirectory }.orEmpty()
            for (ownerDir in ownerDirs) {
                val destinationOwner = destinationRoot.findFile(ownerDir.name)
                    ?: destinationRoot.createDirectory(ownerDir.name)
                if (destinationOwner == null) {
                    failures += "Could not create ${rootName}/${ownerDir.name}"
                    continue
                }
                folders++

                // Type sub-folders, so an empty folder still appears in the
                // export and the structure is predictable.
                val sourceSubDirs = ownerDir.listFiles()?.filter { it.isDirectory }.orEmpty()
                for (subDir in sourceSubDirs) {
                    val destinationSub = destinationOwner.findFile(subDir.name)
                        ?: destinationOwner.createDirectory(subDir.name)
                    if (destinationSub == null) {
                        failures += "Could not create ${ownerDir.name}/${subDir.name}"
                        continue
                    }
                    folders++

                    val files = subDir.listFiles()?.filter { it.isFile }.orEmpty()
                    for (source in files) {
                        val written = writeFile(destinationSub, source)
                        if (written) {
                            copied++
                        } else {
                            failures += "${ownerDir.name}/${subDir.name}/${source.name}"
                        }
                    }
                }
            }
        }

        ExportSummary(filesCopied = copied, foldersCreated = folders, failures = failures)
    }

    /** Creates/replaces [source] inside [parent]; returns true on success. */
    private fun writeFile(parent: DocumentFile, source: File): Boolean = runCatching {
        val existing = parent.findFile(source.name)
        if (existing != null && !existing.delete()) return false
        val created = parent.createFile(guessMime(source.name), source.name) ?: return false
        context.contentResolver.openOutputStream(created.uri)?.use { output ->
            FileInputStream(source).use { input -> input.copyTo(output) }
        } ?: return false
        // Verify what we wrote, so a silently truncated export is caught.
        val written = verify(created.uri, source)
        if (!written) {
            runCatching { created.delete() }
        }
        written
    }.getOrDefault(false)

    /** Re-reads the exported file and compares SHA-256 with the source. */
    private fun verify(uri: Uri, source: File): Boolean = runCatching {
        val exported = context.contentResolver.openInputStream(uri)?.use {
            Hashing.sha256Hex(it)
        }
        val original = FileInputStream(source).use { Hashing.sha256Hex(it) }
        exported != null && exported == original
    }.getOrDefault(false)

    private fun guessMime(name: String): String = when (name.substringAfterLast('.', "")) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "m4a" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        "ogg" -> "audio/ogg"
        "wav" -> "audio/x-wav"
        "amr" -> "audio/amr"
        "3gp" -> "audio/3gpp"
        "flac" -> "audio/flac"
        "txt" -> "text/plain"
        else -> "application/octet-stream"
    }
}
