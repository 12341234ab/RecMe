package com.recme.recorder.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.recme.recorder.presentation.theme.CardBorderGradient
import com.recme.recorder.presentation.theme.DarkNavyBorder
import com.recme.recorder.presentation.theme.DarkNavyCard

@Composable
fun GamingCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    backgroundColor: Color = DarkNavyCard,
    borderBrush: Brush? = null,
    borderWidth: Dp = 1.dp,
    glowColor: Color = Color.Unspecified,
    glowElevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    val finalBorderBrush = borderBrush ?: Brush.linearGradient(
        colors = listOf(DarkNavyBorder, DarkNavyBorder)
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = glowElevation,
                shape = shape,
                ambientColor = glowColor,
                spotColor = glowColor
            )
            .clip(shape)
            .background(backgroundColor, shape)
            .border(borderWidth, finalBorderBrush, shape)
            .then(clickableModifier)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun GlowingGamingCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    GamingCard(
        modifier = modifier,
        borderBrush = CardBorderGradient,
        borderWidth = 1.5.dp,
        glowColor = com.recme.recorder.presentation.theme.ElectricBlue,
        glowElevation = 8.dp,
        onClick = onClick,
        content = content
    )
}
