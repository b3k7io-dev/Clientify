package com.clientify.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.AccentPurple
import com.clientify.ui.theme.Error as ErrorColor
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextSecondary
import com.clientify.ui.theme.Warning
import kotlinx.coroutines.delay

@Composable
fun LiquidChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(50)

    val bgBrush = if (selected) {
        Brush.linearGradient(
            listOf(
                AccentBlue.copy(alpha = 0.34f),
                AccentPurple.copy(alpha = 0.28f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                if (isDark) Color(0x16FFFFFF) else Color(0xAAFFFFFF),
                if (isDark) Color(0x0BFFFFFF) else Color(0x88F1F5F9)
            )
        )
    }

    val borderBrush = if (selected) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.55f),
                AccentBlue.copy(alpha = 0.85f),
                AccentPurple.copy(alpha = 0.65f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.22f else 0.8f),
                Color.White.copy(alpha = if (isDark) 0.06f else 0.4f)
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderBrush, shape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) {
                if (isDark) Color.White else AccentBlue
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiquidGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    colors: List<Color> = listOf(AccentBlue, AccentPurple)
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
        label = "btnScale"
    )

    val shape = RoundedCornerShape(16.dp)
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.52f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.30f)
        )
    )

    Box(
        modifier = modifier
            .scale(scale)
            .alpha(if (enabled) 1f else 0.45f)
            .height(52.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = colors,
                    start = Offset(0f, 0f),
                    end = Offset(900f, 180f)
                )
            )
            .border(1.dp, rimBrush, shape)
            .clickable(
                enabled = enabled && !loading,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}

@Composable
fun GlassKpiTile(
    label: String,
    value: String,
    accent: Color = AccentBlue,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = 12.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StaggeredItem(
    index: Int,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index * 45L).coerceAtMost(320L))
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            animationSpec = spring(
                stiffness = Spring.StiffnessLow,
                dampingRatio = Spring.DampingRatioNoBouncy
            )
        ) + slideInVertically(
            initialOffsetY = { it / 3 },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    ) {
        content()
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 12
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )

    val shimmerColors = listOf(
        Color.White.copy(alpha = 0.05f),
        Color.White.copy(alpha = 0.14f),
        Color.White.copy(alpha = 0.05f)
    )

    val brush = Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnim - 300f, 0f),
        end = Offset(translateAnim, 300f)
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(brush)
    )
}

@Composable
fun SearchResultSkeleton() {
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerBox(modifier = Modifier.size(46.dp), cornerRadius = 23)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f).height(16.dp), cornerRadius = 6)
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f).height(12.dp), cornerRadius = 6)
                }
            }
            ShimmerBox(modifier = Modifier.fillMaxWidth().height(12.dp), cornerRadius = 6)
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.85f).height(12.dp), cornerRadius = 6)
            ShimmerBox(modifier = Modifier.width(150.dp).height(26.dp), cornerRadius = 13)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteContainer(
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .background(ErrorColor.copy(alpha = 0.20f))
                    .border(1.dp, ErrorColor.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Удалить",
                        style = MaterialTheme.typography.labelMedium,
                        color = ErrorColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Удалить",
                        tint = ErrorColor
                    )
                }
            }
        }
    ) {
        content()
    }
}

@Composable
fun OfflineStatusBanner(modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        contentPadding = 12.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = null,
                tint = Warning,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Офлайн-режим · Доступны кэш и база контактов",
                style = MaterialTheme.typography.labelSmall,
                color = Warning,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

enum class EmptyIllustrationType {
    SEARCH, HISTORY, CONTACTS, BROADCAST
}

@Composable
fun EmptyStateCard(
    type: EmptyIllustrationType,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                AccentBlue.copy(alpha = 0.22f),
                                AccentPurple.copy(alpha = 0.20f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.45f),
                                AccentPurple.copy(alpha = 0.30f)
                            )
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(36.dp)) {
                    val stroke = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    val w = size.width
                    val h = size.height
                    when (type) {
                        EmptyIllustrationType.SEARCH -> {
                            drawCircle(
                                color = AccentBlue,
                                radius = w * 0.30f,
                                center = Offset(w * 0.42f, h * 0.42f),
                                style = stroke
                            )
                            drawLine(
                                color = AccentPurple,
                                start = Offset(w * 0.64f, h * 0.64f),
                                end = Offset(w * 0.88f, h * 0.88f),
                                strokeWidth = 4.5f,
                                cap = StrokeCap.Round
                            )
                        }
                        EmptyIllustrationType.HISTORY -> {
                            drawCircle(
                                color = AccentBlue,
                                radius = w * 0.36f,
                                center = Offset(w * 0.5f, h * 0.5f),
                                style = stroke
                            )
                            drawLine(
                                color = AccentPurple,
                                start = Offset(w * 0.5f, h * 0.30f),
                                end = Offset(w * 0.5f, h * 0.52f),
                                strokeWidth = 3.5f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = AccentPurple,
                                start = Offset(w * 0.5f, h * 0.52f),
                                end = Offset(w * 0.68f, h * 0.62f),
                                strokeWidth = 3.5f,
                                cap = StrokeCap.Round
                            )
                        }
                        EmptyIllustrationType.CONTACTS -> {
                            drawCircle(
                                color = AccentBlue,
                                radius = w * 0.16f,
                                center = Offset(w * 0.5f, h * 0.34f),
                                style = stroke
                            )
                            drawRoundRect(
                                color = AccentPurple,
                                topLeft = Offset(w * 0.22f, h * 0.58f),
                                size = Size(w * 0.56f, h * 0.26f),
                                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                                style = stroke
                            )
                        }
                        EmptyIllustrationType.BROADCAST -> {
                            val path = Path().apply {
                                moveTo(w * 0.12f, h * 0.48f)
                                lineTo(w * 0.88f, h * 0.16f)
                                lineTo(w * 0.64f, h * 0.86f)
                                lineTo(w * 0.46f, h * 0.56f)
                                close()
                            }
                            drawPath(path = path, color = AccentBlue, style = stroke)
                            drawLine(
                                color = AccentPurple,
                                start = Offset(w * 0.46f, h * 0.56f),
                                end = Offset(w * 0.88f, h * 0.16f),
                                strokeWidth = 3f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                LiquidGradientButton(
                    text = actionLabel,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAction()
                    },
                    modifier = Modifier.fillMaxWidth(0.72f)
                )
            }
        }
    }
}
