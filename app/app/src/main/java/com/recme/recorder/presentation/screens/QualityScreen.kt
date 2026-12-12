package com.recme.recorder.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recme.recorder.domain.model.AudioSource
import com.recme.recorder.domain.model.BitrateOption
import com.recme.recorder.domain.model.CountdownTimer
import com.recme.recorder.domain.model.FpsOption
import com.recme.recorder.domain.model.RecordingMode
import com.recme.recorder.domain.model.RecordingOrientation
import com.recme.recorder.domain.model.Resolution
import com.recme.recorder.domain.model.VideoEncoder
import com.recme.recorder.domain.model.VideoQualityConfig
import com.recme.recorder.presentation.components.GamingFilterChip
import com.recme.recorder.presentation.components.GamingSectionHeader
import com.recme.recorder.presentation.components.GlowingGamingCard
import com.recme.recorder.presentation.theme.DarkNavyBase
import com.recme.recorder.presentation.theme.DarkNavyBorder
import com.recme.recorder.presentation.theme.DarkNavyCard
import com.recme.recorder.presentation.theme.DarkNavySurface
import com.recme.recorder.presentation.theme.ElectricBlue
import com.recme.recorder.presentation.theme.GamingGold
import com.recme.recorder.presentation.theme.NeonCyan
import com.recme.recorder.presentation.theme.NeonPurple
import com.recme.recorder.presentation.theme.RecMeTheme
import com.recme.recorder.presentation.theme.TextMuted
import com.recme.recorder.presentation.theme.TextPrimary
import com.recme.recorder.presentation.theme.TextSecondary

@Composable
fun QualityScreen(
    config: VideoQualityConfig,
    onResolutionSelect: (Resolution) -> Unit,
    onFpsSelect: (FpsOption) -> Unit,
    onBitrateSelect: (BitrateOption) -> Unit,
    onAudioSourceSelect: (AudioSource) -> Unit,
    onVideoEncoderSelect: (VideoEncoder) -> Unit,
    onOrientationSelect: (RecordingOrientation) -> Unit,
    onModeSelect: (RecordingMode) -> Unit,
    onCountdownTimerSelect: (CountdownTimer) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkNavyBase)
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        // Top Header
        GamingSectionHeader(
            title = "Video & Audio Quality",
            subtitle = "Fine-tune resolution, FPS, bitrate, codec & performance"
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Estimated File Size Banner
        GlowingGamingCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElectricBlue.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.HighQuality,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Estimated File Size",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "~${config.estimatedMBPerMinute} MB per minute of recording",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = TextSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DarkNavySurface)
                        .border(1.dp, ElectricBlue.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${config.resolution.label} @ ${config.fps.value}FPS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = ElectricBlue
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 1. Resolution Picker Section
        GamingSectionHeader(
            title = "Video Resolution",
            subtitle = "Select output canvas dimensions"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Resolution.entries.forEach { res ->
                val isSelected = config.resolution == res

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) DarkNavyCard else DarkNavySurface)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) ElectricBlue else DarkNavyBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onResolutionSelect(res) }
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (isSelected) ElectricBlue else TextMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = res.label,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) TextPrimary else TextSecondary
                                )
                                Text(
                                    text = "${res.width} x ${res.height} pixels",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                    color = TextMuted
                                )
                            }
                        }

                        if (res == Resolution.FHD_1080P) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ElectricBlue.copy(alpha = 0.15f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "RECOMMENDED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = ElectricBlue
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 2. Framerate (FPS) Picker Section
        GamingSectionHeader(
            title = "Frame Rate (FPS)",
            subtitle = "Higher FPS provides smoother video"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FpsOption.entries.forEach { fps ->
                val isSelected = config.fps == fps
                GamingFilterChip(
                    text = fps.label,
                    isSelected = isSelected,
                    onClick = { onFpsSelect(fps) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 3. Bitrate Picker Section
        GamingSectionHeader(
            title = "Video Bitrate",
            subtitle = "Higher bitrate improves clarity & reduces artifacts"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BitrateOption.entries.take(3).forEach { bitrate ->
                val isSelected = config.bitrate == bitrate
                GamingFilterChip(
                    text = bitrate.label,
                    isSelected = isSelected,
                    onClick = { onBitrateSelect(bitrate) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BitrateOption.entries.drop(3).forEach { bitrate ->
                val isSelected = config.bitrate == bitrate
                GamingFilterChip(
                    text = bitrate.label,
                    isSelected = isSelected,
                    onClick = { onBitrateSelect(bitrate) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 4. Video Codec Picker Section
        GamingSectionHeader(
            title = "Video Codec / Encoder",
            subtitle = "Choose encoding format"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VideoEncoder.entries.forEach { encoder ->
                val isSelected = config.videoEncoder == encoder

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) DarkNavyCard else DarkNavySurface)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) ElectricBlue else DarkNavyBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onVideoEncoderSelect(encoder) }
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.MovieFilter,
                            contentDescription = null,
                            tint = if (isSelected) ElectricBlue else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = encoder.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) TextPrimary else TextSecondary
                            )
                            Text(
                                text = encoder.description,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 5. Recording Orientation Section
        GamingSectionHeader(
            title = "Recording Orientation",
            subtitle = "Lock screen orientation during video capture"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecordingOrientation.entries.forEach { orient ->
                val isSelected = config.recordOrientation == orient
                GamingFilterChip(
                    text = orient.label,
                    isSelected = isSelected,
                    onClick = { onOrientationSelect(orient) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 6. Recording Mode Section
        GamingSectionHeader(
            title = "Performance Recording Mode",
            subtitle = "Optimize hardware & frame rate behavior"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordingMode.entries.forEach { mode ->
                val isSelected = config.recordingMode == mode

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) DarkNavyCard else DarkNavySurface)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) NeonPurple else DarkNavyBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onModeSelect(mode) }
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = if (isSelected) NeonPurple else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) TextPrimary else TextSecondary
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 7. Countdown Timer Section
        GamingSectionHeader(
            title = "Countdown Timer",
            subtitle = "Delay before starting screen capture"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CountdownTimer.entries.forEach { timer ->
                val isSelected = config.countdownTimer == timer
                GamingFilterChip(
                    text = timer.label,
                    isSelected = isSelected,
                    onClick = { onCountdownTimerSelect(timer) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 8. Audio Source Picker Section
        GamingSectionHeader(
            title = "Audio Input Source",
            subtitle = "Game audio & microphone settings"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AudioSource.entries.forEach { audio ->
                val isSelected = config.audioSource == audio

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) DarkNavyCard else DarkNavySurface)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) NeonCyan else DarkNavyBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onAudioSourceSelect(audio) }
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = if (isSelected) NeonCyan else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = audio.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) TextPrimary else TextSecondary
                            )
                            Text(
                                text = audio.description,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp)) // Clearance for bottom navigation bar
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF070A12)
@Composable
fun QualityScreenPreview() {
    RecMeTheme {
        QualityScreen(
            config = VideoQualityConfig(),
            onResolutionSelect = {},
            onFpsSelect = {},
            onBitrateSelect = {},
            onAudioSourceSelect = {},
            onVideoEncoderSelect = {},
            onOrientationSelect = {},
            onModeSelect = {},
            onCountdownTimerSelect = {}
        )
    }
}
