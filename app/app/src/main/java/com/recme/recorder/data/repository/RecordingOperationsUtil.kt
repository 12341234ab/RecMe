package com.recme.recorder.data.repository

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import com.recme.recorder.domain.model.Recording
import java.io.File

object RecordingOperationsUtil {

    private const val TAG = "RecordingOperationsUtil"

    fun playVideo(context: Context, recording: Recording) {
        val uri = recording.contentUri
        if (uri == null) {
            Toast.makeText(context, "Cannot play: Video URI unavailable", Toast.LENGTH_SHORT).show()
            return
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "No video player app found", e)
            Toast.makeText(context, "No video player app found on device", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareVideo(context: Context, recording: Recording) {
        val uri = recording.contentUri
        if (uri == null) {
            Toast.makeText(context, "Cannot share: Video URI unavailable", Toast.LENGTH_SHORT).show()
            return
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            val chooser = Intent.createChooser(intent, "Share Recording").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing video", e)
            Toast.makeText(context, "Failed to share video", Toast.LENGTH_SHORT).show()
        }
    }

    fun deleteVideo(context: Context, recording: Recording): Boolean {
        val uri = recording.contentUri
        if (uri != null) {
            try {
                val deleted = context.contentResolver.delete(uri, null, null)
                if (deleted > 0) return true
            } catch (e: Exception) {
                Log.e(TAG, "MediaStore delete failed", e)
            }
        }

        recording.filePath?.let { path ->
            try {
                val file = File(path)
                if (file.exists()) {
                    return file.delete()
                }
            } catch (e: Exception) {
                Log.e(TAG, "File delete failed", e)
            }
        }

        return false
    }

    fun renameVideo(context: Context, recording: Recording, newTitle: String): Boolean {
        val cleanName = if (newTitle.endsWith(".mp4")) newTitle else "$newTitle.mp4"
        val uri = recording.contentUri
        if (uri != null) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, cleanName)
                }
                val updated = context.contentResolver.update(uri, values, null, null)
                if (updated > 0) return true
            } catch (e: Exception) {
                Log.e(TAG, "MediaStore rename failed", e)
            }
        }
        return false
    }
}
