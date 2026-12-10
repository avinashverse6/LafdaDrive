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

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.avinashverse6.lafdadrive.MainActivity
import io.github.avinashverse6.lafdadrive.R
import io.github.avinashverse6.lafdadrive.data.storage.AttachmentStorage
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Optional "record via mic (speakerphone)" capture.
 *
 * This records whatever the microphone can hear while the phone is on
 * speakerphone. It is NOT call-audio capture: Android gives no supported
 * way to record the uplink, and this service deliberately does not try.
 * Quality depends entirely on the device, the room and the call volume,
 * which is why the UI shows an explicit warning before starting.
 *
 * While recording it runs as a foreground service with a visible,
 * ongoing notification, so the user always knows the mic is live.
 */
@AndroidEntryPoint
class MicRecordingService : Service() {

    @Inject
    lateinit var storage: AttachmentStorage

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    /** True once the file has been handed to the UI or deleted. */
    private var finished = false

    /** The Lafda this recording belongs to, from the start intent. */
    private var ownerLafdaId: Long = 0L
    private var ticker: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecording(intent.getLongExtra(EXTRA_LAFDA_ID, 0L))
            ACTION_STOP -> stopRecording(save = true)
            ACTION_CANCEL -> stopRecording(save = false)
        }
        return START_NOT_STICKY
    }

    private fun startRecording(lafdaId: Long) {
        if (recorder != null) return
        ownerLafdaId = lafdaId
        // Record into a scratch folder: the owning Lafda is only known
        // once the finished file is handed back to the UI, which adopts it
        // into the record's voice_notes/ folder.
        val scratch = File(storage.filesRoot(), "recording_tmp").apply { mkdirs() }
        val file = File(scratch, "mic_${System.currentTimeMillis()}.m4a")
        @Suppress("DEPRECATION")
        val mediaRecorder = MediaRecorder()
        val started = runCatching {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setAudioEncodingBitRate(96_000)
            mediaRecorder.setAudioSamplingRate(44_100)
            mediaRecorder.setOutputFile(file.absolutePath)
            mediaRecorder.prepare()
            mediaRecorder.start()
        }.isSuccess

        if (!started) {
            runCatching { mediaRecorder.release() }
            runCatching { file.delete() }
            stopSelf()
            return
        }

        recorder = mediaRecorder
        outputFile = file
        finished = false
        RecordingState.update(
            active = true,
            file = file,
            elapsedMs = 0L,
            lafdaId = ownerLafdaId
        )
        startForegroundSafely()
        ticker = scope.launch {
            var elapsed = 0L
            while (true) {
                delay(1000)
                elapsed += 1000
                RecordingState.update(
                    active = true,
                    file = outputFile,
                    elapsedMs = elapsed,
                    lafdaId = ownerLafdaId
                )
                notifyOngoing(elapsed)
            }
        }
    }

    private fun stopRecording(save: Boolean) {
        ticker?.cancel()
        ticker = null
        val mediaRecorder = recorder
        recorder = null
        if (mediaRecorder != null) {
            runCatching { mediaRecorder.stop() }
            runCatching { mediaRecorder.release() }
        }
        val file = outputFile
        outputFile = null
        val kept = if (save && file != null && file.exists() && file.length() > 0) file else {
            runCatching { file?.delete() }
            null
        }
        finished = true
        RecordingState.update(
            active = false,
            file = kept,
            elapsedMs = 0L,
            lafdaId = ownerLafdaId
        )
        stopForegroundCompat()
        stopSelf()
    }

    private fun startForegroundSafely() {
        val notification = buildNotification(elapsedMs = 0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notifyOngoing(elapsedMs: Long) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification(elapsedMs)) }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun buildNotification(elapsedMs: Long): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MicRecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val seconds = elapsedMs / 1000
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic_notification)
            .setContentTitle("Recording via mic")
            .setContentText("Speakerphone capture · ${seconds / 60}:${"%02d".format(seconds % 60)}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openApp)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.mic_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.mic_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        ticker?.cancel()
        scope.cancel()
        val wasRecording = recorder != null
        val mediaRecorder = recorder
        recorder = null
        if (mediaRecorder != null) {
            runCatching { mediaRecorder.stop() }
            runCatching { mediaRecorder.release() }
        }
        // Torn down without an explicit stop: discard the partial file so
        // no orphaned recording appears in the timeline.
        if (!finished && wasRecording) {
            runCatching { outputFile?.delete() }
            outputFile = null
            RecordingState.update(active = false, file = null, elapsedMs = 0L, lafdaId = ownerLafdaId)
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "io.github.avinashverse6.lafdadrive.START_MIC"
        const val ACTION_STOP = "io.github.avinashverse6.lafdadrive.STOP_MIC"
        const val ACTION_CANCEL = "io.github.avinashverse6.lafdadrive.CANCEL_MIC"
        const val EXTRA_LAFDA_ID = "lafda_id"

        private const val CHANNEL_ID = "mic_recording"
        private const val NOTIFICATION_ID = 4201

        fun startIntent(context: Context, lafdaId: Long): Intent =
            Intent(context, MicRecordingService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_LAFDA_ID, lafdaId)

        fun stopIntent(context: Context): Intent =
            Intent(context, MicRecordingService::class.java).setAction(ACTION_STOP)

        fun cancelIntent(context: Context): Intent =
            Intent(context, MicRecordingService::class.java).setAction(ACTION_CANCEL)
    }
}

/** Snapshot of the mic recording, exposed to the UI. */
data class RecordingStateSnapshot(
    val active: Boolean = false,
    val file: File? = null,
    val elapsedMs: Long = 0L,
    /** Lafda the recording belongs to, so it lands in the right folder. */
    val lafdaId: Long = 0L
)

/**
 * Process-wide recording state. The service writes it, the Compose
 * screen reads it, so the UI can show the timer and offer "stop & save".
 */
object RecordingState {

    private val _state = MutableStateFlow(RecordingStateSnapshot())
    val state: StateFlow<RecordingStateSnapshot> = _state.asStateFlow()

    fun update(active: Boolean, file: File?, elapsedMs: Long, lafdaId: Long = 0L) {
        _state.value = RecordingStateSnapshot(
            active = active,
            file = file,
            elapsedMs = elapsedMs,
            lafdaId = lafdaId
        )
    }

    fun clear() {
        _state.value = RecordingStateSnapshot()
    }
}
