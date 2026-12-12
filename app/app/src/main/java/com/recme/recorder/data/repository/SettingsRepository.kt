package com.recme.recorder.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.recme.recorder.domain.model.AppSettings
import com.recme.recorder.domain.model.AudioSource
import com.recme.recorder.domain.model.BitrateOption
import com.recme.recorder.domain.model.CountdownTimer
import com.recme.recorder.domain.model.FpsOption
import com.recme.recorder.domain.model.RecordingMode
import com.recme.recorder.domain.model.RecordingOrientation
import com.recme.recorder.domain.model.Resolution
import com.recme.recorder.domain.model.VideoEncoder
import com.recme.recorder.domain.model.VideoQualityConfig
import com.recme.recorder.domain.model.WidgetSize
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "recme_settings")

class SettingsRepository(private val context: Context) {

    private object PreferenceKeys {
        val RESOLUTION = stringPreferencesKey("resolution")
        val FPS = intPreferencesKey("fps")
        val BITRATE = intPreferencesKey("bitrate")
        val VIDEO_CODEC = stringPreferencesKey("video_codec")
        val AUDIO_SOURCE = stringPreferencesKey("audio_source")
        val MIC_VOLUME = intPreferencesKey("mic_volume")
        val GAME_AUDIO_VOLUME = intPreferencesKey("game_audio_volume")
        val MIC_MUTE = booleanPreferencesKey("mic_mute")
        val GAME_AUDIO_MUTE = booleanPreferencesKey("game_audio_mute")
        val NOISE_CANCELLATION = booleanPreferencesKey("noise_cancellation")
        val VOICE_ENHANCEMENT = booleanPreferencesKey("voice_enhancement")
        val RECORDING_ORIENTATION = stringPreferencesKey("recording_orientation")
        val RECORDING_MODE = stringPreferencesKey("recording_mode")
        val COUNTDOWN_TIMER = intPreferencesKey("countdown_timer")
        val FLOATING_CONTROL = booleanPreferencesKey("floating_control")
        val WIDGET_SIZE = stringPreferencesKey("widget_size")
        val WIDGET_OPACITY = intPreferencesKey("widget_opacity")
        val HIDE_WIDGET_DURING_REC = booleanPreferencesKey("hide_widget_during_rec")
        val WIDGET_LAST_X = intPreferencesKey("widget_last_x")
        val WIDGET_LAST_Y = intPreferencesKey("widget_last_y")
        val SHAKE_TO_STOP = booleanPreferencesKey("shake_to_stop")
        val SHOW_TOUCHES = booleanPreferencesKey("show_touches")
        val TARGET_STORAGE_DIR = stringPreferencesKey("target_storage_dir")
        val AUTO_DELETE_DAYS = intPreferencesKey("auto_delete_days")
    }

    val qualityConfigFlow: Flow<VideoQualityConfig> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            mapToQualityConfig(preferences)
        }

    val appSettingsFlow: Flow<AppSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            mapToAppSettings(preferences)
        }

    suspend fun updateResolution(resolution: Resolution) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.RESOLUTION] = resolution.name
        }
    }

    suspend fun updateFps(fps: FpsOption) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.FPS] = fps.value
        }
    }

    suspend fun updateBitrate(bitrate: BitrateOption) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.BITRATE] = bitrate.valueMbps
        }
    }

    suspend fun updateVideoEncoder(encoder: VideoEncoder) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.VIDEO_CODEC] = encoder.name
        }
    }

    suspend fun updateAudioSource(source: AudioSource) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.AUDIO_SOURCE] = source.name
        }
    }

    suspend fun updateMicVolume(volume: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.MIC_VOLUME] = volume.coerceIn(0, 100)
        }
    }

    suspend fun updateGameAudioVolume(volume: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.GAME_AUDIO_VOLUME] = volume.coerceIn(0, 100)
        }
    }

    suspend fun updateMicMute(muted: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.MIC_MUTE] = muted
        }
    }

    suspend fun updateGameAudioMute(muted: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.GAME_AUDIO_MUTE] = muted
        }
    }

    suspend fun updateNoiseCancellation(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.NOISE_CANCELLATION] = enabled
        }
    }

    suspend fun updateVoiceEnhancement(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.VOICE_ENHANCEMENT] = enabled
        }
    }

    suspend fun updateRecordingOrientation(orientation: RecordingOrientation) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.RECORDING_ORIENTATION] = orientation.name
        }
    }

    suspend fun updateRecordingMode(mode: RecordingMode) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.RECORDING_MODE] = mode.name
        }
    }

    suspend fun updateCountdownTimer(timer: CountdownTimer) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.COUNTDOWN_TIMER] = timer.seconds
        }
    }

    suspend fun updateFloatingControl(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.FLOATING_CONTROL] = enabled
        }
    }

    suspend fun updateWidgetSize(size: WidgetSize) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.WIDGET_SIZE] = size.name
        }
    }

    suspend fun updateWidgetOpacity(opacity: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.WIDGET_OPACITY] = opacity.coerceIn(30, 100)
        }
    }

    suspend fun updateHideWidgetDuringRecording(hide: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.HIDE_WIDGET_DURING_REC] = hide
        }
    }

    suspend fun updateWidgetPosition(x: Int, y: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.WIDGET_LAST_X] = x
            preferences[PreferenceKeys.WIDGET_LAST_Y] = y
        }
    }

    suspend fun updateShakeToStop(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.SHAKE_TO_STOP] = enabled
        }
    }

    suspend fun updateShowTouches(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.SHOW_TOUCHES] = enabled
        }
    }

    suspend fun updateAutoDeleteDays(days: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.AUTO_DELETE_DAYS] = days
        }
    }

    private fun mapToQualityConfig(preferences: Preferences): VideoQualityConfig {
        val resName = preferences[PreferenceKeys.RESOLUTION]
        val resolution = Resolution.entries.find { it.name == resName } ?: Resolution.FHD_1080P

        val fpsVal = preferences[PreferenceKeys.FPS]
        val fps = FpsOption.entries.find { it.value == fpsVal } ?: FpsOption.FPS_60

        val bitrateVal = preferences[PreferenceKeys.BITRATE]
        val bitrate = if (bitrateVal != null && bitrateVal > 24) {
            BitrateOption.BITRATE_24
        } else {
            BitrateOption.entries.find { it.valueMbps == bitrateVal } ?: BitrateOption.BITRATE_16
        }

        val codecName = preferences[PreferenceKeys.VIDEO_CODEC]
        val encoder = VideoEncoder.entries.find { it.name == codecName } ?: VideoEncoder.H264

        val audioName = preferences[PreferenceKeys.AUDIO_SOURCE]
        val audioSource = AudioSource.entries.find { it.name == audioName } ?: AudioSource.INTERNAL_AND_MIC

        val orientName = preferences[PreferenceKeys.RECORDING_ORIENTATION]
        val orientation = RecordingOrientation.entries.find { it.name == orientName } ?: RecordingOrientation.AUTO

        val modeName = preferences[PreferenceKeys.RECORDING_MODE]
        val recordingMode = RecordingMode.entries.find { it.name == modeName } ?: RecordingMode.GAME_MODE

        val timerVal = preferences[PreferenceKeys.COUNTDOWN_TIMER]
        val countdownTimer = CountdownTimer.entries.find { it.seconds == timerVal } ?: CountdownTimer.SECONDS_3

        val showTouches = preferences[PreferenceKeys.SHOW_TOUCHES] ?: false

        return VideoQualityConfig(
            resolution = resolution,
            fps = fps,
            bitrate = bitrate,
            audioSource = audioSource,
            videoEncoder = encoder,
            recordOrientation = orientation,
            recordingMode = recordingMode,
            countdownTimer = countdownTimer,
            showTouches = showTouches
        )
    }

    private fun mapToAppSettings(preferences: Preferences): AppSettings {
        val widgetSizeName = preferences[PreferenceKeys.WIDGET_SIZE]
        val widgetSize = WidgetSize.entries.find { it.name == widgetSizeName } ?: WidgetSize.NORMAL

        return AppSettings(
            micVolume = preferences[PreferenceKeys.MIC_VOLUME] ?: 80,
            gameAudioVolume = preferences[PreferenceKeys.GAME_AUDIO_VOLUME] ?: 100,
            micMute = preferences[PreferenceKeys.MIC_MUTE] ?: false,
            gameAudioMute = preferences[PreferenceKeys.GAME_AUDIO_MUTE] ?: false,
            noiseCancellation = preferences[PreferenceKeys.NOISE_CANCELLATION] ?: true,
            voiceEnhancementEnabled = preferences[PreferenceKeys.VOICE_ENHANCEMENT] ?: true,
            floatingControlEnabled = preferences[PreferenceKeys.FLOATING_CONTROL] ?: true,
            widgetSize = widgetSize,
            widgetOpacity = preferences[PreferenceKeys.WIDGET_OPACITY] ?: 80,
            hideWidgetDuringRecording = preferences[PreferenceKeys.HIDE_WIDGET_DURING_REC] ?: false,
            widgetLastX = preferences[PreferenceKeys.WIDGET_LAST_X] ?: -1,
            widgetLastY = preferences[PreferenceKeys.WIDGET_LAST_Y] ?: -1,
            shakeToStopEnabled = preferences[PreferenceKeys.SHAKE_TO_STOP] ?: true,
            showTouchesEnabled = preferences[PreferenceKeys.SHOW_TOUCHES] ?: false,
            targetStorageDirectory = preferences[PreferenceKeys.TARGET_STORAGE_DIR] ?: "/storage/emulated/0/DCIM/RecMe",
            autoDeleteOldRecordingsDays = preferences[PreferenceKeys.AUTO_DELETE_DAYS] ?: 0
        )
    }
}
