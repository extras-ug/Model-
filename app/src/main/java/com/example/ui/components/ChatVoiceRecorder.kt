package com.example.ui.components

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Lightweight AAC/M4A voice note recorder for WhatsApp-style audio messages.
 * Records at 64 kbps / 22.05 kHz so 60s of speech stays compact (~480 KB) for realtime sync.
 */
class ChatVoiceRecorder {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun start(context: Context): Result<File> = runCatching {
        stopSilently()
        val dir = File(context.cacheDir, "chat_media").apply { mkdirs() }
        val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioSamplingRate(22050)
        mr.setAudioEncodingBitRate(64000)
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        outputFile = file
        startTimeMs = System.currentTimeMillis()
        file
    }

    fun elapsedMs(): Long =
        if (startTimeMs > 0L) (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L) else 0L

    fun stopAndFinalize(): Pair<File, Long>? {
        val mr = recorder ?: return null
        val file = outputFile
        val duration = elapsedMs().coerceAtLeast(500L)
        recorder = null
        outputFile = null
        startTimeMs = 0L
        return try {
            mr.stop()
            mr.release()
            if (file != null && file.exists() && file.length() > 0L) {
                file to duration
            } else {
                null
            }
        } catch (_: Exception) {
            runCatching { mr.release() }
            runCatching { file?.delete() }
            null
        }
    }

    fun cancel() {
        val file = outputFile
        stopSilently()
        runCatching { file?.delete() }
    }

    private fun stopSilently() {
        val mr = recorder
        recorder = null
        outputFile = null
        startTimeMs = 0L
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
    }
}
