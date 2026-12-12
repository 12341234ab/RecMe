package com.recme.recorder.domain.model

data class StorageInfo(
    val totalSpaceGb: Double = 0.0,
    val usedByRecMeGb: Double = 0.0,
    val usedBySystemGb: Double = 0.0,
    val storageLocationName: String = "Internal Storage (/DCIM/RecMe)",
    val storageDestinationType: String = "Internal Storage",
    val autoDeleteDays: Int = 0
) {
    val freeSpaceGb: Double
        get() = (totalSpaceGb - usedByRecMeGb - usedBySystemGb).coerceAtLeast(0.0)

    val isLowStorageWarning: Boolean
        get() = totalSpaceGb > 0.0 && freeSpaceGb < 1.5 // Warn when available space is under 1.5 GB

    val recMeUsagePercentage: Float
        get() = if (totalSpaceGb > 0.0) ((usedByRecMeGb / totalSpaceGb) * 100).toFloat().coerceIn(0f, 100f) else 0f

    val freePercentage: Float
        get() = if (totalSpaceGb > 0.0) ((freeSpaceGb / totalSpaceGb) * 100).toFloat().coerceIn(0f, 100f) else 0f

    val usedBySystemPercentage: Float
        get() = if (totalSpaceGb > 0.0) ((usedBySystemGb / totalSpaceGb) * 100).toFloat().coerceIn(0f, 100f) else 0f

    fun calculateRemainingHours(estimatedMbPerMin: Int): String {
        if (totalSpaceGb <= 0.0 || estimatedMbPerMin <= 0) return "Calculating..."
        val remainingMb = freeSpaceGb * 1024
        val totalMins = (remainingMb / estimatedMbPerMin).toInt()
        val hours = totalMins / 60
        val mins = totalMins % 60
        return if (hours > 0) "~${hours}h ${mins}m" else "~${mins}m"
    }
}
