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

package io.github.avinashverse6.lafdadrive.data.local

import androidx.room.TypeConverter
import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType
import io.github.avinashverse6.lafdadrive.data.local.entity.LafdaStatus

/** Room type converters for the enums used by the entities. */
class Converters {

    @TypeConverter
    fun fromLafdaStatus(status: LafdaStatus): String = status.name

    @TypeConverter
    fun toLafdaStatus(value: String): LafdaStatus = LafdaStatus.valueOf(value)

    @TypeConverter
    fun fromAttachmentType(type: AttachmentType): String = type.name

    @TypeConverter
    fun toAttachmentType(value: String): AttachmentType = AttachmentType.valueOf(value)
}
