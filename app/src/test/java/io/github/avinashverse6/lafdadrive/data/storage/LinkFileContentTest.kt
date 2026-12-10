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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The .txt mirror written into links/ so exports contain the URLs. */
class LinkFileContentTest {

    private fun link(
        id: Long = 1,
        url: String = "https://example.com/post/1",
        caption: String = "Receipt post",
        createdAt: Long = 1_700_000_000_000
    ) = Attachment(
        id = id,
        lafdaId = 1,
        type = AttachmentType.LINK,
        linkUrl = url,
        caption = caption,
        createdAt = createdAt
    )

    @Test
    fun render_containsUrlTitleAndDate() {
        val text = LinkFileContent.render(link())
        assertTrue(text.contains("https://example.com/post/1"))
        assertTrue(text.contains("Receipt post"))
        assertTrue(text.contains("Date:"))
    }

    @Test
    fun render_usesPlaceholderWhenThereIsNoTitle() {
        val text = LinkFileContent.render(link(caption = ""))
        assertTrue(text.contains("(no title)"))
    }

    @Test
    fun fileName_isStablePerAttachment() {
        assertTrue(LinkFileContent.fileName(link(id = 42)).contains("42"))
        assertTrue(LinkFileContent.fileName(link(id = 42)).endsWith(".txt"))
    }

    @Test
    fun isRewriteNeeded_onlyWhenContentDiffers() {
        val rendered = LinkFileContent.render(link())
        assertTrue("missing file needs a write", LinkFileContent.isRewriteNeeded(null, rendered))
        assertFalse("same content needs no write", LinkFileContent.isRewriteNeeded(rendered, rendered))
        assertTrue(
            "changed content needs a write",
            LinkFileContent.isRewriteNeeded("old", rendered)
        )
    }
}
