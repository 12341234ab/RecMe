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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MotionPhotosAuto
import androidx.compose.material.icons.filled.NoiseAware
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recme.recorder.domain.model.AppSettings
import com.recme.recorder.domain.model.VideoQualityConfig
import com.recme.recorder.domain.model.WidgetSize
import com.recme.recorder.presentation.components.GamingCard
import com.recme.recorder.presentation.components.GamingFilterChip
import com.recme.recorder.presentation.components.GamingSectionHeader
import com.recme.recorder.presentation.components.GlowingGamingCard
import com.recme.recorder.presentation.theme.DarkNavyBase
import com.recme.recorder.presentation.theme.DarkNavyBorder
import com.recme.recorder.presentation.theme.DarkNavySurface
import com.recme.recorder.presentation.theme.ElectricBlue
import com.recme.recorder.presentation.theme.NeonCyan
import com.recme.recorder.presentation.theme.NeonPurple
import com.recme.recorder.presentation.theme.RecMeTheme
import com.recme.recorder.presentation.theme.TextMuted
import com.recme.recorder.presentation.theme.TextPrimary
import com.recme.recorder.presentation.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: AppSettings,
    qualityConfig: VideoQualityConfig,
    onMicVolumeChange: (Int) -> Unit,
    onGameAudioVolumeChange: (Int) -> Unit,
    onMicMuteToggle: (Boolean) -> Unit,
    onGameAudioMuteToggle: (Boolean) -> Unit,
    onNoiseCancellationToggle: (Boolean) -> Unit,
    onVoiceEnhancementToggle: (Boolean) -> Unit,
    onToggleFloatingControl: (Boolean) -> Unit,
    onWidgetSizeSelect: (WidgetSize) -> Unit,
    onWidgetOpacityChange: (Int) -> Unit,
    onHideWidgetDuringRecToggle: (Boolean) -> Unit,
    onToggleShakeToStop: (Boolean) -> Unit,
    onToggleShowTouches: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkNavyBase)
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        // Top Header
        GamingSectionHeader(
            title = "App Settings",
            subtitle = "Audio mixer, floating controls & persistent preferences"
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 1. Audio Mixer & Gain Controls
        GamingSectionHeader(
            title = "Audio Mixer & Volume",
            subtitle = "Adjust mic gain, game audio balance & noise suppression"
        )

        Spacer(modifier = Modifier.height(8.dp))

        GamingCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Mic Volume & Mute Row
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (settings.micMute) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (settings.micMute) TextMuted else ElectricBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Microphone Gain (${settings.micVolume}%)",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }

                        Switch(
                            checked = !settings.micMute,
                            onCheckedChange = { onMicMuteToggle(!it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElectricBlue,
                                checkedTrackColor = ElectricBlue.copy(alpha = 0.3f),
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = DarkNavySurface
                            )
                        )
                    }

                    if (!settings.micMute) {
                        Slider(
                            value = settings.micVolume.toFloat(),
                            onValueChange = { onMicVolumeChange(it.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricBlue,
                                activeTrackColor = ElectricBlue,
                                inactiveTrackColor = DarkNavySurface
                            )
                        )
                    }
                }

                // Game Audio Volume & Mute Row
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (settings.gameAudioMute) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = null,
                                tint = if (settings.gameAudioMute) TextMuted else NeonPurple,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Game Audio Level (${settings.gameAudioVolume}%)",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }

                        Switch(
                            checked = !settings.gameAudioMute,
                            onCheckedChange = { onGameAudioMuteToggle(!it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = NeonPurple,
                                checkedTrackColor = NeonPurple.copy(alpha = 0.3f),
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = DarkNavySurface
                            )
                        )
                    }

                    if (!settings.gameAudioMute) {
                        Slider(
                            value = settings.gameAudioVolume.toFloat(),
                            onValueChange = { onGameAudioVolumeChange(it.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = NeonPurple,
                                activeTrackColor = NeonPurple,
                                inactiveTrackColor = DarkNavySurface
                            )
                        )
                    }
                }

                // Noise Cancellation Switch
                val isPreviewMode = androidx.compose.ui.platform.LocalInspectionMode.current
                val isNsSupported = if (isPreviewMode) true else com.recme.recorder.data.engine.AudioEffectsManager.isNoiseSuppressorAvailable()
                SettingsSwitchRow(
                    icon = Icons.Default.NoiseAware,
                    title = "Hardware Noise Suppressor",
                    subtitle = if (isNsSupported) "Device hardware noise suppression active" else "Software noise filter fallback",
                    checked = settings.noiseCancellation,
                    onCheckedChange = onNoiseCancellationToggle,
                    iconColor = NeonCyan
                )

                // Voice Enhancement (AEC & AGC) Switch
                val isAecSupported = if (isPreviewMode) true else com.recme.recorder.data.engine.AudioEffectsManager.isEchoCancelerAvailable()
                SettingsSwitchRow(
                    icon = Icons.Default.Mic,
                    title = "Voice Enhancement (AEC & AGC)",
                    subtitle = if (isAecSupported) "Acoustic echo canceler & auto gain control enabled" else "Software audio processing fallback",
                    checked = settings.voiceEnhancementEnabled,
                    onCheckedChange = onVoiceEnhancementToggle,
                    iconColor = ElectricBlue
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 2. Floating Control Overlay Preferences
        GamingSectionHeader(
            title = "Floating Control Widget",
            subtitle = "Customise size, opacity & recording behavior"
        )

        Spacer(modifier = Modifier.height(8.dp))

        GamingCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SettingsSwitchRow(
                    icon = Icons.Default.SettingsSuggest,
                    title = "Floating Widget Overlay",
                    subtitle = "Quick ball widget on screen",
                    checked = settings.floatingControlEnabled,
                    onCheckedChange = onToggleFloatingControl,
                    iconColor = ElectricBlue
                )

                if (settings.floatingControlEnabled) {
                    Column {
                        Text(
                            text = "Widget Size",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WidgetSize.entries.forEach { size ->
                                GamingFilterChip(
                                    text = size.label,
                                    isSelected = settings.widgetSize == size,
                                    onClick = { onWidgetSizeSelect(size) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = "Widget Opacity (${settings.widgetOpacity}%)",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = TextSecondary
                        )
                        Slider(
                            value = settings.widgetOpacity.toFloat(),
                            onValueChange = { onWidgetOpacityChange(it.toInt()) },
                            valueRange = 30f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricBlue,
                                activeTrackColor = ElectricBlue,
                                inactiveTrackColor = DarkNavySurface
                            )
                        )
                    }

                    SettingsSwitchRow(
                        icon = Icons.Default.SettingsSuggest,
                        title = "Auto-Hide During Recording",
                        subtitle = "Hide floating control ball when recording starts",
                        checked = settings.hideWidgetDuringRecording,
                        onCheckedChange = onHideWidgetDuringRecToggle,
                        iconColor = NeonPurple
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 3. Touch Visualizer
        GamingSectionHeader(
            title = "Touch Visualizer",
            subtitle = "On-screen touch indicators during recording"
        )

        Spacer(modifier = Modifier.height(8.dp))

        GamingCard(modifier = Modifier.fillMaxWidth()) {
            SettingsSwitchRow(
                icon = Icons.Default.TouchApp,
                title = "Show Screen Touches",
                subtitle = "Visual touch dots on recorded video",
                checked = settings.showTouchesEnabled,
                onCheckedChange = onToggleShowTouches,
                iconColor = ElectricBlue
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 4. Gestures & Controls
        GamingSectionHeader(
            title = "Gestures",
            subtitle = "Device motion actions"
        )

        Spacer(modifier = Modifier.height(8.dp))

        GamingCard(modifier = Modifier.fillMaxWidth()) {
            SettingsSwitchRow(
                icon = Icons.Default.MotionPhotosAuto,
                title = "Shake Device to Stop",
                subtitle = "Shake phone to stop screen recording session",
                checked = settings.shakeToStopEnabled,
                onCheckedChange = onToggleShakeToStop,
                iconColor = NeonPurple
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 5. Active Video Preset Summary
        GamingSectionHeader(
            title = "Active Quality Preset",
            subtitle = "Saved video parameters"
        )

        Spacer(modifier = Modifier.height(8.dp))

        GamingCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSummaryRow(
                    label = "Resolution",
                    value = qualityConfig.resolution.label
                )
                SettingsSummaryRow(
                    label = "Framerate",
                    value = qualityConfig.fps.label
                )
                SettingsSummaryRow(
                    label = "Bitrate",
                    value = qualityConfig.displayBitrateLabel
                )
                SettingsSummaryRow(
                    label = "Video Codec",
                    value = qualityConfig.videoEncoder.label
                )
                SettingsSummaryRow(
                    label = "Countdown Timer",
                    value = qualityConfig.countdownTimer.label
                )
                SettingsSummaryRow(
                    label = "Orientation",
                    value = qualityConfig.recordOrientation.label
                )
                SettingsSummaryRow(
                    label = "Recording Mode",
                    value = qualityConfig.recordingMode.label
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 6. About Section
        GamingSectionHeader(
            title = "About RecMe",
            subtitle = "Capture Your Gameplay. Save Your Moments."
        )

        Spacer(modifier = Modifier.height(8.dp))

        GlowingGamingCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(listOf(ElectricBlue, NeonPurple))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "RecMe Screen Recorder",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "Capture Your Gameplay. Save Your Moments.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NeonPurple.copy(alpha = 0.2f))
                            .border(0.8.dp, NeonPurple, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "v${settings.appVersion}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = NeonPurple
                        )
                    }
                }

                HorizontalDivider(color = DarkNavyBorder)

                SettingsSummaryRow(
                    label = "Version",
                    value = settings.appVersion
                )
                SettingsSummaryRow(
                    label = "Developer / Contact",
                    value = "@Nyct0o0"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DarkNavySurface)
                        .border(1.dp, ElectricBlue.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .clickable { uriHandler.openUri("https://t.me/Nyct0o0") }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Telegram",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                            color = TextSecondary
                        )
                        Text(
                            text = "https://t.me/Nyct0o0",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ElectricBlue
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open Telegram",
                        tint = ElectricBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = "Made with ❤️ for gamers.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(80.dp)) // Clearance for bottom navigation bar
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    iconColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = TextSecondary
                )
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = iconColor,
                checkedTrackColor = iconColor.copy(alpha = 0.3f),
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = DarkNavySurface
            )
        )
    }
}

@Composable
private fun SettingsSummaryRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            ),
            color = ElectricBlue
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF070A12)
@Composable
fun SettingsScreenPreview() {
    RecMeTheme {
        SettingsScreen(
            settings = AppSettings(),
            qualityConfig = VideoQualityConfig(),
            onMicVolumeChange = {},
            onGameAudioVolumeChange = {},
            onMicMuteToggle = {},
            onGameAudioMuteToggle = {},
            onNoiseCancellationToggle = {},
            onVoiceEnhancementToggle = {},
            onToggleFloatingControl = {},
            onWidgetSizeSelect = {},
            onWidgetOpacityChange = {},
            onHideWidgetDuringRecToggle = {},
            onToggleShakeToStop = {},
            onToggleShowTouches = {}
        )
    }
}
