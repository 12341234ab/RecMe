package com.recme.recorder.data.repository

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import com.recme.recorder.domain.model.Recording
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaStoreVideoScanner(
    private val context: Context
) {
    companion object {
        private const val TAG = "MediaStoreVideoScanner"
    }

    suspend fun scanSavedRecordings(): List<Recording> = withContext(Dispatchers.IO) {
        val recordingsList = mutableListOf<Recording>()

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.BITRATE,
            MediaStore.Video.Media.DATA
        )

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )

            cursor?.use { c ->
                val idColumn = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameColumn = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationColumn = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeColumn = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateColumn = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val widthColumn = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightColumn = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val bitrateColumn = c.getColumnIndex(MediaStore.Video.Media.BITRATE)
                val dataColumn = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)

                while (c.moveToNext()) {
                    val id = c.getLong(idColumn)
                    val displayName = c.getString(nameColumn) ?: "RecMe Clip"
                    val durationMs = c.getLong(durationColumn)
                    val sizeBytes = c.getLong(sizeColumn)
                    val dateSeconds = c.getLong(dateColumn)
                    val width = c.getInt(widthColumn)
                    val height = c.getInt(heightColumn)
                    val bitrateBps = if (bitrateColumn >= 0) c.getLong(bitrateColumn) else 0L
                    val dataPath = c.getString(dataColumn) ?: ""

                    // Filter only RecMe recordings
                    val isRecMeClip = displayName.contains("RecMe", ignoreCase = true) ||
                            dataPath.contains("RecMe", ignoreCase = true)

                    if (!isRecMeClip) {
                        continue
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    // Verify file exists and is readable
                    if (dataPath.isNotEmpty() && !File(dataPath).exists()) {
                        continue
                    }

                    val thumbnailBitmap = loadThumbnail(contentUri)
                    val durationSec = if (durationMs > 0) durationMs / 1000L else 10L
                    val sizeMb = (sizeBytes.toDouble() / (1024.0 * 1024.0)).coerceAtLeast(0.1)
                    val actualBitrateMbps = if (bitrateBps > 0L) {
                        ((bitrateBps + 500_000L) / 1_000_000L).toInt().coerceAtLeast(1)
                    } else if (durationSec > 0L && sizeBytes > 0L) {
                        ((sizeBytes * 8.0) / (durationSec * 1_000_000.0)).toInt().coerceAtLeast(1)
                    } else {
                        16
                    }

                    val resolutionLabel = when {
                        width >= 1920 || height >= 1080 -> "1080p FHD"
                        width >= 1280 || height >= 720 -> "720p HD"
                        else -> "1080p FHD"
                    }

                    val formattedDateStr = if (dateSeconds > 0) {
                        SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(dateSeconds * 1000L))
                    } else {
                        "Today, " + SimpleDateFormat("HH:mm", Locale.US).format(Date())
                    }

                    val cleanTitle = displayName.removeSuffix(".mp4").replace("_", " ")

                    recordingsList.add(
                        Recording(
                            id = "rec_$id",
                            title = cleanTitle,
                            gameName = "RecMe Capture",
                            durationSeconds = durationSec,
                            resolution = resolutionLabel,
                            fps = 60,
                            bitrateMbps = actualBitrateMbps,
                            fileSizeMb = sizeMb,
                            formattedDate = formattedDateStr,
                            contentUri = contentUri,
                            filePath = dataPath,
                            thumbnailBitmap = thumbnailBitmap,
                            isFavorite = false,
                            tags = listOf(resolutionLabel, "60 FPS", "MP4")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning MediaStore videos", e)
        }

        return@withContext recordingsList
    }

    private fun loadThumbnail(uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(320, 200), null)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}
