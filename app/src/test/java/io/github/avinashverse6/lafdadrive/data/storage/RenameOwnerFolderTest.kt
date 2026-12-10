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

import androidx.test.core.app.ApplicationProvider
import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Renaming a Lafda or profile must move its folder and keep the files
 * reachable; the old folder name embedded the old title.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RenameOwnerFolderTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val lafdasRoot = File(context.filesDir, StoragePaths.LAFDAS_ROOT)
    private lateinit var storage: AttachmentStorage

    @Before
    fun setUp() {
        // Start from an empty tree so leftover folders cannot mask a bug.
        lafdasRoot.deleteRecursively()
        File(context.filesDir, StoragePaths.PROFILES_ROOT).deleteRecursively()
        storage = AttachmentStorage(context)
    }

    @After
    fun tearDown() {
        lafdasRoot.deleteRecursively()
        File(context.filesDir, StoragePaths.PROFILES_ROOT).deleteRecursively()
    }

    @Test
    fun renamingMovesTheFolderAndReportsBothPaths() {
        val old = StorageOwner.Lafda(1, "Old Title")
        val folder = storage.ownerFolder(old)
        val video = File(
            storage.folderFor(old, AttachmentType.VIDEO),
            "v.mp4"
        )
        video.writeText("bytes")

        val moved = storage.renameOwnerFolder(old, StorageOwner.Lafda(1, "New Title"))

        assertNotNull(moved)
        val (from, to) = moved!!
        assertEquals(folder.absolutePath, from)
        assertTrue("folder must move", from != to)
        assertTrue("new folder must exist", File(to).isDirectory)
        assertTrue("file must come along", File(File(to, "videos"), "v.mp4").isFile)
    }

    @Test
    fun anUnchangedTitleMovesNothing() {
        val owner = StorageOwner.Lafda(2, "Same")
        storage.ownerFolder(owner)

        assertNull(storage.renameOwnerFolder(owner, StorageOwner.Lafda(2, "Same")))
    }

    @Test
    fun aMissingFolderIsNotCreatedByARename() {
        assertNull(storage.renameOwnerFolder(
            StorageOwner.Lafda(3, "Never Used"),
            StorageOwner.Lafda(3, "Still Never Used")
        ))
        assertTrue(
            "rename must not create a folder",
            lafdasRoot.listFiles().isNullOrEmpty()
        )
    }

    @Test
    fun aRenameToTheSameSafeNameIsANoOp() {
        // Both titles sanitise to "drama" only if identical; use two
        // spellings that differ cosmetically but sanitise the same.
        val owner = StorageOwner.Lafda(4, "Drama!!!")
        storage.ownerFolder(owner)

        assertNull(storage.renameOwnerFolder(owner, StorageOwner.Lafda(4, "Drama")))
    }

    @Test
    fun anOwnerIdMismatchIsRefused() {
        val owner = StorageOwner.Lafda(5, "One")
        storage.ownerFolder(owner)

        assertNull(
            "renaming across ids must be refused",
            storage.renameOwnerFolder(owner, StorageOwner.Lafda(6, "Two"))
        )
    }
}
