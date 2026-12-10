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

package io.github.avinashverse6.lafdadrive.data.storage

import io.github.avinashverse6.lafdadrive.data.local.entity.Attachment
import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Links live in the database, but are ALSO written as a small .txt in
 * `links/` so an exported folder is self-contained: someone reading the
 * export without the app can still see every URL.
 *
 * Pure string building, so it is unit tested on the JVM.
 */
object LinkFileContent {

    private val stamp: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())

    /** Full contents of the .txt for one link attachment. */
    fun render(attachment: Attachment): String {
        val url = attachment.linkUrl.orEmpty()
        val title = attachment.caption.ifBlank { attachment.displayName.orEmpty() }
        val date = stamp.format(Instant.ofEpochMilli(attachment.createdAt))
        return buildString {
            appendLine("LafdaDrive link")
            appendLine("---------------")
            appendLine("URL:   $url")
            appendLine("Title: ${title.ifBlank { "(no title)" }}")
            appendLine("Date:  $date")
            if (attachment.sha256.isNotBlank()) {
                appendLine("SHA-256: ${attachment.sha256}")
            }
        }
    }

    /**
     * File name for the link's .txt: stable per attachment id so a
     * re-write overwrites rather than duplicating.
     */
    fun fileName(attachment: Attachment): String {
        require(attachment.type == AttachmentType.LINK) {
            "LinkFileContent is only for LINK attachments"
        }
        return "link_${attachment.id}.txt"
    }

    /**
     * A hash of the rendered text, so the migration can tell whether the
     * on-disk link file still matches the database.
     */
    fun isRewriteNeeded(existing: String?, rendered: String): Boolean =
        existing == null || existing != rendered
}
