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

package io.github.avinashverse6.lafdadrive

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.AndroidEntryPoint
import io.github.avinashverse6.lafdadrive.security.PinManager
import io.github.avinashverse6.lafdadrive.ui.navigation.LafdaDriveNavGraph
import io.github.avinashverse6.lafdadrive.ui.theme.LafdaDriveTheme
import javax.inject.Inject

/**
 * Launcher activity. Extends [FragmentActivity] because BiometricPrompt
 * requires a FragmentActivity host.
 *
 * If a PIN is set, the app starts on the lock screen; otherwise it goes
 * straight to the Lafda list (first run: the lock screen offers PIN setup).
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var pinManager: PinManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val startDestination = if (pinManager.isPinSet()) "lock" else "lafdass"
        setContent {
            LafdaDriveTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LafdaDriveNavGraph(startDestination = startDestination)
                }
            }
        }
    }
}
