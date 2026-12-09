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

import io.github.avinashverse6.lafdadrive.data.FileStore
import io.github.avinashverse6.lafdadrive.data.local.dao.CrossRefDao
import io.github.avinashverse6.lafdadrive.data.local.dao.ProfileDao
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.local.entity.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepository @Inject constructor(
    private val profileDao: ProfileDao,
    private val crossRefDao: CrossRefDao,
    private val fileStore: FileStore
) {

    fun observeAll(): Flow<List<Profile>> = profileDao.observeAll()

    fun observeById(id: Long): Flow<Profile?> = profileDao.observeById(id)

    fun observeLafdassForProfile(profileId: Long): Flow<List<Lafda>> =
        crossRefDao.observeLafdassForProfile(profileId)

    suspend fun getById(id: Long): Profile? = profileDao.getById(id)

    suspend fun create(profile: Profile): Long = profileDao.insert(profile)

    suspend fun update(profile: Profile) = profileDao.update(profile)

    /** Deletes the profile, its photo file and all of its links. */
    suspend fun delete(profile: Profile) {
        withContext(Dispatchers.IO) { fileStore.delete(profile.photoPath) }
        crossRefDao.deleteForProfile(profile.id)
        profileDao.delete(profile)
    }
}
