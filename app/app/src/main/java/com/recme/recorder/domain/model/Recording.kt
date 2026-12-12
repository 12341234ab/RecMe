package com.recme.recorder.domain.model

import android.graphics.Bitmap
import android.net.Uri
import java.util.Locale

data class Recording(
    val id: String,
    val title: String,
    val gameName: String,
    val durationSeconds: Long,
    val resolution: String,
    val fps: Int,
    val bitrateMbps: Int,
    val fileSizeMb: Double,
    val formattedDate: String,
    val contentUri: Uri? = null,
    val filePath: String? = null,
    val thumbnailBitmap: Bitmap? = null,
    val isFavorite: Boolean = false,
    val tags: List<String> = emptyList()
) {
    val formattedDuration: String
        get() {
            val mins = durationSeconds / 60
            val secs = durationSeconds % 60
            val hours = mins / 60
            return if (hours > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", hours, mins % 60, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }

    val formattedSize: String
        get() {
            return if (fileSizeMb >= 1024) {
                String.format(Locale.US, "%.2f GB", fileSizeMb / 1024.0)
            } else {
                String.format(Locale.US, "%.0f MB", fileSizeMb)
            }
        }
}
