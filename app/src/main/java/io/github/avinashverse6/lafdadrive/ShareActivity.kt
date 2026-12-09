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

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import io.github.avinashverse6.lafdadrive.security.PinManager
import io.github.avinashverse6.lafdadrive.ui.lock.LockScreen
import io.github.avinashverse6.lafdadrive.ui.share.ShareScreen
import io.github.avinashverse6.lafdadrive.ui.theme.LafdaDriveTheme
import javax.inject.Inject

/**
 * Share-sheet target. Other apps can share images, videos or text/links
 * here; the user picks a Lafda and the content is copied into private
 * storage, hashed (SHA-256) and attached to that Lafda.
 */
@AndroidEntryPoint
class ShareActivity : ComponentActivity() {

    @Inject
    lateinit var pinManager: PinManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uris = parseSharedUris(intent)
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        // Sharing in must not be a way around the lock: if a PIN is set,
        // require it before showing any Lafda titles.
        val requiresUnlock = pinManager.isPinSet()
        setContent {
            LafdaDriveTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var unlocked by remember { mutableStateOf(!requiresUnlock) }
                    if (!unlocked) {
                        LockScreen(
                            setupMode = false,
                            onUnlocked = { unlocked = true }
                        )
                    } else {
                        ShareScreen(
                            uris = uris,
                            sharedText = sharedText,
                            onDone = { finish() }
                        )
                    }
                }
            }
        }
    }

    private fun parseSharedUris(intent: Intent): List<Uri> {
        val result = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { result += it }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { result += it }
            }
        }
        return result
    }
}
