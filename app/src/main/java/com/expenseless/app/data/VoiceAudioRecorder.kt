package com.expenseless.app.data

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.util.UUID

/**
 * Native `MediaRecorder` wrapper capturing 16 kHz mono AAC/M4A clips into app-private `cacheDir/`.
 * Enforces a 30-second max duration and provides `deleteTempFile()` for zero-persistence cleanup.
 */
class VoiceAudioRecorder(private val context: Context) {

    companion object {
        const val MAX_DURATION_MS = 30_000
        private const val SAMPLE_RATE_HZ = 16_000
        private const val BIT_RATE_BPS = 32_000
    }

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun startRecording(): File {
        stopAndRelease()
        val file = File(context.cacheDir, "voice_draft_${UUID.randomUUID()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(SAMPLE_RATE_HZ)
            setAudioEncodingBitRate(BIT_RATE_BPS)
            setAudioChannels(1)
            setMaxDuration(MAX_DURATION_MS)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        outputFile = file
        return file
    }

    fun getMaxAmplitude(): Int {
        return runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
    }

    fun stopRecording(): File? {
        val file = outputFile
        stopAndRelease()
        return file?.takeIf { it.exists() && it.length() > 0L }
    }

    fun cancelAndDelete() {
        val file = outputFile
        stopAndRelease()
        deleteTempFile(file)
    }

    private fun stopAndRelease() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
    }

    fun deleteTempFile(file: File?) {
        runCatching {
            if (file != null && file.exists()) {
                file.delete()
            }
        }
    }
}
