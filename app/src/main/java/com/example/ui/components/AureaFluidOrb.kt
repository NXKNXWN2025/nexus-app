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

private data class SilkWaveParticleSeed(
    val xNorm: Float,
    val phase: Float,
    val riseSpeed: Float,
    val driftAmp: Float,
    val driftFreq: Float,
    val sizeDp: Float,
    val brightness: Float
)

private data class SilkRibbonSpec(
    val freq1: Float,
    val freq2: Float,
    val phaseMul: Float,
    val phaseOff: Float,
    val ampDp: Float,
    val bandDp: Float,
    val topAlpha: Float,
    val strokeAlpha: Float
)

/**
 * Visualizador dinámico monocromático de cintas de seda luminosas de borde a borde
 * con resplandor atmosférico ascendente y micro-partículas reactivas al espectro FFT.
 */
@Composable
fun NexusSilkWaveVisualizer(
    readSpectrum: () -> LiveAudioSpectrum,
    stateMode: Int, // 0 conectando, 1 escuchando, 2 pensando, 3 hablando
    isMuted: Boolean,
    modifier: Modifier = Modifier
) {
    // 136 micro-partículas de polvo estelar + destellos luminosos sobre las crestas
    val particles = remember {
        List(136) { i ->
            val s = i * 1.618034f + 0.37f
            val f1 = kotlin.math.abs((sin(s * 12.9898f) * 43758.5453f) % 1f)
            val f2 = kotlin.math.abs((sin(s * 78.233f) * 24634.6345f) % 1f)
            val f3 = kotlin.math.abs((sin(s * 39.425f) * 19283.4712f) % 1f)
            SilkWaveParticleSeed(
                xNorm = 0.02f + f1 * 0.96f,
                phase = f2,
                riseSpeed = 0.028f + f3 * 0.058f,
                driftAmp = 6f + f1 * 16f,
                driftFreq = 0.55f + f2 * 1.15f,
                sizeDp = if (i < 16) (2.1f + f3 * 1.8f) else (0.7f + f3 * 1.45f),
                brightness = if (i < 16) (0.75f + f1 * 0.25f) else (0.22f + f1 * 0.68f)
            )
        }
    }
    // 6 cintas de malla de seda entrelazadas de borde a borde
    val layers = remember {
        listOf(
            SilkRibbonSpec(1.55f, 2.75f, 0.78f, 0.00f, 24f, 28f, 0.14f, 0.52f),
            SilkRibbonSpec(2.15f, 3.65f, -0.96f, 1.25f, 34f, 34f, 0.20f, 0.74f),
            SilkRibbonSpec(2.75f, 4.45f, 1.18f, 2.50f, 40f, 30f, 0.25f, 0.88f),
            SilkRibbonSpec(3.35f, 5.25f, -0.88f, 3.75f, 32f, 22f, 0.22f, 0.94f),
            SilkRibbonSpec(4.05f, 6.15f, 1.32f, 4.95f, 22f, 15f, 0.18f, 0.98f),
            SilkRibbonSpec(1.90f, 3.20f, -0.62f, 5.75f, 46f, 18f, 0.11f, 0.62f)
        )
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                timeSec = ((now - start) / 1_000_000_000.0).toFloat()
            }
        }
    }

    // Buffers reutilizables para evitar asignaciones por frame a 60 fps (cero tirones GC)
    val steps = 96
    val strandFactors = remember { floatArrayOf(0.20f, 0.40f, 0.60f, 0.80f) }
    val ribbonPath = remember { Path() }
    val crestPath = remember { Path() }
    val lowerPath = remember { Path() }
    val strandPaths = remember { Array(4) { Path() } }
    val botXs = remember { FloatArray(steps + 1) }
    val botYs = remember { FloatArray(steps + 1) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val spec = if (isMuted) LiveAudioSpectrum() else readSpectrum()
        val energy = spec.level.coerceIn(0f, 1f)
        val low = spec.low.coerceIn(0f, 1f)
        val mid = spec.mid.coerceIn(0f, 1f)
        val high = spec.high.coerceIn(0f, 1f)
        val muteScale = if (isMuted) 0.34f else 1f
        val d = density

        val stateSpeed = when (stateMode) {
            3 -> 1.72f
            2 -> 2.30f
            1 -> 1.12f
            else -> 0.75f
        }
        val stateBoost = when (stateMode) {
            3 -> 1.28f
            2 -> 0.84f
            1 -> 1.04f
            else -> 0.72f
        }

        val w = size.width
        val h = size.height
        val baseline = h * 0.50f
        val glowCenter = Offset(w * 0.5f, baseline)
        val glowRadius = max(w * 0.56f, h * (0.64f + energy * 0.24f))
        val glowAlpha = (0.12f + energy * 0.15f + low * 0.07f) * muteScale

        // Neblina atmosférica suave centrada en la onda
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = glowAlpha),
                    Color.White.copy(alpha = glowAlpha * 0.38f),
                    Color.Transparent
                ),
                center = glowCenter,
                radius = glowRadius
            ),
            radius = glowRadius,
            center = glowCenter
        )

        val twoPi = (2.0 * PI).toFloat()
        val piF = PI.toFloat()

        // Polvo estelar simétrico flotando arriba y abajo de la onda
        for (idx in particles.indices) {
            val p = particles[idx]
            val life = (p.phase + timeSec * (p.riseSpeed + energy * 0.055f)) % 1f
            val dir = if (idx % 2 == 0) -1f else 1f
            val isGlint = idx < 16
            val spreadRange = if (isGlint) h * (0.20f + energy * 0.08f) else h * (0.42f + energy * 0.12f)
            val px = p.xNorm * w + sin(timeSec * p.driftFreq + p.phase * twoPi) * p.driftAmp * d
            val waveBias = sin(p.xNorm * 2.5f * twoPi + timeSec * stateSpeed * 0.9f) * (24f * d * muteScale)
            val py = baseline + waveBias * 0.45f + dir * (3f * d + life * spreadRange)
            val fade = sin(life * piF).coerceAtLeast(0f)
            val twinkle = 0.52f + 0.48f * sin(timeSec * (2.6f + p.driftFreq) + p.phase * 19f)
            val alpha = (p.brightness * fade * twinkle * (0.62f + energy * 0.58f) * (if (isMuted) 0.38f else 1f)).coerceIn(0f, 1f)
            val r = (p.sizeDp * d * (0.85f + energy * 0.38f)) * 0.5f

            if (isGlint && alpha > 0.12f) {
                // Destello suave con halo brillante sobre las crestas
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (alpha * 0.85f).coerceIn(0f, 1f)),
                            Color.White.copy(alpha = (alpha * 0.24f).coerceIn(0f, 1f)),
                            Color.Transparent
                        ),
                        center = Offset(px, py),
                        radius = r * 4.5f
                    ),
                    radius = r * 4.5f,
                    center = Offset(px, py)
                )
            }
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = r,
                center = Offset(px, py)
            )
        }

        // 6 cintas de seda con filamentos paralelos tejidos (malla luminosa, cero GC por frame)
        for (layer in layers) {
            ribbonPath.reset()
            crestPath.reset()
            lowerPath.reset()
            for (k in strandPaths.indices) strandPaths[k].reset()

            val phase = timeSec * stateSpeed * layer.phaseMul + layer.phaseOff
            val ampTotal = (layer.ampDp * d * stateBoost + (mid * 26f + low * 18f) * d) * muteScale
            val bandBase = layer.bandDp * d * (0.76f + low * 0.40f + energy * 0.28f) * (if (isMuted) 0.58f else 1f)

            for (s in 0..steps) {
                val u = s.toFloat() / steps.toFloat()
                val x = u * w
                val edge = sin(u * piF).coerceAtLeast(0f)
                val envelope = 0.26f + 0.74f * kotlin.math.sqrt(edge) * (0.68f + 0.32f * edge)
                val waveMain = sin(u * layer.freq1 * twoPi + phase) * 0.64f +
                    sin(u * layer.freq2 * twoPi - phase * 0.74f) * 0.36f
                val ripple = sin(u * (layer.freq2 * 2.15f) * twoPi + timeSec * 2.7f + layer.phaseOff) *
                    (high * 8.0f * d * muteScale)
                val breathe = sin(timeSec * 1.25f + layer.phaseOff) * (3.0f + low * 5.0f) * d * muteScale

                val centerOffset = (waveMain * ampTotal + ripple + breathe) * envelope
                val halfThick = bandBase * (0.42f + 0.58f * kotlin.math.abs(sin(u * twoPi * 1.2f + phase * 0.46f))) * envelope
                val yTop = baseline + centerOffset - halfThick * 0.66f
                val yBot = baseline + centerOffset + halfThick * 0.62f

                botXs[s] = x
                botYs[s] = yBot
                if (s == 0) {
                    ribbonPath.moveTo(x, yTop)
                    crestPath.moveTo(x, yTop)
                    lowerPath.moveTo(x, yBot)
                    for (k in strandFactors.indices) {
                        val fy = yTop + (yBot - yTop) * strandFactors[k]
                        strandPaths[k].moveTo(x, fy)
                    }
                } else {
                    ribbonPath.lineTo(x, yTop)
                    crestPath.lineTo(x, yTop)
                    lowerPath.lineTo(x, yBot)
                    for (k in strandFactors.indices) {
                        val fy = yTop + (yBot - yTop) * strandFactors[k]
                        strandPaths[k].lineTo(x, fy)
                    }
                }
            }
            for (s in steps downTo 0) {
                ribbonPath.lineTo(botXs[s], botYs[s])
            }
            ribbonPath.close()

            // Relleno de seda translúcida
            drawPath(
                path = ribbonPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = ((layer.topAlpha + energy * 0.14f) * muteScale).coerceIn(0f, 1f)),
                        Color.White.copy(alpha = ((layer.topAlpha * 0.36f + low * 0.05f) * muteScale).coerceIn(0f, 1f)),
                        Color.White.copy(alpha = (0.015f * muteScale).coerceIn(0f, 1f))
                    ),
                    startY = baseline - 75f * d,
                    endY = baseline + 75f * d
                )
            )

            // Filamentos internos tejidos (efecto malla fina de seda)
            val meshAlpha = ((0.16f + energy * 0.12f) * (if (isMuted) 0.45f else 1f)).coerceIn(0f, 1f)
            for (k in strandPaths.indices) {
                drawPath(
                    path = strandPaths[k],
                    color = Color.White.copy(alpha = meshAlpha * (1f - k * 0.12f)),
                    style = Stroke(width = 0.55f * d)
                )
            }

            // Resplandor bloom de la cresta superior
            val bloomAlpha = ((0.16f + high * 0.12f + energy * 0.08f) * muteScale).coerceIn(0f, 1f)
            drawPath(
                path = crestPath,
                color = Color.White.copy(alpha = bloomAlpha),
                style = Stroke(
                    width = 5.2f * d,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
            // Filamento nítido principal
            drawPath(
                path = crestPath,
                color = Color.White.copy(alpha = ((layer.strokeAlpha + high * 0.12f) * (if (isMuted) 0.52f else 1f)).coerceIn(0f, 1f)),
                style = Stroke(
                    width = 1.45f * d,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
            // Filamento inferior delicado
            drawPath(
                path = lowerPath,
                color = Color.White.copy(alpha = ((0.26f + energy * 0.14f) * (if (isMuted) 0.42f else 1f)).coerceIn(0f, 1f)),
                style = Stroke(
                    width = 0.80f * d,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
        }
    }
}

/**
 * Resplandor blanco dinámico en el borde inferior estilo Gemini Live:
 * aurora horizontal fluida de 3 lóbulos reactiva al audio + arco luminoso inferior + micro-destellos ascendentes.
 */
@Composable
fun NexusBottomHorizonGlow(
    readSpectrum: () -> LiveAudioSpectrum,
    stateMode: Int,
    isMuted: Boolean,
    modifier: Modifier = Modifier
) {
    val bottomSparks = remember {
        List(36) { i ->
            val s = i * 2.137f + 0.51f
            val f1 = kotlin.math.abs((sin(s * 17.31f) * 43758.5453f) % 1f)
            val f2 = kotlin.math.abs((sin(s * 63.17f) * 24634.6345f) % 1f)
            val f3 = kotlin.math.abs((sin(s * 31.73f) * 19283.4712f) % 1f)
            SilkWaveParticleSeed(
                xNorm = 0.04f + f1 * 0.92f,
                phase = f2,
                riseSpeed = 0.045f + f3 * 0.075f,
                driftAmp = 5f + f1 * 12f,
                driftFreq = 0.7f + f2 * 1.1f,
                sizeDp = 0.85f + f3 * 1.45f,
                brightness = 0.30f + f1 * 0.65f
            )
        }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                timeSec = ((now - start) / 1_000_000_000.0).toFloat()
            }
        }
    }

    val edgeWave = remember { Path() }
    val edgeFill = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val spec = if (isMuted) LiveAudioSpectrum() else readSpectrum()
        val energy = spec.level.coerceIn(0f, 1f)
        val low = spec.low.coerceIn(0f, 1f)
        val mid = spec.mid.coerceIn(0f, 1f)
        val high = spec.high.coerceIn(0f, 1f)
        val muteScale = if (isMuted) 0.35f else 1f
        val d = density
        val w = size.width
        val h = size.height

        val speed = when (stateMode) {
            3 -> 1.15f
            2 -> 1.50f
            1 -> 0.72f
            else -> 0.52f
        }
        val boost = when (stateMode) {
            3 -> 1.25f
            2 -> 0.90f
            1 -> 1.00f
            else -> 0.70f
        }
        val mistSilver = Color(0xFFD2D6DF)

        // 3 lóbulos de neblina oscuro-plateada minimalista estilo Apple deslizándose suavemente
        val lobes = listOf(
            Triple(0.26f + 0.14f * sin(timeSec * speed * 0.65f), 0.44f, 0.08f + low * 0.10f + energy * 0.06f),
            Triple(0.50f + 0.16f * sin(timeSec * speed * 0.80f + 2.1f), 0.56f, 0.11f + mid * 0.12f + energy * 0.08f),
            Triple(0.74f + 0.14f * sin(timeSec * speed * 0.58f + 4.2f), 0.46f, 0.07f + high * 0.10f + energy * 0.06f)
        )
        for ((xFrac, radFrac, rawAlpha) in lobes) {
            val alpha = (rawAlpha * boost * muteScale).coerceIn(0f, 0.24f)
            val cx = w * xFrac
            val cy = h * 1.08f
            val r = max(w * radFrac, h * (0.90f + energy * 0.28f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        mistSilver.copy(alpha = alpha),
                        mistSilver.copy(alpha = alpha * 0.36f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = r
                ),
                radius = r,
                center = Offset(cx, cy)
            )
        }

        // Onda fina minimalista en el borde inferior (profundidad OLED oscura)
        val steps = 64
        val twoPi = (2.0 * PI).toFloat()
        val piF = PI.toFloat()
        edgeWave.reset()
        edgeFill.reset()
        val baseLift = (6f + energy * 12f + low * 8f) * d * muteScale
        for (s in 0..steps) {
            val u = s.toFloat() / steps.toFloat()
            val x = u * w
            val env = sin(u * piF).coerceAtLeast(0f)
            val ripple = (sin(u * 2.2f * twoPi + timeSec * speed * 1.3f) * 0.6f +
                sin(u * 3.8f * twoPi - timeSec * speed * 0.9f) * 0.4f)
            val y = h - (baseLift * (0.40f + 0.60f * env) + ripple * (4f + mid * 9f) * d * env * muteScale)
            if (s == 0) {
                edgeWave.moveTo(x, y)
                edgeFill.moveTo(x, h)
                edgeFill.lineTo(x, y)
            } else {
                edgeWave.lineTo(x, y)
                edgeFill.lineTo(x, y)
            }
        }
        edgeFill.lineTo(w, h)
        edgeFill.close()

        drawPath(
            path = edgeFill,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    mistSilver.copy(alpha = ((0.06f + energy * 0.08f) * muteScale).coerceIn(0f, 0.16f)),
                    mistSilver.copy(alpha = ((0.14f + energy * 0.12f) * muteScale).coerceIn(0f, 0.28f))
                ),
                startY = h - 38f * d,
                endY = h
            )
        )
        drawPath(
            path = edgeWave,
            color = mistSilver.copy(alpha = ((0.15f + energy * 0.18f) * muteScale).coerceIn(0f, 0.36f)),
            style = Stroke(width = 1.15f * d, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )

        // Micro-partículas sutiles ascendiendo desde el borde inferior
        for (p in bottomSparks) {
            val life = (p.phase + timeSec * (p.riseSpeed * 0.8f + energy * 0.04f)) % 1f
            val px = p.xNorm * w + sin(timeSec * p.driftFreq + p.phase * twoPi) * p.driftAmp * d
            val py = h - 4f * d - life * (h * (0.62f + energy * 0.16f))
            val fade = sin(life * piF).coerceAtLeast(0f)
            val twinkle = 0.50f + 0.50f * sin(timeSec * (2.2f + p.driftFreq) + p.phase * 17f)
            val alpha = (p.brightness * fade * twinkle * (0.28f + energy * 0.32f) * muteScale).coerceIn(0f, 0.45f)
            val r = (p.sizeDp * d * (0.78f + energy * 0.24f)) * 0.5f
            drawCircle(
                color = mistSilver.copy(alpha = alpha),
                radius = r,
                center = Offset(px, py)
            )
        }
    }
}

/** Indicador compacto de 3 barras (`|ı|`) animado junto al texto de estado. */
@Composable
fun NexusMiniSoundBars(
    readSpectrum: () -> LiveAudioSpectrum,
    isMuted: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier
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

    Canvas(modifier = modifier) {
        val spec = if (isMuted || !isActive) LiveAudioSpectrum() else readSpectrum()
        val vals = floatArrayOf(
            if (isMuted || !isActive) 0.28f else (0.30f + spec.low * 0.72f + kotlin.math.abs(sin(timeSec * 4.2f)) * 0.16f).coerceIn(0.28f, 1f),
            if (isMuted || !isActive) 0.42f else (0.45f + spec.mid * 0.65f + kotlin.math.abs(sin(timeSec * 5.6f + 1.1f)) * 0.20f).coerceIn(0.38f, 1f),
            if (isMuted || !isActive) 0.28f else (0.30f + spec.high * 0.75f + kotlin.math.abs(sin(timeSec * 4.9f + 2.3f)) * 0.16f).coerceIn(0.28f, 1f)
        )
        val barW = size.width / 6.2f
        val gap = (size.width - barW * 3f) / 2f
        val colorAlpha = if (isMuted) 0.28f else if (isActive) 0.68f else 0.35f
        for (i in 0 until 3) {
            val bh = size.height * vals[i]
            val left = i * (barW + gap)
            val top = (size.height - bh) * 0.5f
            drawRoundRect(
                color = Color.White.copy(alpha = colorAlpha),
                topLeft = Offset(left, top),
                size = androidx.compose.ui.geometry.Size(barW, bh),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW, barW)
            )
        }
    }
}
