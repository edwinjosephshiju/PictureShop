package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShapeLine
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.EditorCommand
import com.example.engine.HistogramData
import com.example.model.CurveChannel
import com.example.model.FilterKind
import com.example.model.LayerBlendMode
import com.example.model.LayerModel
import com.example.model.LayerType
import com.example.model.MaskShape
import com.example.ui.components.SdsAnchoredSheet
import com.example.ui.components.SdsButton
import com.example.ui.components.SdsButtonVariant
import com.example.ui.components.SdsChip
import com.example.ui.components.SdsIconButton
import com.example.ui.components.SdsSegmentedControl
import com.example.ui.components.SdsSlider
import com.example.ui.theme.SdsRadius
import com.example.ui.theme.SdsSpace
import com.example.ui.theme.SdsTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.AdjustSubTab
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.EditorViewModel
import kotlin.math.roundToInt

@Composable
fun LayersSheet(
    state: EditorUiState,
    maxHeight: Dp,
    viewModel: EditorViewModel,
    onClose: () -> Unit,
) {
    val c = SdsTheme.colors
    val active = state.selectedLayer
    var blendMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }

    SdsAnchoredSheet(
        isSliderDragging = state.isSliderDragging,
        modifier = Modifier.heightIn(max = maxHeight),
    ) {
        // Sheet Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Layers", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SdsChip(
                    label = "+ Adj",
                    selected = false,
                    onClick = { viewModel.dispatch(EditorCommand.AddLayer(LayerType.ADJUSTMENT)) },
                )
                SdsChip(
                    label = "+ Shape",
                    selected = false,
                    onClick = { viewModel.dispatch(EditorCommand.AddLayer(LayerType.SHAPE)) },
                )
                SdsChip(
                    label = "+ Text",
                    selected = false,
                    onClick = { viewModel.dispatch(EditorCommand.AddLayer(LayerType.TEXT)) },
                )
                SdsIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close layers",
                    onClick = onClose,
                )
            }
        }

        // Pinned Active Layer Action Bar
        if (active != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SdsSpace.Space200),
            ) {
                // Blend mode pill
                Box {
                    SdsChip(
                        label = active.blendMode.displayName,
                        selected = active.blendMode != LayerBlendMode.NORMAL,
                        onClick = { blendMenuOpen = true },
                        modifier = Modifier.testTag("blend_mode_picker"),
                    )
                    DropdownMenu(
                        expanded = blendMenuOpen,
                        onDismissRequest = { blendMenuOpen = false },
                        modifier = Modifier.background(c.bgTertiary),
                    ) {
                        LayerBlendMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        mode.displayName,
                                        color = if (active.blendMode == mode) c.studioFocus else c.textPrimary,
                                        fontWeight = if (active.blendMode == mode) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    blendMenuOpen = false
                                    viewModel.dispatch(EditorCommand.SetBlendMode(mode))
                                },
                            )
                        }
                    }
                }

                // Quick mask toggle
                SdsChip(
                    label = if (active.maskEnabled) "Mask On" else "Mask",
                    selected = active.maskEnabled,
                    leadingIcon = Icons.Default.FilterBAndW,
                    onClick = {
                        if (active.maskEnabled) viewModel.dispatch(EditorCommand.ClearMask)
                        else viewModel.dispatch(EditorCommand.SetMaskShape(MaskShape.ELLIPSE))
                    },
                )

                Spacer(Modifier.weight(1f))

                // Overflow actions: Lock, Clip, Duplicate, Merge Down, Flatten, Delete
                Box {
                    SdsIconButton(
                        icon = Icons.Default.MoreVert,
                        contentDescription = "Layer options",
                        onClick = { moreMenuOpen = true },
                    )
                    DropdownMenu(
                        expanded = moreMenuOpen,
                        onDismissRequest = { moreMenuOpen = false },
                        modifier = Modifier.background(c.bgTertiary),
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (active.isLocked) "Unlock Layer" else "Lock Layer", color = c.textPrimary) },
                            leadingIcon = { Icon(if (active.isLocked) Icons.Default.LockOpen else Icons.Default.Lock, null, tint = c.textSecondary) },
                            onClick = { moreMenuOpen = false; viewModel.dispatch(EditorCommand.ToggleLock(active.id)) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (active.isClipped) "Release Clip" else "Clip to Below", color = c.textPrimary) },
                            onClick = { moreMenuOpen = false; viewModel.dispatch(EditorCommand.ToggleClip(active.id)) },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate", color = c.textPrimary) },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = c.textSecondary) },
                            onClick = { moreMenuOpen = false; viewModel.dispatch(EditorCommand.DuplicateLayer(active.id)) },
                        )
                        DropdownMenuItem(
                            text = { Text("Move Up", color = c.textPrimary) },
                            leadingIcon = { Icon(Icons.Default.ArrowUpward, null, tint = c.textSecondary) },
                            onClick = { moreMenuOpen = false; viewModel.dispatch(EditorCommand.MoveLayer(active.id, 1)) },
                        )
                        DropdownMenuItem(
                            text = { Text("Move Down", color = c.textPrimary) },
                            leadingIcon = { Icon(Icons.Default.ArrowDownward, null, tint = c.textSecondary) },
                            onClick = { moreMenuOpen = false; viewModel.dispatch(EditorCommand.MoveLayer(active.id, -1)) },
                        )
                        DropdownMenuItem(
                            text = { Text("Merge Down", color = c.textPrimary) },
                            onClick = { moreMenuOpen = false; viewModel.dispatch(EditorCommand.MergeDown(active.id)) },
                        )
                        DropdownMenuItem(
                            text = { Text("Flatten All", color = c.textPrimary) },
                            onClick = { moreMenuOpen = false; viewModel.dispatch(EditorCommand.FlattenImage) },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Layer", color = c.danger) },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = c.danger) },
                            onClick = { moreMenuOpen = false; viewModel.dispatch(EditorCommand.DeleteLayer(active.id)) },
                        )
                    }
                }
            }

            SdsSlider(
                label = "Opacity",
                value = active.opacity * 100f,
                valueRange = 0f..100f,
                defaultValue = 100f,
                valueFormatter = { "${it.roundToInt()}%" },
                onValueChange = { viewModel.dispatch(EditorCommand.SetOpacity(it / 100f, commit = false)) },
                onValueChangeFinished = { viewModel.dispatch(EditorCommand.SetOpacity(active.opacity, commit = true)) },
                onDragStateChange = viewModel::setSliderDragging,
            )
            HorizontalDivider(color = c.borderDefault)
        }

        // Layer stack list (topmost layer first like PhotoCraft/Photoshop)
        val displayLayers = state.layers.sortedByDescending { it.orderIndex }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(displayLayers, key = { it.id }) { layer ->
                LayerRow(
                    layer = layer,
                    selected = layer.id == state.selectedLayer?.id,
                    onSelect = { viewModel.dispatch(EditorCommand.SelectLayer(layer.id)) },
                    onToggleVisibility = { viewModel.dispatch(EditorCommand.ToggleVisibility(layer.id)) },
                )
            }
        }
    }
}

@Composable
private fun LayerRow(
    layer: LayerModel,
    selected: Boolean,
    onSelect: () -> Unit,
    onToggleVisibility: () -> Unit,
) {
    val c = SdsTheme.colors
    val icon = when (layer.type) {
        LayerType.IMAGE -> Icons.Default.Image
        LayerType.PAINT -> Icons.Default.Brush
        LayerType.SHAPE -> Icons.Default.ShapeLine
        LayerType.TEXT -> Icons.Default.TextFields
        LayerType.ADJUSTMENT -> Icons.Default.Tune
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SdsRadius.Radius200))
            .background(if (selected) c.studioFocus.copy(alpha = 0.16f) else c.bgSecondary)
            .border(
                width = 1.dp,
                color = if (selected) c.studioFocus else c.borderDefault,
                shape = RoundedCornerShape(SdsRadius.Radius200),
            )
            .clickable(onClick = onSelect)
            .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = null,
            tint = c.textTertiary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(SdsRadius.Radius100))
                .background(c.bgDefault)
                .border(1.dp, c.borderStrong, RoundedCornerShape(SdsRadius.Radius100)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = layer.type.displayName,
                tint = if (layer.type == LayerType.ADJUSTMENT) c.studioFocus else c.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (layer.isClipped) {
                    Text("↳", color = c.studioFocus, style = MaterialTheme.typography.labelMedium)
                }
                Text(
                    text = layer.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (layer.isVisible) c.textPrimary else c.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = buildString {
                    append(layer.blendMode.displayName)
                    append(" · ${(layer.opacity * 100).roundToInt()}%")
                    if (layer.maskEnabled) append(" · Mask")
                    if (layer.isLocked) append(" · Locked")
                },
                style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                color = c.textSecondary,
                maxLines = 1,
            )
        }
        SdsIconButton(
            icon = if (layer.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
            contentDescription = "Toggle visibility",
            tint = if (layer.isVisible) c.textPrimary else c.textTertiary,
            onClick = onToggleVisibility,
        )
    }
}

@Composable
fun AdjustSheet(
    state: EditorUiState,
    maxHeight: Dp,
    viewModel: EditorViewModel,
    onClose: () -> Unit,
) {
    val c = SdsTheme.colors
    val adj = state.selectedLayer?.params?.adjustment ?: com.example.model.AdjustmentParams()

    SdsAnchoredSheet(
        isSliderDragging = state.isSliderDragging,
        modifier = Modifier.heightIn(max = maxHeight),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Adjust", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SdsIconButton(
                    icon = Icons.Default.AutoAwesome,
                    contentDescription = "Auto enhance",
                    onClick = { viewModel.dispatch(EditorCommand.AutoEnhance) },
                )
                SdsIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Reset adjustments",
                    onClick = { viewModel.dispatch(EditorCommand.ResetAdjustments) },
                )
                SdsIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close adjust",
                    onClick = onClose,
                )
            }
        }

        SdsSegmentedControl(
            options = AdjustSubTab.entries.map { it to it.label },
            selected = state.adjustSubTab,
            onSelect = viewModel::setAdjustSubTab,
        )
        Spacer(Modifier.height(SdsSpace.Space200))

        when (state.adjustSubTab) {
            AdjustSubTab.LIGHT -> {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    RgbHistogramView(
                        histogram = state.histogram,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    )
                    Spacer(Modifier.height(SdsSpace.Space200))
                    SdsSlider("Exposure", adj.exposure, -100f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(exposure = v) } }, { viewModel.commitAdjustmentChange("Exposure") }, defaultValue = 0f, onDragStateChange = viewModel::setSliderDragging)
                    SdsSlider("Contrast", adj.contrast, -100f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(contrast = v) } }, { viewModel.commitAdjustmentChange("Contrast") }, defaultValue = 0f, onDragStateChange = viewModel::setSliderDragging)
                    SdsSlider("Highlights", adj.highlights, -100f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(highlights = v) } }, { viewModel.commitAdjustmentChange("Highlights") }, defaultValue = 0f, onDragStateChange = viewModel::setSliderDragging)
                    SdsSlider("Shadows", adj.shadows, -100f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(shadows = v) } }, { viewModel.commitAdjustmentChange("Shadows") }, defaultValue = 0f, onDragStateChange = viewModel::setSliderDragging)
                    SdsSlider("Levels Black", adj.levelsBlack, 0f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(levelsBlack = v) } }, { viewModel.commitAdjustmentChange("Levels Black") }, defaultValue = 0f, onDragStateChange = viewModel::setSliderDragging)
                    SdsSlider("Levels White", adj.levelsWhite, 0f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(levelsWhite = v) } }, { viewModel.commitAdjustmentChange("Levels White") }, defaultValue = 100f, onDragStateChange = viewModel::setSliderDragging)
                }
            }

            AdjustSubTab.COLOR -> {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SdsSlider("Vibrance", adj.vibrance, -100f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(vibrance = v) } }, { viewModel.commitAdjustmentChange("Vibrance") }, defaultValue = 0f, onDragStateChange = viewModel::setSliderDragging)
                    SdsSlider("Saturation", adj.saturation, -100f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(saturation = v) } }, { viewModel.commitAdjustmentChange("Saturation") }, defaultValue = 0f, onDragStateChange = viewModel::setSliderDragging)
                    SdsSlider("Hue", adj.hue, -180f..180f, { v -> viewModel.updateAdjustmentLive { it.copy(hue = v) } }, { viewModel.commitAdjustmentChange("Hue") }, defaultValue = 0f, valueFormatter = { "${it.roundToInt()}°" }, onDragStateChange = viewModel::setSliderDragging)
                    SdsSlider("Temperature", adj.temperature, -100f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(temperature = v) } }, { viewModel.commitAdjustmentChange("Temperature") }, defaultValue = 0f, onDragStateChange = viewModel::setSliderDragging)
                    SdsSlider("Tint", adj.tint, -100f..100f, { v -> viewModel.updateAdjustmentLive { it.copy(tint = v) } }, { viewModel.commitAdjustmentChange("Tint") }, defaultValue = 0f, onDragStateChange = viewModel::setSliderDragging)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Black & White", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        Switch(
                            checked = adj.blackAndWhite,
                            onCheckedChange = { checked ->
                                viewModel.updateAdjustmentLive { it.copy(blackAndWhite = checked) }
                                viewModel.commitAdjustmentChange("Black & White")
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.studioFocus),
                        )
                    }
                }
            }

            AdjustSubTab.CURVES -> {
                val activeCurve = adj.curveFor(state.activeCurveChannel)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CurveChannel.entries.forEach { ch ->
                            SdsChip(
                                label = ch.displayName,
                                selected = state.activeCurveChannel == ch,
                                onClick = { viewModel.setCurveChannel(ch) },
                            )
                        }
                    }
                    SdsButton(
                        label = "Reset",
                        variant = SdsButtonVariant.Subtle,
                        compact = true,
                        onClick = {
                            viewModel.updateAdjustmentLive {
                                it.withCurve(state.activeCurveChannel, com.example.model.AdjustmentParams.DEFAULT_CURVE)
                            }
                            viewModel.commitAdjustmentChange("Reset Curve")
                        },
                    )
                }
                Spacer(Modifier.height(SdsSpace.Space100))
                ToneCurvePad(
                    points = activeCurve,
                    channel = state.activeCurveChannel,
                    onDragStateChange = viewModel::setSliderDragging,
                    onPointsChange = { pts ->
                        viewModel.updateAdjustmentLive { it.withCurve(state.activeCurveChannel, pts) }
                    },
                    onCommit = { viewModel.commitAdjustmentChange("Tone Curve (${state.activeCurveChannel.displayName})") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                )
            }
        }
    }
}

@Composable
private fun RgbHistogramView(histogram: HistogramData, modifier: Modifier = Modifier) {
    val c = SdsTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(SdsRadius.Radius200))
            .background(c.bgDefault)
            .border(1.dp, c.borderDefault, RoundedCornerShape(SdsRadius.Radius200))
            .padding(4.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(48.dp)) {
            fun drawChannel(values: FloatArray, color: Color) {
                val p = Path()
                p.moveTo(0f, size.height)
                val stepX = size.width / (values.size - 1).coerceAtLeast(1)
                values.forEachIndexed { idx, v ->
                    p.lineTo(idx * stepX, size.height * (1f - v.coerceIn(0f, 1f)))
                }
                p.lineTo(size.width, size.height)
                p.close()
                drawPath(p, color = color.copy(alpha = 0.34f))
                drawPath(p, color = color.copy(alpha = 0.85f), style = Stroke(width = 1.2.dp.toPx()))
            }
            drawChannel(histogram.red, Color(0xFFEF4444))
            drawChannel(histogram.green, Color(0xFF22C55E))
            drawChannel(histogram.blue, Color(0xFF3B82F6))
        }
    }
}

@Composable
private fun ToneCurvePad(
    points: List<Float>,
    channel: CurveChannel,
    onDragStateChange: (Boolean) -> Unit,
    onPointsChange: (List<Float>) -> Unit,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SdsTheme.colors
    val lineColor = when (channel) {
        CurveChannel.RGB -> c.textPrimary
        CurveChannel.RED -> Color(0xFFEF4444)
        CurveChannel.GREEN -> Color(0xFF22C55E)
        CurveChannel.BLUE -> Color(0xFF3B82F6)
    }
    var draggedIndex by remember { mutableStateOf<Int?>(null) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(SdsRadius.Radius200))
            .background(c.bgDefault)
            .border(1.dp, c.borderDefault, RoundedCornerShape(SdsRadius.Radius200))
            .pointerInput(points) {
                detectDragGestures(
                    onDragStart = { pos ->
                        val nx = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        draggedIndex = (nx * 4f).roundToInt().coerceIn(0, 4)
                        onDragStateChange(true)
                        val ny = (1f - pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val updated = points.toMutableList()
                        updated[draggedIndex!!] = ny
                        onPointsChange(updated)
                    },
                    onDragEnd = {
                        draggedIndex = null
                        onDragStateChange(false)
                        onCommit()
                    },
                    onDragCancel = {
                        draggedIndex = null
                        onDragStateChange(false)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val idx = draggedIndex ?: return@detectDragGestures
                        val ny = (1f - change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val updated = points.toMutableList()
                        updated[idx] = ny
                        onPointsChange(updated)
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(170.dp)) {
            // 4x4 grid
            for (i in 1..3) {
                val x = size.width * i / 4f
                val y = size.height * i / 4f
                drawLine(c.borderDefault, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                drawLine(c.borderDefault, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            // Diagonal baseline
            drawLine(c.borderStrong, Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = 1.5f)

            // Smooth curve path
            val path = Path()
            val steps = 48
            for (s in 0..steps) {
                val xNorm = s / steps.toFloat()
                val seg = (xNorm * 4f).toInt().coerceIn(0, 3)
                val t = xNorm * 4f - seg
                val p0 = points[(seg - 1).coerceIn(0, 4)]
                val p1 = points[seg]
                val p2 = points[seg + 1]
                val p3 = points[(seg + 2).coerceIn(0, 4)]
                val t2 = t * t
                val t3 = t2 * t
                val yNorm = 0.5f * (
                    (2f * p1) +
                        (-p0 + p2) * t +
                        (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
                        (-p0 + 3f * p1 - 3f * p2 + p3) * t3
                    )
                val px = xNorm * size.width
                val py = (1f - yNorm.coerceIn(0f, 1f)) * size.height
                if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(path, color = lineColor, style = Stroke(width = 2.5.dp.toPx()))

            // 5 interactive knots
            points.forEachIndexed { idx, yVal ->
                val cx = (idx / 4f) * size.width
                val cy = (1f - yVal) * size.height
                drawCircle(color = if (idx == draggedIndex) c.studioFocus else lineColor, radius = 7.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = c.bgDefault, radius = 3.dp.toPx(), center = Offset(cx, cy))
            }
        }
    }
}

@Composable
fun FiltersSheet(
    state: EditorUiState,
    maxHeight: Dp,
    viewModel: EditorViewModel,
    onClose: () -> Unit,
) {
    val c = SdsTheme.colors
    val current = state.selectedLayer?.params?.filter ?: com.example.model.FilterParams()

    SdsAnchoredSheet(
        isSliderDragging = state.isSliderDragging,
        modifier = Modifier.heightIn(max = maxHeight),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Filters", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            SdsIconButton(Icons.Default.Close, "Close filters", onClose)
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(SdsSpace.Space200),
            contentPadding = PaddingValues(vertical = SdsSpace.Space100),
        ) {
            items(FilterKind.entries) { filter ->
                val selected = current.filter == filter
                Column(
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(SdsRadius.Radius200))
                        .background(if (selected) c.studioFocus.copy(alpha = 0.2f) else c.bgSecondary)
                        .border(
                            width = 1.dp,
                            color = if (selected) c.studioFocus else c.borderDefault,
                            shape = RoundedCornerShape(SdsRadius.Radius200),
                        )
                        .clickable {
                            val defaultInt = if (filter == FilterKind.NONE) 0f else if (current.intensity > 0f) current.intensity else 55f
                            viewModel.updateFilterLive(filter, defaultInt)
                            viewModel.commitFilterChange("Filter: ${filter.displayName}")
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(filterAccentColor(filter)),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = filter.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) c.textPrimary else c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (current.filter != FilterKind.NONE) {
            Spacer(Modifier.height(SdsSpace.Space200))
            SdsSlider(
                label = "${current.filter.displayName} Intensity",
                value = current.intensity,
                valueRange = 0f..100f,
                defaultValue = 50f,
                valueFormatter = { "${it.roundToInt()}%" },
                onValueChange = { viewModel.updateFilterLive(current.filter, it) },
                onValueChangeFinished = { viewModel.commitFilterChange("Filter: ${current.filter.displayName}") },
                onDragStateChange = viewModel::setSliderDragging,
            )
        }
    }
}

private fun filterAccentColor(filter: FilterKind): Color = when (filter) {
    FilterKind.NONE -> Color(0xFF71717A)
    FilterKind.GAUSSIAN_BLUR -> Color(0xFF38BDF8)
    FilterKind.SHARPEN -> Color(0xFFF5F5F7)
    FilterKind.VIGNETTE -> Color(0xFF27272A)
    FilterKind.GRAIN -> Color(0xFFA1A1AA)
    FilterKind.DUOTONE -> Color(0xFFF59E0B)
    FilterKind.POSTERIZE -> Color(0xFFEC4899)
    FilterKind.INVERT -> Color(0xFF8B5CF6)
    FilterKind.SEPIA -> Color(0xFFB45309)
    FilterKind.FADE_MATTE -> Color(0xFF64748B)
    FilterKind.EDGE_GLOW -> Color(0xFF22D3EE)
}

@Composable
fun HistorySheet(
    state: EditorUiState,
    maxHeight: Dp,
    viewModel: EditorViewModel,
    onClose: () -> Unit,
) {
    val c = SdsTheme.colors

    SdsAnchoredSheet(
        isSliderDragging = false,
        modifier = Modifier.heightIn(max = maxHeight),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.History, null, tint = c.studioFocus, modifier = Modifier.size(18.dp))
                Text("History (${state.history.size}/40)", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            }
            SdsIconButton(Icons.Default.Close, "Close history", onClose)
        }

        val entries = state.history.sortedByDescending { it.stepIndex }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(entries, key = { "${it.id}_${it.stepIndex}" }) { entry ->
                val isCurrent = entry.stepIndex == state.currentStepIndex
                val isFuture = entry.stepIndex > state.currentStepIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(SdsRadius.Radius200))
                        .background(if (isCurrent) c.studioFocus.copy(alpha = 0.16f) else c.bgSecondary)
                        .border(
                            width = 1.dp,
                            color = if (isCurrent) c.studioFocus else c.borderDefault,
                            shape = RoundedCornerShape(SdsRadius.Radius200),
                        )
                        .clickable { viewModel.jumpToHistory(entry.stepIndex) }
                        .padding(horizontal = SdsSpace.Space300, vertical = SdsSpace.Space200),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "#${entry.stepIndex}",
                            style = TabularNumberStyle,
                            color = if (isCurrent) c.studioFocus else c.textTertiary,
                        )
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isFuture) c.textTertiary else c.textPrimary,
                        )
                    }
                    if (isCurrent) {
                        Text(
                            text = "Current",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.studioFocus,
                        )
                    }
                }
            }
        }
    }
}
