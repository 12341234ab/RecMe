package com.recme.recorder.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recme.recorder.domain.model.StorageInfo
import com.recme.recorder.presentation.theme.DarkNavyBorder
import com.recme.recorder.presentation.theme.DarkNavyElevated
import com.recme.recorder.presentation.theme.DarkNavySurface
import com.recme.recorder.presentation.theme.ElectricBlue
import com.recme.recorder.presentation.theme.NeonPurple
import com.recme.recorder.presentation.theme.TextPrimary
import com.recme.recorder.presentation.theme.TextSecondary

@Composable
fun GamingStorageBar(
    storageInfo: StorageInfo,
    modifier: Modifier = Modifier
) {
    val recMeWeight = storageInfo.recMeUsagePercentage.coerceAtLeast(1f)
    val systemWeight = storageInfo.usedBySystemPercentage.coerceAtLeast(1f)
    val freeWeight = storageInfo.freePercentage.coerceAtLeast(1f)

    Column(modifier = modifier.fillMaxWidth()) {
        // Multi-segment progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(DarkNavyElevated)
                .border(1.dp, DarkNavyBorder, RoundedCornerShape(7.dp))
        ) {
            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                // RecMe segment
                Box(
                    modifier = Modifier
                        .weight(recMeWeight)
                        .fillMaxHeight()
                        .background(ElectricBlue)
                )

                Spacer(modifier = Modifier.width(2.dp))

                // System / Apps segment
                Box(
                    modifier = Modifier
                        .weight(systemWeight)
                        .fillMaxHeight()
                        .background(NeonPurple)
                )

                Spacer(modifier = Modifier.width(2.dp))

                // Free space segment
                Box(
                    modifier = Modifier
                        .weight(freeWeight)
                        .fillMaxHeight()
                        .background(DarkNavySurface)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Legend row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val recMeLabel = if (storageInfo.usedByRecMeGb > 0.0 && storageInfo.usedByRecMeGb < 0.1) {
                String.format(java.util.Locale.US, "%.0f MB", storageInfo.usedByRecMeGb * 1024.0)
            } else {
                String.format(java.util.Locale.US, "%.1f GB", storageInfo.usedByRecMeGb)
            }

            StorageLegendItem(
                color = ElectricBlue,
                label = "RecMe Videos",
                value = recMeLabel
            )

            StorageLegendItem(
                color = NeonPurple,
                label = "System & Apps",
                value = String.format(java.util.Locale.US, "%.1f GB", storageInfo.usedBySystemGb)
            )

            StorageLegendItem(
                color = TextSecondary,
                label = "Free Space",
                value = String.format(java.util.Locale.US, "%.1f GB", storageInfo.freeSpaceGb)
            )
        }
    }
}

@Composable
private fun StorageLegendItem(
    color: Color,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                color = TextSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary
            )
        }
    }
}
