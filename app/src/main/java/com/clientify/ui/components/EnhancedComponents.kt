package com.clientify.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.AccentPurple
import com.clientify.ui.theme.Error as ErrorColor
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.Warning
import kotlinx.coroutines.delay

@Composable
fun StaggeredItem(
    index: Int,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index * 45L).coerceAtMost(360L))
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
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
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
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerBox(modifier = Modifier.size(44.dp), cornerRadius = 22)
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
            ShimmerBox(modifier = Modifier.width(140.dp).height(24.dp), cornerRadius = 8)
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(ErrorColor.copy(alpha = 0.18f))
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Warning.copy(alpha = 0.14f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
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
            text = "Офлайн-режим · Доступны кэш поиска и база контактов",
            style = MaterialTheme.typography.labelSmall,
            color = Warning,
            fontWeight = FontWeight.Medium
        )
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
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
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
                                AccentBlue.copy(alpha = 0.16f),
                                AccentPurple.copy(alpha = 0.16f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(38.dp)) {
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
                color = TextMuted,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAction()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
