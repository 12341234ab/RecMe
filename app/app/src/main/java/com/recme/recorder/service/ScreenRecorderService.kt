package com.recme.recorder.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.recme.recorder.CaptureConsentActivity
import com.recme.recorder.MainActivity
import com.recme.recorder.data.engine.ScreenRecorderEngine
import com.recme.recorder.data.repository.SettingsRepository
import com.recme.recorder.domain.model.AppSettings
import com.recme.recorder.domain.model.AudioSource
import com.recme.recorder.domain.model.Recording
import com.recme.recorder.domain.model.RecordingStatus
import com.recme.recorder.domain.model.VideoQualityConfig
import com.recme.recorder.presentation.components.FloatingWidgetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScreenRecorderService : Service() {

    companion object {
        private const val TAG = "ScreenRecorderService"
        const val CHANNEL_ID = "recme_recording_channel"
        const val NOTIFICATION_ID = 9991
        const val ACTION_START_RECORDING = "com.recme.recorder.ACTION_START"
        const val ACTION_STOP_RECORDING = "com.recme.recorder.ACTION_STOP"
        const val ACTION_HIDE_FLOATING_WIDGET = "com.recme.recorder.ACTION_HIDE_WIDGET"
        const val ACTION_UPDATE_WIDGET_CONFIG = "com.recme.recorder.ACTION_UPDATE_WIDGET_CONFIG"
        const val ACTION_SHUTDOWN_APP = "com.recme.recorder.ACTION_SHUTDOWN_APP"
    }

    inner class LocalBinder : Binder() {
        fun getService(): ScreenRecorderService = this@ScreenRecorderService
    }

    private val binder = LocalBinder()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recorderEngine: ScreenRecorderEngine? = null
    private var floatingWidgetManager: FloatingWidgetManager? = null
    private lateinit var settingsRepository: SettingsRepository
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var isForegroundStarted = false
    private var activeProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var pendingStartNewAfterStop = false
    private var isAppShuttingDown = false

    interface ServiceListener {
        fun onRecordingStarted()
        fun onDurationUpdate(seconds: Long)
        fun onRecordingFinished(recording: Recording?)
        fun onAudioNotice(message: String)
        fun onError(message: String)
    }

    private var serviceListener: ServiceListener? = null

    fun setServiceListener(listener: ServiceListener?) {
        this.serviceListener = listener
    }

    fun getCurrentStatus(): RecordingStatus {
        return when (recorderEngine?.engineState?.value) {
            ScreenRecorderEngine.EngineState.RECORDING -> RecordingStatus.RECORDING
            ScreenRecorderEngine.EngineState.PAUSED -> RecordingStatus.PAUSED
            else -> RecordingStatus.READY
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        settingsRepository = SettingsRepository(this)
        recorderEngine = ScreenRecorderEngine(this)

        recorderEngine?.setRecordingListener(object : ScreenRecorderEngine.RecordingListener {
            override fun onRecordingStarted() {
                updateNotification("Recording in progress • 00:00", isRecording = true)
                serviceListener?.onRecordingStarted()
            }

            override fun onRecordingDurationUpdate(durationSec: Long) {
                val mins = durationSec / 60
                val secs = durationSec % 60
                val formattedTime = String.format("%02d:%02d", mins, secs)
                updateNotification("Recording in progress • $formattedTime", isRecording = true)
                floatingWidgetManager?.updateDuration(durationSec)
                serviceListener?.onDurationUpdate(durationSec)
            }

            override fun onRecordingFinished(recording: Recording?) {
                handleSessionEnded(recording = recording, errorMessage = null)
            }

            override fun onInternalAudioNotice(message: String) {
                Toast.makeText(this@ScreenRecorderService, message, Toast.LENGTH_LONG).show()
                serviceListener?.onAudioNotice(message)
            }

            override fun onError(message: String) {
                handleSessionEnded(recording = null, errorMessage = message)
            }
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHUTDOWN_APP -> {
                shutdownForAppExit()
                return START_NOT_STICKY
            }

            ACTION_STOP_RECORDING -> {
                val state = recorderEngine?.engineState?.value
                if (state == ScreenRecorderEngine.EngineState.RECORDING ||
                    state == ScreenRecorderEngine.EngineState.PAUSED
                ) {
                    stopRecording()
                } else {
                    handleSessionEnded(recording = null, errorMessage = null)
                }
                return START_NOT_STICKY
            }

            ACTION_HIDE_FLOATING_WIDGET -> {
                floatingWidgetManager?.removeWidget()
                floatingWidgetManager = null
                val state = recorderEngine?.engineState?.value
                if (state != ScreenRecorderEngine.EngineState.RECORDING &&
                    state != ScreenRecorderEngine.EngineState.PAUSED
                ) {
                    stopForegroundAndSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_UPDATE_WIDGET_CONFIG -> {
                if (isAppShuttingDown) return START_NOT_STICKY
                val existing = floatingWidgetManager
                if (existing != null && existing.isShowing) {
                    serviceScope.launch {
                        val settings = settingsRepository.appSettingsFlow.first()
                        withContext(Dispatchers.Main) {
                            if (isAppShuttingDown) return@withContext
                            if (settings.floatingControlEnabled && Settings.canDrawOverlays(this@ScreenRecorderService)) {
                                existing.updateConfig(settings.widgetSize, settings.widgetOpacity)
                            } else {
                                floatingWidgetManager?.removeWidget()
                                floatingWidgetManager = null
                                val state = recorderEngine?.engineState?.value
                                if (state != ScreenRecorderEngine.EngineState.RECORDING &&
                                    state != ScreenRecorderEngine.EngineState.PAUSED
                                ) {
                                    stopForegroundAndSelf()
                                }
                            }
                        }
                    }
                }
                return START_NOT_STICKY
            }

            else -> {
                isAppShuttingDown = false
                // Service started to receive MediaProjection result
                if (!isForegroundStarted) {
                    try {
                        enterIdleWidgetForeground()
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to enter initial foreground state", e)
                    }
                }
                return START_NOT_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val removedComponent = rootIntent?.component?.className
        if (removedComponent == CaptureConsentActivity::class.java.name) {
            return
        }
        Log.d(TAG, "App task removed ($removedComponent) -> shutting down service and floating widget")
        shutdownForAppExit()
    }

    private fun shutdownForAppExit() {
        isAppShuttingDown = true
        pendingStartNewAfterStop = false
        floatingWidgetManager?.removeWidget()
        floatingWidgetManager = null

        val state = recorderEngine?.engineState?.value
        if (state == ScreenRecorderEngine.EngineState.RECORDING ||
            state == ScreenRecorderEngine.EngineState.PAUSED
        ) {
            recorderEngine?.stopRecording()
        } else {
            stopForegroundAndSelf()
        }
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun enterIdleWidgetForeground() {
        val notification = buildNotification(
            statusText = "Recording stopped • Tap floating widget to record again",
            isRecording = false
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForegroundStarted = true
    }

    private fun enterRecordingForeground(includeMic: Boolean) {
        val initialNotification = buildNotification(
            statusText = "Preparing capture...",
            isRecording = true
        )
        var serviceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        if (includeMic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            serviceType = serviceType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            initialNotification,
            serviceType
        )
        isForegroundStarted = true
    }

    fun startRecordingWithResult(
        resultCode: Int,
        resultData: Intent,
        config: VideoQualityConfig,
        settings: AppSettings,
        metrics: DisplayMetrics
    ) {
        val currentEngineState = recorderEngine?.engineState?.value
        if (currentEngineState != null && currentEngineState != ScreenRecorderEngine.EngineState.IDLE) {
            Log.w(TAG, "Ignoring duplicate startRecordingWithResult while in state $currentEngineState")
            return
        }

        val needsMic = config.audioSource == AudioSource.MIC_ONLY ||
            config.audioSource == AudioSource.INTERNAL_AND_MIC
        try {
            enterRecordingForeground(includeMic = needsMic && hasRecordAudioPermission())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enter foreground before MediaProjection", e)
            serviceListener?.onError("Failed to start foreground recording service: ${e.localizedMessage}")
            handleSessionEnded(recording = null, errorMessage = null)
            return
        }

        val mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = try {
            mediaProjectionManager.getMediaProjection(resultCode, resultData)
        } catch (e: Exception) {
            Log.e(TAG, "getMediaProjection failed", e)
            null
        }

        if (projection == null) {
            serviceListener?.onError("Failed to initialize MediaProjection token")
            handleSessionEnded(recording = null, errorMessage = null)
            return
        }

        releaseProjectionOnly()
        activeProjection = projection
        val callback = object : MediaProjection.Callback() {
            override fun onStop() {
                mainHandler.post {
                    val state = recorderEngine?.engineState?.value
                    if (state == ScreenRecorderEngine.EngineState.RECORDING ||
                        state == ScreenRecorderEngine.EngineState.PAUSED
                    ) {
                        stopRecording()
                    }
                }
            }
        }
        projectionCallback = callback
        projection.registerCallback(callback, mainHandler)

        startRecording(projection, config, settings, metrics)
    }

    fun startRecording(
        projection: MediaProjection,
        config: VideoQualityConfig,
        settings: AppSettings,
        metrics: DisplayMetrics
    ) {
        recorderEngine?.startRecording(projection, config, settings, metrics)

        if (settings.floatingControlEnabled && Settings.canDrawOverlays(this)) {
            if (!settings.hideWidgetDuringRecording) {
                ensureFloatingWidgetVisible(settings, RecordingStatus.RECORDING)
            } else {
                floatingWidgetManager?.removeWidget()
                floatingWidgetManager = null
            }
        }
    }

    private fun ensureFloatingWidgetVisible(settings: AppSettings, status: RecordingStatus) {
        if (!Settings.canDrawOverlays(this)) return

        val existing = floatingWidgetManager
        if (existing != null && existing.isShowing) {
            existing.updateConfig(settings.widgetSize, settings.widgetOpacity)
            existing.updateStatus(status)
            return
        }

        floatingWidgetManager?.removeWidget()
        val manager = FloatingWidgetManager(
            context = this,
            onStartRecordingClick = {
                launchCaptureConsentActivity()
            },
            onPauseClick = { pauseRecording() },
            onResumeClick = { resumeRecording() },
            onStopClick = { stopRecording() },
            onNewRecordingClick = {
                pendingStartNewAfterStop = true
                stopRecording()
            },
            onOpenAppClick = {
                val appIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                startActivity(appIntent)
            },
            onHideWidgetClick = {
                floatingWidgetManager?.removeWidget()
                floatingWidgetManager = null
                val state = recorderEngine?.engineState?.value
                if (state != ScreenRecorderEngine.EngineState.RECORDING &&
                    state != ScreenRecorderEngine.EngineState.PAUSED
                ) {
                    stopForegroundAndSelf()
                }
            },
            onPositionSaved = { x, y ->
                serviceScope.launch {
                    settingsRepository.updateWidgetPosition(x, y)
                }
            }
        )
        floatingWidgetManager = manager
        manager.showWidget(
            initialX = settings.widgetLastX,
            initialY = settings.widgetLastY,
            status = status,
            widgetSize = settings.widgetSize,
            opacityPercent = settings.widgetOpacity
        )
    }

    private fun launchCaptureConsentActivity() {
        val currentState = recorderEngine?.engineState?.value
        if (currentState != null && currentState != ScreenRecorderEngine.EngineState.IDLE) {
            return
        }
        val intent = Intent(this, CaptureConsentActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
        }
        startActivity(intent)
    }

    fun pauseRecording() {
        recorderEngine?.pauseRecording()
        floatingWidgetManager?.updateStatus(RecordingStatus.PAUSED)
        updateNotification("Paused • Tap to resume", isRecording = true)
    }

    fun resumeRecording() {
        recorderEngine?.resumeRecording()
        floatingWidgetManager?.updateStatus(RecordingStatus.RECORDING)
        updateNotification("Recording in progress...", isRecording = true)
    }

    fun stopRecording() {
        // Stop ONLY the recording session; keep the floating widget alive on screen
        val engine = recorderEngine
        val state = engine?.engineState?.value
        if (state == ScreenRecorderEngine.EngineState.RECORDING ||
            state == ScreenRecorderEngine.EngineState.PAUSED
        ) {
            engine.stopRecording()
        } else if (state == ScreenRecorderEngine.EngineState.IDLE) {
            handleSessionEnded(recording = null, errorMessage = null)
        }
    }

    private fun handleSessionEnded(recording: Recording?, errorMessage: String?) {
        releaseProjectionOnly()

        if (recording != null) {
            if (serviceListener == null) {
                Toast.makeText(this, "Recording saved!", Toast.LENGTH_SHORT).show()
            }
            serviceListener?.onRecordingFinished(recording)
        } else if (errorMessage != null) {
            if (serviceListener == null) {
                Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show()
            }
            serviceListener?.onError(errorMessage)
        }

        val shouldStartNew = pendingStartNewAfterStop && !isAppShuttingDown
        pendingStartNewAfterStop = false

        if (isAppShuttingDown) {
            stopForegroundAndSelf()
            return
        }

        serviceScope.launch {
            val settings = settingsRepository.appSettingsFlow.first()
            withContext(Dispatchers.Main) {
                if (isAppShuttingDown) {
                    stopForegroundAndSelf()
                } else if (settings.floatingControlEnabled && Settings.canDrawOverlays(this@ScreenRecorderService)) {
                    try {
                        enterIdleWidgetForeground()
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed switching to idle widget foreground", e)
                    }
                    ensureFloatingWidgetVisible(settings, RecordingStatus.READY)
                    if (shouldStartNew) {
                        launchCaptureConsentActivity()
                    }
                } else {
                    stopForegroundAndSelf()
                }
            }
        }
    }

    private fun releaseProjectionOnly() {
        projectionCallback?.let { cb ->
            try {
                activeProjection?.unregisterCallback(cb)
            } catch (_: Exception) {
            }
        }
        projectionCallback = null
        activeProjection = null
    }

    private fun stopForegroundAndSelf() {
        floatingWidgetManager?.removeWidget()
        floatingWidgetManager = null
        releaseProjectionOnly()
        if (isForegroundStarted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundStarted = false
        }
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceListener = null
        recorderEngine?.release()
        recorderEngine = null
        floatingWidgetManager?.removeWidget()
        floatingWidgetManager = null
        releaseProjectionOnly()
        if (isForegroundStarted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundStarted = false
        }
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "RecMe Screen Recording",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Ongoing notification for screen recording & floating control"
            setShowBadge(false)
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(statusText: String, isRecording: Boolean): Notification {
        val appIntent = Intent(this, MainActivity::class.java)
        val pendingAppIntent = PendingIntent.getActivity(
            this, 0, appIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RecMe Screen Recorder")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .setContentIntent(pendingAppIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (isRecording) {
            val stopIntent = Intent(this, ScreenRecorderService::class.java).apply {
                action = ACTION_STOP_RECORDING
            }
            val pendingStopIntent = PendingIntent.getService(
                this, 1, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(android.R.drawable.ic_media_pause, "Stop Recording", pendingStopIntent)
        } else {
            val hideIntent = Intent(this, ScreenRecorderService::class.java).apply {
                action = ACTION_HIDE_FLOATING_WIDGET
            }
            val pendingHideIntent = PendingIntent.getService(
                this, 2, hideIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hide Widget", pendingHideIntent)
        }

        return builder.build()
    }

    private fun updateNotification(statusText: String, isRecording: Boolean) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(statusText, isRecording))
    }
}
