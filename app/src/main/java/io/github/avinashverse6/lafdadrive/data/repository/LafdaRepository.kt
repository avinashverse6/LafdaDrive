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

import io.github.avinashverse6.lafdadrive.data.storage.AttachmentStorage
import io.github.avinashverse6.lafdadrive.data.storage.StorageOwner
import io.github.avinashverse6.lafdadrive.data.local.dao.AttachmentDao
import io.github.avinashverse6.lafdadrive.data.local.dao.CrossRefDao
import io.github.avinashverse6.lafdadrive.data.local.dao.LafdaDao
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.local.entity.Profile
import io.github.avinashverse6.lafdadrive.data.local.entity.ProfileLafdaCrossRef
import io.github.avinashverse6.lafdadrive.util.Tags
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LafdaRepository @Inject constructor(
    private val lafdaDao: LafdaDao,
    private val attachmentDao: AttachmentDao,
    private val crossRefDao: CrossRefDao,
    private val storage: AttachmentStorage
) {

    fun observeAll(): Flow<List<Lafda>> = lafdaDao.observeAll()

    fun observeById(id: Long): Flow<Lafda?> = lafdaDao.observeById(id)

    fun observeProfilesForLafda(lafdaId: Long): Flow<List<Profile>> =
        crossRefDao.observeProfilesForLafda(lafdaId)

    /** All distinct tags across every Lafda, sorted. */
    fun observeAllTags(): Flow<List<String>> =
        observeAll().map { list -> list.flatMap { Tags.parse(it.tags) }.distinct().sorted() }

    suspend fun getById(id: Long): Lafda? = lafdaDao.getById(id)

    suspend fun create(lafda: Lafda, profileIds: List<Long> = emptyList()): Long {
        val id = lafdaDao.insert(lafda.copy(tags = Tags.normalize(lafda.tags)))
        if (profileIds.isNotEmpty()) {
            crossRefDao.setProfilesForLafda(id, profileIds)
        }
        return id
    }

    suspend fun update(lafda: Lafda, profileIds: List<Long>) {
        val previous = lafdaDao.getById(lafda.id)
        lafdaDao.update(lafda.copy(tags = Tags.normalize(lafda.tags)))
        crossRefDao.setProfilesForLafda(lafda.id, profileIds)
        // The folder name carries the title, so a rename moves the folder
        // and every stored path has to follow it.
        if (previous != null && previous.title != lafda.title) {
            val moved = withContext(Dispatchers.IO) {
                storage.renameOwnerFolder(
                    oldOwner = StorageOwner.Lafda(lafda.id, previous.title),
                    newOwner = StorageOwner.Lafda(lafda.id, lafda.title)
                )
            }
            if (moved != null) {
                val (from, to) = moved
                attachmentDao.getForLafda(lafda.id).forEach { attachment ->
                    val path = attachment.filePath ?: return@forEach
                    if (!path.startsWith(from + File.separator)) return@forEach
                    attachmentDao.updateFilePath(path, to + path.removePrefix(from))
                }
            }
        }
    }

    /** Deletes the Lafda, its links, its attachment rows and their files. */
    suspend fun delete(lafda: Lafda) {
        val files = attachmentDao.getForLafda(lafda.id).mapNotNull { it.filePath }
        // Files live in a per-Lafda folder now, so the whole tree goes.
        withContext(Dispatchers.IO) {
            storage.deleteOwnerFolder(StorageOwner.Lafda(lafda.id, lafda.title))
            files.forEach { storage.delete(it) }
        }
        crossRefDao.deleteForLafda(lafda.id)
        attachmentDao.deleteForLafda(lafda.id)
        lafdaDao.delete(lafda)
    }

    suspend fun linkProfile(lafdaId: Long, profileId: Long) {
        crossRefDao.insert(ProfileLafdaCrossRef(profileId = profileId, lafdaId = lafdaId))
    }

    suspend fun unlinkProfile(lafdaId: Long, profileId: Long) {
        crossRefDao.delete(profileId = profileId, lafdaId = lafdaId)
    }
}
