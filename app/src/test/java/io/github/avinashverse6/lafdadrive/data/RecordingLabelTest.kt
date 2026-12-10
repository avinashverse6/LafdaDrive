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

package io.github.avinashverse6.lafdadrive.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The file-size and duration labels shown in the importer list.
 * Deliberately pure JVM so they run without an Android device.
 */
class RecordingLabelTest {

    @Test
    fun fileSize_zero() {
        assertEquals("0 B", formatFileSize(0))
    }

    @Test
    fun fileSize_bytes() {
        assertEquals("512 B", formatFileSize(512))
    }

    @Test
    fun fileSize_kilobytes() {
        assertEquals("1.0 KB", formatFileSize(1024))
    }

    @Test
    fun fileSize_megabytes() {
        assertEquals("1.5 MB", formatFileSize(1024L * 1024L * 3 / 2))
    }

    @Test
    fun duration_unknownShowsDash() {
        assertEquals("—", recordingDuration(0))
    }

    @Test
    fun duration_knownIsFormatted() {
        assertEquals("2:03", recordingDuration(123_000))
    }

    @Test
    fun date_unknownIsLabelled() {
        assertEquals("Unknown date", formatRecordingDate(0))
    }
}
