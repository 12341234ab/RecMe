package com.recme.recorder.presentation.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val GamingDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = TextOnAccent,
    primaryContainer = DeepElectricBlue,
    onPrimaryContainer = TextPrimary,
    secondary = NeonPurple,
    onSecondary = TextPrimary,
    secondaryContainer = DeepNeonPurple,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonCyan,
    onTertiary = TextOnAccent,
    background = DarkNavyBase,
    onBackground = TextPrimary,
    surface = DarkNavyCard,
    onSurface = TextPrimary,
    surfaceVariant = DarkNavySurface,
    onSurfaceVariant = TextSecondary,
    outline = DarkNavyBorder,
    outlineVariant = GlassWhite10,
    error = GamingRed,
    onError = TextPrimary
)

// Signature Gaming Gradients
val PrimaryGamingGradient = Brush.horizontalGradient(
    colors = listOf(ElectricBlue, NeonPurple)
)

val GlowGradient = Brush.radialGradient(
    colors = listOf(ElectricBlueGlow, Color.Transparent)
)

val CardBorderGradient = Brush.linearGradient(
    colors = listOf(ElectricBlue, NeonPurple, DarkNavyBorder)
)

val GlassCardGradient = Brush.verticalGradient(
    colors = listOf(DarkNavySurface.copy(alpha = 0.9f), DarkNavyCard.copy(alpha = 0.95f))
)

val RecordingButtonGradient = Brush.linearGradient(
    colors = listOf(ElectricBlue, DeepElectricBlue, NeonPurple)
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun RecMeTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = GamingDarkColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity()
            if (activity != null) {
                val window = activity.window
                window.statusBarColor = DarkNavyBase.toArgb()
                window.navigationBarColor = DarkNavyBase.toArgb()
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GamingTypography,
        content = content
    )
}
