package com.recme.recorder.data.repository

import com.recme.recorder.domain.model.AppSettings
import com.recme.recorder.domain.model.AudioSource
import com.recme.recorder.domain.model.BitrateOption
import com.recme.recorder.domain.model.FpsOption
import com.recme.recorder.domain.model.Recording
import com.recme.recorder.domain.model.RecordingStatus
import com.recme.recorder.domain.model.Resolution
import com.recme.recorder.domain.model.StorageInfo
import com.recme.recorder.domain.model.VideoQualityConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RecMeRepository {
    private val _recordings = MutableStateFlow<List<Recording>>(emptyList())
    val recordings: StateFlow<List<Recording>> = _recordings.asStateFlow()

    private val _qualityConfig = MutableStateFlow(VideoQualityConfig())
    val qualityConfig: StateFlow<VideoQualityConfig> = _qualityConfig.asStateFlow()

    private val _storageInfo = MutableStateFlow(StorageInfo())
    val storageInfo: StateFlow<StorageInfo> = _storageInfo.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _recordingStatus = MutableStateFlow(RecordingStatus.READY)
    val recordingStatus: StateFlow<RecordingStatus> = _recordingStatus.asStateFlow()

    fun addRecording(recording: Recording) {
        val filtered = _recordings.value.filterNot { it.id == recording.id }
        _recordings.value = listOf(recording) + filtered
    }

    fun setRecordings(recordings: List<Recording>) {
        val favoriteIds = _recordings.value.filter { it.isFavorite }.map { it.id }.toSet()
        _recordings.value = recordings.map { item ->
            if (item.id in favoriteIds) item.copy(isFavorite = true) else item
        }
    }

    fun updateResolution(resolution: Resolution) {
        _qualityConfig.value = _qualityConfig.value.copy(resolution = resolution)
    }

    fun updateFps(fps: FpsOption) {
        _qualityConfig.value = _qualityConfig.value.copy(fps = fps)
    }

    fun updateBitrate(bitrate: BitrateOption) {
        _qualityConfig.value = _qualityConfig.value.copy(bitrate = bitrate)
    }

    fun updateAudioSource(audioSource: AudioSource) {
        _qualityConfig.value = _qualityConfig.value.copy(audioSource = audioSource)
    }

    fun toggleFavorite(recordingId: String) {
        _recordings.value = _recordings.value.map { item ->
            if (item.id == recordingId) item.copy(isFavorite = !item.isFavorite) else item
        }
    }

    fun deleteRecording(recordingId: String) {
        _recordings.value = _recordings.value.filterNot { it.id == recordingId }
    }

    fun toggleFloatingControl(enabled: Boolean) {
        _settings.value = _settings.value.copy(floatingControlEnabled = enabled)
    }

    fun toggleShakeToStop(enabled: Boolean) {
        _settings.value = _settings.value.copy(shakeToStopEnabled = enabled)
    }

    fun toggleShowTouches(enabled: Boolean) {
        _settings.value = _settings.value.copy(showTouchesEnabled = enabled)
    }

    fun updateAutoDeleteDays(days: Int) {
        _settings.value = _settings.value.copy(autoDeleteOldRecordingsDays = days)
        _storageInfo.value = _storageInfo.value.copy(autoDeleteDays = days)
    }

    fun setRecordingStatus(status: RecordingStatus) {
        _recordingStatus.value = status
    }

    fun toggleRecordingStatus() {
        _recordingStatus.value = when (_recordingStatus.value) {
            RecordingStatus.READY -> RecordingStatus.RECORDING
            RecordingStatus.RECORDING -> RecordingStatus.READY
            RecordingStatus.PAUSED -> RecordingStatus.READY
        }
    }

    fun updateStorageInfo(info: StorageInfo) {
        _storageInfo.value = info
    }
}
