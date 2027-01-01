package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Splash Screen moderno y futurista en negro y blanco puro.
 * Anillos orbitales de precisión contrarrotativos, halo radial sutil,
 * revelación tipográfica NEXUS con barrido luminoso y transición fluida.
 */
@Composable
fun SplashScreen(onSplashComplete: () -> Unit) {
    var stage by remember { mutableIntStateOf(0) } // 0: orbit ignition, 1: typography reveal, 2: exit

    val outerSweep by animateFloatAsState(
        targetValue = if (stage >= 0) 310f else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "outerSweep"
    )
    val innerSweep by animateFloatAsState(
        targetValue = if (stage >= 0) 240f else 0f,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "innerSweep"
    )
    val haloFactor by animateFloatAsState(
        targetValue = if (stage >= 1) 1.38f else 0.65f,
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
        label = "haloFactor"
    )
    val brandAlpha by animateFloatAsState(
        targetValue = if (stage >= 1) 1f else 0f,
        animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
        label = "brandAlpha"
    )
    val brandScale by animateFloatAsState(
        targetValue = if (stage >= 1) 1f else 0.92f,
        animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
        label = "brandScale"
    )
    val progressWidth by animateFloatAsState(
        targetValue = when (stage) {
            0 -> 0.25f
            1 -> 0.88f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "progressWidth"
    )
    val screenAlpha by animateFloatAsState(
        targetValue = if (stage >= 2) 0f else 1f,
        animationSpec = tween(durationMillis = 300, easing = LinearEasing),
        finishedListener = { if (stage >= 2) onSplashComplete() },
        label = "screenAlpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "futuristicOrbit")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )
    val corePulse by infiniteTransition.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "corePulse"
    )

    LaunchedEffect(Unit) {
        delay(240)
        stage = 1
        delay(1150)
        stage = 2
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .alpha(screenAlpha),
        contentAlignment = Alignment.Center
    ) {
        // Halo radial monocromo de profundidad
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.42f * haloFactor
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.11f),
                        Color.White.copy(alpha = 0.03f),
                        Color.Transparent
                    ),
                    center = c,
                    radius = r
                ),
                radius = r,
                center = c
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Emblema orbital futurista en negro y blanco
            Box(
                modifier = Modifier.size(92.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeOuter = 2.dp.toPx()
                    val strokeInner = 1.4.dp.toPx()
                    val outerInset = strokeOuter * 2f
                    val innerInset = 14.dp.toPx()
                    val outerSize = Size(size.width - outerInset * 2, size.height - outerInset * 2)
                    val innerSize = Size(size.width - innerInset * 2, size.height - innerInset * 2)

                    // Guías finas de precisión
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(outerInset, outerInset),
                        size = outerSize,
                        style = Stroke(width = 0.8.dp.toPx())
                    )

                    // Órbita exterior luminosa
                    rotate(degrees = orbitAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.25f),
                                    Color.White
                                )
                            ),
                            startAngle = -90f,
                            sweepAngle = outerSweep,
                            useCenter = false,
                            topLeft = Offset(outerInset, outerInset),
                            size = outerSize,
                            style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
                        )
                    }

                    // Órbita interior contrarrotativa
                    rotate(degrees = -orbitAngle * 1.4f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.9f)
                                )
                            ),
                            startAngle = 45f,
                            sweepAngle = innerSweep,
                            useCenter = false,
                            topLeft = Offset(innerInset, innerInset),
                            size = innerSize,
                            style = Stroke(width = strokeInner, cap = StrokeCap.Round)
                        )
                    }

                    // Núcleo luminoso central
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, Color.White.copy(alpha = 0.2f), Color.Transparent),
                            center = center,
                            radius = 12.dp.toPx() * corePulse
                        ),
                        radius = 12.dp.toPx() * corePulse,
                        center = center
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.5.dp.toPx(),
                        center = center
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha(brandAlpha)
                    .scale(brandScale)
            ) {
                Text(
                    text = "NEXUS",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 11.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                // Línea de carga minimalista de precisión
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(1.5.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressWidth)
                            .background(Color.White)
                    )
                }
            }
        }
    }
}
