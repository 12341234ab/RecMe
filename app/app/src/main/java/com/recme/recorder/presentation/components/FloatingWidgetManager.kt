package com.recme.recorder.presentation.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FiberNew
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.recme.recorder.domain.model.RecordingStatus
import com.recme.recorder.domain.model.WidgetSize
import com.recme.recorder.presentation.theme.DarkNavySurface
import com.recme.recorder.presentation.theme.ElectricBlue
import com.recme.recorder.presentation.theme.GamingGreen
import com.recme.recorder.presentation.theme.GamingRed
import com.recme.recorder.presentation.theme.NeonPurple
import com.recme.recorder.presentation.theme.RecMeTheme
import com.recme.recorder.presentation.theme.TextPrimary
import com.recme.recorder.presentation.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

class FloatingWidgetManager(
    private val context: Context,
    private val onStartRecordingClick: () -> Unit,
    private val onPauseClick: () -> Unit,
    private val onResumeClick: () -> Unit,
    private val onStopClick: () -> Unit,
    private val onNewRecordingClick: () -> Unit,
    private val onOpenAppClick: () -> Unit,
    private val onHideWidgetClick: () -> Unit,
    private val onPositionSaved: (x: Int, y: Int) -> Unit
) : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    companion object {
        private const val TAG = "FloatingWidgetManager"
        private const val EXPANDED_CONTAINER_WIDTH_DP = 296
        private const val ANIM_DURATION_MS = 200
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var isExpandedState by mutableStateOf(false)
    private var isWindowExpandedState by mutableStateOf(false)
    private var currentStatusState by mutableStateOf(RecordingStatus.RECORDING)
    private var durationSecondsState by mutableLongStateOf(0L)
    private var widgetSizeState by mutableStateOf(WidgetSize.NORMAL)
    private var opacityState by mutableFloatStateOf(1f)
    private var collapsedWidthPx by mutableIntStateOf(0)

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * context.resources.displayMetrics.density).roundToInt()
    }

    private fun setExpanded(expand: Boolean) {
        val params = layoutParams ?: return
        val view = overlayView ?: return
        val screenWidth = context.resources.displayMetrics.widthPixels
        val expandedWidthPx = dpToPx(EXPANDED_CONTAINER_WIDTH_DP)
        val edgeMarginPx = dpToPx(4)

        if (expand && !isExpandedState) {
            val pillW = if (collapsedWidthPx > 0) collapsedWidthPx else dpToPx(150)
            val centerX = params.x + pillW / 2
            val targetX = (centerX - expandedWidthPx / 2)
                .coerceIn(edgeMarginPx, (screenWidth - expandedWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx))
            params.x = targetX
            isWindowExpandedState = true
            try {
                windowManager.updateViewLayout(view, params)
            } catch (_: Exception) {
            }
            isExpandedState = true
        } else if (!expand && isExpandedState) {
            isExpandedState = false
        }
    }

    private fun shrinkWindowAfterCollapse() {
        val params = layoutParams ?: return
        val view = overlayView ?: return
        if (isExpandedState || !isWindowExpandedState) return

        val screenWidth = context.resources.displayMetrics.widthPixels
        val expandedWidthPx = dpToPx(EXPANDED_CONTAINER_WIDTH_DP)
        val pillW = if (collapsedWidthPx > 0) collapsedWidthPx else dpToPx(150)
        val edgeMarginPx = dpToPx(4)
        val centerX = params.x + expandedWidthPx / 2
        val targetX = (centerX - pillW / 2)
            .coerceIn(edgeMarginPx, (screenWidth - pillW - edgeMarginPx).coerceAtLeast(edgeMarginPx))
        params.x = targetX
        isWindowExpandedState = false
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showWidget(
        initialX: Int,
        initialY: Int,
        status: RecordingStatus,
        widgetSize: WidgetSize = WidgetSize.NORMAL,
        opacityPercent: Int = 95
    ) {
        if (overlayView != null) return

        currentStatusState = status
        durationSecondsState = 0L
        widgetSizeState = widgetSize
        opacityState = (opacityPercent / 100f).coerceIn(0.35f, 1f)
        isExpandedState = false
        isWindowExpandedState = false

        val screenWidth = context.resources.displayMetrics.widthPixels
        val defaultX = if (initialX >= 0) initialX else ((screenWidth / 2) - dpToPx(76)).coerceAtLeast(16)
        val defaultY = if (initialY >= 0) initialY else dpToPx(36)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = defaultX
            y = defaultY
        }

        layoutParams = params

        var initialTouchX = 0f
        var initialTouchY = 0f
        var initialParamX = 0
        var initialParamY = 0
        var touchStartTime = 0L

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@FloatingWidgetManager)
            setViewTreeViewModelStoreOwner(this@FloatingWidgetManager)
            setViewTreeSavedStateRegistryOwner(this@FloatingWidgetManager)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)

            setContent {
                RecMeTheme {
                    LaunchedEffect(isExpandedState) {
                        if (!isExpandedState && isWindowExpandedState) {
                            delay(ANIM_DURATION_MS + 20L)
                            shrinkWindowAfterCollapse()
                        }
                    }

                    DynamicIslandWidgetUI(
                        status = currentStatusState,
                        durationSeconds = durationSecondsState,
                        isExpanded = isExpandedState,
                        isWindowExpanded = isWindowExpandedState,
                        widgetSize = widgetSizeState,
                        opacity = opacityState,
                        onCollapsedMeasured = { widthPx ->
                            collapsedWidthPx = widthPx
                        },
                        onCollapse = {
                            setExpanded(false)
                        },
                        onStartRecording = {
                            setExpanded(false)
                            onStartRecordingClick()
                        },
                        onPause = {
                            onPauseClick()
                            currentStatusState = RecordingStatus.PAUSED
                            setExpanded(false)
                        },
                        onResume = {
                            onResumeClick()
                            currentStatusState = RecordingStatus.RECORDING
                            setExpanded(false)
                        },
                        onStop = {
                            setExpanded(false)
                            onStopClick()
                        },
                        onNewRecording = {
                            setExpanded(false)
                            onNewRecordingClick()
                        },
                        onOpenApp = {
                            setExpanded(false)
                            onOpenAppClick()
                        },
                        onHide = {
                            setExpanded(false)
                            onHideWidgetClick()
                        }
                    )
                }
            }

            setOnTouchListener { v, event ->
                if (isExpandedState || isWindowExpandedState) {
                    return@setOnTouchListener false
                }
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialParamX = params.x
                        initialParamY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        touchStartTime = System.currentTimeMillis()
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - initialTouchX
                        val dy = event.rawY - initialTouchY
                        params.x = initialParamX + dx.toInt()
                        params.y = initialParamY + dy.toInt()
                        windowManager.updateViewLayout(v, params)
                        true
                    }

                    MotionEvent.ACTION_UP -> {
                        val dx = event.rawX - initialTouchX
                        val dy = event.rawY - initialTouchY
                        val dist = hypot(dx.toDouble(), dy.toDouble())
                        val duration = System.currentTimeMillis() - touchStartTime

                        if (dist < dpToPx(12) && duration < 350) {
                            setExpanded(true)
                        } else {
                            onPositionSaved(params.x, params.y)
                        }
                        true
                    }

                    else -> false
                }
            }
        }

        overlayView = composeView
        try {
            windowManager.addView(composeView, params)
        } catch (e: Exception) {
            Log.e(TAG, "Error adding Dynamic Island overlay to WindowManager", e)
        }
    }

    val isShowing: Boolean
        get() = overlayView != null

    fun updateStatus(status: RecordingStatus) {
        currentStatusState = status
        if (status == RecordingStatus.READY) {
            durationSecondsState = 0L
        }
    }

    fun updateDuration(seconds: Long) {
        durationSecondsState = seconds
    }

    fun updateConfig(widgetSize: WidgetSize, opacityPercent: Int) {
        widgetSizeState = widgetSize
        opacityState = (opacityPercent / 100f).coerceIn(0.35f, 1f)
    }

    fun removeWidget() {
        val view = overlayView ?: return
        overlayView = null
        try {
            windowManager.removeView(view)
        } catch (e: Exception) {
            Log.e(TAG, "Error removing Dynamic Island overlay view", e)
        }

        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
    }
}

@Composable
private fun DynamicIslandWidgetUI(
    status: RecordingStatus,
    durationSeconds: Long,
    isExpanded: Boolean,
    isWindowExpanded: Boolean,
    widgetSize: WidgetSize,
    opacity: Float,
    onCollapsedMeasured: (Int) -> Unit,
    onCollapse: () -> Unit,
    onStartRecording: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onNewRecording: () -> Unit,
    onOpenApp: () -> Unit,
    onHide: () -> Unit
) {
    val isRecording = status == RecordingStatus.RECORDING
    val isPaused = status == RecordingStatus.PAUSED
    val isReady = status == RecordingStatus.READY
    val mins = durationSeconds / 60
    val secs = durationSeconds % 60
    val formattedTimer = String.format(Locale.US, "%02d:%02d", mins, secs)

    val infiniteTransition = rememberInfiniteTransition(label = "islandPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    val waveBar1 by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave1"
    )
    val waveBar2 by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave2"
    )
    val waveBar3 by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave3"
    )

    val pillHorizontalPad = when (widgetSize) {
        WidgetSize.COMPACT -> 10.dp
        WidgetSize.NORMAL -> 14.dp
        WidgetSize.LARGE -> 18.dp
    }
    val pillVerticalPad = when (widgetSize) {
        WidgetSize.COMPACT -> 6.dp
        WidgetSize.NORMAL -> 8.dp
        WidgetSize.LARGE -> 10.dp
    }

    val accentBrush = if (isRecording) {
        Brush.horizontalGradient(listOf(GamingRed.copy(alpha = 0.85f), NeonPurple.copy(alpha = 0.7f)))
    } else {
        Brush.horizontalGradient(listOf(ElectricBlue.copy(alpha = 0.85f), NeonPurple.copy(alpha = 0.7f)))
    }

    val easeOutExpo = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    // Pre-sized transparent container while open so WindowManager never relayouts per-frame during animation
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = if (isWindowExpanded) {
            Modifier
                .width(296.dp)
                .height(116.dp)
                .padding(top = 4.dp)
        } else {
            Modifier.padding(4.dp)
        }
    ) {
        Box(
            modifier = Modifier
                .alpha(opacity)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = if (isRecording) GamingRed else ElectricBlue,
                    spotColor = if (isRecording) GamingRed else ElectricBlue
                )
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF05070D))
                .border(1.2.dp, accentBrush, RoundedCornerShape(28.dp))
        ) {
            AnimatedContent(
                targetState = isExpanded,
                contentAlignment = Alignment.TopCenter,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(durationMillis = 150, delayMillis = 35)) +
                        scaleIn(
                            initialScale = 0.94f,
                            animationSpec = tween(durationMillis = 200, easing = easeOutExpo)
                        ))
                        .togetherWith(
                            fadeOut(animationSpec = tween(durationMillis = 80))
                        )
                        .using(
                            SizeTransform(clip = true) { _, _ ->
                                tween(durationMillis = 200, easing = easeOutExpo)
                            }
                        )
                },
                label = "dynamicIslandMorph"
            ) { expanded ->
                if (!expanded) {
                    // COLLAPSED DYNAMIC ISLAND CAPSULE
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .onSizeChanged { size ->
                                onCollapsedMeasured(size.width)
                            }
                            .padding(horizontal = pillHorizontalPad, vertical = pillVerticalPad)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isRecording) GamingRed.copy(alpha = pulseAlpha * 0.35f)
                                        else ElectricBlue.copy(alpha = 0.25f)
                                    )
                            )
                            Icon(
                                imageVector = when {
                                    isRecording -> Icons.Default.FiberManualRecord
                                    isPaused -> Icons.Default.Pause
                                    else -> Icons.Default.FiberManualRecord
                                },
                                contentDescription = "Recording status",
                                tint = if (isRecording) GamingRed else ElectricBlue,
                                modifier = Modifier.size(10.dp)
                            )
                        }

                        Text(
                            text = when {
                                isRecording -> formattedTimer
                                isPaused -> "PAUSED • $formattedTimer"
                                else -> "STOPPED"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = TextPrimary
                        )

                        if (isReady) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = "Tap to record",
                                tint = ElectricBlue,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.height(14.dp)
                            ) {
                                val heights = if (isRecording) listOf(waveBar1, waveBar2, waveBar3) else listOf(0.3f, 0.3f, 0.3f)
                                heights.forEach { frac ->
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height((14.dp * frac).coerceAtLeast(4.dp))
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (isRecording) ElectricBlue else TextSecondary)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // EXPANDED DYNAMIC ISLAND CONTROLS
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .width(248.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onCollapse
                                )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isRecording) GamingRed.copy(alpha = pulseAlpha) else ElectricBlue
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        isRecording -> "RECME LIVE"
                                        isPaused -> "REC PAUSED"
                                        else -> "STOPPED"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.SansSerif,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = if (isRecording) GamingRed else ElectricBlue
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isReady) "TAP RECORD" else formattedTimer,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = if (isReady) 10.sp else 13.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isReady) TextSecondary else TextPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Collapse Dynamic Island",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isReady) {
                                IslandActionPill(
                                    icon = Icons.Default.FiberManualRecord,
                                    label = "Record",
                                    tint = GamingRed,
                                    onClick = onStartRecording
                                )
                                IslandActionPill(
                                    icon = Icons.Default.Home,
                                    label = "App",
                                    tint = ElectricBlue,
                                    onClick = onOpenApp
                                )
                                IslandActionPill(
                                    icon = Icons.Default.Close,
                                    label = "Hide",
                                    tint = TextSecondary,
                                    onClick = onHide
                                )
                            } else {
                                if (isRecording) {
                                    IslandActionPill(
                                        icon = Icons.Default.Pause,
                                        label = "Pause",
                                        tint = ElectricBlue,
                                        onClick = onPause
                                    )
                                } else {
                                    IslandActionPill(
                                        icon = Icons.Default.PlayArrow,
                                        label = "Resume",
                                        tint = GamingGreen,
                                        onClick = onResume
                                    )
                                }

                                IslandActionPill(
                                    icon = Icons.Default.Stop,
                                    label = "Stop",
                                    tint = GamingRed,
                                    onClick = onStop
                                )

                                IslandActionPill(
                                    icon = Icons.Default.FiberNew,
                                    label = "New",
                                    tint = NeonPurple,
                                    onClick = onNewRecording
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandActionPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(DarkNavySurface)
            .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp
                ),
                color = TextPrimary
            )
        }
    }
}
