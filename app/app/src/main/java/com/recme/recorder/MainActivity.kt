package com.recme.recorder

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.DisplayMetrics
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.recme.recorder.domain.model.AudioSource
import com.recme.recorder.domain.model.Recording
import com.recme.recorder.domain.model.RecordingStatus
import com.recme.recorder.presentation.navigation.GamingBottomBar
import com.recme.recorder.presentation.navigation.Screen
import com.recme.recorder.presentation.screens.HomeScreen
import com.recme.recorder.presentation.screens.QualityScreen
import com.recme.recorder.presentation.screens.RecordingsScreen
import com.recme.recorder.presentation.screens.SettingsScreen
import com.recme.recorder.presentation.screens.StorageScreen
import com.recme.recorder.presentation.theme.RecMeTheme
import com.recme.recorder.presentation.viewmodel.MainViewModel
import com.recme.recorder.service.ScreenRecorderService

class MainActivity : ComponentActivity() {

    private data class PendingRecordingRequest(
        val resultCode: Int,
        val resultData: Intent,
        val metrics: DisplayMetrics
    )

    private val viewModel: MainViewModel by viewModels()

    private var recorderService: ScreenRecorderService? = null
    private var isServiceBound = false
    private var pendingRecordingRequest: PendingRecordingRequest? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val localBinder = binder as? ScreenRecorderService.LocalBinder
            recorderService = localBinder?.getService()
            isServiceBound = recorderService != null

            recorderService?.setServiceListener(object : ScreenRecorderService.ServiceListener {
                override fun onRecordingStarted() {
                    viewModel.setRecordingStatus(RecordingStatus.RECORDING)
                }

                override fun onDurationUpdate(seconds: Long) {
                    // Duration tick
                }

                override fun onRecordingFinished(recording: Recording?) {
                    viewModel.setRecordingStatus(RecordingStatus.READY)
                    recording?.let { newClip ->
                        viewModel.addRecording(newClip)
                    }
                }

                override fun onAudioNotice(message: String) {
                    viewModel.showToast(message)
                }

                override fun onError(message: String) {
                    viewModel.setRecordingStatus(RecordingStatus.READY)
                    viewModel.showToast(message)
                }
            })

            recorderService?.let { service ->
                viewModel.syncRecordingStatus(service.getCurrentStatus())
            }
            dispatchPendingRecording()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            recorderService = null
            isServiceBound = false
        }
    }

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val resultData = result.data
        if (result.resultCode == RESULT_OK && resultData != null) {
            val metrics = captureDisplayMetrics()
            pendingRecordingRequest = PendingRecordingRequest(
                resultCode = result.resultCode,
                resultData = resultData,
                metrics = metrics
            )
            startAndBindRecorderService()
        } else {
            viewModel.showToast("Screen capture permission was denied")
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val needsAudio = viewModel.qualityConfig.value.audioSource != AudioSource.MUTE
        val audioGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!needsAudio || audioGranted) {
            launchScreenCaptureConsent()
        } else {
            viewModel.showToast("Audio permission is required to capture sound")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            RecMeTheme {
                RecMeMainApp(
                    viewModel = viewModel,
                    onStartRecordingTrigger = { checkPermissionsAndStartCapture() },
                    onStopRecordingTrigger = { stopScreenRecording() },
                    onWidgetConfigChanged = { enabled -> updateRunningWidgetState(enabled) }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!isServiceBound) {
            // Bind only if ScreenRecorderService is already running (flags = 0)
            bindService(Intent(this, ScreenRecorderService::class.java), serviceConnection, 0)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.scanRealRecordings()
        recorderService?.let { service ->
            viewModel.syncRecordingStatus(service.getCurrentStatus())
        }
    }

    private fun updateRunningWidgetState(enabled: Boolean) {
        if (!isServiceBound && recorderService == null) return
        val intent = Intent(this, ScreenRecorderService::class.java).apply {
            action = if (enabled) {
                ScreenRecorderService.ACTION_UPDATE_WIDGET_CONFIG
            } else {
                ScreenRecorderService.ACTION_HIDE_FLOATING_WIDGET
            }
        }
        startService(intent)
    }

    private fun checkPermissionsAndStartCapture() {
        if (viewModel.settings.value.floatingControlEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !android.provider.Settings.canDrawOverlays(this)) {
            viewModel.showToast("Please grant Overlay Permission for floating recording dot")
            val overlayIntent = Intent(
                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:$packageName")
            )
            startActivity(overlayIntent)
            return
        }

        val permissionsToRequest = mutableListOf<String>()
        val needsAudio = viewModel.qualityConfig.value.audioSource != AudioSource.MUTE

        if (needsAudio && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.RECORD_AUDIO)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            launchScreenCaptureConsent()
        }
    }

    private fun launchScreenCaptureConsent() {
        val mediaProjectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val captureIntent = mediaProjectionManager.createScreenCaptureIntent()
        mediaProjectionLauncher.launch(captureIntent)
    }

    private fun startAndBindRecorderService() {
        val serviceIntent = Intent(this, ScreenRecorderService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        if (!isServiceBound) {
            bindService(serviceIntent, serviceConnection, BIND_AUTO_CREATE)
        } else {
            dispatchPendingRecording()
        }
    }

    private fun dispatchPendingRecording() {
        val request = pendingRecordingRequest ?: return
        val service = recorderService ?: return
        pendingRecordingRequest = null
        service.startRecordingWithResult(
            resultCode = request.resultCode,
            resultData = request.resultData,
            config = viewModel.qualityConfig.value,
            settings = viewModel.settings.value,
            metrics = request.metrics
        )
    }

    private fun captureDisplayMetrics(): DisplayMetrics {
        val metrics = DisplayMetrics().apply {
            setTo(resources.displayMetrics)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            metrics.widthPixels = bounds.width()
            metrics.heightPixels = bounds.height()
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
        }
        return metrics
    }

    private fun stopScreenRecording() {
        val service = recorderService
        if (service != null) {
            service.stopRecording()
        } else {
            val stopIntent = Intent(this, ScreenRecorderService::class.java).apply {
                action = ScreenRecorderService.ACTION_STOP_RECORDING
            }
            startService(stopIntent)
        }
    }

    private fun unbindRecorderService() {
        if (isServiceBound) {
            try {
                unbindService(serviceConnection)
            } catch (e: Exception) {
                // Ignore unbind exception
            }
            isServiceBound = false
        }
        recorderService = null
    }

    override fun onDestroy() {
        super.onDestroy()
        val shouldShutdownService = isFinishing && !isChangingConfigurations && (isServiceBound || recorderService != null)
        recorderService?.setServiceListener(null)
        unbindRecorderService()
        if (shouldShutdownService) {
            try {
                startService(
                    Intent(this, ScreenRecorderService::class.java).apply {
                        action = ScreenRecorderService.ACTION_SHUTDOWN_APP
                    }
                )
            } catch (_: Exception) {
            }
        }
    }
}

@Composable
fun RecMeMainApp(
    viewModel: MainViewModel,
    onStartRecordingTrigger: () -> Unit,
    onStopRecordingTrigger: () -> Unit,
    onWidgetConfigChanged: (Boolean) -> Unit
) {
    val currentContext = androidx.compose.ui.platform.LocalContext.current
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Home) }
    val snackbarHostState = remember { SnackbarHostState() }

    val recordingStatus by viewModel.recordingStatus.collectAsState()
    val qualityConfig by viewModel.qualityConfig.collectAsState()
    val storageInfo by viewModel.storageInfo.collectAsState()
    val recordings by viewModel.recordings.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val sortMode by viewModel.sortMode.collectAsState()
    val toastMessage by viewModel.activeToast.collectAsState()

    LaunchedEffect(
        settings.floatingControlEnabled,
        settings.widgetSize,
        settings.widgetOpacity
    ) {
        onWidgetConfigChanged(settings.floatingControlEnabled)
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            GamingBottomBar(
                currentRoute = currentScreen.route,
                onNavigate = { screen -> currentScreen = screen }
            )
        }
    ) { innerPadding ->
        val screenModifier = Modifier.padding(innerPadding)

        when (currentScreen) {
            is Screen.Home -> {
                HomeScreen(
                    recordingStatus = recordingStatus,
                    qualityConfig = qualityConfig,
                    storageInfo = storageInfo,
                    recentRecordings = recordings,
                    settings = settings,
                    onStartRecordingClick = {
                        if (recordingStatus == RecordingStatus.RECORDING) {
                            onStopRecordingTrigger()
                        } else {
                            onStartRecordingTrigger()
                        }
                    },
                    onNavigateToQuality = { currentScreen = Screen.Quality },
                    onNavigateToStorage = { currentScreen = Screen.Storage },
                    onNavigateToRecordings = { currentScreen = Screen.Recordings },
                    onToggleFloatingControl = { viewModel.updateFloatingControl(it) },
                    onToggleShakeToStop = { viewModel.updateShakeToStop(it) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onDeleteClick = { viewModel.deleteRecording(it) },
                    modifier = screenModifier
                )
            }

            is Screen.Recordings -> {
                RecordingsScreen(
                    recordings = recordings,
                    searchQuery = searchQuery,
                    selectedFilter = selectedFilter,
                    sortMode = sortMode,
                    onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                    onFilterSelect = { viewModel.selectFilter(it) },
                    onSortModeChange = { viewModel.setSortMode(it) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onPlayClick = { viewModel.playRecordingReal(currentContext, it) },
                    onShareClick = { viewModel.shareRecordingReal(currentContext, it) },
                    onDeleteRealClick = { viewModel.deleteRecordingReal(currentContext, it) },
                    onRenameRealClick = { rec, title -> viewModel.renameRecordingReal(currentContext, rec, title) },
                    modifier = screenModifier
                )
            }

            is Screen.Quality -> {
                QualityScreen(
                    config = qualityConfig,
                    onResolutionSelect = { viewModel.updateResolution(it) },
                    onFpsSelect = { viewModel.updateFps(it) },
                    onBitrateSelect = { viewModel.updateBitrate(it) },
                    onAudioSourceSelect = { viewModel.updateAudioSource(it) },
                    onVideoEncoderSelect = { viewModel.updateVideoEncoder(it) },
                    onOrientationSelect = { viewModel.updateRecordingOrientation(it) },
                    onModeSelect = { viewModel.updateRecordingMode(it) },
                    onCountdownTimerSelect = { viewModel.updateCountdownTimer(it) },
                    modifier = screenModifier
                )
            }

            is Screen.Storage -> {
                StorageScreen(
                    storageInfo = storageInfo,
                    estimatedMbPerMin = qualityConfig.estimatedMBPerMinute,
                    onAutoDeleteDaysSelect = { viewModel.updateAutoDeleteDays(it) },
                    onCleanCacheClick = { viewModel.cleanAppCache() },
                    modifier = screenModifier
                )
            }

            is Screen.Settings -> {
                SettingsScreen(
                    settings = settings,
                    qualityConfig = qualityConfig,
                    onMicVolumeChange = { viewModel.updateMicVolume(it) },
                    onGameAudioVolumeChange = { viewModel.updateGameAudioVolume(it) },
                    onMicMuteToggle = { viewModel.updateMicMute(it) },
                    onGameAudioMuteToggle = { viewModel.updateGameAudioMute(it) },
                    onNoiseCancellationToggle = { viewModel.updateNoiseCancellation(it) },
                    onVoiceEnhancementToggle = { viewModel.updateVoiceEnhancement(it) },
                    onToggleFloatingControl = { enabled ->
                        viewModel.updateFloatingControl(enabled)
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !android.provider.Settings.canDrawOverlays(currentContext)) {
                            val overlayIntent = Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${currentContext.packageName}")
                            )
                            currentContext.startActivity(overlayIntent)
                        }
                    },
                    onWidgetSizeSelect = { viewModel.updateWidgetSize(it) },
                    onWidgetOpacityChange = { viewModel.updateWidgetOpacity(it) },
                    onHideWidgetDuringRecToggle = { viewModel.updateHideWidgetDuringRecording(it) },
                    onToggleShakeToStop = { viewModel.updateShakeToStop(it) },
                    onToggleShowTouches = { viewModel.updateShowTouches(it) },
                    modifier = screenModifier
                )
            }
        }
    }
}
