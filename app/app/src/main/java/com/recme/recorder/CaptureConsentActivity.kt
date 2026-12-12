package com.recme.recorder

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.DisplayMetrics
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.recme.recorder.data.repository.SettingsRepository
import com.recme.recorder.domain.model.AppSettings
import com.recme.recorder.domain.model.AudioSource
import com.recme.recorder.domain.model.VideoQualityConfig
import com.recme.recorder.service.ScreenRecorderService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CaptureConsentActivity : ComponentActivity() {

    private lateinit var settingsRepository: SettingsRepository
    private var cachedConfig: VideoQualityConfig = VideoQualityConfig()
    private var cachedSettings: AppSettings = AppSettings()

    private var pendingResultCode: Int = RESULT_CANCELED
    private var pendingResultData: Intent? = null
    private var isBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val service = (binder as? ScreenRecorderService.LocalBinder)?.getService()
            val data = pendingResultData
            if (service != null && data != null && pendingResultCode == RESULT_OK) {
                pendingResultData = null
                service.startRecordingWithResult(
                    resultCode = pendingResultCode,
                    resultData = data,
                    config = cachedConfig,
                    settings = cachedSettings,
                    metrics = captureDisplayMetrics()
                )
            }
            unbindAndFinish()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val needsAudio = cachedConfig.audioSource != AudioSource.MUTE
        val audioGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!needsAudio || audioGranted) {
            launchProjectionConsent()
        } else {
            Toast.makeText(this, "Audio permission is required to capture sound", Toast.LENGTH_SHORT).show()
            finishWithoutAnimation()
        }
    }

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            pendingResultCode = result.resultCode
            pendingResultData = data
            val serviceIntent = Intent(this, ScreenRecorderService::class.java)
            startForegroundService(serviceIntent)
            bindService(serviceIntent, serviceConnection, BIND_AUTO_CREATE)
            isBound = true
        } else {
            Toast.makeText(this, "Screen capture permission was denied", Toast.LENGTH_SHORT).show()
            finishWithoutAnimation()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            settingsRepository = SettingsRepository(this@CaptureConsentActivity)
            cachedConfig = settingsRepository.qualityConfigFlow.first()
            cachedSettings = settingsRepository.appSettingsFlow.first()
            checkPermissionsAndRequestCapture()
        }
    }

    private fun checkPermissionsAndRequestCapture() {
        val permissionsToRequest = mutableListOf<String>()
        val needsAudio = cachedConfig.audioSource != AudioSource.MUTE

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
            launchProjectionConsent()
        }
    }

    private fun launchProjectionConsent() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(manager.createScreenCaptureIntent())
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

    private fun unbindAndFinish() {
        if (isBound) {
            try {
                unbindService(serviceConnection)
            } catch (_: Exception) {
            }
            isBound = false
        }
        finishWithoutAnimation()
    }

    private fun finishWithoutAnimation() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isBound) {
            try {
                unbindService(serviceConnection)
            } catch (_: Exception) {
            }
            isBound = false
        }
    }
}
