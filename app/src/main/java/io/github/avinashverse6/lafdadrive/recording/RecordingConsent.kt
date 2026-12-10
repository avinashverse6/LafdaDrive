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

package io.github.avinashverse6.lafdadrive.recording

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One-time consent gate shown before ANY call-recording feature is
 * reachable (folder import and the optional mic capture).
 *
 * Recording another person without their knowledge is illegal in many
 * places. The app states that plainly once, records that the user has
 * seen it, and never records anything itself until then.
 */
@Singleton
class RecordingConsent @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** True once the user has read and accepted the notice. */
    fun isAccepted(): Boolean = prefs.getBoolean(KEY_ACCEPTED, false)

    fun accept() {
        prefs.edit().putBoolean(KEY_ACCEPTED, true).apply()
    }

    /** Lets the user re-read the notice from the importer screen. */
    fun reset() {
        prefs.edit().putBoolean(KEY_ACCEPTED, false).apply()
    }

    companion object {
        private const val PREFS_NAME = "lafdadrive_recording_consent"
        private const val KEY_ACCEPTED = "notice_accepted"

        /** The exact wording shown in the dialog. */
        val NOTICE_POINTS: List<String> = listOf(
            "Recording someone without their knowledge or consent is illegal " +
                "in many countries and may be a criminal offence.",
            "LafdaDrive never starts a recording on its own: you must press " +
                "record, or pick a file yourself.",
            "Use this only for your own personal records, and only where " +
                "recording is lawful for you.",
            "Call audio itself cannot be captured by normal Android apps. " +
                "Mic mode records what the microphone hears on speakerphone, " +
                "so quality is not guaranteed.",
            "Everything stays on this device: no server, no upload, no analytics."
        )
    }
}
