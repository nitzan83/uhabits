/*
 * Copyright (C) 2016-2025 Álinson Santos Xavier <git@axavier.org>
 *
 * This file is part of Loop Habit Tracker.
 *
 * Loop Habit Tracker is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by the
 * Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * Loop Habit Tracker is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 *
 * You should have received a copy of the GNU General Public License along
 * with this program. If not, see <http://www.gnu.org/licenses/>.
 */

package org.isoron.platform.io

import cnames.structs.sqlite3
import cnames.structs.sqlite3_stmt
import csqlite.SQLITE_DONE
import csqlite.SQLITE_NULL
import csqlite.SQLITE_OK
import csqlite.SQLITE_ROW
import csqlite.sqlite3_bind_int
import csqlite.sqlite3_bind_null
import csqlite.sqlite3_busy_timeout
import csqlite.sqlite3_clear_bindings
import csqlite.sqlite3_close
import csqlite.sqlite3_column_double
import csqlite.sqlite3_column_int
import csqlite.sqlite3_column_int64
import csqlite.sqlite3_column_text
import csqlite.sqlite3_column_type
import csqlite.sqlite3_errmsg
import csqlite.sqlite3_finalize
import csqlite.sqlite3_next_stmt
import csqlite.sqlite3_open
import csqlite.sqlite3_prepare_v2
import csqlite.sqlite3_reset
import csqlite.sqlite3_step
import csqlite.uhabits_sqlite3_bind_double
import csqlite.uhabits_sqlite3_bind_int64
import csqlite.uhabits_sqlite3_bind_text
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocPointerTo
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value

/**
 * sqlite3 [Database] for Apple targets. System libsqlite3, no third-party wrapper.
 * Bind indices are 1-based and column indices are 0-based, matching [JavaDatabase].
 */
@OptIn(ExperimentalForeignApi::class)
class IosDatabase(private val db: CPointer<sqlite3>) : Database {
    override fun prepareStatement(sql: String): PreparedStatement {
        return memScoped {
            val out = allocPointerTo<sqlite3_stmt>()
            val rc = sqlite3_prepare_v2(db, sql, -1, out.ptr, null)
            if (rc != SQLITE_OK) fail(rc, sql)
            val stmt = out.value ?: fail(rc, sql)
            IosPreparedStatement(db, stmt)
        }
    }

    override fun close() {
        // JDBC closes statements with the connection. sqlite3_close returns
        // SQLITE_BUSY while any prepared statement is still open, which is how
        // the repository tests leave the database.
        var stmt = sqlite3_next_stmt(db, null)
        while (stmt != null) {
            val next = sqlite3_next_stmt(db, stmt)
            sqlite3_finalize(stmt)
            stmt = next
        }
        val rc = sqlite3_close(db)
        if (rc != SQLITE_OK) fail(rc, "close")
    }

    private fun fail(rc: Int, sql: String): Nothing {
        val message = sqlite3_errmsg(db)?.toKString() ?: "sqlite error $rc"
        val text = "sqlite ($rc) $message [$sql]"
        println(text)
        error(text)
    }
}

@OptIn(ExperimentalForeignApi::class)
private class IosPreparedStatement(
    private val db: CPointer<sqlite3>,
    private val stmt: CPointer<sqlite3_stmt>
) : PreparedStatement {
    override fun step(): StepResult {
        return when (val rc = sqlite3_step(stmt)) {
            SQLITE_ROW -> StepResult.ROW
            SQLITE_DONE -> StepResult.DONE
            else -> fail(rc)
        }
    }

    override fun getInt(index: Int): Int = sqlite3_column_int(stmt, index)

    override fun getLong(index: Int): Long = sqlite3_column_int64(stmt, index)

    override fun getReal(index: Int): Double = sqlite3_column_double(stmt, index)

    override fun getText(index: Int): String {
        return getTextOrNull(index) ?: error("NULL at column $index")
    }

    override fun getIntOrNull(index: Int): Int? {
        if (isNull(index)) return null
        return sqlite3_column_int(stmt, index)
    }

    override fun getLongOrNull(index: Int): Long? {
        if (isNull(index)) return null
        return sqlite3_column_int64(stmt, index)
    }

    override fun getRealOrNull(index: Int): Double? {
        if (isNull(index)) return null
        return sqlite3_column_double(stmt, index)
    }

    override fun getTextOrNull(index: Int): String? {
        if (isNull(index)) return null
        val text = sqlite3_column_text(stmt, index) ?: return null
        return text.reinterpret<ByteVar>().toKString()
    }

    override fun bindInt(index: Int, value: Int) {
        checkBind(sqlite3_bind_int(stmt, index, value))
    }

    override fun bindLong(index: Int, value: Long) {
        val hi = (value ushr 32).toInt()
        val lo = value.toInt()
        checkBind(uhabits_sqlite3_bind_int64(stmt, index, hi, lo))
    }

    override fun bindReal(index: Int, value: Double) {
        val bits = value.toBits()
        val hi = (bits ushr 32).toInt()
        val lo = bits.toInt()
        checkBind(uhabits_sqlite3_bind_double(stmt, index, hi, lo))
    }

    override fun bindText(index: Int, value: String) {
        checkBind(uhabits_sqlite3_bind_text(stmt, index, value))
    }

    override fun bindNull(index: Int) {
        checkBind(sqlite3_bind_null(stmt, index))
    }

    override fun reset() {
        val rc = sqlite3_reset(stmt)
        if (rc != SQLITE_OK) fail(rc)
        val cleared = sqlite3_clear_bindings(stmt)
        if (cleared != SQLITE_OK) fail(cleared)
    }

    override fun finalize() {
        sqlite3_finalize(stmt)
    }

    private fun isNull(index: Int): Boolean = sqlite3_column_type(stmt, index) == SQLITE_NULL

    private fun checkBind(rc: Int) {
        if (rc != SQLITE_OK) fail(rc)
    }

    private fun fail(rc: Int): Nothing {
        val message = sqlite3_errmsg(db)?.toKString() ?: "sqlite error $rc"
        val text = "sqlite ($rc) $message"
        println(text)
        error(text)
    }
}

@OptIn(ExperimentalForeignApi::class)
class IosDatabaseOpener : DatabaseOpener {
    override fun open(path: String): Database {
        return memScoped {
            val out = allocPointerTo<sqlite3>()
            val rc = sqlite3_open(path, out.ptr)
            val db = out.value
            if (db == null) error("sqlite3_open returned a null handle for $path")
            if (rc != SQLITE_OK) {
                val message = sqlite3_errmsg(db)?.toKString() ?: "sqlite error $rc"
                sqlite3_close(db)
                error("sqlite ($rc) $message [$path]")
            }
            sqlite3_busy_timeout(db, 5_000)
            IosDatabase(db)
        }
    }
}
