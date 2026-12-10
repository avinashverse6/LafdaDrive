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

package io.github.avinashverse6.lafdadrive.ui.components

import io.github.avinashverse6.lafdadrive.data.local.entity.Attachment
import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType

/**
 * The filter chips above the attachment list on a record's detail screen.
 *
 * Kept free of Compose so the counting/filtering rules can be unit tested.
 */
enum class AttachmentFilter(val label: String) {
    ALL("All"),
    SCREENSHOTS("Screenshots"),
    VIDEOS("Videos"),
    VOICE_NOTES("Voice notes"),
    CALL_RECORDINGS("Call recordings"),
    LINKS("Links");

    /** Which attachment types this chip shows; null means "everything". */
    fun types(): Set<AttachmentType>? = when (this) {
        ALL -> null
        SCREENSHOTS -> setOf(AttachmentType.SCREENSHOT)
        VIDEOS -> setOf(AttachmentType.VIDEO)
        VOICE_NOTES -> setOf(AttachmentType.VOICE)
        CALL_RECORDINGS -> setOf(AttachmentType.CALL_RECORDING)
        LINKS -> setOf(AttachmentType.LINK)
    }

    fun matches(attachment: Attachment): Boolean {
        val allowed = types() ?: return true
        return attachment.type in allowed
    }
}

/** Attachments shown for [filter]; ALL returns everything. */
fun filterAttachments(attachments: List<Attachment>, filter: AttachmentFilter): List<Attachment> =
    if (filter == AttachmentFilter.ALL) attachments else attachments.filter(filter::matches)

/** Count shown next to each chip. */
fun countFor(attachments: List<Attachment>, filter: AttachmentFilter): Int =
    filterAttachments(attachments, filter).size
