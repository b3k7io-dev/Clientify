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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clientify.ui.theme.Background
import com.clientify.ui.theme.BackgroundLight
import com.clientify.ui.theme.Surface
import com.clientify.ui.theme.SurfaceInput
import com.clientify.ui.theme.SurfaceInputLight
import com.clientify.ui.theme.SurfaceLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextMutedLight

@Composable
fun MeshBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val base = if (isDark) Background else BackgroundLight
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(base)
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    contentPadding: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
        label = "cardScale"
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "cardAlpha"
    )
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val surfaceColor = if (isDark) Surface else SurfaceLight
    val subtleBorder = if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.05f)
    val shape = RoundedCornerShape(cornerRadius)

    val cardModifier = modifier
        .scale(scale)
        .alpha(pressAlpha)
        .clip(shape)
        .background(surfaceColor)
        .drawBehind {
            if (isDark) {
                drawLine(
                    color = Color.White.copy(alpha = 0.045f),
                    start = Offset(24f, 1f),
                    end = Offset(size.width - 24f, 1f),
                    strokeWidth = 1f
                )
            }
        }
        .border(width = 0.75.dp, color = subtleBorder, shape = shape)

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
fun TonalInset(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    contentPadding: Dp = 12.dp,
    content: @Composable () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val insetColor = if (isDark) SurfaceInput else SurfaceInputLight
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(insetColor)
            .padding(contentPadding)
    ) {
        content()
    }
}

@Composable
fun SectionKicker(
    text: String,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.5.sp,
            letterSpacing = 0.9.sp,
            fontWeight = FontWeight.Medium
        ),
        color = if (isDark) TextMuted else TextMutedLight,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
fun CardDivider(modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.75.dp,
        color = if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.055f)
    )
}
