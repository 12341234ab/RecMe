package com.recme.recorder.data.engine

import android.content.ContentValues
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.projection.MediaProjection
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.util.Log
import android.view.Surface
import com.recme.recorder.domain.model.AppSettings
import com.recme.recorder.domain.model.AudioSource
import com.recme.recorder.domain.model.Recording
import com.recme.recorder.domain.model.RecordingMode
import com.recme.recorder.domain.model.RecordingOrientation
import com.recme.recorder.domain.model.VideoQualityConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class ScreenRecorderEngine(
    private val context: Context
) {
    companion object {
        private const val TAG = "ScreenRecorderEngine"
        private const val TIMEOUT_USEC = 10000L
        private const val MAX_PENDING_SAMPLES = 120
    }

    enum class EngineState {
        IDLE, PREPARING, RECORDING, PAUSED, STOPPING
    }

    private data class PendingSample(
        val isVideo: Boolean,
        val data: ByteBuffer,
        val info: MediaCodec.BufferInfo
    )

    private val _engineState = MutableStateFlow(EngineState.IDLE)
    val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

    private val _durationSeconds = MutableStateFlow(0L)
    val durationSeconds: StateFlow<Long> = _durationSeconds.asStateFlow()

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null

    private var videoEncoder: MediaCodec? = null
    private var audioMixerEngine: AudioMixerEngine? = null
    val performanceMonitor = PerformanceMonitor(context)

    private var mediaMuxer: MediaMuxer? = null
    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private var expectAudioTrack = false
    private var isMuxerStarted = false
    private var videoSamplesWritten = 0
    private var audioSamplesWritten = 0
    private var lastVideoPtsUs = -1L
    private var lastAudioPtsUs = -1L
    private val pendingSamples = ArrayList<PendingSample>()

    private var inputSurface: Surface? = null
    private var outputUri: Uri? = null
    private var outputPfd: ParcelFileDescriptor? = null

    private var activeConfig: VideoQualityConfig = VideoQualityConfig()
    private var activeVideoWidth = 1072
    private var activeVideoHeight = 1920
    private var activeFps = 60
    private var activeBitrateMbps = 16

    private var recordingStartTimeMs = 0L
    private var recordingStartTimeUs = 0L
    private val isRecordingActive = AtomicBoolean(false)
    private val engineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var timerJob: Job? = null
    private var videoEncoderThread: Thread? = null

    interface RecordingListener {
        fun onRecordingStarted()
        fun onRecordingDurationUpdate(durationSec: Long)
        fun onRecordingFinished(recording: Recording?)
        fun onInternalAudioNotice(message: String)
        fun onError(message: String)
    }

    private var listener: RecordingListener? = null

    fun setRecordingListener(listener: RecordingListener?) {
        this.listener = listener
    }

    fun startRecording(
        projection: MediaProjection,
        qualityConfig: VideoQualityConfig,
        appSettings: AppSettings,
        displayMetrics: DisplayMetrics
    ) {
        if (_engineState.value != EngineState.IDLE) {
            Log.w(TAG, "Cannot start recording: Engine is in state ${_engineState.value}")
            return
        }

        // Low Storage Guard Check
        if (!hasSufficientStorage()) {
            listener?.onError("Storage space is low. Free up at least 100 MB.")
            return
        }

        this.mediaProjection = projection
        this.activeConfig = qualityConfig
        _engineState.value = EngineState.PREPARING

        engineScope.launch {
            try {
                prepareAndStartEngine(qualityConfig, appSettings, displayMetrics)
            } catch (e: Exception) {
                Log.e(TAG, "Fatal error preparing recording engine", e)
                stopAndCleanUp(deleteOutputOnFailure = true)
                _engineState.value = EngineState.IDLE
                withContext(Dispatchers.Main) {
                    listener?.onError("Recorder initialization failed: ${e.localizedMessage ?: "Unknown error"}")
                }
            }
        }
    }

    private suspend fun prepareAndStartEngine(
        config: VideoQualityConfig,
        settings: AppSettings,
        metrics: DisplayMetrics
    ) = withContext(Dispatchers.IO) {
        Log.d(TAG, "Preparing screen recording engine... Target resolution=${config.resolution.label}")

        // 1. Calculate Width & Height aligned to orientation and divisible by 16 for hardware MediaCodec
        val isPortraitDevice = metrics.widthPixels < metrics.heightPixels
        val forcePortrait = config.recordOrientation == RecordingOrientation.PORTRAIT
        val forceLandscape = config.recordOrientation == RecordingOrientation.LANDSCAPE
        val usePortrait = forcePortrait || (isPortraitDevice && config.recordOrientation == RecordingOrientation.AUTO)

        val targetW: Int
        val targetH: Int

        if (usePortrait) {
            targetW = minOf(config.resolution.width, config.resolution.height)
            targetH = maxOf(config.resolution.width, config.resolution.height)
        } else if (forceLandscape || !isPortraitDevice) {
            targetW = maxOf(config.resolution.width, config.resolution.height)
            targetH = minOf(config.resolution.width, config.resolution.height)
        } else {
            targetW = config.resolution.width
            targetH = config.resolution.height
        }

        val requestedWidth = ((targetW / 16) * 16).coerceAtLeast(320)
        val requestedHeight = ((targetH / 16) * 16).coerceAtLeast(320)
        val dpi = metrics.densityDpi.coerceAtLeast(160)

        // 2. Prepare MediaStore Output URI & FileDescriptor
        val contentValues = ContentValues().apply {
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            put(MediaStore.Video.Media.DISPLAY_NAME, "RecMe_$timeStamp.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "DCIM/RecMe")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }

        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: throw IllegalStateException("Could not create MediaStore entry for recording")

        outputUri = uri
        outputPfd = context.contentResolver.openFileDescriptor(uri, "rw")
            ?: throw IllegalStateException("Could not open file descriptor for output URI")

        val pfd = outputPfd!!
        mediaMuxer = MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        synchronized(this@ScreenRecorderEngine) {
            videoTrackIndex = -1
            audioTrackIndex = -1
            isMuxerStarted = false
            videoSamplesWritten = 0
            audioSamplesWritten = 0
            lastVideoPtsUs = -1L
            lastAudioPtsUs = -1L
            pendingSamples.clear()
        }
        expectAudioTrack = config.audioSource != AudioSource.MUTE

        recordingStartTimeMs = System.currentTimeMillis()
        recordingStartTimeUs = System.nanoTime() / 1000L

        // 3. Configure Hardware Video MediaCodec Encoder & Surface (with safe fallback)
        val preferredMime = CodecCapabilitiesUtil.getPreferredEncoder(config.videoEncoder)
        val requestedBitrateMbps = config.effectiveBitrateMbps
        val requestedFps = if (config.recordingMode == RecordingMode.ESPORTS_ULTRA) {
            60
        } else {
            config.fps.value.coerceAtMost(60)
        }

        configureVideoEncoderWithFallback(
            preferredMime = preferredMime,
            requestedWidth = requestedWidth,
            requestedHeight = requestedHeight,
            requestedFps = requestedFps,
            requestedBitrateMbps = requestedBitrateMbps,
            isPortrait = usePortrait
        )

        Log.d(
            TAG,
            "Configured Video Dimensions: ${activeVideoWidth}x${activeVideoHeight} @ ${activeFps}FPS (${activeBitrateMbps}Mbps)"
        )

        // 4. Configure Audio Mixer Engine if AudioSource != MUTE
        if (expectAudioTrack) {
            audioMixerEngine = AudioMixerEngine(context).apply {
                setListener(object : AudioMixerEngine.AudioMixerListener {
                    override fun onAudioTrackAdded(format: MediaFormat) {
                        synchronized(this@ScreenRecorderEngine) {
                            if (audioTrackIndex == -1 && mediaMuxer != null) {
                                audioTrackIndex = mediaMuxer?.addTrack(format) ?: -1
                                Log.d(TAG, "Audio track added: $audioTrackIndex")
                                checkAndStartMuxer()
                            }
                        }
                    }

                    override fun onAudioSampleEncoded(buffer: ByteBuffer, bufferInfo: MediaCodec.BufferInfo) {
                        synchronized(this@ScreenRecorderEngine) {
                            if (audioTrackIndex < 0) return
                            if (isMuxerStarted) {
                                writeAudioSampleLocked(buffer, bufferInfo)
                            } else if (pendingSamples.size < MAX_PENDING_SAMPLES) {
                                pendingSamples.add(copyPendingSample(isVideo = false, buffer, bufferInfo))
                            }
                        }
                    }

                    override fun onInternalAudioUnavailable(reason: String) {
                        engineScope.launch(Dispatchers.Main) {
                            listener?.onInternalAudioNotice(reason)
                        }
                    }

                    override fun onError(error: String) {
                        Log.e(TAG, "AudioMixerEngine error: $error")
                        synchronized(this@ScreenRecorderEngine) {
                            // Fallback to video-only if audio encoder fails
                            expectAudioTrack = false
                            checkAndStartMuxer()
                        }
                    }
                })
                start(mediaProjection, config, settings, recordingStartTimeUs)
            }
        }

        // 5. Create VirtualDisplay with MediaProjection Input Surface
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "RecMeVirtualDisplay",
            activeVideoWidth,
            activeVideoHeight,
            dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            inputSurface,
            object : VirtualDisplay.Callback() {
                override fun onStopped() {
                    Log.d(TAG, "VirtualDisplay stopped")
                }
            },
            Handler(Looper.getMainLooper())
        )

        if (virtualDisplay == null) {
            throw IllegalStateException("VirtualDisplay creation failed")
        }

        isRecordingActive.set(true)
        _engineState.value = EngineState.RECORDING
        performanceMonitor.startMonitoring()

        Log.d(TAG, "ScreenRecorderEngine initialized successfully. Engine state is now RECORDING.")

        withContext(Dispatchers.Main) {
            listener?.onRecordingStarted()
        }

        // Start Background Processing Thread & Timer
        startVideoProcessingThread()
        startTimerJob()
    }

    private fun configureVideoEncoderWithFallback(
        preferredMime: String,
        requestedWidth: Int,
        requestedHeight: Int,
        requestedFps: Int,
        requestedBitrateMbps: Int,
        isPortrait: Boolean
    ) {
        data class Attempt(val mime: String, val w: Int, val h: Int, val fps: Int, val bitrateMbps: Int)

        val fallbackW = if (isPortrait) 720 else 1280
        val fallbackH = if (isPortrait) 1280 else 720

        val attempts = listOf(
            Attempt(preferredMime, requestedWidth, requestedHeight, requestedFps, requestedBitrateMbps),
            Attempt(MediaFormat.MIMETYPE_VIDEO_AVC, requestedWidth, requestedHeight, minOf(requestedFps, 60), minOf(requestedBitrateMbps, 16)),
            Attempt(MediaFormat.MIMETYPE_VIDEO_AVC, fallbackW, fallbackH, 30, 8)
        ).distinct()

        var lastError: Exception? = null
        val isEsportsOrGame = activeConfig.recordingMode != RecordingMode.STANDARD
        for ((index, attempt) in attempts.withIndex()) {
            var codec: MediaCodec? = null
            var surface: Surface? = null
            try {
                val targetBitrateBps = CodecCapabilitiesUtil.clampBitrateBps(
                    attempt.mime,
                    attempt.bitrateMbps * 1_000_000
                )
                val format = MediaFormat.createVideoFormat(attempt.mime, attempt.w, attempt.h).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, targetBitrateBps)
                    setInteger(MediaFormat.KEY_FRAME_RATE, attempt.fps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                    if (index == 0 && isEsportsOrGame) {
                        setInteger(MediaFormat.KEY_PRIORITY, 0) // Realtime priority
                        setInteger(MediaFormat.KEY_OPERATING_RATE, attempt.fps)
                        if (activeConfig.recordingMode == RecordingMode.ESPORTS_ULTRA) {
                            if (CodecCapabilitiesUtil.supportsBitrateMode(
                                    attempt.mime,
                                    MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR
                                )
                            ) {
                                setInteger(
                                    MediaFormat.KEY_BITRATE_MODE,
                                    MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR
                                )
                            } else if (CodecCapabilitiesUtil.supportsBitrateMode(
                                    attempt.mime,
                                    MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR
                                )
                            ) {
                                setInteger(
                                    MediaFormat.KEY_BITRATE_MODE,
                                    MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR
                                )
                            }
                        }
                    }
                }
                Log.d(
                    TAG,
                    "Trying MediaCodec mime=${attempt.mime} ${attempt.w}x${attempt.h}@${attempt.fps}fps bitrate=${targetBitrateBps / 1_000_000}Mbps mode=${activeConfig.recordingMode}"
                )
                codec = MediaCodec.createEncoderByType(attempt.mime)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                surface = codec.createInputSurface()
                codec.start()

                videoEncoder = codec
                inputSurface = surface
                activeVideoWidth = attempt.w
                activeVideoHeight = attempt.h
                activeFps = attempt.fps
                activeBitrateMbps = (targetBitrateBps / 1_000_000).coerceAtLeast(1)
                return
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Encoder config failed for ${attempt.mime} ${attempt.w}x${attempt.h}@${attempt.fps}: ${e.message}")
                try {
                    surface?.release()
                } catch (_: Exception) {
                }
                try {
                    codec?.release()
                } catch (_: Exception) {
                }
            }
        }
        throw lastError ?: IllegalStateException("No supported video encoder configuration found")
    }

    private fun startVideoProcessingThread() {
        videoEncoderThread = Thread({
            Log.d(TAG, "Video processing thread started")
            while (isRecordingActive.get()) {
                drainVideoEncoder(endOfStream = false)
            }
            Log.d(TAG, "Video processing thread finishing. Draining EOS...")
            drainVideoEncoder(endOfStream = true)
        }, "RecMeVideoEncoderThread").apply {
            if (activeConfig.recordingMode == RecordingMode.ESPORTS_ULTRA) {
                priority = Thread.MAX_PRIORITY
            }
            start()
        }
    }

    private fun drainVideoEncoder(endOfStream: Boolean) {
        val encoder = videoEncoder ?: return
        val bufferInfo = MediaCodec.BufferInfo()

        if (endOfStream) {
            try {
                encoder.signalEndOfInputStream()
                Log.d(TAG, "Signaled EOS to video encoder")
            } catch (e: Exception) {
                Log.e(TAG, "Error signaling EOS to video encoder", e)
            }
        }

        var eosEmptyWaits = 0
        val maxEosWaits = 50 // up to ~1000ms for EOS drain

        while (true) {
            val outputBufferIndex = try {
                encoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_USEC)
            } catch (e: MediaCodec.CodecException) {
                Log.e(TAG, "MediaCodec.CodecException during dequeue", e)
                performanceMonitor.recordFrameDropped()
                break
            } catch (e: Exception) {
                Log.e(TAG, "Exception during dequeueOutputBuffer", e)
                break
            }

            if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                synchronized(this) {
                    if (videoTrackIndex == -1 && mediaMuxer != null) {
                        videoTrackIndex = mediaMuxer?.addTrack(encoder.outputFormat) ?: -1
                        Log.d(TAG, "Video track added: $videoTrackIndex format=${encoder.outputFormat}")
                        checkAndStartMuxer()
                    }
                }
            } else if (outputBufferIndex >= 0) {
                val encodedData = encoder.getOutputBuffer(outputBufferIndex)
                if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    if (bufferInfo.size > 0) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        synchronized(this) {
                            if (isMuxerStarted && videoTrackIndex >= 0) {
                                writeVideoSampleLocked(encodedData, bufferInfo)
                            } else if (pendingSamples.size < MAX_PENDING_SAMPLES) {
                                pendingSamples.add(copyPendingSample(isVideo = true, encodedData, bufferInfo))
                            }
                        }
                    }
                }
                encoder.releaseOutputBuffer(outputBufferIndex, false)

                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    Log.d(TAG, "Video encoder output reached EOS")
                    break
                }
            } else if (outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (endOfStream && eosEmptyWaits < maxEosWaits) {
                    eosEmptyWaits++
                    try {
                        Thread.sleep(20)
                    } catch (_: Exception) {
                        break
                    }
                } else {
                    break
                }
            } else {
                break
            }
        }
    }

    private fun copyPendingSample(
        isVideo: Boolean,
        source: ByteBuffer,
        info: MediaCodec.BufferInfo
    ): PendingSample {
        val copy = ByteBuffer.allocate(info.size)
        val dup = source.duplicate()
        dup.position(info.offset)
        dup.limit(info.offset + info.size)
        copy.put(dup)
        copy.flip()
        val infoCopy = MediaCodec.BufferInfo().apply {
            set(0, info.size, info.presentationTimeUs, info.flags)
        }
        return PendingSample(isVideo, copy, infoCopy)
    }

    private fun writeVideoSampleLocked(data: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (!isMuxerStarted || videoTrackIndex < 0) return
        val adjustedInfo = if (info.presentationTimeUs <= lastVideoPtsUs) {
            MediaCodec.BufferInfo().apply {
                set(info.offset, info.size, lastVideoPtsUs + 1L, info.flags)
            }
        } else {
            info
        }
        try {
            mediaMuxer?.writeSampleData(videoTrackIndex, data, adjustedInfo)
            lastVideoPtsUs = adjustedInfo.presentationTimeUs
            videoSamplesWritten++
            performanceMonitor.recordFrameProcessed()
        } catch (e: Exception) {
            Log.e(TAG, "Error writing video sample data", e)
        }
    }

    private fun writeAudioSampleLocked(data: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (!isMuxerStarted || audioTrackIndex < 0) return
        val adjustedInfo = if (info.presentationTimeUs <= lastAudioPtsUs) {
            MediaCodec.BufferInfo().apply {
                set(info.offset, info.size, lastAudioPtsUs + 1L, info.flags)
            }
        } else {
            info
        }
        try {
            mediaMuxer?.writeSampleData(audioTrackIndex, data, adjustedInfo)
            lastAudioPtsUs = adjustedInfo.presentationTimeUs
            audioSamplesWritten++
        } catch (e: Exception) {
            Log.e(TAG, "Error writing audio sample to muxer", e)
        }
    }

    @Synchronized
    private fun checkAndStartMuxer() {
        val muxer = mediaMuxer ?: return
        if (isMuxerStarted) return

        val videoReady = videoTrackIndex >= 0
        val audioReady = if (expectAudioTrack) audioTrackIndex >= 0 else true

        if (videoReady && audioReady) {
            try {
                muxer.start()
                isMuxerStarted = true
                Log.d(TAG, "MediaMuxer started successfully! videoTrack=$videoTrackIndex, audioTrack=$audioTrackIndex")

                // Flush buffered initial samples (including initial IDR keyframe!)
                for (sample in pendingSamples) {
                    if (sample.isVideo) {
                        writeVideoSampleLocked(sample.data, sample.info)
                    } else if (expectAudioTrack && audioTrackIndex >= 0) {
                        writeAudioSampleLocked(sample.data, sample.info)
                    }
                }
                pendingSamples.clear()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start MediaMuxer", e)
                pendingSamples.clear()
                engineScope.launch(Dispatchers.Main) {
                    listener?.onError("MediaMuxer start failed: ${e.localizedMessage}")
                }
            }
        }
    }

    private fun startTimerJob() {
        timerJob?.cancel()
        timerJob = engineScope.launch {
            _durationSeconds.value = 0L
            while (isActive && isRecordingActive.get()) {
                delay(1000L)
                if (_engineState.value == EngineState.RECORDING) {
                    val currentDuration = (System.currentTimeMillis() - recordingStartTimeMs) / 1000L
                    _durationSeconds.value = currentDuration
                    withContext(Dispatchers.Main) {
                        listener?.onRecordingDurationUpdate(currentDuration)
                    }
                }
            }
        }
    }

    fun pauseRecording() {
        if (_engineState.value == EngineState.RECORDING) {
            _engineState.value = EngineState.PAUSED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    val params = android.os.Bundle().apply {
                        putInt(MediaCodec.PARAMETER_KEY_SUSPEND, 1)
                    }
                    videoEncoder?.setParameters(params)
                } catch (e: Exception) {
                    Log.e(TAG, "Error pausing video encoder", e)
                }
            }
            Log.d(TAG, "Recording session paused")
        }
    }

    fun resumeRecording() {
        if (_engineState.value == EngineState.PAUSED) {
            _engineState.value = EngineState.RECORDING
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    val params = android.os.Bundle().apply {
                        putInt(MediaCodec.PARAMETER_KEY_SUSPEND, 0)
                    }
                    videoEncoder?.setParameters(params)
                } catch (e: Exception) {
                    Log.e(TAG, "Error resuming video encoder", e)
                }
            }
            Log.d(TAG, "Recording session resumed")
        }
    }

    fun stopRecording() {
        val currentState = _engineState.value
        if (currentState != EngineState.RECORDING && currentState != EngineState.PAUSED) {
            Log.w(TAG, "stopRecording called while in state $currentState")
            return
        }

        Log.d(TAG, "Stopping screen recording session...")
        if (currentState == EngineState.PAUSED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                val params = android.os.Bundle().apply {
                    putInt(MediaCodec.PARAMETER_KEY_SUSPEND, 0)
                }
                videoEncoder?.setParameters(params)
            } catch (_: Exception) {
            }
        }

        _engineState.value = EngineState.STOPPING
        isRecordingActive.set(false)

        engineScope.launch {
            val finalDuration = _durationSeconds.value

            // Wait for video encoder thread to finish draining EOS
            try {
                videoEncoderThread?.join(2000L)
            } catch (e: Exception) {
                Log.e(TAG, "Error waiting for video encoder thread", e)
            }
            videoEncoderThread = null

            val muxerStoppedOk = stopAndCleanUp(deleteOutputOnFailure = false)

            // Finalize MediaStore entry
            val uri = outputUri
            outputUri = null
            var createdRecording: Recording? = null

            if (uri != null) {
                val sizeMb = if (muxerStoppedOk) getFileSizeMb(uri) else 0.0
                Log.d(TAG, "Recording finalized: URI=$uri, duration=${finalDuration}s, size=${sizeMb}MB, videoFrames=$videoSamplesWritten, audioFrames=$audioSamplesWritten")

                if (muxerStoppedOk && sizeMb > 0.005 && videoSamplesWritten > 0) {
                    val contentValues = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    try {
                        context.contentResolver.update(uri, contentValues, null, null)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error clearing IS_PENDING", e)
                    }

                    val timeStamp = SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date())
                    val resolutionLabel = activeConfig.resolution.label
                    createdRecording = Recording(
                        id = "rec_${System.currentTimeMillis()}",
                        title = "Screen Recording ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())}",
                        gameName = "RecMe Game Clip",
                        durationSeconds = finalDuration.coerceAtLeast(1L),
                        resolution = resolutionLabel,
                        fps = activeFps,
                        bitrateMbps = activeBitrateMbps,
                        fileSizeMb = sizeMb,
                        formattedDate = timeStamp,
                        contentUri = uri,
                        isFavorite = false,
                        tags = listOf(resolutionLabel, "$activeFps FPS", "MP4 Saved")
                    )
                } else {
                    Log.e(TAG, "Recorded file invalid/empty (muxerStoppedOk=$muxerStoppedOk, sizeMb=$sizeMb, videoFrames=$videoSamplesWritten). Cleaning up.")
                    deleteMediaStoreEntry(uri)
                }
            }

            _engineState.value = EngineState.IDLE
            withContext(Dispatchers.Main) {
                if (createdRecording != null) {
                    listener?.onRecordingFinished(createdRecording)
                } else {
                    listener?.onError("Recorded MP4 file was empty. Check permissions or hardware capabilities.")
                }
            }
        }
    }

    private fun stopAndCleanUp(deleteOutputOnFailure: Boolean): Boolean {
        timerJob?.cancel()
        timerJob = null
        performanceMonitor.stopMonitoring()

        try {
            audioMixerEngine?.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping AudioMixerEngine", e)
        }
        audioMixerEngine = null

        try {
            virtualDisplay?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing VirtualDisplay", e)
        }
        virtualDisplay = null

        try {
            videoEncoder?.stop()
            videoEncoder?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing VideoEncoder", e)
        }
        videoEncoder = null

        var muxerStoppedOk = false
        synchronized(this) {
            try {
                if (isMuxerStarted && (videoSamplesWritten > 0 || audioSamplesWritten > 0)) {
                    mediaMuxer?.stop()
                    muxerStoppedOk = true
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping MediaMuxer", e)
                muxerStoppedOk = false
            }
            try {
                mediaMuxer?.release()
            } catch (e: Exception) {
                Log.e(TAG, "Error releasing MediaMuxer", e)
            }
            mediaMuxer = null
            isMuxerStarted = false
            videoTrackIndex = -1
            audioTrackIndex = -1
            pendingSamples.clear()
        }

        try {
            outputPfd?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing PFD", e)
        }
        outputPfd = null

        if (deleteOutputOnFailure) {
            outputUri?.let { deleteMediaStoreEntry(it) }
            outputUri = null
        }

        try {
            mediaProjection?.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping MediaProjection", e)
        }
        mediaProjection = null
        try {
            inputSurface?.release()
        } catch (_: Exception) {
        }
        inputSurface = null

        return muxerStoppedOk
    }

    private fun deleteMediaStoreEntry(uri: Uri) {
        try {
            context.contentResolver.delete(uri, null, null)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete incomplete MediaStore entry", e)
        }
    }

    fun release() {
        listener = null
        val state = _engineState.value
        if (state == EngineState.PREPARING || state == EngineState.RECORDING || state == EngineState.PAUSED) {
            isRecordingActive.set(false)
            stopAndCleanUp(deleteOutputOnFailure = state == EngineState.PREPARING)
            _engineState.value = EngineState.IDLE
        } else {
            timerJob?.cancel()
            timerJob = null
        }
        performanceMonitor.release()
        engineScope.cancel()
    }

    private fun hasSufficientStorage(): Boolean {
        return try {
            val stat = StatFs(context.filesDir.absolutePath)
            val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
            availableBytes >= 100 * 1024 * 1024 // 100 MB minimum
        } catch (_: Exception) {
            true
        }
    }

    private fun getFileSizeMb(uri: Uri): Double {
        return try {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            val sizeBytes = pfd?.statSize ?: 0L
            pfd?.close()
            sizeBytes.toDouble() / (1024.0 * 1024.0)
        } catch (_: Exception) {
            0.0
        }
    }
}
