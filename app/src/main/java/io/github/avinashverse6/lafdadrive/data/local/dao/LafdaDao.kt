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
import androidx.room.Update
import io.github.avinashverse6.lafdadrive.data.local.entity.Lafda
import kotlinx.coroutines.flow.Flow

@Dao
interface LafdaDao {

    @Query("SELECT * FROM lafdass ORDER BY date DESC, createdAt DESC")
    fun observeAll(): Flow<List<Lafda>>

    @Query("SELECT * FROM lafdass WHERE id = :id")
    fun observeById(id: Long): Flow<Lafda?>

    @Query("SELECT * FROM lafdass WHERE id = :id")
    suspend fun getById(id: Long): Lafda?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(lafda: Lafda): Long

    @Update
    suspend fun update(lafda: Lafda)

    @Delete
    suspend fun delete(lafda: Lafda)

    @Query("DELETE FROM lafdass WHERE id = :id")
    suspend fun deleteById(id: Long)
}
