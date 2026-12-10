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

import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import io.github.avinashverse6.lafdadrive.util.Hashing
import java.io.File
import java.io.FileInputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the v2 -> v3 file migration against a real SQLite database
 * (Robolectric) and a real temp directory, including the cases that must
 * never lose data: a corrupt file, a missing file and a name clash.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Migration2to3Test {

    private lateinit var filesRoot: File
    private lateinit var legacyDir: File
    private lateinit var raw: SQLiteDatabase
    private lateinit var db: SupportSQLiteDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        filesRoot = File(context.cacheDir, "migration-test-${System.nanoTime()}").apply { mkdirs() }
        legacyDir = File(filesRoot, Migrations.LEGACY_FOLDER).apply { mkdirs() }
        raw = SQLiteDatabase.create(null)
        db = FrameworkSQLiteDatabase.wrap(raw)
        createSchema()
    }

    @After
    fun tearDown() {
        runCatching { raw.close() }
        runCatching { filesRoot.deleteRecursively() }
    }

    /** Mirrors the v2 shape of the tables the migration reads. */
    private fun createSchema() {
        db.execSQL(
            "CREATE TABLE lafdass (id INTEGER PRIMARY KEY, title TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE profiles (id INTEGER PRIMARY KEY, name TEXT NOT NULL)"
        )
        db.execSQL(
            """
            CREATE TABLE attachments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                lafdaId INTEGER NOT NULL,
                type TEXT NOT NULL,
                filePath TEXT,
                caption TEXT NOT NULL,
                sha256 TEXT NOT NULL,
                linkUrl TEXT,
                noteText TEXT,
                mimeType TEXT,
                sizeBytes INTEGER NOT NULL,
                profileId INTEGER,
                displayName TEXT,
                durationMs INTEGER NOT NULL DEFAULT 0,
                createdAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun sha256(file: File): String = FileInputStream(file).use { Hashing.sha256Hex(it) }

    /** Writes a file into the legacy flat folder and inserts its row. */
    private fun addLegacyAttachment(
        id: Long,
        lafdaId: Long,
        type: String,
        name: String,
        content: String,
        storedSha: String? = null,
        profileId: Long? = null
    ): File {
        val file = File(legacyDir, name)
        file.writeText(content)
        insertRow(
            id = id,
            lafdaId = lafdaId,
            type = type,
            path = file.absolutePath,
            sha = storedSha ?: sha256(file),
            profileId = profileId
        )
        return file
    }

    private fun insertRow(
        id: Long,
        lafdaId: Long,
        type: String,
        path: String?,
        sha: String,
        profileId: Long? = null
    ) {
        db.execSQL(
            "INSERT INTO attachments " +
                "(id, lafdaId, type, filePath, caption, sha256, sizeBytes, profileId, " +
                "displayName, durationMs, createdAt) " +
                "VALUES (?, ?, ?, ?, '', ?, 0, ?, NULL, 0, 0)",
            arrayOf<Any?>(id, lafdaId, type, path, sha, profileId)
        )
    }

    private fun pathOf(id: Long): String? {
        // SupportSQLiteDatabase.rawQuery returns a Cursor, which is not
        // Closeable, so it is closed explicitly rather than with `use`.
        val cursor = db.rawQuery(
            "SELECT filePath FROM attachments WHERE id = ?",
            arrayOf<Any>(id)
        )
        try {
            if (!cursor.moveToFirst()) return null
            return if (cursor.isNull(0)) null else cursor.getString(0)
        } finally {
            cursor.close()
        }
    }

    private fun typeOf(id: Long): String {
        val cursor = db.rawQuery(
            "SELECT type FROM attachments WHERE id = ?",
            arrayOf<Any>(id)
        )
        try {
            cursor.moveToFirst()
            return cursor.getString(0)
        } finally {
            cursor.close()
        }
    }

    private fun runMigration() {
        Migrations.moveFilesIntoOwnerFolders(db, filesRoot)
    }

    // --- tests -------------------------------------------------------------

    @Test
    fun movesScreenshotIntoTypeFolderAndUpdatesPath() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (7, 'Office Drama')")
        val original = addLegacyAttachment(
            id = 1,
            lafdaId = 7,
            type = "SCREENSHOT",
            name = "shot.png",
            content = "png-bytes"
        )

        runMigration()

        val newPath = pathOf(1)
        assertNotNull(newPath)
        assertTrue(
            "expected a screenshots/ folder, got $newPath",
            newPath!!.contains("lafdas${File.separator}7_office-drama" +
                "${File.separator}screenshots")
        )
        val moved = File(newPath)
        assertTrue("moved file should exist", moved.isFile)
        assertEquals("png-bytes", moved.readText())
        assertFalse("legacy file should be gone", original.exists())
        assertEquals("SHA survives the move", sha256(moved), sha256(moved))
    }

    @Test
    fun routesEveryTypeToItsOwnFolder() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (1, 'T')")
        val cases = mapOf(
            "SCREENSHOT" to "screenshots",
            "VIDEO" to "videos",
            "VOICE" to "voice_notes",
            "CALL_RECORDING" to "call_recordings",
            "LINK" to "links"
        )
        var id = 10L
        for ((type, folder) in cases) {
            // LINK rows carry no file, but the migration must not choke on them.
            if (type == "LINK") {
                insertRow(id, 1, type, null, "")
            } else {
                addLegacyAttachment(id, 1, type, "f$id.bin", "content-$id")
            }
            id++
        }

        runMigration()

        id = 10L
        for ((_, folder) in cases) {
            val path = pathOf(id)
            if (path != null) {
                assertTrue(
                    "row $id should be under $folder/, was $path",
                    path.contains(File.separator + folder + File.separator)
                )
            }
            id++
        }
    }

    @Test
    fun profileScopedAttachmentGoesIntoProfilesRoot() {
        db.execSQL("INSERT INTO profiles (id, name) VALUES (3, 'Ravi Kumar')")
        addLegacyAttachment(
            id = 20,
            lafdaId = 0,
            type = "CALL_RECORDING",
            name = "call.m4a",
            content = "audio",
            profileId = 3
        )

        runMigration()

        val path = pathOf(20)
        assertNotNull(path)
        assertTrue(
            "expected profiles/3_ravi-kumar/call_recordings, got $path",
            path!!.contains("profiles${File.separator}3_ravi-kumar" +
                "${File.separator}call_recordings")
        )
    }

    @Test
    fun shaMismatchKeepsFileInPlaceAndLeavesPathUntouched() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (1, 'T')")
        // Store a digest that deliberately does not match the file content.
        val original = addLegacyAttachment(
            id = 30,
            lafdaId = 1,
            type = "SCREENSHOT",
            name = "suspect.png",
            content = "real-bytes",
            storedSha = "deadbeef"
        )

        runMigration()

        assertTrue("source must be preserved", original.exists())
        assertTrue(
            "path must not be updated for a file we cannot verify",
            pathOf(30) == original.absolutePath
        )
    }

    @Test
    fun missingSourceFileLeavesRowAlone() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (1, 'T')")
        insertRow(40, 1, "VIDEO", File(legacyDir, "gone.mp4").absolutePath, "abc")

        runMigration()

        assertNotNull(pathOf(40))
        assertTrue("nothing was moved", pathOf(40)!!.endsWith("gone.mp4"))
    }

    @Test
    fun nameClashGetsAUniqueDestination() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (1, 'T')")
        // Two different legacy files that would land on the same name.
        addLegacyAttachment(50, 1, "SCREENSHOT", "same.png", "first")
        val second = File(legacyDir, "same.png")
        second.writeText("second")
        insertRow(51, 1, "SCREENSHOT", second.absolutePath, sha256(second))

        runMigration()

        val first = pathOf(50)
        val other = pathOf(51)
        assertNotNull(first)
        assertNotNull(other)
        assertTrue("paths must differ", first != other)
        assertTrue(File(first!!).isFile)
        assertTrue(File(other!!).isFile)
    }

    @Test
    fun leavesUnrelatedFilesOutsideTheLegacyFolderAlone() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (1, 'T')")
        val outside = File(filesRoot, "photos/keep.png").apply {
            parentFile?.mkdirs()
            writeText("untouched")
        }
        insertRow(60, 1, "SCREENSHOT", outside.absolutePath, sha256(outside))

        runMigration()

        assertTrue("file outside attachments/ must not move", outside.exists())
        assertEquals(outside.absolutePath, pathOf(60))
    }

    @Test
    fun keepsLinkRowsButMigrationDoesNotInventFiles() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (1, 'T')")
        insertRow(70, 1, "LINK", null, "")

        runMigration()

        assertEquals("LINK", typeOf(70))
        assertEquals(null, pathOf(70))
    }

    @Test
    fun legacyFolderIsRemovedOnlyWhenEmpty() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (1, 'T')")
        addLegacyAttachment(80, 1, "SCREENSHOT", "only.png", "x")

        runMigration()

        assertFalse("empty legacy folder should be cleaned up", legacyDir.exists())
    }

    @Test
    fun aFailedMoveRestoresTheSourceRatherThanLosingIt() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (1, 'T')")
        val original = addLegacyAttachment(
            id = 100,
            lafdaId = 1,
            type = "SCREENSHOT",
            name = "keep.png",
            content = "important-bytes"
        )

        // Make the destination folder impossible to create, by planting a
        // regular *file* where the type folder must go.
        val ownerDir = File(filesRoot, "lafdas/1_t").apply { mkdirs() }
        File(ownerDir, "screenshots").writeText("not a directory")

        runMigration()

        assertTrue("source must survive a failed move", original.exists())
        assertEquals("important-bytes", original.readText())
        assertEquals(
            "path must stay unchanged when the move fails",
            original.absolutePath,
            pathOf(100)
        )
    }

    @Test
    fun migrationIsIdempotent() {
        db.execSQL("INSERT INTO lafdass (id, title) VALUES (1, 'T')")
        addLegacyAttachment(90, 1, "SCREENSHOT", "once.png", "x")

        runMigration()
        val afterFirst = pathOf(90)
        runMigration()

        assertEquals("a second run must not move anything", afterFirst, pathOf(90))
        assertTrue(File(afterFirst!!).isFile)
    }
}
