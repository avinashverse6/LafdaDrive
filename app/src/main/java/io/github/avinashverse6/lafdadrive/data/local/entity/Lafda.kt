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

package io.github.avinashverse6.lafdadrive.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Lifecycle of a dispute. Stored as its [name] via Converters. */
enum class LafdaStatus {
    ONGOING,
    RESOLVED,
    ARCHIVED
}

/**
 * One recorded online drama/dispute.
 *
 * [date] is the epoch-millis date the incident happened (user picked).
 * [tags] is a normalised comma-separated string (see util.Tags).
 */
@Entity(tableName = "lafdass")
data class Lafda(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val date: Long,
    val status: LafdaStatus = LafdaStatus.ONGOING,
    val summary: String = "",
    val tags: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
