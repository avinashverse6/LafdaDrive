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

package io.github.avinashverse6.lafdadrive.data.repository

import android.net.Uri
import io.github.avinashverse6.lafdadrive.data.local.dao.AttachmentDao
import io.github.avinashverse6.lafdadrive.data.local.entity.Attachment
import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType
import io.github.avinashverse6.lafdadrive.data.storage.AttachmentStorage
import io.github.avinashverse6.lafdadrive.data.storage.StorageOwner
import io.github.avinashverse6.lafdadrive.data.storage.lafdaIdOrZero
import io.github.avinashverse6.lafdadrive.data.storage.profileIdOrNull
import io.github.avinashverse6.lafdadrive.util.AudioMeta
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Result of trying to add a file-backed attachment. */
sealed interface AddResult {
    data class Added(val attachment: Attachment) : AddResult

    /** A file with the same SHA-256 is already stored; nothing was added. */
    data object Duplicate : AddResult
}

/**
 * Attachment handling. Every file added here is copied into private
 * storage and hashed with SHA-256; if the hash already exists the copy
 * is discarded and [AddResult.Duplicate] is returned.
 */
@Singleton
class AttachmentRepository @Inject constructor(
    private val attachmentDao: AttachmentDao,
    private val storage: AttachmentStorage
) {

    fun observeForLafda(lafdaId: Long): Flow<List<Attachment>> =
        attachmentDao.observeForLafda(lafdaId)

    /** Audio attached directly to a person (imported call recordings). */
    fun observeForProfile(profileId: Long): Flow<List<Attachment>> =
        attachmentDao.observeForProfile(profileId)

    /** SHA-256 digests already stored, used to hide already-imported audio. */
    suspend fun importedSha256(): Set<String> =
        withContext(Dispatchers.IO) { attachmentDao.allSha256().toSet() }

    /**
     * Adds an image (SCREENSHOT), video (VIDEO) or audio picked/shared via
     * [uri], filed into the owner's type sub-folder.
     *
     * [importedFromCallFolder] routes the audio into `call_recordings/` and
     * marks it [AttachmentType.CALL_RECORDING] rather than a plain voice
     * note.
     */
    suspend fun addFromUri(
        owner: StorageOwner,
        uri: Uri,
        mimeType: String?,
        caption: String = "",
        displayName: String? = null,
        importedFromCallFolder: Boolean = false
    ): AddResult = addFileInternal(
        owner = owner,
        uri = uri,
        mimeType = mimeType,
        type = typeForMime(mimeType, importedFromCallFolder),
        caption = caption,
        displayName = displayName
    )

    /** Convenience wrapper for the common Lafda case. */
    suspend fun addFromUri(
        lafdaId: Long,
        lafdaTitle: String,
        uri: Uri,
        mimeType: String?,
        caption: String = "",
        displayName: String? = null,
        importedFromCallFolder: Boolean = false
    ): AddResult = addFromUri(
        owner = StorageOwner.Lafda(lafdaId, lafdaTitle),
        uri = uri,
        mimeType = mimeType,
        caption = caption,
        displayName = displayName,
        importedFromCallFolder = importedFromCallFolder
    )

    private fun typeForMime(mimeType: String?, callRecording: Boolean): AttachmentType = when {
        mimeType?.startsWith("video/") == true -> AttachmentType.VIDEO
        mimeType?.startsWith("audio/") == true &&
            callRecording -> AttachmentType.CALL_RECORDING
        mimeType?.startsWith("audio/") == true -> AttachmentType.VOICE
        else -> AttachmentType.SCREENSHOT
    }

    private suspend fun addFileInternal(
        owner: StorageOwner,
        uri: Uri,
        mimeType: String?,
        type: AttachmentType,
        caption: String,
        displayName: String?
    ): AddResult {
        val extension = storage.extensionForMime(mimeType)
        val (file, sha256) = withContext(Dispatchers.IO) {
            storage.copyUri(owner = owner, type = type, uri = uri, extension = extension)
        }
        if (sha256.isNotEmpty() && attachmentDao.findBySha256(sha256) != null) {
            withContext(Dispatchers.IO) { storage.delete(file.absolutePath) }
            return AddResult.Duplicate
        }
        val durationMs = if (isAudioType(type)) {
            withContext(Dispatchers.IO) { AudioMeta.durationMs(file) }
        } else {
            0L
        }
        val attachment = Attachment(
            lafdaId = owner.lafdaIdOrZero(),
            type = type,
            filePath = file.absolutePath,
            caption = caption,
            sha256 = sha256,
            mimeType = mimeType,
            sizeBytes = file.length(),
            profileId = owner.profileIdOrNull(),
            displayName = displayName,
            durationMs = durationMs
        )
        val id = attachmentDao.insert(attachment)
        return AddResult.Added(attachment.copy(id = id))
    }

    private fun isAudioType(type: AttachmentType): Boolean =
        type == AttachmentType.VOICE || type == AttachmentType.CALL_RECORDING

    /**
     * Adds a file recorded by the optional mic service
     * (see MicRecordingService): the temp file is adopted into
     * `voice_notes/` rather than copied.
     */
    suspend fun addRecordedAudio(
        owner: StorageOwner,
        recordedFile: File,
        caption: String = ""
    ): AddResult {
        val sha256 = withContext(Dispatchers.IO) { storage.sha256Of(recordedFile) }
        if (sha256.isNotEmpty() && attachmentDao.findBySha256(sha256) != null) {
            withContext(Dispatchers.IO) { storage.delete(recordedFile.absolutePath) }
            return AddResult.Duplicate
        }
        val moved = withContext(Dispatchers.IO) {
            storage.adoptFile(owner, AttachmentType.VOICE, recordedFile)
        }
        val durationMs = withContext(Dispatchers.IO) { AudioMeta.durationMs(moved) }
        val attachment = Attachment(
            lafdaId = owner.lafdaIdOrZero(),
            type = AttachmentType.VOICE,
            filePath = moved.absolutePath,
            caption = caption,
            sha256 = sha256,
            mimeType = "audio/mp4",
            sizeBytes = moved.length(),
            profileId = owner.profileIdOrNull(),
            displayName = moved.name,
            durationMs = durationMs
        )
        val id = attachmentDao.insert(attachment)
        return AddResult.Added(attachment.copy(id = id))
    }

    /** Overload kept for the Lafda detail screen. */
    suspend fun addRecordedAudio(
        lafdaId: Long,
        lafdaTitle: String,
        recordedFile: File,
        caption: String = ""
    ): AddResult = addRecordedAudio(
        owner = StorageOwner.Lafda(lafdaId, lafdaTitle),
        recordedFile = recordedFile,
        caption = caption
    )

    /**
     * Links are NOT files: the database row is canonical. A small .txt is
     * also written into `links/` so an exported folder still shows the URL.
     */
    suspend fun addLink(owner: StorageOwner, url: String, caption: String = "") {
        val attachment = Attachment(
            lafdaId = owner.lafdaIdOrZero(),
            type = AttachmentType.LINK,
            linkUrl = url,
            caption = caption,
            profileId = owner.profileIdOrNull()
        )
        val id = attachmentDao.insert(attachment)
        val stored = attachment.copy(id = id)
        withContext(Dispatchers.IO) { storage.writeLinkFile(owner, stored) }
    }

    /** Overload kept for the Lafda detail screen. */
    suspend fun addLink(lafdaId: Long, lafdaTitle: String, url: String, caption: String = "") {
        addLink(StorageOwner.Lafda(lafdaId, lafdaTitle), url, caption)
    }

    /** Rewrites the .txt mirrors for a record (used after a rename). */
    suspend fun refreshLinkFiles(owner: StorageOwner) {
        withContext(Dispatchers.IO) {
            val links = if (owner is StorageOwner.Lafda) {
                attachmentDao.getForLafda(owner.id)
            } else {
                attachmentDao.getForProfile(owner.id)
            }
            links.filter { it.type == AttachmentType.LINK }.forEach { link ->
                storage.writeLinkFile(owner, link)
            }
        }
    }

    suspend fun addNote(owner: StorageOwner, text: String) {
        attachmentDao.insert(
            Attachment(
                lafdaId = owner.lafdaIdOrZero(),
                type = AttachmentType.NOTE,
                noteText = text,
                profileId = owner.profileIdOrNull()
            )
        )
    }

    /** Overload kept for the Lafda detail screen. */
    suspend fun addNote(lafdaId: Long, lafdaTitle: String, text: String) {
        addNote(StorageOwner.Lafda(lafdaId, lafdaTitle), text)
    }

    suspend fun delete(attachment: Attachment) {
        withContext(Dispatchers.IO) { storage.delete(attachment.filePath) }
        attachmentDao.delete(attachment)
    }
}
