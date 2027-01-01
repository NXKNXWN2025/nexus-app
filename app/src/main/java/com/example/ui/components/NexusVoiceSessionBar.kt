package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun NexusVoiceSessionBar(
    isActive: Boolean,
    modeName: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse by rememberInfiniteTransition(label = "voice_pulse").animateFloat(
        initialValue = 1f,
        targetValue = if (isActive) 1.12f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, if (isActive) NexusWhite else NexusBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isActive) NexusWhite else TextTertiary)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                NexusLabel(text = if (isActive) "Sesión en vivo" else "Modo voz", active = isActive)
                Text(
                    text = modeName,
                    color = NexusWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        IconButton(
            onClick = onToggle,
            modifier = Modifier
                .scale(pulse)
                .background(NexusWhite, CircleShape)
        ) {
            Icon(
                imageVector = if (isActive) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = if (isActive) "Detener sesión" else "Iniciar sesión de voz",
                tint = NexusBlack
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NexusCognitiveModeSelector(
    selectedModeId: String,
    isPremium: Boolean,
    onModeSelected: (String) -> Unit,
    onDeluxeRequired: () -> Unit,
    expanded: Boolean,
    onDismiss: () -> Unit
) {
    if (!expanded) return

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BgSecondary,
        contentColor = NexusWhite,
        dragHandle = {
            Box(
                Modifier
                    .padding(vertical = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(NexusGray700)
            )
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NexusSectionHeader(
                title = "Modo cognitivo",
                subtitle = "Selecciona la presencia de Nexus para esta sesión. Los sub-agentes se activan automáticamente."
            )
            Spacer(Modifier.height(6.dp))
            com.example.ai.NexusAgentRegistry.modes.forEach { mode ->
                val selected = com.example.ai.NexusAgentRegistry.resolveId(selectedModeId) == mode.id
                NexusModePill(
                    modeName = "${mode.icon} ${mode.displayName}",
                    tagline = mode.tagline,
                    isSelected = selected,
                    locked = mode.requiresDeluxe && !isPremium,
                    onClick = {
                        if (mode.requiresDeluxe && !isPremium) {
                            onDismiss()
                            onDeluxeRequired()
                        } else {
                            onModeSelected(mode.id)
                            onDismiss()
                        }
                    }
                )
                if (selected) {
                    Text(
                        text = mode.description,
                        color = NexusGray500,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 6.dp, bottom = 4.dp)
                    ) {
                        mode.subAgents.forEach { agent ->
                            Text(
                                text = agent.uppercase(),
                                color = NexusGray300,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SurfaceElevated)
                                    .border(1.dp, NexusBorder, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
