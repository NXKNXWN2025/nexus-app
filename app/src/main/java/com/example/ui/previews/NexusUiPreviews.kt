package com.example.ui.previews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ui.components.NexusVoiceSessionBar
import com.example.ui.screens.LockoutScreen
import com.example.ui.screens.PlanCard
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.*

@Preview(name = "Nexus Splash", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun NexusSplashPreview() {
    NexusTheme {
        SplashScreen(onSplashComplete = {})
    }
}

@Preview(name = "Nexus Lockout", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun NexusLockoutPreview() {
    NexusTheme {
        LockoutScreen(onBypass = {})
    }
}

@Preview(name = "Nexus Design System", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun NexusDesignSystemPreview() {
    NexusTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BgPrimary)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            NexusSectionHeader(
                title = "Nexus 3.0 Obsidian Clinical",
                subtitle = "Sistema de diseño unificado con contraste semántico accesible."
            )
            NexusVoiceSessionBar(
                isActive = true,
                modeName = "Presencia Total",
                onToggle = {}
            )
            NexusModePill(
                modeName = "◎ Exploración",
                tagline = "Conversación abierta y escucha reflexiva",
                isSelected = true,
                onClick = {}
            )
            NexusModePill(
                modeName = "✦ Presencia Total",
                tagline = "Matriz clínica unificada con sub-agentes",
                isSelected = false,
                locked = true,
                onClick = {}
            )
            PlanCard(
                title = "Nexus Deluxe",
                price = "$8 / mes",
                isActive = true,
                features = listOf(
                    "Soporte clínico ilimitado 24/7",
                    "Centro Clínico Nexus 3 y Zen Health",
                    "Reportes psicométricos ilimitados"
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NexusPrimaryButton("Continuar", onClick = {}, modifier = Modifier.weight(1f))
                NexusGhostButton("Cancelar", onClick = {}, modifier = Modifier.weight(1f))
            }
        }
    }
}
