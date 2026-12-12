package com.recme.recorder.domain.model

enum class Resolution(val label: String, val width: Int, val height: Int, val isDefault: Boolean = false) {
    HD_720P("720p HD", 1280, 720),
    FHD_1080P("1080p FHD", 1920, 1080, true)
}

enum class FpsOption(val value: Int, val label: String, val isDefault: Boolean = false) {
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS", true)
}

enum class BitrateOption(val valueMbps: Int, val label: String, val isDefault: Boolean = false) {
    AUTO(0, "Auto", false),
    BITRATE_6(6, "6 Mbps"),
    BITRATE_8(8, "8 Mbps"),
    BITRATE_12(12, "12 Mbps"),
    BITRATE_16(16, "16 Mbps", true),
    BITRATE_24(24, "24 Mbps")
}

enum class AudioSource(val label: String, val description: String) {
    INTERNAL_AND_MIC("Internal Audio + Mic", "Record game sounds and microphone voice"),
    INTERNAL_ONLY("Internal Audio Only", "Record clean game audio without mic"),
    MIC_ONLY("Microphone Only", "Record voice and external sounds"),
    MUTE("Muted", "No audio recording")
}

enum class VideoEncoder(val label: String, val description: String) {
    H264("H.264 (AVC)", "Maximum compatibility across devices"),
    H265("H.265 (HEVC)", "Better compression & smaller file size"),
    AV1("AV1", "Next-gen codec for extreme efficiency")
}

enum class RecordingOrientation(val label: String) {
    AUTO("Auto (System)"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class RecordingMode(val label: String, val description: String) {
    STANDARD("Standard Mode", "Balanced quality & system resources"),
    GAME_MODE("Game Mode", "Optimized for smooth high-FPS gameplay"),
    ESPORTS_ULTRA("Esports Ultra", "Maximum bitrate, realtime priority & zero frame loss")
}

enum class CountdownTimer(val label: String, val seconds: Int) {
    OFF("Off", 0),
    SECONDS_3("3 Seconds", 3),
    SECONDS_5("5 Seconds", 5),
    SECONDS_10("10 Seconds", 10)
}

enum class WidgetSize(val label: String) {
    COMPACT("Compact"),
    NORMAL("Normal"),
    LARGE("Large")
}

data class VideoQualityConfig(
    val resolution: Resolution = Resolution.FHD_1080P,
    val fps: FpsOption = FpsOption.FPS_60,
    val bitrate: BitrateOption = BitrateOption.BITRATE_16,
    val audioSource: AudioSource = AudioSource.INTERNAL_AND_MIC,
    val videoEncoder: VideoEncoder = VideoEncoder.H264,
    val audioBitrateKbps: Int = 256,
    val recordOrientation: RecordingOrientation = RecordingOrientation.AUTO,
    val recordingMode: RecordingMode = RecordingMode.GAME_MODE,
    val countdownTimer: CountdownTimer = CountdownTimer.SECONDS_3,
    val showTouches: Boolean = false
) {
    val effectiveBitrateMbps: Int
        get() {
            if (bitrate != BitrateOption.AUTO) return bitrate.valueMbps
            val baseMbps = when {
                resolution == Resolution.FHD_1080P && fps == FpsOption.FPS_60 -> 16
                resolution == Resolution.FHD_1080P && fps == FpsOption.FPS_30 -> 10
                resolution == Resolution.HD_720P && fps == FpsOption.FPS_60 -> 10
                else -> 6
            }
            return when (recordingMode) {
                RecordingMode.ESPORTS_ULTRA -> (baseMbps + 8).coerceAtMost(24)
                RecordingMode.GAME_MODE -> baseMbps
                RecordingMode.STANDARD -> (baseMbps - 2).coerceAtLeast(6)
            }
        }

    val displayBitrateLabel: String
        get() = if (bitrate == BitrateOption.AUTO) {
            "Auto ($effectiveBitrateMbps Mbps)"
        } else {
            bitrate.label
        }

    val estimatedMBPerMinute: Int
        get() = ((effectiveBitrateMbps * 60) / 8) + 2
}
