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

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Kind of evidence attached to a Lafda. Stored as its [name], so new
 * values must only ever be appended (existing rows keep working).
 */
enum class AttachmentType {
    SCREENSHOT,
    VOICE,
    VIDEO,
    LINK,
    NOTE,

    /**
     * Audio imported from the dialer's recordings folder. Kept apart
     * from [VOICE] so the two get their own folders and filters.
     */
    CALL_RECORDING
}

/**
 * One piece of evidence on a Lafda.
 *
 * File-backed types (SCREENSHOT, VOICE, VIDEO) keep an absolute
 * [filePath] inside private app storage and a [sha256] hex digest
 * computed when the file was added; the digest is used to detect
 * duplicates. LINK and NOTE have no file and an empty [sha256].
 *
 * An attachment normally belongs to a [lafdaId]. Imported audio can
 * instead be attached to a person ([profileId]), in which case
 * [lafdaId] is 0 and the attachment is profile-scoped.
 */
@Entity(
    tableName = "attachments",
    indices = [Index("lafdaId"), Index("sha256"), Index("profileId")]
)
data class Attachment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lafdaId: Long,
    val type: AttachmentType,
    val filePath: String? = null,
    val caption: String = "",
    val sha256: String = "",
    val linkUrl: String? = null,
    val noteText: String? = null,
    val mimeType: String? = null,
    val sizeBytes: Long = 0,
    /** Set only when the attachment is attached to a Profile instead of a Lafda. */
    val profileId: Long? = null,
    /** Original file name, kept for imported audio (e.g. "Call_2026-01-04.m4a"). */
    val displayName: String? = null,
    /**
     * Audio length in milliseconds; 0 when unknown or not audio.
     * The SQL default must match MIGRATION_1_2 exactly, otherwise Room's
     * schema validation rejects the upgraded database.
     */
    @ColumnInfo(defaultValue = "0")
    val durationMs: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)
