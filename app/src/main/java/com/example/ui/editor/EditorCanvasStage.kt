package com.example.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.StrokePoint
import com.example.model.BrushSubMode
import com.example.model.LayerType
import com.example.model.MobileTool
import com.example.ui.theme.SdsRadius
import com.example.ui.theme.SdsSpace
import com.example.ui.theme.SdsTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.BottomZoneState
import com.example.viewmodel.EditorUiState
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun EditorCanvasStage(
    state: EditorUiState,
    onBrushStrokeCommitted: (List<StrokePoint>) -> Unit,
    onTransformDelta: (dx: Float, dy: Float, scale: Float, rot: Float) -> Unit,
    onTransformEnd: () -> Unit,
    onSampleColor: (nx: Float, ny: Float) -> Unit,
    onCompareHoldChange: (Boolean) -> Unit,
    onToggleSplitWipe: () -> Unit,
    onSplitWipePosition: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SdsTheme.colors
    val density = LocalDensity.current

    var viewZoom by remember { mutableFloatStateOf(1f) }
    var viewPanX by remember { mutableFloatStateOf(0f) }
    var viewPanY by remember { mutableFloatStateOf(0f) }

    val activeStroke = remember { mutableStateListOf<StrokePoint>() }
    val activeTool = (state.bottomZone as? BottomZoneState.ActiveToolStrip)?.tool

    val isBrushMode = !state.isSplitWipeActive && activeTool == MobileTool.BRUSH
    val isEyedropperMode = !state.isSplitWipeActive && activeTool == MobileTool.FILL_PICK
    val isTransformMode = !state.isSplitWipeActive && activeTool == MobileTool.TRANSFORM

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(c.canvasBackdrop),
        contentAlignment = Alignment.Center,
    ) {
        val stageW = with(density) { maxWidth.toPx() }
        val stageH = with(density) { maxHeight.toPx() }
        val pad = with(density) { 16.dp.toPx() }
        val availW = (stageW - pad * 2f).coerceAtLeast(1f)
        val availH = (stageH - pad * 2f).coerceAtLeast(1f)

        val docRatio = state.canvasWidth.toFloat() / state.canvasHeight.coerceAtLeast(1).toFloat()
        val fitW: Float
        val fitH: Float
        if (availW / availH > docRatio) {
            fitH = availH
            fitW = fitH * docRatio
        } else {
            fitW = availW
            fitH = fitW / docRatio
        }

        val frameModifier = Modifier
            .size(
                width = with(density) { fitW.toDp() },
                height = with(density) { fitH.toDp() },
            )
            .graphicsLayer {
                scaleX = viewZoom
                scaleY = viewZoom
                translationX = viewPanX
                translationY = viewPanY
            }
            .then(
                when {
                    state.isSplitWipeActive -> {
                        Modifier.pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                onSplitWipePosition(change.position.x / size.width.coerceAtLeast(1))
                            }
                        }
                    }

                    isBrushMode -> {
                        Modifier.pointerInput(state.brushMode, state.brushSize, state.brushColor) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    activeStroke.clear()
                                    activeStroke.add(
                                        StrokePoint(
                                            (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                        )
                                    )
                                },
                                onDragEnd = {
                                    val copy = activeStroke.toList()
                                    activeStroke.clear()
                                    onBrushStrokeCommitted(copy)
                                },
                                onDragCancel = {
                                    activeStroke.clear()
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    activeStroke.add(
                                        StrokePoint(
                                            (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                        )
                                    )
                                },
                            )
                        }
                    }

                    isEyedropperMode -> {
                        Modifier.pointerInput(state.previewBitmap) {
                            detectTapGestures { pos ->
                                onSampleColor(
                                    (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                    (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                )
                            }
                        }
                    }

                    isTransformMode -> {
                        Modifier
                            .pointerInput(state.selectedLayerId) {
                                detectTransformGestures { _, pan, zoom, rotation ->
                                    val w = size.width.coerceAtLeast(1).toFloat()
                                    val h = size.height.coerceAtLeast(1).toFloat()
                                    onTransformDelta(pan.x / w, pan.y / h, zoom, rotation)
                                }
                            }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                    } while (event.changes.any { it.pressed })
                                    onTransformEnd()
                                }
                            }
                    }

                    else -> {
                        Modifier
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        viewZoom = 1f
                                        viewPanX = 0f
                                        viewPanY = 0f
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextZoom = (viewZoom * zoom).coerceIn(0.85f, 4f)
                                    viewZoom = nextZoom
                                    if (nextZoom > 1.02f) {
                                        viewPanX = (viewPanX + pan.x).coerceIn(-fitW * 0.8f, fitW * 0.8f)
                                        viewPanY = (viewPanY + pan.y).coerceIn(-fitH * 0.8f, fitH * 0.8f)
                                    } else {
                                        viewPanX = 0f
                                        viewPanY = 0f
                                    }
                                }
                            }
                    }
                }
            )

        val previewImg = remember(state.previewBitmap) { state.previewBitmap?.asImageBitmap() }
        val originalImg = remember(state.originalBitmap) { state.originalBitmap?.asImageBitmap() }
        val focusColor = c.studioFocus

        Box(
            modifier = frameModifier
                .border(1.dp, c.borderStrong, RoundedCornerShape(2.dp)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Transparency checkerboard
                val cell = 10.dp.toPx()
                val cols = (size.width / cell).toInt() + 1
                val rows = (size.height / cell).toInt() + 1
                val lightCheck = if (c.isDark) Color(0xFF26262C) else Color(0xFFE5E5EA)
                val darkCheck = if (c.isDark) Color(0xFF1A1A1F) else Color(0xFFC8C8CE)
                for (r in 0 until rows) {
                    for (col in 0 until cols) {
                        drawRect(
                            color = if ((r + col) % 2 == 0) lightCheck else darkCheck,
                            topLeft = Offset(col * cell, r * cell),
                            size = Size(cell, cell),
                        )
                    }
                }

                val dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())

                if (state.isCompareHoldActive && originalImg != null) {
                    drawImage(originalImg, dstOffset = IntOffset.Zero, dstSize = dstSize)
                } else if (state.isSplitWipeActive && originalImg != null && previewImg != null) {
                    val splitX = size.width * state.splitWipePosition
                    // Left = Original
                    clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                        drawImage(originalImg, dstOffset = IntOffset.Zero, dstSize = dstSize)
                    }
                    // Right = Edited
                    clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                        drawImage(previewImg, dstOffset = IntOffset.Zero, dstSize = dstSize)
                    }
                    // Crisp wipe handle line
                    drawLine(
                        color = Color.White,
                        start = Offset(splitX, 0f),
                        end = Offset(splitX, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                    drawCircle(
                        color = focusColor,
                        radius = 12.dp.toPx(),
                        center = Offset(splitX, size.height * 0.5f),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 12.dp.toPx(),
                        center = Offset(splitX, size.height * 0.5f),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                } else if (previewImg != null) {
                    drawImage(previewImg, dstOffset = IntOffset.Zero, dstSize = dstSize)
                }

                // Live 60fps brush stroke preview overlay before committing to versioned PNG
                if (activeStroke.isNotEmpty()) {
                    val p = Path()
                    p.moveTo(activeStroke.first().nx * size.width, activeStroke.first().ny * size.height)
                    for (i in 1 until activeStroke.size) {
                        p.lineTo(activeStroke[i].nx * size.width, activeStroke[i].ny * size.height)
                    }
                    val overlayColor = when (state.brushMode) {
                        BrushSubMode.PAINT -> Color(state.brushColor)
                        BrushSubMode.ERASER -> Color(0xAAFFFFFF)
                        BrushSubMode.MASK_REVEAL -> Color(0xAA14AE5C)
                        BrushSubMode.MASK_HIDE -> Color(0xAAEC221F)
                    }
                    drawPath(
                        path = p,
                        color = overlayColor,
                        style = Stroke(
                            width = (state.brushSize * min(size.width, size.height)).coerceAtLeast(4f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                // Subtle transform guide frame in Transform tool mode
                if (isTransformMode && state.selectedLayer != null && state.selectedLayer!!.type != LayerType.ADJUSTMENT) {
                    val padBox = 6.dp.toPx()
                    drawRect(
                        color = focusColor,
                        topLeft = Offset(padBox, padBox),
                        size = Size(size.width - padBox * 2, size.height - padBox * 2),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    val corners = listOf(
                        Offset(padBox, padBox),
                        Offset(size.width - padBox, padBox),
                        Offset(padBox, size.height - padBox),
                        Offset(size.width - padBox, size.height - padBox),
                    )
                    corners.forEach { pt ->
                        drawCircle(color = Color.White, radius = 5.dp.toPx(), center = pt)
                        drawCircle(color = focusColor, radius = 5.dp.toPx(), center = pt, style = Stroke(2.dp.toPx()))
                    }
                }
            }

            // Original / Edited status micro-pills during compare
            AnimatedVisibility(
                visible = state.isCompareHoldActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(SdsSpace.Space200),
            ) {
                CompareBadge("Original")
            }

            AnimatedVisibility(
                visible = state.isSplitWipeActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(SdsSpace.Space200),
            ) {
                CompareBadge("Before")
            }
            AnimatedVisibility(
                visible = state.isSplitWipeActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(SdsSpace.Space200),
            ) {
                CompareBadge("After")
            }
        }

        // Bottom-right floating Before/After compare pill (appears only when edits exist)
        if (state.hasEdits) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(SdsSpace.Space300)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (state.isSplitWipeActive || state.isCompareHoldActive) c.studioFocus
                        else c.bgDefault.copy(alpha = 0.86f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (state.isSplitWipeActive) Color.White else c.borderStrong,
                        shape = CircleShape,
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onToggleSplitWipe() },
                            onPress = {
                                onCompareHoldChange(true)
                                tryAwaitRelease()
                                onCompareHoldChange(false)
                            },
                        )
                    }
                    .testTag("compare_pill"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Compare,
                    contentDescription = stringResource(R.string.cd_compare),
                    tint = if (state.isSplitWipeActive || state.isCompareHoldActive) Color.White else c.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Zoom badge when zoomed
        if (viewZoom > 1.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = SdsSpace.Space200)
                    .clip(RoundedCornerShape(SdsRadius.RadiusFull))
                    .background(c.bgDefault.copy(alpha = 0.8f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${(viewZoom * 100).roundToInt()}%",
                    style = TabularNumberStyle,
                    color = c.textPrimary,
                )
            }
        }

        // Eyedropper live color loupe
        if (isEyedropperMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(SdsSpace.Space300)
                    .clip(RoundedCornerShape(SdsRadius.RadiusFull))
                    .background(c.bgDefault.copy(alpha = 0.9f))
                    .border(1.dp, c.borderStrong, RoundedCornerShape(SdsRadius.RadiusFull))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(state.brushColor))
                        .border(1.dp, Color.White, CircleShape),
                )
                Text(
                    text = state.pickedColorHex,
                    style = TabularNumberStyle,
                    color = c.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun CompareBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(SdsRadius.RadiusFull))
            .background(Color.Black.copy(alpha = 0.68f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
        )
    }
}
