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

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType
import io.github.avinashverse6.lafdadrive.util.Hashing
import java.io.File
import java.io.FileInputStream

/**
 * Schema migrations. Kept out of the Hilt module so they can be unit
 * tested against a real (in-memory) SQLite database.
 */
object Migrations {

    /**
     * v1 -> v2: audio import. Attachments gained a nullable profileId
     * (audio can belong to a person instead of a Lafda), the original
     * file name and the audio duration.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE attachments ADD COLUMN profileId INTEGER")
            db.execSQL("ALTER TABLE attachments ADD COLUMN displayName TEXT")
            db.execSQL("ALTER TABLE attachments ADD COLUMN durationMs INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_attachments_profileId " +
                    "ON attachments (profileId)"
            )
        }
    }

    /**
     * v2 -> v3: attachments move from the flat `files/attachments` folder
     * into per-record, per-type folders.
     *
     * The database part is only bookkeeping (nothing to add), but the file
     * move is real: each existing file is moved, its SHA-256 is recomputed
     * at the destination and compared with the stored digest, and the row
     * is only updated when they match. If anything fails - the source is
     * gone, the digest differs, the move errors - the row keeps its old
     * path and the old file is left exactly where it was. Data loss is
     * never an option here.
     *
     * [filesRoot] is the app's private files directory; the move runs
     * inside the migration so a half-migrated state cannot be observed.
     */
    fun migration2to3(filesRoot: File): Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            moveFilesIntoOwnerFolders(db, filesRoot)
        }
    }

    /**
     * Re-homes every attachment that still points into the legacy flat
     * folder. Safe to call more than once: rows already moved are skipped
     * because their path no longer sits under `attachments/`.
     */
    internal fun moveFilesIntoOwnerFolders(db: SupportSQLiteDatabase, filesRoot: File) {
        runMove(SupportSqlExecutor(db), filesRoot)
    }

    /**
     * The actual move, written against [SqlExecutor] so it can be unit
     * tested with a plain android.database.sqlite.SQLiteDatabase (the
     * AndroidX Framework wrapper class is internal to its library).
     */
    internal fun moveFiles(db: SqlExecutor, filesRoot: File) = runMove(db, filesRoot)

    private fun runMove(db: SqlExecutor, filesRoot: File) {
        val legacyDir = File(filesRoot, LEGACY_FOLDER)

        // Owner titles are needed for the cosmetic part of the folder name.
        val lafdaTitles = mutableMapOf<Long, String>()
        db.rows("SELECT id, title FROM lafdass") { cursor ->
            lafdaTitles[cursor.getLong(0)] = cursor.getString(1) ?: ""
        }
        val profileNames = mutableMapOf<Long, String>()
        db.rows("SELECT id, name FROM profiles") { cursor ->
            profileNames[cursor.getLong(0)] = cursor.getString(1) ?: ""
        }

        data class Row(
            val id: Long,
            val lafdaId: Long,
            val profileId: Long?,
            val type: String,
            val filePath: String?,
            val sha256: String,
            val displayName: String?,
            val caption: String
        )

        val rows = mutableListOf<Row>()
        db.rows(
            "SELECT id, lafdaId, profileId, type, filePath, sha256, displayName, caption " +
                "FROM attachments"
        ) { cursor ->
                rows += Row(
                    id = cursor.getLong(0),
                    lafdaId = cursor.getLong(1),
                    profileId = if (cursor.isNull(2)) null else cursor.getLong(2),
                    type = cursor.getString(3) ?: "",
                    filePath = if (cursor.isNull(4)) null else cursor.getString(4),
                    sha256 = cursor.getString(5) ?: "",
                    displayName = if (cursor.isNull(6)) null else cursor.getString(6),
                    caption = cursor.getString(7) ?: ""
                )
        }

        for (row in rows) {
            val path = row.filePath ?: continue
            val source = File(path)
            // Only migrate files that actually live in the legacy folder.
            if (!source.isFile || !isInside(source, legacyDir)) continue

            val owner = ownerFor(
                lafdaId = row.lafdaId,
                profileId = row.profileId,
                lafdaTitles = lafdaTitles,
                profileNames = profileNames
            ) ?: continue
            val type = runCatching { AttachmentType.valueOf(row.type) }.getOrNull() ?: continue
            val subFolder = AttachmentFolders.forType(type) ?: continue

            val ownerDir = File(
                File(filesRoot, StoragePaths.rootFor(owner)),
                StoragePaths.ownerFolderName(owner)
            )
            val typeDir = File(ownerDir, subFolder)
            if (!typeDir.exists() && !typeDir.mkdirs()) continue

            val destination = File(typeDir, source.name)
            if (destination.exists() && destination.absolutePath != source.absolutePath) {
                // Name clash with an already-migrated file: keep both by
                // giving this one a unique name.
                val unique = uniqueName(typeDir, source.name)
                if (!moveVerified(source, unique, row.sha256)) continue
                updatePath(db, row.id, unique.absolutePath)
                continue
            }

            if (!moveVerified(source, destination, row.sha256)) continue
            updatePath(db, row.id, destination.absolutePath)
        }

        // The legacy folder is only removed when it is completely empty;
        // anything we could not move stays put.
        runCatching {
            val leftovers = legacyDir.listFiles()?.toList().orEmpty()
            if (leftovers.isEmpty()) legacyDir.delete()
        }
    }

    /**
     * A row belongs to a Profile when it carries a profileId, otherwise to
     * a Lafda. Titles are only cosmetic; ids drive the folder name.
     */
    private fun ownerFor(
        lafdaId: Long,
        profileId: Long?,
        lafdaTitles: Map<Long, String>,
        profileNames: Map<Long, String>
    ): StorageOwner? = when {
        profileId != null && profileId > 0 ->
            StorageOwner.Profile(profileId, profileNames[profileId] ?: "")
        lafdaId > 0 -> StorageOwner.Lafda(lafdaId, lafdaTitles[lafdaId] ?: "")
        else -> null
    }

    private fun uniqueName(dir: File, name: String): File {
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var candidate = File(dir, name)
        var counter = 1
        while (candidate.exists()) {
            val suffix = if (ext.isEmpty()) "" else ".$ext"
            candidate = File(dir, "${base}_$counter$suffix")
            counter++
        }
        return candidate
    }

    /**
     * Moves [source] to [destination] and verifies the SHA-256 at the
     * destination. On any failure the destination is removed, the source
     * is restored if it was already moved, and false is returned.
     */
    private fun moveVerified(source: File, destination: File, expectedSha: String): Boolean {
        val originalSha = runCatching { sha256(source) }.getOrNull() ?: return false
        if (expectedSha.isNotEmpty() && originalSha != expectedSha) {
            // The file on disk does not match the database; leave it alone
            // rather than move a file we cannot vouch for.
            return false
        }

        // Rename is atomic on one volume. If it fails we copy instead, and
        // only delete the source once the copy has verified.
        val renamed = runCatching { source.renameTo(destination) }.getOrDefault(false)
        if (!renamed) {
            val copied = runCatching {
                source.copyTo(destination, overwrite = true)
            }.isSuccess
            if (!copied) {
                runCatching { destination.delete() }
                return false
            }
        }

        val destinationSha = runCatching { sha256(destination) }.getOrNull()
        if (destinationSha == null || destinationSha != originalSha) {
            // Verification failed: put things back exactly as they were.
            // A rename moved the source away, so move it back before
            // deleting anything.
            if (renamed) {
                runCatching { destination.renameTo(source) }
            } else {
                runCatching { destination.delete() }
            }
            return false
        }

        // Verified at the destination; the old copy (if any) can go.
        if (source.exists() && source.absolutePath != destination.absolutePath) {
            runCatching { source.delete() }
        }
        return true
    }

    private fun updatePath(db: SqlExecutor, id: Long, newPath: String) {
        db.exec("UPDATE attachments SET filePath = ? WHERE id = ?", arrayOf(newPath, id))
    }

    private fun isInside(file: File, dir: File): Boolean = runCatching {
        file.canonicalPath.startsWith(dir.canonicalPath + File.separator)
    }.getOrDefault(false)

    private fun sha256(file: File): String =
        FileInputStream(file).use { Hashing.sha256Hex(it) }

    const val LEGACY_FOLDER = "attachments"
}
