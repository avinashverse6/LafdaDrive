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

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/** Minimal column access used while walking rows. */
interface SqlCursor {
    fun getLong(index: Int): Long
    fun getString(index: Int): String?
    fun isNull(index: Int): Boolean
}

/** The only two database operations the file migration needs. */
interface SqlExecutor {
    /** Runs [sql] and calls [onRow] once per result row. */
    fun rows(sql: String, onRow: (SqlCursor) -> Unit)

    /** Runs a statement with bind arguments. */
    fun exec(sql: String, args: Array<Any?>)
}

/** Reads a framework [Cursor]; Room's query() also returns one of these. */
private class CursorAdapter(private val cursor: Cursor) : SqlCursor {
    override fun getLong(index: Int): Long = cursor.getLong(index)
    override fun getString(index: Int): String? =
        if (cursor.isNull(index)) null else cursor.getString(index)
    override fun isNull(index: Int): Boolean = cursor.isNull(index)
}

/** Executor over a plain framework database, used by unit tests. */
class FrameworkSqlExecutor(private val db: SQLiteDatabase) : SqlExecutor {
    override fun rows(sql: String, onRow: (SqlCursor) -> Unit) {
        db.rawQuery(sql, null).use { cursor ->
            val adapter = CursorAdapter(cursor)
            while (cursor.moveToNext()) onRow(adapter)
        }
    }

    override fun exec(sql: String, args: Array<Any?>) {
        db.execSQL(sql, args)
    }
}

/** Executor over Room's [SupportSQLiteDatabase]. */
class SupportSqlExecutor(private val db: SupportSQLiteDatabase) : SqlExecutor {
    override fun rows(sql: String, onRow: (SqlCursor) -> Unit) {
        val cursor = db.query(sql)
        try {
            val adapter = CursorAdapter(cursor)
            while (cursor.moveToNext()) onRow(adapter)
        } finally {
            cursor.close()
        }
    }

    override fun exec(sql: String, args: Array<Any?>) {
        db.execSQL(sql, args)
    }
}
