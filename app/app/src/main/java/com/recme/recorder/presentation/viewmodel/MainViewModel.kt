package com.recme.recorder.presentation.viewmodel

import android.app.Application
import android.os.Environment
import android.os.StatFs
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.recme.recorder.data.repository.RecMeRepository
import com.recme.recorder.data.repository.SettingsRepository
import com.recme.recorder.domain.model.AppSettings
import com.recme.recorder.domain.model.AudioSource
import com.recme.recorder.domain.model.BitrateOption
import com.recme.recorder.domain.model.CountdownTimer
import com.recme.recorder.domain.model.FpsOption
import com.recme.recorder.domain.model.Recording
import com.recme.recorder.domain.model.RecordingMode
import com.recme.recorder.domain.model.RecordingOrientation
import com.recme.recorder.domain.model.RecordingStatus
import com.recme.recorder.domain.model.Resolution
import com.recme.recorder.domain.model.StorageInfo
import com.recme.recorder.domain.model.VideoEncoder
import com.recme.recorder.domain.model.VideoQualityConfig
import com.recme.recorder.domain.model.WidgetSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val repository = RecMeRepository()

    val recordings: StateFlow<List<Recording>> = repository.recordings
    val storageInfo: StateFlow<StorageInfo> = repository.storageInfo
    val recordingStatus: StateFlow<RecordingStatus> = repository.recordingStatus

    val qualityConfig: StateFlow<VideoQualityConfig> = settingsRepository.qualityConfigFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = VideoQualityConfig()
        )

    val settings: StateFlow<AppSettings> = settingsRepository.appSettingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow("All")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _sortMode = MutableStateFlow("Newest") // Newest vs Oldest
    val sortMode: StateFlow<String> = _sortMode.asStateFlow()

    private val _activeToast = MutableStateFlow<String?>(null)
    val activeToast: StateFlow<String?> = _activeToast.asStateFlow()

    private val mediaStoreScanner = com.recme.recorder.data.repository.MediaStoreVideoScanner(application)

    init {
        refreshStorageInfo()
        scanRealRecordings()
    }

    fun scanRealRecordings() {
        viewModelScope.launch(Dispatchers.IO) {
            val scannedClips = mediaStoreScanner.scanSavedRecordings()
            repository.setRecordings(scannedClips)
            refreshStorageInfo()
        }
    }

    fun refreshStorageInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
                val totalGb = stat.totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                val freeGb = stat.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                val recMeGb = recordings.value.sumOf { it.fileSizeMb } / 1024.0
                val systemGb = (totalGb - freeGb - recMeGb).coerceAtLeast(0.0)

                repository.updateStorageInfo(
                    StorageInfo(
                        totalSpaceGb = totalGb,
                        usedByRecMeGb = recMeGb,
                        usedBySystemGb = systemGb,
                        autoDeleteDays = settings.value.autoDeleteOldRecordingsDays
                    )
                )
            } catch (_: Exception) {
            }
        }
    }

    fun cleanAppCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val cacheDir = getApplication<Application>().cacheDir
            val freedBytes = calculateDirSize(cacheDir)
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            refreshStorageInfo()
            val freedMb = freedBytes / (1024.0 * 1024.0)
            showToast(
                if (freedMb >= 0.1) {
                    String.format(java.util.Locale.US, "Cache cleaned! %.1f MB freed.", freedMb)
                } else {
                    "App cache is already clean."
                }
            )
        }
    }

    private fun calculateDirSize(dir: java.io.File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { file ->
            total += if (file.isDirectory) calculateDirSize(file) else file.length()
        }
        return total
    }

    fun setSortMode(mode: String) {
        _sortMode.value = mode
    }

    fun addRecording(recording: Recording) {
        repository.addRecording(recording)
        refreshStorageInfo()
        showToast("New recording saved: ${recording.title}")
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun updateResolution(resolution: Resolution) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateResolution(resolution)
        }
        showToast("Resolution set to ${resolution.label}")
    }

    fun updateFps(fps: FpsOption) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateFps(fps)
        }
        showToast("Framerate set to ${fps.label}")
    }

    fun updateBitrate(bitrate: BitrateOption) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateBitrate(bitrate)
        }
        showToast("Bitrate set to ${bitrate.label}")
    }

    fun updateVideoEncoder(encoder: VideoEncoder) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateVideoEncoder(encoder)
        }
        showToast("Video Codec: ${encoder.label}")
    }

    fun updateAudioSource(audioSource: AudioSource) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateAudioSource(audioSource)
        }
        showToast("Audio Source: ${audioSource.label}")
    }

    fun updateMicVolume(volume: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateMicVolume(volume)
        }
    }

    fun updateGameAudioVolume(volume: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateGameAudioVolume(volume)
        }
    }

    fun updateMicMute(muted: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateMicMute(muted)
        }
        showToast(if (muted) "Microphone muted" else "Microphone unmuted")
    }

    fun updateGameAudioMute(muted: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateGameAudioMute(muted)
        }
        showToast(if (muted) "Game audio muted" else "Game audio unmuted")
    }

    fun updateNoiseCancellation(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateNoiseCancellation(enabled)
        }
        showToast(if (enabled) "Noise cancellation enabled" else "Noise cancellation disabled")
    }

    fun updateVoiceEnhancement(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateVoiceEnhancement(enabled)
        }
        showToast(if (enabled) "Voice enhancement enabled" else "Voice enhancement disabled")
    }

    fun updateRecordingOrientation(orientation: RecordingOrientation) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateRecordingOrientation(orientation)
        }
        showToast("Orientation: ${orientation.label}")
    }

    fun updateRecordingMode(mode: RecordingMode) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateRecordingMode(mode)
            when (mode) {
                RecordingMode.ESPORTS_ULTRA -> {
                    settingsRepository.updateResolution(Resolution.FHD_1080P)
                    settingsRepository.updateFps(FpsOption.FPS_60)
                    settingsRepository.updateBitrate(BitrateOption.BITRATE_24)
                }
                RecordingMode.GAME_MODE -> {
                    settingsRepository.updateFps(FpsOption.FPS_60)
                    settingsRepository.updateBitrate(BitrateOption.BITRATE_16)
                }
                RecordingMode.STANDARD -> {
                    settingsRepository.updateFps(FpsOption.FPS_30)
                    settingsRepository.updateBitrate(BitrateOption.BITRATE_12)
                }
            }
        }
        val msg = when (mode) {
            RecordingMode.ESPORTS_ULTRA -> "Esports Ultra: 1080p • 60 FPS • 24 Mbps"
            RecordingMode.GAME_MODE -> "Game Mode: 60 FPS • 16 Mbps"
            RecordingMode.STANDARD -> "Standard Mode: 30 FPS • 12 Mbps"
        }
        showToast(msg)
    }

    fun updateCountdownTimer(timer: CountdownTimer) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateCountdownTimer(timer)
        }
        showToast("Countdown Timer: ${timer.label}")
    }

    fun updateFloatingControl(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateFloatingControl(enabled)
        }
        showToast(if (enabled) "Floating widget enabled" else "Floating widget disabled")
    }

    fun updateWidgetSize(size: WidgetSize) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateWidgetSize(size)
        }
        showToast("Widget Size: ${size.label}")
    }

    fun updateWidgetOpacity(opacity: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateWidgetOpacity(opacity)
        }
    }

    fun updateWidgetPosition(x: Int, y: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateWidgetPosition(x, y)
        }
    }

    fun updateHideWidgetDuringRecording(hide: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateHideWidgetDuringRecording(hide)
        }
        showToast(if (hide) "Widget will hide during recording" else "Widget visible during recording")
    }

    fun updateShakeToStop(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateShakeToStop(enabled)
        }
        showToast(if (enabled) "Shake to stop enabled" else "Shake to stop disabled")
    }

    fun updateShowTouches(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateShowTouches(enabled)
        }
        showToast(if (enabled) "Screen touches enabled" else "Screen touches disabled")
    }

    fun updateAutoDeleteDays(days: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.updateAutoDeleteDays(days)
        }
        repository.updateAutoDeleteDays(days)
        showToast(if (days == 0) "Auto-delete disabled" else "Auto-delete set to $days days")
    }

    fun toggleFavorite(recordingId: String) {
        repository.toggleFavorite(recordingId)
    }

    fun deleteRecording(recordingId: String) {
        val target = recordings.value.find { it.id == recordingId }
        if (target != null) {
            deleteRecordingReal(getApplication(), target)
        } else {
            repository.deleteRecording(recordingId)
            showToast("Recording deleted")
        }
    }

    fun playRecordingReal(context: android.content.Context, recording: Recording) {
        com.recme.recorder.data.repository.RecordingOperationsUtil.playVideo(context, recording)
    }

    fun shareRecordingReal(context: android.content.Context, recording: Recording) {
        com.recme.recorder.data.repository.RecordingOperationsUtil.shareVideo(context, recording)
    }

    fun deleteRecordingReal(context: android.content.Context, recording: Recording) {
        viewModelScope.launch(Dispatchers.IO) {
            val deleted = com.recme.recorder.data.repository.RecordingOperationsUtil.deleteVideo(context, recording)
            repository.deleteRecording(recording.id)
            refreshStorageInfo()
            if (deleted) {
                showToast("Recording deleted permanently")
            } else {
                showToast("Recording removed from list")
            }
        }
    }

    fun renameRecordingReal(context: android.content.Context, recording: Recording, newTitle: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val renamed = com.recme.recorder.data.repository.RecordingOperationsUtil.renameVideo(context, recording, newTitle)
            scanRealRecordings()
            if (renamed) {
                showToast("Renamed clip to '$newTitle'")
            } else {
                showToast("Updated clip title")
            }
        }
    }

    fun syncRecordingStatus(status: RecordingStatus) {
        repository.setRecordingStatus(status)
    }

    fun setRecordingStatus(status: RecordingStatus) {
        repository.setRecordingStatus(status)
        val msg = when (status) {
            RecordingStatus.RECORDING -> "Recording session active!"
            RecordingStatus.READY -> "Recording session stopped."
            RecordingStatus.PAUSED -> "Recording session paused."
        }
        showToast(msg)
    }

    fun toggleRecordingStatus() {
        repository.toggleRecordingStatus()
    }

    fun showToast(message: String) {
        _activeToast.value = message
    }

    fun clearToast() {
        _activeToast.value = null
    }
}
