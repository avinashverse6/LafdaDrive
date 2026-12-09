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

    /** Adds an image (SCREENSHOT) or video (VIDEO) picked/shared via [uri]. */
    suspend fun addFromUri(
        lafdaId: Long,
        uri: Uri,
        mimeType: String?,
        caption: String = ""
    ): AddResult {
        val type = if (mimeType?.startsWith("video/") == true) {
            AttachmentType.VIDEO
        } else {
            AttachmentType.SCREENSHOT
        }
        // Copying from the content resolver and hashing are blocking IO;
        // always keep them off the main thread.
        val (file, sha256) = withContext(Dispatchers.IO) {
            fileStore.copyUriToAttachments(
                uri = uri,
                extension = fileStore.extensionForMime(mimeType)
            )
        }
        if (sha256.isNotEmpty() && attachmentDao.findBySha256(sha256) != null) {
            withContext(Dispatchers.IO) { fileStore.delete(file.absolutePath) }
            return AddResult.Duplicate
        }
        val attachment = Attachment(
            lafdaId = lafdaId,
            type = type,
            filePath = file.absolutePath,
            caption = caption,
            sha256 = sha256,
            mimeType = mimeType,
            sizeBytes = file.length()
        )
        val id = attachmentDao.insert(attachment)
        return AddResult.Added(attachment.copy(id = id))
    }

    /** Adds an already-recorded voice note file (see VoiceRecorderDialog). */
    suspend fun addVoiceNote(
        lafdaId: Long,
        recordedFile: File,
        caption: String = ""
    ): AddResult {
        val sha256 = withContext(Dispatchers.IO) { fileStore.sha256Of(recordedFile) }
        if (sha256.isNotEmpty() && attachmentDao.findBySha256(sha256) != null) {
            withContext(Dispatchers.IO) { fileStore.delete(recordedFile.absolutePath) }
            return AddResult.Duplicate
        }
        val attachment = Attachment(
            lafdaId = lafdaId,
            type = AttachmentType.VOICE,
            filePath = recordedFile.absolutePath,
            caption = caption,
            sha256 = sha256,
            mimeType = "audio/mp4",
            sizeBytes = recordedFile.length()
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
