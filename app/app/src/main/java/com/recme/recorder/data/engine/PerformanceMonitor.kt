package com.recme.recorder.data.engine

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.util.Log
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
import java.util.concurrent.atomic.AtomicLong

class PerformanceMonitor(
    private val context: Context
) {
    companion object {
        private const val TAG = "PerformanceMonitor"
    }

    data class PerformanceSnapshot(
        val thermalStatusLabel: String = "Optimal (Cool)",
        val isThermalThrottling: Boolean = false,
        val usedMemoryMb: Long = 0L,
        val maxMemoryMb: Long = 0L,
        val droppedFramesCount: Long = 0L,
        val totalFramesProcessed: Long = 0L,
        val fpsAverage: Int = 60
    )

    private val _performanceSnapshot = MutableStateFlow(PerformanceSnapshot())
    val performanceSnapshot: StateFlow<PerformanceSnapshot> = _performanceSnapshot.asStateFlow()

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager?
    private val droppedFramesCounter = AtomicLong(0L)
    private val processedFramesCounter = AtomicLong(0L)

    private var monitorJob: Job? = null
    private val monitorScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null

    fun startMonitoring() {
        droppedFramesCounter.set(0L)
        processedFramesCounter.set(0L)

        // Register Android 10+ Thermal Status Listener
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            try {
                thermalListener = PowerManager.OnThermalStatusChangedListener { status ->
                    val (label, isThrottling) = parseThermalStatus(status)
                    _performanceSnapshot.value = _performanceSnapshot.value.copy(
                        thermalStatusLabel = label,
                        isThermalThrottling = isThrottling
                    )
                }
                powerManager.addThermalStatusListener(context.mainExecutor, thermalListener!!)
            } catch (e: Exception) {
                Log.e(TAG, "Error adding thermal status listener", e)
            }
        }

        // Periodic Memory & FPS Stats Monitor Job
        monitorJob?.cancel()
        monitorJob = monitorScope.launch {
            var lastFrameCount = 0L
            var lastCheckTimeMs = System.currentTimeMillis()

            while (isActive) {
                delay(2000L)
                val runtime = Runtime.getRuntime()
                val usedMem = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
                val maxMem = runtime.maxMemory() / (1024 * 1024)

                val currentProcessed = processedFramesCounter.get()
                val nowMs = System.currentTimeMillis()
                val elapsedSec = ((nowMs - lastCheckTimeMs) / 1000f).coerceAtLeast(0.1f)
                val currentFps = ((currentProcessed - lastFrameCount) / elapsedSec).toInt().coerceIn(0, 60)

                lastFrameCount = currentProcessed
                lastCheckTimeMs = nowMs

                _performanceSnapshot.value = _performanceSnapshot.value.copy(
                    usedMemoryMb = usedMem,
                    maxMemoryMb = maxMem,
                    droppedFramesCount = droppedFramesCounter.get(),
                    totalFramesProcessed = currentProcessed,
                    fpsAverage = currentFps
                )
            }
        }
    }

    fun recordFrameProcessed() {
        processedFramesCounter.incrementAndGet()
    }

    fun recordFrameDropped() {
        droppedFramesCounter.incrementAndGet()
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null && thermalListener != null) {
            try {
                powerManager.removeThermalStatusListener(thermalListener!!)
            } catch (e: Exception) {
                Log.e(TAG, "Error removing thermal status listener", e)
            }
            thermalListener = null
        }
    }

    fun release() {
        stopMonitoring()
        monitorScope.cancel()
    }

    private fun parseThermalStatus(status: Int): Pair<String, Boolean> {
        return when (status) {
            PowerManager.THERMAL_STATUS_NONE -> Pair("Optimal (Cool)", false)
            PowerManager.THERMAL_STATUS_LIGHT -> Pair("Light Warmth", false)
            PowerManager.THERMAL_STATUS_MODERATE -> Pair("Moderate Warmth", false)
            PowerManager.THERMAL_STATUS_SEVERE -> Pair("High Temperature (Throttling)", true)
            PowerManager.THERMAL_STATUS_CRITICAL -> Pair("Critical Temperature", true)
            PowerManager.THERMAL_STATUS_EMERGENCY -> Pair("Emergency Heat", true)
            PowerManager.THERMAL_STATUS_SHUTDOWN -> Pair("Shutdown Heat", true)
            else -> Pair("Normal", false)
        }
    }
}
