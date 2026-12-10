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
import io.github.avinashverse6.lafdadrive.data.local.dao.ProfileDao
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.local.entity.Profile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepository @Inject constructor(
    private val profileDao: ProfileDao,
    private val crossRefDao: CrossRefDao,
    private val attachmentDao: AttachmentDao,
    private val storage: AttachmentStorage
) {

    fun observeAll(): Flow<List<Profile>> = profileDao.observeAll()

    fun observeById(id: Long): Flow<Profile?> = profileDao.observeById(id)

    fun observeLafdassForProfile(profileId: Long): Flow<List<Lafda>> =
        crossRefDao.observeLafdassForProfile(profileId)

    suspend fun getById(id: Long): Profile? = profileDao.getById(id)

    suspend fun create(profile: Profile): Long = profileDao.insert(profile)

    suspend fun update(profile: Profile) {
        val previous = profileDao.getById(profile.id)
        profileDao.update(profile)
        // The folder name carries the name, so a rename moves the folder
        // and every stored path has to follow it.
        if (previous != null && previous.name != profile.name) {
            val moved = withContext(Dispatchers.IO) {
                storage.renameOwnerFolder(
                    oldOwner = StorageOwner.Profile(profile.id, previous.name),
                    newOwner = StorageOwner.Profile(profile.id, profile.name)
                )
            }
            if (moved != null) {
                val (from, to) = moved
                attachmentDao.getForProfile(profile.id).forEach { attachment ->
                    val path = attachment.filePath ?: return@forEach
                    if (!path.startsWith(from + File.separator)) return@forEach
                    attachmentDao.updateFilePath(path, to + path.removePrefix(from))
                }
            }
        }
    }

    /**
     * Deletes the profile, its photo, any audio attached to it and all
     * of its Lafda links.
     */
    suspend fun delete(profile: Profile) {
        withContext(Dispatchers.IO) {
            storage.delete(profile.photoPath)
            storage.deleteOwnerFolder(StorageOwner.Profile(profile.id, profile.name))
            attachmentDao.getForProfile(profile.id).forEach { storage.delete(it.filePath) }
        }
        attachmentDao.deleteForProfile(profile.id)
        crossRefDao.deleteForProfile(profile.id)
        profileDao.delete(profile)
    }
}
