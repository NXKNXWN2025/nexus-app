package com.example.ai

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class TtsPlayer(private val context: Context) : TextToSpeech.OnInitListener {
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var isTtsInitialized = false
    private var pendingTextToSpeak: String? = null
    private var onStartCallback: (() -> Unit)? = null
    private var onCompletionCallback: (() -> Unit)? = null

    init {
        try {
            tts = TextToSpeech(context, this)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("es", "ES"))
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                isTtsInitialized = true
                
                // Try to find a high-quality neural/network voice for a more human-like experience
                try {
                    val voices = tts?.voices
                    val bestVoice = voices?.filter { it.locale.language == "es" }
                        ?.sortedWith(compareByDescending<android.speech.tts.Voice> { 
                            it.name.contains("neural", ignoreCase = true) 
                        }.thenByDescending { 
                            it.name.contains("network", ignoreCase = true)
                        }.thenByDescending {
                            it.name.contains("-x-") // Google's enhanced voices
                        })
                        ?.firstOrNull()
                    
                    if (bestVoice != null) {
                        tts?.voice = bestVoice
                    }
                } catch (e: Exception) {}

                tts?.setPitch(1.05f) // Slightly higher for clarity and less 'deep-robot' feel
                tts?.setSpeechRate(0.95f) // Minimal slowdown for more natural articulation
                
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onStartCallback?.invoke()
                    }

                    override fun onDone(utteranceId: String?) {
                        onCompletionCallback?.invoke()
                    }

                    @Deprecated("Deprecated in Java", ReplaceWith("onCompletionCallback?.invoke()"))
                    override fun onError(utteranceId: String?) {
                        onCompletionCallback?.invoke()
                    }
                })

                pendingTextToSpeak?.let {
                    speakAlternative(it, onStartCallback ?: {}, onCompletionCallback ?: {})
                    pendingTextToSpeak = null
                }
            }
        }
    }

    private fun triggerMicroHaptic() {
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
                val hapticEnabled = prefs.getBoolean("tts_haptic_feedback", true)
                if (hapticEnabled) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        vibrator.vibrate(android.os.VibrationEffect.createOneShot(120, 160))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(120)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun playAudioBytes(audioBytes: ByteArray, onCompletion: () -> Unit = {}) {
        stop()
        try {
            val tempFile = File(context.cacheDir, "tts_temp_audio.mp3")
            val fos = FileOutputStream(tempFile)
            fos.write(audioBytes)
            fos.close()

            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .build()
                )
                setDataSource(tempFile.absolutePath)
                prepare()
                setOnCompletionListener {
                    onCompletion()
                }
                start()
            }
            triggerMicroHaptic()
        } catch (e: Exception) {
            e.printStackTrace()
            onCompletion()
        }
    }

    fun playAudioBase64(base64Content: String, onCompletion: () -> Unit = {}) {
        try {
            val audioBytes = Base64.decode(base64Content, Base64.DEFAULT)
            playAudioBytes(audioBytes, onCompletion)
        } catch (e: Exception) {
            e.printStackTrace()
            onCompletion()
        }
    }

    fun speakAlternative(
        text: String,
        onStart: () -> Unit = {},
        onCompletion: () -> Unit = {}
    ) {
        // Stop any current playback first
        mediaPlayer?.let {
            if (it.isPlaying) {
                it.stop()
            }
            it.release()
        }
        mediaPlayer = null

        onStartCallback = onStart
        onCompletionCallback = onCompletion
        
        if (isTtsInitialized && tts != null) {
            val params = android.os.Bundle()
            params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "NEXUS_SPEECH")
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                val audioAttributes = android.media.AudioAttributes.Builder()
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .build()
                tts?.setAudioAttributes(audioAttributes)
            }
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "NEXUS_SPEECH")
            triggerMicroHaptic()
        } else {
            pendingTextToSpeak = text
        }
    }

    fun stop() {
        mediaPlayer?.let {
            if (it.isPlaying) {
                it.stop()
            }
            it.release()
        }
        mediaPlayer = null
        
        try {
            if (tts?.isSpeaking == true) {
                tts?.stop()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        onCompletionCallback?.invoke()
    }

    fun release() {
        stop()
        try {
            tts?.shutdown()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
