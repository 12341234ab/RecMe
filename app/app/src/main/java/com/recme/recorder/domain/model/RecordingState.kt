package com.recme.recorder.domain.model

enum class RecordingStatus(val displayTitle: String, val subtitle: String) {
    READY("READY TO RECORD", "Tap to launch screen recording standby"),
    RECORDING("RECORDING IN PROGRESS", "Tap to stop recording session"),
    PAUSED("RECORDING PAUSED", "Tap to resume or finish session")
}
