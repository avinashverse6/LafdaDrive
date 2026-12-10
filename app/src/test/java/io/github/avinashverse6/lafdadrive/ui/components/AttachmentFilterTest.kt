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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Filter chips on the detail screens: labels, matching and counts. */
class AttachmentFilterTest {

    private fun attachment(id: Long, type: AttachmentType) = Attachment(
        id = id,
        lafdaId = 1,
        type = type
    )

    private val sample = listOf(
        attachment(1, AttachmentType.SCREENSHOT),
        attachment(2, AttachmentType.SCREENSHOT),
        attachment(3, AttachmentType.VIDEO),
        attachment(4, AttachmentType.VOICE),
        attachment(5, AttachmentType.CALL_RECORDING),
        attachment(6, AttachmentType.LINK),
        attachment(7, AttachmentType.NOTE)
    )

    @Test
    fun allReturnsEverything() {
        assertEquals(7, countFor(sample, AttachmentFilter.ALL))
    }

    @Test
    fun eachChipHasItsOwnLabel() {
        assertEquals("All", AttachmentFilter.ALL.label)
        assertEquals("Screenshots", AttachmentFilter.SCREENSHOTS.label)
        assertEquals("Videos", AttachmentFilter.VIDEOS.label)
        assertEquals("Voice notes", AttachmentFilter.VOICE_NOTES.label)
        assertEquals("Call recordings", AttachmentFilter.CALL_RECORDINGS.label)
        assertEquals("Links", AttachmentFilter.LINKS.label)
    }

    @Test
    fun countsAreCorrectPerType() {
        assertEquals(2, countFor(sample, AttachmentFilter.SCREENSHOTS))
        assertEquals(1, countFor(sample, AttachmentFilter.VIDEOS))
        assertEquals(1, countFor(sample, AttachmentFilter.VOICE_NOTES))
        assertEquals(1, countFor(sample, AttachmentFilter.CALL_RECORDINGS))
        assertEquals(1, countFor(sample, AttachmentFilter.LINKS))
    }

    @Test
    fun voiceNotesAndCallRecordingsAreKeptApart() {
        val voice = filterAttachments(sample, AttachmentFilter.VOICE_NOTES)
        val calls = filterAttachments(sample, AttachmentFilter.CALL_RECORDINGS)
        assertEquals(listOf(4L), voice.map { it.id })
        assertEquals(listOf(5L), calls.map { it.id })
    }

    @Test
    fun notesAreOnlyVisibleUnderAll() {
        val underAll = filterAttachments(sample, AttachmentFilter.ALL)
        assertTrue(underAll.any { it.type == AttachmentType.NOTE })
        // No chip claims to show notes, so they appear only in "All".
        AttachmentFilter.entries.filter { it != AttachmentFilter.ALL }.forEach { entry ->
            assertTrue(
                "${entry.name} must not include notes",
                filterAttachments(sample, entry).none { it.type == AttachmentType.NOTE }
            )
        }
    }

    @Test
    fun emptyListYieldsZeroCounts() {
        AttachmentFilter.entries.forEach { entry ->
            assertEquals(0, countFor(emptyList(), entry))
        }
    }
}
