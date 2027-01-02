package com.example.ai

import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Cliente WebSocket v1beta para sesiones de voz bidireccional en tiempo real.
 * Soporta reanudación automática (`sessionResumptionUpdate` + `goAway`),
 * inyección de historial de conversación (`clientContent`) y manejo de cierre.
 */
class GeminiLiveClient(
    private val onAudioReceived: (ByteArray) -> Unit,
    private val onUserTranscript: (String) -> Unit = {},
    private val onAiTranscript: (String) -> Unit = {},
    private val onInterrupted: () -> Unit = {},
    private val onConnected: () -> Unit = {},
    private val onSessionResumptionHandle: (String) -> Unit = {},
    private val onGoAway: (String?) -> Unit = {},
    private val onError: (String) -> Unit = {},
    private val onDisconnected: (Int, String) -> Unit = { _, _ -> },
    private val onTurnComplete: () -> Unit = {}
) {
    private var webSocket: WebSocket? = null
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .connectTimeout(25, TimeUnit.SECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    fun connectWithToken(wsUrl: String, setupMessageJson: String?) {
        disconnect()
        if (wsUrl.isBlank()) {
            onError("No se recibió dirección de conexión para la sesión de voz.")
            return
        }

        val request = Request.Builder()
            .url(wsUrl)
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (webSocket !== this@GeminiLiveClient.webSocket) return
                if (!setupMessageJson.isNullOrBlank()) {
                    webSocket.send(setupMessageJson)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== this@GeminiLiveClient.webSocket) return
                handleIncomingMessage(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (webSocket !== this@GeminiLiveClient.webSocket) return
                handleIncomingMessage(bytes.utf8())
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== this@GeminiLiveClient.webSocket) return
                onDisconnected(code, reason)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== this@GeminiLiveClient.webSocket) return
                val detail = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Error de conexión con la sesión de voz."
                onError(detail)
            }
        })
    }

    /**
     * Envía audio PCM 16 kHz, 16-bit LE, mono usando el esquema oficial v1beta realtimeInput.audio.
     */
    fun sendRealtimeAudio(pcmData: ByteArray) {
        if (pcmData.isEmpty()) return
        val base64Audio = Base64.encodeToString(pcmData, Base64.NO_WRAP)
        val message = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("audio", JSONObject().apply {
                    put("mimeType", "audio/pcm;rate=16000")
                    put("data", base64Audio)
                })
            })
        }
        webSocket?.send(message.toString())
    }

    fun sendAudioStreamEnd() {
        val message = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("audioStreamEnd", true)
            })
        }
        webSocket?.send(message.toString())
    }

    /** Envía un fotograma JPEG opcional al modo Live para lectura emocional y de gestos. */
    fun sendRealtimeVideo(jpegBytes: ByteArray) {
        if (jpegBytes.isEmpty()) return
        val base64Jpeg = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val message = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("video", JSONObject().apply {
                    put("mimeType", "image/jpeg")
                    put("data", base64Jpeg)
                })
            })
        }
        webSocket?.send(message.toString())
    }

    /** Inyecta turnos previos de la conversación para que la IA mantenga continuidad inmediata. */
    fun sendClientContent(turns: List<Pair<String, String>>, turnComplete: Boolean = false) {
        if (turns.isEmpty()) return
        val turnsArray = JSONArray()
        for ((role, text) in turns) {
            val clean = text.trim()
            if (clean.isEmpty()) continue
            val normalizedRole = if (role == "model" || role == "assistant") "model" else "user"
            turnsArray.put(
                JSONObject().apply {
                    put("role", normalizedRole)
                    put("parts", JSONArray().put(JSONObject().put("text", clean.take(1000))))
                }
            )
        }
        if (turnsArray.length() == 0) return
        val msg = JSONObject().apply {
            put("clientContent", JSONObject().apply {
                put("turns", turnsArray)
                put("turnComplete", turnComplete)
            })
        }
        webSocket?.send(msg.toString())
    }

    private fun handleIncomingMessage(text: String) {
        try {
            val json = JSONObject(text)

            if (json.has("sessionResumptionUpdate")) {
                val handle = json.optJSONObject("sessionResumptionUpdate")?.optString("newHandle", "").orEmpty()
                if (handle.isNotEmpty()) {
                    onSessionResumptionHandle(handle)
                }
            }

            if (json.has("goAway")) {
                val timeLeft = json.optJSONObject("goAway")?.optString("timeLeft")
                onGoAway(timeLeft)
                return
            }

            if (json.has("setupComplete")) {
                onConnected()
                return
            }

            if (!json.has("serverContent")) return
            val serverContent = json.getJSONObject("serverContent")

            if (serverContent.optBoolean("interrupted", false)) {
                onInterrupted()
                return
            }

            if (serverContent.has("inputTranscription")) {
                val tx = serverContent.optJSONObject("inputTranscription")?.optString("text", "").orEmpty()
                if (tx.isNotEmpty()) {
                    onUserTranscript(tx)
                }
            }

            if (serverContent.has("outputTranscription")) {
                val tx = serverContent.optJSONObject("outputTranscription")?.optString("text", "").orEmpty()
                if (tx.isNotEmpty()) {
                    onAiTranscript(tx)
                }
            }

            if (serverContent.has("modelTurn")) {
                val parts = serverContent.optJSONObject("modelTurn")?.optJSONArray("parts")
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val part = parts.optJSONObject(i) ?: continue
                        val inlineData = part.optJSONObject("inlineData") ?: continue
                        val mimeType = inlineData.optString("mimeType", "")
                        if (mimeType.lowercase().startsWith("audio/pcm")) {
                            val base64Data = inlineData.optString("data", "")
                            if (base64Data.isNotEmpty()) {
                                val pcmBytes = Base64.decode(base64Data, Base64.DEFAULT)
                                onAudioReceived(pcmBytes)
                            }
                        }
                    }
                }
            }

            if (serverContent.optBoolean("turnComplete", false)) {
                onTurnComplete()
            }
        } catch (_: Exception) {
            // Ignora paquetes no JSON o incompletos
        }
    }

    fun disconnect() {
        val old = webSocket
        webSocket = null
        try {
            old?.close(1000, "Sesión finalizada por el usuario")
        } catch (_: Exception) {}
    }
}
