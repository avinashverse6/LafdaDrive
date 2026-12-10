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

import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType

/**
 * Which record owns a set of attachment folders: a Lafda or a Profile.
 *
 * The id is the only thing used to *identify* a folder; the title is
 * purely cosmetic and may change at any time without moving files.
 */
sealed interface StorageOwner {
    val id: Long
    val title: String

    data class Lafda(override val id: Long, override val title: String) : StorageOwner
    data class Profile(override val id: Long, override val title: String) : StorageOwner
}

/** The sub-folder each attachment type is filed under. */
object AttachmentFolders {
    const val SCREENSHOTS = "screenshots"
    const val VIDEOS = "videos"
    const val VOICE_NOTES = "voice_notes"
    const val CALL_RECORDINGS = "call_recordings"
    const val LINKS = "links"

    /** Every sub-folder, in the order folder views list them. */
    val ALL = listOf(SCREENSHOTS, VIDEOS, VOICE_NOTES, CALL_RECORDINGS, LINKS)

    /**
     * Folder for [type]. NOTE has no folder (notes live only in the
     * database), so it returns null.
     */
    fun forType(type: AttachmentType): String? = when (type) {
        AttachmentType.SCREENSHOT -> SCREENSHOTS
        AttachmentType.VIDEO -> VIDEOS
        AttachmentType.VOICE -> VOICE_NOTES
        AttachmentType.CALL_RECORDING -> CALL_RECORDINGS
        AttachmentType.LINK -> LINKS
        AttachmentType.NOTE -> null
    }
}

/**
 * Names and relative paths inside app-private storage.
 *
 * All of this is pure Kotlin over plain strings so it can be unit
 * tested on the JVM, including the path-traversal cases.
 */
object StoragePaths {

    const val LAFDAS_ROOT = "lafdas"
    const val PROFILES_ROOT = "profiles"

    /** Longest cosmetic part of a folder name, in characters. */
    private const val MAX_TITLE_LENGTH = 40

    /**
     * Turns arbitrary user text into a safe single path segment.
     *
     * Everything outside `[a-z0-9-_]` collapses to a single dash, which
     * removes `/`, `\`, `..`, colons, NUL and anything else that could
     * escape the intended directory or upset a filesystem.
     */
    fun safeSegment(raw: String?, fallback: String = "untitled"): String {
        val lowered = (raw ?: "").lowercase()
        val builder = StringBuilder(lowered.length)
        var lastWasDash = false
        for (char in lowered) {
            val keep = char in 'a'..'z' || char in '0'..'9' || char == '_'
            if (keep) {
                builder.append(char)
                lastWasDash = false
            } else if (!lastWasDash) {
                builder.append('-')
                lastWasDash = true
            }
        }
        val cleaned = builder.toString().trim('-').take(MAX_TITLE_LENGTH).trim('-')
        return cleaned.ifEmpty { fallback }
    }

    /** Root folder name for an owner: "lafdas" or "profiles". */
    fun rootFor(owner: StorageOwner): String = when (owner) {
        is StorageOwner.Lafda -> LAFDAS_ROOT
        is StorageOwner.Profile -> PROFILES_ROOT
    }

    /**
     * Folder name for an owner, e.g. `12_office-drama`.
     * The id prefix makes the name unique; the title is decoration.
     */
    fun ownerFolderName(owner: StorageOwner): String {
        val fallback = when (owner) {
            is StorageOwner.Lafda -> "lafda"
            is StorageOwner.Profile -> "profile"
        }
        return "${owner.id}_${safeSegment(owner.title, fallback)}"
    }

    /** `lafdas/12_office-drama/screenshots` (relative, '/'-separated). */
    fun relativeFolder(owner: StorageOwner, type: AttachmentType): String? {
        val sub = AttachmentFolders.forType(type) ?: return null
        return "${rootFor(owner)}/${ownerFolderName(owner)}/$sub"
    }

    /** True when the directory name belongs to [ownerId] (prefix `"<id>_"`). */
    fun folderBelongsTo(dirName: String, ownerId: Long): Boolean =
        dirName.startsWith("${ownerId}_")

    /**
     * Rejects anything that could escape the storage root once joined
     * with it. Used as a belt-and-braces check before writing.
     */
    fun isContainedInRoot(relativePath: String): Boolean {
        if (relativePath.isBlank()) return false
        if (relativePath.startsWith("/") || relativePath.startsWith("\\")) return false
        val segments = relativePath.split('/', '\\')
        return segments.none { it.isEmpty() || it == "." || it == ".." }
    }
}
