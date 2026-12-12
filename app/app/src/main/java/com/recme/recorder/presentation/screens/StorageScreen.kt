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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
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
import com.recme.recorder.data.engine.PerformanceMonitor
import com.recme.recorder.domain.model.StorageInfo
import com.recme.recorder.presentation.components.GamingCard
import com.recme.recorder.presentation.components.GamingFilterChip
import com.recme.recorder.presentation.components.GamingOutlineButton
import com.recme.recorder.presentation.components.GamingSectionHeader
import com.recme.recorder.presentation.components.GamingStorageBar
import com.recme.recorder.presentation.components.GlowingGamingCard
import com.recme.recorder.presentation.theme.DarkNavyBase
import com.recme.recorder.presentation.theme.DarkNavyBorder
import com.recme.recorder.presentation.theme.DarkNavyCard
import com.recme.recorder.presentation.theme.DarkNavySurface
import com.recme.recorder.presentation.theme.ElectricBlue
import com.recme.recorder.presentation.theme.GamingGreen
import com.recme.recorder.presentation.theme.GamingRed
import com.recme.recorder.presentation.theme.NeonPurple
import com.recme.recorder.presentation.theme.RecMeTheme
import com.recme.recorder.presentation.theme.TextMuted
import com.recme.recorder.presentation.theme.TextPrimary
import com.recme.recorder.presentation.theme.TextSecondary

@Composable
fun StorageScreen(
    storageInfo: StorageInfo,
    estimatedMbPerMin: Int,
    performanceSnapshot: PerformanceMonitor.PerformanceSnapshot = PerformanceMonitor.PerformanceSnapshot(),
    onAutoDeleteDaysSelect: (Int) -> Unit,
    onCleanCacheClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val autoDeleteOptions = listOf(0, 7, 14, 30)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkNavyBase)
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        // Top Header
        GamingSectionHeader(
            title = "Storage Analytics & Performance",
            subtitle = "Device memory, thermal status & storage target"
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Low Storage Warning Banner
        if (storageInfo.isLowStorageWarning) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GamingRed.copy(alpha = 0.2f))
                    .border(1.dp, GamingRed, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = GamingRed,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Low Storage Warning",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = GamingRed
                        )
                        Text(
                            text = "Free space is below 1.5 GB. Clear clips before recording high bitrate video.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                            color = TextPrimary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Hero Storage Visual Card
        GlowingGamingCard(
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
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElectricBlue.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SdStorage,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Device Storage",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = String.format(
                                    java.util.Locale.US,
                                    "%.1f GB free of %.1f GB",
                                    storageInfo.freeSpaceGb,
                                    storageInfo.totalSpaceGb
                                ),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = TextSecondary
                            )
                        }
                    }

                    Text(
                        text = String.format(java.util.Locale.US, "%.0f%% Free", storageInfo.freePercentage),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp
                        ),
                        color = GamingGreen
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                GamingStorageBar(storageInfo = storageInfo)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Performance & Thermal Monitor Card
        GamingSectionHeader(
            title = "System Performance & Thermal Status",
            subtitle = "CPU thermal status & JVM memory monitor"
        )

        Spacer(modifier = Modifier.height(8.dp))

        GamingCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Thermal Status Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Thermostat,
                            contentDescription = null,
                            tint = if (performanceSnapshot.isThermalThrottling) GamingRed else GamingGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Thermal Status",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = performanceSnapshot.thermalStatusLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = TextSecondary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (performanceSnapshot.isThermalThrottling) GamingRed.copy(alpha = 0.2f)
                                else GamingGreen.copy(alpha = 0.15f)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (performanceSnapshot.isThermalThrottling) "THROTTLING" else "OPTIMAL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (performanceSnapshot.isThermalThrottling) GamingRed else GamingGreen
                        )
                    }
                }

                // Memory Usage Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "JVM Heap Memory",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = TextSecondary
                        )
                    }

                    Text(
                        text = "${performanceSnapshot.usedMemoryMb} MB / ${performanceSnapshot.maxMemoryMb} MB",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ElectricBlue
                    )
                }

                // Encoded Video Frames & Hardware Codec Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = NeonPurple,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Hardware Video Encoder",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = TextSecondary
                        )
                    }

                    Text(
                        text = "Prefer Hardware H.264",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = NeonPurple
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Remaining Capacity Banner
        GamingCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NeonPurple.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = NeonPurple,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Estimated Remaining Time",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = storageInfo.calculateRemainingHours(estimatedMbPerMin) + " at current quality preset",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = ElectricBlue
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Storage Directory Path Card
        GamingSectionHeader(
            title = "Target Storage Location",
            subtitle = "Where your clips are saved"
        )

        Spacer(modifier = Modifier.height(8.dp))

        GamingCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderSpecial,
                        contentDescription = null,
                        tint = ElectricBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = storageInfo.storageLocationName,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Path: /storage/emulated/0/DCIM/RecMe/",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Auto-Delete Old Recordings Setting
        GamingSectionHeader(
            title = "Auto-Cleanup Policy",
            subtitle = "Automatically delete old clips to save space"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            autoDeleteOptions.forEach { days ->
                val label = if (days == 0) "Disabled" else "$days Days"
                val isSelected = storageInfo.autoDeleteDays == days

                GamingFilterChip(
                    text = label,
                    isSelected = isSelected,
                    onClick = { onAutoDeleteDaysSelect(days) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Cache & Maintenance Action Card
        GamingSectionHeader(
            title = "Storage Maintenance",
            subtitle = "Clear temporary thumbnail caches & free system memory"
        )

        Spacer(modifier = Modifier.height(8.dp))

        GamingCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CleaningServices,
                        contentDescription = null,
                        tint = NeonPurple,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Clean Temp Cache",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Clears temporary thumbnails & app cache",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                            color = TextSecondary
                        )
                    }
                }

                GamingOutlineButton(
                    text = "Clean",
                    onClick = onCleanCacheClick,
                    borderColor = NeonPurple
                )
            }
        }

        Spacer(modifier = Modifier.height(80.dp)) // Clearance for bottom navigation bar
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF070A12)
@Composable
fun StorageScreenPreview() {
    RecMeTheme {
        StorageScreen(
            storageInfo = StorageInfo(),
            estimatedMbPerMin = 120,
            onAutoDeleteDaysSelect = {},
            onCleanCacheClick = {}
        )
    }
}
