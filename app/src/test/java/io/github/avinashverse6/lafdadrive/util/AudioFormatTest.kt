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
import org.junit.Test

/** Pure JVM tests for the audio duration/file-size formatting helpers. */
class AudioFormatTest {

    @Test
    fun format_underOneMinute() {
        assertEquals("0:07", AudioMeta.format(7_000))
    }

    @Test
    fun format_minutesAndSeconds() {
        assertEquals("1:15", AudioMeta.format(75_000))
    }

    @Test
    fun format_overAnHour() {
        assertEquals("1:02:05", AudioMeta.format(3_725_000))
    }

    @Test
    fun format_zeroAndNegativeAreSafe() {
        assertEquals("0:00", AudioMeta.format(0))
        assertEquals("0:00", AudioMeta.format(-500))
    }
}
