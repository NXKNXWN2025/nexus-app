package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ─── Nexus 3.0 Unified Design Tokens ────────────────────────────────────────
val NexusBlack = BgPrimary
val NexusWhite = TextPrimary
val NexusGray100 = Color(0xFFF4F4F5)
val NexusGray300 = Color(0xFFD4D4D8)
val NexusGray500 = TextSecondary
val NexusGray700 = Color(0xFF3F3F46)
val NexusGray900 = SurfaceCard
val NexusBorder = BorderColor
val NexusBorderActive = Color(0xFFFFFFFF)

val NexusMono = FontFamily.Monospace

@Composable
fun NexusSurface(
    modifier: Modifier = Modifier,
    borderWidth: Dp = 1.dp,
    cornerRadius: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .background(SurfaceCard)
            .border(borderWidth, NexusBorder, RoundedCornerShape(cornerRadius))
            .padding(18.dp),
        content = content
    )
}

@Composable
fun NexusLabel(
    text: String,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = if (active) NexusWhite else NexusGray500,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.6.sp,
        fontFamily = NexusMono
    )
}

@Composable
fun NexusPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = NexusWhite,
            contentColor = NexusBlack,
            disabledContainerColor = SurfaceElevated,
            disabledContentColor = TextTertiary
        )
    ) {
        Text(
            text = text.uppercase(),
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun NexusGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NexusBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceElevated.copy(alpha = 0.5f),
            contentColor = NexusWhite
        )
    ) {
        Text(
            text = text.uppercase(),
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
fun NexusModePill(
    modeName: String,
    tagline: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    locked: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick) // Always clickable so locked modes trigger upsell feedback
            .background(
                when {
                    isSelected -> NexusWhite
                    locked -> SurfaceCard.copy(alpha = 0.7f)
                    else -> SurfaceCard
                }
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = when {
                    isSelected -> NexusWhite
                    locked -> AccentDeluxe.copy(alpha = 0.35f)
                    else -> NexusBorder
                },
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = modeName,
                color = if (isSelected) NexusBlack else NexusWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = tagline,
                color = if (isSelected) NexusGray700 else NexusGray500,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        if (locked) {
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(AccentDeluxe.copy(alpha = 0.14f))
                    .border(1.dp, AccentDeluxe.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Pro",
                    tint = AccentDeluxe,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "PRO",
                    color = AccentDeluxe,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}

@Composable
fun NexusSectionHeader(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.fillMaxWidth()) {
        NexusLabel(title, active = true)
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = NexusGray500,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
fun NexusDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, color = DividerColor, thickness = 1.dp)
}
