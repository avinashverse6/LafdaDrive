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
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.avinashverse6.lafdadrive.data.local.entity.Attachment
import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType
import io.github.avinashverse6.lafdadrive.util.Hashing
import java.io.File
import java.io.FileInputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Per-record folder layout inside app-private storage.
 *
 * ```
 * files/lafdas/<lafdaId>_<safe-title>/{screenshots,videos,voice_notes,call_recordings,links}
 * files/profiles/<profileId>_<safe-name>/{...same...}
 * ```
 *
 * Every folder is created on first use. All writes are confined to
 * [StoragePaths.LAFDAS_ROOT] and [StoragePaths.PROFILES_ROOT]; the
 * relative paths are checked for traversal before being joined.
 */
@Singleton
class AttachmentStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun filesRoot(): File = context.filesDir

    /**
     * Profile photos are a single avatar per person, not part of the
     * attachment tree, so they keep their own flat folder.
     */
    fun photosDir(): File = File(context.filesDir, "photos").apply { mkdirs() }

    /** Copies [uri] into [dir] under a random name; returns the new file. */
    fun copyUriTo(dir: File, uri: Uri, extension: String): File {
        val file = File(dir, "${UUID.randomUUID()}.$extension")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Could not open content: $uri")
        return file
    }

    // --- folder resolution -------------------------------------------------

    /** `files/lafdas` and `files/profiles`. */
    fun rootFor(owner: StorageOwner): File =
        File(filesRoot(), StoragePaths.rootFor(owner))

    /**
     * The owner's folder, creating it if needed.
     *
     * If the user renamed the record, an existing folder for the same id
     * is reused and renamed in place: the id prefix guarantees we only
     * ever touch folders belonging to this record.
     */
    fun ownerFolder(owner: StorageOwner, create: Boolean = true): File {
        val root = rootFor(owner)
        val wanted = File(root, StoragePaths.ownerFolderName(owner))
        val existing = root.listFiles()?.firstOrNull {
            it.isDirectory && StoragePaths.folderBelongsTo(it.name, owner.id)
        }
        // Never rename here: stored absolute paths point into the existing
        // folder. Renames are handled explicitly by [renameOwnerFolder],
        // which also rewrites those paths.
        return when {
            existing != null -> existing
            create -> wanted.apply { mkdirs() }
            else -> wanted
        }
    }

    /**
     * Renames the owner's folder after its title or name changed, so the
     * cosmetic part of the folder name keeps up.
     *
     * Returns the old and new absolute folder paths so the caller can
     * rewrite stored attachment paths, or `null` when nothing moved
     * (no folder yet, same folder, or the rename failed and the folder was
     * left where it was).
     */
    fun renameOwnerFolder(oldOwner: StorageOwner, newOwner: StorageOwner): Pair<String, String>? {
        if (oldOwner.id != newOwner.id) return null
        val root = rootFor(newOwner)
        val existing = root.listFiles()?.firstOrNull {
            it.isDirectory && StoragePaths.folderBelongsTo(it.name, oldOwner.id)
        } ?: return null
        val wanted = File(root, StoragePaths.ownerFolderName(newOwner))
        if (existing.name == wanted.name) return null
        val renamed = runCatching { existing.renameTo(wanted) }.getOrDefault(false)
        return if (renamed) existing.absolutePath to wanted.absolutePath else null
    }

    /** The type sub-folder for [type], creating it if needed. */
    fun folderFor(owner: StorageOwner, type: AttachmentType): File? {
        val sub = AttachmentFolders.forType(type) ?: return null
        val dir = File(ownerFolder(owner), sub)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Absolute path of every type folder for an owner (for the folder view). */
    fun typeFolders(owner: StorageOwner): List<Pair<String, File>> {
        val ownerDir = ownerFolder(owner, create = false)
        return AttachmentFolders.ALL.map { sub -> sub to File(ownerDir, sub) }
    }

    // --- writing -----------------------------------------------------------

    /**
     * Streams [uri] into the correct type folder and returns the new file
     * together with its SHA-256 digest.
     */
    fun copyUri(owner: StorageOwner, type: AttachmentType, uri: Uri, extension: String): Pair<File, String> {
        val dir = folderFor(owner, type) ?: error("Type $type has no folder")
        val file = File(dir, "${UUID.randomUUID()}.$extension")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Could not open content: $uri")
        return file to sha256Of(file)
    }

    /**
     * Moves an existing app-private file into the owner's type folder.
     * Used by the mic recorder, whose file is created before the owner
     * is known.
     */
    fun adoptFile(owner: StorageOwner, type: AttachmentType, source: File): File {
        val dir = folderFor(owner, type) ?: error("Type $type has no folder")
        val target = File(dir, source.name)
        if (source.absolutePath == target.absolutePath) return source
        if (target.exists()) target.delete()
        val moved = runCatching { source.renameTo(target) }.getOrDefault(false)
        if (moved) return target
        // Different volume or a locked file: fall back to a copy.
        source.copyTo(target, overwrite = true)
        runCatching { source.delete() }
        return target
    }

    /**
     * Writes (or rewrites) the .txt mirror of a LINK attachment so that
     * exports contain the URL. Links remain canonical in the database.
     */
    fun writeLinkFile(owner: StorageOwner, attachment: Attachment): File? {
        if (attachment.type != AttachmentType.LINK) return null
        val dir = folderFor(owner, AttachmentType.LINK) ?: return null
        val file = File(dir, LinkFileContent.fileName(attachment))
        val rendered = LinkFileContent.render(attachment)
        val existing = runCatching { file.readText() }.getOrNull()
        if (LinkFileContent.isRewriteNeeded(existing, rendered)) {
            file.writeText(rendered)
        }
        return file
    }

    fun sha256Of(file: File): String =
        FileInputStream(file).use { Hashing.sha256Hex(it) }

    fun delete(filePath: String?) {
        if (!filePath.isNullOrBlank()) {
            runCatching { File(filePath).delete() }
        }
    }

    /** Removes a record's whole folder tree (used when deleting a record). */
    fun deleteOwnerFolder(owner: StorageOwner) {
        val root = rootFor(owner)
        root.listFiles()
            ?.filter { it.isDirectory && StoragePaths.folderBelongsTo(it.name, owner.id) }
            ?.forEach { runCatching { it.deleteRecursively() } }
    }

    /** Deletes the folder if it has no files left in any sub-folder. */
    fun pruneOwnerFolderIfEmpty(owner: StorageOwner) {
        val dir = ownerFolder(owner, create = false)
        if (!dir.exists()) return
        val hasFiles = dir.walkTopDown().any { it.isFile }
        if (!hasFiles) runCatching { dir.deleteRecursively() }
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

    fun isAudio(mimeType: String?): Boolean = mimeType?.startsWith("audio/") == true
}
