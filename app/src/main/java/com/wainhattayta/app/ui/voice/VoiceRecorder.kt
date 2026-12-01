package com.wainhattayta.app.ui.voice

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Records one voice note to [file] (AAC in an .m4a container).
 * One recorder per ViewModel; it must be stopped (or cancelled) before the
 * screen goes away, or the file stays half-written on disk.
 */
class VoiceRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0

    val isRecording: Boolean get() = recorder != null

    /** True when the microphone was actually acquired. */
    fun start(file: File): Boolean {
        if (isRecording) return false
        return try {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioSamplingRate(44_100)
            rec.setAudioEncodingBitRate(128_000)
            rec.setOutputFile(file.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            outputFile = file
            startTimeMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Stops and returns the recorded length in ms (0 when nothing was recorded). */
    fun stop(): Long {
        val rec = recorder ?: return 0
        val duration = System.currentTimeMillis() - startTimeMs
        recorder = null
        outputFile = null
        return try {
            rec.stop()
            rec.release()
            duration
        } catch (_: Exception) {
            try {
                rec.release()
            } catch (_: Exception) {
            }
            0
        }
    }

    /** Stops and deletes the half-recorded file. */
    fun cancel() {
        val file = outputFile
        stop()
        file?.delete()
    }
}
