package com.example.ai

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.io.IOException

class AudioRecorderHelper(private val context: Context) {

    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun startRecording(fileName: String): File? {
        outputFile = File(context.cacheDir, "$fileName.m4a")
        
        mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        mediaRecorder?.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16000)
            setAudioEncodingBitRate(24000)
            setAudioChannels(1)
            setOutputFile(outputFile?.absolutePath)
            
            try {
                prepare()
                start()
                return outputFile
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return null
    }

    fun getAmplitudeNormalized(): Float {
        return try {
            val amp = mediaRecorder?.maxAmplitude ?: 0
            if (amp <= 0) 0f
            else (kotlin.math.sqrt(amp / 32767.0) * 1.4).coerceIn(0.0, 1.0).toFloat()
        } catch (_: Exception) {
            0f
        }
    }

    fun stopRecording(): String? {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        mediaRecorder = null
        return outputFile?.let { file ->
            if (file.exists()) {
                val bytes = file.readBytes()
                android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            } else {
                null
            }
        }
    }
}
