package com.recme.recorder.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MotionPhotosAuto
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recme.recorder.domain.model.AppSettings
import com.recme.recorder.domain.model.Recording
import com.recme.recorder.domain.model.RecordingStatus
import com.recme.recorder.domain.model.StorageInfo
import com.recme.recorder.domain.model.VideoQualityConfig
import com.recme.recorder.presentation.components.GamingCard
import com.recme.recorder.presentation.components.GamingSectionHeader
import com.recme.recorder.presentation.components.GamingStorageBar
import com.recme.recorder.presentation.components.QualityTag
import com.recme.recorder.presentation.components.RecordingCard
import com.recme.recorder.presentation.components.StartRecordingButton
import com.recme.recorder.presentation.components.StatBadge
import com.recme.recorder.presentation.components.GlowingGamingCard
import com.recme.recorder.presentation.theme.CardBorderGradient
import com.recme.recorder.presentation.theme.DarkNavyBase
import com.recme.recorder.presentation.theme.DarkNavyCard
import com.recme.recorder.presentation.theme.DarkNavySurface
import com.recme.recorder.presentation.theme.ElectricBlue
import com.recme.recorder.presentation.theme.GamingGold
import com.recme.recorder.presentation.theme.GamingGreen
import com.recme.recorder.presentation.theme.NeonCyan
import com.recme.recorder.presentation.theme.NeonPurple
import com.recme.recorder.presentation.theme.RecMeTheme
import com.recme.recorder.presentation.theme.TextMuted
import com.recme.recorder.presentation.theme.TextPrimary
import com.recme.recorder.presentation.theme.TextSecondary

@Composable
fun HomeScreen(
    recordingStatus: RecordingStatus,
    qualityConfig: VideoQualityConfig,
    storageInfo: StorageInfo,
    recentRecordings: List<Recording>,
    settings: AppSettings,
    onStartRecordingClick: () -> Unit,
    onNavigateToQuality: () -> Unit,
    onNavigateToStorage: () -> Unit,
    onNavigateToRecordings: () -> Unit,
    onToggleFloatingControl: (Boolean) -> Unit,
    onToggleShakeToStop: (Boolean) -> Unit,
    onFavoriteClick: (String) -> Unit,
    onDeleteClick: (String) -> Unit,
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
        // App Header & Branding
        HomeHeaderSection()

        Spacer(modifier = Modifier.height(20.dp))

        // Hero Section: Glowing Start Recording Button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            StartRecordingButton(
                status = recordingStatus,
                onClick = onStartRecordingClick
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Selected Video Settings Summary Card
        GamingSectionHeader(
            title = "Video Quality Preset",
            subtitle = "Active capture parameters",
            actionText = "Configure",
            onActionClick = onNavigateToQuality
        )

        Spacer(modifier = Modifier.height(8.dp))

        GlowingGamingCard(
            onClick = onNavigateToQuality,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElectricBlue.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Current Configuration",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = qualityConfig.audioSource.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = TextSecondary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.horizontalGradient(listOf(ElectricBlue, NeonPurple))
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = qualityConfig.recordingMode.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp
                            ),
                            color = Color.Black
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Stats Badges Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatBadge(
                        label = "RES",
                        value = qualityConfig.resolution.label,
                        icon = Icons.Default.Videocam,
                        accentColor = ElectricBlue,
                        modifier = Modifier.weight(1f)
                    )
                    StatBadge(
                        label = "FPS",
                        value = qualityConfig.fps.label,
                        icon = Icons.Default.Speed,
                        accentColor = NeonPurple,
                        modifier = Modifier.weight(1f)
                    )
                    StatBadge(
                        label = "RATE",
                        value = qualityConfig.displayBitrateLabel,
                        icon = Icons.Default.GraphicEq,
                        accentColor = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Storage Information Card
        GamingSectionHeader(
            title = "Storage Overview",
            subtitle = storageInfo.calculateRemainingHours(qualityConfig.estimatedMBPerMinute) + " recording time left",
            actionText = "Manage",
            onActionClick = onNavigateToStorage
        )

        Spacer(modifier = Modifier.height(8.dp))

        GamingCard(
            onClick = onNavigateToStorage,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SdStorage,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = storageInfo.storageLocationName,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = TextSecondary
                        )
                    }

                    Text(
                        text = String.format("%.1f GB Free", storageInfo.freeSpaceGb),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = GamingGreen
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                GamingStorageBar(storageInfo = storageInfo)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Quick Settings Section
        GamingSectionHeader(
            title = "Quick Controls",
            subtitle = "Screen overlay & gesture options"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Floating Control Toggle Tile
            GamingCard(
                modifier = Modifier.weight(1f)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.SettingsSuggest,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Switch(
                            checked = settings.floatingControlEnabled,
                            onCheckedChange = onToggleFloatingControl,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElectricBlue,
                                checkedTrackColor = ElectricBlue.copy(alpha = 0.3f),
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = DarkNavySurface
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Floating Widget",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Overlay control ball",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                        color = TextSecondary
                    )
                }
            }

            // Shake to Stop Toggle Tile
            GamingCard(
                modifier = Modifier.weight(1f)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.MotionPhotosAuto,
                            contentDescription = null,
                            tint = NeonPurple,
                            modifier = Modifier.size(22.dp)
                        )
                        Switch(
                            checked = settings.shakeToStopEnabled,
                            onCheckedChange = onToggleShakeToStop,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = NeonPurple,
                                checkedTrackColor = NeonPurple.copy(alpha = 0.3f),
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = DarkNavySurface
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Shake to Stop",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Shake phone to finish",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                        color = TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Recent Recordings Section
        GamingSectionHeader(
            title = "Recent Clips",
            subtitle = "${recentRecordings.size} recordings available",
            actionText = "View All",
            onActionClick = onNavigateToRecordings
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (recentRecordings.isEmpty()) {
            GamingCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "No recordings captured yet. Tap Start Recording above to begin your first session!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            recentRecordings.take(3).forEach { item ->
                RecordingCard(
                    recording = item,
                    onPlayClick = { },
                    onFavoriteClick = { onFavoriteClick(item.id) },
                    onShareClick = { },
                    onDeleteClick = { onDeleteClick(item.id) },
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(80.dp)) // Clearance for bottom navigation bar
    }
}

@Composable
private fun HomeHeaderSection() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // RecMe Cyber Logo Badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(listOf(ElectricBlue, NeonPurple))
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = "RecMe Logo",
                    tint = Color.Black,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "RecMe",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 22.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(ElectricBlue.copy(alpha = 0.2f))
                            .border(0.5.dp, ElectricBlue, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "PRO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ElectricBlue
                        )
                    }
                }
                Text(
                    text = "Ultra HD Screen Recorder",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = TextSecondary
                )
            }
        }

        // Live Audio Status Chip
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(DarkNavyCard)
                .border(1.dp, ElectricBlue.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(GamingGreen)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "MIC + SYSTEM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF070A12)
@Composable
fun HomeScreenPreview() {
    RecMeTheme {
        HomeScreen(
            recordingStatus = RecordingStatus.READY,
            qualityConfig = VideoQualityConfig(),
            storageInfo = StorageInfo(),
            recentRecordings = emptyList(),
            settings = AppSettings(),
            onStartRecordingClick = {},
            onNavigateToQuality = {},
            onNavigateToStorage = {},
            onNavigateToRecordings = {},
            onToggleFloatingControl = {},
            onToggleShakeToStop = {},
            onFavoriteClick = {},
            onDeleteClick = {}
        )
    }
}
