package com.example.ui.components

import android.content.Context
import android.graphics.RuntimeShader
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Espectro de audio multibanda (0..1) alimentado sin bloqueos desde LiveAudioEngine. */
data class LiveAudioSpectrum(
    val level: Float = 0f,
    val low: Float = 0f,
    val mid: Float = 0f,
    val high: Float = 0f
)

/** Háptica sutil para eventos de la sesión de voz en vivo. */
object NexusLiveHaptics {
    private fun vibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    fun playConnect(context: Context) = pulse(context, durationMs = 24L, amplitude = 110)
    fun playTurnSwitch(context: Context) = pulse(context, durationMs = 14L, amplitude = 75)
    fun playInterrupt(context: Context) = pulse(context, durationMs = 30L, amplitude = 165)

    private fun pulse(context: Context, durationMs: Long, amplitude: Int) {
        try {
            val vib = vibrator(context) ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        } catch (_: Exception) {}
    }
}

private const val AUREA_ORB_AGSL = """
uniform float2 uResolution;
uniform float uTime;
uniform float uLevel;
uniform float uLow;
uniform float uMid;
uniform float uHigh;
uniform float uState;
uniform float uMuted;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(float2 p) {
    float v = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 4; i++) {
        v += amp * vnoise(p);
        p = float2(p.x * 1.65 - p.y * 1.15, p.x * 1.15 + p.y * 1.65);
        amp *= 0.5;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float2 res = max(uResolution, float2(1.0));
    float2 uv = fragCoord / res;
    float2 p = (uv - 0.5) * float2(res.x / res.y, 1.0) * 2.15;

    float t = uTime;
    float energy = clamp(uLevel, 0.0, 1.0);
    float low = clamp(uLow, 0.0, 1.0);
    float mid = clamp(uMid, 0.0, 1.0);
    float high = clamp(uHigh, 0.0, 1.0);
    float muteFactor = mix(1.0, 0.36, clamp(uMuted, 0.0, 1.0));

    float stateSpeed = (uState > 2.5) ? 1.45 : ((uState > 1.5) ? 2.05 : ((uState > 0.5) ? 1.05 : 0.65));
    float speed = stateSpeed + energy * 0.9;
    float breathe = sin(t * ((uState > 2.5) ? 2.9 : 1.5)) * 0.035;
    float thinkTight = (uState > 1.5 && uState < 2.5) ? -0.06 : 0.0;
    float baseRadius = 0.54 + breathe + thinkTight + low * 0.14 + energy * 0.07;

    float angle = atan(p.y, p.x);
    float r = length(p);

    float2 warpP = p * (1.85 + mid * 0.65) + float2(t * 0.28 * speed, -t * 0.22 * speed);
    float n1 = fbm(warpP);
    float n2 = fbm(warpP + float2(n1 * 1.45 + sin(t * 0.6), n1 * 1.2 - cos(t * 0.5)));
    float ripple = sin(angle * 5.0 + t * 1.9 * speed) * (0.014 + mid * 0.048);
    float hiRipple = sin(angle * 11.0 - t * 3.1 * speed) * (0.006 + high * 0.03);
    float deformedR = r - (n2 - 0.5) * (0.14 + mid * 0.22 + low * 0.08) - ripple - hiRipple;

    float orbMask = smoothstep(baseRadius + 0.035, baseRadius - 0.035, deformedR);
    float halo = exp(-pow(max(0.0, deformedR - baseRadius * 0.72) * 3.1, 1.85)) * (0.28 + energy * 0.42);

    float nz = sqrt(max(0.0, 1.0 - clamp(deformedR / max(baseRadius, 0.05), 0.0, 1.0)));
    float fresnel = pow(1.0 - nz, 2.75);
    float fluidSheen = pow(clamp(n2 * 1.15, 0.0, 1.0), 1.8);
    float innerCore = smoothstep(baseRadius * 0.92, 0.02, r) * (0.28 + low * 0.36 + energy * 0.22);

    float ringDist = abs(r - (baseRadius + 0.14 + sin(angle * 3.0 + t * 1.2) * 0.022 + high * 0.06));
    float ringAlpha = smoothstep(0.016, 0.002, ringDist) * (0.18 + high * 0.45 + energy * 0.2);

    float lum = 0.0;
    lum += orbMask * (0.10 + innerCore * 0.85 + fluidSheen * (0.58 + mid * 0.35) + fresnel * (0.72 + high * 0.35));
    lum += halo * 0.78;
    lum += ringAlpha;

    float spec = pow(clamp(dot(normalize(float2(p.x + 0.18, p.y - 0.22)), float2(0.0, -1.0)) * nz, 0.0, 1.0), 10.0);
    lum += orbMask * spec * (0.45 + high * 0.55);

    lum = clamp(lum * muteFactor, 0.0, 1.0);
    return half4(lum, lum, lum, 1.0);
}
"""

/**
 * Visualizador GPU fluido monocromático:
 * - Android 13+ (API 33+): shader real AGSL (`RuntimeShader`) a 60–120 fps.
 * - Android 8–12 (API 26–32): respaldo orgánico de ondas fluidas + partículas en `Canvas`.
 */
@Composable
fun AureaFluidOrbVisualizer(
    readSpectrum: () -> LiveAudioSpectrum,
    stateMode: Int, // 0 conectando, 1 escuchando, 2 pensando, 3 hablando
    isMuted: Boolean,
    modifier: Modifier = Modifier
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AureaAgslOrbApi33(
            readSpectrum = readSpectrum,
            stateMode = stateMode,
            isMuted = isMuted,
            modifier = modifier
        )
    } else {
        AureaFluidCanvasFallback(
            readSpectrum = readSpectrum,
            stateMode = stateMode,
            isMuted = isMuted,
            modifier = modifier
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AureaAgslOrbApi33(
    readSpectrum: () -> LiveAudioSpectrum,
    stateMode: Int,
    isMuted: Boolean,
    modifier: Modifier
) {
    val shader = remember { RuntimeShader(AUREA_ORB_AGSL) }
    val brush = remember(shader) { ShaderBrush(shader) }
    var timeSec by remember { mutableFloatStateOf(0f) }
    var smoothState by remember { mutableFloatStateOf(stateMode.toFloat()) }
    var smoothMuted by remember { mutableFloatStateOf(if (isMuted) 1f else 0f) }

    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                timeSec = ((now - start) / 1_000_000_000.0).toFloat()
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val spec = if (isMuted) LiveAudioSpectrum() else readSpectrum()
        smoothState = smoothState * 0.88f + stateMode.toFloat() * 0.12f
        smoothMuted = smoothMuted * 0.86f + (if (isMuted) 1f else 0f) * 0.14f

        shader.setFloatUniform("uResolution", max(1f, size.width), max(1f, size.height))
        shader.setFloatUniform("uTime", timeSec)
        shader.setFloatUniform("uLevel", spec.level.coerceIn(0f, 1f))
        shader.setFloatUniform("uLow", spec.low.coerceIn(0f, 1f))
        shader.setFloatUniform("uMid", spec.mid.coerceIn(0f, 1f))
        shader.setFloatUniform("uHigh", spec.high.coerceIn(0f, 1f))
        shader.setFloatUniform("uState", smoothState)
        shader.setFloatUniform("uMuted", smoothMuted)

        drawRect(brush = brush)
    }
}

@Composable
private fun AureaFluidCanvasFallback(
    readSpectrum: () -> LiveAudioSpectrum,
    stateMode: Int,
    isMuted: Boolean,
    modifier: Modifier
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                timeSec = ((now - start) / 1_000_000_000.0).toFloat()
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val spec = if (isMuted) LiveAudioSpectrum() else readSpectrum()
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val center = Offset(cx, cy)
        val baseR = min(size.width, size.height) * 0.28f
        val energy = spec.level.coerceIn(0f, 1f)
        val muteScale = if (isMuted) 0.42f else 1f
        val speed = when (stateMode) {
            3 -> 2.1f
            2 -> 2.8f
            1 -> 1.4f
            else -> 0.85f
        }
        val radius = baseR * (1f + sin(timeSec * speed) * 0.045f + spec.low * 0.22f + energy * 0.1f)

        // Halo exterior
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.18f + energy * 0.28f) * muteScale),
                    Color.White.copy(alpha = (0.05f + energy * 0.1f) * muteScale),
                    Color.Transparent
                ),
                center = center,
                radius = radius * 2.1f
            ),
            radius = radius * 2.1f,
            center = center
        )

        // 3 capas de contorno orgánico tipo fluido
        for (layer in 0 until 3) {
            val path = Path()
            val steps = 84
            val layerScale = 0.82f + layer * 0.18f
            val freq = 3f + layer * 2f
            val phase = timeSec * (speed + layer * 0.45f)
            for (s in 0..steps) {
                val a = (s.toFloat() / steps) * (2f * PI.toFloat())
                val wobble = sin(a * freq + phase) * (0.03f + spec.mid * 0.11f) +
                    cos(a * (freq + 3f) - phase * 1.3f) * (0.015f + spec.high * 0.06f)
                val rr = radius * layerScale * (1f + wobble)
                val x = cx + cos(a) * rr
                val y = cy + sin(a) * rr
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            if (layer == 0) {
                drawPath(
                    path = path,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f * muteScale),
                            Color(0xFF9A9A9A).copy(alpha = 0.55f * muteScale),
                            Color(0xFF1A1A1A).copy(alpha = 0.85f * muteScale)
                        ),
                        center = Offset(cx - radius * 0.2f, cy - radius * 0.2f),
                        radius = radius * 1.2f
                    )
                )
            } else {
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = (if (layer == 1) 0.45f else 0.22f) * muteScale * (0.8f + energy * 0.35f)),
                    style = Stroke(width = if (layer == 1) 2.2f else 1.2f)
                )
            }
        }
    }
}
