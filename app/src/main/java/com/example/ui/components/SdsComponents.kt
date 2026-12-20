package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SdsRadius
import com.example.ui.theme.SdsSpace
import com.example.ui.theme.SdsTheme
import com.example.ui.theme.TabularNumberStyle
import kotlin.math.roundToInt

enum class SdsButtonVariant {
    Primary,
    Neutral,
    Subtle,
    Danger,
    Focus,
}

@Composable
fun SdsButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: SdsButtonVariant = SdsButtonVariant.Primary,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val c = SdsTheme.colors
    val container = when (variant) {
        SdsButtonVariant.Primary -> c.brandDefault
        SdsButtonVariant.Neutral -> c.bgTertiary
        SdsButtonVariant.Subtle -> Color.Transparent
        SdsButtonVariant.Danger -> c.danger
        SdsButtonVariant.Focus -> c.studioFocus
    }
    val content = when (variant) {
        SdsButtonVariant.Primary -> c.onBrand
        SdsButtonVariant.Neutral -> c.textPrimary
        SdsButtonVariant.Subtle -> c.textPrimary
        SdsButtonVariant.Danger -> c.onDanger
        SdsButtonVariant.Focus -> c.onStudioFocus
    }
    val border = if (variant == SdsButtonVariant.Neutral) {
        BorderStroke(1.dp, c.borderDefault)
    } else null

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(SdsRadius.Radius200),
        border = border,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = c.bgTertiary.copy(alpha = 0.55f),
            disabledContentColor = c.textTertiary,
        ),
        contentPadding = if (compact) {
            PaddingValues(horizontal = SdsSpace.Space300, vertical = SdsSpace.Space200)
        } else {
            PaddingValues(horizontal = SdsSpace.Space400, vertical = SdsSpace.Space300)
        },
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(SdsSpace.Space200))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SdsIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    tint: Color? = null,
) {
    val c = SdsTheme.colors
    val iconColor = when {
        !enabled -> c.textTertiary
        tint != null -> tint
        active -> c.studioFocus
        else -> c.textPrimary
    }
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(48.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(SdsRadius.Radius200))
                .background(if (active) c.studioFocus.copy(alpha = 0.16f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun SdsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val c = SdsTheme.colors
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(SdsRadius.RadiusFull))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(SdsRadius.RadiusFull))
                .background(if (selected) c.studioFocus.copy(alpha = 0.18f) else c.bgTertiary)
                .border(
                    width = 1.dp,
                    color = if (selected) c.studioFocus else c.borderDefault,
                    shape = RoundedCornerShape(SdsRadius.RadiusFull),
                )
                .padding(horizontal = SdsSpace.Space300, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) c.studioFocus else c.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(SdsSpace.Space100))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) c.textPrimary else c.textSecondary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun SdsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = SdsTheme.colors
    val shape = RoundedCornerShape(SdsRadius.Radius400)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = c.bgSecondary,
        border = BorderStroke(1.dp, c.borderDefault),
    ) {
        Box(content = content)
    }
}

@Composable
fun <T> SdsSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SdsTheme.colors
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(SdsRadius.Radius200))
            .background(c.bgSecondary)
            .border(1.dp, c.borderDefault, RoundedCornerShape(SdsRadius.Radius200))
            .padding(4.dp),
    ) {
        val segWidth = maxWidth / options.size.coerceAtLeast(1)
        val indicatorOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "segmentIndicator",
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(SdsRadius.Radius100))
                .background(c.bgTertiary)
                .border(1.dp, c.borderStrong, RoundedCornerShape(SdsRadius.Radius100)),
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEach { (value, title) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(SdsRadius.Radius100))
                        .clickable { onSelect(value) }
                        .testTag("segment_${title.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) c.textPrimary else c.textSecondary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Figma SDS tactile slider with:
 * - Floating value pill above the thumb while dragging (never obscured by finger)
 * - Double-tap to reset to defaultValue
 * - onDragStateChange hook for fading anchored sheets to 18% opacity during live adjustment
 */
@Composable
fun SdsSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    defaultValue: Float = (valueRange.start + valueRange.endInclusive) / 2f,
    valueFormatter: (Float) -> String = { "${it.roundToInt()}" },
    onDragStateChange: (Boolean) -> Unit = {},
) {
    val c = SdsTheme.colors
    var isDragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val density = LocalDensity.current

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val defaultFraction = ((defaultValue - valueRange.start) / span).coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isDragging) c.textPrimary else c.textSecondary,
            )
            Text(
                text = valueFormatter(value),
                style = TabularNumberStyle,
                color = if (isDragging) c.studioFocus else c.textPrimary,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(valueRange, defaultValue) {
                    detectTapGestures(
                        onDoubleTap = {
                            onValueChange(defaultValue)
                            onValueChangeFinished()
                        },
                        onTap = { pos ->
                            val newFrac = (pos.x / trackWidthPx).coerceIn(0f, 1f)
                            onValueChange(valueRange.start + newFrac * span)
                            onValueChangeFinished()
                        },
                    )
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures(
                        onDragStart = { pos ->
                            isDragging = true
                            onDragStateChange(true)
                            val newFrac = (pos.x / trackWidthPx).coerceIn(0f, 1f)
                            onValueChange(valueRange.start + newFrac * span)
                        },
                        onDragEnd = {
                            isDragging = false
                            onDragStateChange(false)
                            onValueChangeFinished()
                        },
                        onDragCancel = {
                            isDragging = false
                            onDragStateChange(false)
                            onValueChangeFinished()
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val newFrac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                            onValueChange(valueRange.start + newFrac * span)
                        },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val thumbRadiusPx = with(density) { 10.dp.toPx() }
            val usablePx = (trackWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
            val thumbCenterX = thumbRadiusPx + fraction * usablePx

            // Background track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(c.borderStrong),
            )

            // Active fill from default origin (bipolar aware)
            val startPx = thumbRadiusPx + minOf(fraction, defaultFraction) * usablePx
            val endPx = thumbRadiusPx + maxOf(fraction, defaultFraction) * usablePx
            Box(
                modifier = Modifier
                    .offset { IntOffset(startPx.roundToInt(), 0) }
                    .width(with(density) { (endPx - startPx).coerceAtLeast(0f).toDp() })
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(c.studioFocus),
            )

            // Thumb
            val thumbSize = if (isDragging) 22.dp else 18.dp
            val thumbSizePx = with(density) { thumbSize.toPx() }
            Box(
                modifier = Modifier
                    .offset { IntOffset((thumbCenterX - thumbSizePx / 2f).roundToInt(), 0) }
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(if (isDragging) c.studioFocus else c.textPrimary)
                    .border(2.dp, c.bgDefault, CircleShape),
            )

            // Floating value pill above thumb during drag
            androidx.compose.animation.AnimatedVisibility(
                visible = isDragging,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (thumbCenterX - with(density) { 28.dp.toPx() })
                                .coerceIn(0f, (trackWidthPx - with(density) { 56.dp.toPx() }).coerceAtLeast(0f))
                                .roundToInt(),
                            with(density) { (-34).dp.roundToPx() },
                        )
                    },
            ) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .clip(RoundedCornerShape(SdsRadius.RadiusFull))
                        .background(c.bgDefault)
                        .border(1.dp, c.studioFocus, RoundedCornerShape(SdsRadius.RadiusFull))
                        .padding(vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = valueFormatter(value),
                        style = TabularNumberStyle,
                        color = c.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Single-detent anchored sheet that automatically fades to 18% opacity while dragging a slider.
 */
@Composable
fun SdsAnchoredSheet(
    isSliderDragging: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = SdsTheme.colors
    val sheetAlpha by animateFloatAsState(
        targetValue = if (isSliderDragging) 0.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "sheetFadeOnDrag",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(sheetAlpha),
        shape = RoundedCornerShape(topStart = SdsRadius.Radius400, topEnd = SdsRadius.Radius400),
        color = c.bgTertiary,
        border = BorderStroke(1.dp, c.borderDefault),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SdsSpace.Space300, vertical = SdsSpace.Space200),
            content = content,
        )
    }
}
