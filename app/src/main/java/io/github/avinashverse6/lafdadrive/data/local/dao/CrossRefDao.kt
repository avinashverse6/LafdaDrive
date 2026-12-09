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

package io.github.avinashverse6.lafdadrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import io.github.avinashverse6.lafdadrive.data.local.entity.Profile
import io.github.avinashverse6.lafdadrive.data.local.entity.ProfileLafdaCrossRef
import kotlinx.coroutines.flow.Flow

@Dao
interface CrossRefDao {

    @Query(
        "SELECT * FROM profiles WHERE id IN " +
            "(SELECT profileId FROM profile_lafda WHERE lafdaId = :lafdaId) " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    fun observeProfilesForLafda(lafdaId: Long): Flow<List<Profile>>

    @Query(
        "SELECT * FROM lafdass WHERE id IN " +
            "(SELECT lafdaId FROM profile_lafda WHERE profileId = :profileId) " +
            "ORDER BY date DESC"
    )
    fun observeLafdassForProfile(profileId: Long): Flow<List<Lafda>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(ref: ProfileLafdaCrossRef)

    @Query("DELETE FROM profile_lafda WHERE profileId = :profileId AND lafdaId = :lafdaId")
    suspend fun delete(profileId: Long, lafdaId: Long)

    @Query("DELETE FROM profile_lafda WHERE lafdaId = :lafdaId")
    suspend fun deleteForLafda(lafdaId: Long)

    @Query("DELETE FROM profile_lafda WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    /** Replaces the whole link set of a Lafda in one transaction. */
    @Transaction
    suspend fun setProfilesForLafda(lafdaId: Long, profileIds: List<Long>) {
        deleteForLafda(lafdaId)
        profileIds.forEach { profileId ->
            insert(ProfileLafdaCrossRef(profileId = profileId, lafdaId = lafdaId))
        }
    }
}
