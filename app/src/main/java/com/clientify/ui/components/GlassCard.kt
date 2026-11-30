package com.clientify.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.Background
import com.clientify.ui.theme.BackgroundLight
import com.clientify.ui.theme.Border
import com.clientify.ui.theme.BorderLight
import com.clientify.ui.theme.Surface
import com.clientify.ui.theme.SurfaceLight
import com.clientify.ui.theme.TextMuted

/**
 * Clean neutral canvas with an ultra-subtle top ambient falloff.
 * Replaces multi-blob neon mesh gradients to keep forms calm and legible.
 */
@Composable
fun MeshBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val base = if (isDark) Background else BackgroundLight
    val topTint = if (isDark) AccentBlue.copy(alpha = 0.055f) else AccentBlue.copy(alpha = 0.045f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(base)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(topTint, Color.Transparent)
                    )
                )
        )
        content()
    }
}

/**
 * Assembled structural surface card with hairline border and subtle top edge highlight.
 * Single-elevation discipline: max 12% brightness delta over canvas.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "cardScale"
    )
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val surfaceColor = if (isDark) Surface else SurfaceLight
    val borderColor = if (isDark) Border else BorderLight
    val shape = RoundedCornerShape(cornerRadius)

    val cardModifier = modifier
        .scale(scale)
        .clip(shape)
        .background(surfaceColor)
        .drawBehind {
            if (isDark) {
                drawLine(
                    color = Color.White.copy(alpha = 0.06f),
                    start = Offset(24f, 1f),
                    end = Offset(size.width - 24f, 1f),
                    strokeWidth = 1.5f
                )
            }
        }
        .border(width = 1.dp, color = borderColor, shape = shape)

    if (onClick != null) {
        Box(
            modifier = cardModifier
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .padding(contentPadding)
        ) {
            content()
        }
    } else {
        Box(modifier = cardModifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
fun SectionKicker(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            letterSpacing = 0.6.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = TextMuted,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
fun CardDivider(modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.75.dp,
        color = if (isDark) Border else BorderLight
    )
}
