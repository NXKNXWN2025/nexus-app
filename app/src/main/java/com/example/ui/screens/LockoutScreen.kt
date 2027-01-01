package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.theme.*
import com.example.util.SecurityUtils

@Composable
fun LockoutScreen(
    onBypass: () -> Unit
) {
    var deviceRooted by remember { mutableStateOf(false) }
    var runningOnEmulator by remember { mutableStateOf(false) }
    var debuggerAttached by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        deviceRooted = SecurityUtils.isDeviceRooted()
        runningOnEmulator = SecurityUtils.isRunningOnEmulator()
        debuggerAttached = SecurityUtils.isDebuggerAttached()
    }

    val pulseAlpha by rememberInfiniteTransition(label = "pulse_trans").animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .padding(24.dp)
            .systemBarsPadding(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(SurfaceCard, RoundedCornerShape(20.dp))
                .border(1.5.dp, ErrorColor.copy(alpha = pulseAlpha), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = "Alerta de seguridad",
                tint = ErrorColor,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "NEXUS SECURE-SHIELD",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = TextSecondary,
            letterSpacing = 2.5.sp,
            fontFamily = FontFamily.Monospace
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "ENTORNO DE EJECUCIÓN SENSIBLE",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            letterSpacing = 0.5.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Se ha suspendido preventivamente la ejecución para proteger la confidencialidad de sus datos clínicos y registros cognitivos.",
            fontSize = 13.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderColor, RoundedCornerShape(14.dp)),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DIAGNÓSTICO DE INTEGRIDAD",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp
                    )
                }

                HorizontalDivider(color = DividerColor)

                DiagnosticRow(
                    label = "Integridad Root",
                    status = if (deviceRooted) "COMPROMETIDO" else "OK",
                    isPass = !deviceRooted
                )

                DiagnosticRow(
                    label = "Entorno Emulado",
                    status = if (runningOnEmulator) "DETECTADO" else "OK",
                    isPass = !runningOnEmulator
                )

                DiagnosticRow(
                    label = "Depurador Activo",
                    status = if (debuggerAttached) "ACTIVO" else "OK",
                    isPass = !debuggerAttached
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Para reanudar operaciones, ejecute la aplicación en un dispositivo físico estándar sin root ni depuradores activos.",
            fontSize = 12.sp,
            color = TextTertiary,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onBypass,
            colors = ButtonDefaults.buttonColors(
                containerColor = TextPrimary,
                contentColor = BgPrimary
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(
                text = "CONTINUAR",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun DiagnosticRow(
    label: String,
    status: String,
    isPass: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = TextSecondary,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = "[ $status ]",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isPass) SuccessColor else ErrorColor,
            fontFamily = FontFamily.Monospace
        )
    }
}
