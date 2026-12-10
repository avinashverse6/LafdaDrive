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
import io.github.avinashverse6.lafdadrive.data.FileStore
import io.github.avinashverse6.lafdadrive.data.local.dao.AttachmentDao
import io.github.avinashverse6.lafdadrive.data.local.entity.Attachment
import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType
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
    private val fileStore: FileStore
) {

    fun observeForLafda(lafdaId: Long): Flow<List<Attachment>> =
        attachmentDao.observeForLafda(lafdaId)

    /** Audio attached directly to a person (imported call recordings). */
    fun observeForProfile(profileId: Long): Flow<List<Attachment>> =
        attachmentDao.observeForProfile(profileId)

    /** SHA-256 digests already stored, used to hide already-imported audio. */
    suspend fun importedSha256(): Set<String> =
        withContext(Dispatchers.IO) { attachmentDao.allSha256().toSet() }

    /** Adds an image (SCREENSHOT), video (VIDEO) or audio (VOICE) picked/shared via [uri]. */
    suspend fun addFromUri(
        lafdaId: Long,
        uri: Uri,
        mimeType: String?,
        caption: String = "",
        displayName: String? = null
    ): AddResult = addFileInternal(
        lafdaId = lafdaId,
        profileId = null,
        uri = uri,
        mimeType = mimeType,
        type = typeForMime(mimeType),
        caption = caption,
        displayName = displayName
    )

    /**
     * Attaches an audio file that came from the dialer's recordings
     * folder to a person instead of a Lafda.
     */
    suspend fun addAudioToProfile(
        profileId: Long,
        uri: Uri,
        mimeType: String?,
        displayName: String? = null
    ): AddResult = addFileInternal(
        lafdaId = 0L,
        profileId = profileId,
        uri = uri,
        mimeType = mimeType,
        type = AttachmentType.VOICE,
        caption = displayName?.let { "Imported: $it" }.orEmpty(),
        displayName = displayName
    )

    private fun typeForMime(mimeType: String?): AttachmentType = when {
        mimeType?.startsWith("video/") == true -> AttachmentType.VIDEO
        mimeType?.startsWith("audio/") == true -> AttachmentType.VOICE
        else -> AttachmentType.SCREENSHOT
    }

    private suspend fun addFileInternal(
        lafdaId: Long,
        profileId: Long?,
        uri: Uri,
        mimeType: String?,
        type: AttachmentType,
        caption: String,
        displayName: String?
    ): AddResult {
        val extension = fileStore.extensionForMime(mimeType)
        // Copying from the content resolver and hashing are blocking IO;
        // always keep them off the main thread.
        val (file, sha256) = withContext(Dispatchers.IO) {
            fileStore.copyUriToAttachments(uri = uri, extension = extension)
        }
        if (sha256.isNotEmpty() && attachmentDao.findBySha256(sha256) != null) {
            withContext(Dispatchers.IO) { fileStore.delete(file.absolutePath) }
            return AddResult.Duplicate
        }
        val durationMs = if (type == AttachmentType.VOICE) {
            withContext(Dispatchers.IO) { AudioMeta.durationMs(file) }
        } else {
            0L
        }
        val attachment = Attachment(
            lafdaId = lafdaId,
            type = type,
            filePath = file.absolutePath,
            caption = caption,
            sha256 = sha256,
            mimeType = mimeType,
            sizeBytes = file.length(),
            profileId = profileId,
            displayName = displayName,
            durationMs = durationMs
        )
        val id = attachmentDao.insert(attachment)
        return AddResult.Added(attachment.copy(id = id))
    }

    /**
     * Adds a file recorded by the optional mic service
     * (see MicRecordingService). Same copy/hash/dedupe path as imports.
     */
    suspend fun addRecordedAudio(
        lafdaId: Long,
        recordedFile: File,
        caption: String = ""
    ): AddResult {
        val sha256 = withContext(Dispatchers.IO) { fileStore.sha256Of(recordedFile) }
        if (sha256.isNotEmpty() && attachmentDao.findBySha256(sha256) != null) {
            withContext(Dispatchers.IO) { fileStore.delete(recordedFile.absolutePath) }
            return AddResult.Duplicate
        }
        val durationMs = withContext(Dispatchers.IO) { AudioMeta.durationMs(recordedFile) }
        val attachment = Attachment(
            lafdaId = lafdaId,
            type = AttachmentType.VOICE,
            filePath = recordedFile.absolutePath,
            caption = caption,
            sha256 = sha256,
            mimeType = "audio/mp4",
            sizeBytes = recordedFile.length(),
            displayName = recordedFile.name,
            durationMs = durationMs
        )
        val id = attachmentDao.insert(attachment)
        return AddResult.Added(attachment.copy(id = id))
    }

    suspend fun addLink(lafdaId: Long, url: String, caption: String = "") {
        attachmentDao.insert(
            Attachment(
                lafdaId = lafdaId,
                type = AttachmentType.LINK,
                linkUrl = url,
                caption = caption
            )
        )
    }

    suspend fun addNote(lafdaId: Long, text: String) {
        attachmentDao.insert(
            Attachment(
                lafdaId = lafdaId,
                type = AttachmentType.NOTE,
                noteText = text
            )
        )
    }

    suspend fun delete(attachment: Attachment) {
        withContext(Dispatchers.IO) { fileStore.delete(attachment.filePath) }
        attachmentDao.delete(attachment)
    }

    fun newVoiceFile(): File = fileStore.newVoiceFile()
}
