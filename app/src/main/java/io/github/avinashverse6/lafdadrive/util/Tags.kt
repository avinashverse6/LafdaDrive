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

/**
 * Tags are stored on a Lafda as a single comma-separated string.
 * This object normalises user input and parses the stored value.
 */
object Tags {

    /** " Drama, ,drama, Twitter " -> "drama, twitter" */
    fun normalize(raw: String): String =
        raw.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(", ")

    /** "drama, twitter" -> ["drama", "twitter"] */
    fun parse(stored: String): List<String> =
        stored.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
