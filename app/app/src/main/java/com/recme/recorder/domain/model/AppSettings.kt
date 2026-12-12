package com.recme.recorder.domain.model

data class AppSettings(
    val micVolume: Int = 80,
    val gameAudioVolume: Int = 100,
    val micMute: Boolean = false,
    val gameAudioMute: Boolean = false,
    val noiseCancellation: Boolean = true,
    val voiceEnhancementEnabled: Boolean = true,
    val floatingControlEnabled: Boolean = true,
    val widgetSize: WidgetSize = WidgetSize.NORMAL,
    val widgetOpacity: Int = 80,
    val hideWidgetDuringRecording: Boolean = false,
    val widgetLastX: Int = -1,
    val widgetLastY: Int = -1,
    val shakeToStopEnabled: Boolean = true,
    val showTouchesEnabled: Boolean = false,
    val targetStorageDirectory: String = "/storage/emulated/0/DCIM/RecMe",
    val autoDeleteOldRecordingsDays: Int = 0,
    val themeVariant: String = "Cyberpunk Dark Navy",
    val glowEffectsEnabled: Boolean = true,
    val appVersion: String = "1.0.0"
)
