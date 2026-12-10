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

import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Folder naming and path-traversal safety. Pure JVM, no Android. */
class StoragePathsTest {

    @Test
    fun safeSegment_lowercasesAndReplacesSpaces() {
        assertEquals("office-drama", StoragePaths.safeSegment("Office Drama"))
    }

    @Test
    fun safeSegment_stripsPathTraversal() {
        // Every separator and dot becomes a dash, so ".." cannot survive.
        val result = StoragePaths.safeSegment("../../etc/passwd")
        assertFalse("must not contain a slash", result.contains('/'))
        assertFalse("must not contain ..", result.contains(".."))
        assertEquals("etc-passwd", result)
    }

    @Test
    fun safeSegment_stripsWindowsSeparatorsAndNul() {
        val result = StoragePaths.safeSegment("a\\b\u0000c")
        assertFalse(result.contains('\\'))
        assertFalse(result.contains('\u0000'))
        assertEquals("a-b-c", result)
    }

    @Test
    fun safeSegment_collapsesRepeatedSeparators() {
        assertEquals("a-b", StoragePaths.safeSegment("a   ///   b"))
    }

    @Test
    fun safeSegment_fallsBackWhenEverythingIsStripped() {
        assertEquals("lafda", StoragePaths.safeSegment("///", "lafda"))
        assertEquals("untitled", StoragePaths.safeSegment("", "untitled"))
        assertEquals("untitled", StoragePaths.safeSegment(null, "untitled"))
    }

    @Test
    fun safeSegment_truncatesLongTitles() {
        val long = "x".repeat(200)
        assertTrue(StoragePaths.safeSegment(long).length <= 40)
    }

    @Test
    fun ownerFolderName_putsIdFirstForUniqueness() {
        val owner = StorageOwner.Lafda(12, "Office Drama")
        assertEquals("12_office-drama", StoragePaths.ownerFolderName(owner))
    }

    @Test
    fun ownerFolderName_twoRecordsWithSameTitleDiffer() {
        val a = StoragePaths.ownerFolderName(StorageOwner.Lafda(1, "Same Title"))
        val b = StoragePaths.ownerFolderName(StorageOwner.Lafda(2, "Same Title"))
        assertNotEquals(a, b)
    }

    @Test
    fun ownerFolderName_survivesATitleThatIsOnlySymbols() {
        val name = StoragePaths.ownerFolderName(StorageOwner.Lafda(5, "!!! ??? ..."))
        assertEquals("5_lafda", name)
    }

    @Test
    fun folderBelongsToChecksTheIdPrefixExactly() {
        assertTrue(StoragePaths.folderBelongsTo("12_office-drama", 12))
        // "1_" must not match "12_..."
        assertFalse(StoragePaths.folderBelongsTo("12_office-drama", 1))
        assertFalse(StoragePaths.folderBelongsTo("lafdas", 12))
    }

    @Test
    fun relativeFolder_usesTheRightRootPerOwner() {
        val lafda = StoragePaths.relativeFolder(StorageOwner.Lafda(3, "Drama"), AttachmentType.SCREENSHOT)
        assertEquals("lafdas/3_drama/screenshots", lafda)

        val profile = StoragePaths.relativeFolder(
            StorageOwner.Profile(9, "Ravi"),
            AttachmentType.CALL_RECORDING
        )
        assertEquals("profiles/9_ravi/call_recordings", profile)
    }

    @Test
    fun relativeFolder_noteHasNoFolder() {
        assertNull(StoragePaths.relativeFolder(StorageOwner.Lafda(1, "x"), AttachmentType.NOTE))
    }

    @Test
    fun everyFileTypeMapsToItsOwnFolder() {
        assertEquals("screenshots", AttachmentFolders.forType(AttachmentType.SCREENSHOT))
        assertEquals("videos", AttachmentFolders.forType(AttachmentType.VIDEO))
        assertEquals("voice_notes", AttachmentFolders.forType(AttachmentType.VOICE))
        assertEquals("call_recordings", AttachmentFolders.forType(AttachmentType.CALL_RECORDING))
        assertEquals("links", AttachmentFolders.forType(AttachmentType.LINK))
        assertNull(AttachmentFolders.forType(AttachmentType.NOTE))
    }

    @Test
    fun isContainedInRoot_rejectsEscapes() {
        assertTrue(StoragePaths.isContainedInRoot("lafdas/1_a/screenshots/x.png"))
        assertFalse(StoragePaths.isContainedInRoot("../outside.png"))
        assertFalse(StoragePaths.isContainedInRoot("/etc/passwd"))
        assertFalse(StoragePaths.isContainedInRoot("lafdas/../secret"))
        assertFalse(StoragePaths.isContainedInRoot(""))
    }
}
