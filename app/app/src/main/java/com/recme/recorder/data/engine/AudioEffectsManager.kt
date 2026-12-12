package com.recme.recorder.data.engine

import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.util.Log

class AudioEffectsManager(
    private val audioSessionId: Int
) {
    companion object {
        private const val TAG = "AudioEffectsManager"

        fun isNoiseSuppressorAvailable(): Boolean =
            try {
                Class.forName("android.media.audiofx.NoiseSuppressor")
                NoiseSuppressor.isAvailable()
            } catch (_: Throwable) {
                false
            }

        fun isEchoCancelerAvailable(): Boolean =
            try {
                Class.forName("android.media.audiofx.AcousticEchoCanceler")
                AcousticEchoCanceler.isAvailable()
            } catch (_: Throwable) {
                false
            }

        fun isGainControlAvailable(): Boolean =
            try {
                Class.forName("android.media.audiofx.AutomaticGainControl")
                AutomaticGainControl.isAvailable()
            } catch (_: Throwable) {
                false
            }
    }

    private var noiseSuppressor: NoiseSuppressor? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var gainControl: AutomaticGainControl? = null

    var isNoiseSuppressorActive: Boolean = false
        private set
    var isEchoCancelerActive: Boolean = false
        private set
    var isGainControlActive: Boolean = false
        private set

    fun attachEffects(enableNoiseSuppression: Boolean, enableVoiceEnhancement: Boolean) {
        if (audioSessionId <= 0) return

        // 1. Hardware Noise Suppressor (must be attached before startRecording)
        if (enableNoiseSuppression && isNoiseSuppressorAvailable()) {
            try {
                val ns = NoiseSuppressor.create(audioSessionId)
                if (ns != null) {
                    val status = ns.setEnabled(true)
                    if (status == AudioEffect.SUCCESS && ns.enabled) {
                        noiseSuppressor = ns
                        isNoiseSuppressorActive = true
                        Log.d(TAG, "Hardware NoiseSuppressor enabled on session $audioSessionId")
                    } else {
                        Log.w(TAG, "NoiseSuppressor enable failed (status=$status); releasing for SW fallback")
                        ns.release()
                    }
                } else {
                    Log.w(TAG, "NoiseSuppressor.create returned null on session $audioSessionId; using SW fallback")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach NoiseSuppressor", e)
            }
        }

        // 2. Voice Enhancement (Hardware AEC + AGC)
        if (enableVoiceEnhancement) {
            if (isEchoCancelerAvailable()) {
                try {
                    val aec = AcousticEchoCanceler.create(audioSessionId)
                    if (aec != null) {
                        val status = aec.setEnabled(true)
                        if (status == AudioEffect.SUCCESS && aec.enabled) {
                            echoCanceler = aec
                            isEchoCancelerActive = true
                            Log.d(TAG, "Hardware AcousticEchoCanceler enabled on session $audioSessionId")
                        } else {
                            aec.release()
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to attach AcousticEchoCanceler", e)
                }
            }

            if (isGainControlAvailable()) {
                try {
                    val agc = AutomaticGainControl.create(audioSessionId)
                    if (agc != null) {
                        val status = agc.setEnabled(true)
                        if (status == AudioEffect.SUCCESS && agc.enabled) {
                            gainControl = agc
                            isGainControlActive = true
                            Log.d(TAG, "Hardware AutomaticGainControl enabled on session $audioSessionId")
                        } else {
                            agc.release()
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to attach AutomaticGainControl", e)
                }
            }
        }
    }

    fun release() {
        isNoiseSuppressorActive = false
        isEchoCancelerActive = false
        isGainControlActive = false

        try {
            noiseSuppressor?.enabled = false
            noiseSuppressor?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing NoiseSuppressor", e)
        }
        noiseSuppressor = null

        try {
            echoCanceler?.enabled = false
            echoCanceler?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing AcousticEchoCanceler", e)
        }
        echoCanceler = null

        try {
            gainControl?.enabled = false
            gainControl?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing AutomaticGainControl", e)
        }
        gainControl = null
    }
}
