package com.recme.recorder.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recme.recorder.domain.model.RecordingStatus
import com.recme.recorder.presentation.theme.DarkNavyCard
import com.recme.recorder.presentation.theme.DarkNavySurface
import com.recme.recorder.presentation.theme.DeepElectricBlue
import com.recme.recorder.presentation.theme.ElectricBlue
import com.recme.recorder.presentation.theme.ElectricBlueGlow
import com.recme.recorder.presentation.theme.GamingRed
import com.recme.recorder.presentation.theme.NeonPurple
import com.recme.recorder.presentation.theme.NeonPurpleGlow
import com.recme.recorder.presentation.theme.RecordingButtonGradient
import com.recme.recorder.presentation.theme.TextOnAccent
import com.recme.recorder.presentation.theme.TextPrimary
import com.recme.recorder.presentation.theme.TextSecondary

@Composable
fun StartRecordingButton(
    status: RecordingStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRecording = status == RecordingStatus.RECORDING

    // Pulsing outer ring animation
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    val activeGradient = if (isRecording) {
        Brush.linearGradient(colors = listOf(GamingRed, Color(0xFFFF0055)))
    } else {
        RecordingButtonGradient
    }

    val glowColor = if (isRecording) GamingRed else ElectricBlue

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(170.dp)
        ) {
            // Animated Outer Glow Ring
            Box(
                modifier = Modifier
                    .size(150.dp * pulseScale)
                    .clip(CircleShape)
                    .background(glowColor.copy(alpha = pulseAlpha))
            )

            // Outer Gradient Border Ring
            Box(
                modifier = Modifier
                    .size(145.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.sweepGradient(
                            colors = if (isRecording) listOf(GamingRed, Color(0xFFFF7799), GamingRed)
                            else listOf(ElectricBlue, NeonPurple, ElectricBlue)
                        )
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(DarkNavyCard)
            )

            // Inner Action Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(126.dp)
                    .shadow(16.dp, CircleShape, ambientColor = glowColor, spotColor = glowColor)
                    .clip(CircleShape)
                    .background(activeGradient)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Videocam,
                        contentDescription = "Start Recording",
                        tint = TextOnAccent,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isRecording) "STOP" else "START",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            letterSpacing = 1.sp
                        ),
                        color = TextOnAccent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Status Label Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(
                    if (isRecording) GamingRed.copy(alpha = 0.2f) else ElectricBlue.copy(alpha = 0.15f)
                )
                .border(
                    1.dp,
                    if (isRecording) GamingRed.copy(alpha = 0.6f) else ElectricBlue.copy(alpha = 0.4f),
                    RoundedCornerShape(20.dp)
                )
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.FiberManualRecord,
                    contentDescription = null,
                    tint = if (isRecording) GamingRed else ElectricBlue,
                    modifier = Modifier
                        .size(12.dp)
                        .scale(if (isRecording) pulseScale else 1.0f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = status.displayTitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = if (isRecording) GamingRed else ElectricBlue
                )
            }
        }
    }
}

@Composable
fun GamingButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    gradient: Brush = RecordingButtonGradient,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = TextOnAccent
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .height(48.dp)
            .shadow(8.dp, RoundedCornerShape(12.dp), ambientColor = ElectricBlue, spotColor = NeonPurple)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(horizontal = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = TextOnAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = TextOnAccent
                )
            }
        }
    }
}

@Composable
fun GamingOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    borderColor: Color = ElectricBlue
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(DarkNavySurface)
            .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = borderColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                ),
                color = TextPrimary
            )
        }
    }
}

@Composable
fun GamingIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ElectricBlue,
    backgroundColor: Color = DarkNavySurface
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = backgroundColor,
            contentColor = tint
        ),
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, tint.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}
