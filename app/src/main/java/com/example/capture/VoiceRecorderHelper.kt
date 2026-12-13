package com.example.capture

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    var isRecording: Boolean = false
        private set

    fun startRecording(): Result<Unit> = runCatching {
        release()
        val file = File(context.cacheDir, "lifeloop_voice_${System.currentTimeMillis()}.m4a")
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
            setAudioEncodingBitRate(64_000)
            setAudioSamplingRate(22_050)
            setMaxDuration(60_000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        outputFile = file
        recorder = mr
        isRecording = true
    }

    fun stopAndReadBytes(): Result<ByteArray> = runCatching {
        val mr = recorder ?: error("No active recording.")
        val file = outputFile ?: error("Missing audio file.")
        try {
            mr.stop()
        } finally {
            mr.release()
            recorder = null
            isRecording = false
        }
        val bytes = file.readBytes()
        file.delete()
        outputFile = null
        if (bytes.isEmpty()) error("Recorded voice note was empty.")
        if (bytes.size > 10 * 1024 * 1024) error("Voice note exceeded 10 MB limit.")
        bytes
    }

    fun release() {
        runCatching {
            recorder?.apply {
                if (isRecording) stop()
                release()
            }
        }
        recorder = null
        isRecording = false
        outputFile?.delete()
        outputFile = null
    }
}
