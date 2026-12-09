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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagsTest {

    @Test
    fun normalize_trimsLowercasesAndDedupes() {
        assertEquals("drama, twitter", Tags.normalize(" Drama, ,drama, Twitter "))
    }

    @Test
    fun normalize_emptyInputGivesEmptyString() {
        assertEquals("", Tags.normalize(" , ,"))
    }

    @Test
    fun parse_splitsStoredValue() {
        assertEquals(listOf("drama", "twitter"), Tags.parse("drama, twitter"))
    }

    @Test
    fun parse_emptyGivesEmptyList() {
        assertTrue(Tags.parse("").isEmpty())
    }
}
