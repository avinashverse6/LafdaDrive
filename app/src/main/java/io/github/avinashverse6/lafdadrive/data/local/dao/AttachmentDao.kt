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
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.avinashverse6.lafdadrive.data.local.entity.Attachment
import kotlinx.coroutines.flow.Flow

@Dao
interface AttachmentDao {

    @Query("SELECT * FROM attachments WHERE lafdaId = :lafdaId ORDER BY createdAt ASC")
    fun observeForLafda(lafdaId: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachments WHERE lafdaId = :lafdaId ORDER BY createdAt ASC")
    suspend fun getForLafda(lafdaId: Long): List<Attachment>

    /** Duplicate detection: is this SHA-256 already stored? */
    @Query("SELECT * FROM attachments WHERE sha256 = :sha256 LIMIT 1")
    suspend fun findBySha256(sha256: String): Attachment?

    /** Audio (and any file) attached to a person rather than a Lafda. */
    @Query("SELECT * FROM attachments WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun observeForProfile(profileId: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachments WHERE profileId = :profileId")
    suspend fun getForProfile(profileId: Long): List<Attachment>

    /**
     * Import bookkeeping: every SHA-256 already stored, used to hide
     * audio files the importer has brought in before.
     */
    @Query("SELECT sha256 FROM attachments WHERE sha256 != ''")
    suspend fun allSha256(): List<String>

    @Query("DELETE FROM attachments WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    @Query("SELECT COUNT(*) FROM attachments WHERE lafdaId = :lafdaId")
    suspend fun countForLafda(lafdaId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attachment: Attachment): Long

    @Delete
    suspend fun delete(attachment: Attachment)

    @Query("DELETE FROM attachments WHERE lafdaId = :lafdaId")
    suspend fun deleteForLafda(lafdaId: Long)

    /** Rewrites one stored path after its owner's folder was renamed. */
    @Query("UPDATE attachments SET filePath = :newPath WHERE filePath = :oldPath")
    suspend fun updateFilePath(oldPath: String, newPath: String)
}
