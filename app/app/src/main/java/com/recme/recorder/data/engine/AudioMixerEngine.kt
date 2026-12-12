package com.recme.recorder.data.engine

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import com.recme.recorder.domain.model.AppSettings
import com.recme.recorder.domain.model.AudioSource
import com.recme.recorder.domain.model.VideoQualityConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

class AudioMixerEngine(
    private val context: android.content.Context
) {
    companion object {
        private const val TAG = "AudioMixerEngine"
        private const val SAMPLE_RATE = 44100
        private const val CHANNELS = 2
        private const val CHANNEL_MASK = AudioFormat.CHANNEL_IN_STEREO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        private const val CHUNK_SHORTS = 2048 // 1024 stereo frames = 4096 bytes
        private const val TIMEOUT_USEC = 10000L
    }

    private var micRecord: AudioRecord? = null
    private var internalRecord: AudioRecord? = null
    private var audioEncoder: MediaCodec? = null
    private var audioEffectsManager: AudioEffectsManager? = null

    private val isRecording = AtomicBoolean(false)
    private var mixingThread: Thread? = null
    private var internalReaderThread: Thread? = null

    private var isAudioTrackAdded = false

    interface AudioMixerListener {
        fun onAudioTrackAdded(format: MediaFormat)
        fun onAudioSampleEncoded(buffer: ByteBuffer, bufferInfo: MediaCodec.BufferInfo)
        fun onInternalAudioUnavailable(reason: String)
        fun onError(error: String)
    }

    private var listener: AudioMixerListener? = null

    fun setListener(listener: AudioMixerListener?) {
        this.listener = listener
    }

    @SuppressLint("MissingPermission")
    fun start(
        projection: MediaProjection?,
        qualityConfig: VideoQualityConfig,
        appSettings: AppSettings,
        @Suppress("UNUSED_PARAMETER") recordingStartTimeUs: Long
    ) {
        if (qualityConfig.audioSource == AudioSource.MUTE) {
            Log.d(TAG, "Audio source is MUTE. Skipping audio capture.")
            return
        }

        val recordMic = qualityConfig.audioSource == AudioSource.MIC_ONLY ||
            qualityConfig.audioSource == AudioSource.INTERNAL_AND_MIC
        val recordInternal = qualityConfig.audioSource == AudioSource.INTERNAL_ONLY ||
            qualityConfig.audioSource == AudioSource.INTERNAL_AND_MIC

        val minBufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_MASK, ENCODING)
            .coerceAtLeast(CHUNK_SHORTS * 2)
        val bufferSize = (minBufferSize * 2).coerceAtLeast(CHUNK_SHORTS * 4)

        // 1. Setup Microphone AudioRecord
        if (recordMic) {
            try {
                val record = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    CHANNEL_MASK,
                    ENCODING,
                    bufferSize
                )
                if (record.state == AudioRecord.STATE_INITIALIZED) {
                    // Attach hardware NoiseSuppressor / AEC / AGC BEFORE startRecording()
                    audioEffectsManager = AudioEffectsManager(record.audioSessionId).apply {
                        attachEffects(
                            enableNoiseSuppression = appSettings.noiseCancellation,
                            enableVoiceEnhancement = appSettings.voiceEnhancementEnabled
                        )
                    }
                    record.startRecording()
                    micRecord = record
                } else {
                    Log.e(TAG, "Mic AudioRecord failed to initialize")
                    record.release()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error initializing Mic AudioRecord", e)
                micRecord = null
            }
        }

        // 2. Setup Internal Game AudioRecord (API 29+ with MediaProjection)
        if (recordInternal && projection != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val captureConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()

                val audioFormat = AudioFormat.Builder()
                    .setEncoding(ENCODING)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(CHANNEL_MASK)
                    .build()

                val record = AudioRecord.Builder()
                    .setAudioFormat(audioFormat)
                    .setBufferSizeInBytes(bufferSize)
                    .setAudioPlaybackCaptureConfig(captureConfig)
                    .build()

                if (record.state == AudioRecord.STATE_INITIALIZED) {
                    record.startRecording()
                    internalRecord = record
                } else {
                    Log.w(TAG, "Internal AudioRecord failed to initialize")
                    record.release()
                    listener?.onInternalAudioUnavailable("Game audio capture unavailable.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error initializing Internal AudioRecord", e)
                internalRecord = null
                listener?.onInternalAudioUnavailable("Game audio restricted by policy.")
            }
        }

        if (micRecord == null && internalRecord == null) {
            Log.e(TAG, "No audio capture source initialized; falling back to video-only.")
            listener?.onError("No audio capture source available")
            return
        }

        // 3. Setup AAC MediaCodec Audio Encoder
        try {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, CHANNELS).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, qualityConfig.audioBitrateKbps * 1000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, CHUNK_SHORTS * 2)
            }

            audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create Audio AAC MediaCodec", e)
            releaseRecordsOnly()
            listener?.onError("Failed to initialize audio encoder: ${e.localizedMessage}")
            return
        }

        isAudioTrackAdded = false
        isRecording.set(true)
        startMixingLoop(appSettings)
    }

    private fun startMixingLoop(settings: AppSettings) {
        val hasMic = micRecord != null
        val hasInternal = internalRecord != null

        // Ring buffer for internal audio when mixing both Mic and Internal streams concurrently
        val ringCapacity = SAMPLE_RATE * CHANNELS // 1 second of stereo shorts
        val internalRing = ShortArray(ringCapacity)
        val ringLock = Any()
        var ringReadPos = 0
        var ringWritePos = 0
        var ringCount = 0

        if (hasMic && hasInternal) {
            internalReaderThread = Thread({
                val tempBuf = ShortArray(CHUNK_SHORTS)
                while (isRecording.get()) {
                    val record = internalRecord ?: break
                    val read = try {
                        record.read(tempBuf, 0, tempBuf.size)
                    } catch (_: Exception) {
                        -1
                    }
                    if (read > 0) {
                        synchronized(ringLock) {
                            for (i in 0 until read) {
                                internalRing[ringWritePos] = tempBuf[i]
                                ringWritePos = (ringWritePos + 1) % ringCapacity
                                if (ringCount < ringCapacity) {
                                    ringCount++
                                } else {
                                    ringReadPos = (ringReadPos + 1) % ringCapacity
                                }
                            }
                        }
                    } else if (read < 0) {
                        break
                    }
                }
            }, "RecMeInternalAudioReader").apply { start() }
        }

        mixingThread = Thread({
            val micBuffer = ShortArray(CHUNK_SHORTS)
            val internalBuffer = ShortArray(CHUNK_SHORTS)
            val mixedBuffer = ShortArray(CHUNK_SHORTS)
            val byteBuffer = ByteBuffer.allocateDirect(CHUNK_SHORTS * 2).order(ByteOrder.LITTLE_ENDIAN)

            val bufferInfo = MediaCodec.BufferInfo()
            var audioStartTimeUs = -1L
            var totalFramesEncoded = 0L
            var lastPtsUs = 0L

            // Software DSP state for mic noise filtering (80Hz high-pass + adaptive noise gate)
            var hpPrevInL = 0f
            var hpPrevOutL = 0f
            var hpPrevInR = 0f
            var hpPrevOutR = 0f
            var noiseFloorRms = 120f
            var gateGain = 1f
            val applySoftwareNoiseFilter = settings.noiseCancellation &&
                (audioEffectsManager?.isNoiseSuppressorActive != true)
            val applySoftwareVoiceGain = settings.voiceEnhancementEnabled &&
                (audioEffectsManager?.isGainControlActive != true)

            try {
                while (isRecording.get()) {
                    val micGain = if (settings.micMute) 0f else (settings.micVolume.toFloat() / 100f)
                    val gameGain = if (settings.gameAudioMute) 0f else (settings.gameAudioVolume.toFloat() / 100f)

                    var samplesToProcess = 0
                    var micSamplesRead = 0
                    var internalSamplesRead = 0

                    if (hasMic) {
                        val record = micRecord
                        if (record != null && record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            micSamplesRead = record.read(micBuffer, 0, CHUNK_SHORTS).coerceAtLeast(0)
                            samplesToProcess = micSamplesRead
                        }
                        if (hasInternal && samplesToProcess > 0) {
                            synchronized(ringLock) {
                                val available = minOf(samplesToProcess, ringCount)
                                for (i in 0 until available) {
                                    internalBuffer[i] = internalRing[ringReadPos]
                                    ringReadPos = (ringReadPos + 1) % ringCapacity
                                }
                                ringCount -= available
                                internalSamplesRead = available
                            }
                        }
                    } else if (hasInternal) {
                        val record = internalRecord
                        if (record != null && record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            internalSamplesRead = record.read(internalBuffer, 0, CHUNK_SHORTS).coerceAtLeast(0)
                            samplesToProcess = internalSamplesRead
                        }
                    }

                    if (samplesToProcess > 0) {
                        if (audioStartTimeUs < 0L) {
                            audioStartTimeUs = System.nanoTime() / 1000L
                        }

                        // Apply software 80Hz high-pass + adaptive noise gate when hardware NS is unavailable
                        if (micSamplesRead > 0 && micGain > 0f && (applySoftwareNoiseFilter || applySoftwareVoiceGain)) {
                            val alpha = 0.988f // ~84Hz high-pass at 44.1kHz
                            var sumSq = 0.0
                            var i = 0
                            while (i + 1 < micSamplesRead) {
                                val inL = micBuffer[i].toFloat()
                                val outL = if (applySoftwareNoiseFilter) alpha * (hpPrevOutL + inL - hpPrevInL) else inL
                                hpPrevInL = inL
                                hpPrevOutL = outL
                                micBuffer[i] = outL.coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat()).toInt().toShort()

                                val inR = micBuffer[i + 1].toFloat()
                                val outR = if (applySoftwareNoiseFilter) alpha * (hpPrevOutR + inR - hpPrevInR) else inR
                                hpPrevInR = inR
                                hpPrevOutR = outR
                                micBuffer[i + 1] = outR.coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat()).toInt().toShort()

                                sumSq += (outL * outL + outR * outR)
                                i += 2
                            }

                            if (applySoftwareNoiseFilter) {
                                val rms = kotlin.math.sqrt(sumSq / micSamplesRead.coerceAtLeast(1)).toFloat()
                                if (rms < noiseFloorRms * 1.4f) {
                                    noiseFloorRms = (noiseFloorRms * 0.95f + rms * 0.05f).coerceIn(40f, 600f)
                                }
                                val threshold = (noiseFloorRms * 1.65f).coerceAtLeast(160f)
                                val targetGate = if (rms >= threshold) 1f else (rms / threshold).coerceIn(0.08f, 1f)
                                val coeff = if (targetGate > gateGain) 0.45f else 0.12f
                                gateGain += (targetGate - gateGain) * coeff
                            } else {
                                gateGain = 1f
                            }

                            val voiceBoost = if (applySoftwareVoiceGain) 1.15f else 1f
                            val effectiveMicScale = gateGain * voiceBoost
                            for (j in 0 until micSamplesRead) {
                                micBuffer[j] = (micBuffer[j] * effectiveMicScale)
                                    .coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat())
                                    .toInt()
                                    .toShort()
                            }
                        }

                        for (i in 0 until samplesToProcess) {
                            val micSample = if (i < micSamplesRead) (micBuffer[i] * micGain).toInt() else 0
                            val gameSample = if (i < internalSamplesRead) (internalBuffer[i] * gameGain).toInt() else 0
                            mixedBuffer[i] = (micSample + gameSample)
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                .toShort()
                        }

                        byteBuffer.clear()
                        byteBuffer.asShortBuffer().put(mixedBuffer, 0, samplesToProcess)
                        val totalBytes = samplesToProcess * 2
                        var offsetBytes = 0

                        while (offsetBytes < totalBytes && isRecording.get()) {
                            val encoder = audioEncoder ?: break
                            val inputIndex = encoder.dequeueInputBuffer(TIMEOUT_USEC)
                            if (inputIndex >= 0) {
                                val inputBuf = encoder.getInputBuffer(inputIndex)
                                if (inputBuf != null) {
                                    inputBuf.clear()
                                    val chunkLen = minOf(totalBytes - offsetBytes, inputBuf.remaining())
                                    byteBuffer.position(offsetBytes)
                                    byteBuffer.limit(offsetBytes + chunkLen)
                                    inputBuf.put(byteBuffer)

                                    val computedPtsUs = audioStartTimeUs + (totalFramesEncoded * 1_000_000L) / SAMPLE_RATE
                                    val ptsUs = if (computedPtsUs <= lastPtsUs) lastPtsUs + 1L else computedPtsUs
                                    lastPtsUs = ptsUs

                                    val chunkFrames = chunkLen / (CHANNELS * 2)
                                    totalFramesEncoded += chunkFrames

                                    encoder.queueInputBuffer(inputIndex, 0, chunkLen, ptsUs, 0)
                                    offsetBytes += chunkLen
                                } else {
                                    encoder.queueInputBuffer(inputIndex, 0, 0, lastPtsUs, 0)
                                    break
                                }
                            } else {
                                drainAudioEncoder(bufferInfo)
                            }
                        }
                    } else {
                        Thread.sleep(5L)
                    }

                    drainAudioEncoder(bufferInfo)
                }
            } catch (e: Exception) {
                if (isRecording.get()) {
                    Log.e(TAG, "Error in audio mixing loop", e)
                    listener?.onError("Audio mixer failed: ${e.localizedMessage}")
                }
            }
        }, "RecMeAudioMixerThread").apply { start() }
    }

    private fun drainAudioEncoder(bufferInfo: MediaCodec.BufferInfo) {
        val encoder = audioEncoder ?: return
        var outputIndex = encoder.dequeueOutputBuffer(bufferInfo, 0)
        while (outputIndex != MediaCodec.INFO_TRY_AGAIN_LATER) {
            if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!isAudioTrackAdded) {
                    isAudioTrackAdded = true
                    listener?.onAudioTrackAdded(encoder.outputFormat)
                }
            } else if (outputIndex >= 0) {
                val encodedBuf = encoder.getOutputBuffer(outputIndex)
                if (encodedBuf != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    if (bufferInfo.size > 0) {
                        encodedBuf.position(bufferInfo.offset)
                        encodedBuf.limit(bufferInfo.offset + bufferInfo.size)
                        listener?.onAudioSampleEncoded(encodedBuf, bufferInfo)
                    }
                }
                encoder.releaseOutputBuffer(outputIndex, false)
            } else {
                break
            }
            outputIndex = encoder.dequeueOutputBuffer(bufferInfo, 0)
        }
    }

    fun stop() {
        isRecording.set(false)
        try {
            internalReaderThread?.join(500L)
        } catch (e: Exception) {
            Log.e(TAG, "Error waiting for internal audio reader thread", e)
        }
        internalReaderThread = null

        try {
            mixingThread?.join(1000L)
        } catch (e: Exception) {
            Log.e(TAG, "Error waiting for audio mixing thread", e)
        }
        mixingThread = null

        releaseRecordsOnly()

        try {
            audioEncoder?.stop()
            audioEncoder?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing audio encoder", e)
        }
        audioEncoder = null
        isAudioTrackAdded = false
    }

    private fun releaseRecordsOnly() {
        try {
            audioEffectsManager?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing audio effects manager", e)
        }
        audioEffectsManager = null

        try {
            micRecord?.stop()
            micRecord?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing mic record", e)
        }
        micRecord = null

        try {
            internalRecord?.stop()
            internalRecord?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing internal audio record", e)
        }
        internalRecord = null
    }
}
