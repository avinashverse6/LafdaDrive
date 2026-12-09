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

package io.github.avinashverse6.lafdadrive.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Date formatting helpers (java.time is available from API 26). */
object DateFormat {

    private val dayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy")

    private val dayKeyFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /** "09 Dec 2026" */
    fun day(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .format(dayFormatter)

    /** "2026-12-09" - used as a stable grouping key for the timeline. */
    fun dayKey(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .format(dayKeyFormatter)
}
