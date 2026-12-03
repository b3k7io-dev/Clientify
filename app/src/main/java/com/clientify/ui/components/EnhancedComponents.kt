package com.clientify.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clientify.app.R
import com.clientify.ui.theme.Background
import com.clientify.ui.theme.BackgroundLight
import com.clientify.ui.theme.BorderHighlight
import com.clientify.ui.theme.BorderHighlightLight
import com.clientify.ui.theme.MonoFont
import com.clientify.ui.theme.MonoMetricStyle
import com.clientify.ui.theme.SurfaceActive
import com.clientify.ui.theme.SurfaceActiveLight
import com.clientify.ui.theme.SurfaceElevated
import com.clientify.ui.theme.SurfaceElevatedLight
import com.clientify.ui.theme.SurfaceInput
import com.clientify.ui.theme.SurfaceInputLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextMutedLight
import com.clientify.ui.theme.TextSecondary
import com.clientify.ui.theme.TextSecondaryLight
import kotlinx.coroutines.delay

@Composable
fun UnifiedTopBar(
    title: String,
    scrolled: Boolean,
    modifier: Modifier = Modifier,
    logoActive: Boolean = false,
    logoShimmer: Boolean = false,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgBase = if (isDark) Background else BackgroundLight
    val surfaceTintAlpha by animateFloatAsState(
        targetValue = if (scrolled) 0.90f else 0.72f,
        animationSpec = tween(220),
        label = "topBarAlpha"
    )
    val dividerAlpha by animateFloatAsState(
        targetValue = if (scrolled) (if (isDark) 0.08f else 0.07f) else 0f,
        animationSpec = tween(220),
        label = "topBarDivider"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            bgBase.copy(alpha = surfaceTintAlpha.coerceAtLeast(0.88f)),
                            bgBase.copy(alpha = surfaceTintAlpha)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedClientifyLogo(
                        size = 28.dp,
                        cornerRadius = 8.dp,
                        active = logoActive,
                        shimmerIdle = logoShimmer
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailingContent != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        content = trailingContent
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.75.dp,
            color = (if (isDark) Color.White else Color.Black).copy(alpha = dividerAlpha)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            bgBase.copy(alpha = if (scrolled) 0.45f else 0f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
fun HeaderMetaPill(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val secColor = if (isDark) TextSecondary else TextSecondaryLight
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isDark) SurfaceInput else SurfaceInputLight)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFont,
                fontFeatureSettings = "tnum"
            ),
            color = secColor
        )
    }
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    isMono: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var focused by remember { mutableStateOf(false) }
    val fill = if (isDark) SurfaceInput else SurfaceInputLight
    val primary = MaterialTheme.colorScheme.primary
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> if (isDark) BorderHighlight else BorderHighlightLight
            else -> Color.Transparent
        },
        animationSpec = tween(160),
        label = "inputFocusBorder"
    )
    val shape = RoundedCornerShape(12.dp)

    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (focused) MaterialTheme.colorScheme.onSurface else if (isDark) TextSecondary else TextSecondaryLight,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(shape)
                .background(fill)
                .border(width = if (focused) 1.dp else 0.75.dp, color = borderColor, shape = shape)
                .padding(horizontal = 12.dp, vertical = if (singleLine) 0.dp else 11.dp),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (leadingIcon != null) {
                Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    leadingIcon()
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = if (singleLine) 11.dp else 0.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (isMono) MonoFont else MaterialTheme.typography.bodyMedium.fontFamily,
                            fontFeatureSettings = if (isMono) "tnum" else null
                        ),
                        color = if (isDark) TextMuted else TextMutedLight,
                        maxLines = if (singleLine) 1 else minLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    minLines = minLines,
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    cursorBrush = SolidColor(primary),
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = if (isMono) MonoFont else MaterialTheme.typography.bodyMedium.fontFamily,
                        fontFeatureSettings = if (isMono) "tnum" else null,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                )
            }
            if (trailingIcon != null) {
                trailingIcon()
            }
        }
    }
}

@Composable
fun <T> SegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    isMonoNumbers: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val trackColor = if (isDark) SurfaceInput else SurfaceInputLight
    val activeBg = if (isDark) SurfaceActive else Color.White
    val activeEdge = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val selectedIdx = options.indexOfFirst { it.first == selected }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(trackColor)
            .padding(3.dp)
    ) {
        val segWidth = if (options.isNotEmpty()) maxWidth / options.size else maxWidth
        if (selectedIdx >= 0) {
            val thumbOffset by animateDpAsState(
                targetValue = segWidth * selectedIdx,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = 430f
                ),
                label = "segThumbOffset"
            )
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(segWidth)
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(activeBg)
                    .border(0.75.dp, activeEdge, RoundedCornerShape(8.dp))
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (value, label) ->
                val active = value == selected
                val segInteraction = remember { MutableInteractionSource() }
                val segPressed by segInteraction.collectIsPressedAsState()
                val segScale by animateFloatAsState(
                    targetValue = if (segPressed) 0.95f else 1f,
                    animationSpec = spring(dampingRatio = 0.75f, stiffness = 500f),
                    label = "segPressScale"
                )
                val textColor by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.onSurface else if (isDark) TextSecondary else TextSecondaryLight,
                    animationSpec = tween(180),
                    label = "segTextColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .scale(segScale)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = segInteraction,
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(value)
                        }
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = if (isMonoNumbers) MonoFont else MaterialTheme.typography.labelMedium.fontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun KpiBentoBar(
    items: List<Triple<String, String, Color>>,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.06f)
    GlassCard(modifier = modifier.fillMaxWidth(), cornerRadius = 14.dp, contentPadding = 0.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, (label, value, color) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = value,
                        style = MonoMetricStyle,
                        color = color,
                        maxLines = 1
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) TextMuted else TextMutedLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (idx < items.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(0.75.dp)
                            .fillMaxHeight()
                            .background(dividerColor)
                    )
                }
            }
        }
    }
}

@Composable
fun StaggeredItem(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(8) * 32).toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(animationSpec = tween(250, easing = FastOutSlowInEasing)) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = 380f
                ),
                initialOffsetY = { it / 5 }
            )
    ) {
        content()
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val base = if (isDark) SurfaceInput else SurfaceInputLight
    val highlight = if (isDark) SurfaceElevated else SurfaceElevatedLight
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translateAnim - 320f, 0f),
        end = Offset(translateAnim, 200f)
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}

@Composable
fun SearchResultSkeleton(modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerBox(modifier = Modifier.size(44.dp), cornerRadius = 22.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.62f).height(15.dp))
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.40f).height(11.dp))
                }
            }
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f).height(28.dp), cornerRadius = 8.dp)
        }
    }
}

@Composable
fun LiquidGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    colors: List<Color> = emptyList()
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 500f),
        label = "btnScale"
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "btnAlpha"
    )
    val bgColor = when {
        colors.isNotEmpty() -> colors.first()
        else -> MaterialTheme.colorScheme.primary
    }
    val fgColor = when {
        colors.isNotEmpty() && colors.first().luminance() > 0.5f -> Color(0xFF09090B)
        colors.isNotEmpty() -> Color(0xFFFAFAFC)
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .scale(scale)
            .heightIn(min = 46.dp)
            .clip(shape)
            .alpha(if (enabled) pressAlpha else 0.38f)
            .background(bgColor)
            .border(
                width = if (colors.isNotEmpty()) 0.75.dp else 0.dp,
                color = if (colors.isNotEmpty()) (if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)) else Color.Transparent,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled && !loading,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = fgColor
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = fgColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 500f),
        label = "secScale"
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "secAlpha"
    )
    val bg = if (isDark) SurfaceElevated else SurfaceElevatedLight
    val fg = tint ?: MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .scale(scale)
            .heightIn(min = 44.dp)
            .clip(shape)
            .alpha(if (enabled) pressAlpha else 0.42f)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiquidChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 500f),
        label = "chipScale"
    )
    val bg by animateColorAsState(
        targetValue = when {
            selected -> if (isDark) SurfaceActive else SurfaceActiveLight
            isDark -> SurfaceInput
            else -> SurfaceInputLight
        },
        animationSpec = tween(180),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
            else -> Color.Transparent
        },
        animationSpec = tween(180),
        label = "chipBorder"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else if (isDark) TextSecondary else TextSecondaryLight,
        animationSpec = tween(180),
        label = "chipFg"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(0.75.dp, borderColor, RoundedCornerShape(9.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteContainer(
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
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
        backgroundContent = {
            val fg = if (isDark) Color.White else Color.Black
            val bg = if (isDark) SurfaceElevated else SurfaceElevatedLight
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Удалить",
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Удалить",
                        tint = fg,
                        modifier = Modifier.size(17.dp)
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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fg = if (isDark) TextSecondary else TextSecondaryLight
    TonalInset(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 10.dp,
        contentPadding = 10.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Нет подключения",
                style = MaterialTheme.typography.labelSmall,
                color = fg,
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
    subtitle: String = "",
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val mono = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (type == EmptyIllustrationType.SEARCH) {
            AnimatedClientifyLogo(
                size = 50.dp,
                cornerRadius = 14.dp,
                shimmerIdle = true
            )
        } else {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(if (isDark) SurfaceInput else SurfaceInputLight),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    val stroke = Stroke(width = 2.8f, cap = StrokeCap.Round)
                    val w = size.width
                    val h = size.height
                    when (type) {
                        EmptyIllustrationType.SEARCH -> Unit
                        EmptyIllustrationType.HISTORY -> {
                            drawCircle(
                                color = mono,
                                radius = w * 0.36f,
                                center = Offset(w * 0.5f, h * 0.5f),
                                style = stroke
                            )
                            drawLine(
                                color = mono,
                                start = Offset(w * 0.5f, h * 0.30f),
                                end = Offset(w * 0.5f, h * 0.52f),
                                strokeWidth = 2.6f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = mono,
                                start = Offset(w * 0.5f, h * 0.52f),
                                end = Offset(w * 0.68f, h * 0.62f),
                                strokeWidth = 2.6f,
                                cap = StrokeCap.Round
                            )
                        }
                        EmptyIllustrationType.CONTACTS -> {
                            drawCircle(
                                color = mono,
                                radius = w * 0.16f,
                                center = Offset(w * 0.5f, h * 0.34f),
                                style = stroke
                            )
                            drawRoundRect(
                                color = mono,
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
                            drawPath(path = path, color = mono, style = stroke)
                            drawLine(
                                color = mono,
                                start = Offset(w * 0.46f, h * 0.56f),
                                end = Offset(w * 0.88f, h * 0.16f),
                                strokeWidth = 2.4f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            textAlign = TextAlign.Center
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isDark) TextMuted else TextMutedLight,
                textAlign = TextAlign.Center
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            LiquidGradientButton(
                text = actionLabel,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAction()
                },
                modifier = Modifier.fillMaxWidth(0.58f)
            )
        }
    }
}

@Composable
fun AnimatedClientifyLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = 10.dp,
    active: Boolean = false,
    shimmerIdle: Boolean = false
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val entryScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.80f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "logoEntryScale"
    )
    val runAnim = active || shimmerIdle
    val infiniteTransition = rememberInfiniteTransition(label = "logoMotion")
    val animPulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logoPulse"
    )
    val animRingAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logoRingAlpha"
    )
    val animSweep by infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logoSweep"
    )

    val pulseScale = if (active) animPulse else 1f
    val monoPrimary = if (isDark) Color.White else Color(0xFF18181B)
    val borderColor = when {
        active -> monoPrimary.copy(alpha = animRingAlpha.coerceIn(0.25f, 0.85f))
        shimmerIdle -> if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.10f)
        else -> if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .scale(entryScale * pulseScale)
            .clip(shape)
            .background(Color(0xFF0A0A0C))
            .border(if (active) 1.25.dp else 0.75.dp, borderColor, shape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_clientify_logo),
            contentDescription = "Clientify",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        if (runAnim && animSweep >= -0.5f && animSweep <= 1.5f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = this.size.width * animSweep
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (active) 0.24f else 0.12f),
                            Color.Transparent
                        ),
                        start = Offset(x - this.size.width * 0.45f, 0f),
                        end = Offset(x + this.size.width * 0.45f, this.size.height)
                    )
                )
            }
        }
    }
}
