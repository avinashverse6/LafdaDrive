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

package io.github.avinashverse6.lafdadrive.ui.components

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.avinashverse6.lafdadrive.data.local.entity.Attachment
import io.github.avinashverse6.lafdadrive.data.local.entity.AttachmentType
import io.github.avinashverse6.lafdadrive.util.AudioMeta
import io.github.avinashverse6.lafdadrive.util.rememberSampledBitmap

/**
 * Renders one attachment in the Lafda timeline: image, video, voice
 * player, link or note, with caption, SHA-256 fingerprint and delete.
 */
@Composable
fun AttachmentItem(
    attachment: Attachment,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = typeLabel(attachment.type),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete attachment")
                }
            }

            when (attachment.type) {
                AttachmentType.SCREENSHOT -> {
                    val bitmap = rememberSampledBitmap(attachment.filePath)
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = attachment.caption.ifBlank { "Screenshot" },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text("Image file missing", style = MaterialTheme.typography.bodySmall)
                    }
                }
                AttachmentType.VIDEO -> {
                    attachment.filePath?.let { path ->
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoPath(path)
                                    setMediaController(MediaController(ctx))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                        )
                    }
                }
                AttachmentType.VOICE, AttachmentType.CALL_RECORDING -> {
                    attachment.filePath?.let { path ->
                        VoicePlayer(
                            path = path,
                            displayName = attachment.displayName,
                            durationMs = attachment.durationMs
                        )
                    }
                }
                AttachmentType.LINK -> {
                    val context = LocalContext.current
                    attachment.linkUrl?.let { url ->
                        Text(
                            text = url,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        )
                    }
                }
                AttachmentType.NOTE -> {
                    attachment.noteText?.let { note ->
                        Text(text = note, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (attachment.caption.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(text = attachment.caption, style = MaterialTheme.typography.bodyMedium)
            }
            if (attachment.sha256.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "SHA-256: ${attachment.sha256.take(16)}…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun VoicePlayer(path: String, displayName: String?, durationMs: Long) {
    var playing by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(path) {
        onDispose {
            player?.release()
            player = null
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = {
                if (playing) {
                    player?.pause()
                    playing = false
                } else {
                    val ready = player
                    if (ready != null) {
                        ready.start()
                        playing = true
                    } else {
                        // Build the player lazily; a corrupt/missing file
                        // must not crash the timeline.
                        val created = runCatching {
                            MediaPlayer().apply {
                                setDataSource(path)
                                prepare()
                                setOnCompletionListener { playing = false }
                            }
                        }.getOrNull()
                        if (created != null) {
                            player = created
                            created.start()
                            playing = true
                        }
                    }
                }
            },
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) "Pause voice note" else "Play voice note"
            )
        }
        Column {
            Text(
                text = displayName ?: "Voice note",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (durationMs > 0) {
                Text(
                    text = AudioMeta.format(durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun typeLabel(type: AttachmentType): String = when (type) {
    AttachmentType.SCREENSHOT -> "Screenshot"
    AttachmentType.VOICE -> "Audio"
    AttachmentType.CALL_RECORDING -> "Call recording"
    AttachmentType.VIDEO -> "Video"
    AttachmentType.LINK -> "Link"
    AttachmentType.NOTE -> "Note"
}
